package com.nanzhufeng.expensecapture.ui.common

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

enum class FileOperationStatus { RUNNING, SUCCESS, FAILURE, CANCELLED }

@Immutable
data class FileOperationUiState(
    val title: String,
    val message: String,
    val status: FileOperationStatus,
    val current: Int? = null,
    val total: Int? = null
) {
    val dismissible: Boolean get() = status != FileOperationStatus.RUNNING
    val fraction: Float? get() = if (current != null && total != null && total > 0) {
        current.toFloat().div(total).coerceIn(0f, 1f)
    } else {
        null
    }

    companion object {
        fun running(title: String, message: String, current: Int? = null, total: Int? = null) =
            FileOperationUiState(title, message, FileOperationStatus.RUNNING, current, total)

        fun success(title: String, message: String) =
            FileOperationUiState(title, message, FileOperationStatus.SUCCESS)

        fun failure(title: String, message: String) =
            FileOperationUiState(title, message, FileOperationStatus.FAILURE)

        fun cancelled(title: String, message: String) =
            FileOperationUiState(title, message, FileOperationStatus.CANCELLED)
    }
}

@Composable
fun FileOperationDialog(
    state: FileOperationUiState,
    onDismiss: () -> Unit
) {
    val latestDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    val latestState by androidx.compose.runtime.rememberUpdatedState(state)
    var nativeView by remember { androidx.compose.runtime.mutableStateOf<com.nanzhufeng.expensecapture.feedback.DynamicIslandView?>(null) }
    val close: () -> Unit = {
        if (state.dismissible) {
            nativeView?.exit(android.animation.ValueAnimator.areAnimatorsEnabled()) {
                if (latestState === state) latestDismiss()
            } ?: latestDismiss()
        }
    }
    val latestClose by androidx.compose.runtime.rememberUpdatedState(close)
    val haptics = rememberAppHapticFeedback()
    val kind = when (state.status) {
        FileOperationStatus.RUNNING -> com.nanzhufeng.expensecapture.feedback.IslandKind.PROCESSING
        FileOperationStatus.SUCCESS -> com.nanzhufeng.expensecapture.feedback.IslandKind.SUCCESS
        FileOperationStatus.FAILURE -> com.nanzhufeng.expensecapture.feedback.IslandKind.ERROR
        FileOperationStatus.CANCELLED -> com.nanzhufeng.expensecapture.feedback.IslandKind.INFO
    }
    val notice = com.nanzhufeng.expensecapture.feedback.IslandNotice(
        title = state.title,
        detail = state.message,
        kind = kind,
        progress = state.fraction,
        actions = if (state.dismissible) listOf(
            com.nanzhufeng.expensecapture.feedback.IslandAction("关闭") { latestClose() }
        ) else emptyList()
    )
    androidx.compose.runtime.LaunchedEffect(state.status) {
        when (state.status) {
            FileOperationStatus.SUCCESS -> haptics.perform(AppHapticEvent.SUCCESS)
            FileOperationStatus.FAILURE -> haptics.perform(AppHapticEvent.REJECT)
            else -> Unit
        }
    }
    androidx.compose.runtime.LaunchedEffect(state) {
        if (state.status == FileOperationStatus.SUCCESS || state.status == FileOperationStatus.CANCELLED) {
            kotlinx.coroutines.delay(3_200)
            latestClose()
        }
    }
    // Preserve the existing input gate while a file mutation runs. The visual feedback
    // is now the shared top island; no dimmed backdrop or centered status card remains.
    Dialog(
        onDismissRequest = { latestClose() },
        properties = DialogProperties(
            dismissOnBackPress = state.dismissible,
            dismissOnClickOutside = state.dismissible,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ModalWindowBlurBehindEffect(progress = 0f)
        val geometry = com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry.measure(androidx.compose.ui.platform.LocalContext.current)
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { window ->
                window.attributes = window.attributes.apply {
                    flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
                }
            }
        }
        Box(
            Modifier.fillMaxSize().padding(top = (geometry.statusBarHeight / geometry.density + 2f).dp),
            contentAlignment = Alignment.TopCenter
        ) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { context ->
                    com.nanzhufeng.expensecapture.feedback.DynamicIslandView(context).apply {
                        nativeView = this
                        render(notice, animate = false)
                        enter(firstAppearance = true, motion = android.animation.ValueAnimator.areAnimatorsEnabled())
                    }
                },
                update = { it.render(notice) },
                modifier = Modifier
            )
        }
    }
}

private val LocalModalBackdropProgressSink = staticCompositionLocalOf<(Float) -> Unit> { {} }
private val LocalModalBackdropProgress = staticCompositionLocalOf { 0f }
private const val MODAL_SCRIM_MAX_ALPHA = 0.38f

/**
 * Only page content is allowed to blur during a modal transition. Floating app chrome such as the
 * glass navigation and its create orb must stay outside this modifier, otherwise bright pixels at
 * clipped/anti-aliased edges spread beyond their geometry and become a visible white halo.
 */
@Composable
fun Modifier.modalBackdropContentLayer(): Modifier {
    val progress = LocalModalBackdropProgress.current
    return blur(radius = 1.dp * progress)
}

/**
 * Dialog 是独立窗口。Host 只负责共享进度与一张覆盖全部 App chrome 的中性遮罩；页面
 * 内容通过 [modalBackdropContentLayer] 单独模糊，悬浮导航不参与模糊，因此圆形边缘不会
 * 向外扩散。Dialog 自身仍在独立窗口保持清晰。
 */
@Composable
fun ModalBackdropHost(content: @Composable () -> Unit) {
    var backdropProgress by remember { mutableFloatStateOf(0f) }
    val progressSink = remember { { value: Float -> backdropProgress = value.coerceIn(0f, 1f) } }
    CompositionLocalProvider(
        LocalModalBackdropProgressSink provides progressSink,
        LocalModalBackdropProgress provides backdropProgress
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            ModalBackdropScrim(backdropProgress)
        }
    }
}

@Composable
private fun ModalBackdropScrim(progress: Float) {
    if (progress <= 0f) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = MODAL_SCRIM_MAX_ALPHA * progress))
    )
}

/** All in-app confirmation dialogs share the same backdrop owner and cannot re-enable platform dim. */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    containerColor: Color,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = containerColor,
        title = {
            ModalWindowBlurBehindEffect()
            title()
        },
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

/** Android 12+ 可使用系统背景模糊；压暗始终是中性灰黑，不跟随皮肤色相。 */
@Composable
fun ModalWindowBlurBehindEffect(
    progress: Float = 1f
) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window
    val sameWindowProgress = LocalModalBackdropProgressSink.current
    DisposableEffect(view, window) {
        window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
        window?.setDimAmount(0f)
        onDispose {
            sameWindowProgress(0f)
            window?.setDimAmount(0f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window?.setBackgroundBlurRadius(0)
            }
        }
    }
    SideEffect {
        sameWindowProgress(progress.coerceIn(0f, 1f))
        window?.setDimAmount(0f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window?.setBackgroundBlurRadius(0)
        }
    }
}

private val MODAL_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val MODAL_EXIT_EASING = CubicBezierEasing(0.40f, 0f, 1f, 1f)
private const val MODAL_EXIT_DURATION_MILLIS = 140
