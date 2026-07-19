package com.nanzhufeng.expensecapture.data.notification

import android.app.Notification
import android.os.Bundle

data class NotificationPayload(
    val title: String,
    val text: String
)

object NotificationTextExtractor {
    fun extract(extras: Bundle): NotificationPayload {
        val title = extras.charSequence(Notification.EXTRA_TITLE)
            ?: extras.charSequence(Notification.EXTRA_TITLE_BIG)
            ?: ""
        val bodyParts = buildList {
            add(extras.charSequence(Notification.EXTRA_TEXT))
            add(extras.charSequence(Notification.EXTRA_BIG_TEXT))
            add(extras.charSequence(Notification.EXTRA_SUB_TEXT))
            add(extras.charSequence(Notification.EXTRA_SUMMARY_TEXT))
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.forEach { add(it?.toString()) }
        }
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
            .distinct()

        return NotificationPayload(
            title = title.trim(),
            text = bodyParts.joinToString("\n")
        )
    }

    private fun Bundle.charSequence(key: String): String? =
        getCharSequence(key)?.toString()
}
