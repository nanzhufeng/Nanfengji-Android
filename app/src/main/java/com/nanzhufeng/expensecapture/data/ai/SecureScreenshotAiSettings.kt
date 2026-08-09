package com.nanzhufeng.expensecapture.data.ai

import android.content.Context
import android.content.SharedPreferences
import android.app.Application
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * API Key 只加密保存在当前设备的 Android Keystore 中；备份、日志与 Room 用量记录均不保存明文。
 */
class SecureScreenshotAiSettings(context: Context) {
    private val applicationContext = context.applicationContext
    private val preferences: SharedPreferences = applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val mutableConfigs = MutableStateFlow(readConfigs())

    val configs: StateFlow<Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>> = mutableConfigs

    fun config(providerId: ScreenshotAiProviderId): ScreenshotAiProviderConfig =
        mutableConfigs.value.getValue(providerId)

    fun update(config: ScreenshotAiProviderConfig) {
        preferences.edit()
            .putBoolean(key(config.providerId, "enabled"), config.enabled)
            .putString(key(config.providerId, "base"), config.baseUrl.trim())
            .putString(key(config.providerId, "model"), config.model.trim())
            .putString(key(config.providerId, "input"), config.inputMode.name)
            .putString(key(config.providerId, "balance"), config.balanceEndpoint?.trim().orEmpty())
            .apply()
        mutableConfigs.value = readConfigs()
    }

    fun saveApiKey(providerId: ScreenshotAiProviderId, apiKey: String) {
        val normalized = apiKey.trim()
        preferences.edit()
            .putString(key(providerId, "secret"), normalized.takeIf(String::isNotBlank)?.let(::encrypt))
            .apply()
    }

    fun apiKey(providerId: ScreenshotAiProviderId): String? =
        preferences.getString(key(providerId, "secret"), null)?.let(::decrypt)

    fun hasApiKey(providerId: ScreenshotAiProviderId): Boolean = !apiKey(providerId).isNullOrBlank()

    /**
     * 截图采集运行在独立进程。SharedPreferences 与 StateFlow 都是进程内缓存，不能直接作为
     * 那个进程的配置真值；必须向默认进程的私有 Provider 读取同一份最新配置和临时密钥快照。
     */
    internal fun captureSnapshot(providerId: ScreenshotAiProviderId): ScreenshotAiProviderSnapshot? =
        if (Application.getProcessName() == "${applicationContext.packageName}:screenshot_capture") {
            ScreenshotAiSettingsProvider.requestSnapshot(applicationContext, providerId)
        } else {
            localSnapshot(providerId)
        }

    internal fun localSnapshot(providerId: ScreenshotAiProviderId): ScreenshotAiProviderSnapshot =
        ScreenshotAiProviderSnapshot(
            config = config(providerId),
            apiKey = apiKey(providerId)
        )

    private fun readConfigs(): Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig> =
        ScreenshotAiProviderId.entries.associateWith { providerId ->
            val defaults = defaults(providerId)
            ScreenshotAiProviderConfig(
                providerId = providerId,
                enabled = providerId in ScreenshotAiModelPresets.configurableProviderIds &&
                    preferences.getBoolean(key(providerId, "enabled"), false),
                baseUrl = preferences.getString(key(providerId, "base"), defaults.baseUrl).orEmpty(),
                model = preferences.getString(key(providerId, "model"), defaults.model).orEmpty(),
                inputMode = preferences.getString(key(providerId, "input"), defaults.inputMode.name)
                    ?.let { saved -> runCatching { ScreenshotAiInputMode.valueOf(saved) }.getOrNull() }
                    ?: defaults.inputMode,
                balanceEndpoint = preferences.getString(key(providerId, "balance"), null)
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
            )
        }

    private fun encrypt(value: String): String = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ciphertext = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        Base64.encodeToString(cipher.iv + ciphertext, Base64.NO_WRAP)
    }.getOrElse { error -> throw IllegalStateException("无法安全保存模型密钥", error) }

    private fun decrypt(payload: String): String? = runCatching {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        require(bytes.size > GCM_IV_BYTES) { "无效的模型密钥密文" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(GCM_TAG_BITS, bytes.copyOfRange(0, GCM_IV_BYTES))
        )
        String(cipher.doFinal(bytes.copyOfRange(GCM_IV_BYTES, bytes.size)), StandardCharsets.UTF_8)
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    private data class Defaults(
        val baseUrl: String,
        val model: String,
        val inputMode: ScreenshotAiInputMode
    )

    private fun defaults(providerId: ScreenshotAiProviderId): Defaults = when (providerId) {
        ScreenshotAiProviderId.QWEN -> Defaults(
            baseUrl = ScreenshotAiModelPresets.QWEN_BASE_URL,
            model = "qwen3-vl-plus",
            inputMode = ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE
        )
        ScreenshotAiProviderId.DEEPSEEK -> Defaults(
            baseUrl = ScreenshotAiModelPresets.DEEPSEEK_BASE_URL,
            model = "deepseek-v4-flash",
            inputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY
        )
        ScreenshotAiProviderId.OPEN_ROUTER -> Defaults(
            baseUrl = ScreenshotAiModelPresets.OPEN_ROUTER_BASE_URL,
            model = "openrouter/auto",
            inputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY
        )
        ScreenshotAiProviderId.NANFENG_AI -> Defaults(
            baseUrl = "",
            model = "",
            inputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY
        )
    }

    private fun key(providerId: ScreenshotAiProviderId, suffix: String): String =
        "${providerId.name.lowercase()}_$suffix"

    private companion object {
        const val PREFERENCES = "screenshot_ai_settings"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "nanfengji.screenshot.ai.credentials.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}

/** 仅在本应用私有 Binder 调用中短暂存在的模型配置与密钥快照，禁止持久化或写日志。 */
internal data class ScreenshotAiProviderSnapshot(
    val config: ScreenshotAiProviderConfig,
    val apiKey: String?
)
