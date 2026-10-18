package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.roundToInt

/** Uses the actual trigger bounds; short lists stay below it, then flip if space is tight. */
internal class SelectionPopupPosition(
    private val trigger: Rect?,
    private val margin: Int,
    private val gap: Int,
    private val shadowInset: Int,
    private val fallbackAlignment: Alignment = Alignment.Center,
    private val fallbackOffset: IntOffset = IntOffset.Zero
) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize,
        layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val row = trigger ?: return fallbackAlignment.align(popupContentSize, windowSize, layoutDirection) + fallbackOffset
        val x = (row.right.roundToInt() - popupContentSize.width + shadowInset)
            .coerceIn(margin, maxOf(margin, windowSize.width - popupContentSize.width - margin))
        val below = row.bottom.roundToInt() + gap
        val y = if (below + popupContentSize.height <= windowSize.height - margin) below
            else row.top.roundToInt() - popupContentSize.height - gap
        return IntOffset(x, y.coerceIn(margin, maxOf(margin, windowSize.height - popupContentSize.height - margin)))
    }
}
