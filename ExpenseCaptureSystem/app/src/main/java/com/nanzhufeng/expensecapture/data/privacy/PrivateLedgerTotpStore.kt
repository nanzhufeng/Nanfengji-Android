package com.nanzhufeng.expensecapture.data.privacy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.nanzhufeng.expensecapture.domain.privacy.Totp
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

data class TotpProvisioning(val accountName: String, val secret: String) {
    fun otpAuthUri(): String = "otpauth://totp/${encode(accountName)}?secret=$secret&issuer=${encode("南枫记")}&algorithm=SHA1&digits=6&period=30"

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}

/** Google Authenticator 配置后作为系统验证之外的另一条解锁路径。 */
class PrivateLedgerTotpStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    init {
        // 未完成配置不能跨进程保留，避免遗留无效种子或把中断操作误当作已配置。
        preferences.edit().remove(KEY_PENDING_SECRET).apply()
    }

    val configured: Boolean
        get() = encryptedSecret() != null

    fun beginEnrollment(): TotpProvisioning {
        val secret = Totp.generateSecret()
        preferences.edit().putString(KEY_PENDING_SECRET, encrypt(secret)).apply()
        return TotpProvisioning(ACCOUNT_NAME, secret)
    }

    fun confirmEnrollment(code: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val secret = decrypt(preferences.getString(KEY_PENDING_SECRET, null)) ?: return false
        if (!Totp.verify(secret, code, nowMillis)) return false
        preferences.edit()
            .putString(KEY_SECRET, encrypt(secret))
            .remove(KEY_PENDING_SECRET)
            .apply()
        return true
    }

    fun verify(code: String, nowMillis: Long = System.currentTimeMillis()): Boolean =
        decrypt(encryptedSecret())?.let { Totp.verify(it, code, nowMillis) } == true

    fun cancelEnrollment() {
        preferences.edit().remove(KEY_PENDING_SECRET).apply()
    }

    private fun encryptedSecret(): String? = preferences.getString(KEY_SECRET, null)

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return android.util.Base64.encodeToString(cipher.iv + cipher.doFinal(plainText.encodeToByteArray()), android.util.Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String?): String? = encoded?.let {
        runCatching {
            val payload = android.util.Base64.decode(it, android.util.Base64.NO_WRAP)
            require(payload.size > IV_SIZE_BYTES)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, payload.copyOfRange(0, IV_SIZE_BYTES)))
            }.doFinal(payload.copyOfRange(IV_SIZE_BYTES, payload.size)).decodeToString()
        }.getOrNull()
    }

    private fun key(): javax.crypto.SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? javax.crypto.SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE).apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
        }.generateKey()
    }

    private companion object {
        const val PREFERENCES = "private-ledger-totp"
        const val KEY_ALIAS = "private-ledger-totp-v1"
        const val KEY_SECRET = "encrypted-secret"
        const val KEY_PENDING_SECRET = "encrypted-pending-secret"
        const val ACCOUNT_NAME = "南枫记 显示验证"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE_BYTES = 12
    }
}
