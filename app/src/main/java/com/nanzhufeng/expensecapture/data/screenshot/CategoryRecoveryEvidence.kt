package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryPatch
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.json.JSONObject
import java.security.MessageDigest

/** 分类事故的只读取证：只向本App或ADB shell开放，不提供任何写入口。 */
internal object CategoryRecoveryReadPolicy {
    fun requireAllowed(callerUid: Int, appUid: Int) {
        if (callerUid != 2000 && callerUid != appUid) throw SecurityException("Category recovery evidence is private")
    }
}

/** 分类与修正时间之外的记录身份，用于排除旧导出中已被用户修改的流水。 */
internal fun ExpenseEntity.categoryRecoveryIdentity(): String {
    val hash = MessageDigest.getInstance("SHA-256")
    fun doubleBits(value: Double) = java.lang.Long.toHexString(java.lang.Double.doubleToLongBits(value)).padStart(16, '0')
    val facts = listOf(id.toString(), doubleBits(amount), doubleBits(refundAmount), timestamp.toString(),
        region.name, currencyCode, source.name, eventType.name, includedInSpending.toString(),
        merchant, normalizedMerchant, rawText, accountName, userRemark.orEmpty(), createdAt.toString(), userCorrected.toString())
    for (fact in facts) {
        val bytes = fact.toByteArray(Charsets.UTF_8)
        hash.update((bytes.size.toString() + ":").toByteArray(Charsets.UTF_8)); hash.update(bytes)
    }
    return hash.digest().joinToString("") { "%02x".format(it) }
}

/** 仅输出分类、稳定编号、时间与不可逆身份摘要；不输出金额、商户、备注、凭据或原图。 */
internal fun categoryRecoveryEvidenceLines(
    expenses: List<ExpenseEntity>, corrections: List<CorrectionLearningEventEntity>,
    categories: List<ManagedCategoryEntity> = emptyList(), reviews: List<CaptureReviewEntity> = emptyList(),
    legacyCorrections: List<LedgerLearningCorrectionEntity> = emptyList(), repairRecords: List<CategoryMigrationRecoveryPatch> = emptyList()
): Sequence<String> {
    val decoder = Json { ignoreUnknownKeys = true }
    val confirmed = reviews.filter { it.state == CaptureReviewState.IMPORTED_CONFIRMED &&
        it.linkedExpenseId != null && it.reasonMessage == "已确认录入" }.mapNotNull { review ->
        runCatching {
            val draft = decoder.decodeFromString<CaptureReviewDraft>(review.draftJson)
            val l1 = draft.l1Category ?: return@mapNotNull null
            val l2 = draft.l2Category?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            JSONObject().put("kind", "confirmedDraft").put("expenseId", review.linkedExpenseId)
                .put("l1", l1.name).put("l2", l2).put("createdAt", review.createdAt).put("confirmedAt", review.updatedAt)
        }.getOrNull()
    }
    return sequence {
    yield(JSONObject().put("kind", "header").put("ledgerRows", expenses.size).put("correctionRows", corrections.size).put("directoryRows", categories.size).put("confirmedDraftRows", confirmed.size).put("legacyCorrectionRows", legacyCorrections.size).put("repairRows", repairRecords.size).toString())
    for (row in expenses) yield(JSONObject().put("kind", "ledger").put("id", row.id)
        .put("l1", row.l1Category.name).put("l2", row.l2Category)
        .put("createdAt", row.createdAt).put("updatedAt", row.updatedAt)
        .put("identity", row.categoryRecoveryIdentity()).toString())
    for (category in categories) yield(JSONObject().put("kind", "directory").put("key", category.key)
        .put("l1", category.l1Category.name).put("name", category.name).put("level", category.level)
        .put("builtIn", category.builtIn).put("enabled", category.enabled).put("updatedAt", category.updatedAt).toString())
    for (draft in confirmed) yield(draft.toString())
    for (record in repairRecords) yield(JSONObject().put("kind", "repairRecord").put("expenseId", record.expenseId)
        .put("l1", record.expectedCategory.l1.name).put("restoredL2", record.restoredCategory.l2)
        .put("updatedAt", record.expectedUpdatedAt).put("identity", record.expectedIdentity).toString())
    for (event in legacyCorrections) yield(JSONObject().put("kind", "legacyCorrection").put("id", event.id)
        .put("expenseId", event.expenseId).put("createdAt", event.createdAt)
        .put("correctedL1", event.correctedL1.name).put("correctedL2", event.correctedL2).toString())
    for (event in corrections) yield(JSONObject().put("kind", "correction").put("id", event.id)
        .put("expenseId", event.expenseId ?: JSONObject.NULL).put("revision", event.revision)
        .put("createdAt", event.createdAt).put("updatedAt", event.updatedAt)
        .put("correctedL1", event.correctedL1.name).put("correctedL2", event.correctedL2)
        .put("decisionSource", event.decisionSource).toString())
}

}
internal data class CategoryRecoveryLocalEvidence(
    val expenses: List<ExpenseEntity>, val corrections: List<CorrectionLearningEventEntity>,
    val categories: List<ManagedCategoryEntity>, val reviews: List<CaptureReviewEntity>,
    val legacyCorrections: List<LedgerLearningCorrectionEntity>, val repairRecords: List<CategoryMigrationRecoveryPatch>
)
