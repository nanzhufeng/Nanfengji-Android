package com.nanzhufeng.expensecapture.ui.common

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * App 只表达反馈语义，具体马达波形交给 Android 与设备厂商映射。
 * performHapticFeedback 默认尊重系统“触摸反馈”开关，不需要 VIBRATE 权限。
 */
enum class AppHapticEvent {
    KEY_PRESS,
    SELECTION,
    SNAP,
    CONFIRM,
    SUCCESS,
    REJECT
}

object AppHapticPolicy {
    fun feedbackConstant(event: AppHapticEvent, sdkInt: Int): Int = when (event) {
        AppHapticEvent.KEY_PRESS -> HapticFeedbackConstants.VIRTUAL_KEY
        AppHapticEvent.SELECTION -> HapticFeedbackConstants.CONTEXT_CLICK
        AppHapticEvent.SNAP -> HapticFeedbackConstants.CLOCK_TICK
        AppHapticEvent.CONFIRM,
        AppHapticEvent.SUCCESS -> if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        AppHapticEvent.REJECT -> if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
    }
}

@Stable
class AppHapticFeedback internal constructor(
    private val sdkInt: Int,
    private val performFeedback: (Int) -> Boolean
) {
    fun perform(event: AppHapticEvent): Boolean =
        performFeedback(AppHapticPolicy.feedbackConstant(event, sdkInt))
}

@Composable
fun rememberAppHapticFeedback(): AppHapticFeedback {
    val view = LocalView.current
    return remember(view) {
        AppHapticFeedback(
            sdkInt = Build.VERSION.SDK_INT,
            performFeedback = view::performHapticFeedback
        )
    }
}
