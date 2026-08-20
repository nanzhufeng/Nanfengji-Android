package com.nanzhufeng.expensecapture.domain.privacy

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** RFC 6238 的本地 TOTP 实现；仅接收应用本机解密后的种子。 */
object Totp {
    private const val TIME_STEP_SECONDS = 30L
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun generateSecret(byteCount: Int = 20): String {
        require(byteCount >= 16) { "TOTP 种子长度不足" }
        return ByteArray(byteCount).also(java.security.SecureRandom()::nextBytes).let(::base32Encode)
    }

    fun code(secret: String, epochMillis: Long, digits: Int = 6): String {
        require(digits in 6..8) { "TOTP 位数不支持" }
        val counter = epochMillis / 1_000L / TIME_STEP_SECONDS
        val digest = Mac.getInstance("HmacSHA1").apply {
            init(SecretKeySpec(base32Decode(secret), "HmacSHA1"))
        }.doFinal(ByteBuffer.allocate(Long.SIZE_BYTES).putLong(counter).array())
        val offset = digest.last().toInt() and 0x0f
        val binary = ((digest[offset].toInt() and 0x7f) shl 24) or
            ((digest[offset + 1].toInt() and 0xff) shl 16) or
            ((digest[offset + 2].toInt() and 0xff) shl 8) or
            (digest[offset + 3].toInt() and 0xff)
        val modulo = when (digits) { 6 -> 1_000_000; 7 -> 10_000_000; else -> 100_000_000 }
        return (binary % modulo).toString().padStart(digits, '0')
    }

    fun verify(secret: String, candidate: String, epochMillis: Long): Boolean {
        val normalized = candidate.filter(Char::isDigit)
        return normalized.length == 6 && (-1L..1L).any { drift ->
            code(secret, epochMillis + drift * TIME_STEP_SECONDS * 1_000L) == normalized
        }
    }

    private fun base32Encode(bytes: ByteArray): String {
        val output = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        bytes.forEach { value ->
            buffer = (buffer shl 8) or (value.toInt() and 0xff)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                output.append(BASE32_ALPHABET[(buffer shr (bitsLeft - 5)) and 0x1f])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) output.append(BASE32_ALPHABET[(buffer shl (5 - bitsLeft)) and 0x1f])
        return output.toString()
    }

    private fun base32Decode(value: String): ByteArray {
        val normalized = value.uppercase().filterNot { it == ' ' || it == '-' }
        require(normalized.isNotEmpty()) { "TOTP 种子为空" }
        val output = ArrayList<Byte>()
        var buffer = 0
        var bitsLeft = 0
        normalized.forEach { character ->
            val index = BASE32_ALPHABET.indexOf(character)
            require(index >= 0) { "TOTP 种子格式无效" }
            buffer = (buffer shl 5) or index
            bitsLeft += 5
            if (bitsLeft >= 8) {
                output += ((buffer shr (bitsLeft - 8)) and 0xff).toByte()
                bitsLeft -= 8
            }
        }
        return output.toByteArray()
    }
}
