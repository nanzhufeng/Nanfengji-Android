package com.nanzhufeng.expensecapture.data.capture

import android.content.Context
import android.os.Build

/** Device-local consent; deliberately absent from portable settings and full backups. */
internal fun createShortcutProbe(context: Context): ShortcutProbe {
    val preferences = context.getSharedPreferences("system_shortcut_probe", Context.MODE_PRIVATE)
    return ShortcutProbe(
        supported = Build.VERSION.SDK_INT >= 34,
        consentAccepted = preferences.getBoolean("consent_v2", false),
        enabled = preferences.getBoolean("enabled", false),
        saveChoice = { consent, enabled ->
            preferences.edit().putBoolean("consent_v2", consent).putBoolean("enabled", enabled).apply()
        }
    )
}
