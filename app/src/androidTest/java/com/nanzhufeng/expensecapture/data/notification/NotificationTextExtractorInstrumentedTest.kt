package com.nanzhufeng.expensecapture.data.notification

import android.app.Notification
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationTextExtractorInstrumentedTest {
    @Test
    fun extractsExpandedAndLineTextFromNotificationExtras() {
        val extras = Bundle().apply {
            putCharSequence(Notification.EXTRA_TITLE, "支付宝")
            putCharSequence(Notification.EXTRA_TEXT, "付款成功")
            putCharSequence(Notification.EXTRA_BIG_TEXT, "付款成功 ￥43.80\n商家：鸭喜香轻柠茶")
            putCharSequenceArray(
                Notification.EXTRA_TEXT_LINES,
                arrayOf(
                    "付款成功 ￥43.80",
                    "商家：鸭喜香轻柠茶"
                )
            )
        }

        val payload = NotificationTextExtractor.extract(extras)

        assertEquals("支付宝", payload.title)
        assertTrue(payload.text.contains("付款成功 ￥43.80"))
        assertTrue(payload.text.contains("商家：鸭喜香轻柠茶"))
    }
}
