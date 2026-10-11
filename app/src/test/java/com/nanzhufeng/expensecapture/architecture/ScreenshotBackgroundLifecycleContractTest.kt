package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotBackgroundLifecycleContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun `media store changes wake screenshot capture without opening the app`() {
        val scheduler = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureTriggerScheduler.kt"
        ).readText()
        val job = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureJobService.kt"
        ).readText()

        assertTrue(scheduler.contains("JobInfo.TriggerContentUri"))
        assertTrue(scheduler.contains("MediaStore.Images.Media.EXTERNAL_CONTENT_URI"))
        assertTrue(scheduler.contains("MediaStore.VOLUME_EXTERNAL_PRIMARY"))
        assertTrue(scheduler.contains("mediaStoreTriggerUris"))
        assertTrue(scheduler.contains("contentTriggerSpecMatches"))
        assertTrue(scheduler.contains("contentJobIds.forEach(scheduler::cancel)"))
        val manager = sourceRoot.resolve(
            "data/screenshot/ScreenshotAutoCaptureManager.kt"
        ).readText()
        assertTrue(manager.contains("MediaStore.Images.Media.IS_PENDING"))
        assertTrue(manager.contains("awaitPublishedCandidate"))
        assertTrue(manager.contains("ScreenshotMediaReadinessPolicy.isReady"))
        assertTrue(job.contains("ScreenshotContentJobRuntime.tryAcquire"))
        assertTrue(job.contains("rearmAfterProcessing"))
        assertTrue(job.contains("enqueueSystemMediaSignal"))
        assertFalse(job.contains("runningJob"))
        assertFalse(job.contains("return true"))
        assertFalse(job.contains("rearmBeforeProcessing"))
        assertTrue(manager.contains("handleSystemMediaSignal"))
        assertTrue(manager.contains("fun enqueueSystemMediaSignal"))
        assertTrue(manager.contains("catchUpRecentScreenshotFiles"))
        assertTrue(manager.contains("ScreenshotWatchPaths.recentScreenshotFiles"))
        assertTrue(manager.contains("冷启动补扫截图文件"))
        val discovery = manager.substringAfter("private fun discoverAndClaimCandidates()")
            .substringBefore("private suspend fun enqueueModelCandidate")
        val processing = manager.substringAfter("private suspend fun processCandidate")
            .substringBefore("private fun queryCandidate")
        assertFalse(discovery.contains("revalidateAutomaticLedger"))
        assertFalse(discovery.contains("ingestion.runAutomatic"))
        assertTrue(processing.contains("ingestion.runAutomatic"))
        assertTrue(processing.contains("modelFirst = true"))
        assertTrue(processing.contains("LOCAL_OCR_DISABLED"))
        assertFalse(processing.contains("ImageTextRecognizer"))
        assertFalse(processing.contains("ScreenshotFeedbackCoordinator"))
        assertFalse(processing.contains("onProcessingStarted ="))
        assertTrue(manager.contains("inFlightCandidateIds"))
        assertTrue(manager.contains("scheduleAutomaticLedgerRevalidation"))
        assertTrue(manager.contains("processingMutex.withLock"))
        assertTrue(manager.contains("preferences.discoveryQueryAfterMillis()"))
        assertTrue(manager.contains("preferences.advanceDiscoveryCursor"))
        assertFalse(manager.contains("listAfter(settings.watermarkMillis)"))
        val itemSignal = manager.substringAfter("private suspend fun handleMediaStoreChange")
            .substringBefore("private suspend fun awaitPublishedCandidate")
        assertFalse(itemSignal.contains("listAfter("))
        assertTrue(itemSignal.contains("awaitPublishedCandidate(itemUri)"))
        assertTrue(itemSignal.contains("inFlightCandidateIds.add(candidate.id)"))
        assertTrue(itemSignal.contains("sourceAppAccess.admissionAt(clock.capturedAtMillis)"))
        assertTrue(itemSignal.contains("earlyProcessingAttached = captureOverlay.showProcessingNowAndAwait"))
        assertTrue(itemSignal.indexOf("earlyProcessingAttached = captureOverlay.showProcessingNowAndAwait") < itemSignal.indexOf("awaitPublishedCandidate(itemUri)"))
        assertTrue(itemSignal.contains("enqueueClaimedDirectCandidate(candidate, sourceAdmission, earlyProcessingAttached)"))
        assertFalse(manager.contains("startPromptPreflight"))
        assertFalse(manager.contains("ImageTextRecognizer"))
        assertTrue(manager.contains("ScreenshotMediaSignalRoutingPolicy.requiresReconcile"))
        val observerStart = manager.substringAfter("fun startObserving")
            .substringBefore("private fun requestReconcile")
        assertTrue(observerStart.substringAfter("if (!observing)").contains("requestReconcile()"))
    }

    @Test
    fun `content uri wake job is high priority while screenshot foreground service is active`() {
        val scheduler = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureTriggerScheduler.kt"
        ).readText()

        assertTrue(scheduler.contains("setImportantWhileForeground(true)"))
        assertTrue(scheduler.contains("JobInfo.PRIORITY_HIGH"))
        assertTrue(scheduler.contains("Build.VERSION_CODES.TIRAMISU"))
    }

    @Test
    fun `persisted health job rearms lost content listeners and catches up from watermark`() {
        val scheduler = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureTriggerScheduler.kt"
        ).readText()
        val health = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureHealthJobService.kt"
        ).readText()

        assertTrue(scheduler.contains("setPersisted(true)"))
        assertTrue(scheduler.contains("setPeriodic(HEALTH_CHECK_INTERVAL_MS)"))
        assertTrue(health.contains("ScreenshotCaptureTriggerScheduler.ensureScheduled"))
        assertTrue(health.contains("screenshotAutoCaptureManager.reconcileNow"))
        assertTrue(health.contains("closeExpiredPipelineAudits"))
    }

    @Test
    fun `boot and package replacement restore primary listener and fallback jobs`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val receiver = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureRecoveryReceiver.kt"
        ).readText()

        assertTrue(manifest.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
        assertTrue(manifest.contains("ScreenshotCaptureRecoveryReceiver"))
        assertTrue(manifest.contains("android.intent.action.BOOT_COMPLETED"))
        assertTrue(manifest.contains("android.intent.action.USER_UNLOCKED"))
        assertTrue(manifest.contains("android.intent.action.MY_PACKAGE_REPLACED"))
        assertFalse(manifest.contains("com.nanzhufeng.expensecapture.action.RECONCILE_SCREENSHOT_CAPTURE"))
        assertFalse(receiver.contains("ACTION_RECONCILE_SCREENSHOT_CAPTURE"))
        assertTrue(receiver.contains("截图恢复广播到达"))
        assertTrue(receiver.contains("ScreenshotCaptureTriggerScheduler.reconcileDesiredState"))
        assertTrue(receiver.contains("ScreenshotCaptureForegroundService.startIfEnabled"))
    }

    @Test
    fun `special use foreground listener is primary and data sync service never returns`() {
        val application = sourceRoot.resolve("ExpenseCaptureApplication.kt").readText()
        val activity = sourceRoot.resolve("MainActivity.kt").readText()
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val service = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureForegroundService.kt"
        ).readText()

        assertTrue(application.contains("ScreenshotCaptureForegroundService.startIfEnabled"))
        assertTrue(activity.contains("ScreenshotCaptureForegroundService.startIfEnabled"))
        assertTrue(manifest.contains("ScreenshotCaptureForegroundService"))
        assertTrue(manifest.contains("android:process=\":screenshot_capture\""))
        assertTrue(manifest.contains("android:foregroundServiceType=\"specialUse\""))
        assertTrue(manifest.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
        assertTrue(service.contains("START_STICKY"))
        assertTrue(service.contains("startObserving"))
        assertFalse(service.contains("ScreenshotCaptureRuntimeLease"))
        assertFalse(service.contains("runtimeLease.start()"))
        assertFalse(service.contains("runtimeLease.close()"))
        assertFalse(manifest.contains("android.permission.WAKE_LOCK"))
        assertFalse(
            sourceRoot.resolve("data/screenshot/ScreenshotActiveScreenRuntimeGuard.kt").exists()
        )
        assertTrue(application.contains("enableMultiInstanceInvalidation()"))
        assertTrue(application.contains("if (screenshotCaptureProcess) return"))
        assertTrue(application.contains("Application.getProcessName()"))
        assertTrue(application.contains("MlKit.initialize(applicationContext)"))
        assertFalse(service.contains("ScreenshotCaptureTriggerScheduler.ensureScheduled"))
        assertTrue(application.contains("ScreenshotCaptureForegroundService.startIfEnabled"))
        assertFalse(
            application.substringAfter("HistoricalEvidenceBackfillScheduler.ensureScheduled")
                .contains("ScreenshotCaptureTriggerScheduler.reconcileDesiredState")
        )
        assertFalse(manifest.contains("android:foregroundServiceType=\"dataSync\""))
        assertFalse(sourceRoot.resolve("data/screenshot/ScreenshotAutoCaptureService.kt").exists())
    }

    @Test
    fun `screenshot foreground service does not initialize local ocr`() {
        val service = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureForegroundService.kt"
        ).readText()

        assertFalse(service.contains("ImageTextRecognizer"))
        assertFalse(service.contains("warmPromptPreflightRecognizer"))
    }

    @Test
    fun `every system wake path heals the primary listener without activity`() {
        val job = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureJobService.kt"
        ).readText()
        val health = sourceRoot.resolve(
            "data/screenshot/ScreenshotCaptureHealthJobService.kt"
        ).readText()

        assertTrue(job.contains("ScreenshotCaptureForegroundService.startIfEnabled(this)"))
        assertTrue(job.contains("enqueueSystemMediaSignal"))
        assertTrue(health.contains("ScreenshotCaptureForegroundService.startIfEnabled(this)"))
        assertTrue(health.contains("screenshotAutoCaptureManager.reconcileNow"))
    }

    @Test
    fun `retired screenshot background setup is not exposed by current settings`() {
        val support = sourceRoot.resolve(
            "data/screenshot/ScreenshotBackgroundStartupSupport.kt"
        ).readText()
        val settings = sourceRoot.resolve("ui/settings/SettingsSourceScreen.kt").readText()
        val activity = sourceRoot.resolve("MainActivity.kt").readText()

        assertTrue(support.contains("否则进程被回收后，截图会等到打开 App 才处理"))
        assertTrue(support.contains("按钮会优先打开自启动页"))
        assertTrue(support.contains("进入“耗电管理”允许后台运行"))
        assertFalse(settings.contains("backgroundStartupGuidance.required"))
        assertFalse(settings.contains("onOpenScreenshotBackgroundSettings"))
        // The legacy diagnostic panel retains this helper; the default settings must not expose it.
        assertTrue(activity.contains("ScreenshotBackgroundStartupSupport.openSystemSettings"))
    }

    @Test
    fun `release device QA distinguishes ordinary background from explicit ColorOS stop`() {
        val projectRules = File("../docs/legacy-screenshot-device-qa.md").readText()

        assertTrue(projectRules.contains("cmd activity stop-app com.nanzhufeng.expensecapture"))
        assertTrue(projectRules.contains("不能等同于普通系统回收"))
        assertTrue(projectRules.contains("后台服务存活验收"))
        assertTrue(projectRules.contains("冷进程系统 Job 唤醒验收"))
        assertFalse(projectRules.contains("`am kill com.nanzhufeng.expensecapture`"))
        assertTrue(projectRules.contains("正式 Release"))
        assertFalse(projectRules.contains("run-as com.nanzhufeng.expensecapture kill -9 <pid>"))
        assertTrue(projectRules.contains("严禁用 `am force-stop`"))
        assertTrue(projectRules.contains("stopped=false"))
    }

    @Test
    fun `background prompt survives notification permission race`() {
        val presenter = sourceRoot.resolve(
            "ui/capture/review/CaptureReviewPromptPresenter.kt"
        ).readText()

        assertTrue(presenter.contains("catch (_: SecurityException)"))
    }

    @Test
    fun `independent screenshot process reads the latest AI configuration from the main process`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val settings = sourceRoot.resolve("data/ai/SecureScreenshotAiSettings.kt").readText()
        val provider = sourceRoot.resolve("data/ai/ScreenshotAiSettingsProvider.kt").readText()
        val coordinator = sourceRoot.resolve("data/ai/ScreenshotAiEnrichmentCoordinator.kt").readText()

        assertTrue(manifest.contains(".data.ai.ScreenshotAiSettingsProvider"))
        assertTrue(manifest.contains("${'$'}{applicationId}.screenshot-ai-settings"))
        assertTrue(manifest.contains("android:exported=\"false\""))
        assertTrue(settings.contains("Application.getProcessName()"))
        assertTrue(settings.contains("ScreenshotAiSettingsProvider.requestSnapshot"))
        assertTrue(provider.contains("默认进程是 AI 配置与 Keystore 密钥的唯一读取所有者"))
        assertTrue(provider.contains("METHOD_SNAPSHOT"))
        assertTrue(coordinator.contains("settings.captureSnapshot(it)"))
        assertFalse(coordinator.contains("CONFIG_BRIDGE_UNAVAILABLE"))
        assertTrue(coordinator.contains("ScreenshotAiProviderRouting.providersFor(ScreenshotAiTask.SCREENSHOT_IMPORT)"))
        assertFalse(coordinator.contains(".map(settings::config)"))
    }

    @Test
    fun `model screenshots never bypass correction learning at the final save gate`() {
        val mutations = sourceRoot.resolve(
            "data/repository/RoomLedgerMutationService.kt"
        ).readText()
        val coordinator = sourceRoot.resolve(
            "data/screenshot/ScreenshotEvidenceCoordinator.kt"
        ).readText()

        assertFalse(mutations.contains("if (event.modelAuthoritative) return PersonalCategoryApplication"))
        assertTrue(mutations.contains("resolvePersonalCategoryPreference(event, it, knownCorrections, catalog)"))
        assertTrue(coordinator.contains("reconciledAfterWrite"))
        assertTrue(coordinator.contains("persistence.reconcileLinkedAutomaticCategory(linkedEvidence, preference)"))
    }

    @Test
    fun `automatic deletion requests broad all files access only after the user enables it`() {
        val activity = sourceRoot.resolve("MainActivity.kt").readText()
        val manager = sourceRoot.resolve(
            "data/screenshot/ScreenshotAutoCaptureManager.kt"
        ).readText()
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertTrue(activity.contains("screenshotImagePermissionForCurrentSdk"))
        assertTrue(activity.contains("READ_EXTERNAL_STORAGE"))
        assertTrue(manifest.contains("MANAGE_EXTERNAL_STORAGE"))
        assertTrue(activity.contains("ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION"))
        assertTrue(manager.contains("hasAllFilesAccess()"))
        assertTrue(manager.contains("Build.VERSION.SDK_INT >= Build.VERSION_CODES.R"))
    }
}
