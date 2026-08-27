package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthenticatorSetupDialogContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).readText()

    @Test
    fun `six digit authenticator input is centered`() {
        val codeInput = source.substringAfter("value = totpCode,").substringBefore("confirmButton =")

        assertTrue(codeInput.contains("textAlign = TextAlign.Center"))
        assertTrue(codeInput.contains("placeholder = {"))
        assertTrue(codeInput.contains("singleLine = true"))
        assertTrue(codeInput.contains("modifier = Modifier.fillMaxWidth()"))
    }
}
