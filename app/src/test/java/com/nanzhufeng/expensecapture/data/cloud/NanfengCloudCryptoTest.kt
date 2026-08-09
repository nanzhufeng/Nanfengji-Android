package com.nanzhufeng.expensecapture.data.cloud

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengCloudCryptoTest {
    @Test
    fun `password and recovery code unwrap the same random vault key`() {
        val vaultKey = NanfengCloudCrypto.generateVaultKey()
        val password = "correct horse battery staple".toCharArray()
        val recovery = NanfengCloudCrypto.generateRecoveryCode()
        try {
            val passwordWrapped = NanfengCloudCrypto.wrapVaultKey(
                vaultKey,
                password,
                NanfengCloudCrypto.PasswordKdfIterations
            )
            val recoveryWrapped = NanfengCloudCrypto.wrapVaultKey(
                vaultKey,
                recovery,
                NanfengCloudCrypto.RecoveryKdfIterations
            )

            assertArrayEquals(vaultKey, NanfengCloudCrypto.unwrapVaultKey(passwordWrapped, password))
            assertArrayEquals(vaultKey, NanfengCloudCrypto.unwrapVaultKey(recoveryWrapped, recovery))
            assertNotEquals(passwordWrapped.ciphertext, recoveryWrapped.ciphertext)
            assertFalse(passwordWrapped.ciphertext.contains("correct"))
        } finally {
            vaultKey.fill(0)
            password.fill('\u0000')
            recovery.fill('\u0000')
        }
    }

    @Test
    fun `payload encryption is authenticated and app scoped`() {
        val vaultKey = NanfengCloudCrypto.generateVaultKey()
        val plaintext = "private ledger payload".encodeToByteArray()
        try {
            val encrypted = NanfengCloudCrypto.encryptPayload(
                plaintext,
                vaultKey,
                NANFENGJI_CLOUD_APP_ID,
                NANFENGJI_CLOUD_SCHEMA_VERSION
            )

            assertFalse(encrypted.ciphertext.contains("private"))
            assertTrue(encrypted.sha256.matches(Regex("[0-9a-f]{64}")))
            assertArrayEquals(
                plaintext,
                NanfengCloudCrypto.decryptPayload(
                    encrypted,
                    vaultKey,
                    NANFENGJI_CLOUD_APP_ID,
                    NANFENGJI_CLOUD_SCHEMA_VERSION
                )
            )

            val wrongApp = runCatching {
                NanfengCloudCrypto.decryptPayload(encrypted, vaultKey, "another.app", 1)
            }
            assertTrue(wrongApp.isFailure)
        } finally {
            vaultKey.fill(0)
            plaintext.fill(0)
        }
    }
}
