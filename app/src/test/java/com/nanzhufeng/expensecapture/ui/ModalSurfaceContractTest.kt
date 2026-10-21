package com.nanzhufeng.expensecapture.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModalSurfaceContractTest {
    @Test
    fun allComposeModalContainersUseTheCurrentSkinSurface() {
        listOf(
            "ui/home/SpendingCalendarCard.kt",
            "ui/capture/ExpenseEditBottomSheet.kt",
            "ui/capture/CapturePanelScreen.kt",
            "ui/capture/ExpenseEditScreen.kt",
            "ui/analytics/AnalyticsScreen.kt",
            "ui/settings/CategoryManagerScreen.kt",
            "ui/settings/SettingsScreen.kt",
            "ui/settings/SubscriptionPlansScreen.kt"
        ).forEach { path ->
            val source = source(path)
            assertTrue("$path 必须读取当前皮肤", source.contains("LocalAppSkinTokens.current"))
            val usesModalSurfaceToken = source.contains("containerColor = colors.modalSurface") ||
                source.contains("color = colors.modalSurface")
            assertTrue("$path 模态面必须来自 token", usesModalSurfaceToken)
            assertFalse("$path 不得继续读取旧模态常量", source.contains("SuishoujiColors.ModalSurface"))
            assertFalse("$path 不得把模态面写死为白色", source.contains("containerColor = Color.White"))
        }
    }

    @Test
    fun appOwnedDatePickerIsCenteredSkinnedAndSharedAcrossEntrypoints() {
        val helper = source("ui/common/AppDatePickerDialog.kt")
        assertTrue(helper.contains("data class AppDatePickerColors("))
        assertTrue(helper.contains("fun AppDatePickerState.showAppDatePicker("))
        assertTrue(helper.contains("fun AppDatePickerHost("))
        assertTrue(helper.contains("LocalAppSkinTokens.current"))
        assertTrue(helper.contains("DialogProperties(usePlatformDefaultWidth = false"))
        assertTrue(helper.contains("widthIn(max = 420.dp)"))
        assertTrue(helper.contains("RoundedCornerShape(28.dp)"))
        assertTrue(helper.contains("AppDatePickerMonthGrid"))
        assertTrue(helper.contains("今天"))
        assertFalse(helper.contains("android.app.DatePickerDialog"))
        assertFalse(helper.contains("date_picker_header"))
        assertFalse(helper.contains("WhiteDatePicker"))
        listOf(
            "ui/analytics/AnalyticsScreen.kt",
            "ui/capture/CapturePanelScreen.kt",
            "ui/capture/ExpenseEditScreen.kt",
            "ui/settings/SubscriptionPlansScreen.kt"
        ).forEach { path ->
            val source = source(path)
            assertTrue("$path 必须创建当前日期窗颜色", source.contains("appDatePickerColors()"))
            assertTrue("$path 必须使用新日期窗入口", source.contains("showAppDatePicker("))
            assertTrue("$path 必须挂载统一日期窗", source.contains("AppDatePickerHost("))
            assertFalse("$path 不得继续使用白色日期窗", source.contains("showWhiteDatePicker("))
        }
        val range = source("ui/common/AppDateRangePickerDialog.kt")
        val settings = source("ui/settings/SettingsScreen.kt")
        assertTrue(settings.contains("AppDateRangePickerDialog("))
        assertTrue(range.contains("appDatePickerColors()"))
        assertTrue(range.contains("AppDatePickerMonthGrid("))
        assertTrue(range.contains("DialogProperties(usePlatformDefaultWidth = false"))
        assertTrue(range.contains("widthIn(max = 420.dp)"))
        assertTrue(range.contains("contentAlignment = Alignment.Center"))
        assertFalse(range.contains("android.app.DatePickerDialog"))

    }

    private fun source(relativePath: String): String =
        File("src/main/java/com/nanzhufeng/expensecapture/$relativePath").readText()
}
