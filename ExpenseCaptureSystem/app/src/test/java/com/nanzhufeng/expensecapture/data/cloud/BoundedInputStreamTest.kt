package com.nanzhufeng.expensecapture.data.cloud

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BoundedInputStreamTest {
    @Test
    fun `reads only the requested byte limit`() {
        val source = ByteArray(32) { it.toByte() }

        val result = ByteArrayInputStream(source).readAtMost(9)

        assertArrayEquals(source.copyOf(9), result)
    }

    @Test
    fun `returns all bytes when stream is shorter than limit`() {
        val source = "nanfeng-cloud".encodeToByteArray()

        val result = ByteArrayInputStream(source).readAtMost(64)

        assertArrayEquals(source, result)
    }

    @Test
    fun `handles streams that temporarily report zero bytes`() {
        val source = object : InputStream() {
            private val delegate = ByteArrayInputStream(byteArrayOf(1, 2, 3))
            private var firstBulkRead = true

            override fun read(): Int = delegate.read()

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (firstBulkRead) {
                    firstBulkRead = false
                    return 0
                }
                return delegate.read(buffer, offset, length)
            }
        }

        assertArrayEquals(byteArrayOf(1, 2, 3), source.readAtMost(4))
    }

    @Test
    fun `zero limit does not consume the stream`() {
        val source = ByteArrayInputStream(byteArrayOf(7))

        assertEquals(0, source.readAtMost(0).size)
        assertEquals(7, source.read())
    }
}
