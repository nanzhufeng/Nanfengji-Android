package com.nanzhufeng.expensecapture.data.screenshot

import android.content.Context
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
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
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

class ScreenshotAutoCaptureManager(
    private val context: Context,
    private val preferences: SharedPreferencesScreenshotCapturePreferences,
    private val coordinator: ScreenshotEvidenceCoordinator,
    private val ingestion: ImageEvidenceIngestion,
    private val reviewPromptPresenter: CaptureReviewPromptSink? = null,
    private val aiEnrichment: ScreenshotAiEnrichmentCoordinator? = null,
    private val openPrivateEvidence: ((com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity) -> java.io.InputStream)? = null
) {
    private val scanMutex = Mutex()
    private val processingMutex = Mutex()
    private val inFlightCandidateIds = ConcurrentHashMap.newKeySet<Long>()
    private val latencyTraces = ConcurrentHashMap<String, ScreenshotCaptureLatencyTrace>()
    private var lastScanDiagnosticAt = 0L
    private var reconcileRequest: (() -> Unit)? = null
    private val automaticLedgerRevalidationStarted = AtomicBoolean(false)
    private val captureOverlay = ScreenshotCaptureOverlay(context)
    private val feedbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val feedbackCoordinator = ScreenshotFeedbackCoordinator(
        probe = { signal ->
            ImageTextRecognizer.recognizePromptPreflightCandidatesFromInput(
                open = signal.open,
                onInputReady = {
                    signal.latencyTrace?.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_INPUT_READY)
                },
                onRecognizerAcquired = {
                    signal.latencyTrace?.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_ACQUIRED)
                }
            ).also { candidates ->
                Log.i(TAG, "截图提示 OCR：${signal.captureKey}，候选=${candidates.size}")
            }
        },
        isLikelyTransaction = coordinator::isLikelyTransaction,
        showProcessing = { signal, presentationAtMillis, deadlineMillis ->
            val elapsed = System.currentTimeMillis() - (signal.capturedAtMillis ?: signal.signalAtMillis)
            Log.i(
                TAG,
                "截图提示预判命中：${signal.captureKey}，来源=${signal.source}，完成于截图后 ${elapsed}ms"
            )
            captureOverlay.showProcessingAtAndAwait(
                signal,
                presentationAtMillis,
                deadlineMillis
            ).also { attached ->
                if (attached) {
                    signal.latencyTrace?.mark(ScreenshotCaptureLatencyStage.OVERLAY_ATTACHED)
                    signal.latencyTrace?.let { trace ->
                        Log.i(TAG, "截图提示耗时：${trace.summary("processing_attached")}")
                    }
                }
            }
        },
        onProbeFailure = { signal, error ->
            Log.w(
                TAG,
                "截图提示预判失败：${signal.captureKey}，来源=${signal.source}，" +
                    "类型=${error::class.java.simpleName}，原因=${error.message.orEmpty()}",
                error
            )
            signal.latencyTrace?.let { trace ->
                Log.w(TAG, "截图提示耗时：${trace.summary("preflight_failed")}")
            }
        }
    )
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
        feedbackCoordinator.clear()
        feedbackScope.coroutineContext.cancelChildren()
        inFlightCandidateIds.clear()
        latencyTraces.clear()
        automaticLedgerRevalidationStarted.set(false)
    }

    suspend fun reconcileNow() {
        val candidates = scanMutex.withLock {
            discoverAndClaimCandidates()
        }
        candidates.forEach { candidate ->
            feedbackScope.launch {
                runCatching {
                    preflightAndEnqueue(candidate)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Log.e(TAG, "截图 ${candidate.id} 后台处理失败", error)
                }
            }
        }
        scheduleAutomaticLedgerRevalidation()
    }

    /** 系统内容 Job 的公开入口；未打开 App 时也走与前台观察完全相同的反馈和录入链路。 */
    suspend fun handleSystemMediaSignal(triggeredUris: List<Uri>) {
        if (!preferences.settings.value.enabled || !hasFullImageAccess()) return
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
        val signalAtMillis = System.currentTimeMillis()
        val captureKey = ScreenshotCaptureKey.fromDisplayName(screenshotFile.name)
        val captureClock = ScreenshotCaptureClock.resolve(
            mediaDateTakenMillis = null,
            displayName = captureKey,
            signalAtMillis = signalAtMillis
        )
        val latencyTrace = traceFor(
            captureKey = captureKey,
            capturedAtMillis = captureClock.capturedAtMillis,
            source = ScreenshotFeedbackSource.FILE_COMPLETED,
            signalAtMillis = signalAtMillis
        ).also { trace ->
            trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY)
        }
        feedbackScope.launch {
            val outcome = feedbackCoordinator.submit(
                ScreenshotFeedbackSignal(
                    captureKey = captureKey,
                    source = ScreenshotFeedbackSource.FILE_COMPLETED,
                    capturedAtMillis = captureClock.capturedAtMillis,
                    signalAtMillis = signalAtMillis,
                    open = screenshotFile::inputStream,
                    latencyTrace = latencyTrace
                )
            )
            Log.i(
                TAG,
                "文件截图反馈完成：${screenshotFile.name}，时钟=${captureClock.source}，结果=$outcome，" +
                    "截图后=${System.currentTimeMillis() - captureClock.capturedAtMillis}ms"
            )
            Log.i(TAG, "截图提示阶段耗时：${latencyTrace.summary(outcome.name)}")
            // OPPO 会先完成文件写入、延后登记 MediaStore；预判完成后主动请求登记和最终录入。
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
        // OPPO/Android 会先公布 IS_PENDING 行，再完成图片写入。未发布的图片不能交给
        // 反馈状态机，否则一次“文件尚不可读”会污染同名截图的后续完成信号。
        val candidate = awaitPublishedCandidate(itemUri) ?: return false

        if (candidate.relativePath !in ScreenshotWatchPaths.mediaStoreRelativeDirectories()) return true
        if (
            !ScreenshotCandidatePolicy.eligibleAfter(
                candidate = candidate,
                watermarkMillis = settings.watermarkMillis,
                seenIds = preferences.seenIds()
            )
        ) return true
        preferences.advanceDiscoveryCursor(candidate.publishedAtMillis)

        // 具体 URI 已经确定当下截图，必须在预判前先取得处理所有权。否则预判期间
        // pulse/backfill 可能先认领同一 ID，把 current-event 路径重新退化成补扫路径。
        if (!inFlightCandidateIds.add(candidate.id)) return true

        try {
            val captureClock = ScreenshotCaptureClock.resolve(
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
            ).also { trace ->
                trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY)
            }
            val preflightSignal = ScreenshotFeedbackSignal(
                captureKey = captureKey,
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                capturedAtMillis = captureClock.capturedAtMillis,
                signalAtMillis = signalAtMillis,
                open = {
                    openCandidateInput(candidate)
                        ?: error("无法读取截图 ${candidate.id}")
                },
                latencyTrace = latencyTrace
            )
            // 预判不只是浮层优化，也是昂贵完整 OCR/模型链的准入闸门。普通截图
            // 不进入私有复制、完整 OCR 或模型调用；交易页先完成实际浮层挂载再继续。
            val preflight = startPromptPreflight(preflightSignal, captureClock)
            enqueueClaimedDirectCandidate(candidate, preflight)
            return true
        } catch (cancelled: CancellationException) {
            inFlightCandidateIds.remove(candidate.id)
            throw cancelled
        } catch (error: Exception) {
            inFlightCandidateIds.remove(candidate.id)
            throw error
        }
    }

    private fun enqueueClaimedDirectCandidate(
        candidate: ScreenshotMediaCandidate,
        preflight: Deferred<ScreenshotFeedbackOutcome>
    ) {
        feedbackScope.launch {
            try {
                preflightAndEnqueue(candidate, preflight)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "截图 ${candidate.id} 直接处理失败", error)
            }
        }
    }

    private fun startPromptPreflight(
        signal: ScreenshotFeedbackSignal,
        captureClock: ResolvedScreenshotCaptureClock
    ): Deferred<ScreenshotFeedbackOutcome> = feedbackScope.async {
        try {
            val outcome = feedbackCoordinator.submit(signal)
            Log.i(
                TAG,
                "截图提示预判完成：${signal.captureKey}，时钟=${captureClock.source}，结果=$outcome，" +
                    "截图后=${System.currentTimeMillis() - captureClock.capturedAtMillis}ms"
            )
            Log.i(TAG, "截图提示阶段耗时：${signal.latencyTrace?.summary(outcome.name).orEmpty()}")
            outcome
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "截图提示预判协程失败：${signal.captureKey}", error)
            ScreenshotFeedbackOutcome.SILENT_TIMEOUT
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

    private suspend fun preflightAndEnqueue(
        candidate: ScreenshotMediaCandidate,
        preflight: Deferred<ScreenshotFeedbackOutcome>? = null
    ) {
        val captureKey = candidate.feedbackCaptureKey()
        try {
            processCandidate(candidate, preflight)
        } finally {
            feedbackCoordinator.finish(captureKey)
            inFlightCandidateIds.remove(candidate.id)
            latencyTraces.remove(captureKey)?.let { trace ->
                Log.i(TAG, "截图处理耗时汇总：${trace.summary("finished")}")
            }
        }
    }

    private suspend fun processCandidate(
        candidate: ScreenshotMediaCandidate,
        preflight: Deferred<ScreenshotFeedbackOutcome>?
    ) {
            val uri = Uri.parse(candidate.contentUri)
            val captureKey = candidate.feedbackCaptureKey()
            val signalAtMillis = System.currentTimeMillis()
            val captureClock = ScreenshotCaptureClock.resolve(
                mediaDateTakenMillis = candidate.createdAtMillis,
                displayName = candidate.displayName,
                signalAtMillis = signalAtMillis
            )
            val latencyTrace = traceFor(
                captureKey = captureKey,
                capturedAtMillis = captureClock.capturedAtMillis,
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                signalAtMillis = signalAtMillis
            ).also { trace ->
                trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY)
            }
            val processingSignal = ScreenshotFeedbackSignal(
                captureKey = captureKey,
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                capturedAtMillis = captureClock.capturedAtMillis,
                signalAtMillis = signalAtMillis,
                open = {
                    openCandidateInput(candidate)
                        ?: error("无法读取截图 ${candidate.id}")
                },
                latencyTrace = latencyTrace
            )
            val resolvedPreflight = preflight ?: startPromptPreflight(processingSignal, captureClock)
            val preflightOutcome = resolvedPreflight.await()
            if (!ScreenshotCaptureAdmissionPolicy.mayRunFullPipeline(preflightOutcome)) {
                if (ScreenshotCaptureAdmissionPolicy.shouldMarkSeenWithoutProcessing(preflightOutcome)) {
                    preferences.markSeen(candidate.id)
                }
                captureOverlay.dismiss(captureKey)
                Log.i(
                    TAG,
                    "截图 ${candidate.id} 未获交易准入：$preflightOutcome；" +
                        "跳过私有复制、完整 OCR 与模型调用"
                )
                return
            }
            processingMutex.withLock {
                var captureFeedback: ScreenshotCaptureFeedback? = null
                latencyTrace.mark(ScreenshotCaptureLatencyStage.FULL_OCR_STARTED)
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
                    isLikelyTransaction = coordinator::isLikelyTransaction,
                    capture = { asset, ocr ->
                        val enrichment = aiEnrichment?.enrichWhenLocalUncertain(
                            captureKey = captureKey,
                            assetId = asset.assetId,
                            candidates = ocr,
                            openImage = openPrivateEvidence?.let { opener -> { opener(asset) } }
                        ) ?: ScreenshotAiEnrichmentResult(ocr)
                        coordinator.captureWithFeedback(
                            candidate = candidate,
                            recognizedCandidates = enrichment.candidates,
                            aiCandidate = enrichment.modelCandidate,
                            assetId = asset.assetId,
                            sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
                        ).also { captureFeedback = it }.decision
                    },
                    deleteExternal = {
                        deleteExternalScreenshot(uri)
                    }
                )
                latencyTrace.mark(ScreenshotCaptureLatencyStage.FULL_OCR_COMPLETED)
                when (result) {
                    is AutomaticImageIngestionResult.CopyFailed -> {
                        Log.e(TAG, "截图 ${candidate.id} 私有复制失败，未 OCR、未入账、未删除外部图片：${result.reason}")
                        captureOverlay.showFailure("无法保存截图证据：${result.reason}", captureKey)
                        return@withLock
                    }
                    is AutomaticImageIngestionResult.RecognitionFailed -> {
                        Log.e(TAG, "截图 ${candidate.id} 私有副本 OCR 失败，未入账、未删除外部图片：${result.reason}")
                        captureOverlay.showFailure("截图文字识别失败：${result.reason}", captureKey)
                        return@withLock
                    }
                    is AutomaticImageIngestionResult.Ignored -> {
                        Log.i(TAG, "截图 ${candidate.id} 已静默跳过；普通截图私有副本丢弃=${result.discarded}")
                        preferences.markSeen(candidate.id)
                        captureOverlay.dismiss(captureKey)
                    }
                    is AutomaticImageIngestionResult.Captured -> {
                        if (result.decision == ScreenshotCaptureDecision.IGNORED) {
                            preferences.markSeen(candidate.id)
                            captureOverlay.dismiss(captureKey)
                        } else {
                            val processingWasAttached =
                                preflightOutcome == ScreenshotFeedbackOutcome.PROMPTED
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
        const val TAG = "NanfengScreenshot"
        const val COLD_START_FILE_CATCH_UP_WINDOW_MILLIS = 5_000L
        const val COLD_START_FILE_STABILITY_DELAY_MILLIS = 80L
        const val TERMINAL_ATTACH_TIMEOUT_MILLIS = 7_000L
        const val SCAN_DIAGNOSTIC_INTERVAL_MS = 30_000L
        const val MEDIASTORE_CLOCK_SKEW_SECONDS = 2L
        const val MEDIASTORE_ITEM_READY_RETRY_DELAY_MS = 100L
        const val MEDIASTORE_ITEM_READY_RETRY_COUNT = 40
        const val AUTOMATIC_LEDGER_MAINTENANCE_DELAY_MILLIS = 10_000L
    }
}
