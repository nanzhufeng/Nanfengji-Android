package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class NotificationSourceSetupRepository(
    private val installedPackages: () -> Set<String>,
    private val guidedStore: NotificationSourceSetupStore,
    private val evidence: Flow<List<NotificationEvidenceEntity>>
) {
    fun markSettingsGuided(platformId: String) {
        guidedStore.markSettingsGuided(platformId)
    }

    fun observeSources(): Flow<List<NotificationSourceSetup>> = combine(
        guidedStore.guidedPlatformIds,
        evidence
    ) { guidedPlatformIds, evidenceRows ->
        val installed = installedPackages()
        NotificationSourcePlatform.entries.map { platform ->
            NotificationSourceSetupReducer.reduce(
                platform = platform,
                installedPackages = installed,
                guidedPlatformIds = guidedPlatformIds,
                evidence = evidenceRows
            )
        }
    }
}
