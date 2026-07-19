package com.nanzhufeng.expensecapture.data.screenshot

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class ScreenshotCaptureSettings(
    val enabled: Boolean = false,
    val watermarkMillis: Long = 0L
)

class SharedPreferencesScreenshotCapturePreferences internal constructor(
    private val preferences: SharedPreferences
) {
    constructor(context: Context) : this(context.getSharedPreferences(NAME, Context.MODE_PRIVATE))
    private val mutableSettings = MutableStateFlow(readSettings())
    val settings: StateFlow<ScreenshotCaptureSettings> = mutableSettings

    fun enable(nowMillis: Long) {
        val settings = ScreenshotCaptureSettings(enabled = true, watermarkMillis = nowMillis)
        preferences.edit().putBoolean(ENABLED, true).putBoolean(DESIRED_ENABLED, true)
            .putLong(WATERMARK, nowMillis).putStringSet(SEEN_IDS, emptySet()).apply()
        mutableSettings.value = settings
    }

    fun disable() {
        preferences.edit().putBoolean(ENABLED, false).putBoolean(DESIRED_ENABLED, false)
            .putStringSet(SEEN_IDS, emptySet()).apply()
        mutableSettings.value = mutableSettings.value.copy(enabled = false)
    }

    fun seenIds(): Set<Long> = preferences.getStringSet(SEEN_IDS, emptySet()).orEmpty().mapNotNull(String::toLongOrNull).toSet()

    fun markSeen(id: Long) {
        val ids = (seenIds() + id).toList().takeLast(MAX_SEEN).map(Long::toString).toSet()
        preferences.edit().putStringSet(SEEN_IDS, ids).apply()
    }

    fun desiredEnabled(): Boolean = preferences.getBoolean(
        DESIRED_ENABLED,
        preferences.getBoolean(ENABLED, false)
    )

    /** 恢复只写用户意愿，新设备实际能力必须重新授权后计算。 */
    fun replaceDesiredEnabled(desired: Boolean): Boolean {
        val committed = preferences.edit()
            .putBoolean(DESIRED_ENABLED, desired)
            .putBoolean(ENABLED, false)
            .putLong(WATERMARK, 0L)
            .putStringSet(SEEN_IDS, emptySet())
            .commit()
        if (committed) {
            mutableSettings.value = ScreenshotCaptureSettings(enabled = false, watermarkMillis = 0L)
        }
        return committed
    }

    private fun readSettings() = ScreenshotCaptureSettings(preferences.getBoolean(ENABLED, false), preferences.getLong(WATERMARK, 0L))

    private companion object {
        const val NAME = "screenshot_capture"
        const val ENABLED = "enabled"
        const val DESIRED_ENABLED = "desired_enabled"
        const val WATERMARK = "watermark"
        const val SEEN_IDS = "seen_ids"
        const val MAX_SEEN = 200
    }
}
