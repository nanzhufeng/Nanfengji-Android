package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val ExpandedScreenMinWidth = 640.dp
internal val ExpandedReadingMaxWidth = 720.dp
internal val ExpandedNumberPadMaxWidth = 720.dp
internal val CompactPhoneWidthThreshold = 400.dp
internal const val ExpandedEditFieldColumnCount = 2

internal fun isCompactPhoneWidth(width: Dp): Boolean = width < CompactPhoneWidthThreshold

internal fun isExpandedScreenWidth(width: Dp): Boolean = width >= ExpandedScreenMinWidth

internal fun editFieldColumnCountFor(width: Dp): Int =
    if (isExpandedScreenWidth(width)) ExpandedEditFieldColumnCount else 1

internal fun readingMaxWidthFor(width: Dp): Dp? =
    ExpandedReadingMaxWidth.takeIf { isExpandedScreenWidth(width) }
