package com.nanzhufeng.expensecapture.data.notification

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface NotificationSourceSetupStore {
    val guidedPlatformIds: StateFlow<Set<String>>

    fun markSettingsGuided(platformId: String)
    fun readGuidedPlatformIds(): Set<String> = guidedPlatformIds.value
    fun replaceGuidedPlatformIds(platformIds: Set<String>): Boolean = false
}

class SharedPreferencesNotificationSourceSetupStore(
    context: Context,
    private val onCloudDataChanged: () -> Unit = {}
) : NotificationSourceSetupStore {
    private val preferences: SharedPreferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )
    private val mutableGuidedPlatformIds = MutableStateFlow(readGuidedPlatformIds())

    override val guidedPlatformIds: StateFlow<Set<String>> = mutableGuidedPlatformIds

    override fun markSettingsGuided(platformId: String) {
        val updatedIds = mutableGuidedPlatformIds.value + platformId
        if (updatedIds == mutableGuidedPlatformIds.value) return
        preferences.edit().putStringSet(GUIDED_PLATFORM_IDS_KEY, updatedIds).apply()
        mutableGuidedPlatformIds.value = updatedIds
        onCloudDataChanged()
    }

    override fun readGuidedPlatformIds(): Set<String> = preferences
        .getStringSet(GUIDED_PLATFORM_IDS_KEY, emptySet())
        .orEmpty()
        .toSet()

    override fun replaceGuidedPlatformIds(platformIds: Set<String>): Boolean {
        val copy = platformIds.toSet()
        val committed = preferences.edit().putStringSet(GUIDED_PLATFORM_IDS_KEY, copy).commit()
        if (committed) {
            mutableGuidedPlatformIds.value = copy
            onCloudDataChanged()
        }
        return committed
    }

    private companion object {
        const val PREFERENCES_NAME = "notification_source_setup"
        const val GUIDED_PLATFORM_IDS_KEY = "guided_platform_ids"
    }
}
