package com.nanzhufeng.expensecapture.data.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ExpenseNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isSupportedNotificationSourcePackage(sbn.packageName)) return
        val payload = NotificationTextExtractor.extract(sbn.notification.extras)
        val appName = packageManager.getApplicationLabel(
            packageManager.getApplicationInfo(sbn.packageName, 0)
        ).toString()
        val capturePayload = NotificationCapturePayload(
            packageName = sbn.packageName,
            appName = appName,
            notificationKey = sbn.key,
            channelId = sbn.notification.channelId.orEmpty(),
            channelName = "",
            title = payload.title,
            text = payload.text,
            timestamp = sbn.postTime
        )
        val app = application as ExpenseCaptureApplication
        serviceScope.launch {
            app.notificationCaptureCoordinator.capture(capturePayload)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
