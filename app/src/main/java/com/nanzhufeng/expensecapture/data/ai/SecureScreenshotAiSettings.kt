package com.nanzhufeng.expensecapture.data.ai

import android.content.Context
import android.content.SharedPreferences
import android.app.Application
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelCatalogResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiVisionModelPolicy
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelSelection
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
class SecureScreenshotAiSettings(context: Context) : LedgerLearningSettings {
    private val applicationContext = context.applicationContext
    private val preferences: SharedPreferences = applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val mutableConfigs = MutableStateFlow(readConfigs())
    private val mutableModelCatalogs = MutableStateFlow(readModelCatalogs())
    private val mutableLedgerLearningStatus = MutableStateFlow(readLedgerLearningStatus())

    init {
        migrateQwenSlotToZhipuGlmFlash()
        migrateThreeModelAutomaticFallback()
        migrateDeepSeekV41FlashApiAlias()
        migrateOpenRouterTerraToLuna()
        if (!preferences.getBoolean("provider_save_routing_fixed_v1", false)) {
            preferences.edit().putString(MODEL_SELECTION, MODEL_SELECTION_AUTOMATIC)
                .putBoolean("provider_save_routing_fixed_v1", true).commit()
        }
        mutableConfigs.value = readConfigs()
        mutableModelCatalogs.value = readModelCatalogs()
    }

    override val configs: StateFlow<Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>> = mutableConfigs
    val modelCatalogs: StateFlow<Map<ScreenshotAiProviderId, List<String>>> = mutableModelCatalogs
    val ledgerLearningStatus: StateFlow<LedgerLearningStatus> = mutableLedgerLearningStatus

    /** 开启后，后台仅上传脱敏后的“自动录入 → 人工修正”差异批次。默认关闭。 */
    override fun isLedgerLearningEnabled(): Boolean = preferences.getBoolean(LEDGER_LEARNING_ENABLED, false)

    /** 纯本地个人记忆默认开启，不会向任何服务发送账单或修正样本。 */
    override fun isPersonalCategoryMemoryEnabled(): Boolean =
        preferences.getBoolean(PERSONAL_CATEGORY_MEMORY_ENABLED, true)

    fun setPersonalCategoryMemoryEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PERSONAL_CATEGORY_MEMORY_ENABLED, enabled).apply()
    }

    fun setLedgerLearningEnabled(enabled: Boolean) {
        preferences.edit()
            .putBoolean(LEDGER_LEARNING_ENABLED, enabled)
            .apply {
                if (enabled) putLong(LEDGER_LEARNING_CONSENT_SINCE, System.currentTimeMillis())
            }
            .apply()
        updateLedgerLearningStatus(
            LedgerLearningStatus(
                kind = if (enabled) LedgerLearningStatusKind.WAITING_FOR_ELIGIBLE_CORRECTION else LedgerLearningStatusKind.DISABLED,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (enabled) LedgerLearningScheduler.enqueue(applicationContext)
    }

    /** 首次或每次重新开启都只处理该时刻之后的修正，旧记录永不外发。 */
    override fun ledgerLearningConsentSince(): Long = preferences.getLong(LEDGER_LEARNING_CONSENT_SINCE, 0L)
        .takeIf { it > 0L }
        ?: System.currentTimeMillis().also { now ->
            preferences.edit().putLong(LEDGER_LEARNING_CONSENT_SINCE, now).apply()
        }

    /** 兼容读取旧设置；实际调用固定走统一回退顺序。 */
    override fun modelSelection(): ScreenshotAiModelSelection {
        preferences.getString(MODEL_SELECTION, null)?.let(::decodeModelSelection)?.let { return it }
        return legacyModelSelection() ?: ScreenshotAiModelSelection.Automatic
    }

    fun setModelSelection(selection: ScreenshotAiModelSelection) {
        preferences.edit().putString(MODEL_SELECTION, encodeModelSelection(selection)).apply()
        if (isLedgerLearningEnabled()) LedgerLearningScheduler.enqueue(applicationContext)
    }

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
        if (isLedgerLearningEnabled() && config.enabled && hasApiKey(config.providerId)) {
            LedgerLearningScheduler.enqueue(applicationContext)
        }
    }

    /**
     * 模型名只能由服务端清单写入。保存的模型仍在清单中时保持不变；已下线时才采用
     * 服务端返回的第一项，避免应用用静态预设悄悄替换用户配置。
     */
    suspend fun refreshModelCatalog(providerId: ScreenshotAiProviderId): ScreenshotAiModelCatalogResult {
        val snapshot = localSnapshot(providerId)
        val result = ScreenshotAiProviderRegistry().provider(providerId).listModels(snapshot.config, snapshot.apiKey)
        if (!result.isSuccess) return result
        val models = ScreenshotAiVisionModelPolicy.filter(providerId, result.modelIds.distinct())
        val currentModel = config(providerId).model
        if (models.isEmpty()) {
            return ScreenshotAiModelCatalogResult(
                failureReason = "${providerId.displayName} 未返回可直接读取原图的模型"
            )
        }
        val selected = currentModel.takeIf(models::contains) ?: models.first()
        preferences.edit()
            .putString(key(providerId, "model_catalog"), models.joinToString(MODEL_CATALOG_SEPARATOR))
            .putLong(key(providerId, "model_catalog_synced_at"), System.currentTimeMillis())
            .putString(key(providerId, "model"), selected)
            .putString(key(providerId, "input"), ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE.name)
            .apply()
        mutableConfigs.value = readConfigs()
        mutableModelCatalogs.value = readModelCatalogs()
        return result
    }

    fun saveApiKey(providerId: ScreenshotAiProviderId, apiKey: String) {
        val normalized = apiKey.trim()
        preferences.edit()
            .putString(key(providerId, "secret"), normalized.takeIf(String::isNotBlank)?.let(::encrypt))
            .putString(key(providerId, "credential_service"), credentialService(providerId))
            .apply()
        if (isLedgerLearningEnabled() && config(providerId).enabled && normalized.isNotBlank()) {
            LedgerLearningScheduler.enqueue(applicationContext)
        }
    }

    override fun apiKey(providerId: ScreenshotAiProviderId): String? =
        preferences
            .takeIf { preferences.getString(key(providerId, "credential_service"), credentialService(providerId)) == credentialService(providerId) }
            ?.getString(key(providerId, "secret"), null)
            ?.let(::decrypt)

    override fun hasApiKey(providerId: ScreenshotAiProviderId): Boolean = !apiKey(providerId).isNullOrBlank()

    override fun updateLedgerLearningStatus(status: LedgerLearningStatus) {
        preferences.edit()
            .putString(LEDGER_LEARNING_STATUS_KIND, status.kind.name)
            .putLong(LEDGER_LEARNING_STATUS_UPDATED_AT, status.updatedAt)
            .putInt(LEDGER_LEARNING_STATUS_RULE_COUNT, status.ruleCount)
            .putString(LEDGER_LEARNING_STATUS_DETAIL, status.detail.take(160))
            .apply()
        mutableLedgerLearningStatus.value = status
    }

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
                baseUrl = preferences.getString(key(providerId, "base"), defaults.baseUrl)
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: defaults.baseUrl,
                model = preferences.getString(key(providerId, "model"), defaults.model)
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: defaults.model,
                inputMode = preferences.getString(key(providerId, "input"), defaults.inputMode.name)
                    ?.let { raw -> ScreenshotAiInputMode.entries.firstOrNull { it.name == raw } }
                    ?: defaults.inputMode,
                balanceEndpoint = preferences.getString(key(providerId, "balance"), null)
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
            )
        }

    private fun readModelCatalogs(): Map<ScreenshotAiProviderId, List<String>> =
        ScreenshotAiModelPresets.configurableProviderIds.associateWith { providerId ->
            preferences.getString(key(providerId, "model_catalog"), "").orEmpty()
                .split(MODEL_CATALOG_SEPARATOR)
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
                .let { ScreenshotAiVisionModelPolicy.filter(providerId, it) }
        }

    /**
     * 用户将旧“千问”入口改为智谱 GLM。两家 API Key 不可互用；旧密文保留在设备，
     * 但绝不再发送给智谱，用户保存新的智谱 Key 后才会重新启用该服务。
     */
    private fun migrateQwenSlotToZhipuGlmFlash() {
        if (preferences.getInt(MODEL_CATALOG_VERSION, 0) >= ZHIPU_GLM_FLASH_VERSION) return
        val glm = requireNotNull(ScreenshotAiModelPresets.byId("glm-5v-turbo"))
        val oldSelection = preferences.getString(MODEL_SELECTION, null)
        val savedBaseUrl = preferences.getString(key(ScreenshotAiProviderId.QWEN, "base"), null)
        preferences.edit().apply {
            if (savedBaseUrl != ScreenshotAiModelPresets.ZHIPU_BASE_URL) {
                putBoolean(key(ScreenshotAiProviderId.QWEN, "enabled"), false)
                putString(key(ScreenshotAiProviderId.QWEN, "base"), glm.baseUrl)
                putString(key(ScreenshotAiProviderId.QWEN, "model"), glm.model)
                putString(key(ScreenshotAiProviderId.QWEN, "input"), glm.inputMode.name)
                putString(key(ScreenshotAiProviderId.QWEN, "credential_service"), LEGACY_QWEN_CREDENTIAL_SERVICE)
            }
            putString(
                MODEL_SELECTION,
                if (oldSelection == "preset:qwen-3-7-max" || oldSelection == "preset:qwen-3-7-plus") {
                    MODEL_SELECTION_AUTOMATIC
                } else {
                    oldSelection ?: MODEL_SELECTION_AUTOMATIC
                }
            )
            putInt(MODEL_CATALOG_VERSION, ZHIPU_GLM_FLASH_VERSION)
        }.apply()
    }

    /** V4.1 Flash 是产品版本名；官方 API 的实际请求标识仍为 deepseek-flash。 */
    private fun migrateDeepSeekV41FlashApiAlias() {
        if (preferences.getInt(MODEL_CATALOG_VERSION, 0) >= DEEPSEEK_V41_FLASH_VERSION) return
        preferences.edit().apply {
            if (preferences.getString(key(ScreenshotAiProviderId.DEEPSEEK, "model"), null) == "deepseek-v4.1-flash") {
                putString(key(ScreenshotAiProviderId.DEEPSEEK, "model"), "deepseek-flash")
            }
            putInt(MODEL_CATALOG_VERSION, DEEPSEEK_V41_FLASH_VERSION)
        }.apply()
    }

    /** 软件默认必须实际走三段串行兜底，而不是把用户永久锁在第一项。 */
    private fun migrateThreeModelAutomaticFallback() {
        if (preferences.getInt(MODEL_CATALOG_VERSION, 0) >= THREE_MODEL_FALLBACK_VERSION) return
        preferences.edit()
            .putString(MODEL_SELECTION, MODEL_SELECTION_AUTOMATIC)
            .putInt(MODEL_CATALOG_VERSION, THREE_MODEL_FALLBACK_VERSION)
            .apply()
    }

    /** Explicit product model replacement; credentials and user endpoint remain intact. */
    private fun migrateOpenRouterTerraToLuna() {
        if (preferences.getInt(MODEL_CATALOG_VERSION, 0) >= 6) return
        preferences.edit().apply {
            if (preferences.getString(key(ScreenshotAiProviderId.OPEN_ROUTER, "model"), null) == "openai/gpt-5.6-terra") {
                putString(key(ScreenshotAiProviderId.OPEN_ROUTER, "model"), "openai/gpt-6-luna")
            }
            putInt(MODEL_CATALOG_VERSION, 6)
        }.apply()
    }

    private fun readLedgerLearningStatus(): LedgerLearningStatus {
        val kind = preferences.getString(LEDGER_LEARNING_STATUS_KIND, null)
            ?.let { raw -> LedgerLearningStatusKind.entries.firstOrNull { it.name == raw } }
            ?: LedgerLearningStatusKind.NOT_STARTED
        return LedgerLearningStatus(
            kind = kind,
            updatedAt = preferences.getLong(LEDGER_LEARNING_STATUS_UPDATED_AT, 0L),
            ruleCount = preferences.getInt(LEDGER_LEARNING_STATUS_RULE_COUNT, 0),
            detail = preferences.getString(LEDGER_LEARNING_STATUS_DETAIL, "").orEmpty()
        )
    }

    private fun legacyModelSelection(): ScreenshotAiModelSelection? {
        if (!preferences.contains(SCREENSHOT_PROVIDER_ORDER)) return null
        val primaryProvider = preferences.getString(SCREENSHOT_PROVIDER_ORDER, null)
            ?.split(PROVIDER_ORDER_SEPARATOR)
            ?.firstNotNullOfOrNull { raw -> ScreenshotAiProviderId.entries.firstOrNull { it.name == raw } }
            ?: return null
        val savedModel = preferences.getString(key(primaryProvider, "model"), null) ?: return null
        return ScreenshotAiModelPresets.forProvider(primaryProvider)
            .firstOrNull { it.model == savedModel }
            ?.let { preset -> ScreenshotAiModelSelection.Specific(preset.id) }
    }

    private fun encodeModelSelection(selection: ScreenshotAiModelSelection): String = when (selection) {
        ScreenshotAiModelSelection.Automatic -> MODEL_SELECTION_AUTOMATIC
        is ScreenshotAiModelSelection.Specific -> "preset:${selection.presetId}"
    }

    private fun decodeModelSelection(raw: String): ScreenshotAiModelSelection? = when {
        raw == MODEL_SELECTION_AUTOMATIC -> ScreenshotAiModelSelection.Automatic
        raw.startsWith("preset:") -> raw.removePrefix("preset:")
            .takeIf { ScreenshotAiModelPresets.byId(it) != null }
            ?.let(ScreenshotAiModelSelection::Specific)
        else -> null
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

    private fun credentialService(providerId: ScreenshotAiProviderId): String = when (providerId) {
        ScreenshotAiProviderId.QWEN -> ZHIPU_CREDENTIAL_SERVICE
        else -> providerId.name.lowercase()
    }

    private companion object {
        const val PREFERENCES = "screenshot_ai_settings"
        const val LEDGER_LEARNING_ENABLED = "ledger_learning_enabled"
        const val PERSONAL_CATEGORY_MEMORY_ENABLED = "personal_category_memory_enabled"
        const val LEDGER_LEARNING_CONSENT_SINCE = "ledger_learning_consent_since"
        const val LEDGER_LEARNING_STATUS_KIND = "ledger_learning_status_kind"
        const val LEDGER_LEARNING_STATUS_UPDATED_AT = "ledger_learning_status_updated_at"
        const val LEDGER_LEARNING_STATUS_RULE_COUNT = "ledger_learning_status_rule_count"
        const val LEDGER_LEARNING_STATUS_DETAIL = "ledger_learning_status_detail"
        const val MODEL_CATALOG_VERSION = "model_catalog_version"
        const val ZHIPU_GLM_FLASH_VERSION = 3
        const val THREE_MODEL_FALLBACK_VERSION = 4
        const val DEEPSEEK_V41_FLASH_VERSION = 5
        const val ZHIPU_CREDENTIAL_SERVICE = "zhipu"
        const val LEGACY_QWEN_CREDENTIAL_SERVICE = "legacy-qwen"
        const val MODEL_SELECTION = "model_selection_v2"
        const val MODEL_SELECTION_AUTOMATIC = "automatic"
        const val SCREENSHOT_PROVIDER_ORDER = "screenshot_provider_order"
        const val PROVIDER_ORDER_SEPARATOR = "|"
        const val MODEL_CATALOG_SEPARATOR = "\u001F"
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
