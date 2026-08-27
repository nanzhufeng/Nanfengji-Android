package com.nanzhufeng.expensecapture.ui.theme

import android.content.Context
import android.content.SharedPreferences

/** 只保存本机外观选择，不参与账本、导入导出或备份恢复。 */
class AppSkinPreferenceStore internal constructor(
    private val preferences: SharedPreferences
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE)
    )

    fun read(): AppSkin = AppSkin.fromStoredId(
        preferences.getString(KEY_SELECTED_SKIN, null)
    )

    fun write(skin: AppSkin) {
        preferences.edit().putString(KEY_SELECTED_SKIN, skin.id).apply()
    }

    private companion object {
        private const val PREFERENCE_NAME = "app_skin_preferences"
        private const val KEY_SELECTED_SKIN = "selected_skin"
    }
}
