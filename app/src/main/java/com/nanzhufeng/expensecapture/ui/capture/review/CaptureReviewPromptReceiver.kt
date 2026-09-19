package com.nanzhufeng.expensecapture.ui.capture.review

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication

/** Non-exported bridge from the legacy capture process to the service-owned island. */
class CaptureReviewPromptReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskKey = intent.getStringExtra(TASK_KEY)?.takeIf { it.isNotBlank() } ?: return
        (context.applicationContext as ExpenseCaptureApplication).captureReviewPromptPresenter.present(
            taskKey, intent.getStringExtra(ISSUE))
    }
    companion object {
        const val TASK_KEY = "review_task_key"
        const val ISSUE = "review_issue"
    }
}
