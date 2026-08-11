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

    /** 开启后，后台仅上传脱敏后的“自动录入 → 人工修正”差异批次。默认关闭。 */
    fun isLedgerLearningEnabled(): Boolean = preferences.getBoolean(LEDGER_LEARNING_ENABLED, false)

    fun setLedgerLearningEnabled(enabled: Boolean) {
        preferences.edit()
            .putBoolean(LEDGER_LEARNING_ENABLED, enabled)
            .apply {
                if (enabled) putLong(LEDGER_LEARNING_CONSENT_SINCE, System.currentTimeMillis())
            }
            .apply()
        if (enabled) LedgerLearningScheduler.enqueue(applicationContext)
    }

    /** 首次或每次重新开启都只处理该时刻之后的修正，旧记录永不外发。 */
    fun ledgerLearningConsentSince(): Long = preferences.getLong(LEDGER_LEARNING_CONSENT_SINCE, 0L)
        .takeIf { it > 0L }
        ?: System.currentTimeMillis().also { now ->
            preferences.edit().putLong(LEDGER_LEARNING_CONSENT_SINCE, now).apply()
        }

    fun ledgerLearningProviderId(): ScreenshotAiProviderId? = preferences
        .getString(LEDGER_LEARNING_PROVIDER, null)
        ?.let { saved -> runCatching { ScreenshotAiProviderId.valueOf(saved) }.getOrNull() }

    fun setLedgerLearningProviderId(providerId: ScreenshotAiProviderId) {
        preferences.edit().putString(LEDGER_LEARNING_PROVIDER, providerId.name).apply()
        if (isLedgerLearningEnabled()) LedgerLearningScheduler.enqueue(applicationContext)
    }

    fun config(providerId: ScreenshotAiProviderId): ScreenshotAiProviderConfig =
        mutableConfigs.value.getValue(providerId)

    fun update(config: ScreenshotAiProviderConfig) {
        val safeConfig = ScreenshotAiModelPresets.forProvider(config.providerId)
            .firstOrNull { preset -> preset.model == config.model }
            ?.let { preset ->
                config.copy(
                    baseUrl = preset.baseUrl,
                    model = preset.model,
                    inputMode = preset.inputMode
                )
            }
            ?: config
        preferences.edit()
            .putBoolean(key(safeConfig.providerId, "enabled"), safeConfig.enabled)
            .putString(key(safeConfig.providerId, "base"), safeConfig.baseUrl.trim())
            .putString(key(safeConfig.providerId, "model"), safeConfig.model.trim())
            .putString(key(safeConfig.providerId, "input"), safeConfig.inputMode.name)
            .putString(key(safeConfig.providerId, "balance"), safeConfig.balanceEndpoint?.trim().orEmpty())
            .apply()
        mutableConfigs.value = readConfigs()
        if (isLedgerLearningEnabled() && safeConfig.enabled && hasApiKey(safeConfig.providerId)) {
            LedgerLearningScheduler.enqueue(applicationContext)
        }
    }

    fun saveApiKey(providerId: ScreenshotAiProviderId, apiKey: String) {
        val normalized = apiKey.trim()
        preferences.edit()
            .putString(key(providerId, "secret"), normalized.takeIf(String::isNotBlank)?.let(::encrypt))
            .apply()
        if (isLedgerLearningEnabled() && config(providerId).enabled && normalized.isNotBlank()) {
            LedgerLearningScheduler.enqueue(applicationContext)
        }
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
            val safePreset = ScreenshotAiModelPresets.forProvider(providerId)
                .firstOrNull { preset ->
                    preset.model == preferences.getString(key(providerId, "model"), defaults.model) &&
                        preset.baseUrl == preferences.getString(key(providerId, "base"), defaults.baseUrl)
                }
            ScreenshotAiProviderConfig(
                providerId = providerId,
                enabled = providerId in ScreenshotAiModelPresets.configurableProviderIds &&
                    preferences.getBoolean(key(providerId, "enabled"), false),
                baseUrl = safePreset?.baseUrl ?: defaults.baseUrl,
                model = safePreset?.model ?: defaults.model,
                inputMode = safePreset?.inputMode ?: defaults.inputMode,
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
        ScreenshotAiProviderId.QWEN,
        ScreenshotAiProviderId.DEEPSEEK,
        ScreenshotAiProviderId.OPEN_ROUTER -> ScreenshotAiModelPresets.forProvider(providerId).first().let { preset ->
            Defaults(preset.baseUrl, preset.model, preset.inputMode)
        }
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
        const val LEDGER_LEARNING_ENABLED = "ledger_learning_enabled"
        const val LEDGER_LEARNING_CONSENT_SINCE = "ledger_learning_consent_since"
        const val LEDGER_LEARNING_PROVIDER = "ledger_learning_provider"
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
