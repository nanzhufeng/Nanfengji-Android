package com.nanzhufeng.expensecapture.ui.common

import android.view.HapticFeedbackConstants
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppHapticFeedbackTest {
    @Test
    fun `modern Android maps app semantics to system haptic meanings`() {
        assertEquals(
            HapticFeedbackConstants.VIRTUAL_KEY,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.KEY_PRESS, sdkInt = 35)
        )
        assertEquals(
            HapticFeedbackConstants.CLOCK_TICK,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.SNAP, sdkInt = 35)
        )
        assertEquals(
            HapticFeedbackConstants.CONFIRM,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.CONFIRM, sdkInt = 35)
        )
        assertEquals(
            HapticFeedbackConstants.CONFIRM,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.SUCCESS, sdkInt = 35)
        )
        assertEquals(
            HapticFeedbackConstants.REJECT,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.REJECT, sdkInt = 35)
        )
    }

    @Test
    fun `Android 10 and 11 receive compatible fallbacks`() {
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.SELECTION, sdkInt = 29)
        )
        assertEquals(
            HapticFeedbackConstants.VIRTUAL_KEY,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.CONFIRM, sdkInt = 29)
        )
        assertEquals(
            HapticFeedbackConstants.LONG_PRESS,
            AppHapticPolicy.feedbackConstant(AppHapticEvent.REJECT, sdkInt = 29)
        )
    }

    @Test
    fun `high value entry points use shared semantics instead of raw constants`() {
        val root = File("src/main/java/com/nanzhufeng/expensecapture")
        val shared = root.resolve("ui/common/AppHapticFeedback.kt").readText()
        val editor = root.resolve("ui/capture/ExpenseEditScreen.kt").readText()
        val datePicker = root.resolve("ui/common/AppDatePickerDialog.kt").readText()
        val review = root.resolve("ui/settings/ImageImportReviewScreen.kt").readText()
        val fileFeedback = root.resolve("ui/common/FileOperationFeedback.kt").readText()
        val skinPicker = root.resolve("ui/settings/AppSkinPicker.kt").readText()
        val home = root.resolve("ui/home/HomeScreen.kt").readText()
        val charts = root.resolve("ui/analytics/SimpleCharts.kt").readText()

        assertTrue(shared.contains("enum class AppHapticEvent"))
        assertTrue(editor.contains("AppHapticEvent.SNAP"))
        assertTrue(editor.contains("AppHapticEvent.KEY_PRESS"))
        assertTrue(editor.contains("AppHapticEvent.SELECTION"))
        assertTrue(editor.contains("AppHapticEvent.CONFIRM"))
        assertTrue(datePicker.contains("AppHapticEvent.CONFIRM"))
        assertTrue(review.contains("AppHapticEvent.REJECT"))
        assertTrue(fileFeedback.contains("AppHapticEvent.SUCCESS"))
        assertTrue(fileFeedback.contains("AppHapticEvent.REJECT"))
        assertTrue(skinPicker.contains("AppHapticEvent.SNAP"))
        assertTrue(home.contains("AppHapticEvent.SNAP"))
        assertTrue(charts.contains("AppHapticEvent.SNAP"))
        assertTrue(home.contains("nextDay != currentSelectedDay"))
        assertTrue(charts.contains("nextIndex != selectedIndex"))

        listOf(editor, datePicker, review, fileFeedback, skinPicker, home, charts).forEach { source ->
            assertFalse(source.contains("HapticFeedbackConstants"))
        }
    }

    @Test
    fun `drag selectors tick once for every crossed date or category`() {
        val root = File("src/main/java/com/nanzhufeng/expensecapture")
        val home = root.resolve("ui/home/HomeScreen.kt").readText()
        val charts = root.resolve("ui/analytics/SimpleCharts.kt").readText()
        val monthlySelector = home
            .substringAfter("fun selectDayFromX")
            .substringBefore("Card(")
        val pieDragLoop = charts
            .substringAfter("val dragState = rememberDraggableState")
            .substringBefore("val selectedColor")

        assertTrue(monthlySelector.contains("nextDay != currentSelectedDay"))
        assertTrue(monthlySelector.contains("haptics.perform(AppHapticEvent.SNAP)"))
        assertTrue(pieDragLoop.contains("nextIndex != selectedIndex"))
        assertTrue(pieDragLoop.contains("haptics.perform(AppHapticEvent.SNAP)"))
        assertFalse(pieDragLoop.contains("onDragStopped"))
    }
}
