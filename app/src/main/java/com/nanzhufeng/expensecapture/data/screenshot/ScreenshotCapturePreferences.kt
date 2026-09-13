package com.nanzhufeng.expensecapture.data.screenshot

import android.content.Context
import android.content.SharedPreferences
import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class ScreenshotCaptureSettings(
    val enabled: Boolean = false,
    val watermarkMillis: Long = 0L,
    val autoDeleteEnabled: Boolean = true
)

class SharedPreferencesScreenshotCapturePreferences internal constructor(
    private val preferences: SharedPreferences,
    private val onCloudDataChanged: () -> Unit,
    private val remoteSnapshot: (() -> ScreenshotCaptureSettings?)?
) {
    internal constructor(
        preferences: SharedPreferences,
        onCloudDataChanged: () -> Unit = {}
    ) : this(preferences, onCloudDataChanged, null)

    constructor(context: Context, onCloudDataChanged: () -> Unit = {}) : this(
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE),
        onCloudDataChanged,
        if (Application.getProcessName() == "${context.packageName}:screenshot_capture") {
            { ScreenshotCaptureSettingsProvider.requestSnapshot(context.applicationContext) }
        } else {
            null
        }
    )
    private val mutableSettings = MutableStateFlow(readSettings())
    private val seenLock = Any()
    private var seenOrder = ScreenshotSeenHistory.decode(
        encodedOrder = preferences.getString(SEEN_ID_ORDER, null),
        legacyIds = readLegacySeenIds()
    )
    val settings: StateFlow<ScreenshotCaptureSettings>
        get() {
            refreshRemoteSettings()
            return mutableSettings
        }

    fun enable(nowMillis: Long) {
        val settings = mutableSettings.value.copy(enabled = true, watermarkMillis = nowMillis)
        val committed = preferences.edit().putBoolean(ENABLED, true).putBoolean(DESIRED_ENABLED, true)
            .putLong(WATERMARK, nowMillis).putLong(DISCOVERY_CURSOR, nowMillis)
            .putStringSet(SEEN_IDS, emptySet())
            .putString(SEEN_ID_ORDER, "").commit()
        if (!committed) return
        synchronized(seenLock) { seenOrder = emptyList() }
        mutableSettings.value = settings
        onCloudDataChanged()
    }

    fun disable() {
        val committed = preferences.edit().putBoolean(ENABLED, false).putBoolean(DESIRED_ENABLED, false)
            .putLong(DISCOVERY_CURSOR, 0L)
            .putStringSet(SEEN_IDS, emptySet()).putString(SEEN_ID_ORDER, "").commit()
        if (!committed) return
        synchronized(seenLock) { seenOrder = emptyList() }
        mutableSettings.value = mutableSettings.value.copy(enabled = false)
        onCloudDataChanged()
    }

    fun setAutoDeleteEnabled(enabled: Boolean) {
        if (!preferences.edit().putBoolean(AUTO_DELETE_ENABLED, enabled).commit()) return
        mutableSettings.value = mutableSettings.value.copy(autoDeleteEnabled = enabled)
        onCloudDataChanged()
    }

    fun seenIds(): Set<Long> = synchronized(seenLock) { seenOrder.toSet() }

    /**
     * “用户何时启用”与“MediaStore 已发现到哪里”是两个概念。
     *
     * 启用水位线永不前移，防止把启用前图片当成新截图；发现游标持续前移并保留
     * 一个很小的回看窗口，只为承接 ColorOS 延迟发布，禁止每轮重扫全部历史。
     */
    fun discoveryQueryAfterMillis(): Long = synchronized(seenLock) {
        val activationWatermarkMillis = mutableSettings.value.watermarkMillis
        val discoveryCursorMillis = if (preferences.contains(DISCOVERY_CURSOR)) {
            preferences.getLong(DISCOVERY_CURSOR, activationWatermarkMillis)
        } else {
            ScreenshotDiscoveryCursorPolicy.migratedCursorMillis(
                activationWatermarkMillis = activationWatermarkMillis,
                nowMillis = System.currentTimeMillis()
            ).also { migrated ->
                preferences.edit().putLong(DISCOVERY_CURSOR, migrated).commit()
            }
        }
        ScreenshotDiscoveryCursorPolicy.queryAfterMillis(
            activationWatermarkMillis = activationWatermarkMillis,
            discoveryCursorMillis = discoveryCursorMillis
        )
    }

    fun advanceDiscoveryCursor(latestPublishedAtMillis: Long) {
        if (latestPublishedAtMillis <= 0L) return
        synchronized(seenLock) {
            val current = preferences.getLong(
                DISCOVERY_CURSOR,
                mutableSettings.value.watermarkMillis
            )
            val next = ScreenshotDiscoveryCursorPolicy.nextCursorMillis(
                currentCursorMillis = current,
                latestPublishedAtMillis = latestPublishedAtMillis
            )
            if (next != current) {
                preferences.edit().putLong(DISCOVERY_CURSOR, next).commit()
            }
        }
    }

    fun markSeen(id: Long) {
        synchronized(seenLock) {
            val next = ScreenshotSeenHistory.append(seenOrder, id, MAX_SEEN)
            // StringSet has no ordering contract. The ordered string is the source of truth;
            // the legacy set is retained for downgrade/migration compatibility only.
            if (preferences.edit()
                    .putString(SEEN_ID_ORDER, ScreenshotSeenHistory.encode(next))
                    .putStringSet(SEEN_IDS, next.map(Long::toString).toSet())
                    .commit()
            ) {
                seenOrder = next
            }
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
            .putLong(DISCOVERY_CURSOR, 0L)
            .putStringSet(SEEN_IDS, emptySet())
            .putString(SEEN_ID_ORDER, "")
            .commit()
        if (committed) {
            synchronized(seenLock) { seenOrder = emptyList() }
            mutableSettings.value = mutableSettings.value.copy(enabled = false, watermarkMillis = 0L)
            onCloudDataChanged()
        }
        return committed
    }

    private fun readSettings() = ScreenshotCaptureSettings(
        enabled = preferences.getBoolean(ENABLED, false),
        watermarkMillis = preferences.getLong(WATERMARK, 0L),
        // Missing value is the explicit restoration migration: existing users resume the
        // historical terminal-only deletion policy and only need to grant system access.
        autoDeleteEnabled = preferences.getBoolean(AUTO_DELETE_ENABLED, true)
    )

    private fun readLegacySeenIds(): Set<Long> = preferences.getStringSet(SEEN_IDS, emptySet())
        .orEmpty()
        .mapNotNull(String::toLongOrNull)
        .toSet()

    private fun refreshRemoteSettings() {
        val ownerSettings = remoteSnapshot?.invoke() ?: return
        if (mutableSettings.value != ownerSettings) {
            mutableSettings.value = ownerSettings
        }
    }

    private companion object {
        const val NAME = "screenshot_capture"
        const val ENABLED = "enabled"
        const val AUTO_DELETE_ENABLED = "auto_delete_enabled"
        const val DESIRED_ENABLED = "desired_enabled"
        const val WATERMARK = "watermark"
        const val DISCOVERY_CURSOR = "discovery_cursor"
        const val SEEN_IDS = "seen_ids"
        const val SEEN_ID_ORDER = "seen_id_order"
        const val MAX_SEEN = 2_048
    }
}

internal object ScreenshotDiscoveryCursorPolicy {
    private const val COLOR_OS_PUBLICATION_LOOKBACK_MILLIS = 30_000L
    private const val LEGACY_CURSOR_MIGRATION_LOOKBACK_MILLIS = 5 * 60_000L

    fun migratedCursorMillis(
        activationWatermarkMillis: Long,
        nowMillis: Long
    ): Long = maxOf(
        activationWatermarkMillis,
        nowMillis - LEGACY_CURSOR_MIGRATION_LOOKBACK_MILLIS
    )

    fun queryAfterMillis(
        activationWatermarkMillis: Long,
        discoveryCursorMillis: Long
    ): Long = maxOf(
        activationWatermarkMillis,
        discoveryCursorMillis - COLOR_OS_PUBLICATION_LOOKBACK_MILLIS
    )

    fun nextCursorMillis(
        currentCursorMillis: Long,
        latestPublishedAtMillis: Long
    ): Long = maxOf(currentCursorMillis, latestPublishedAtMillis)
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
