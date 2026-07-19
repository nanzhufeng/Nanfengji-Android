package com.nanzhufeng.expensecapture.data.subscription

import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.data.repository.ManagedL2Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SubscriptionEditorDraftTest {
    @Test
    fun draftRebuildsAnUnsavedYearlyPlanUsingItsSelectedStartDate() {
        val basePlan = plan(id = 0L)
        val selectedStartDate = LocalDate.of(2028, 2, 29)
        val draft = SubscriptionEditorDraft(
            merchant = "OpenAI",
            amountText = "20.00",
            l1Category = L1Category.MEMBERSHIP,
            currencyCode = "USD",
            l2Category = "AI",
            note = "Plus 订阅",
            cadence = SubscriptionCadence.YEARLY,
            billingMonthText = "",
            billingDayText = "1",
            startDateEpochDay = selectedStartDate.toEpochDay()
        )

        val restored = draft.toPlan(basePlan)

        assertEquals("OpenAI", restored.displayName)
        assertEquals("OpenAI", restored.merchant)
        assertEquals(20.0, restored.amount, 0.0)
        assertEquals(L1Category.MEMBERSHIP, restored.l1Category)
        assertEquals(Region.US, restored.region)
        assertEquals(SubscriptionCadence.YEARLY, restored.cadence)
        assertEquals(2, restored.billingMonth)
        assertEquals(29, restored.billingDay)
        assertEquals(selectedStartDate.toEpochDay(), restored.effectiveStartEpochDay)
    }

    @Test
    fun draftKeysKeepNewAndExistingPlansSeparate() {
        assertNotEquals(SubscriptionEditorDraftStore.keyFor(0L), SubscriptionEditorDraftStore.keyFor(42L))
        assertEquals("new", SubscriptionEditorDraftStore.keyFor(0L))
        assertEquals("plan-42", SubscriptionEditorDraftStore.keyFor(42L))
    }

    @Test
    fun subscriptionChoicesIncludeExpenseCategoriesButExcludeIncome() {
        val choices = subscriptionPlanCategoryChoices(
            listOf(
                ManagedCategoryGroup(
                    l1 = L1Category.DIGITAL_SERVICE,
                    label = "通信网络",
                    l2Options = listOf(ManagedL2Category("phone", "手机话费", builtIn = true, enabled = true))
                ),
                ManagedCategoryGroup(
                    l1 = L1Category.INCOME,
                    label = "收入",
                    l2Options = listOf(ManagedL2Category("salary", "工资", builtIn = true, enabled = true))
                )
            )
        )

        assertEquals(listOf("通信网络 · 手机话费"), choices.map { it.label })
    }

    private fun plan(id: Long) = SubscriptionPlanEntity(
        id = id,
        planKey = "",
        displayName = "",
        merchant = "",
        normalizedMerchant = "",
        amount = 0.0,
        region = Region.CN,
        currencyCode = "CNY",
        accountName = "",
            l2Category = "AI",
        note = "",
        cadence = SubscriptionCadence.MONTHLY,
        billingMonth = null,
        billingDay = 1,
        effectiveStartEpochDay = 20_000L
    )
}
