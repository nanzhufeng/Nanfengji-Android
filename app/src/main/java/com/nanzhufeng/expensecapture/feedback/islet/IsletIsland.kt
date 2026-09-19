// Modified from dylanneve1/islet ui/island/Island.kt, Apache-2.0.
// Source revision and modifications: assets/licenses/islet-NOTICE.txt.
package com.nanzhufeng.expensecapture.feedback.islet

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.feedback.*

/** Islet's animated black capsule, adapted to app-owned transaction feedback. */
@Composable
fun IsletIsland(notice: IslandNotice, geometry: CutoutGeometry, visible: Boolean, motion: Boolean, onCollapsed: () -> Unit = {}) {
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(notice.title, notice.detail, notice.kind, notice.compactOnly) { expanded = false }
    val density = LocalDensity.current
    val label = notice.compactLabel
    val labelStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val textWidth = rememberTextMeasurer().measure(label, labelStyle, maxLines = 1).size.width / density.density
    var expandedBodyHeight by remember(notice.title, notice.detail, notice.kind) { mutableFloatStateOf(0f) }
    val restingHeight = maxOf(geometry.heightDp() + 6f, 30f).dp
    val restingWidth = (if (geometry.detected) maxOf(geometry.widthDp(), geometry.heightDp()) else 12f).dp
    val compactAction = !notice.hasDetails && notice.actions.isNotEmpty()
    val compactWidth = IslandLayoutPolicy.compactWidthDp(
        textWidth, if (geometry.detected) geometry.widthDp() else 0f,
        geometry.displayWidth / geometry.density
    ).dp
    val compactHeight = maxOf(IslandLayoutPolicy.compactHeightDp, 18f * density.fontScale + 12f).dp
    // Detailed content is available only after an explicit tap; transient feedback stays one line.
    val available = geometry.displayWidth / geometry.density
    val expandedWidth = minOf(available - 32f, 280f).dp
    val targetWidth = if (!visible) restingWidth else if (expanded) expandedWidth else compactWidth
    val targetHeight = if (!visible) restingWidth else if (expanded) {
        maxOf(compactHeight.value, expandedBodyHeight).dp
    } else compactHeight
    val spatial = if (motion) spring<Dp>(dampingRatio = .66f, stiffness = 480f) else snap()
    val width by animateDpAsState(targetWidth, spatial, label = "isletWidth",
        finishedListener = { if (!visible) onCollapsed() })
    val height by animateDpAsState(targetHeight, spatial, label = "isletHeight")
    val corner by animateDpAsState(if (expanded && visible) 30.dp else if (visible) compactHeight / 2f else restingWidth / 2f, spatial, label = "isletCorner")
    val contentOpacity by animateFloatAsState(if (visible) 1f else 0f,
        if (!motion) snap() else if (visible) tween(140, delayMillis = 100) else tween(70), label = "isletContentVisibility")
    val accent = when (notice.kind) {
        IslandKind.SUCCESS -> Color(0xFFFFD08A)
        IslandKind.ERROR -> Color(0xFFFFAAA8)
        IslandKind.REVIEW -> Color(0xFFFFD08A)
        IslandKind.DUPLICATE -> Color(0xFFB5CBF6)
        else -> Color(0xFFCBD5E1)
    }
    val actionInteraction = remember { MutableInteractionSource() }
    val actionPressed by actionInteraction.collectIsPressedAsState()
    val shape = RoundedCornerShape(corner)
    Box(
        // Keep the native window width stable so WindowManager relayout cannot move
        // the animation's center. The extra 24dp contains the spring overshoot.
        Modifier.width(maxOf(compactWidth, if (expanded) expandedWidth else compactWidth) + 24.dp)
            .defaultMinSize(minHeight = IslandLayoutPolicy.interactiveHeightDp.dp)
            .padding(2.dp)
            .clickable(interactionSource = actionInteraction, indication = null, enabled = compactAction || notice.hasDetails, onClickLabel = notice.actions.firstOrNull()?.label) {
                if (compactAction) notice.actions.firstOrNull()?.invoke?.invoke() else if (notice.hasDetails) expanded = !expanded
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(width, height).graphicsLayer { alpha = if (actionPressed) .82f else 1f }.clip(shape).background(Color.Black)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = notice.title },
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                modifier = Modifier.graphicsLayer { alpha = contentOpacity },
                targetState = expanded && visible,
                transitionSpec = {
                    (fadeIn(tween(if (motion) 180 else 0)) + scaleIn(tween(if (motion) 280 else 0), initialScale = .88f))
                        .togetherWith(fadeOut(tween(if (motion) 100 else 0)) + scaleOut(tween(if (motion) 160 else 0), targetScale = .92f))
                        .using(SizeTransform(clip = false))
                }, label = "isletContent"
            ) { isExpanded ->
                if (isExpanded) {
                    Column(Modifier.width(expandedWidth).wrapContentHeight(unbounded = true)
                        .heightIn(max = 280.dp).onSizeChanged { expandedBodyHeight = it.height / density.density }
                        .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                        // The physical camera occupies this band. Never draw text over it.
                        Spacer(Modifier.height(if (geometry.detected) restingHeight + 4.dp else 12.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            NoticeIcon(notice, accent, motion, 20.dp)
                            Text(notice.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        }
                        Spacer(Modifier.height(8.dp))
                        notice.detail?.takeIf { it.isNotBlank() }?.let {
                            Text(it, color = Color(0xFFB9BDC5), fontSize = 12.sp, lineHeight = 17.sp)
                        }
                        if (notice.progress != null && notice.kind == IslandKind.PROCESSING) {
                            LinearProgressIndicator(progress = { notice.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(3.dp), color = accent, trackColor = Color(0xFF292C32))
                        }
                        if (notice.actions.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                notice.actions.take(2).forEachIndexed { index, action ->
                                    TextButton(onClick = action.invoke, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.textButtonColors(containerColor = if (index == 0) accent.copy(alpha = .17f) else Color(0xFF202226), contentColor = if (index == 0) accent else Color.White),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) { Text(action.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                } else {
                    Row(
                        Modifier.size(compactWidth, compactHeight).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (geometry.detected) 0.dp else 8.dp, Alignment.CenterHorizontally)
                    ) {
                        if (geometry.detected) {
                            // Keep only the physical camera plus 4dp on each side clear.
                            // Content hugs this gap instead of centering in two loose half-width slots.
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                NoticeIcon(notice, accent, motion, 16.dp)
                            }
                            Spacer(Modifier.width((geometry.widthDp() + 8f).dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                Text(label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            NoticeIcon(notice, accent, motion, 16.dp)
                            Text(label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeIcon(notice: IslandNotice, accent: Color, motion: Boolean, size: Dp) {
    if (notice.kind == IslandKind.PROCESSING && motion && ValueAnimator.areAnimatorsEnabled()) {
        CircularProgressIndicator(Modifier.size(size), color = accent, strokeWidth = 1.8.dp)
    } else {
        Icon(painterResource(when(notice.kind) {
            IslandKind.SUCCESS -> R.drawable.ic_island_check
            IslandKind.ERROR -> R.drawable.ic_island_error
            IslandKind.REVIEW -> R.drawable.ic_island_review
            IslandKind.DUPLICATE -> R.drawable.ic_island_duplicate
            else -> R.drawable.ic_island_info
        }), contentDescription = null, tint = accent, modifier = Modifier.size(size))
    }
}
