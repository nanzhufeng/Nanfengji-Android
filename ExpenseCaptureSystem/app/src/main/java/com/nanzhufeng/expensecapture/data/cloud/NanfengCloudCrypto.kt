package com.nanzhufeng.expensecapture.data.cloud

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class WrappedCloudSecret(
    val ciphertext: String,
    val salt: String,
    val nonce: String,
    val iterations: Int
)

data class EncryptedCloudPayload(
    val ciphertext: String,
    val nonce: String,
    val sha256: String,
    val plaintextBytes: Int
)

object NanfengCloudCrypto {
    const val PasswordKdfIterations = 310_000
    const val RecoveryKdfIterations = 180_000
    private const val KeyBytes = 32
    private const val SaltBytes = 16
    private const val NonceBytes = 12
    private const val GcmTagBits = 128
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun generateVaultKey(): ByteArray = ByteArray(KeyBytes).also(random::nextBytes)

    fun generateRecoveryCode(): CharArray = encoder.encodeToString(
        ByteArray(KeyBytes).also(random::nextBytes)
    ).toCharArray()

    fun wrapVaultKey(vaultKey: ByteArray, secret: CharArray, iterations: Int): WrappedCloudSecret {
        require(vaultKey.size == KeyBytes) { "云端保险库密钥长度无效" }
        require(secret.size >= 8) { "加密凭据长度不足" }
        require(iterations in 100_000..2_000_000) { "KDF 参数超出安全范围" }
        val salt = ByteArray(SaltBytes).also(random::nextBytes)
        val nonce = ByteArray(NonceBytes).also(random::nextBytes)
        val key = deriveKey(secret, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GcmTagBits, nonce))
            cipher.updateAAD("nanfeng-cloud-vault-key-v1".encodeToByteArray())
            WrappedCloudSecret(
                ciphertext = encoder.encodeToString(cipher.doFinal(vaultKey)),
                salt = encoder.encodeToString(salt),
                nonce = encoder.encodeToString(nonce),
                iterations = iterations
            )
        } finally {
            key.fill(0)
            salt.fill(0)
            nonce.fill(0)
        }
    }

    fun unwrapVaultKey(wrapped: WrappedCloudSecret, secret: CharArray): ByteArray {
        val salt = decode(wrapped.salt)
        val nonce = decode(wrapped.nonce)
        val key = deriveKey(secret, salt, wrapped.iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GcmTagBits, nonce))
            cipher.updateAAD("nanfeng-cloud-vault-key-v1".encodeToByteArray())
            cipher.doFinal(decode(wrapped.ciphertext)).also {
                require(it.size == KeyBytes) { "云端保险库密钥长度无效" }
            }
        } finally {
            key.fill(0)
            salt.fill(0)
            nonce.fill(0)
        }
    }

    fun encryptPayload(
        plaintext: ByteArray,
        vaultKey: ByteArray,
        appId: String,
        schemaVersion: Int
    ): EncryptedCloudPayload {
        require(plaintext.isNotEmpty()) { "同步数据不能为空" }
        require(vaultKey.size == KeyBytes) { "云端保险库密钥长度无效" }
        val nonce = ByteArray(NonceBytes).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(vaultKey, "AES"), GCMParameterSpec(GcmTagBits, nonce))
        cipher.updateAAD(payloadAad(appId, schemaVersion))
        val encrypted = cipher.doFinal(plaintext)
        return EncryptedCloudPayload(
            ciphertext = encoder.encodeToString(encrypted),
            nonce = encoder.encodeToString(nonce),
            sha256 = sha256(encrypted),
            plaintextBytes = plaintext.size
        ).also {
            nonce.fill(0)
            encrypted.fill(0)
        }
    }

    fun decryptPayload(
        payload: EncryptedCloudPayload,
        vaultKey: ByteArray,
        appId: String,
        schemaVersion: Int
    ): ByteArray {
        require(vaultKey.size == KeyBytes) { "云端保险库密钥长度无效" }
        val encrypted = decode(payload.ciphertext)
        require(MessageDigest.isEqual(sha256(encrypted).encodeToByteArray(), payload.sha256.encodeToByteArray())) {
            "云端密文完整性校验失败"
        }
        val nonce = decode(payload.nonce)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(vaultKey, "AES"), GCMParameterSpec(GcmTagBits, nonce))
            cipher.updateAAD(payloadAad(appId, schemaVersion))
            cipher.doFinal(encrypted)
        } finally {
            encrypted.fill(0)
            nonce.fill(0)
        }
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it) }

    private fun deriveKey(secret: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, KeyBytes * 8)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun payloadAad(appId: String, schemaVersion: Int): ByteArray =
        "nanfeng-cloud-payload-v1|$appId|$schemaVersion".encodeToByteArray()

    private fun decode(value: String): ByteArray = runCatching { decoder.decode(value) }
        .getOrElse { throw IllegalArgumentException("云端加密字段格式无效", it) }
}
