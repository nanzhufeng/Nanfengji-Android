package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengPhoneAuthContractTest {
    private val gateway = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/SupabaseNanfengCloudGateway.kt"
    ).readText()
    private val models = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudModels.kt"
    ).readText()
    private val appBuild = File("build.gradle.kts").readText()
    private val coordinator = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinator.kt"
    ).readText()

    @Test
    fun phoneAuthUsesSupabaseAuthAndNeverCreatesAParallelCloudIdentity() {
        assertTrue(models.contains("PHONE_PASSWORD"))
        assertTrue(models.contains("PHONE_OTP"))
        assertTrue(gateway.contains("/auth/v1/signup"))
        assertTrue(gateway.contains("/auth/v1/otp"))
        assertTrue(gateway.contains("put(\"should_create_user\", false)"))
        assertTrue(gateway.contains("put(\"type\", \"sms\")"))
        assertTrue(gateway.contains("put(\"type\", \"phone_change\")"))
        assertTrue(gateway.contains("put(\"link_identity\", true)"))
        assertTrue(gateway.contains("normalizePhone"))
        assertFalse(gateway.contains("service_role"))
    }

    @Test
    fun phoneEntryRemainsOffUntilARealSmsProviderIsExplicitlyConfigured() {
        assertTrue(appBuild.contains("nanfeng.cloud.phoneAuthEnabled"))
        assertTrue(appBuild.contains("NANFENG_CLOUD_PHONE_AUTH_ENABLED"))
        assertTrue(coordinator.contains("requirePhoneAuthEnabled"))
        assertTrue(coordinator.contains("手机号登录暂未开通"))
    }
}
