package com.nanzhufeng.expensecapture.ui.common

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import kotlinx.coroutines.launch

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
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    val motion = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = remember(state.dismissible, onDismiss) {
        {
            if (state.dismissible && !motion.isRunning) {
                scope.launch {
                    motion.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = MODAL_EXIT_DURATION_MILLIS, easing = MODAL_EXIT_EASING)
                    )
                    onDismiss()
                }
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        motion.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = MODAL_EASING)
        )
    }
    androidx.compose.runtime.LaunchedEffect(state.status) {
        when (state.status) {
            FileOperationStatus.SUCCESS -> haptics.perform(AppHapticEvent.SUCCESS)
            FileOperationStatus.FAILURE -> haptics.perform(AppHapticEvent.REJECT)
            FileOperationStatus.RUNNING,
            FileOperationStatus.CANCELLED -> Unit
        }
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(
            dismissOnBackPress = state.dismissible,
            dismissOnClickOutside = state.dismissible,
            usePlatformDefaultWidth = false
        )
    ) {
        ModalWindowBlurBehindEffect(progress = motion.value)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .graphicsLayer {
                    alpha = motion.value
                    val scale = 0.965f + (0.035f * motion.value)
                    scaleX = scale
                    scaleY = scale
                },
            shape = RoundedCornerShape(24.dp),
            color = colors.modalSurface,
            tonalElevation = 0.dp,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OperationStatusMark(state.status)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            state.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                if (state.status == FileOperationStatus.RUNNING) {
                    val fraction = state.fraction
                    if (fraction == null) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.primaryAccent,
                            trackColor = colors.outline.copy(alpha = 0.24f)
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.primaryAccent,
                            trackColor = colors.outline.copy(alpha = 0.24f)
                        )
                        Text(
                            "${state.current}/${state.total}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                } else {
                    Button(onClick = close, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.status == FileOperationStatus.SUCCESS) "完成" else "关闭")
                    }
                }
            }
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

@Composable
private fun OperationStatusMark(status: FileOperationStatus) {
    val colors = LocalAppSkinTokens.current
    val markColor = when (status) {
        FileOperationStatus.RUNNING -> colors.primaryAccent
        FileOperationStatus.SUCCESS -> colors.success
        FileOperationStatus.FAILURE -> colors.error
        FileOperationStatus.CANCELLED -> colors.textSecondary
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(markColor.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (status == FileOperationStatus.RUNNING) {
            CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp, color = markColor)
        } else {
            Box(Modifier.size(10.dp).background(markColor, CircleShape))
        }
    }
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
