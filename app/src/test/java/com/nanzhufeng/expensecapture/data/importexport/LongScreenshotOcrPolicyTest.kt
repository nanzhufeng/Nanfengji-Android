package com.nanzhufeng.expensecapture.data.importexport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongScreenshotOcrPolicyTest {
    @Test
    fun darkLedgerTileUsesOnlyTheTwoLedgerFocusedPasses() {
        assertEquals(
            listOf(
                OcrPreprocessKind.DARK_LEDGER_CROP,
                OcrPreprocessKind.DARK_HIGH_CONTRAST
            ),
            LongScreenshotOcrPolicy.tilePreprocessKinds(isMostlyDark = true)
        )
    }

    @Test
    fun darkLongLedgerDoesNotAddTheRedundantDetailPass() {
        assertFalse(
            LongScreenshotOcrPolicy.shouldRunDetailPass(
                sourceWidth = 2248,
                isMostlyDark = true
            )
        )
        assertTrue(
            LongScreenshotOcrPolicy.shouldRunDetailPass(
                sourceWidth = 2248,
                isMostlyDark = false
            )
        )
    }

    @Test
    fun brightFindN5MeituanLongScreenshotUsesFocusedOrderCrops() {
        assertTrue(
            LongScreenshotOcrPolicy.shouldRunFocusedOrderCrops(
                sourceWidth = 2248,
                sourceHeight = 3376,
                isMostlyDark = false
            )
        )
    }
}
