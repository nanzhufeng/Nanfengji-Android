package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerExportPresentationTest {
    @Test
    fun readableCsvKeepsOnlyUserFacingColumnsWithoutInternalDuplicates() {
        val csv = ReadableLedgerCsvExporter.export(listOf(expense()), ZoneId.of("Asia/Shanghai"))
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')

        assertEquals(10, header.size)
        assertTrue(header.containsAll(listOf("记录编号", "金额", "日期时间", "备注", "来源")))
        assertFalse(header.contains("金额明细"))
        assertFalse(header.contains("实际金额"))
        assertFalse(header.contains("商家或订单"))
        assertFalse(header.contains("退款"))
        assertFalse(csv.contains("normalizedMerchant"))
        assertFalse(csv.contains("importEvidence"))
        assertFalse(csv.contains("userRemarkSet"))
    }

    @Test
    fun fileNameContainsDateBrandRangeAndKind() {
        val name = LedgerExportFileName.create(
            range = ExportDateRange.all(),
            kind = "流水",
            extension = "xlsx",
            today = LocalDate.of(2026, 7, 19)
        )

        assertEquals("20260719_南枫记_全部_流水.xlsx", name)
    }

    @Test
    fun allFileNameSegmentsUseUnderscores() {
        assertEquals(
            "20260719_南枫记_2026年07月至2026年07月_流水图片.zip",
            NanfengjiFileName.create(
                date = LocalDate.of(2026, 7, 19),
                range = "2026年07月 至 2026年07月",
                kind = "流水图片",
                extension = "ZIP"
            )
        )
    }

    private fun expense() = ExpenseEntity(
        id = 42,
        amount = 26.60,
        merchant = "鲜邻优选超市",
        normalizedMerchant = "鲜邻优选超市",
        rawText = "内部 OCR 原文",
        l1Category = L1Category.SHOPPING,
        l2Category = "日用百货",
        region = Region.CN,
        timestamp = 1_752_912_000_000L,
        source = SourceType.TAOBAO,
        confidence = 0.9,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "export-row"
    )
}
