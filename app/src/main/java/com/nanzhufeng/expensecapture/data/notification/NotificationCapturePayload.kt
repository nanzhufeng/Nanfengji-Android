package com.nanzhufeng.expensecapture.data.notification

data class NotificationCapturePayload(
    val packageName: String,
    val appName: String,
    val notificationKey: String,
    val channelId: String,
    val channelName: String,
    val title: String,
    val text: String,
    val timestamp: Long
)
