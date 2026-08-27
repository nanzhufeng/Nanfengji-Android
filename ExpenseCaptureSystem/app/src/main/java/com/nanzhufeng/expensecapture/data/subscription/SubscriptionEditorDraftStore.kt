package com.nanzhufeng.expensecapture.data.subscription

import android.content.Context
import android.content.SharedPreferences
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence

interface SubscriptionEditorDraftStore {
    fun load(planId: Long): SubscriptionEditorDraft?
    fun save(planId: Long, draft: SubscriptionEditorDraft)
    fun clear(planId: Long)
    fun listAll(): Map<String, SubscriptionEditorDraft> = emptyMap()
    fun replaceAll(drafts: Map<String, SubscriptionEditorDraft>): Boolean = false
    fun mergeAll(drafts: Map<String, SubscriptionEditorDraft>): Boolean = false

    companion object {
        fun keyFor(planId: Long): String = if (planId == 0L) "new" else "plan-$planId"
    }
}

/** 仅存设备内的编辑草稿，不会写入账本、导出或统计。 */
class SharedPreferencesSubscriptionEditorDraftStore internal constructor(
    private val preferences: SharedPreferences,
    private val onCloudDataChanged: () -> Unit = {}
) : SubscriptionEditorDraftStore {
    constructor(context: Context, onCloudDataChanged: () -> Unit = {}) : this(
        context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE),
        onCloudDataChanged
    )

    override fun load(planId: Long): SubscriptionEditorDraft? {
        val key = SubscriptionEditorDraftStore.keyFor(planId)
        if (!preferences.getBoolean("$key.present", false)) return null
        return SubscriptionEditorDraft(
            merchant = preferences.getString("$key.merchant", "").orEmpty(),
            amountText = preferences.getString("$key.amountText", "").orEmpty(),
            l1Category = preferences.getString("$key.l1Category", "MEMBERSHIP")
                ?.let { runCatching { com.nanzhufeng.expensecapture.domain.model.L1Category.valueOf(it) }.getOrDefault(com.nanzhufeng.expensecapture.domain.model.L1Category.MEMBERSHIP) }
                ?: com.nanzhufeng.expensecapture.domain.model.L1Category.MEMBERSHIP,
            currencyCode = preferences.getString("$key.currencyCode", "CNY").orEmpty(),
            l2Category = preferences.getString("$key.l2Category", "").orEmpty(),
            note = preferences.getString("$key.note", "").orEmpty(),
            cadence = preferences.getString("$key.cadence", SubscriptionCadence.MONTHLY.name)
                ?.let { runCatching { SubscriptionCadence.valueOf(it) }.getOrDefault(SubscriptionCadence.MONTHLY) }
                ?: SubscriptionCadence.MONTHLY,
            billingMonthText = preferences.getString("$key.billingMonthText", "").orEmpty(),
            billingDayText = preferences.getString("$key.billingDayText", "1").orEmpty(),
            startDateEpochDay = preferences.getLong("$key.startDateEpochDay", 0L)
        )
    }

    override fun save(planId: Long, draft: SubscriptionEditorDraft) {
        val key = SubscriptionEditorDraftStore.keyFor(planId)
        preferences.edit()
            .putBoolean("$key.present", true)
            .putString("$key.merchant", draft.merchant)
            .putString("$key.amountText", draft.amountText)
            .putString("$key.l1Category", draft.l1Category.name)
            .putString("$key.currencyCode", draft.currencyCode)
            .putString("$key.l2Category", draft.l2Category)
            .putString("$key.note", draft.note)
            .putString("$key.cadence", draft.cadence.name)
            .putString("$key.billingMonthText", draft.billingMonthText)
            .putString("$key.billingDayText", draft.billingDayText)
            .putLong("$key.startDateEpochDay", draft.startDateEpochDay)
            .apply()
        onCloudDataChanged()
    }

    override fun clear(planId: Long) {
        val key = SubscriptionEditorDraftStore.keyFor(planId)
        preferences.edit()
            .remove("$key.present")
            .remove("$key.merchant")
            .remove("$key.amountText")
            .remove("$key.l1Category")
            .remove("$key.currencyCode")
            .remove("$key.l2Category")
            .remove("$key.note")
            .remove("$key.cadence")
            .remove("$key.billingMonthText")
            .remove("$key.billingDayText")
            .remove("$key.startDateEpochDay")
            .apply()
        onCloudDataChanged()
    }

    override fun listAll(): Map<String, SubscriptionEditorDraft> = preferences.all.keys
        .asSequence()
        .filter { it.endsWith(".present") && preferences.getBoolean(it, false) }
        .map { it.removeSuffix(".present") }
        .filter { it == "new" || PLAN_KEY.matches(it) }
        .associateWith { key -> load(key.removePrefix("plan-").toLongOrNull() ?: 0L)!! }

    override fun replaceAll(drafts: Map<String, SubscriptionEditorDraft>): Boolean {
        require(drafts.keys.all { it == "new" || PLAN_KEY.matches(it) }) { "草稿键非法" }
        val editor = preferences.edit().clear()
        drafts.forEach { (key, draft) ->
            editor.putBoolean("$key.present", true)
                .putString("$key.merchant", draft.merchant)
                .putString("$key.amountText", draft.amountText)
                .putString("$key.l1Category", draft.l1Category.name)
                .putString("$key.currencyCode", draft.currencyCode)
                .putString("$key.l2Category", draft.l2Category)
                .putString("$key.note", draft.note)
                .putString("$key.cadence", draft.cadence.name)
                .putString("$key.billingMonthText", draft.billingMonthText)
                .putString("$key.billingDayText", draft.billingDayText)
                .putLong("$key.startDateEpochDay", draft.startDateEpochDay)
        }
        return editor.commit().also { committed ->
            if (committed) onCloudDataChanged()
        }
    }

    override fun mergeAll(drafts: Map<String, SubscriptionEditorDraft>): Boolean {
        require(drafts.keys.all { it == "new" || PLAN_KEY.matches(it) }) { "草稿键非法" }
        val editor = preferences.edit()
        drafts.forEach { (key, draft) ->
            if (preferences.getBoolean("$key.present", false)) return@forEach
            editor.putBoolean("$key.present", true)
                .putString("$key.merchant", draft.merchant)
                .putString("$key.amountText", draft.amountText)
                .putString("$key.l1Category", draft.l1Category.name)
                .putString("$key.currencyCode", draft.currencyCode)
                .putString("$key.l2Category", draft.l2Category)
                .putString("$key.note", draft.note)
                .putString("$key.cadence", draft.cadence.name)
                .putString("$key.billingMonthText", draft.billingMonthText)
                .putString("$key.billingDayText", draft.billingDayText)
                .putLong("$key.startDateEpochDay", draft.startDateEpochDay)
        }
        return editor.commit().also { committed ->
            if (committed) onCloudDataChanged()
        }
    }

    private companion object {
        const val PREFERENCE_NAME = "subscription_editor_drafts_v1"
        val PLAN_KEY = Regex("plan-[1-9][0-9]*")
    }
}
