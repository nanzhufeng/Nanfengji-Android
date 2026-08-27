package com.nanzhufeng.expensecapture.data.subscription

import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import java.time.LocalDate

/** 编辑中的计划草稿；金额和日期保留原始输入，避免无效输入被悄悄改写。 */
data class SubscriptionEditorDraft(
    val merchant: String,
    val amountText: String,
    val l1Category: L1Category,
    val currencyCode: String,
    val l2Category: String,
    val note: String,
    val cadence: SubscriptionCadence,
    val billingMonthText: String,
    val billingDayText: String,
    val startDateEpochDay: Long
) {
    fun toPlan(basePlan: SubscriptionPlanEntity): SubscriptionPlanEntity = basePlan.copy(
        displayName = merchant.trim(),
        merchant = merchant,
        amount = amountText.toDoubleOrNull() ?: 0.0,
        l1Category = l1Category,
        region = regionForCurrency(currencyCode),
        currencyCode = currencyCode,
        accountName = "",
        l2Category = l2Category,
        note = note,
        cadence = cadence,
        billingMonth = if (cadence == SubscriptionCadence.YEARLY) LocalDate.ofEpochDay(startDateEpochDay).monthValue else null,
        billingDay = if (cadence == SubscriptionCadence.YEARLY) LocalDate.ofEpochDay(startDateEpochDay).dayOfMonth else billingDayText.toIntOrNull() ?: 0,
        effectiveStartEpochDay = startDateEpochDay
    )

    companion object {
        fun fromPlan(plan: SubscriptionPlanEntity, defaultL2: String): SubscriptionEditorDraft = SubscriptionEditorDraft(
            merchant = plan.merchant,
            amountText = if (plan.amount == 0.0) "" else plan.amount.toString(),
            l1Category = plan.l1Category,
            currencyCode = plan.currencyCode,
            l2Category = plan.l2Category.ifBlank { defaultL2 },
            note = plan.note,
            cadence = plan.cadence,
            billingMonthText = "",
            billingDayText = plan.billingDay.toString(),
            startDateEpochDay = plan.effectiveStartEpochDay
        )

        private fun regionForCurrency(currency: String): Region = when (currency) {
            "USD" -> Region.US
            "HKD" -> Region.HK
            else -> Region.CN
        }
    }
}

data class SubscriptionPlanCategoryChoice(
    val l1Category: L1Category,
    val l2Category: String,
    val label: String
)

fun subscriptionPlanCategoryChoices(groups: List<ManagedCategoryGroup>): List<SubscriptionPlanCategoryChoice> =
    groups.filter { it.l1 != L1Category.INCOME }
        .flatMap { group ->
            group.l2Options.filter { it.enabled }.map { option ->
                SubscriptionPlanCategoryChoice(
                    l1Category = group.l1,
                    l2Category = option.name,
                    label = "${group.label} · ${option.name}"
                )
            }
        }
