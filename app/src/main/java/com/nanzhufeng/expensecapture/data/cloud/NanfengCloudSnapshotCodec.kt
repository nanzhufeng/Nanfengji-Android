package com.nanzhufeng.expensecapture.data.cloud

import com.nanzhufeng.expensecapture.data.backup.FullBackupSnapshot
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class CloudSnapshotFacts(
    val payload: ByteArray,
    val fingerprint: String,
    val meaningfulRecordCount: Int
)

object NanfengCloudSnapshotCodec {
    private const val MaxExpandedBytes = 32 * 1024 * 1024
    private val json = Json { encodeDefaults = true; explicitNulls = false; ignoreUnknownKeys = true }

    fun encode(snapshot: FullBackupSnapshot): CloudSnapshotFacts {
        val sanitized = sanitize(snapshot)
        val canonicalBytes = json.encodeToString(
            FullBackupSnapshot.serializer(),
            sanitized.copy(appVersion = "", createdAt = 0)
        ).encodeToByteArray()
        val fingerprint = NanfengCloudCrypto.sha256(canonicalBytes)
        canonicalBytes.fill(0)
        val serialized = json.encodeToString(FullBackupSnapshot.serializer(), sanitized).encodeToByteArray()
        return try {
            CloudSnapshotFacts(
                payload = gzip(serialized),
                fingerprint = fingerprint,
                meaningfulRecordCount = meaningfulRecordCount(sanitized)
            )
        } finally {
            serialized.fill(0)
        }
    }

    fun decode(payload: ByteArray): FullBackupSnapshot {
        val expanded = GZIPInputStream(ByteArrayInputStream(payload)).use { input ->
            input.readAtMost(MaxExpandedBytes + 1).also {
                require(it.size <= MaxExpandedBytes) { "云端结构化数据超过解压安全上限" }
            }
        }
        return try {
            sanitize(json.decodeFromString(FullBackupSnapshot.serializer(), expanded.toString(Charsets.UTF_8)))
        } finally {
            expanded.fill(0)
        }
    }

    fun sanitize(snapshot: FullBackupSnapshot): FullBackupSnapshot = snapshot.copy(
        expenses = snapshot.expenses.sortedBy { it.id },
        notificationEvidence = snapshot.notificationEvidence.sortedBy { it.id },
        screenshotEvidence = snapshot.screenshotEvidence.map { it.copy(assetId = null) }.sortedBy { it.id },
        captureReviews = snapshot.captureReviews.sortedBy { it.taskKey },
        subscriptionPlans = snapshot.subscriptionPlans.sortedBy { it.planKey },
        subscriptionOccurrences = snapshot.subscriptionOccurrences.sortedWith(compareBy({ it.planKey }, { it.periodKey })),
        merchantProfiles = snapshot.merchantProfiles.sortedBy { it.normalizedMerchant },
        merchantCategoryWeights = snapshot.merchantCategoryWeights.sortedWith(compareBy({ it.normalizedMerchant }, { it.l1Category })),
        managedCategories = snapshot.managedCategories.sortedBy { it.key },
        correctionLearningEvents = snapshot.correctionLearningEvents.sortedBy { it.id },
        personalCategoryMemories = snapshot.personalCategoryMemories.sortedBy { it.id },
        learningJobs = snapshot.learningJobs.sortedBy { it.id },
        personalCategoryRules = snapshot.personalCategoryRules.sortedBy { it.id },
        ledgerLearningCorrections = snapshot.ledgerLearningCorrections.sortedBy { it.id },
        assets = emptyList(),
        subscriptionDrafts = snapshot.subscriptionDrafts.sortedBy { it.key },
        missingAssets = emptyList(),
        originals = emptyMap(),
        originalBytes = emptyMap()
    )

    fun meaningfulRecordCount(snapshot: FullBackupSnapshot): Int =
        snapshot.expenses.size +
            snapshot.notificationEvidence.size +
            snapshot.screenshotEvidence.size +
            snapshot.captureReviews.size +
            snapshot.subscriptionPlans.size +
            snapshot.subscriptionOccurrences.size +
            snapshot.merchantProfiles.size +
            snapshot.merchantCategoryWeights.size +
            snapshot.managedCategories.count { !it.builtIn } +
            snapshot.subscriptionDrafts.size +
            snapshot.correctionLearningEvents.size +
            snapshot.personalCategoryMemories.size +
            snapshot.learningJobs.size +
            snapshot.personalCategoryRules.size +
            snapshot.ledgerLearningCorrections.size

    private fun gzip(bytes: ByteArray): ByteArray = ByteArrayOutputStream().use { output ->
        GZIPOutputStream(output).use { it.write(bytes) }
        output.toByteArray()
    }
}
