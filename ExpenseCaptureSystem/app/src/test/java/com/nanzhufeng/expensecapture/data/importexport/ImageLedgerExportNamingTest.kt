package com.nanzhufeng.expensecapture.data.importexport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageLedgerExportNamingTest {
    @Test
    fun `zip page names are portable across mac windows and android`() {
        val name = ImageLedgerExporter.zipPageEntryName(7)

        assertEquals("Nanfengji_Ledger_007.png", name)
        assertTrue(name.all { it.code in 0x20..0x7E })
    }
}
