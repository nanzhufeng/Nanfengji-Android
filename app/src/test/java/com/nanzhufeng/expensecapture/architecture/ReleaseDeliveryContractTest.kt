package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseDeliveryContractTest {
    private val buildScript = File("build.gradle.kts").readText()

    @Test
    fun `formal package is non-debuggable and uses the stable identity`() {
        assertTrue(buildScript.contains("versionCode = 2"))
        assertTrue(buildScript.contains("versionName = \"1.0.0\""))
        assertTrue(buildScript.contains("getByName(\"release\")"))
        assertTrue(buildScript.contains("isDebuggable = false"))
        assertTrue(buildScript.contains("signingConfig = signingConfigs.getByName(\"nanfengjiStable\")"))
    }

    @Test
    fun `delivery artifacts use the product name instead of gradle placeholders`() {
        assertTrue(buildScript.contains("_南枫记-Android_v1.0.0_验收版.apk"))
        assertTrue(buildScript.contains("_南枫记-Android_v1.0.0_正式版.apk"))
        assertFalse(buildScript.contains("南枫记-v0.1.0-debug.apk"))
    }
}
