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
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
    fun shouldDelete(decision: ScreenshotCaptureDecision, hasAllFilesAccess: Boolean): Boolean =
        hasAllFilesAccess && decision in setOf(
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
        hasAllFilesAccess: Boolean,
        terminalAttached: Boolean
    ): Boolean = terminalAttached &&
        ScreenshotCaptureStoragePolicy.shouldDelete(decision, hasAllFilesAccess)
}

class ScreenshotAutoCaptureManager(
    private val context: Context,
    private val preferences: SharedPreferencesScreenshotCapturePreferences,
    private val coordinator: ScreenshotEvidenceCoordinator,
    private val ingestion: ImageEvidenceIngestion,
    private val reviewPromptPresenter: CaptureReviewPromptSink? = null
) {
    private val reconcileMutex = Mutex()
    private var lastScanDiagnosticAt = 0L
    private var reconcileRequest: (() -> Unit)? = null
    private var automaticLedgerRevalidated = false
    private val captureOverlay = ScreenshotCaptureOverlay(context)
    private val feedbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val feedbackCoordinator = ScreenshotFeedbackCoordinator(
        probe = { signal ->
            ImageTextRecognizer.recognizePromptPreflightCandidatesFromInput(signal.open).also { candidates ->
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
            captureOverlay.showProcessingAtAndAwait(signal, presentationAtMillis, deadlineMillis)
        },
        onProbeFailure = { signal, error ->
            Log.w(
                TAG,
                "截图提示预判失败：${signal.captureKey}，来源=${signal.source}，" +
                    "类型=${error::class.java.simpleName}，原因=${error.message.orEmpty()}",
                error
            )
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
                try {
                    handleMediaStoreChange(uri, signalAtMillis)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w(TAG, "MediaStore 截图反馈处理失败：$uri", error)
                } finally {
                    requestReconcile()
                }
            }
        }
    }
    private var observing = false

    val enabled: Boolean
        get() = preferences.settings.value.enabled

    fun enable() {
        preferences.enable(System.currentTimeMillis())
    }

    fun disable() {
        preferences.disable()
        stopObserving()
    }

    fun stopObserving() {
        if (observing) context.contentResolver.unregisterContentObserver(observer)
        observing = false
        screenshotFileObservers.forEach { it.stopWatching() }
        screenshotFileObservers = emptyList()
        reconcileRequest = null
        feedbackCoordinator.clear()
        feedbackScope.coroutineContext.cancelChildren()
    }

    suspend fun reconcileNow() {
        reconcileMutex.withLock {
            reconcile()
        }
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
        signals.forEach { uri ->
            runCatching { handleMediaStoreChange(uri, signalAtMillis) }
                .onFailure { error -> Log.w(TAG, "系统截图 URI 预判失败：$uri", error) }
        }
        reconcileNow()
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
        }
        requestReconcile()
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
        feedbackScope.launch {
            val outcome = feedbackCoordinator.submit(
                ScreenshotFeedbackSignal(
                    captureKey = captureKey,
                    source = ScreenshotFeedbackSource.FILE_COMPLETED,
                    capturedAtMillis = captureClock.capturedAtMillis,
                    signalAtMillis = signalAtMillis,
                    open = screenshotFile::inputStream
                )
            )
            Log.i(
                TAG,
                "文件截图反馈完成：${screenshotFile.name}，时钟=${captureClock.source}，结果=$outcome，" +
                    "截图后=${System.currentTimeMillis() - captureClock.capturedAtMillis}ms"
            )
            // OPPO 会先完成文件写入、延后登记 MediaStore；预判完成后主动请求登记和最终录入。
            MediaScannerConnection.scanFile(
                context,
                arrayOf(screenshotFile.absolutePath),
                null
            ) { _, _ -> requestReconcile() }
            requestReconcile()
        }
    }

    private suspend fun handleMediaStoreChange(uri: Uri?, signalAtMillis: Long) {
        val settings = preferences.settings.value
        if (!settings.enabled || !hasFullImageAccess()) return

        val itemUri = uri?.takeIf { it.lastPathSegment?.toLongOrNull() != null }
        val candidate = if (itemUri != null) {
            // OPPO/Android 会先公布 IS_PENDING 行，再完成图片写入。未发布的图片不能交给
            // 反馈状态机，否则一次“文件尚不可读”会污染同名截图的后续完成信号。
            awaitPublishedCandidate(itemUri)
        } else {
            listAfter(settings.watermarkMillis)
                .asReversed()
                .firstOrNull { item ->
                    ScreenshotCandidatePolicy.eligibleAfter(
                        candidate = item,
                        watermarkMillis = settings.watermarkMillis,
                        seenIds = preferences.seenIds()
                    )
                }
        } ?: return

        if (candidate.relativePath !in ScreenshotWatchPaths.mediaStoreRelativeDirectories()) return
        if (candidate.id in preferences.seenIds()) return

        val captureClock = ScreenshotCaptureClock.resolve(
            mediaDateTakenMillis = candidate.createdAtMillis,
            displayName = candidate.displayName,
            signalAtMillis = signalAtMillis
        )
        val outcome = feedbackCoordinator.submit(
            ScreenshotFeedbackSignal(
                captureKey = candidate.feedbackCaptureKey(),
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                capturedAtMillis = captureClock.capturedAtMillis,
                signalAtMillis = signalAtMillis,
                open = {
                    context.contentResolver.openInputStream(Uri.parse(candidate.contentUri))
                        ?: error("无法读取截图 ${candidate.id}")
                }
            )
        )
        Log.i(
            TAG,
            "媒体截图反馈完成：${candidate.feedbackCaptureKey()}，时钟=${captureClock.source}，结果=$outcome，" +
                "截图后=${System.currentTimeMillis() - captureClock.capturedAtMillis}ms"
        )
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

    private suspend fun reconcile() {
        val settings = preferences.settings.value
        if (!settings.enabled || !hasFullImageAccess()) {
            return
        }
        if (!automaticLedgerRevalidated) {
            coordinator.revalidateAutomaticLedger()
            automaticLedgerRevalidated = true
        }
        val mediaCandidates = listAfter(settings.watermarkMillis)
        val eligibleCandidates = mediaCandidates
            .filter { ScreenshotCandidatePolicy.eligibleAfter(it, settings.watermarkMillis, preferences.seenIds()) }
        if (eligibleCandidates.isNotEmpty()) {
            Log.i(TAG, "发现 ${eligibleCandidates.size} 张新截图：${eligibleCandidates.joinToString { "${it.id}@${it.relativePath}" }}")
        }
        eligibleCandidates.forEach { candidate ->
            val uri = Uri.parse(candidate.contentUri)
            val captureKey = candidate.feedbackCaptureKey()
            val signalAtMillis = System.currentTimeMillis()
            val captureClock = ScreenshotCaptureClock.resolve(
                mediaDateTakenMillis = candidate.createdAtMillis,
                displayName = candidate.displayName,
                signalAtMillis = signalAtMillis
            )
            val processingSignal = ScreenshotFeedbackSignal(
                captureKey = captureKey,
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                capturedAtMillis = captureClock.capturedAtMillis,
                signalAtMillis = signalAtMillis,
                open = {
                    context.contentResolver.openInputStream(uri)
                        ?: error("无法读取截图 ${candidate.id}")
                }
            )
            Log.i(
                TAG,
                "补扫发现截图并进入快速提示：$captureKey，" +
                    "截图后=${signalAtMillis - captureClock.capturedAtMillis}ms"
            )
            val preflightOutcome = feedbackCoordinator.submit(processingSignal)
            Log.i(
                TAG,
                "补扫快速提示完成：$captureKey，结果=$preflightOutcome，" +
                    "截图后=${System.currentTimeMillis() - captureClock.capturedAtMillis}ms"
            )
            val processingRequested = AtomicBoolean(false)
            val processingAttached = CompletableDeferred<Boolean>()
            fun ensureProcessingFeedback() {
                if (!processingRequested.compareAndSet(false, true)) return
                feedbackScope.launch {
                    processingAttached.complete(
                        captureOverlay.showProcessingNowAndAwait(processingSignal)
                    )
                }
            }
            try {
                var captureFeedback: ScreenshotCaptureFeedback? = null
                val result = ingestion.runAutomatic(
                    input = EvidenceInput(
                        open = {
                            context.contentResolver.openInputStream(uri)
                                ?: error("无法读取截图 ${candidate.id}")
                        },
                        mimeType = context.contentResolver.getType(uri) ?: "image/png",
                        source = EvidenceAssetSource.AUTO_SCREENSHOT,
                        capturedAt = candidate.createdAtMillis
                    ),
                    // 外部截图只能在用户真正看见终态后删除；否则提示挂载失败会把
                    // 同一截图永久吞掉，后续扫描也无法恢复。
                    hasAllFilesAccess = false,
                    onProcessingStarted = ::ensureProcessingFeedback,
                    isLikelyTransaction = coordinator::isLikelyTransaction,
                    capture = { asset, ocr ->
                        coordinator.captureWithFeedback(
                            candidate = candidate,
                            recognizedCandidates = ocr,
                            assetId = asset.assetId,
                            sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
                        ).also { captureFeedback = it }.decision
                    },
                    deleteExternal = {
                        context.contentResolver.delete(uri, null, null) > 0
                    }
                )
                when (result) {
                    is AutomaticImageIngestionResult.CopyFailed -> {
                        Log.e(TAG, "截图 ${candidate.id} 私有复制失败，未 OCR、未入账、未删除外部图片：${result.reason}")
                        captureOverlay.showFailure("无法保存截图证据：${result.reason}", captureKey)
                        return@forEach
                    }
                    is AutomaticImageIngestionResult.RecognitionFailed -> {
                        Log.e(TAG, "截图 ${candidate.id} 私有副本 OCR 失败，未入账、未删除外部图片：${result.reason}")
                        captureOverlay.showFailure("截图文字识别失败：${result.reason}", captureKey)
                        return@forEach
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
                            ensureProcessingFeedback()
                            val processingWasAttached =
                                withTimeoutOrNull(FEEDBACK_ATTACH_TIMEOUT_MILLIS) {
                                    processingAttached.await()
                                } ?: false
                            val terminalAttached =
                                withTimeoutOrNull(FEEDBACK_ATTACH_TIMEOUT_MILLIS) {
                                    captureOverlay.showAndAwait(
                                        result.decision,
                                        captureFeedback?.userFacingReason,
                                        captureKey
                                    )
                                } ?: false
                            val externalDeleted = if (
                                ScreenshotCaptureCommitPolicy.shouldDeleteExternal(
                                    decision = result.decision,
                                    hasAllFilesAccess = hasAllFilesAccess(),
                                    terminalAttached = terminalAttached
                                )
                            ) {
                                context.contentResolver.delete(uri, null, null) > 0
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
                                reviewPromptPresenter?.present(
                                    taskKey = requireNotNull(captureFeedback?.reviewTaskKey),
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
            } finally {
                feedbackCoordinator.finish(captureKey)
            }
        }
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
                }
            )
        }
    }

    private fun listAfter(watermark: Long): List<ScreenshotMediaCandidate> {
        val projection = mediaCandidateProjection()
        val result = mutableListOf<ScreenshotMediaCandidate>()
        var matchingRowCount = 0
        var latestCapturedAt = 0L
        val relativePaths = ScreenshotWatchPaths.mediaStoreRelativeDirectories()
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} IN (${relativePaths.joinToString(",") { "?" }}) " +
            "AND ${MediaStore.Images.Media.DATE_ADDED} >= ?"
        val selectionArgs = relativePaths + ((watermark / 1000L) - MEDIASTORE_CLOCK_SKEW_SECONDS).toString()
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
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val capturedAt = cursor.getLong(takenIndex).takeIf { it > 0 } ?: cursor.getLong(addedIndex) * 1000
                matchingRowCount += 1
                latestCapturedAt = maxOf(latestCapturedAt, capturedAt)
                if (capturedAt > watermark) {
                    result += ScreenshotMediaCandidate(
                        id = id,
                        contentUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            .buildUpon()
                            .appendPath(id.toString())
                            .build()
                            .toString(),
                        relativePath = cursor.getString(pathIndex).orEmpty(),
                        createdAtMillis = capturedAt,
                        displayName = cursor.getString(displayNameIndex)
                    )
                }
            }
        }
        val now = System.currentTimeMillis()
        if (now - lastScanDiagnosticAt >= SCAN_DIAGNOSTIC_INTERVAL_MS) {
            Log.i(TAG, "MediaStore 扫描：匹配路径=$matchingRowCount，最新时间=$latestCapturedAt，水位线=$watermark，候选=${result.size}")
            lastScanDiagnosticAt = now
        }
        return result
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

    private fun hasFullImageAccess(): Boolean = if (Build.VERSION.SDK_INT >= 33) {
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
    } else ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    private companion object {
        const val TAG = "NanfengScreenshot"
        const val COLD_START_FILE_CATCH_UP_WINDOW_MILLIS = 5_000L
        const val COLD_START_FILE_STABILITY_DELAY_MILLIS = 80L
        const val FEEDBACK_ATTACH_TIMEOUT_MILLIS = 7_000L
        const val SCAN_DIAGNOSTIC_INTERVAL_MS = 30_000L
        const val MEDIASTORE_CLOCK_SKEW_SECONDS = 2L
        const val MEDIASTORE_ITEM_READY_RETRY_DELAY_MS = 100L
        const val MEDIASTORE_ITEM_READY_RETRY_COUNT = 40
    }
}
