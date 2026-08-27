package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.repository.toExternalProductSemantic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerLearningPrivacyContractTest {
    @Test
    fun `external learning product semantic excludes contact and address lines`() {
        val sanitized = """
            商品：手撕牛肉
            收货人：张三
            收货地址：上海市浦东新区示例路 88 号 2 栋
            联系人：李四 13800138000
            邮箱：name@example.com
        """.trimIndent().toExternalProductSemantic()

        assertTrue(sanitized.contains("手撕牛肉"))
        assertFalse(sanitized.contains("张三"))
        assertFalse(sanitized.contains("李四"))
        assertFalse(sanitized.contains("上海"))
        assertFalse(sanitized.contains("example"))
    }

    @Test
    fun `model endpoint must use HTTPS`() {
        assertTrue(isSecureAiEndpoint("https://api.example.com/v1/chat/completions"))
        assertFalse(isSecureAiEndpoint("http://api.example.com/v1/chat/completions"))
        assertFalse(isSecureAiEndpoint("not a url"))
    }
}
