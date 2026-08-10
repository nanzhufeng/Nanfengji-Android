package com.nanzhufeng.expensecapture.ui.capture.review

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nanzhufeng.expensecapture.MainActivity
import com.nanzhufeng.expensecapture.data.screenshot.CaptureReviewPromptSink
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

internal enum class PromptSurface { IN_APP, OVERLAY, NOTIFICATION }

/** 仅负责提示渠道和可见提示的去重；复核内容仍以 Room 中的任务为准。 */
internal class CaptureReviewPromptPolicy(
    private val maxVisibleKeys: Int = 8
) {
    private val visibleKeys = LinkedHashSet<String>()

    fun markVisible(taskKey: String): Boolean = synchronized(visibleKeys) {
        if (!visibleKeys.add(taskKey)) return false
        while (visibleKeys.size > maxVisibleKeys) visibleKeys.remove(visibleKeys.first())
        true
    }

    fun release(taskKey: String) {
        synchronized(visibleKeys) { visibleKeys.remove(taskKey) }
    }

    companion object {
        fun choose(isForeground: Boolean, canDrawOverlay: Boolean): PromptSurface = when {
            isForeground -> PromptSurface.IN_APP
            canDrawOverlay -> PromptSurface.OVERLAY
            else -> PromptSurface.NOTIFICATION
        }
    }
}

class CaptureReviewPromptPresenter(
    private val context: Context
) : CaptureReviewPromptSink {
    private val policy = CaptureReviewPromptPolicy()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val overlay = CaptureReviewPromptOverlay(context)
    private val inAppChannel = Channel<String>(Channel.BUFFERED)
    @Volatile
    private var appForeground = false

    val inAppRequests: Flow<String> = inAppChannel.receiveAsFlow()

    /** 由唯一的主 Activity 转交前后台状态，避免提示器自行推测运行态。 */
    fun setAppForeground(foreground: Boolean) {
        appForeground = foreground
    }

    /** 最终需要人工复核时调用；重复信号不会重复打断用户。 */
    override fun present(taskKey: String, issue: String?) {
        if (!policy.markVisible(taskKey)) return
        when (CaptureReviewPromptPolicy.choose(appForeground, Settings.canDrawOverlays(context))) {
            PromptSurface.IN_APP -> inAppChannel.trySend(taskKey)
            PromptSurface.OVERLAY -> mainHandler.post {
                overlay.show(
                    issue = issue,
                    onOpen = { openReview(taskKey) },
                    onLater = { policy.release(taskKey) }
                )
            }
            PromptSurface.NOTIFICATION -> showNotification(taskKey)
        }
    }

    fun onInAppRequestHandled(taskKey: String) {
        policy.release(taskKey)
    }

    private fun openReview(taskKey: String) {
        overlay.dismiss()
        policy.release(taskKey)
        context.startActivity(reviewIntent(taskKey))
    }

    private fun showNotification(taskKey: String) {
        if (!canPostNotifications()) {
            policy.release(taskKey)
            return
        }
        createChannelIfNeeded()
        val pendingIntent = PendingIntent.getActivity(
            context,
            taskKey.hashCode(),
            reviewIntent(taskKey),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            NotificationManagerCompat.from(context).notify(
                taskKey.hashCode(),
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(com.nanzhufeng.expensecapture.R.drawable.ic_tile_capture)
                    .setContentTitle("南枫记：有一笔消费需要确认")
                    .setContentText("打开后可补充信息、确认录入或选择不录入")
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .build()
            )
        } catch (_: SecurityException) {
            policy.release(taskKey)
            Log.w(TAG, "通知权限在提示期间发生变化，复核任务仍保留在 App 内")
        }
    }

    private fun reviewIntent(taskKey: String) = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_CAPTURE_REVIEW_TASK_KEY, taskKey)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "消费待核对", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private companion object {
        const val CHANNEL_ID = "capture_review"
        const val TAG = "CaptureReviewPrompt"
    }
}

private class CaptureReviewPromptOverlay(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: View? = null

    fun show(issue: String?, onOpen: () -> Unit, onLater: () -> Unit) {
        dismiss()
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 28, 40, 28)
            background = GradientDrawable().apply {
                setColor(Color.rgb(36, 52, 75))
                cornerRadius = 36f
            }
            addView(TextView(context).apply {
                text = "这笔消费需要确认"
                setTextColor(Color.WHITE)
                textSize = 17f
            })
            addView(TextView(context).apply {
                text = issue?.takeIf(String::isNotBlank) ?: "已保留证据，不会自动入账"
                setTextColor(Color.rgb(220, 230, 245))
                textSize = 13f
                setPadding(0, 10, 0, 18)
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_HORIZONTAL
                val buttonWidth = context.dp(112)
                val gap = context.dp(6)
                addView(
                    Button(context).apply {
                        text = "打开核对"
                        setOnClickListener { onOpen() }
                    },
                    LinearLayout.LayoutParams(buttonWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = gap
                    }
                )
                addView(
                    Button(context).apply {
                        text = "稍后"
                        setOnClickListener {
                            dismiss()
                            onLater()
                        }
                    },
                    LinearLayout.LayoutParams(buttonWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = gap
                    }
                )
            })
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 200
        }
        runCatching { windowManager.addView(card, params) }.onSuccess { view = card }
    }

    private fun add(card: View) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 200
        }
        runCatching { windowManager.addView(card, params) }.onSuccess { view = card }
    }

    fun dismiss() {
        handler.removeCallbacksAndMessages(null)
        view?.let { runCatching { windowManager.removeViewImmediate(it) } }
        view = null
    }
}

private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
