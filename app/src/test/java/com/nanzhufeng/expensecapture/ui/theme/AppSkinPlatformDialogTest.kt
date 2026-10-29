package com.nanzhufeng.expensecapture.ui.theme

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.util.TypedValue
import android.widget.TextView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppSkinPlatformDialogTest {
    @Test fun selectedSkinControlsNativeVerificationChoiceAndInputEvenWhenActivityIsLight() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        try {
            listOf(AppSkin.MIDNIGHT_SLATE, AppSkin.CHARCOAL_RELIEF).forEach { skin ->
                val context = appSkinDialogContext(activity, skin.tokens)
                val background = TypedValue().also { context.theme.resolveAttribute(android.R.attr.colorBackground, it, true) }.data
                val bg = Color(background).luminance()
                assertTrue(if (skin.tokens.isDark) bg < .1f else bg > .8f)
                var chosen = -1
                val dialog = AlertDialog.Builder(context).setTitle("验证显示")
                    .setItems(arrayOf("系统验证", "Google Authenticator")) { _, index -> chosen = index }.create()
                dialog.show()
                centerAppSkinDialogTitle(dialog)
                val titleId = context.resources.getIdentifier("alertTitle", "id", "android")
                assertEquals(android.view.Gravity.CENTER,
                    dialog.findViewById<TextView>(titleId).gravity)
                val row = dialog.listView.adapter.getView(0, null, dialog.listView) as TextView
                val input = appSkinDialogInput(context, skin.tokens).apply { hint = "请输入6位动态码" }
                listOf(row.currentTextColor, input.currentTextColor).forEach { ink ->
                    val fg = Color(ink).luminance()
                    assertTrue("原生验证控件对比不足", (maxOf(fg, bg) + .05f) / (minOf(fg, bg) + .05f) >= 4.5f)
                }
                System.getenv("NANFENGJI_VISUAL_EVIDENCE_DIR")?.let { directory ->
                    val decor = dialog.window!!.decorView
                    val width = (360 * context.resources.displayMetrics.density).toInt()
                    decor.measure(android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                        android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.AT_MOST))
                    decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
                    val bitmap = android.graphics.Bitmap.createBitmap(decor.width, decor.height, android.graphics.Bitmap.Config.ARGB_8888)
                    decor.draw(android.graphics.Canvas(bitmap))
                    val name = if (skin.tokens.isDark) "dark-verification-dialog.png" else "light-verification-dialog.png"
                    val file = File(directory, name); file.parentFile.mkdirs()
                    file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                if (skin.tokens.isDark) {
                    val hint = Color(input.currentHintTextColor).compositeOver(Color(background)).luminance()
                    assertTrue("动态码提示不可读", (maxOf(hint, bg) + .05f) / (minOf(hint, bg) + .05f) >= 4.5f)
                }
                dialog.listView.performItemClick(row, 1, 1)
                assertEquals(1, chosen)
                dialog.dismiss()
            }
        } finally { activity.finish() }
    }
}
