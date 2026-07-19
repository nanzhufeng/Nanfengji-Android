package com.nanzhufeng.expensecapture.data.screenshot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 开机、解锁和应用更新后恢复常驻监听，并重建系统内容触发兜底。 */
class ScreenshotCaptureRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in supportedActions) {
            ScreenshotCaptureTriggerScheduler.reconcileDesiredState(context.applicationContext)
            ScreenshotCaptureForegroundService.startIfEnabled(context.applicationContext)
        }
    }

    private companion object {
        val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_USER_UNLOCKED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
