package com.nanzhufeng.expensecapture.data.cloud

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class StoredCloudCredentials(
    val session: CloudSession,
    val vaultKey: ByteArray,
    val deviceId: String,
    val syncMetadata: CloudSyncMetadata
)

interface NanfengCloudCredentialStore {
    fun read(): StoredCloudCredentials?
    fun write(credentials: StoredCloudCredentials)
    fun clear()
}

class AndroidKeystoreCloudCredentialStore(context: Context) : NanfengCloudCredentialStore {
    private val preferences = context.applicationContext.getSharedPreferences(Preferences, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    override fun read(): StoredCloudCredentials? {
        val encrypted = preferences.getString(StateKey, null) ?: return null
        val persisted = runCatching {
            json.decodeFromString(PersistedCloudCredentials.serializer(), decrypt(encrypted))
        }.getOrElse { throw IllegalStateException("本机南枫云凭据无法解密，请重新登录", it) }
        return persisted.toRuntime()
    }

    override fun write(credentials: StoredCloudCredentials) {
        require(credentials.vaultKey.size == 32) { "云端保险库密钥长度无效" }
        require(runCatching { UUID.fromString(credentials.deviceId) }.isSuccess) { "设备同步 ID 无效" }
        val serialized = json.encodeToString(
            PersistedCloudCredentials.serializer(),
            PersistedCloudCredentials.from(credentials)
        )
        preferences.edit().putString(StateKey, encrypt(serialized)).commit().also {
            check(it) { "本机南枫云凭据保存失败" }
        }
    }

    override fun clear() {
        preferences.edit().remove(StateKey).commit().also {
            check(it) { "本机南枫云凭据清除失败" }
        }
    }

    private fun encrypt(value: String): String = runCatching {
        val cipher = Cipher.getInstance(Transformation)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val plaintext = value.toByteArray(StandardCharsets.UTF_8)
        try {
            val ciphertext = cipher.doFinal(plaintext)
            Base64.encodeToString(cipher.iv + ciphertext, Base64.NO_WRAP).also { ciphertext.fill(0) }
        } finally {
            plaintext.fill(0)
        }
    }.getOrElse { throw IllegalStateException("无法安全保存南枫云凭据", it) }

    private fun decrypt(payload: String): String {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        require(bytes.size > GcmIvBytes) { "无效的南枫云凭据密文" }
        val iv = bytes.copyOfRange(0, GcmIvBytes)
        val encrypted = bytes.copyOfRange(GcmIvBytes, bytes.size)
        return try {
            val cipher = Cipher.getInstance(Transformation)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GcmTagBits, iv))
            val plaintext = cipher.doFinal(encrypted)
            try {
                String(plaintext, StandardCharsets.UTF_8)
            } finally {
                plaintext.fill(0)
            }
        } finally {
            bytes.fill(0)
            iv.fill(0)
            encrypted.fill(0)
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(AndroidKeystore).apply { load(null) }
        (keyStore.getKey(KeyAlias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, AndroidKeystore).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KeyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    @Serializable
    private data class PersistedCloudCredentials(
        val userId: String,
        val email: String,
        val accessToken: String,
        val refreshToken: String,
        val expiresAtEpochSeconds: Long,
        val authMethod: CloudAuthMethod = CloudAuthMethod.EMAIL_PASSWORD,
        val displayName: String? = null,
        val avatarUrl: String? = null,
        val phone: String? = null,
        val hasGoogleIdentity: Boolean = authMethod == CloudAuthMethod.GOOGLE,
        val vaultKey: String,
        val deviceId: String,
        val remoteRevision: Long,
        val localFingerprint: String,
        val lastSyncedAt: Long?
    ) {
        fun toRuntime() = StoredCloudCredentials(
            session = CloudSession(
                userId = userId,
                email = email,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochSeconds = expiresAtEpochSeconds,
                authMethod = authMethod,
                displayName = displayName,
                avatarUrl = avatarUrl,
                phone = phone,
                hasGoogleIdentity = hasGoogleIdentity
            ),
            vaultKey = Base64.decode(vaultKey, Base64.NO_WRAP),
            deviceId = deviceId,
            syncMetadata = CloudSyncMetadata(remoteRevision, localFingerprint, lastSyncedAt)
        )

        companion object {
            fun from(value: StoredCloudCredentials) = PersistedCloudCredentials(
                userId = value.session.userId,
                email = value.session.email,
                accessToken = value.session.accessToken,
                refreshToken = value.session.refreshToken,
                expiresAtEpochSeconds = value.session.expiresAtEpochSeconds,
                authMethod = value.session.authMethod,
                displayName = value.session.displayName,
                avatarUrl = value.session.avatarUrl,
                phone = value.session.phone,
                hasGoogleIdentity = value.session.hasGoogleIdentity,
                vaultKey = Base64.encodeToString(value.vaultKey, Base64.NO_WRAP),
                deviceId = value.deviceId,
                remoteRevision = value.syncMetadata.remoteRevision,
                localFingerprint = value.syncMetadata.localFingerprint,
                lastSyncedAt = value.syncMetadata.lastSyncedAt
            )
        }
    }

    private companion object {
        const val Preferences = "nanfeng_cloud_credentials"
        const val StateKey = "encrypted_state_v1"
        const val AndroidKeystore = "AndroidKeyStore"
        const val KeyAlias = "nanfengji.cloud.credentials.v1"
        const val Transformation = "AES/GCM/NoPadding"
        const val GcmIvBytes = 12
        const val GcmTagBits = 128
    }
}
