package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseDeliveryContractTest {
    private val buildScript = File("build.gradle.kts").readText()
    private val projectRoot = File("..")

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

    @Test
    fun `github delivery always carries current screenshots and formal apk`() {
        val readme = projectRoot.resolve("README.md").readText()
        val publishScript = projectRoot.resolve("scripts/publish-github-release.sh").readText()
        val screenshotPaths = listOf(
            "docs/screenshots/home.png",
            "docs/screenshots/ledger.png",
            "docs/screenshots/reports.png",
            "docs/screenshots/settings.png",
        )

        screenshotPaths.forEach { relativePath ->
            assertTrue(projectRoot.resolve(relativePath).length() > 0L)
            assertTrue(readme.contains(relativePath))
            assertTrue(publishScript.contains(relativePath))
        }
        assertTrue(publishScript.contains("gh release upload"))
        assertTrue(publishScript.contains("gh release download"))
        assertTrue(publishScript.contains("Nanfengji-Android_v1.0.0_Release.apk"))
        assertFalse(publishScript.contains("SHA256SUMS.txt"))
        assertTrue(publishScript.contains("shasum -a 256"))
        assertTrue(publishScript.contains("git/refs/tags/\$tag"))
        assertTrue(publishScript.contains("--clobber"))
        assertTrue(publishScript.contains("SHA-256"))
        assertTrue(readme.contains("GitHub Releases"))
    }
}
