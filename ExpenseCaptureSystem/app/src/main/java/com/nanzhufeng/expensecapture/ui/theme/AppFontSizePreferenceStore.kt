package com.nanzhufeng.expensecapture.ui.theme

import android.content.Context
import android.content.SharedPreferences

/** 只保存本机显示字号，不参与账本、备份、恢复或云同步。 */
class AppFontSizePreferenceStore internal constructor(
    private val preferences: SharedPreferences
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE)
    )

    fun read(): AppFontSize = AppFontSize.fromStoredId(
        preferences.getString(KEY_SELECTED_FONT_SIZE, null)
    )

    fun write(fontSize: AppFontSize) {
        preferences.edit().putString(KEY_SELECTED_FONT_SIZE, fontSize.id).apply()
    }

    private companion object {
        private const val PREFERENCE_NAME = "app_font_size_preferences"
        private const val KEY_SELECTED_FONT_SIZE = "selected_font_size"
    }
}
