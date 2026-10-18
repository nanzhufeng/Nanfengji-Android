package com.nanzhufeng.expensecapture.ui.settings

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

/** Cached drawing asset for the font popup's ambient shadow, in physical pixels. */
internal fun createFontPopupShadow(
    surfaceWidth: Int,
    surfaceHeight: Int,
    cornerRadius: Float,
    blurRadius: Float,
    inset: Int
): Bitmap {
    val bitmap = Bitmap.createBitmap(surfaceWidth + inset * 2, surfaceHeight + inset * 2, Bitmap.Config.ARGB_8888)
    bitmap.density = Bitmap.DENSITY_NONE
    val canvas = Canvas(bitmap)
    // Blur an opaque mask in software, then apply the subtle final opacity when compositing.
    // This preserves faint outer pixels instead of rounding every translucent layer to 8-bit alpha.
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.drawRoundRect(RectF(inset.toFloat(), inset.toFloat(),
        (inset + surfaceWidth).toFloat(), (inset + surfaceHeight).toFloat()),
        cornerRadius, cornerRadius, paint)
    return bitmap
}
