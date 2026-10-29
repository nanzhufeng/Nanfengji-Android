package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetup
import com.nanzhufeng.expensecapture.data.repository.LedgerSourceStatus
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CapturePanelUiStateTest {
    @Test
    fun csvAndXlsxStatusesShareOneImportStatus() = runTest {
        val sourceStatuses = MutableStateFlow(
            listOf(
                LedgerSourceStatus(SourceType.CSV, 2, 100L),
                LedgerSourceStatus(SourceType.XLSX, 3, 200L)
            )
        )
        val setups = MutableStateFlow(emptyList<NotificationSourceSetup>())

        val state = capturePanelUiStates(sourceStatuses, setups).first()

        assertEquals(1, state.sourceStatuses.count { it.label == "表格导入" })
        assertEquals(5, state.sourceStatuses.single { it.source == SourceType.CSV }.count)
        assertEquals(200L, state.sourceStatuses.single { it.source == SourceType.CSV }.latestTimestamp)
    }

    @Test
    fun notificationSetupRemainsIndependentAndRecordMethodsKeepStableOrder() = runTest {
        val sourceStatuses = MutableStateFlow(
            listOf(
                LedgerSourceStatus(SourceType.MANUAL, 1, 3L),
                LedgerSourceStatus(SourceType.IMAGE, 1, 2L),
                LedgerSourceStatus(SourceType.ONE_SHOT_CAPTURE, 2, 4L),
                LedgerSourceStatus(SourceType.XLSX, 1, 1L)
            )
        )
        val setups = MutableStateFlow(emptyList<NotificationSourceSetup>())

        val state = capturePanelUiStates(sourceStatuses, setups).first()

        assertEquals(
            listOf(SourceType.ONE_SHOT_CAPTURE, SourceType.CSV, SourceType.IMAGE, SourceType.MANUAL),
            state.sourceStatuses.recordMethodStatuses().map { it.source }
        )
        assertTrue(state.notificationSourceSetups.isEmpty())
        assertEquals("美团", SourceType.MEITUAN_MONTHLY_PAY.displayLabel())
        assertEquals("京东", SourceType.JD_BAITIAO.displayLabel())
    }
}
