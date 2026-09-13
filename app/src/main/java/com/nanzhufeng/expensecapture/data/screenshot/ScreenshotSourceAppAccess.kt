package com.nanzhufeng.expensecapture.data.screenshot

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings

/** 在截图时间点查询系统窗口归属。无权限、无事件或来源不唯一时一律不自动收录。 */
internal enum class ScreenshotSourceAdmission {
    ALLOW,
    REJECT,
    /** 使用情况访问可用，但系统没有留下可归因给单一应用的窗口事件。 */
    INDETERMINATE,
    /** 用户还未授权读取窗口归属；保留截图等待授权后重扫，不能写入已处理游标。 */
    DEFER_UNTIL_ACCESS_GRANTED
}

internal class ScreenshotSourceAppAccess(private val context: Context) {
    fun isGranted(): Boolean = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun allowsAt(capturedAtMillis: Long): Boolean = admissionAt(capturedAtMillis) == ScreenshotSourceAdmission.ALLOW

    fun admissionAt(capturedAtMillis: Long): ScreenshotSourceAdmission {
        if (!isGranted()) return ScreenshotSourceAdmission.DEFER_UNTIL_ACCESS_GRANTED
        if (capturedAtMillis <= 0L || capturedAtMillis > System.currentTimeMillis()) return ScreenshotSourceAdmission.REJECT
        return runCatching {
            val manager = context.getSystemService(UsageStatsManager::class.java)
                ?: return ScreenshotSourceAdmission.INDETERMINATE
            // 截图提示位于调用模型之前，不能为确认来源扫描一天的使用记录；那会把
            // “正在识别”拖到截图发生数秒之后。这里只读取截图时刻附近的前台切换，
            // 即当前前台应用和 ColorOS 的短截图过渡，不做跨时段交叉推断。
            val events = manager.queryEvents(
                (capturedAtMillis - LOOKBACK_MILLIS).coerceAtLeast(0L),
                capturedAtMillis + SYSTEM_TRANSITION_GRACE_MILLIS
            )
                ?: return ScreenshotSourceAdmission.INDETERMINATE
            val timeline = ScreenshotForegroundTimeline()
            val event = UsageEvents.Event()
            val interruptedAllowedPackages = linkedSetOf<String>()
            var systemScreenshotTransitionObserved = false
            var competingForegroundObserved = false
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val packageName = event.packageName.orEmpty()
                val nearScreenshot = event.timeStamp in
                    (capturedAtMillis - SYSTEM_TRANSITION_GRACE_MILLIS)..
                    (capturedAtMillis + SYSTEM_TRANSITION_GRACE_MILLIS)
                // A post-capture ordinary activity switch belongs to the next screen, not to
                // this screenshot.  Its only useful signal is the vendor's short screenshot
                // transition (or the just-interrupted allowed application).
                val afterCapture = event.timeStamp > capturedAtMillis
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (!afterCapture) {
                            timeline.resumed(packageName, event.className.orEmpty())
                        }
                        if (nearScreenshot) {
                            if (packageName in SYSTEM_SCREENSHOT_TRANSITION_PACKAGES) {
                                systemScreenshotTransitionObserved = true
                            } else if (!afterCapture && !ScreenshotSourceAppPolicy.allows(packageName)) {
                                competingForegroundObserved = true
                            }
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                        if (!afterCapture) {
                            timeline.paused(packageName, event.className.orEmpty())
                        }
                        if (nearScreenshot && ScreenshotSourceAppPolicy.allows(packageName)) {
                            interruptedAllowedPackages += packageName
                        }
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN -> timeline.clear()
                }
            }
            val source = timeline.sourcePackage()
            when {
                source != context.packageName && ScreenshotSourceAppPolicy.allows(source) ->
                    ScreenshotSourceAdmission.ALLOW
                systemScreenshotTransitionObserved &&
                    !competingForegroundObserved &&
                    interruptedAllowedPackages.size == 1 -> ScreenshotSourceAdmission.ALLOW
                competingForegroundObserved -> ScreenshotSourceAdmission.REJECT
                source != null && source != context.packageName -> ScreenshotSourceAdmission.REJECT
                else -> ScreenshotSourceAdmission.INDETERMINATE
            }
        }.getOrDefault(ScreenshotSourceAdmission.INDETERMINATE)
    }

    fun openSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private companion object {
        const val LOOKBACK_MILLIS = 10_000L
        const val SYSTEM_TRANSITION_GRACE_MILLIS = 1_500L
        val SYSTEM_SCREENSHOT_TRANSITION_PACKAGES = setOf(
            "com.android.launcher",
            "com.oplus.screenshot",
            "com.android.systemui"
        )
    }
}
