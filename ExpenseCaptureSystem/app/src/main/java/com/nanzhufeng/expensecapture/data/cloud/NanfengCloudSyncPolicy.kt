package com.nanzhufeng.expensecapture.data.cloud

object NanfengCloudSyncPolicy {
    fun decide(
        metadata: CloudSyncMetadata,
        localFingerprint: String,
        localHasMeaningfulData: Boolean,
        remoteRevision: Long?
    ): CloudSyncDecision {
        require(metadata.remoteRevision >= 0) { "本地远端版本不能为负数" }
        require(remoteRevision == null || remoteRevision > 0) { "云端版本必须为正数" }
        require(localFingerprint.isNotBlank()) { "本地快照指纹不能为空" }

        if (remoteRevision == null) {
            return if (metadata.remoteRevision == 0L) {
                CloudSyncDecision.CREATE_REMOTE
            } else {
                CloudSyncDecision.CONFLICT
            }
        }

        if (metadata.remoteRevision == 0L) {
            return if (localHasMeaningfulData) CloudSyncDecision.CONFLICT
            else CloudSyncDecision.DOWNLOAD_REMOTE
        }

        if (remoteRevision != metadata.remoteRevision) {
            return if (
                remoteRevision > metadata.remoteRevision &&
                localFingerprint == metadata.localFingerprint
            ) CloudSyncDecision.DOWNLOAD_REMOTE else CloudSyncDecision.CONFLICT
        }

        return if (localFingerprint == metadata.localFingerprint) {
            CloudSyncDecision.UP_TO_DATE
        } else {
            CloudSyncDecision.UPDATE_REMOTE
        }
    }
}
