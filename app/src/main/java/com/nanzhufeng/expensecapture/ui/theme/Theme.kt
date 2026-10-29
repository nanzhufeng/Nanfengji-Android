package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

val LocalAppSkin = staticCompositionLocalOf { AppSkin.CHARCOAL_RELIEF }
val LocalAppSkinTokens = staticCompositionLocalOf { AppSkin.CHARCOAL_RELIEF.tokens }
val LocalAppSkinVisualRecipe = staticCompositionLocalOf { AppSkin.CHARCOAL_RELIEF.visualRecipe }
internal const val AppIconVisualScale = 0.85f
val LocalAppIconScale = staticCompositionLocalOf { AppIconVisualScale }

@Composable
fun AppIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    val iconScale = LocalAppIconScale.current
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier.graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
        },
        tint = tint
    )
}

@Composable
fun AppIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    val iconScale = LocalAppIconScale.current
    Icon(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier.graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
        },
        tint = tint
    )
}

@Composable
fun ExpenseCaptureTheme(
    skin: AppSkin = AppSkin.CHARCOAL_RELIEF,
    fontSize: AppFontSize = AppFontSize.STANDARD,
    statusBarUsesDarkIcons: Boolean? = null,
    materialHeaderVisible: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = skin.tokens
    val headerContrast = remember(skin) { com.nanzhufeng.expensecapture.ui.home.HeaderArtworkContrastState(skin.visualRecipe.headerTextScrimColor) }
    val darkStatusIcons = statusBarUsesDarkIcons ?: if (materialHeaderVisible) headerContrast.statusBarDarkIcons else !tokens.isDark
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var context = view.context
            while (context is ContextWrapper && context !is Activity) context = context.baseContext
            (context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = darkStatusIcons
                    isAppearanceLightNavigationBars = !tokens.isDark
                    if (android.os.Build.VERSION.SDK_INT >= 29) window.isStatusBarContrastEnforced = false
                }
            }
        }
    }
    val visualRecipe = skin.visualRecipe
    val systemDensity = LocalDensity.current
    val appDensity = remember(systemDensity.density, systemDensity.fontScale, fontSize) {
        Density(
            density = systemDensity.density,
            fontScale = appFontScale(systemDensity.fontScale, fontSize)
        )
    }
    CompositionLocalProvider(
        LocalDensity provides appDensity,
        LocalAppIconScale provides appIconScale(fontSize) * AppIconVisualScale,
        LocalAppSkin provides skin,
        LocalAppSkinTokens provides tokens,
        LocalAppSkinVisualRecipe provides visualRecipe,
        com.nanzhufeng.expensecapture.ui.home.LocalHeaderArtworkContrast provides headerContrast
    ) {
        MaterialTheme(
            colorScheme = remember(tokens) { appColorScheme(tokens) },
            typography = rememberAppTypography(),
            content = {
                CompositionLocalProvider(LocalContentColor provides tokens.textPrimary, content = content)
            }
        )
    }
}

internal fun appColorScheme(tokens: AppSkinTokens): ColorScheme =
    (if (tokens.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = tokens.primaryAccent,
        onPrimary = tokens.onAccent,
        primaryContainer = tokens.calendarSelected,
        onPrimaryContainer = tokens.textPrimary,
        secondary = tokens.secondaryAccent,
        onSecondary = tokens.onAccent,
        secondaryContainer = tokens.calendarSelected,
        onSecondaryContainer = tokens.textPrimary,
        tertiary = tokens.success,
        onTertiary = tokens.onAccent,
        background = tokens.forMutedPageBackground().background,
        onBackground = tokens.textPrimary,
        surface = tokens.surface,
        onSurface = tokens.textPrimary,
        surfaceVariant = tokens.surfaceRaised,
        onSurfaceVariant = tokens.textSecondary,
        outline = tokens.outline,
        outlineVariant = tokens.divider,
        error = tokens.error,
        onError = if (tokens.isDark) tokens.onAccent else Color.White,
        scrim = tokens.scrim,
        surfaceTint = Color.Transparent
    ).let { scheme ->
        if (!tokens.isDark) scheme else scheme.copy(
            surfaceDim = tokens.background,
            surfaceBright = tokens.inputSurface,
            surfaceContainerLowest = tokens.background,
            surfaceContainerLow = tokens.surface,
            surfaceContainer = tokens.surfaceRaised,
            surfaceContainerHigh = tokens.modalSurface,
            surfaceContainerHighest = tokens.inputSurface
        )
    }
