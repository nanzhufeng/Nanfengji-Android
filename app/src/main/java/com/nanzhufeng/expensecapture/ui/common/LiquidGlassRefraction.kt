package com.nanzhufeng.expensecapture.ui.common

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Applies optical displacement to a glass background layer. Foreground labels and icons must be
 * drawn in a sibling above this modifier so that refraction never softens readable content.
 */
fun Modifier.liquidGlassRefraction(
    strength: Dp = 7.dp,
    chromaticShift: Dp = 0.35.dp
): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }

    val density = LocalDensity.current
    val strengthPx = with(density) { strength.toPx() }
    val chromaticShiftPx = with(density) { chromaticShift.toPx() }
    val shader = remember { RuntimeShader(LiquidGlassRefractionShader) }
    val effect = remember(shader) {
        AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
    var layerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(layerSize, strengthPx, chromaticShiftPx) {
        if (layerSize.width > 0 && layerSize.height > 0) {
            shader.setFloatUniform("size", layerSize.width.toFloat(), layerSize.height.toFloat())
            shader.setFloatUniform("strength", strengthPx)
            shader.setFloatUniform("chromaticShift", chromaticShiftPx)
        }
    }

    this
        .onSizeChanged { layerSize = it }
        .graphicsLayer { renderEffect = effect }
}

private const val LiquidGlassRefractionShader = """
    uniform shader content;
    uniform float2 size;
    uniform float strength;
    uniform float chromaticShift;

    float roundedPillDistance(float2 point, float2 halfSize, float radius) {
        float2 q = abs(point) - (halfSize - float2(radius));
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
    }

    float2 pillNormal(float2 point, float2 halfSize, float radius) {
        float stepSize = 1.25;
        float left = roundedPillDistance(point - float2(stepSize, 0.0), halfSize, radius);
        float right = roundedPillDistance(point + float2(stepSize, 0.0), halfSize, radius);
        float up = roundedPillDistance(point - float2(0.0, stepSize), halfSize, radius);
        float down = roundedPillDistance(point + float2(0.0, stepSize), halfSize, radius);
        return normalize(float2(right - left, down - up));
    }

    half4 main(float2 coord) {
        float2 halfSize = size * 0.5;
        float2 centered = coord - halfSize;
        float radius = max(halfSize.y - 1.0, 1.0);
        float distance = roundedPillDistance(centered, halfSize - float2(1.0), radius);
        float insideDistance = max(-distance, 0.0);
        // Optical bending belongs to the raised glass rim. Keeping the central body nearly
        // undistorted preserves legibility and avoids the muddy "blurred plastic" appearance.
        float edgeBandWidth = max(halfSize.y * 0.60, 1.0);
        float edgeBand = 1.0 - smoothstep(0.0, edgeBandWidth, insideDistance);
        float2 normal = pillNormal(centered, halfSize - float2(1.0), radius);

        // Sampling bends inward at the rim, while a broad, continuous lens field gives the
        // background visible displacement without turning the glass into a blurry plastic strip.
        float displacement = strength * edgeBand * edgeBand;
        float2 refracted = coord - normal * displacement;
        float2 normalized = centered / max(halfSize, float2(1.0));
        float body = 1.0 - edgeBand;
        float waveX = sin(normalized.y * 2.4 + normalized.x * 4.8);
        float waveY = sin(normalized.x * 3.4 - normalized.y * 2.2);
        float lensRipple = sin(normalized.x * 5.6 + normalized.y * 1.7)
            * cos(normalized.y * 3.2 - normalized.x * 1.3);
        refracted += float2(
            waveX * 0.34 + lensRipple * 0.14,
            waveY * 0.25 - lensRipple * 0.09
        ) * strength * body;
        // A pill behaves more like a short cylindrical lens than a flat pane: vertical content
        // magnifies more strongly than horizontal content, and straight lines bow gently through
        // the thicker middle. This is what makes the backdrop visibly refract instead of merely
        // looking blurred.
        // The lens power must vary across the pill. A constant scale only enlarges the backdrop;
        // it does not make a straight rule visibly bow as it crosses the glass. The cylindrical
        // profiles below are strongest through the middle and ease continuously into the rim, so
        // horizontal and vertical lines both gather, enlarge and curve without a hard seam.
        float horizontalLensProfile = max(1.0 - normalized.y * normalized.y, 0.0) * body;
        float verticalLensProfile = max(1.0 - normalized.x * normalized.x, 0.0) * body;
        float2 centerMagnification = float2(
            (0.19 + lensRipple * 0.026) * horizontalLensProfile,
            (0.41 + lensRipple * 0.042) * verticalLensProfile
        );
        refracted = halfSize + (refracted - halfSize) * (1.0 - centerMagnification);
        float lensArch = verticalLensProfile
            * normalized.y * strength * 0.16;
        refracted.y -= lensArch;
        refracted = clamp(refracted, float2(0.5), size - float2(0.5));

        float chroma = chromaticShift * edgeBand;
        half4 centerColor = content.eval(refracted);
        half4 warmEdge = content.eval(clamp(refracted + normal * chroma, float2(0.5), size - float2(0.5)));
        half4 coolEdge = content.eval(clamp(refracted - normal * chroma, float2(0.5), size - float2(0.5)));
        return half4(warmEdge.r, centerColor.g, coolEdge.b, centerColor.a);
    }
"""
