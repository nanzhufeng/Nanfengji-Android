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
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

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
    private val context: Context,
    private val confirmAutoCommit: suspend (String) -> CaptureReviewActionResult = {
        CaptureReviewActionResult.SystemFailure("自动入账协调器未配置")
    }
) : CaptureReviewPromptSink {
    private val policy = CaptureReviewPromptPolicy()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val overlay = CaptureReviewPromptOverlay(context)
    private val inAppChannel = Channel<String>(Channel.BUFFERED)
    private val autoCommitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val autoCommitRunnables = mutableMapOf<String, Runnable>()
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

    override fun presentAutoCommit(taskKey: String, detail: String, delayMillis: Long) {
        if (!policy.markVisible(taskKey)) return
        Log.i(TAG, "自动入账预览已接收：task=$taskKey delay=${delayMillis}ms")
        val cancel = { cancelAutoCommit(taskKey) }
        when (CaptureReviewPromptPolicy.choose(appForeground, Settings.canDrawOverlays(context))) {
            // 不能在前台自动跳入“待核对”并取消倒计时；完整 AI 草稿应保持可见、可修改、
            // 未操作自动入账。只有用户主动点“修改”才打开编辑页。
            PromptSurface.IN_APP, PromptSurface.OVERLAY -> mainHandler.post {
                overlay.showAutoCommit(
                    detail = detail,
                    delayMillis = delayMillis,
                    onOpen = {
                        cancel()
                        openReview(taskKey)
                    },
                    onLater = {
                        cancel()
                        policy.release(taskKey)
                    }
                )
            }
            PromptSurface.NOTIFICATION -> showAutoCommitNotification(taskKey, detail)
        }
        scheduleAutoCommit(taskKey, delayMillis)
    }

    fun onInAppRequestHandled(taskKey: String) {
        policy.release(taskKey)
    }

    private fun openReview(taskKey: String) {
        cancelAutoCommit(taskKey)
        overlay.dismiss()
        policy.release(taskKey)
        context.startActivity(reviewIntent(taskKey))
    }

    private fun scheduleAutoCommit(taskKey: String, delayMillis: Long) {
        cancelAutoCommit(taskKey)
        Log.i(TAG, "自动入账已调度：task=$taskKey delay=${delayMillis}ms")
        val runnable = Runnable {
            synchronized(autoCommitRunnables) { autoCommitRunnables.remove(taskKey) }
            policy.release(taskKey)
            autoCommitScope.launch {
                Log.i(TAG, "自动入账开始确认：task=$taskKey")
                val result = confirmAutoCommit(taskKey)
                Log.i(TAG, "自动入账确认结束：task=$taskKey result=${result::class.simpleName}")
                mainHandler.post {
                    if (Settings.canDrawOverlays(context)) {
                        overlay.showStatus(result.autoCommitMessage())
                    }
                }
            }
        }
        synchronized(autoCommitRunnables) { autoCommitRunnables[taskKey] = runnable }
        mainHandler.postDelayed(runnable, delayMillis)
    }

    private fun cancelAutoCommit(taskKey: String) {
        val runnable = synchronized(autoCommitRunnables) { autoCommitRunnables.remove(taskKey) }
        if (runnable != null) mainHandler.removeCallbacks(runnable)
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

    private fun showAutoCommitNotification(taskKey: String, detail: String) {
        if (!canPostNotifications()) return
        createChannelIfNeeded()
        val pendingIntent = PendingIntent.getActivity(
            context, taskKey.hashCode(), reviewIntent(taskKey),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            NotificationManagerCompat.from(context).notify(
                taskKey.hashCode(),
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(com.nanzhufeng.expensecapture.R.drawable.ic_tile_capture)
                    .setContentTitle("南枫记：即将自动入账")
                    .setContentText(detail)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$detail\n点击可修改；未操作将自动入账"))
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .build()
            )
        } catch (_: SecurityException) {
            Log.w(TAG, "通知权限在自动入账提示期间发生变化，仍按既有倒计时处理")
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

private fun CaptureReviewActionResult.autoCommitMessage(): String = when (this) {
    is CaptureReviewActionResult.Imported -> "已自动入账"
    is CaptureReviewActionResult.Duplicate -> "该流水已存在，未重复入账"
    is CaptureReviewActionResult.NeedsFields -> "信息不完整，已保留待修改"
    CaptureReviewActionResult.RejectedByUser -> "已标记为不录入"
    is CaptureReviewActionResult.SystemFailure -> "自动入账失败，已保留待核对"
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

    fun showAutoCommit(detail: String, delayMillis: Long, onOpen: () -> Unit, onLater: () -> Unit) {
        dismiss()
        val seconds = (delayMillis / 1_000L).coerceAtLeast(1L)
        val countdown = TextView(context).apply {
            setTextColor(Color.rgb(220, 230, 245))
            textSize = 13f
            setPadding(0, 10, 0, 18)
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 28, 40, 28)
            background = GradientDrawable().apply {
                setColor(Color.rgb(36, 52, 75))
                cornerRadius = 36f
            }
            addView(TextView(context).apply {
                text = "即将自动入账"
                setTextColor(Color.WHITE)
                textSize = 17f
            })
            addView(countdown)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_HORIZONTAL
                val buttonWidth = context.dp(112)
                val gap = context.dp(6)
                addView(Button(context).apply {
                    text = "修改"
                    setOnClickListener { onOpen() }
                }, LinearLayout.LayoutParams(buttonWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = gap })
                addView(Button(context).apply {
                    text = "暂不入账"
                    setOnClickListener {
                        dismiss()
                        onLater()
                    }
                }, LinearLayout.LayoutParams(buttonWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = gap })
            })
        }
        add(card)
        fun update(remaining: Long) {
            countdown.text = "$detail\n${remaining.coerceAtLeast(0)} 秒后自动入账"
        }
        update(seconds)
        (1 until seconds).forEach { passed ->
            handler.postDelayed({ update(seconds - passed) }, passed * 1_000L)
        }
    }

    fun showStatus(message: String) {
        dismiss()
        val card = TextView(context).apply {
            text = message
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(40, 28, 40, 28)
            background = GradientDrawable().apply {
                setColor(Color.rgb(36, 52, 75))
                cornerRadius = 36f
            }
        }
        add(card)
        handler.postDelayed(::dismiss, 2_000L)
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
