package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.Region
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseEntryPresentationPolicyTest {
    @Test
    fun currencyUsesChineseNamesInsteadOfStorageEnums() {
        assertEquals("人民币", regionDisplayName(Region.CN))
        assertEquals("美元", regionDisplayName(Region.US))
        assertEquals("港币", regionDisplayName(Region.HK))
    }
}
