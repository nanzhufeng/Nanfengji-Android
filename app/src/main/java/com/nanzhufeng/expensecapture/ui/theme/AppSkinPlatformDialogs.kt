package com.nanzhufeng.expensecapture.ui.theme

import android.content.Context
import android.view.ContextThemeWrapper
import android.widget.EditText
import androidx.compose.ui.graphics.toArgb

/** App-owned platform dialogs follow the selected skin, independently of the OS theme. */
internal fun appSkinDialogContext(context: Context, tokens: AppSkinTokens): Context = ContextThemeWrapper(
    context,
    if (tokens.isDark) android.R.style.Theme_Material_Dialog_Alert
    else android.R.style.Theme_Material_Light_Dialog_Alert
)

/** The code field uses skin ink; native light widgets retain their platform appearance. */
internal fun appSkinDialogInput(context: Context, tokens: AppSkinTokens): EditText = EditText(context).apply {
    if (tokens.isDark) {
        setTextColor(tokens.textPrimary.toArgb())
        setHintTextColor(tokens.textSecondary.toArgb())
        backgroundTintList = android.content.res.ColorStateList.valueOf(tokens.primaryAccent.toArgb())
    }
}

/** Platform AlertDialog has no public title-view id; preserve its native layout and center the app title. */
@android.annotation.SuppressLint("DiscouragedApi")
internal fun centerAppSkinDialogTitle(dialog: android.app.AlertDialog) {
    val id = dialog.context.resources.getIdentifier("alertTitle", "id", "android")
    if (id != 0) dialog.findViewById<android.widget.TextView>(id)?.apply {
        gravity = android.view.Gravity.CENTER
        textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
    }
}
