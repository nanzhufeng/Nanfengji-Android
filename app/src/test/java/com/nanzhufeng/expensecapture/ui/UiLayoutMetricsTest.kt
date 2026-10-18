package com.nanzhufeng.expensecapture.ui

import com.nanzhufeng.expensecapture.ui.navigation.bottomBarHorizontalInsetFor
import com.nanzhufeng.expensecapture.ui.navigation.bottomBarItemHorizontalPaddingFor
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.analytics.PieLegendRowSpacing
import com.nanzhufeng.expensecapture.ui.analytics.ExpandedScreenDonutMaxWidth
import com.nanzhufeng.expensecapture.ui.common.ExpandedEditFieldColumnCount
import com.nanzhufeng.expensecapture.ui.common.ExpandedNumberPadMaxWidth
import com.nanzhufeng.expensecapture.ui.common.ExpandedReadingMaxWidth
import com.nanzhufeng.expensecapture.ui.common.ExpandedScreenMinWidth
import com.nanzhufeng.expensecapture.ui.common.editFieldColumnCountFor
import com.nanzhufeng.expensecapture.ui.common.isExpandedScreenWidth
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.capture.EntryTypeTabsFontSize
import com.nanzhufeng.expensecapture.ui.capture.EntryTypeTabsWidthFraction
import com.nanzhufeng.expensecapture.ui.home.HomeHorizontalMargin
import com.nanzhufeng.expensecapture.ui.home.homeContentWidthFor
import com.nanzhufeng.expensecapture.ui.settings.recordMethodActionEnabled
import com.nanzhufeng.expensecapture.ui.settings.SkinPickerCardWidthFraction
import com.nanzhufeng.expensecapture.ui.settings.SkinPickerMaxCardWidth
import com.nanzhufeng.expensecapture.ui.settings.SkinPickerCardHeight
import com.nanzhufeng.expensecapture.ui.settings.SkinPickerTrackHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiLayoutMetricsTest {
    @Test
    fun homeUsesOneCenteredCardTrackAcrossOuterAndInnerDisplays() {
        assertEquals(16.dp, HomeHorizontalMargin)
        assertEquals(381.dp, homeContentWidthFor(413.dp))
        assertEquals(352.dp, homeContentWidthFor(384.dp))
        assertEquals(608.dp, homeContentWidthFor(640.dp))
        assertEquals(782.dp, homeContentWidthFor(814.dp))
        assertEquals(1040.dp, homeContentWidthFor(1400.dp))
    }

    @Test
    fun skinPickerKeepsAnExtraLongLowProfileStripWithNeighborPreview() {
        assertEquals(0.985f, SkinPickerCardWidthFraction, 0f)
        assertEquals(720.dp, SkinPickerMaxCardWidth)
        assertEquals(84.dp, SkinPickerCardHeight)
        assertEquals(252.dp, SkinPickerTrackHeight)
    }

    @Test
    fun entryTypeTabsKeepTheRequestedExpandedWidthAndTextSize() {
        assertEquals(0.85f, EntryTypeTabsWidthFraction, 0f)
        assertEquals(12.5f, EntryTypeTabsFontSize.value, 0f)
    }

    @Test
    fun pieLegendRowsKeepOneAndHalfTimesVerticalSpacing() {
        assertEquals(10.5f, PieLegendRowSpacing.value, 0f)
    }

    @Test
    fun donutChartKeepsTheOuterScreenScaleOnExpandedDisplays() {
        assertEquals(380f, ExpandedScreenDonutMaxWidth.value, 0f)
    }

    @Test
    fun expandedScreensKeepTheApprovedWidthAndFieldMetrics() {
        assertEquals(640.dp, ExpandedScreenMinWidth)
        assertEquals(720.dp, ExpandedReadingMaxWidth)
        assertEquals(720.dp, ExpandedNumberPadMaxWidth)
        assertEquals(2, ExpandedEditFieldColumnCount)
        assertFalse(isExpandedScreenWidth(639.dp))
        assertTrue(isExpandedScreenWidth(640.dp))
        assertEquals(1, editFieldColumnCountFor(639.dp))
        assertEquals(2, editFieldColumnCountFor(640.dp))
        assertNull(readingMaxWidthFor(639.dp))
        assertEquals(720.dp, readingMaxWidthFor(640.dp))
    }

    @Test
    fun expandedBottomBar_movesEdgeTabsInwardWithStableItemWidth() {
        assertEquals(12.dp, bottomBarHorizontalInsetFor(384.dp))
        assertEquals(18.dp, bottomBarHorizontalInsetFor(439.dp))
        assertEquals(44.dp, bottomBarHorizontalInsetFor(440.dp))
        assertEquals(12.dp, bottomBarItemHorizontalPaddingFor(384.dp))
        assertEquals(18.dp, bottomBarItemHorizontalPaddingFor(413.dp))
        assertEquals(30.dp, bottomBarItemHorizontalPaddingFor(509.dp))
    }

    @Test
    fun bottomBarKeepsTabPositionsStableWhenSelectionChanges() {
        assertEquals(8.dp, bottomBarItemHorizontalPaddingFor(340.dp))
        assertEquals(12.dp, bottomBarItemHorizontalPaddingFor(384.dp))
        assertEquals(18.dp, bottomBarItemHorizontalPaddingFor(413.dp))
        assertEquals(30.dp, bottomBarItemHorizontalPaddingFor(509.dp))
    }

    @Test
    fun bottomBarLabelsNeverWrapOnCompactPhones() {
        val source = java.io.File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val item = source.substringAfter("private fun BottomItem(")

        assertTrue(item.contains("maxLines = 1"))
        assertTrue(item.contains("softWrap = false"))
    }

    @Test
    fun importingDisablesOnlyTableAndImageRecordActions() {
        assertFalse(recordMethodActionEnabled(SourceType.CSV, isImporting = true))
        assertFalse(recordMethodActionEnabled(SourceType.IMAGE, isImporting = true))
        assertTrue(recordMethodActionEnabled(SourceType.MANUAL, isImporting = true))
        assertTrue(recordMethodActionEnabled(SourceType.CSV, isImporting = false))
    }

}
