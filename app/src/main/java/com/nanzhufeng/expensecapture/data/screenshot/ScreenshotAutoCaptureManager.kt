package com.nanzhufeng.expensecapture.data.screenshot

import android.content.Context
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.evidence.AutomaticImageIngestionResult
import com.nanzhufeng.expensecapture.data.evidence.EvidenceInput
import com.nanzhufeng.expensecapture.data.evidence.ImageEvidenceIngestion
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiEnrichmentCoordinator
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiEnrichmentResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal object ScreenshotWatchPaths {
    fun relativeDirectories(): List<String> = listOf(
        "Pictures/Screenshots",
        "DCIM/Screenshots"
    )

    fun directories(externalStorageRoot: File): List<File> =
        relativeDirectories().map { relativePath -> File(externalStorageRoot, relativePath) }

    fun mediaStoreRelativeDirectories(): List<String> =
        relativeDirectories().map { "$it/" }

    /**
     * 进程被系统回收后，Content Job 可能在截图文件完成写入后才拉起 App。
     * FileObserver 看不到过去的 CLOSE_WRITE，因此需要补扫提示窗口内的最新截图。
     */
    fun recentScreenshotFiles(
        externalStorageRoot: File,
        nowMillis: Long,
        maxAgeMillis: Long
    ): List<File> = directories(externalStorageRoot)
        .asSequence()
        .flatMap { directory -> directory.listFiles().orEmpty().asSequence() }
        .filter(File::isFile)
        .filter { file -> ScreenshotFileCompletionSignal.isSupportedImagePath(file.name) }
        .filter { file -> ScreenshotCaptureKey.isScreenshotDisplayName(file.name) }
        .filter { file ->
            file.lastModified() in
                (nowMillis - maxAgeMillis)..(nowMillis + FILE_CLOCK_TOLERANCE_MILLIS)
        }
        .sortedByDescending(File::lastModified)
        .distinctBy { file -> ScreenshotCaptureKey.fromDisplayName(file.name) }
        .take(MAX_RECENT_SCREENSHOTS)
        .toList()

    private const val FILE_CLOCK_TOLERANCE_MILLIS = 2_000L
    private const val MAX_RECENT_SCREENSHOTS = 4
}

internal object ScreenshotFileCompletionSignal {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")

    fun isSupportedImagePath(path: String): Boolean =
        path.substringAfterLast('.', missingDelimiterValue = "").lowercase() in imageExtensions

    fun dispatch(
        event: Int,
        path: String,
        onFileReady: () -> Unit
    ): Boolean {
        val isCompleted = event and (FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO) != 0
        if (!isCompleted || !isSupportedImagePath(path)) return false
        onFileReady()
        return true
    }
}

internal object ScreenshotCaptureStoragePolicy {
    fun shouldDelete(
        decision: ScreenshotCaptureDecision,
        autoDeleteEnabled: Boolean,
        hasAllFilesAccess: Boolean
    ): Boolean = autoDeleteEnabled && hasAllFilesAccess && decision in setOf(
            ScreenshotCaptureDecision.IMPORTED,
            ScreenshotCaptureDecision.DUPLICATE
        )
}

internal object ScreenshotCaptureCommitPolicy {
    fun shouldCommitSeen(
        decision: ScreenshotCaptureDecision,
        terminalAttached: Boolean
    ): Boolean = decision == ScreenshotCaptureDecision.IGNORED || terminalAttached

    fun shouldDeleteExternal(
        decision: ScreenshotCaptureDecision,
        autoDeleteEnabled: Boolean,
        hasAllFilesAccess: Boolean,
        terminalAttached: Boolean
    ): Boolean = terminalAttached &&
        ScreenshotCaptureStoragePolicy.shouldDelete(
            decision = decision,
            autoDeleteEnabled = autoDeleteEnabled,
            hasAllFilesAccess = hasAllFilesAccess
        )
}

/**
 * 具体图片 URI 已经指向当下截图时，直接处理该条记录；只有集合信号或具体记录尚未
 * 发布完成时才进入游标补扫。补扫是漏信号兜底，不能成为每张新截图的必经前台路径。
 */
internal object ScreenshotMediaSignalRoutingPolicy {
    fun requiresReconcile(
        hasSpecificItemUris: Boolean,
        allSpecificItemsHandled: Boolean
    ): Boolean = !hasSpecificItemUris || !allSpecificItemsHandled
}

class ScreenshotAutoCaptureManager internal constructor(
    private val context: Context,
    private val preferences: SharedPreferencesScreenshotCapturePreferences,
    private val coordinator: ScreenshotEvidenceCoordinator,
    private val ingestion: ImageEvidenceIngestion,
    private val reviewPromptPresenter: CaptureReviewPromptSink? = null,
    private val aiEnrichment: ScreenshotAiEnrichmentCoordinator? = null,
    private val openPrivateEvidence: ((com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity) -> java.io.InputStream)? = null,
    private val pipelineAudit: ScreenshotPipelineAudit = NoopScreenshotPipelineAudit
) {
    private data class ModelCandidate(
        val candidate: ScreenshotMediaCandidate,
        val sourceWasAllowed: Boolean
    )

    private val sourceAppAccess = ScreenshotSourceAppAccess(context)
    private val scanMutex = Mutex()
    private val processingMutex = Mutex()
    private val inFlightCandidateIds = ConcurrentHashMap.newKeySet<Long>()
    private val latencyTraces = ConcurrentHashMap<String, ScreenshotCaptureLatencyTrace>()
    private var lastScanDiagnosticAt = 0L
    private var reconcileRequest: (() -> Unit)? = null
    private val automaticLedgerRevalidationStarted = AtomicBoolean(false)
    private val captureOverlay = ScreenshotCaptureOverlay(context)
    private val feedbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observedMediaUris: List<Uri> = buildList {
        add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY))
        }
    }.distinct()
    private var screenshotFileObservers: List<FileObserver> = emptyList()
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = handleChange(null)

        override fun onChange(selfChange: Boolean, uri: Uri?) = handleChange(uri)

        private fun handleChange(uri: Uri?) {
            val signalAtMillis = System.currentTimeMillis()
            Log.i(TAG, "MediaStore 变化信号到达：uri=$uri")
            feedbackScope.launch {
                var directItemHandled = false
                try {
                    directItemHandled = handleMediaStoreChange(uri, signalAtMillis)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w(TAG, "MediaStore 截图反馈处理失败：$uri", error)
                } finally {
                    if (!directItemHandled) requestReconcile()
                }
            }
        }
    }
    private var observing = false

    val enabled: Boolean
        get() = preferences.settings.value.enabled

    val autoDeleteEnabled: Boolean
        get() = preferences.settings.value.autoDeleteEnabled

    val canDeleteExternalScreenshots: Boolean
        get() = hasAllFilesAccess()

    fun enable() {
        preferences.enable(System.currentTimeMillis())
    }

    fun disable() {
        preferences.disable()
        stopObserving()
    }

    fun setAutoDeleteEnabled(enabled: Boolean) {
        preferences.setAutoDeleteEnabled(enabled)
    }

    fun stopObserving() {
        if (observing) context.contentResolver.unregisterContentObserver(observer)
        observing = false
        screenshotFileObservers.forEach { it.stopWatching() }
        screenshotFileObservers = emptyList()
        reconcileRequest = null
        feedbackScope.coroutineContext.cancelChildren()
        inFlightCandidateIds.clear()
        latencyTraces.clear()
        automaticLedgerRevalidationStarted.set(false)
    }

    suspend fun reconcileNow() {
        val candidates = scanMutex.withLock {
            discoverAndClaimCandidates().map { candidate -> ModelCandidate(candidate, sourceWasAllowed = false) } +
                discoverPreviouslySilencedCandidates().map { candidate -> ModelCandidate(candidate, sourceWasAllowed = true) }
        }
        val expiredAuditIds = pipelineAudit.closeExpired(
            deadlineMillis = System.currentTimeMillis() - PIPELINE_TERMINAL_DEADLINE_MILLIS
        )
        if (expiredAuditIds.isNotEmpty()) {
            Log.e(TAG, "截图管线超过五分钟未终结：${expiredAuditIds.joinToString()}")
        }
        candidates.forEach { queued ->
            feedbackScope.launch {
                runCatching {
                    enqueueModelCandidate(
                        queued.candidate,
                        sourceAdmission = if (queued.sourceWasAllowed) ScreenshotSourceAdmission.ALLOW else null
                    )
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Log.e(TAG, "截图 ${queued.candidate.id} 后台处理失败", error)
                }
            }
        }
        scheduleAutomaticLedgerRevalidation()
    }

    suspend fun closeExpiredPipelineAudits(): List<Long> =
        pipelineAudit.closeExpired(
            deadlineMillis = System.currentTimeMillis() - PIPELINE_TERMINAL_DEADLINE_MILLIS
        )

    /** 系统内容 Job 的公开入口；未打开 App 时也走与前台观察完全相同的反馈和录入链路。 */
    suspend fun handleSystemMediaSignal(triggeredUris: List<Uri>) {
        if (!preferences.settings.value.enabled || !hasFullImageAccess()) return
        // 每次真实系统截图信号都在后台补一次仅分类的历史学习回填；它不阻塞本张截图的
        // 快速提示或模型调用，且持久层会拒绝用户已编辑的流水。
        scheduleAutomaticLedgerRevalidation()
        val signalAtMillis = System.currentTimeMillis()
        val itemUris = triggeredUris
            .filter { uri -> uri.lastPathSegment?.toLongOrNull() != null }
            .distinctBy { uri -> uri.lastPathSegment }
        // OPPO 会让 external 与 external_primary 同时命中同一张截图。集合 URI 只扫描一次，
        // 避免冷启动时重复预判；系统若给出具体图片 URI，则逐张处理真实变更。
        val signals: List<Uri?> = if (itemUris.isNotEmpty()) itemUris else listOf(null)
        val directResults = signals.map { uri ->
            runCatching { handleMediaStoreChange(uri, signalAtMillis) }
                .onFailure { error -> Log.w(TAG, "系统截图 URI 预判失败：$uri", error) }
                .getOrDefault(false)
        }
        if (
            ScreenshotMediaSignalRoutingPolicy.requiresReconcile(
                hasSpecificItemUris = itemUris.isNotEmpty(),
                allSpecificItemsHandled = directResults.all { it }
            )
        ) {
            reconcileNow()
        }
    }

    /**
     * Content URI Job 只负责把系统信号交给应用级生命周期。
     * ColorOS 可能在数秒后停止 JobService，但已经启动的前台采集服务仍应完成 OCR 和提示。
     */
    fun enqueueSystemMediaSignal(triggeredUris: List<Uri>): Job = feedbackScope.launch {
        handleSystemMediaSignal(triggeredUris)
    }

    fun startObserving(onReconcileRequested: () -> Unit) {
        if (!preferences.settings.value.enabled || !hasFullImageAccess()) {
            Log.w(TAG, "截图监听未启动：enabled=${preferences.settings.value.enabled}，hasImageAccess=${hasFullImageAccess()}")
            return
        }
        reconcileRequest = onReconcileRequested
        if (!observing) {
            observedMediaUris.forEach { uri ->
                context.contentResolver.registerContentObserver(uri, true, observer)
            }
            startWatchingScreenshotFiles()
            observing = true
            catchUpRecentScreenshotFiles()
            requestReconcile()
        }
    }

    private fun requestReconcile() {
        reconcileRequest?.invoke()
    }

    private fun startWatchingScreenshotFiles() {
        // OPPO 会先完成文件写入，之后才将截图登记进 MediaStore；这里用于立即反馈，
        // 实际 OCR 仍等媒体库记录出现后再读取，避免读到尚未完成写入的图片。
        val pictureDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val externalStorageRoot = pictureDirectory.parentFile ?: return
        screenshotFileObservers = ScreenshotWatchPaths.directories(externalStorageRoot)
            .filter(File::isDirectory)
            .map { directory ->
                object : FileObserver(directory, CLOSE_WRITE or MOVED_TO) {
                    override fun onEvent(event: Int, path: String?) {
                        if (path.isNullOrBlank()) return
                        val screenshotFile = File(directory, path)
                        ScreenshotFileCompletionSignal.dispatch(
                            event = event,
                            path = path,
                            onFileReady = {
                                handleCompletedScreenshotFile(screenshotFile)
                            }
                        )
                    }
                }.also(FileObserver::startWatching)
            }
    }

    /**
     * 承接观察器注册之前已经完成的截图。只处理提示硬窗口内的最新文件，并等待长度稳定，
     * 避免把历史截图或仍在写入的半张图片送进快速 OCR。
     */
    private fun catchUpRecentScreenshotFiles() {
        val pictureDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val externalStorageRoot = pictureDirectory.parentFile ?: return
        val recentFiles = ScreenshotWatchPaths.recentScreenshotFiles(
            externalStorageRoot = externalStorageRoot,
            nowMillis = System.currentTimeMillis(),
            maxAgeMillis = COLD_START_FILE_CATCH_UP_WINDOW_MILLIS
        )
        recentFiles.forEach { screenshotFile ->
            feedbackScope.launch {
                val firstLength = screenshotFile.length()
                delay(COLD_START_FILE_STABILITY_DELAY_MILLIS)
                if (
                    firstLength > 0L &&
                    screenshotFile.isFile &&
                    screenshotFile.length() == firstLength
                ) {
                    Log.i(TAG, "冷启动补扫截图文件：${screenshotFile.name}")
                    handleCompletedScreenshotFile(screenshotFile)
                }
            }
        }
    }

    private fun handleCompletedScreenshotFile(screenshotFile: File) {
        // 文件观察只促使 MediaStore 立即发布这张截图。自动录入必须从发布后的
        // Content URI 取得原图，再直接交给模型；这里不做 OCR、文本猜测或提示。
        feedbackScope.launch {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(screenshotFile.absolutePath),
                null
            ) { _, _ -> requestReconcile() }
            requestReconcile()
        }
    }

    private suspend fun handleMediaStoreChange(uri: Uri?, signalAtMillis: Long): Boolean {
        val settings = preferences.settings.value
        if (!settings.enabled || !hasFullImageAccess()) return true

        val itemUri = uri?.takeIf { it.lastPathSegment?.toLongOrNull() != null } ?: return false
        // OPPO 可能在像素完全落盘前就发出 MediaStore 信号。此时已经能读取目录、时间与前台
        // 来源，先给允许应用的本次截图挂“正在识别”；原图仍必须等到可读后才发送给模型。
        val earlyCandidate = queryCandidate(itemUri)
        var earlyCaptureClock: ResolvedScreenshotCaptureClock? = null
        var earlySourceAdmission: ScreenshotSourceAdmission? = null
        var earlyProcessingAttached = false
        var claimedEarly = false
        earlyCandidate
            ?.takeIf { candidate ->
                candidate.relativePath in ScreenshotWatchPaths.mediaStoreRelativeDirectories() &&
                    ScreenshotCandidatePolicy.eligibleAfter(
                        candidate = candidate,
                        watermarkMillis = settings.watermarkMillis,
                        seenIds = preferences.seenIds()
                    )
            }
            ?.let { candidate ->
                val clock = ScreenshotCaptureClock.resolve(
                    mediaDateTakenMillis = candidate.createdAtMillis,
                    displayName = candidate.displayName,
                    signalAtMillis = signalAtMillis
                )
                val admission = sourceAppAccess.admissionAt(clock.capturedAtMillis)
                earlyCaptureClock = clock
                earlySourceAdmission = admission
                if (admission == ScreenshotSourceAdmission.ALLOW && inFlightCandidateIds.add(candidate.id)) {
                    claimedEarly = true
                    val captureKey = candidate.feedbackCaptureKey()
                    val trace = traceFor(
                        captureKey = captureKey,
                        capturedAtMillis = clock.capturedAtMillis,
                        source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                        signalAtMillis = signalAtMillis
                    ).also { it.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY) }
                    earlyProcessingAttached = captureOverlay.showProcessingNowAndAwait(
                        ScreenshotFeedbackSignal(
                            captureKey = captureKey,
                            source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                            capturedAtMillis = clock.capturedAtMillis,
                            signalAtMillis = signalAtMillis,
                            open = { openCandidateInput(candidate) ?: error("无法读取截图 ${candidate.id}") },
                            latencyTrace = trace
                        )
                    )
                }
            }

        val candidate = awaitPublishedCandidate(itemUri)
        if (candidate == null) {
            if (claimedEarly) {
                earlyCandidate?.let { provisional ->
                    inFlightCandidateIds.remove(provisional.id)
                    captureOverlay.dismiss(provisional.feedbackCaptureKey())
                }
            }
            return false
        }
        if (candidate.relativePath !in ScreenshotWatchPaths.mediaStoreRelativeDirectories()) {
            if (claimedEarly) {
                inFlightCandidateIds.remove(candidate.id)
                captureOverlay.dismiss(candidate.feedbackCaptureKey())
            }
            return true
        }
        if (!ScreenshotCandidatePolicy.eligibleAfter(
                candidate = candidate,
                watermarkMillis = settings.watermarkMillis,
                seenIds = preferences.seenIds()
            )
        ) {
            if (claimedEarly) {
                inFlightCandidateIds.remove(candidate.id)
                captureOverlay.dismiss(candidate.feedbackCaptureKey())
            }
            return true
        }
        preferences.advanceDiscoveryCursor(candidate.publishedAtMillis)

        if (!claimedEarly && !inFlightCandidateIds.add(candidate.id)) return true

        try {
            val captureClock = earlyCaptureClock ?: ScreenshotCaptureClock.resolve(
                mediaDateTakenMillis = candidate.createdAtMillis,
                displayName = candidate.displayName,
                signalAtMillis = signalAtMillis
            )
            val captureKey = candidate.feedbackCaptureKey()
            val latencyTrace = traceFor(
                captureKey = captureKey,
                capturedAtMillis = captureClock.capturedAtMillis,
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                signalAtMillis = signalAtMillis
            ).also { trace -> trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY) }
            val sourceAdmission = earlySourceAdmission
                .takeIf { it == ScreenshotSourceAdmission.ALLOW }
                ?: sourceAppAccess.admissionAt(captureClock.capturedAtMillis)
            enqueueClaimedDirectCandidate(candidate, sourceAdmission, earlyProcessingAttached)
            return true
        } catch (cancelled: CancellationException) {
            inFlightCandidateIds.remove(candidate.id)
            if (earlyProcessingAttached) captureOverlay.dismiss(candidate.feedbackCaptureKey())
            throw cancelled
        } catch (error: Exception) {
            inFlightCandidateIds.remove(candidate.id)
            if (earlyProcessingAttached) captureOverlay.dismiss(candidate.feedbackCaptureKey())
            throw error
        }
    }

    private fun enqueueClaimedDirectCandidate(
        candidate: ScreenshotMediaCandidate,
        sourceAdmission: ScreenshotSourceAdmission,
        processingAlreadyAttached: Boolean = false
    ) {
        feedbackScope.launch {
            try {
                enqueueModelCandidate(candidate, sourceAdmission, processingAlreadyAttached)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "截图 ${candidate.id} 直接处理失败", error)
            }
        }
    }

    private suspend fun awaitPublishedCandidate(uri: Uri): ScreenshotMediaCandidate? {
        repeat(MEDIASTORE_ITEM_READY_RETRY_COUNT) {
            val candidate = queryCandidate(uri)
            val readable = candidate != null && isContentReadable(uri)
            if (ScreenshotMediaReadinessPolicy.isReady(candidate, readable)) {
                return requireNotNull(candidate)
            }
            delay(MEDIASTORE_ITEM_READY_RETRY_DELAY_MS)
        }
        return queryCandidate(uri)?.takeIf { candidate ->
            ScreenshotMediaReadinessPolicy.isReady(candidate, isContentReadable(uri))
        }
    }

    private fun isContentReadable(uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    }.getOrDefault(false)

    private fun openCandidateInput(candidate: ScreenshotMediaCandidate): java.io.InputStream? {
        val uri = Uri.parse(candidate.contentUri)
        return if (uri.scheme == "file") {
            uri.path?.let(::File)?.takeIf(File::isFile)?.inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }

    private fun discoverAndClaimCandidates(): List<ScreenshotMediaCandidate> {
        val settings = preferences.settings.value
        if (!settings.enabled || !hasFullImageAccess()) {
            return emptyList()
        }
        val scan = listAfter(preferences.discoveryQueryAfterMillis())
        preferences.advanceDiscoveryCursor(scan.latestPublishedAtMillis)
        val mediaCandidates = scan.candidates
        val seenIds = preferences.seenIds()
        val eligibleCandidates = mediaCandidates
            .mapNotNull { candidate ->
                when {
                    ScreenshotCandidatePolicy.eligibleAfter(candidate, settings.watermarkMillis, seenIds) -> candidate
                    else -> stableFileFallbackCandidate(candidate, settings.watermarkMillis, seenIds)
                }
            }
            .filter { candidate -> inFlightCandidateIds.add(candidate.id) }
        if (eligibleCandidates.isNotEmpty()) {
            Log.i(TAG, "发现 ${eligibleCandidates.size} 张新截图：${eligibleCandidates.joinToString { "${it.id}@${it.relativePath}" }}")
        }
        return eligibleCandidates
    }

    /**
     * 直接模型版首次启动时，重放近期已证实来自允许应用、却被已删除 OCR 预判静默丢弃的
     * 截图。来源结论来自同一条审计记录，不能使用当前前台页面反推历史截图来源。
     */
    private suspend fun discoverPreviouslySilencedCandidates(): List<ScreenshotMediaCandidate> {
        val sinceMillis = System.currentTimeMillis() - MODEL_FIRST_REPLAY_WINDOW_MILLIS
        return pipelineAudit.listPreviouslySilencedMediaStoreIds(
            sinceMillis = sinceMillis,
            limit = MAX_MODEL_FIRST_REPLAY_CANDIDATES
        ).mapNotNull { mediaStoreId ->
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaStoreId)
            queryCandidate(uri)
                ?.takeIf { candidate ->
                    candidate.relativePath in ScreenshotWatchPaths.mediaStoreRelativeDirectories() &&
                        !candidate.isPending &&
                        isContentReadable(uri) &&
                        inFlightCandidateIds.add(candidate.id)
                }
        }
    }

    /**
     * 只在 MediaStore 仍错误标记 pending、但同名文件已完整落盘时读取该文件。
     * 不创建第二个身份：保存、判重和 seen 历史仍使用原 MediaStore ID。
     */
    private fun stableFileFallbackCandidate(
        candidate: ScreenshotMediaCandidate,
        watermarkMillis: Long,
        seenIds: Set<Long>
    ): ScreenshotMediaCandidate? {
        if (!ScreenshotPendingMediaFallbackPolicy.mayUseStableFile(candidate, watermarkMillis, seenIds)) {
            return null
        }
        val storageRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            .parentFile
            ?: return null
        val displayName = candidate.displayName?.takeIf(String::isNotBlank) ?: return null
        val file = File(File(storageRoot, candidate.relativePath), displayName)
        return file.takeIf { it.isFile && it.length() > 0L }?.let { stableFile ->
            Log.w(TAG, "MediaStore pending 已落盘，改用文件兜底：id=${candidate.id}")
            candidate.copy(contentUri = stableFile.toURI().toString(), isPending = false)
        }
    }

    private suspend fun enqueueModelCandidate(
        candidate: ScreenshotMediaCandidate,
        sourceAdmission: ScreenshotSourceAdmission? = null,
        processingAlreadyAttached: Boolean = false
    ) {
        val captureKey = candidate.feedbackCaptureKey()
        val captureClock = ScreenshotCaptureClock.resolve(
            mediaDateTakenMillis = candidate.createdAtMillis,
            displayName = candidate.displayName,
            signalAtMillis = System.currentTimeMillis()
        )
        pipelineAudit.record(
            candidate,
            captureClock,
            ScreenshotPipelineStage.DISCOVERED,
            ScreenshotPipelineOutcome.ENTERED,
            reasonCode = "PIPELINE_ENTERED"
        )
        try {
            processCandidate(
                candidate,
                captureClock,
                sourceAdmission ?: sourceAppAccess.admissionAt(captureClock.capturedAtMillis),
                processingAlreadyAttached
            )
        } catch (error: Exception) {
            pipelineAudit.record(
                candidate,
                captureClock,
                ScreenshotPipelineStage.TERMINAL,
                ScreenshotPipelineOutcome.ERROR,
                reasonCode = "UNHANDLED_PIPELINE_ERROR",
                detail = error::class.java.simpleName
            )
            throw error
        } finally {
            inFlightCandidateIds.remove(candidate.id)
            latencyTraces.remove(captureKey)?.let { trace ->
                Log.i(TAG, "截图处理耗时汇总：${trace.summary("finished")}")
            }
        }
    }

    private suspend fun processCandidate(
        candidate: ScreenshotMediaCandidate,
        captureClock: ResolvedScreenshotCaptureClock,
        sourceAdmission: ScreenshotSourceAdmission,
        processingAlreadyAttached: Boolean = false
    ) {
            val uri = Uri.parse(candidate.contentUri)
            val captureKey = candidate.feedbackCaptureKey()
            val signalAtMillis = System.currentTimeMillis()
            val latencyTrace = traceFor(
                captureKey = captureKey,
                capturedAtMillis = captureClock.capturedAtMillis,
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                signalAtMillis = signalAtMillis
            ).also { trace ->
                trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY)
            }
            // Recheck before retaining the original image and invoking the vision model, including
            // reconciled/cold-start candidates.
            pipelineAudit.record(
                candidate,
                captureClock,
                ScreenshotPipelineStage.SOURCE_ADMISSION,
                ScreenshotPipelineOutcome.ENTERED,
                reasonCode = "SOURCE_CHECK_STARTED"
            )
            when (sourceAdmission) {
                ScreenshotSourceAdmission.DEFER_UNTIL_ACCESS_GRANTED -> {
                    pipelineAudit.record(
                        candidate,
                        captureClock,
                        ScreenshotPipelineStage.SOURCE_ADMISSION,
                        ScreenshotPipelineOutcome.DEFERRED,
                        reasonCode = "USAGE_ACCESS_NOT_GRANTED"
                    )
                    pipelineAudit.record(
                        candidate,
                        captureClock,
                        ScreenshotPipelineStage.TERMINAL,
                        ScreenshotPipelineOutcome.DEFERRED,
                        reasonCode = "WAITING_FOR_USAGE_ACCESS"
                    )
                    captureOverlay.dismiss(captureKey)
                    Log.i(TAG, "截图 ${candidate.id} 等待使用情况访问授权；保留未处理状态以便授权后重扫")
                    return
                }
                ScreenshotSourceAdmission.REJECT -> {
                    pipelineAudit.record(
                        candidate,
                        captureClock,
                        ScreenshotPipelineStage.SOURCE_ADMISSION,
                        ScreenshotPipelineOutcome.REJECTED,
                        reasonCode = "SOURCE_NOT_ALLOWED"
                    )
                    pipelineAudit.record(
                        candidate,
                        captureClock,
                        ScreenshotPipelineStage.TERMINAL,
                        ScreenshotPipelineOutcome.REJECTED,
                        reasonCode = "SOURCE_NOT_ALLOWED"
                    )
                    if (ScreenshotCaptureAdmissionPolicy.shouldMarkSeenForSource(ScreenshotSourceAdmission.REJECT)) {
                        preferences.markSeen(candidate.id)
                    }
                    captureOverlay.dismiss(captureKey)
                    Log.i(TAG, "截图 ${candidate.id} 跳过原因=指定来源不匹配")
                    return
                }
                ScreenshotSourceAdmission.INDETERMINATE -> {
                    pipelineAudit.record(
                        candidate,
                        captureClock,
                        ScreenshotPipelineStage.SOURCE_ADMISSION,
                        ScreenshotPipelineOutcome.DEFERRED,
                        reasonCode = "SOURCE_INDETERMINATE"
                    )
                    pipelineAudit.record(
                        candidate,
                        captureClock,
                        ScreenshotPipelineStage.TERMINAL,
                        ScreenshotPipelineOutcome.DEFERRED,
                        reasonCode = "WAITING_FOR_SOURCE_EVIDENCE"
                    )
                    captureOverlay.dismiss(captureKey)
                    Log.i(TAG, "截图 ${candidate.id} 来源无法归因；不提示、不入账且保留等待重扫")
                    return
                }
                ScreenshotSourceAdmission.ALLOW -> pipelineAudit.record(
                    candidate,
                    captureClock,
                    ScreenshotPipelineStage.SOURCE_ADMISSION,
                    ScreenshotPipelineOutcome.PASSED,
                    reasonCode = "SOURCE_ALLOWED"
                )
            }
            pipelineAudit.record(
                candidate,
                captureClock,
                ScreenshotPipelineStage.LOCAL_OCR_BYPASSED,
                outcome = ScreenshotPipelineOutcome.DEFERRED,
                reasonCode = "LOCAL_OCR_DISABLED"
            )
            pipelineAudit.record(
                candidate,
                captureClock,
                ScreenshotPipelineStage.OVERLAY_MOUNT,
                outcome = ScreenshotPipelineOutcome.DEFERRED,
                reasonCode = "MODEL_DECISION_PENDING"
            )
            // 允许来源的截图在模型开始读取原图前立刻恢复既有“正在识别”提示。
            // 这只展示状态，绝不进行 OCR 预判或决定是否调用模型。
            val processingWasAttached = processingAlreadyAttached || captureOverlay.showProcessingNowAndAwait(
                ScreenshotFeedbackSignal(
                    captureKey = captureKey,
                    source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                    capturedAtMillis = captureClock.capturedAtMillis,
                    signalAtMillis = System.currentTimeMillis(),
                    open = { openCandidateInput(candidate) ?: error("无法读取截图 ${candidate.id}") },
                    latencyTrace = latencyTrace
                )
            )
            processingMutex.withLock {
                var captureFeedback: ScreenshotCaptureFeedback? = null
                latencyTrace.mark(ScreenshotCaptureLatencyStage.MODEL_IMAGE_STARTED)
                pipelineAudit.record(
                    candidate,
                    captureClock,
                    ScreenshotPipelineStage.MODEL_IMAGE,
                    ScreenshotPipelineOutcome.ENTERED,
                    reasonCode = "MODEL_IMAGE_STARTED"
                )
                val result = ingestion.runAutomatic(
                    input = EvidenceInput(
                        open = {
                            openCandidateInput(candidate)
                                ?: error("无法读取截图 ${candidate.id}")
                        },
                        mimeType = context.contentResolver.getType(uri) ?: "image/png",
                        source = EvidenceAssetSource.AUTO_SCREENSHOT,
                        capturedAt = candidate.createdAtMillis
                    ),
                    // 外部截图只能在用户真正看见终态后删除；否则提示挂载失败会把
                    // 同一截图永久吞掉，后续扫描也无法恢复。
                    autoDeleteEnabled = preferences.settings.value.autoDeleteEnabled,
                    hasAllFilesAccess = false,
                    // 自动截图不执行本地 OCR。模型直接读取原图并作唯一交易裁决。
                    isLikelyTransaction = { true },
                    modelFirst = true,
                    capture = { asset, ocr ->
                        val enrichment = if (aiEnrichment == null) {
                            pipelineAudit.record(
                                candidate,
                                captureClock,
                                ScreenshotPipelineStage.AI_CALL,
                                ScreenshotPipelineOutcome.DEFERRED,
                                reasonCode = "AI_NOT_CONFIGURED"
                            )
                            ScreenshotAiEnrichmentResult(ocr)
                        } else {
                            pipelineAudit.record(
                                candidate,
                                captureClock,
                                ScreenshotPipelineStage.AI_CALL,
                                ScreenshotPipelineOutcome.ENTERED,
                                reasonCode = "AI_ENRICHMENT_STARTED"
                            )
                            val result = aiEnrichment.enrichScreenshot(
                                captureKey = captureKey,
                                assetId = asset.assetId,
                                candidates = ocr,
                                openImage = openPrivateEvidence?.let { opener -> { opener(asset) } }
                            )
                            pipelineAudit.record(
                                candidate,
                                captureClock,
                                ScreenshotPipelineStage.AI_CALL,
                                outcome = if (result.failureReason == null) {
                                    ScreenshotPipelineOutcome.COMPLETED
                                } else {
                                    ScreenshotPipelineOutcome.ERROR
                                },
                                reasonCode = if (result.failureReason == null) {
                                    "AI_ENRICHMENT_COMPLETED"
                                } else {
                                    "AI_ENRICHMENT_FAILED"
                                },
                                detail = result.failureReason.orEmpty()
                            )
                            result
                        }
                        coordinator.captureWithFeedback(
                            candidate = candidate,
                            recognizedCandidates = enrichment.candidates,
                            aiCandidate = enrichment.modelCandidate,
                            modelFailureReason = enrichment.failureReason,
                            assetId = asset.assetId,
                            sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
                        ).also { feedback ->
                            captureFeedback = feedback
                            pipelineAudit.record(
                                candidate,
                                captureClock,
                                ScreenshotPipelineStage.CATEGORY_DECISION,
                                ScreenshotPipelineOutcome.COMPLETED,
                                reasonCode = feedback.categoryDecisionOrigin
                            )
                        }.decision
                    },
                    deleteExternal = {
                        deleteExternalScreenshot(uri)
                    }
                )
                latencyTrace.mark(ScreenshotCaptureLatencyStage.MODEL_IMAGE_COMPLETED)
                when (result) {
                    is AutomaticImageIngestionResult.CopyFailed -> {
                        pipelineAudit.record(
                            candidate,
                            captureClock,
                            ScreenshotPipelineStage.TERMINAL,
                            ScreenshotPipelineOutcome.ERROR,
                            reasonCode = "PRIVATE_COPY_FAILED",
                            detail = result.reason
                        )
                        Log.e(TAG, "截图 ${candidate.id} 私有复制失败，未 OCR、未入账、未删除外部图片：${result.reason}")
                        captureOverlay.showFailure("无法保存截图证据：${result.reason}", captureKey)
                        return@withLock
                    }
                    is AutomaticImageIngestionResult.RecognitionFailed -> {
                        pipelineAudit.record(
                            candidate,
                            captureClock,
                            ScreenshotPipelineStage.TERMINAL,
                            ScreenshotPipelineOutcome.ERROR,
                            reasonCode = "MODEL_IMAGE_PREPARATION_FAILED",
                            detail = result.reason
                        )
                        Log.e(TAG, "截图 ${candidate.id} 模型原图准备失败，未入账、未删除外部图片：${result.reason}")
                        captureOverlay.showFailure("截图模型准备失败：${result.reason}", captureKey)
                        return@withLock
                    }
                    is AutomaticImageIngestionResult.Ignored -> {
                        pipelineAudit.record(
                            candidate,
                            captureClock,
                            ScreenshotPipelineStage.TERMINAL,
                            ScreenshotPipelineOutcome.REJECTED,
                            reasonCode = "FULL_PIPELINE_IGNORED"
                        )
                        Log.i(TAG, "截图 ${candidate.id} 已静默跳过；普通截图私有副本丢弃=${result.discarded}")
                        preferences.markSeen(candidate.id)
                        captureOverlay.dismiss(captureKey)
                    }
                    is AutomaticImageIngestionResult.Captured -> {
                        if (result.decision == ScreenshotCaptureDecision.IGNORED) {
                            pipelineAudit.record(
                                candidate,
                                captureClock,
                                ScreenshotPipelineStage.TERMINAL,
                                ScreenshotPipelineOutcome.REJECTED,
                                reasonCode = "CAPTURE_DECISION_IGNORED"
                            )
                            preferences.markSeen(candidate.id)
                            captureOverlay.dismiss(captureKey)
                        } else {
                            val terminalAttached =
                                withTimeoutOrNull(TERMINAL_ATTACH_TIMEOUT_MILLIS) {
                                    captureOverlay.showAndAwait(
                                        result.decision,
                                        captureFeedback?.userFacingReason,
                                        captureKey
                                    )
                                } ?: false
                            if (terminalAttached) {
                                latencyTrace.mark(ScreenshotCaptureLatencyStage.TERMINAL_ATTACHED)
                            }
                            val externalDeleted = if (
                                ScreenshotCaptureCommitPolicy.shouldDeleteExternal(
                                    decision = result.decision,
                                    autoDeleteEnabled = preferences.settings.value.autoDeleteEnabled,
                                    hasAllFilesAccess = hasAllFilesAccess(),
                                    terminalAttached = terminalAttached
                                )
                            ) {
                                deleteExternalScreenshot(uri)
                            } else {
                                false
                            }
                            if (
                                ScreenshotCaptureCommitPolicy.shouldCommitSeen(
                                    decision = result.decision,
                                    terminalAttached = terminalAttached
                                )
                            ) {
                                preferences.markSeen(candidate.id)
                            } else {
                                Log.w(
                                    TAG,
                                    "截图 ${candidate.id} 已裁决但提示未挂载；保留未处理状态等待重试，" +
                                        "processingAttached=$processingWasAttached"
                                )
                            }
                            if (
                                result.decision == ScreenshotCaptureDecision.REQUIRES_REVIEW &&
                                captureFeedback?.reviewTaskKey != null
                            ) {
                                val taskKey = requireNotNull(captureFeedback?.reviewTaskKey)
                                reviewPromptPresenter?.present(
                                    taskKey = taskKey,
                                    issue = captureFeedback?.userFacingReason
                                )
                            }
                            Log.i(
                                TAG,
                                "截图 ${candidate.id} 已裁决：${result.decision}，" +
                                    "处理中挂载=$processingWasAttached，终态挂载=$terminalAttached，" +
                                    "私有资源=${result.asset.assetId}，外部删除=$externalDeleted"
                            )
                            pipelineAudit.record(
                                candidate,
                                captureClock,
                                ScreenshotPipelineStage.TERMINAL,
                                ScreenshotPipelineOutcome.COMPLETED,
                                reasonCode = "CAPTURE_DECISION_${result.decision.name}",
                                detail = "terminalAttached=$terminalAttached"
                            )
                        }
                    }
                }
            }
    }

    private fun scheduleAutomaticLedgerRevalidation() {
        if (!automaticLedgerRevalidationStarted.compareAndSet(false, true)) return
        feedbackScope.launch {
            try {
                delay(AUTOMATIC_LEDGER_MAINTENANCE_DELAY_MILLIS)
                coordinator.revalidateAutomaticLedger()
                Log.i(TAG, "截图历史账本重校验完成；该维护任务未阻塞新截图发现和快速提示")
            } catch (cancelled: CancellationException) {
                automaticLedgerRevalidationStarted.set(false)
                throw cancelled
            } catch (error: Exception) {
                automaticLedgerRevalidationStarted.set(false)
                Log.w(TAG, "截图历史账本重校验失败，后续后台周期将重试", error)
            }
        }
    }

    private fun traceFor(
        captureKey: String,
        capturedAtMillis: Long,
        source: ScreenshotFeedbackSource,
        signalAtMillis: Long
    ): ScreenshotCaptureLatencyTrace {
        val trace = latencyTraces.computeIfAbsent(captureKey) {
            ScreenshotCaptureLatencyTrace(
                captureKey = captureKey,
                capturedAtMillis = capturedAtMillis,
                source = source
            )
        }
        trace.mark(ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED, signalAtMillis)
        return trace
    }

    private fun queryCandidate(uri: Uri): ScreenshotMediaCandidate? {
        val projection = mediaCandidateProjection()
        return context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
            val dateTaken = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN))
            val dateAdded = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED))
            ScreenshotMediaCandidate(
                id = id,
                contentUri = uri.toString(),
                relativePath = cursor.getString(
                    cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
                ).orEmpty(),
                createdAtMillis = dateTaken.takeIf { it > 0L } ?: dateAdded * 1_000L,
                displayName = cursor.getString(
                    cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                ),
                isPending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.IS_PENDING)) != 0
                } else {
                    false
                },
                publishedAtMillis = dateAdded * 1_000L
            )
        }
    }

    private data class ScreenshotMediaScan(
        val candidates: List<ScreenshotMediaCandidate>,
        val latestPublishedAtMillis: Long
    )

    private fun listAfter(queryAfterMillis: Long): ScreenshotMediaScan {
        val projection = mediaCandidateProjection()
        val result = mutableListOf<ScreenshotMediaCandidate>()
        var matchingRowCount = 0
        var latestCapturedAt = 0L
        var latestPublishedAt = 0L
        val relativePaths = ScreenshotWatchPaths.mediaStoreRelativeDirectories()
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} IN (${relativePaths.joinToString(",") { "?" }}) " +
            "AND ${MediaStore.Images.Media.DATE_ADDED} >= ?"
        val selectionArgs = relativePaths + (
            (queryAfterMillis / 1000L) - MEDIASTORE_CLOCK_SKEW_SECONDS
        ).coerceAtLeast(0L).toString()
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs.toTypedArray(),
            "${MediaStore.Images.Media.DATE_ADDED} ASC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val addedIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val pathIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
            val displayNameIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val pendingIndex = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.IS_PENDING)
            } else {
                -1
            }
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val publishedAt = cursor.getLong(addedIndex) * 1_000L
                val capturedAt = cursor.getLong(takenIndex).takeIf { it > 0 } ?: publishedAt
                matchingRowCount += 1
                latestCapturedAt = maxOf(latestCapturedAt, capturedAt)
                latestPublishedAt = maxOf(latestPublishedAt, publishedAt)
                result += ScreenshotMediaCandidate(
                    id = id,
                    contentUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        .buildUpon()
                        .appendPath(id.toString())
                        .build()
                        .toString(),
                    relativePath = cursor.getString(pathIndex).orEmpty(),
                    createdAtMillis = capturedAt,
                    displayName = cursor.getString(displayNameIndex),
                    isPending = pendingIndex >= 0 && cursor.getInt(pendingIndex) != 0,
                    publishedAtMillis = publishedAt
                )
            }
        }
        val now = System.currentTimeMillis()
        if (now - lastScanDiagnosticAt >= SCAN_DIAGNOSTIC_INTERVAL_MS) {
            Log.i(
                TAG,
                "MediaStore 增量扫描：匹配路径=$matchingRowCount，最新截图=$latestCapturedAt，" +
                    "查询游标=$queryAfterMillis，候选=${result.size}"
            )
            lastScanDiagnosticAt = now
        }
        return ScreenshotMediaScan(
            candidates = result,
            latestPublishedAtMillis = latestPublishedAt
        )
    }

    private fun mediaCandidateProjection(): Array<String> = buildList {
        add(MediaStore.Images.Media._ID)
        add(MediaStore.Images.Media.DATE_TAKEN)
        add(MediaStore.Images.Media.DATE_ADDED)
        add(MediaStore.Images.Media.RELATIVE_PATH)
        add(MediaStore.Images.Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Images.Media.IS_PENDING)
        }
    }.toTypedArray()

    private fun deleteExternalScreenshot(uri: Uri): Boolean {
        if (uri.scheme == "file") return false
        return runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.onFailure { error ->
            Log.w(TAG, "截图外部删除失败，已保留原图：$uri", error)
        }.getOrDefault(false)
    }

    private fun hasFullImageAccess(): Boolean = if (Build.VERSION.SDK_INT >= 33) {
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
    } else ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    private companion object {
        const val PIPELINE_TERMINAL_DEADLINE_MILLIS = 5 * 60 * 1_000L
        const val TAG = "NanfengScreenshot"
        const val COLD_START_FILE_CATCH_UP_WINDOW_MILLIS = 5_000L
        const val COLD_START_FILE_STABILITY_DELAY_MILLIS = 80L
        const val TERMINAL_ATTACH_TIMEOUT_MILLIS = 7_000L
        const val SCAN_DIAGNOSTIC_INTERVAL_MS = 30_000L
        const val MEDIASTORE_CLOCK_SKEW_SECONDS = 2L
        const val MEDIASTORE_ITEM_READY_RETRY_DELAY_MS = 100L
        const val MEDIASTORE_ITEM_READY_RETRY_COUNT = 40
        const val AUTOMATIC_LEDGER_MAINTENANCE_DELAY_MILLIS = 10_000L
        const val MODEL_FIRST_REPLAY_WINDOW_MILLIS = 60 * 60 * 1_000L
        const val MAX_MODEL_FIRST_REPLAY_CANDIDATES = 4
    }
}
