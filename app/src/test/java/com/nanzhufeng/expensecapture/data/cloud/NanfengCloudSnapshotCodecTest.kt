package com.nanzhufeng.expensecapture.data.cloud

import com.nanzhufeng.expensecapture.data.backup.AppSettingsSnapshot
import com.nanzhufeng.expensecapture.data.backup.BackupEvidenceAsset
import com.nanzhufeng.expensecapture.data.backup.BackupScreenshotEvidence
import com.nanzhufeng.expensecapture.data.backup.FullBackupSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NanfengCloudSnapshotCodecTest {
    @Test
    fun `cloud snapshot strips original asset metadata and remains round trippable`() {
        val snapshot = FullBackupSnapshot(
            appVersion = "1.0.0",
            createdAt = 123,
            screenshotEvidence = listOf(
                BackupScreenshotEvidence(
                    id = "2",
                    capturedAt = 10,
                    observedAt = 11,
                    rawText = "encrypted after this boundary",
                    parsedAmount = 12.34,
                    parsedMerchant = "merchant",
                    linkedExpenseId = null,
                    decision = "REQUIRES_REVIEW",
                    decisionReason = "reason",
                    assetId = "private-asset",
                    sourceKind = "SCREENSHOT"
                )
            ),
            assets = listOf(
                BackupEvidenceAsset(
                    assetId = "private-asset",
                    sha256 = "f".repeat(64),
                    mimeType = "image/png",
                    extension = "png",
                    byteSize = 2_000_000,
                    width = 100,
                    height = 200,
                    source = "SCREENSHOT",
                    status = "AVAILABLE",
                    statusReason = "",
                    createdAt = 1,
                    updatedAt = 2,
                    relativePath = "private/path.png"
                )
            ),
            settings = AppSettingsSnapshot(false, emptySet())
        )

        val encoded = NanfengCloudSnapshotCodec.encode(snapshot)
        val decoded = NanfengCloudSnapshotCodec.decode(encoded.payload)

        assertEquals(1, encoded.meaningfulRecordCount)
        assertFalse(encoded.payload.toString(Charsets.UTF_8).contains("private/path.png"))
        assertEquals(emptyList<BackupEvidenceAsset>(), decoded.assets)
        assertNull(decoded.screenshotEvidence.single().assetId)
        assertEquals("encrypted after this boundary", decoded.screenshotEvidence.single().rawText)
    }

    @Test
    fun `fingerprint ignores capture time and app version`() {
        val base = FullBackupSnapshot(
            appVersion = "1.0.0",
            createdAt = 100,
            settings = AppSettingsSnapshot(false, setOf("alipay"))
        )
        val changedMetadata = base.copy(appVersion = "2.0.0", createdAt = 999)

        assertEquals(
            NanfengCloudSnapshotCodec.encode(base).fingerprint,
            NanfengCloudSnapshotCodec.encode(changedMetadata).fingerprint
        )
    }
}
