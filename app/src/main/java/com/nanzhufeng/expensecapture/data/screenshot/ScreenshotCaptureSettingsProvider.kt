package com.nanzhufeng.expensecapture.data.screenshot

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/**
 * 默认进程拥有截图录入开关。独立截图进程只读取这个快照，不能依赖自己的
 * SharedPreferences 缓存来判断用户是否刚刚开启或关闭功能。
 */
class ScreenshotCaptureSettingsProvider : ContentProvider() {
    override fun onCreate(): Boolean = context != null

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? = when (method) {
        METHOD_SNAPSHOT -> {
            val settings = SharedPreferencesScreenshotCapturePreferences(
                requireNotNull(context).applicationContext
            ).settings.value
            Bundle().apply {
                putBoolean(KEY_ENABLED, settings.enabled)
                putLong(KEY_WATERMARK, settings.watermarkMillis)
                putBoolean(KEY_AUTO_DELETE_ENABLED, settings.autoDeleteEnabled)
            }
        }
        else -> super.call(method, arg, extras)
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
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        private const val AUTHORITY_SUFFIX = ".screenshot-capture-settings"
        private const val METHOD_SNAPSHOT = "snapshot"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WATERMARK = "watermark"
        private const val KEY_AUTO_DELETE_ENABLED = "auto_delete_enabled"

        internal fun requestSnapshot(context: Context): ScreenshotCaptureSettings? = runCatching {
            val response = context.contentResolver.call(
                Uri.parse("content://${context.packageName}$AUTHORITY_SUFFIX"),
                METHOD_SNAPSHOT,
                null,
                null
            ) ?: return null
            ScreenshotCaptureSettings(
                enabled = response.getBoolean(KEY_ENABLED),
                watermarkMillis = response.getLong(KEY_WATERMARK),
                autoDeleteEnabled = response.getBoolean(KEY_AUTO_DELETE_ENABLED, true),
            )
        }.getOrNull()
    }
}
