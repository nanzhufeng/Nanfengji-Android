package com.nanzhufeng.expensecapture.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nanzhufeng.expensecapture.R

enum class HeaderMaterial {
    CHARCOAL_RELIEF,
    WOOD_FELT_MAPLE,
    FROST_CURVE,
    RIBBON_LEAF,
    COPPER_CONTOUR,
    JADE_SATIN
}

@Immutable
data class AppSkinTokens(
    val background: Color,
    val backgroundTop: Color,
    val backgroundWatermark: Color,
    val backgroundWatermarkAlpha: Float,
    val entryBackground: Color,
    val entrySurface: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val calendarSurface: Color,
    val heavySurface: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val centerAction: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnHeavy: Color,
    val outline: Color,
    val divider: Color,
    val inputSurface: Color,
    val modalSurface: Color,
    val scrim: Color,
    val calendarCell: Color,
    val calendarSelected: Color,
    val navContainer: Color,
    val navSelected: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val chartPalette: List<Color>,
    val headerMaterial: HeaderMaterial,
    val backgroundDecorationAlpha: Float
)

@Immutable
data class AppSkinVisualRecipe(
    @DrawableRes val headerArtworkRes: Int,
    val headerContentColor: Color,
    val headerChromeColor: Color,
    val headerTextScrimColor: Color,
    val headerTextScrimAlpha: Float,
    val headerToneWashColor: Color = Color.Transparent,
    val headerToneWashAlpha: Float = 0f,
    val stripPreviewAlignment: Alignment = Alignment.Center
)

enum class AppSkin(
    val id: String,
    val displayName: String,
    val visualRecipe: AppSkinVisualRecipe,
    val tokens: AppSkinTokens
) {
    CHARCOAL_RELIEF(
        id = "charcoal_relief",
        displayName = "玄岩浮影",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_charcoal_relief,
            headerContentColor = Color(0xFFFFFBF7),
            headerChromeColor = Color(0xFFFFFBF7),
            headerTextScrimColor = Color(0xFF120F0D),
            headerTextScrimAlpha = 0.34f
        ),
        tokens = skinTokens(
            background = Color(0xFFF5F4F1),
            entryBackground = Color(0xFFF9F8F6),
            surface = Color(0xFFFFFEFC),
            surfaceRaised = Color(0xFFFFFDFC),
            calendarSurface = Color(0xFFFFFFFF),
            heavySurface = Color(0xFF2B2522),
            primaryAccent = Color(0xFF6ECC54),
            secondaryAccent = Color(0xFFEB5C20),
            centerAction = Color(0xFFDCA966),
            textPrimary = Color(0xFF261F1C),
            textSecondary = Color(0xFF6F625B),
            calendarCell = Color(0xFFFAF7F3),
            headerMaterial = HeaderMaterial.CHARCOAL_RELIEF,
            backgroundDecorationAlpha = 0.04f
        )
    ),
    FOREST_MAPLE(
        id = "forest_maple",
        displayName = "青林木语",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_forest_maple,
            headerContentColor = Color(0xFFFFFBF7),
            headerChromeColor = Color(0xFFFFFBF7),
            headerTextScrimColor = Color(0xFF0B3D30),
            headerTextScrimAlpha = 0.30f
        ),
        tokens = skinTokens(
            background = Color(0xFFEBF3E9),
            entryBackground = Color(0xFFF5F8F4),
            surface = Color(0xFFFFFEFB),
            surfaceRaised = Color(0xFFFFFDF9),
            calendarSurface = Color(0xFFFEFFFE),
            heavySurface = Color(0xFF1F4D3B),
            primaryAccent = Color(0xFF2F6A4A),
            secondaryAccent = Color(0xFFD87832),
            centerAction = Color(0xFFEDAA45),
            textPrimary = Color(0xFF203329),
            textSecondary = Color(0xFF607068),
            calendarCell = Color(0xFFF2F8EF),
            headerMaterial = HeaderMaterial.WOOD_FELT_MAPLE,
            backgroundDecorationAlpha = 0.035f
        )
    ),
    BURGUNDY_FROST(
        id = "burgundy_frost",
        displayName = "枫绯凝霜",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_burgundy_frost,
            headerContentColor = Color(0xFFFFFBF7),
            headerChromeColor = Color(0xFFFFFBF7),
            headerTextScrimColor = Color(0xFF650022),
            headerTextScrimAlpha = 0.52f
        ),
        tokens = skinTokens(
            background = Color(0xFFF7F2F3),
            entryBackground = Color(0xFFFAF7F8),
            surface = Color(0xFFFFFEFC),
            surfaceRaised = Color(0xFFFFFDFC),
            calendarSurface = Color(0xFFFFFFFF),
            heavySurface = Color(0xFF470125),
            primaryAccent = Color(0xFF982A54),
            secondaryAccent = Color(0xFFEB5C20),
            centerAction = Color(0xFFF38F7E),
            textPrimary = Color(0xFF351520),
            textSecondary = Color(0xFF755865),
            calendarCell = Color(0xFFFBF5F6),
            headerMaterial = HeaderMaterial.FROST_CURVE,
            backgroundDecorationAlpha = 0.045f
        )
    ),
    BURGUNDY_RIBBON(
        id = "burgundy_ribbon",
        displayName = "绛绡叠韵",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_burgundy_ribbon,
            headerContentColor = Color(0xFF32131E),
            headerChromeColor = Color(0xFF7D153E),
            headerTextScrimColor = Color(0xFFFFF9F5),
            headerTextScrimAlpha = 0.38f
        ),
        tokens = skinTokens(
            background = Color(0xFFF7F2F3),
            entryBackground = Color(0xFFFAF7F8),
            surface = Color(0xFFFFFEFC),
            surfaceRaised = Color(0xFFFFFDFC),
            calendarSurface = Color(0xFFFFFFFF),
            heavySurface = Color(0xFF35001C),
            primaryAccent = Color(0xFF7D153E),
            secondaryAccent = Color(0xFFF9D46C),
            centerAction = Color(0xFFF9D46C),
            textPrimary = Color(0xFF32131E),
            textSecondary = Color(0xFF70525F),
            calendarCell = Color(0xFFFBF5F6),
            headerMaterial = HeaderMaterial.RIBBON_LEAF,
            backgroundDecorationAlpha = 0.04f
        )
    ),
    BROWN_CONTOUR(
        id = "brown_contour",
        displayName = "铜棕弦影",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_brown_contour,
            headerContentColor = Color(0xFFFFFBF7),
            headerChromeColor = Color(0xFFFFFBF7),
            headerTextScrimColor = Color(0xFF1F1713),
            headerTextScrimAlpha = 0.34f
        ),
        tokens = skinTokens(
            background = Color(0xFFF5F2EF),
            entryBackground = Color(0xFFF9F7F5),
            surface = Color(0xFFFFFEFC),
            surfaceRaised = Color(0xFFFFFDFC),
            calendarSurface = Color(0xFFFFFFFF),
            heavySurface = Color(0xFF4A2D22),
            primaryAccent = Color(0xFF018B8D),
            secondaryAccent = Color(0xFFC77A3F),
            centerAction = Color(0xFFF58F55),
            textPrimary = Color(0xFF30221D),
            textSecondary = Color(0xFF6D5A52),
            calendarCell = Color(0xFFFAF6F0),
            headerMaterial = HeaderMaterial.COPPER_CONTOUR,
            backgroundDecorationAlpha = 0.05f
        )
    ),
    JADE_SATIN(
        id = "jade_satin",
        displayName = "青玉流岚",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_jade_satin,
            headerContentColor = Color(0xFF203330),
            headerChromeColor = Color(0xFF018B8D),
            headerTextScrimColor = Color(0xFFF3FAFB),
            headerTextScrimAlpha = 0.44f,
            headerToneWashColor = Color(0xFFF2FAFC),
            headerToneWashAlpha = 0.14f,
            stripPreviewAlignment = BiasAlignment(
                horizontalBias = 0f,
                verticalBias = -0.22f
            )
        ),
        tokens = skinTokens(
            background = Color(0xFFEAF3F0),
            entryBackground = Color(0xFFF4F8F7),
            surface = Color(0xFFFEFFFE),
            surfaceRaised = Color(0xFFFBFEFC),
            calendarSurface = Color(0xFFFFFFFF),
            heavySurface = Color(0xFF234B47),
            primaryAccent = Color(0xFF018B8D),
            secondaryAccent = Color(0xFFEB5C20),
            centerAction = Color(0xFFF4A060),
            textPrimary = Color(0xFF203330),
            textSecondary = Color(0xFF5D6F6A),
            calendarCell = Color(0xFFF2FAF7),
            headerMaterial = HeaderMaterial.JADE_SATIN,
            backgroundDecorationAlpha = 0.035f
        )
    );

    companion object {
        fun fromStoredId(storedId: String?): AppSkin =
            entries.firstOrNull { it.id == storedId } ?: CHARCOAL_RELIEF
    }
}

private fun skinTokens(
    background: Color,
    entryBackground: Color,
    surface: Color,
    surfaceRaised: Color,
    calendarSurface: Color,
    heavySurface: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    centerAction: Color,
    textPrimary: Color,
    textSecondary: Color,
    calendarCell: Color,
    headerMaterial: HeaderMaterial,
    backgroundDecorationAlpha: Float
): AppSkinTokens = AppSkinTokens(
    background = background,
    backgroundTop = lerp(background, heavySurface, 0.24f),
    backgroundWatermark = lerp(lerp(background, heavySurface, 0.24f), Color.White, 0.55f),
    backgroundWatermarkAlpha = 0.34f,
    entryBackground = entryBackground,
    entrySurface = Color.White,
    surface = surface,
    surfaceRaised = surfaceRaised,
    calendarSurface = calendarSurface,
    heavySurface = heavySurface,
    primaryAccent = primaryAccent,
    secondaryAccent = secondaryAccent,
    centerAction = centerAction,
    textPrimary = textPrimary,
    textSecondary = textSecondary,
    textOnHeavy = Color(0xFFFFFBF7),
    outline = lerp(surface, textPrimary, 0.10f),
    divider = lerp(surface, textPrimary, 0.07f),
    inputSurface = surfaceRaised,
    modalSurface = surfaceRaised,
    // 模态遮罩必须保持中性灰黑，不能让酒红、绿色或棕色皮肤染到背景压暗层。
    scrim = Color(0xFF303236).copy(alpha = 0.42f),
    calendarCell = calendarCell,
    calendarSelected = lerp(calendarCell, primaryAccent, 0.18f),
    navContainer = heavySurface,
    navSelected = secondaryAccent,
    success = Color(0xFF21865B),
    warning = Color(0xFFA85B00),
    error = Color(0xFFB3261E),
    chartPalette = listOf(
        Color(0xFFEF6B5B), // 珊瑚红
        Color(0xFFF2A23A), // 琥珀橙
        Color(0xFF58B368), // 清亮绿
        Color(0xFF2EADA4), // 湖水青
        Color(0xFF4B8FE5), // 天青蓝
        Color(0xFF8A6ED5), // 鸢尾紫
        Color(0xFFD86D9D), // 山茶粉
        Color(0xFF6A9FC4)  // 雾霁蓝
    ),
    headerMaterial = headerMaterial,
    backgroundDecorationAlpha = backgroundDecorationAlpha
)
