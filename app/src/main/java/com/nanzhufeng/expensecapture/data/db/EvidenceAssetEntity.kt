package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class EvidenceAssetStatus {
    AVAILABLE,
    ORIGINAL_MISSING,
    USER_CLEARED,
    WRITE_FAILED
}

enum class EvidenceAssetSource {
    AUTO_SCREENSHOT,
    ONE_SHOT_WINDOW,
    MANUAL_IMPORT,
    BACKUP_RESTORE
}

@Entity(
    tableName = "evidence_assets",
    indices = [Index(value = ["sha256"], unique = true)]
)
data class EvidenceAssetEntity(
    @PrimaryKey val assetId: String,
    val sha256: String?,
    val relativePath: String,
    val mimeType: String,
    val extension: String,
    val byteSize: Long,
    val width: Int,
    val height: Int,
    val source: EvidenceAssetSource,
    val status: EvidenceAssetStatus,
    val statusReason: String = "",
    val createdAt: Long,
    val updatedAt: Long
) {
    init {
        when (status) {
            EvidenceAssetStatus.AVAILABLE -> require(
                sha256 != null && SHA_256_PATTERN.matches(sha256)
            ) { "AVAILABLE 证据必须包含 64 位小写十六进制 SHA-256" }
            EvidenceAssetStatus.ORIGINAL_MISSING -> require(sha256 == null) {
                "ORIGINAL_MISSING 证据的 SHA-256 必须为 null"
            }
            EvidenceAssetStatus.USER_CLEARED,
            EvidenceAssetStatus.WRITE_FAILED -> Unit
        }
    }

    private companion object {
        val SHA_256_PATTERN = Regex("[0-9a-f]{64}")
    }
}
