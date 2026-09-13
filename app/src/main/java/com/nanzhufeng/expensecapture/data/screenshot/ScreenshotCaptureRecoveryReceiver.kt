package com.nanzhufeng.expensecapture.data.screenshot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** 开机、解锁和应用更新后恢复常驻监听，并重建系统内容触发兜底。 */
class ScreenshotCaptureRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in supportedActions) {
            Log.i(TAG, "截图恢复广播到达：action=${intent.action}")
            ScreenshotCaptureTriggerScheduler.reconcileDesiredState(context.applicationContext)
            ScreenshotCaptureForegroundService.startIfEnabled(context.applicationContext)
        }
    }

    private companion object {
        const val TAG = "NanfengScreenshot"
        val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_USER_UNLOCKED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
