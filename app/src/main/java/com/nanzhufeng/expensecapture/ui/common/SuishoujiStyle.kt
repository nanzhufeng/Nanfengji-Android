package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayMark
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

object SuishoujiColors {
    val WarmOrange = Color(0xFFE08B3E)
    val DustyRed = Color(0xFFE75C6D)
    val MossGreen = Color(0xFF536F7C)
    val Sage = Color(0xFF587B79)
    val Clay = Color(0xFFC97057)
    val Honey = Color(0xFFE6AF52)
    val SoftCream = Color(0xFFFFF0DA)
    val MistBlue = Color(0xFF4C8ED9)
    val GoogleButtonBorder = Color(0xFF747775)
    val GoogleButtonText = Color(0xFF1F1F1F)
    val GoogleButtonDisabledSurface = Color(0xFFF2F2F2)
    val GoogleButtonDisabledText = Color(0xFF5F6368)
    val SoftPurple = Color(0xFF776BE4)
    val NanfengAiGreen = Color(0xFF3D7052)
    val NanfengAiGold = Color(0xFFB99A58)
    val NanfengAiActionOrange = Color(0xFFF47A20)
    val NanfengAiOpenAi = Color(0xFF167A57)
    val NanfengAiClaude = Color(0xFFB55325)
    val NanfengAiDeepSeek = Color(0xFF3568C8)
    val NanfengAiQwen = Color(0xFF7651B8)
    val NanfengAiOpenAiSurface = Color(0xFFEBF6F1)
    val NanfengAiClaudeSurface = Color(0xFFFBF0EB)
    val NanfengAiDeepSeekSurface = Color(0xFFEEF3FD)
    val NanfengAiQwenSurface = Color(0xFFF4F0FD)
    val NanfengAiFallbackSurface = Color(0xFFFCF8ED)
    val NanfengAiDeepSeekText = Color(0xFF1E4EA8)
    val NanfengAiQwenText = Color(0xFF5A328E)
    val NanfengAiDeepSeekSummary = Color(0xFF315EAF)
    val NanfengAiQwenSummary = Color(0xFF68419C)
    val DeepInk = Color(0xFF181A2A)
    val DeepInk2 = Color(0xFF272943)
    val SoftShadow = Color(0x2B172033)
}

fun contrastRatio(foreground: Color, background: Color): Float {
    val resolvedForeground = if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
    val lighter = maxOf(resolvedForeground.luminance(), background.luminance())
    val darker = minOf(resolvedForeground.luminance(), background.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

fun accessibleContentColor(
    background: Color,
    lightCandidate: Color,
    darkCandidate: Color
): Color {
    val preferred = if (
        contrastRatio(lightCandidate, background) >= contrastRatio(darkCandidate, background)
    ) {
        lightCandidate
    } else {
        darkCandidate
    }
    if (contrastRatio(preferred, background) >= 4.5f) return preferred
    return if (contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)) {
        Color.White
    } else {
        Color.Black
    }
}

fun accessiblePreferredColor(
    preferred: Color,
    fallback: Color,
    background: Color,
    minimumContrast: Float = 4.5f
): Color = if (contrastRatio(preferred, background) >= minimumContrast) {
    preferred
} else if (contrastRatio(fallback, background) >= minimumContrast) {
    fallback
} else {
    accessibleContentColor(background, Color.White, Color.Black)
}

val FluidSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessLow
)

fun Modifier.softLayerShadow(
    shape: RoundedCornerShape,
    elevation: Dp = 8.dp,
    ambientAlpha: Int = 0x0E,
    spotAlpha: Int = 0x1C
): Modifier = shadow(
    elevation = elevation,
    shape = shape,
    clip = false,
    ambientColor = Color((ambientAlpha shl 24) or 0x172033),
    spotColor = Color((spotAlpha shl 24) or 0x172033)
)

fun Modifier.whiteCardShadow(
    shape: RoundedCornerShape
): Modifier = softLayerShadow(
    shape = shape,
    elevation = 9.dp,
    ambientAlpha = 0x0A,
    spotAlpha = 0x18
)

fun Modifier.softCircleShadow(
    elevation: Dp = 8.dp,
    ambientAlpha: Int = 0x0E,
    spotAlpha: Int = 0x1C
): Modifier = shadow(
    elevation = elevation,
    shape = CircleShape,
    clip = false,
    ambientColor = Color((ambientAlpha shl 24) or 0x172033),
    spotColor = Color((spotAlpha shl 24) or 0x172033)
)

@Composable
fun SoftShadowLayer(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape,
    blur: Dp = 14.dp,
    offsetY: Dp = 7.dp,
    color: Color? = null
) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = modifier
            .padding(horizontal = 5.dp)
            .offset(y = offsetY)
            .blur(blur, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            .background(color ?: colors.heavySurface.copy(alpha = 0.11f), shape)
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Card(
        modifier = modifier
            .padding(horizontal = 2.dp, vertical = 1.5f.dp)
            .whiteCardShadow(shape)
            .fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.84f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.verticalGradient(
                        listOf(
                            colors.surface,
                            colors.surface,
                            colors.surfaceRaised
                        )
                    ),
                    shape = shape
                )
                .fillMaxWidth()
        ) {
            content()
        }
    }
}

@Composable
fun WarmChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SuishoujiColors.WarmOrange,
    leading: String? = null
) {
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(18.dp)
    val chipSurface = if (selected) colors.actionSurface(accent) else colors.surface
    val readableAccent = colors.readableAccent(accent, chipSurface)
    Box(
        modifier = modifier
            .softLayerShadow(
                shape,
                elevation = if (colors.isDark) 0.dp else if (selected) 7.dp else 3.dp,
                ambientAlpha = if (selected) 0x0C else 0x05,
                spotAlpha = if (selected) 0x18 else 0x0E
            )
            .background(
                brush = if (colors.isDark) {
                    Brush.verticalGradient(listOf(chipSurface, chipSurface))
                } else if (selected) {
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.155f),
                            accent.copy(alpha = 0.080f),
                            colors.surface.copy(alpha = 0.98f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(colors.surface, colors.surfaceRaised)
                    )
                },
                shape = shape
            )
            .border(1.2.dp, if (selected) accent.copy(alpha = 0.34f) else colors.outline.copy(alpha = 0.72f), shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(accent.copy(alpha = if (selected) 0.18f else 0.075f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = leading,
                        color = readableAccent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = if (selected) readableAccent else colors.textSecondary.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

fun regionAccent(region: Region): Color = when (region) {
    Region.CN -> Color(0xFFD86B3C)
    Region.US -> Color(0xFF637E79)
    Region.HK -> Color(0xFFC96B8C)
}

fun categoryAccent(category: L1Category): Color = when (category) {
    L1Category.FOOD -> Color(0xFFE0793F)
    L1Category.TRANSPORT -> Color(0xFF4D8EDA)
    L1Category.LIVING -> Color(0xFF6C8270)
    L1Category.SHOPPING -> Color(0xFFE15E78)
    L1Category.MEMBERSHIP -> Color(0xFFB96ADC)
    L1Category.ENTERTAINMENT -> Color(0xFF7B6BE5)
    L1Category.LEARNING -> Color(0xFF5C92C2)
    L1Category.SOCIAL -> Color(0xFFE09A4E)
    L1Category.HEALTH -> Color(0xFF587B79)
    L1Category.DIGITAL_SERVICE -> Color(0xFF5A67CC)
    L1Category.DONATION -> Color(0xFFC7834F)
    L1Category.INCOME -> Color(0xFF637E79)
    L1Category.FINANCE -> Color(0xFF536F7C)
    else -> Color(0xFF8A7A70)
}

fun categoryMark(category: L1Category): String = when (category) {
    L1Category.FOOD -> "食"
    L1Category.TRANSPORT -> "行"
    L1Category.LIVING -> "居"
    L1Category.SHOPPING -> "购"
    L1Category.MEMBERSHIP -> "会"
    L1Category.ENTERTAINMENT -> "娱"
    L1Category.LEARNING -> "学"
    L1Category.SOCIAL -> "社"
    L1Category.HEALTH -> "医"
    L1Category.DIGITAL_SERVICE -> "网"
    L1Category.DONATION -> "捐"
    L1Category.INCOME -> "收"
    L1Category.FINANCE -> "金"
    else -> category.label.take(1)
}

fun sourceAccent(source: SourceType): Color = when (source) {
    SourceType.MANUAL -> SuishoujiColors.Sage
    SourceType.WECHAT_PAY -> SuishoujiColors.MossGreen
    SourceType.ALIPAY -> SuishoujiColors.MistBlue
    SourceType.BANK_CARD -> SuishoujiColors.SoftPurple
    SourceType.CREDIT_CARD -> SuishoujiColors.DustyRed
    SourceType.JD_BAITIAO -> Color(0xFFE15E78)
    SourceType.MEITUAN_MONTHLY_PAY -> Color(0xFFE6A84E)
    SourceType.TAOBAO -> Color(0xFFE08B3E)
    SourceType.PINDUODUO -> Color(0xFFE75C6D)
    SourceType.CSV, SourceType.XLSX -> SuishoujiColors.WarmOrange
    SourceType.IMAGE -> SuishoujiColors.MistBlue
    SourceType.SUBSCRIPTION_PLAN -> Color(0xFFB96ADC)
    SourceType.UNKNOWN -> Color(0xFF8A7A70)
}

fun sourceMark(source: SourceType): String = source.displayMark()

fun warmHeroBrush(): Brush = Brush.linearGradient(
    listOf(
        Color(0xFF0F4B61),
        Color(0xFF266D62),
        Color(0xFF706FE0),
        Color(0xFFD9904B)
    )
)
