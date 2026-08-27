package com.nanzhufeng.expensecapture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateLedgerTotpPromptContractTest {
    private val activitySource = File("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt").readText()
    private val settingsSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).readText()

    @Test
    fun `configured authenticator retains the two choice access entry`() {
        assertTrue(activitySource.contains("setItems(arrayOf(\"系统验证\", \"Google Authenticator\"))"))
        assertTrue(activitySource.contains("hint = \"请输入6位动态码\"\n            gravity = Gravity.CENTER"))
        assertFalse(activitySource.contains(".setMessage(\"请输入 6 位动态码\")"))
        val openAction = settingsSource.substringAfter("key = \"private-ledger-open\"")
            .substringBefore("mode = GoogleAuthenticatorDialogMode.SETUP")
        assertTrue(openAction.contains("if (authenticatorConfigured)"))
        assertTrue(openAction.contains("onRequestAccess()"))
        assertTrue(openAction.contains("authenticatorSetupVisible = true"))
        assertTrue(settingsSource.contains("mode = GoogleAuthenticatorDialogMode.SETUP"))
        assertFalse(settingsSource.contains("key = \"private-ledger-totp-verification\""))
    }
}
