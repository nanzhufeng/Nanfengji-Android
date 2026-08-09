package com.nanzhufeng.expensecapture.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Test

class NanfengCloudSyncPolicyTest {
    private val fingerprint = "a".repeat(64)
    private val changed = "b".repeat(64)

    @Test
    fun `first device creates remote document`() {
        assertEquals(
            CloudSyncDecision.CREATE_REMOTE,
            NanfengCloudSyncPolicy.decide(CloudSyncMetadata(), fingerprint, true, null)
        )
    }

    @Test
    fun `new empty device downloads existing remote`() {
        assertEquals(
            CloudSyncDecision.DOWNLOAD_REMOTE,
            NanfengCloudSyncPolicy.decide(CloudSyncMetadata(), fingerprint, false, 4)
        )
    }

    @Test
    fun `new nonempty device never overwrites existing remote`() {
        assertEquals(
            CloudSyncDecision.CONFLICT,
            NanfengCloudSyncPolicy.decide(CloudSyncMetadata(), fingerprint, true, 4)
        )
    }

    @Test
    fun `unchanged common revision is up to date`() {
        assertEquals(
            CloudSyncDecision.UP_TO_DATE,
            NanfengCloudSyncPolicy.decide(
                CloudSyncMetadata(remoteRevision = 4, localFingerprint = fingerprint),
                fingerprint,
                true,
                4
            )
        )
    }

    @Test
    fun `local-only change uploads against expected revision`() {
        assertEquals(
            CloudSyncDecision.UPDATE_REMOTE,
            NanfengCloudSyncPolicy.decide(
                CloudSyncMetadata(remoteRevision = 4, localFingerprint = fingerprint),
                changed,
                true,
                4
            )
        )
    }

    @Test
    fun `remote-only change requests download`() {
        assertEquals(
            CloudSyncDecision.DOWNLOAD_REMOTE,
            NanfengCloudSyncPolicy.decide(
                CloudSyncMetadata(remoteRevision = 4, localFingerprint = fingerprint),
                fingerprint,
                true,
                5
            )
        )
    }

    @Test
    fun `two-sided change is a conflict`() {
        assertEquals(
            CloudSyncDecision.CONFLICT,
            NanfengCloudSyncPolicy.decide(
                CloudSyncMetadata(remoteRevision = 4, localFingerprint = fingerprint),
                changed,
                true,
                5
            )
        )
    }

    @Test
    fun `server rollback is a conflict`() {
        assertEquals(
            CloudSyncDecision.CONFLICT,
            NanfengCloudSyncPolicy.decide(
                CloudSyncMetadata(remoteRevision = 4, localFingerprint = fingerprint),
                fingerprint,
                true,
                3
            )
        )
    }
}
