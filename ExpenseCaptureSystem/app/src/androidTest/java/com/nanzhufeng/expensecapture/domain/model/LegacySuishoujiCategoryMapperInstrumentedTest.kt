package com.nanzhufeng.expensecapture.domain.model

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.importexport.CsvImporter
import com.nanzhufeng.expensecapture.data.importexport.XlsxImporter
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LegacySuishoujiCategoryMapperInstrumentedTest {
    @Test
    fun legacyMealAliasesResolveToCurrentFoodMeal() {
        assertEquals(
            CategoryChoice(L1Category.FOOD, "正餐"),
            LegacySuishoujiCategoryMapper.map("食品酒水", "早午晚餐")
        )
    }

    @Test
    fun verifiedLegacyGroupsResolveOnlyToCurrentCatalogChoices() {
        val scenarios = listOf(
            LegacyScenario("食品酒水", "早餐", L1Category.FOOD, "早餐"),
            LegacyScenario("食", "零食水果", L1Category.FOOD, "零食水果"),
            LegacyScenario("食品酒水", "饮料奶茶咖啡", L1Category.FOOD, "饮料咖啡"),
            LegacyScenario("食品酒水", "外出美食", L1Category.FOOD, "外卖聚餐"),
            LegacyScenario("食品酒水", "烟酒茶", L1Category.FOOD, "饮料咖啡"),
            LegacyScenario("行车交通", "公共交通", L1Category.TRANSPORT, "打车公交"),
            LegacyScenario("出行", "地铁", L1Category.TRANSPORT, "地铁高铁"),
            LegacyScenario("行车交通", "机票", L1Category.TRANSPORT, "飞机出行"),
            LegacyScenario("行车交通", "停车费", L1Category.TRANSPORT, "加油停车"),
            LegacyScenario("行", "共享单车", L1Category.TRANSPORT, "共享出行"),
            LegacyScenario("住房", "房租", L1Category.LIVING, "房租房贷"),
            LegacyScenario("住", "水电费", L1Category.LIVING, "水电燃气"),
            LegacyScenario("居家物业", "维修保养", L1Category.LIVING, "物业维修"),
            LegacyScenario("居家生活", "家居家电", L1Category.LIVING, "家居家电"),
            LegacyScenario("居家物业", "日常用品", L1Category.SHOPPING, "日用百货"),
            LegacyScenario("购物消费", "电子数码", L1Category.SHOPPING, "数码硬件"),
            LegacyScenario("衣", "衣服裤子", L1Category.SHOPPING, "衣物鞋包"),
            LegacyScenario("衣服", "洗护用品", L1Category.SHOPPING, "个护清洁"),
            LegacyScenario("交流通讯", "手机费", L1Category.DIGITAL_SERVICE, "手机话费"),
            LegacyScenario("交流通讯", "上网费", L1Category.DIGITAL_SERVICE, "宽带网络"),
            LegacyScenario("学习进修", "培训进修", L1Category.LEARNING, "课程培训"),
            LegacyScenario("学习进修", "书报杂志", L1Category.LEARNING, "书籍资料"),
            LegacyScenario("学习", "工具", L1Category.LEARNING, "学习工具"),
            LegacyScenario("医疗保健", "药品费", L1Category.HEALTH, "药品"),
            LegacyScenario("医疗保健", "治疗费", L1Category.HEALTH, "门诊医院"),
            LegacyScenario("医疗保健", "保健费", L1Category.HEALTH, "健康用品"),
            LegacyScenario("人情费用", "红包", L1Category.SOCIAL, "红包礼金"),
            LegacyScenario("人情往来", "送礼请客", L1Category.SOCIAL, "社交往来"),
            LegacyScenario("送", "送礼请客", L1Category.SOCIAL, "社交往来"),
            LegacyScenario("休闲娱乐", "电影票", L1Category.ENTERTAINMENT, "电影演出"),
            LegacyScenario("玩", "玩乐", L1Category.ENTERTAINMENT, "休闲玩乐"),
            LegacyScenario("娱乐", "旅游", L1Category.ENTERTAINMENT, "旅游度假"),
            LegacyScenario("捐赠", "慈善捐助", L1Category.DONATION, "公益捐赠"),
            LegacyScenario("金融保险", "银行手续", L1Category.OTHER_ABNORMAL, "其他消费")
        )

        scenarios.forEach { scenario ->
            val actual = LegacySuishoujiCategoryMapper.map(scenario.primary, scenario.secondary)
            assertEquals("${scenario.primary}/${scenario.secondary}", scenario.choice, actual)
            assertTrue(
                "${scenario.primary}/${scenario.secondary} 返回了目录外分类",
                actual?.l2 in CategoryCatalog.l2OptionsFor(actual?.l1 ?: L1Category.OTHER_ABNORMAL)
            )
        }
    }

    @Test
    fun ambiguousLegacyPairsRemainUnmappedForManualReview() {
        assertNull(LegacySuishoujiCategoryMapper.map("玄学", "法器和符"))
        assertNull(LegacySuishoujiCategoryMapper.map("其他杂项", "烂账损失"))
        assertNull(LegacySuishoujiCategoryMapper.map("食", "水、水果、饮料、奶茶"))
        assertNull(LegacySuishoujiCategoryMapper.map("食品", "水果、奶茶、饮料"))
        assertNull(LegacySuishoujiCategoryMapper.map("衣服饰品", "化妆饰品"))
    }

    @Test
    fun highConfidenceArchivePairsMapToCurrentCatalog() {
        val scenarios = listOf(
            LegacyScenario("生活", "会员", L1Category.MEMBERSHIP, "其他会员"),
            LegacyScenario("生活", "数码产品", L1Category.SHOPPING, "数码硬件"),
            LegacyScenario("生活", "药品", L1Category.HEALTH, "药品"),
            LegacyScenario("出行", "公交地铁", L1Category.TRANSPORT, "打车公交"),
            LegacyScenario("医疗教育", "药品费", L1Category.HEALTH, "药品"),
            LegacyScenario("生活", "洗护用品", L1Category.SHOPPING, "个护清洁"),
            LegacyScenario("生活", "党费", L1Category.SOCIAL, "组织会费"),
            LegacyScenario("生活", "护肤品", L1Category.SHOPPING, "个护清洁"),
            LegacyScenario("生活", "绿植", L1Category.SHOPPING, "日用百货"),
            LegacyScenario("生活", "书", L1Category.LEARNING, "书籍资料"),
            LegacyScenario("生活", "书籍", L1Category.LEARNING, "书籍资料"),
            LegacyScenario("生活", "会员账号", L1Category.MEMBERSHIP, "其他会员"),
            LegacyScenario("生活", "理发", L1Category.SHOPPING, "个护清洁"),
            LegacyScenario("购物消费", "书报杂志", L1Category.LEARNING, "书籍资料"),
            LegacyScenario("出差旅游", "住宿费", L1Category.ENTERTAINMENT, "旅游度假"),
            LegacyScenario("行车交通", "私家车费用", L1Category.TRANSPORT, "加油停车"),
            LegacyScenario("医疗教育", "学费", L1Category.LEARNING, "课程培训")
        )

        scenarios.forEach { scenario ->
            assertEquals(
                "${scenario.primary}/${scenario.secondary}",
                scenario.choice,
                LegacySuishoujiCategoryMapper.map(scenario.primary, scenario.secondary)
            )
        }
    }

    @Test
    fun ambiguousArchivePairsStayUnmappedInsteadOfBeingForcedIntoCurrentL2() {
        assertNull(LegacySuishoujiCategoryMapper.map("生活", "其他"))
        assertNull(LegacySuishoujiCategoryMapper.map("行车交通", "飞机高铁"))
        assertNull(LegacySuishoujiCategoryMapper.map("食品", "水果、奶茶、饮料"))
    }

    @Test
    fun broadCategoryWordsDoNotOverrideSpecificProductEvidence() {
        val scenarios = listOf(
            "衣" to ("苹果 40W 电源适配器" to CategoryChoice(L1Category.SHOPPING, "数码硬件")),
            "网络" to ("手机壳" to CategoryChoice(L1Category.SHOPPING, "数码硬件")),
            "书" to ("奶茶" to CategoryChoice(L1Category.FOOD, "饮料咖啡")),
            "药" to ("火车票" to CategoryChoice(L1Category.TRANSPORT, "地铁高铁")),
            "筷" to ("玻璃酸钠滴眼液" to CategoryChoice(L1Category.HEALTH, "健康用品"))
        )

        scenarios.forEach { (primary, evidence) ->
            assertEquals(
                "$primary/${evidence.first}",
                evidence.second,
                CategoryClassifier.classifyExpense(primaryCategory = primary, merchant = evidence.first)
            )
        }
    }

    @Test
    fun paymentAndRegionTermsDoNotDecideExpenseCategory() {
        listOf("PayPal", "Wise", "港卡", "美区账号", "Wise 美区账号").forEach { text ->
            assertEquals(
                text,
                L1Category.OTHER_ABNORMAL,
                CategoryClassifier.classifyExpense(merchant = text).l1
            )
        }
    }

    @Test
    fun originalSuishoujiCsvFallsBackToLegacyMappingWithoutSpecificEvidence() {
        val csv = """
            交易类型,日期,一级分类,二级分类,账户1,账户币种,金额,商家,备注
            支出,2026-07-10 12:30:00,食品酒水,早午晚餐,Wise 美区账号,USD,88.50,Wise 美区账号,
        """.trimIndent()

        val restored = CsvImporter.parse(csv, "原始随手记.csv").single()

        assertEquals(L1Category.FOOD, restored.l1Category)
        assertEquals("正餐", restored.l2Category)
    }

    @Test
    fun originalSuishoujiXlsxFallsBackToLegacyMappingWithoutSpecificEvidence() {
        val restored = XlsxImporter.parse(suishoujiWorkbook(), "原始随手记.xlsx").single()

        assertEquals(L1Category.DIGITAL_SERVICE, restored.l1Category)
        assertEquals("手机话费", restored.l2Category)
    }

    @Test
    fun nonExpenseSuishoujiRowsDoNotUseLegacyMapper() {
        val csv = """
            交易类型,日期,一级分类,二级分类,账户1,账户币种,金额,商家,备注
            退款,2026-07-10 12:30:00,食品酒水,早午晚餐,现金,CNY,10.00,,
            还款,2026-07-10 12:31:00,食品酒水,早午晚餐,现金,CNY,20.00,,
            转账,2026-07-10 12:32:00,食品酒水,早午晚餐,现金,CNY,30.00,,
        """.trimIndent()

        val csvRows = CsvImporter.parse(csv, "非支出.csv")
        val xlsxRow = XlsxImporter.parse(
            suishoujiWorkbook(
                eventType = "退款",
                primaryCategory = "食品酒水",
                secondaryCategory = "早午晚餐",
                merchant = ""
            ),
            "非支出.xlsx"
        ).single()

        assertEquals(3, csvRows.size)
        csvRows.forEach { row ->
            assertEquals(L1Category.OTHER_ABNORMAL, row.l1Category)
            assertEquals("其他消费", row.l2Category)
        }
        assertEquals(L1Category.OTHER_ABNORMAL, xlsxRow.l1Category)
        assertEquals("其他消费", xlsxRow.l2Category)
    }

    @Test
    fun ambiguousLegacyCategoryWithoutRealEvidenceStaysOther() {
        val csv = """
            交易类型,日期,一级分类,二级分类,账户1,账户币种,金额,商家,备注
            支出,2026-07-10 12:30:00,食,水水果饮料奶茶,现金,CNY,10.00,,
        """.trimIndent()

        val csvRow = CsvImporter.parse(csv, "歧义.csv").single()
        val xlsxRow = XlsxImporter.parse(
            suishoujiWorkbook(
                primaryCategory = "食",
                secondaryCategory = "水水果饮料奶茶",
                merchant = ""
            ),
            "歧义.xlsx"
        ).single()

        listOf(csvRow, xlsxRow).forEach { row ->
            assertEquals(L1Category.OTHER_ABNORMAL, row.l1Category)
            assertEquals("其他消费", row.l2Category)
        }
    }

    @Test
    fun simpleCsvNamedCategoryUsesCurrentCatalogL2() {
        val csv = """
            date,amount,merchant,category,note
            2026-07-10,42.80,测试商家,Food,
        """.trimIndent()

        val restored = CsvImporter.parse(csv, "简易.csv").single()

        assertEquals(L1Category.FOOD, restored.l1Category)
        assertEquals(CategoryCatalog.defaultL2(L1Category.FOOD), restored.l2Category)
        assertTrue(restored.l2Category in CategoryCatalog.l2OptionsFor(restored.l1Category))
    }

    @Test
    fun bareDonationCharacterDoesNotDecideCategory() {
        assertEquals(
            CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费"),
            CategoryClassifier.classifyExpense(merchant = "捐")
        )
        assertEquals(
            CategoryChoice(L1Category.DONATION, "公益捐赠"),
            CategoryClassifier.classifyExpense(merchant = "公益捐赠")
        )
    }

    private data class LegacyScenario(
        val primary: String,
        val secondary: String,
        val l1: L1Category,
        val l2: String
    ) {
        val choice = CategoryChoice(l1, l2)
    }

    private fun suishoujiWorkbook(
        eventType: String = "支出",
        primaryCategory: String = "交流通讯",
        secondaryCategory: String = "手机费",
        merchant: String = "PayPal",
        note: String = ""
    ): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.writeEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="支出" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>""".trimIndent()
            )
            zip.writeEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                    </Relationships>""".trimIndent()
            )
            zip.writeEntry(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
                      <row r="1">
                        ${inlineCell("A1", "交易类型")}${inlineCell("B1", "日期")}
                        ${inlineCell("C1", "一级分类")}${inlineCell("D1", "二级分类")}
                        ${inlineCell("E1", "账户1")}${inlineCell("F1", "账户币种")}
                        ${inlineCell("G1", "金额")}${inlineCell("H1", "商家")}${inlineCell("I1", "备注")}
                      </row>
                      <row r="2">
                        ${inlineCell("A2", eventType)}${inlineCell("B2", "2026-07-10 12:30:00")}
                        ${inlineCell("C2", primaryCategory)}${inlineCell("D2", secondaryCategory)}
                        ${inlineCell("E2", "港卡")}${inlineCell("F2", "HKD")}
                        <c r="G2"><v>88.50</v></c>${inlineCell("H2", merchant)}${inlineCell("I2", note)}
                      </row>
                    </sheetData></worksheet>""".trimIndent()
            )
        }
        return output.toByteArray()
    }

    private fun inlineCell(reference: String, value: String): String =
        "<c r=\"$reference\" t=\"inlineStr\"><is><t>$value</t></is></c>"

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
