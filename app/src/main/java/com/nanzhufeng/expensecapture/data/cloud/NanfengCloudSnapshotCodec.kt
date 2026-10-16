package com.nanzhufeng.expensecapture.data.cloud

import com.nanzhufeng.expensecapture.data.backup.FullBackupSnapshot
import com.nanzhufeng.expensecapture.data.backup.withoutOriginalImages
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
        val fingerprint = fingerprint(sanitized)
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

    fun fingerprint(snapshot: FullBackupSnapshot): String {
        val canonicalBytes = json.encodeToString(
            FullBackupSnapshot.serializer(),
            sanitize(snapshot).copy(appVersion = "", createdAt = 0)
        ).encodeToByteArray()
        return try {
            NanfengCloudCrypto.sha256(canonicalBytes)
        } finally {
            canonicalBytes.fill(0)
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

    fun sanitize(snapshot: FullBackupSnapshot): FullBackupSnapshot {
        val structured = snapshot.withoutOriginalImages()
        return structured.copy(
            expenses = structured.expenses.sortedBy { it.id },
            notificationEvidence = structured.notificationEvidence.sortedBy { it.id },
            screenshotEvidence = structured.screenshotEvidence.sortedBy { it.id },
            captureReviews = structured.captureReviews.sortedBy { it.taskKey },
            subscriptionPlans = structured.subscriptionPlans.sortedBy { it.planKey },
            subscriptionOccurrences = structured.subscriptionOccurrences.sortedWith(compareBy({ it.planKey }, { it.periodKey })),
            merchantProfiles = structured.merchantProfiles.sortedBy { it.normalizedMerchant },
            merchantCategoryWeights = structured.merchantCategoryWeights.sortedWith(compareBy({ it.normalizedMerchant }, { it.l1Category })),
            managedCategories = structured.managedCategories.sortedBy { it.key },
            correctionLearningEvents = structured.correctionLearningEvents.sortedBy { it.id },
            personalCategoryMemories = structured.personalCategoryMemories.sortedBy { it.id },
            learningJobs = structured.learningJobs.sortedBy { it.id },
            personalCategoryRules = structured.personalCategoryRules.sortedBy { it.id },
            ledgerLearningCorrections = structured.ledgerLearningCorrections.sortedBy { it.id },
            subscriptionDrafts = structured.subscriptionDrafts.sortedBy { it.key }
        )
    }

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
