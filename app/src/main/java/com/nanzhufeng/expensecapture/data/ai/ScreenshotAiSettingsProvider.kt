package com.nanzhufeng.expensecapture.data.ai

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelSelection

/**
 * 默认进程是 AI 配置与 Keystore 密钥的唯一读取所有者。
 *
 * 截图服务位于 :screenshot_capture 独立进程，不能依赖自己的 SharedPreferences 缓存。Provider
 * 仅允许本应用调用（Manifest exported=false），密钥只通过同 UID Binder 在单次模型请求前传递，
 * 不会写入 Bundle 日志、数据库、备份或持久化文件。
 */
class ScreenshotAiSettingsProvider : ContentProvider() {
    override fun onCreate(): Boolean = context != null

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val settings = SecureScreenshotAiSettings(requireNotNull(context).applicationContext)
        return when (method) {
            METHOD_SNAPSHOT -> {
                val providerId = arg
                    ?.let { raw -> runCatching { ScreenshotAiProviderId.valueOf(raw) }.getOrNull() }
                    ?: return Bundle().apply { putString(KEY_ERROR, "INVALID_PROVIDER") }
                settings.localSnapshot(providerId).toBundle()
            }
            METHOD_MODEL_SELECTION -> Bundle().apply {
                putString(KEY_MODEL_SELECTION, settings.modelSelection().toWireValue())
            }
            else -> super.call(method, arg, extras)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    private fun ScreenshotAiProviderSnapshot.toBundle(): Bundle = Bundle().apply {
        putBoolean(KEY_ENABLED, config.enabled)
        putString(KEY_BASE_URL, config.baseUrl)
        putString(KEY_MODEL, config.model)
        putString(KEY_INPUT_MODE, config.inputMode.name)
        putString(KEY_BALANCE_ENDPOINT, config.balanceEndpoint)
        putString(KEY_API_KEY, apiKey)
    }

    companion object {
        private const val AUTHORITY_SUFFIX = ".screenshot-ai-settings"
        private const val METHOD_SNAPSHOT = "snapshot"
        private const val METHOD_MODEL_SELECTION = "model_selection"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_INPUT_MODE = "input_mode"
        private const val KEY_BALANCE_ENDPOINT = "balance_endpoint"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_MODEL_SELECTION = "model_selection"
        private const val KEY_ERROR = "error"

        internal fun requestSnapshot(
            context: Context,
            providerId: ScreenshotAiProviderId
        ): ScreenshotAiProviderSnapshot? = runCatching {
            val authority = "${context.packageName}$AUTHORITY_SUFFIX"
            val response = context.contentResolver.call(
                Uri.parse("content://$authority"),
                METHOD_SNAPSHOT,
                providerId.name,
                null
            ) ?: return null
            if (response.containsKey(KEY_ERROR)) return null
            val inputMode = response.getString(KEY_INPUT_MODE)
                ?.let { saved -> ScreenshotAiInputMode.entries.firstOrNull { it.name == saved } }
                ?: return null
            ScreenshotAiProviderSnapshot(
                config = ScreenshotAiProviderConfig(
                    providerId = providerId,
                    enabled = response.getBoolean(KEY_ENABLED),
                    baseUrl = response.getString(KEY_BASE_URL).orEmpty(),
                    model = response.getString(KEY_MODEL).orEmpty(),
                    inputMode = inputMode,
                    balanceEndpoint = response.getString(KEY_BALANCE_ENDPOINT)
                        ?.trim()
                        ?.takeIf(String::isNotBlank)
                ),
                apiKey = response.getString(KEY_API_KEY)?.takeIf(String::isNotBlank)
            )
        }.getOrNull()

        internal fun requestModelSelection(context: Context): ScreenshotAiModelSelection? = runCatching {
            val authority = "${context.packageName}$AUTHORITY_SUFFIX"
            val response = context.contentResolver.call(
                Uri.parse("content://$authority"),
                METHOD_MODEL_SELECTION,
                null,
                null
            ) ?: return null
            if (response.containsKey(KEY_ERROR)) return null
            response.getString(KEY_MODEL_SELECTION)?.toModelSelection()
        }.getOrNull()

        private fun ScreenshotAiModelSelection.toWireValue(): String = when (this) {
            ScreenshotAiModelSelection.Automatic -> "automatic"
            is ScreenshotAiModelSelection.Specific -> "preset:$presetId"
        }

        private fun String.toModelSelection(): ScreenshotAiModelSelection? = when {
            this == "automatic" -> ScreenshotAiModelSelection.Automatic
            startsWith("preset:") -> ScreenshotAiModelSelection.Specific(removePrefix("preset:"))
            else -> null
        }
    }
}
