package com.nanzhufeng.expensecapture.data.cloud

import androidx.room.InvalidationTracker

/**
 * 只观察实际进入南枫云结构化快照的 Room 表。
 * 原始证据文件、汇率、AI 密钥和 AI 调用审计不属于云同步范围。
 */
class NanfengCloudStructuredDataObserver(
    private val onStructuredDataChanged: () -> Unit
) : InvalidationTracker.Observer(ObservedTables) {
    override fun onInvalidated(tables: Set<String>) {
        if (tables.isNotEmpty()) onStructuredDataChanged()
    }

    companion object {
        val ObservedTables = arrayOf(
            "expenses",
            "notification_evidence",
            "screenshot_evidence",
            "capture_review_cases",
            "subscription_plans",
            "subscription_occurrences",
            "merchant_profiles",
            "merchant_category_weights",
            "managed_categories",
            "correction_learning_events",
            "personal_category_memories",
            "learning_jobs",
            "personal_category_rules",
            "ledger_learning_corrections"
        )
    }
}
