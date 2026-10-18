package com.nanzhufeng.expensecapture.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** One viewport and one motion owner for both navigation clicks and unclaimed horizontal swipes. */
@Composable
internal fun RootPageHost(
    selectedTab: MainTab,
    swipeEnabled: Boolean,
    onSwipe: (Int) -> Unit,
    onSettled: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (MainTab) -> Unit
) {
    val transition = updateTransition(selectedTab, label = "root-pages")
    val moving = transition.currentState != transition.targetState || transition.isRunning
    val latestSettled by rememberUpdatedState(onSettled)
    val latestTab by rememberUpdatedState(selectedTab)
    val latestSwipe by rememberUpdatedState(onSwipe)
    val minimumSwipe = with(LocalDensity.current) { 56.dp.toPx() }
    val edgeInset = with(LocalDensity.current) { 24.dp.toPx() }
    LaunchedEffect(moving, selectedTab) {
        if (!moving) latestSettled(selectedTab)
    }
    DisposableEffect(Unit) {
        onDispose { latestSettled(latestTab) }
    }
    Box(modifier.fillMaxSize().clipToBounds().pointerInput(swipeEnabled, minimumSwipe, edgeInset) {
        if (!swipeEnabled) return@pointerInput
        var displacement = 0f
        var allowedStart = false
        // Child handlers (bill actions, calendar, charts) see and consume a drag first.
        // A vertical scroll or a consumed child drag cancels this parent detector.
        detectHorizontalDragGestures(
            onDragStart = { point ->
                displacement = 0f
                allowedStart = point.x >= edgeInset && point.x <= size.width - edgeInset
            },
            onHorizontalDrag = { _, amount -> displacement += amount },
            onDragCancel = { displacement = 0f },
            onDragEnd = {
                val threshold = max(minimumSwipe, size.width * 0.18f)
                if (allowedStart) {
                    if (displacement <= -threshold) latestSwipe(1)
                    else if (displacement >= threshold) latestSwipe(-1)
                }
                displacement = 0f
            }
        )
    }) {
        transition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            contentKey = { it },
            transitionSpec = {
                val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it * direction } togetherWith
                    slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it * direction })
                    .using(SizeTransform(clip = true) { _, _ -> snap() })
            }
        ) { tab ->
            Box(Modifier.fillMaxSize()) { content(tab) }
        }
    }
}
