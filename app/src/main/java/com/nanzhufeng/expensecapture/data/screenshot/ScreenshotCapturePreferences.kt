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
    private val seenLock = Any()
    private var seenOrder = ScreenshotSeenHistory.decode(
        encodedOrder = preferences.getString(SEEN_ID_ORDER, null),
        legacyIds = readLegacySeenIds()
    )
    val settings: StateFlow<ScreenshotCaptureSettings> = mutableSettings

    fun enable(nowMillis: Long) {
        val settings = ScreenshotCaptureSettings(enabled = true, watermarkMillis = nowMillis)
        synchronized(seenLock) { seenOrder = emptyList() }
        preferences.edit().putBoolean(ENABLED, true).putBoolean(DESIRED_ENABLED, true)
            .putLong(WATERMARK, nowMillis).putStringSet(SEEN_IDS, emptySet())
            .putString(SEEN_ID_ORDER, "").apply()
        mutableSettings.value = settings
    }

    fun disable() {
        synchronized(seenLock) { seenOrder = emptyList() }
        preferences.edit().putBoolean(ENABLED, false).putBoolean(DESIRED_ENABLED, false)
            .putStringSet(SEEN_IDS, emptySet()).putString(SEEN_ID_ORDER, "").apply()
        mutableSettings.value = mutableSettings.value.copy(enabled = false)
    }

    fun seenIds(): Set<Long> = synchronized(seenLock) { seenOrder.toSet() }

    fun markSeen(id: Long) {
        synchronized(seenLock) {
            seenOrder = ScreenshotSeenHistory.append(seenOrder, id, MAX_SEEN)
            // StringSet has no ordering contract. The ordered string is the source of truth;
            // the legacy set is retained for downgrade/migration compatibility only.
            preferences.edit()
                .putString(SEEN_ID_ORDER, ScreenshotSeenHistory.encode(seenOrder))
                .putStringSet(SEEN_IDS, seenOrder.map(Long::toString).toSet())
                .commit()
        }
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
            .putString(SEEN_ID_ORDER, "")
            .commit()
        if (committed) {
            synchronized(seenLock) { seenOrder = emptyList() }
            mutableSettings.value = ScreenshotCaptureSettings(enabled = false, watermarkMillis = 0L)
        }
        return committed
    }

    private fun readSettings() = ScreenshotCaptureSettings(preferences.getBoolean(ENABLED, false), preferences.getLong(WATERMARK, 0L))

    private fun readLegacySeenIds(): Set<Long> = preferences.getStringSet(SEEN_IDS, emptySet())
        .orEmpty()
        .mapNotNull(String::toLongOrNull)
        .toSet()

    private companion object {
        const val NAME = "screenshot_capture"
        const val ENABLED = "enabled"
        const val DESIRED_ENABLED = "desired_enabled"
        const val WATERMARK = "watermark"
        const val SEEN_IDS = "seen_ids"
        const val SEEN_ID_ORDER = "seen_id_order"
        const val MAX_SEEN = 2_048
    }
}

/** Stable process-restart-safe order for already consumed MediaStore rows. */
internal object ScreenshotSeenHistory {
    fun decode(encodedOrder: String?, legacyIds: Set<Long>): List<Long> {
        val ordered = encodedOrder
            ?.split(',')
            ?.mapNotNull(String::toLongOrNull)
            ?.distinct()
            .orEmpty()
        return if (ordered.isNotEmpty()) ordered else legacyIds.sorted()
    }

    fun encode(ids: List<Long>): String = ids.joinToString(",")

    fun append(ids: List<Long>, id: Long, maxSize: Int): List<Long> = buildList {
        ids.forEach { existing -> if (existing != id) add(existing) }
        add(id)
    }.takeLast(maxSize)
}
