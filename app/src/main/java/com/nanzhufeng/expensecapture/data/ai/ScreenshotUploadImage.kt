package com.nanzhufeng.expensecapture.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Transport copy only. Keep evidence bytes, dimensions and all visible fields unchanged. */
internal object ScreenshotUploadImage {
    data class Encoded(val bytes: ByteArray, val mime: String)
    fun encode(original: ByteArray): Encoded {
        val png = original.size >= 8 && original.copyOfRange(0, 8).contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
        val fallback = Encoded(original, if (png) "image/png" else "image/jpeg")
        if (original.size < 256 * 1024) return fallback
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(original, 0, original.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth.toLong() * bounds.outHeight > 12_000_000L) return fallback
            val bitmap = BitmapFactory.decodeByteArray(original, 0, original.size) ?: return fallback
            try {
                // Transparent content must not acquire an opaque background.
                if (bitmap.hasAlpha()) {
                    val row = IntArray(bitmap.width)
                    for (y in 0 until bitmap.height) {
                        bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
                        if (row.any { (it ushr 24) != 255 }) return fallback
                    }
                    bitmap.setHasAlpha(false)
                }
                val output = java.io.ByteArrayOutputStream()
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)) return fallback
                val encoded = output.toByteArray()
                if (encoded.size < original.size) Encoded(encoded, "image/jpeg") else fallback
            } finally { bitmap.recycle() }
        }.getOrDefault(fallback)
    }
}
