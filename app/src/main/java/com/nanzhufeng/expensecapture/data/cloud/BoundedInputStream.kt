package com.nanzhufeng.expensecapture.data.cloud

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal fun InputStream.readAtMost(limit: Int): ByteArray {
    require(limit >= 0) { "读取上限不能为负数" }
    val output = ClearingByteArrayOutputStream(minOf(limit, DefaultBufferSize))
    val buffer = ByteArray(minOf(limit.coerceAtLeast(1), DefaultBufferSize))
    return try {
        var remaining = limit
        while (remaining > 0) {
            val count = read(buffer, 0, minOf(buffer.size, remaining))
            when {
                count < 0 -> break
                count > 0 -> {
                    output.write(buffer, 0, count)
                    remaining -= count
                }
                else -> {
                    val value = read()
                    if (value < 0) break
                    output.write(value)
                    remaining -= 1
                }
            }
        }
        output.toByteArray()
    } finally {
        buffer.fill(0)
        output.clearBuffer()
    }
}

private class ClearingByteArrayOutputStream(initialSize: Int) : ByteArrayOutputStream(initialSize) {
    fun clearBuffer() {
        buf.fill(0)
        reset()
    }
}

private const val DefaultBufferSize = 8 * 1024
