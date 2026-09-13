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
        assertTrue(Regex("""versionCode\s*=\s*([0-9]+)""").find(buildScript)!!.groupValues[1].toInt() > 0)
        assertTrue(buildScript.contains("val deliveryVersion = android.defaultConfig.versionName"))
        assertTrue(buildScript.contains("verifyReleaseSigningIdentity"))
        assertTrue(buildScript.contains("拒绝使用 Android Debug 证书"))
        assertTrue(buildScript.contains("getByName(\"release\")"))
        assertTrue(buildScript.contains("isDebuggable = false"))
        assertTrue(buildScript.contains("signingConfig = signingConfigs.getByName(\"nanfengjiStable\")"))
    }

    @Test
    fun `delivery artifacts use the product name instead of gradle placeholders`() {
        assertTrue(buildScript.contains("_南枫记-Android_v\${deliveryVersion}_验收版.apk"))
        assertTrue(buildScript.contains("compatibilityUpdateCertificate != null"))
        assertTrue(buildScript.contains("兼容更新版"))
        assertTrue(buildScript.contains("正式版"))
        assertTrue(buildScript.contains("actual == compatibilityUpdateCertificate"))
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
        assertTrue(publishScript.contains("gh release create"))
        assertTrue(publishScript.contains("gh release download"))
        assertTrue(publishScript.contains("GODEBUG=http2client=0 gh release create"))
        assertTrue(publishScript.contains("GODEBUG=http2client=0 gh release download"))
        assertTrue(publishScript.contains("Nanfengji-Android_v\${version_name}_Release.apk"))
        assertTrue(publishScript.contains("GitHub 已存在正式 Release"))
        assertTrue(publishScript.contains("正式 Release 只能从已合并的 main 发布"))
        assertTrue(publishScript.contains("shasum -a 256"))
        assertFalse(publishScript.contains("force=true"))
        assertFalse(publishScript.contains("--clobber"))
        assertTrue(publishScript.contains("SHA-256"))
        assertTrue(readme.contains("GitHub Releases"))
    }

    @Test
    fun `github draft PR is prepared from clean main based source`() {
        val draftPrScript = projectRoot.resolve("scripts/prepare-github-draft-pr.sh").readText()

        assertTrue(draftPrScript.contains("worktree add --detach"))
        assertTrue(draftPrScript.contains("rsync -a --delete"))
        assertTrue(draftPrScript.contains("--exclude='verification/'"))
        assertTrue(draftPrScript.contains("--exclude='artifacts/'"))
        assertTrue(draftPrScript.contains("rev-parse --short HEAD"))
        assertTrue(draftPrScript.contains("source_revision"))
        assertTrue(draftPrScript.contains("-c http.version=HTTP/1.1 push --progress"))
        assertTrue(draftPrScript.contains("--draft"))
        assertTrue(draftPrScript.contains("HEAD:refs/heads/\$branch"))
    }
}
