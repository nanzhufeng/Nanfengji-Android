package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity

fun interface LedgerCorrectionLearningRecorder {
    suspend fun recordFirstAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean
}

object NoopLedgerCorrectionLearningRecorder : LedgerCorrectionLearningRecorder {
    override suspend fun recordFirstAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean = false
}

class RoomLedgerCorrectionLearningRecorder(
    private val learningDao: LedgerLearningDao,
    private val importedEvidenceForExpense: suspend (Long) -> ScreenshotEvidenceEntity?,
    private val nowMillis: () -> Long = System::currentTimeMillis
) : LedgerCorrectionLearningRecorder {
    override suspend fun recordFirstAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean {
        if (before.userCorrected || before.id <= 0) return false
        val evidence = importedEvidenceForExpense(before.id) ?: return false
        val fields = buildList {
            if (before.l1Category != after.l1Category || before.l2Category != after.l2Category) add("CATEGORY")
            if (before.merchant != after.merchant) add("MERCHANT")
            if (before.amount != after.amount) add("AMOUNT")
            if (before.timestamp != after.timestamp) add("TIME")
            if (before.eventType != after.eventType) add("EVENT_TYPE")
            if (before.source != after.source) add("SOURCE")
            if (before.currencyCode != after.currencyCode) add("CURRENCY")
            if (before.userRemark.orEmpty() != after.userRemark.orEmpty()) add("REMARK")
        }
        if (fields.isEmpty()) return false
        return learningDao.insertCorrection(
            LedgerLearningCorrectionEntity(
                expenseId = before.id,
                evidenceId = evidence.id,
                originalEventType = before.eventType,
                correctedEventType = after.eventType,
                originalSource = before.source, correctedSource = after.source,
                originalCurrencyCode = before.currencyCode, correctedCurrencyCode = after.currencyCode,
                originalRemark = before.userRemark.orEmpty(), correctedRemark = after.userRemark.orEmpty(),
                originalL1 = before.l1Category,
                originalL2 = before.l2Category,
                correctedL1 = after.l1Category,
                correctedL2 = after.l2Category,
                normalizedMerchant = before.normalizedMerchant,
                merchantSemantic = before.merchant.minimizedSemantic(),
                productSemantic = before.rawText.toExternalProductSemantic(),
                changedFields = fields.joinToString(","),
                createdAt = nowMillis()
            )
        ) > 0
    }
}

private fun String.minimizedSemantic(): String = replace(Regex("https?://\\S+|\\d{5,}|1\\d{10}"), " ")
    .replace(Regex("[^\\p{IsHan}A-Za-z]{2,}"), " ")
    .trim()
    .take(120)

/** 外发学习不使用用户备注，只保留未命中个人信息标记的 OCR 商品／服务片段。 */
internal fun String.toExternalProductSemantic(): String = lineSequence()
    .map(String::trim)
    .filter(String::isNotBlank)
    .filterNot(::containsPersonalMarker)
    .joinToString(" ")
    .replace(Regex("https?://\\S+|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}|1\\d{10}|\\d{4,}"), " ")
    .replace(Regex("(?i)(收货人|联系人|姓名|客户|用户|先生|女士)\\s*[:：]?\\s*[\\p{IsHan}A-Za-z]{2,16}"), " ")
    .replace(Regex("[^\\p{IsHan}A-Za-z]{2,}"), " ")
    .trim()
    .take(80)

private fun containsPersonalMarker(text: String): Boolean = listOf(
    "收货", "联系人", "姓名", "地址", "住址", "电话", "手机号", "订单号", "交易号", "身份证", "账号",
    "省", "自治区", "街道", "小区", "园区", "单元", "楼", "栋", "室"
).any(text::contains)
