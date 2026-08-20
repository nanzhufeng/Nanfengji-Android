package com.nanzhufeng.expensecapture.domain.privacy

import com.nanzhufeng.expensecapture.data.privacy.TotpProvisioning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TotpTest {
    private val rfc6238Secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test
    fun `matches RFC 6238 HMAC-SHA1 vector`() {
        assertEquals("94287082", Totp.code(rfc6238Secret, 59_000L, digits = 8))
        assertEquals("287082", Totp.code(rfc6238Secret, 59_000L))
    }

    @Test
    fun `accepts one adjacent time step`() {
        val now = 1_111_111_111_000L
        assertTrue(Totp.verify(rfc6238Secret, Totp.code(rfc6238Secret, now - 30_000L), now))
        assertFalse(Totp.verify(rfc6238Secret, "000000", now))
    }

    @Test
    fun `provisioning uri declares a six digit TOTP account`() {
        val uri = TotpProvisioning(accountName = "南枫记 显示验证", secret = "JBSWY3DPEHPK3PXP").otpAuthUri()

        assertTrue(uri.startsWith("otpauth://totp/"))
        assertTrue(uri.contains("secret=JBSWY3DPEHPK3PXP"))
        assertTrue(uri.contains("digits=6"))
        assertTrue(uri.contains("period=30"))
    }
}
