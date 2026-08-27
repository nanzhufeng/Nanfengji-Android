package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengGoogleSignInContractTest {
    private val googleClient = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/AndroidGoogleSignInClient.kt"
    ).readText()
    private val gateway = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/SupabaseNanfengCloudGateway.kt"
    ).readText()
    private val credentialStore = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudCredentialStore.kt"
    ).readText()

    @Test
    fun nativeGoogleCredentialUsesNonceAndSupabaseServerValidation() {
        assertTrue(googleClient.contains("GetSignInWithGoogleOption"))
        assertTrue(googleClient.contains("setNonce(hashedNonce)"))
        assertTrue(googleClient.contains("GoogleIdTokenCredential.createFrom"))
        assertTrue(googleClient.contains("google.profilePictureUri"))
        assertTrue(googleClient.contains("google.displayName"))
        assertTrue(googleClient.contains("clearCredentialState(ClearCredentialStateRequest())"))
        assertTrue(gateway.contains("/auth/v1/token?grant_type=id_token"))
        assertTrue(gateway.contains("put(\"provider\", \"google\")"))
        assertTrue(gateway.contains("put(\"nonce\", nonce)"))
        assertTrue(gateway.contains("user_metadata"))
        assertTrue(gateway.contains("full_name"))
        assertTrue(gateway.contains("avatar_url"))
    }

    @Test
    fun googleProviderTokensNeverEnterPersistentCredentialState() {
        assertFalse(credentialStore.contains("idToken"))
        assertFalse(credentialStore.contains("providerToken"))
        assertFalse(credentialStore.contains("googleAccessToken"))
        assertTrue(credentialStore.contains("AndroidKeyStore"))
        assertTrue(credentialStore.contains("displayName"))
        assertTrue(credentialStore.contains("avatarUrl"))
    }
}
