package com.nanzhufeng.expensecapture.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.nanzhufeng.expensecapture.R

enum class HeaderMaterial {
    CHARCOAL_RELIEF,
    WOOD_FELT_MAPLE,
    FROST_CURVE,
    RIBBON_LEAF,
    COPPER_CONTOUR,
    JADE_SATIN
}

/** Weaken only the shared backdrop tint; foreground actions and numbers use original tokens. */
internal fun AppSkinTokens.forMutedPageBackground(): AppSkinTokens = copy(
    background = lerp(if (isDark) Color(0xFF161616) else Color(0xFFF7F7F7), background, pageBackdropTintRetention),
    backgroundTop = lerp(if (isDark) Color(0xFF1B1B1B) else Color(0xFFE5E5E5), backgroundTop, pageBackdropTintRetention),
    backgroundWatermark = lerp(if (isDark) Color(0xFF3C3C3C) else Color.White, backgroundWatermark, pageBackdropTintRetention)
)

/** Neutral card carriers; preserve every action, text, number and semantic accent. */
internal fun AppSkinTokens.forHomeCardSurfaces(): AppSkinTokens = copy(
    surface = if (isDark) Color(0xFF252525) else Color.White,
    surfaceRaised = if (isDark) Color(0xFF2C2C2C) else Color(0xFFFAFAFA),
    calendarSurface = if (isDark) Color(0xFF252525) else Color.White,
    calendarCell = if (isDark) Color(0xFF282828) else Color(0xFFFDFDFD),
    outline = if (isDark) Color(0xFF414141) else Color(0xFFE8E8E8),
    divider = if (isDark) Color(0xFF3D3D3D) else Color(0xFFEEEEEE)
)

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
    val backgroundDecorationAlpha: Float,
    val isDark: Boolean = false,
    val onAccent: Color = textOnHeavy,
    val decorativeSurface: Color = Color.White,
    val actionContainer: Color = primaryAccent,
    val pageBackdropTintRetention: Float = 0.08f
) {
    /** Controls separate from white cards through luminance, without perimeter strokes. */
    val controlSurface: Color
        get() = if (isDark) surfaceRaised else Color(0xFFF1F1F0)

    fun selectionSurface(accent: Color): Color =
        lerp(controlSurface, accent, if (isDark) 0.24f else 0.16f)

    /** Filled controls have their own dark surface; readable accents remain for small labels. */
    fun actionSurface(accent: Color): Color = when {
        !isDark -> accent
        accent == primaryAccent -> actionContainer
        accent == surface || accent == surfaceRaised || accent == calendarSurface -> accent
        else -> lerp(surfaceRaised, readableAccent(accent), 0.18f)
    }

    /** Keep category hues while making their labels legible on dark raised surfaces. */
    fun readableAccent(color: Color, background: Color = surfaceRaised): Color {
        if (!isDark) return color
        fun contrast(candidate: Color): Float =
            (maxOf(candidate.luminance(), background.luminance()) + 0.05f) /
                (minOf(candidate.luminance(), background.luminance()) + 0.05f)
        if (contrast(color) >= 4.5f) return color
        var low = 0f
        var high = 1f
        repeat(10) {
            val mid = (low + high) / 2f
            if (contrast(lerp(color, textPrimary, mid)) >= 4.5f) high = mid else low = mid
        }
        return lerp(color, textPrimary, high)
    }
}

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
            primaryAccent = Color(0xFF756457),
            secondaryAccent = Color(0xFFEB5C20),
            centerAction = Color(0xFFDCA966),
            textPrimary = Color(0xFF261F1C),
            textSecondary = Color(0xFF6F625B),
            calendarCell = Color(0xFFFAF7F3),
            headerMaterial = HeaderMaterial.CHARCOAL_RELIEF,
            pageBackdropTintRetention = 0.08f,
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
            primaryAccent = Color(0xFF486957),
            secondaryAccent = Color(0xFFD87832),
            centerAction = Color(0xFFEDAA45),
            textPrimary = Color(0xFF203329),
            textSecondary = Color(0xFF607068),
            calendarCell = Color(0xFFF2F8EF),
            headerMaterial = HeaderMaterial.WOOD_FELT_MAPLE,
            pageBackdropTintRetention = 0.015f,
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
            pageBackdropTintRetention = 0.045f,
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
            pageBackdropTintRetention = 0.035f,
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
            primaryAccent = Color(0xFF466D70),
            secondaryAccent = Color(0xFFC77A3F),
            centerAction = Color(0xFFF58F55),
            textPrimary = Color(0xFF30221D),
            textSecondary = Color(0xFF6D5A52),
            calendarCell = Color(0xFFFAF6F0),
            headerMaterial = HeaderMaterial.COPPER_CONTOUR,
            pageBackdropTintRetention = 0.06f,
            backgroundDecorationAlpha = 0.05f
        )
    ),
    JADE_SATIN(
        id = "jade_satin",
        displayName = "青玉流岚",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_jade_satin,
            headerContentColor = Color(0xFF203330),
            headerChromeColor = Color(0xFF466D70),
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
            primaryAccent = Color(0xFF466D70),
            secondaryAccent = Color(0xFFEB5C20),
            centerAction = Color(0xFFF4A060),
            textPrimary = Color(0xFF203330),
            textSecondary = Color(0xFF5D6F6A),
            calendarCell = Color(0xFFF2FAF7),
            headerMaterial = HeaderMaterial.JADE_SATIN,
            pageBackdropTintRetention = 0.025f,
            backgroundDecorationAlpha = 0.035f
        )
    ),
    MIDNIGHT_SLATE(
        id = "midnight_slate",
        displayName = "墨夜静谧",
        visualRecipe = AppSkinVisualRecipe(
            headerArtworkRes = R.drawable.skin_header_charcoal_relief,
            headerContentColor = Color(0xFFE8E6E2),
            headerChromeColor = Color(0xFFC8AE92),
            headerTextScrimColor = Color(0xFF171A1F),
            headerTextScrimAlpha = 0.50f,
            headerToneWashColor = Color(0xFF11151B),
            headerToneWashAlpha = 0.76f
        ),
        tokens = darkSkinTokens()
    );

    companion object {
        fun fromStoredId(storedId: String?): AppSkin =
            entries.firstOrNull { it.id == storedId } ?: CHARCOAL_RELIEF
    }
}

private fun darkSkinTokens() = AppSkinTokens(
    background = Color(0xFF171A1F),
    backgroundTop = Color(0xFF242A32),
    backgroundWatermark = Color(0xFF68717C),
    backgroundWatermarkAlpha = 0.10f,
    entryBackground = Color(0xFF1C2026),
    entrySurface = Color(0xFF252A31),
    surface = Color(0xFF23272E),
    surfaceRaised = Color(0xFF2D333C),
    calendarSurface = Color(0xFF23272E),
    heavySurface = Color(0xFF101318),
    primaryAccent = Color(0xFFA7BACB),
    secondaryAccent = Color(0xFFD9A386),
    centerAction = Color(0xFF3C4C5B),
    textPrimary = Color(0xFFE8E6E2),
    textSecondary = Color(0xFFADB3BD),
    textOnHeavy = Color(0xFFE8E6E2),
    outline = Color(0xFF4A535F),
    divider = Color(0xFF343B45),
    inputSurface = Color(0xFF2D333C),
    modalSurface = Color(0xFF2D333C),
    scrim = Color.Black.copy(alpha = 0.60f),
    calendarCell = Color(0xFF303740),
    calendarSelected = Color(0xFF303D4A),
    navContainer = Color(0xFF161A20),
    navSelected = Color(0xFF3C4C5B),
    success = Color(0xFFA8BECA),
    warning = Color(0xFFD6B684),
    error = Color(0xFFE6A09D),
    chartPalette = listOf(
        Color(0xFFD99D90), Color(0xFFD5B080), Color(0xFF9DB3A7), Color(0xFFC3A0CD),
        Color(0xFF96AFD3), Color(0xFFB3A3D2), Color(0xFFD1A1B7), Color(0xFF91B1C7),
        Color(0xFFD0A482), Color(0xFFB4C17F), Color(0xFF82C0BA), Color(0xFFB2AABA),
        Color(0xFFD2A1AF), Color(0xFF9DC28D), Color(0xFFD8C08A), Color(0xFFA3ADD2)
    ),
    headerMaterial = HeaderMaterial.CHARCOAL_RELIEF,
    backgroundDecorationAlpha = 0.025f,
    isDark = true,
    onAccent = Color(0xFF27221D),
    decorativeSurface = Color(0xFF343B45),
    actionContainer = Color(0xFF3C4C5B),
    pageBackdropTintRetention = 0.06f
)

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
    backgroundDecorationAlpha: Float,
    pageBackdropTintRetention: Float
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
    success = Color(0xFF536F7C),
    warning = Color(0xFFA85B00),
    error = Color(0xFFB3261E),
    chartPalette = listOf(
        Color(0xFFEF6B5B), Color(0xFFF2A23A), Color(0xFF758D87), Color(0xFFB57BC2),
        Color(0xFF4B8FE5), Color(0xFF8A6ED5), Color(0xFFD86D9D), Color(0xFF6A9FC4),
        Color(0xFFAC7B52), Color(0xFF91A346), Color(0xFF3D9090), Color(0xFF8C8495),
        Color(0xFFBB778B), Color(0xFF68A35D), Color(0xFFB59643), Color(0xFF5A6EA3)
    ),
    headerMaterial = headerMaterial,
    backgroundDecorationAlpha = backgroundDecorationAlpha,
    pageBackdropTintRetention = pageBackdropTintRetention
)
