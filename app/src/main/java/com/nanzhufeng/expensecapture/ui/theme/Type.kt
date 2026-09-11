package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val AppFontAssetPath = "fonts/noto_sans_sc_variable.ttf"
private const val EnlargedSystemFontScaleDamping = 0.7f

enum class AppFontSize(
    val id: String,
    val displayName: String,
    val multiplier: Float
) {
    SMALL("small", "较小", 0.80f),
    STANDARD("standard", "标准", 1.00f),
    LARGE("large", "较大", 1.12f);

    companion object {
        fun fromStoredId(id: String?): AppFontSize = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

/**
 * 保留用户的系统无障碍偏好，但收敛放大字体对紧凑账本界面的冲击。
 * 例如系统 1.4x 在 App 内呈现为 1.28x；默认和缩小字体不受影响。
 */
internal fun appFontScale(
    systemFontScale: Float,
    appFontSize: AppFontSize = AppFontSize.STANDARD
): Float = when {
    systemFontScale <= 1f -> systemFontScale
    else -> 1f + (systemFontScale - 1f) * EnlargedSystemFontScaleDamping
} * appFontSize.multiplier

/** 图标随软件内字号档位做视觉缩放；不改变布局或最小触控范围。 */
internal fun appIconScale(appFontSize: AppFontSize): Float = appFontSize.multiplier

@Composable
fun rememberAppTypography(): Typography {
    val context = LocalContext.current
    val fontFamily = remember(context) {
        FontFamily(
            appFont(context.assets, FontWeight.Normal),
            appFont(context.assets, FontWeight.Medium),
            appFont(context.assets, FontWeight.SemiBold),
            appFont(context.assets, FontWeight.Bold)
        )
    }
    return remember(fontFamily) { appTypography(fontFamily) }
}

private fun appFont(
    assetManager: android.content.res.AssetManager,
    weight: FontWeight
) = Font(
    path = AppFontAssetPath,
    assetManager = assetManager,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

internal fun appTypography(fontFamily: FontFamily) = Typography(
    headlineMedium = TextStyle(fontFamily = fontFamily, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = fontFamily, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = fontFamily, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = fontFamily, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = fontFamily, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontFamily = fontFamily, fontSize = 11.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontFamily = fontFamily, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)
