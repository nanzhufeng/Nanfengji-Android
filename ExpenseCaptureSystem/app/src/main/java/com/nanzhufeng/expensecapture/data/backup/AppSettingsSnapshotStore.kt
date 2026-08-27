package com.nanzhufeng.expensecapture.data.backup

import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupStore
import com.nanzhufeng.expensecapture.data.screenshot.SharedPreferencesScreenshotCapturePreferences

/** Task 7 会把该接口接到三个 SharedPreferences store；本层不读取设备临时状态。 */
interface AppSettingsSnapshotStore {
    fun read(): AppSettingsSnapshot

    /** 替换可迁移设置；实现必须同步返回持久化是否成功。 */
    fun replace(snapshot: AppSettingsSnapshot): Boolean
}

class SharedPreferencesAppSettingsSnapshotStore(
    private val screenshotPreferences: SharedPreferencesScreenshotCapturePreferences,
    private val notificationStore: NotificationSourceSetupStore
) : AppSettingsSnapshotStore {
    override fun read() = AppSettingsSnapshot(
        screenshotCaptureDesiredEnabled = screenshotPreferences.desiredEnabled(),
        guidedPlatformIds = notificationStore.readGuidedPlatformIds()
    )

    override fun replace(snapshot: AppSettingsSnapshot): Boolean {
        if (!screenshotPreferences.replaceDesiredEnabled(snapshot.screenshotCaptureDesiredEnabled)) return false
        return notificationStore.replaceGuidedPlatformIds(snapshot.guidedPlatformIds)
    }
}
