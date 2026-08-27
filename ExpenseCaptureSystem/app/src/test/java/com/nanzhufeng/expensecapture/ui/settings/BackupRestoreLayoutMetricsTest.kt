package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRestoreLayoutMetricsTest {
    @Test
    fun `backup page uses the approved vertical reading rhythm`() {
        assertEquals(40.dp, BackupRestoreTopPadding)
        assertEquals(12.dp, BackupRestoreCardSpacing)
    }
}
