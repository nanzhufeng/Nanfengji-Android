package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseEditRemoveFromListContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt"
    ).readText()

    @Test
    fun `confirming remove persists immediately without explanatory copy`() {
        assertTrue(source.contains("hiddenFromDefaultViews = true\n                    removeFromListConfirmationVisible = false\n                    if (!saveInProgress && canSave) saveCurrentDraft()"))
        assertFalse(source.contains("这不会删除账单。"))
    }

    @Test
    fun `restoring to list persists immediately`() {
        assertTrue(source.contains("hiddenFromDefaultViews = false\n                                            if (!saveInProgress && canSave) saveCurrentDraft()"))
    }
}
