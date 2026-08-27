package com.nanzhufeng.expensecapture.data.screenshot

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 用户明确开启截图录入后，持续持有截图观察器。
 *
 * 这是 OPPO/ColorOS 上的主生命周期所有者；内容 URI Job 与健康 Job 只负责重启和漏信号兜底。
 * 使用 specialUse 而非 dataSync，避免 Android 15 对 dataSync 前台服务的累计时长限制。
 */
class ScreenshotCaptureForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val reconcileRequests = Channel<Unit>(Channel.CONFLATED)
    private var workerJob: Job? = null
    private var pulseJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        serviceScope.launch {
            try {
                // 冷进程可能正由当前截图拉起。先把执行机会让给真实媒体信号，
                // 空闲后再用独立 client 预热，不能让预热抢占当前截图。
                delay(PROMPT_RECOGNIZER_WARMUP_IDLE_DELAY_MILLIS)
                if (ImageTextRecognizer.warmPromptPreflightRecognizer()) {
                    Log.i(TAG, "截图提示中文识别器预热完成")
                } else {
                    Log.i(TAG, "真实截图正在预判，跳过本轮识别器预热")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "截图提示中文识别器预热失败，后续按快速提示规则静默降级", error)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as ExpenseCaptureApplication
        if (!app.screenshotAutoCaptureManager.enabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
        )
        ensureWorker()
        ensurePulse()
        app.screenshotAutoCaptureManager.startObserving(::requestReconcile)
        Log.i(TAG, "截图后台采集服务已启动")
        return START_STICKY
    }

    override fun onDestroy() {
        (application as? ExpenseCaptureApplication)?.screenshotAutoCaptureManager?.stopObserving()
        reconcileRequests.close()
        serviceScope.cancel()
        Log.i(TAG, "截图后台采集服务已停止")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureWorker() {
        if (workerJob?.isActive == true) return
        workerJob = serviceScope.launch {
            for (ignored in reconcileRequests) {
                if (!isActive) break
                runCatching {
                    (application as ExpenseCaptureApplication).screenshotAutoCaptureManager.reconcileNow()
                }.onFailure { error -> Log.e(TAG, "后台截图扫描失败", error) }
            }
        }
    }

    private fun ensurePulse() {
        if (pulseJob?.isActive == true) return
        pulseJob = serviceScope.launch {
            while (isActive) {
                delay(ScreenshotCaptureLatencyPolicy.FALLBACK_SCAN_INTERVAL_MILLIS)
                requestReconcile()
            }
        }
    }

    private fun requestReconcile() {
        reconcileRequests.trySend(Unit)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "截图自动收录", NotificationManager.IMPORTANCE_LOW).apply {
                description = "在后台识别已授权平台的新交易截图"
                setShowBadge(false)
            }
        )
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_tile_capture)
        .setContentTitle("南枫记截图录入正在运行")
        .setContentText("新交易截图会自动识别并提示确认")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                requireNotNull(packageManager.getLaunchIntentForPackage(packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    companion object {
        private const val CHANNEL_ID = "screenshot_auto_capture"
        private const val NOTIFICATION_ID = 3011
        private const val TAG = "NanfengScreenshot"
        internal const val PROMPT_RECOGNIZER_WARMUP_IDLE_DELAY_MILLIS = 5_000L

        fun startIfEnabled(context: Context) {
            val app = context.applicationContext as? ExpenseCaptureApplication ?: return
            if (!app.screenshotAutoCaptureManager.enabled) return
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ScreenshotCaptureForegroundService::class.java)
                )
            }.onFailure { error ->
                // Android/OEM 可能暂时限制后台 FGS 启动；Content URI Job 仍会处理当次截图，
                // 后续健康检查和解锁广播会继续自愈，不能让启动异常中断系统触发链。
                Log.w(TAG, "截图常驻监听暂时无法恢复，保留系统截图 Job 直接处理", error)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenshotCaptureForegroundService::class.java))
        }
    }
}
