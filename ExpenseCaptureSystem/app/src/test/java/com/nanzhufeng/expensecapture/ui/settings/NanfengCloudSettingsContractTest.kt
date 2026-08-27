package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengCloudSettingsContractTest {
    private val settings = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).readText()
    private val cloud = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/NanfengCloudSettingsScreen.kt"
    ).readText()

    @Test
    fun dataSettingsExposeOneSharedAccountAndSyncEntry() {
        assertTrue(settings.contains("SettingsPage.NANFENG_CLOUD"))
        assertTrue(settings.contains("title = \"Google 账号与同步\""))
        assertTrue(settings.contains("cloudSyncStateLabel(cloudSyncState)"))
    }

    @Test
    fun cloudScreenKeepsHonestAccountRecoveryAndConflictActions() {
        listOf(
            "登录",
            "注册",
            "立即同步",
            "退出账号",
            "切换 Google 账号",
            "管理您的 Google 账号",
            "保留本机并更新新账号",
            "用新账号云端数据覆盖本机",
            "恢复码",
            "合并到本机",
            "以本机数据覆盖云端"
        ).forEach { text -> assertTrue("云设置页缺少动作或状态：$text", cloud.contains(text)) }
        assertTrue(cloud.contains("CloudSyncState.Unconfigured"))
        assertTrue(cloud.contains("CloudSyncState.AwaitingEmailVerification"))
        assertTrue(cloud.contains("CloudSyncState.RecoveryCodeRequired"))
        assertTrue(cloud.contains("CloudSyncState.AccountEntryChoice"))
        assertTrue(cloud.contains("CloudSyncState.Conflict"))
        assertTrue(cloud.contains("CloudSyncState.Failure"))
    }

    @Test
    fun googleIsThePrimaryLoginAndEmailStaysAnExplicitFallback() {
        val signInCard = cloud.substringAfter("private fun SignInCard(")
            .substringBefore("private fun AwaitingEmailCard(")
        val googlePosition = signInCard.indexOf("使用 Google 账号登录")
        val emailPosition = signInCard.indexOf("其他登录方式（邮箱）")

        assertTrue("Google 登录必须是首要入口", googlePosition >= 0)
        assertTrue("邮箱入口必须保留为备用", emailPosition > googlePosition)
        assertTrue(signInCard.contains("if (emailFallbackVisible)"))
        assertTrue(signInCard.contains("Google 只验证账号身份"))
        assertTrue("不得让用户误以为使用 ChatGPT 账号", !signInCard.contains("ChatGPT"))
    }

    @Test
    fun phoneLoginSupportsPasswordOtpAndSafeIdentityBinding() {
        val signInCard = cloud.substringAfter("private fun SignInCard(")
            .substringBefore("private fun GoogleSignInButton(")

        assertTrue(signInCard.contains("手机号登录或注册"))
        assertTrue(signInCard.contains("手机号和密码登录"))
        assertTrue(signInCard.contains("短信验证码登录"))
        assertTrue(signInCard.contains("注册并发送验证码"))
        assertTrue(cloud.contains("绑定手机号"))
        assertTrue(cloud.contains("绑定 Google 账号"))
        assertTrue(cloud.contains("CloudSyncState.AwaitingPhoneVerification"))
        assertTrue(cloud.contains("CloudSyncState.AwaitingPhoneLinkVerification"))
        assertTrue(cloud.contains("本机账本不会因此被上传或覆盖"))
    }

    @Test
    fun copyingRecoveryCodeShowsAnExplicitConfirmation() {
        val recoveryCard = cloud.substringAfter("private fun RecoveryCodeCard(")
            .substringBefore("private fun RecoveryRequiredCard(")

        assertTrue(recoveryCard.contains("clipboard.setText(AnnotatedString(recoveryCode))"))
        assertTrue(recoveryCard.contains("copied = true"))
        assertTrue(recoveryCard.contains("已复制恢复码"))
        assertTrue(recoveryCard.contains("请粘贴到安全位置确认后再继续"))
    }

    @Test
    fun readyStateExplainsAutomaticSyncAndKeepsManualOverride() {
        val readyCard = cloud.substringAfter("private fun ReadyCard(")
            .substringBefore("private fun RemoteUpdateCard(")

        assertTrue(readyCard.contains("账本变化后约 30 秒自动同步"))
        assertTrue(readyCard.contains("每 12 小时再检查一次"))
        assertTrue(readyCard.contains("立即同步"))
        assertTrue(readyCard.contains("GoogleAccountHero"))
        assertTrue(readyCard.contains("切换 Google 账号"))
        assertTrue(readyCard.contains("南枫云同步"))
        assertTrue(!readyCard.contains("版本 \${state.remoteRevision}"))
    }

    @Test
    fun googleProfileUsesVerifiedIdentityAndOfficialBrandAsset() {
        assertTrue(cloud.contains("state.displayName"))
        assertTrue(cloud.contains("state.avatarUrl"))
        assertTrue(cloud.contains("GoogleAccountAvatar"))
        assertTrue(cloud.contains("R.drawable.google_g_logo"))
        assertTrue(
            File("src/main/res/drawable-nodpi/google_g_logo.png").isFile
        )
        assertTrue(cloud.contains("https://myaccount.google.com/"))
        assertTrue(cloud.contains("clearCredentialState()"))
    }

    @Test
    fun googleAvatarKeepsTheLastVerifiedImageWhenTheNetworkIsTemporarilyUnavailable() {
        assertTrue(cloud.contains("readCachedGoogleAvatar(context, it)"))
        assertTrue(cloud.contains("writeCachedGoogleAvatar(context, normalized, bytes)"))
        assertTrue(cloud.contains("google-account-avatars"))
        assertTrue(cloud.contains("GoogleAvatarFallbackTimeoutMillis = 8_000"))
    }

    @Test
    fun signOutKeepsLocalDataByDefaultAndClearingNeedsSeparateConfirmation() {
        assertTrue(cloud.contains("仅退出，保留本机数据"))
        assertTrue(cloud.contains("退出并清空本地数据"))
        assertTrue(cloud.contains("horizontalArrangement = Arrangement.spacedBy(8.dp)"))
        assertTrue(cloud.contains("containerColor = MaterialTheme.colorScheme.error"))
        assertTrue(cloud.contains("确认清空本地数据？"))
        assertTrue(cloud.contains("if (clearLocalData && coordinator.state.value == CloudSyncState.SignedOut)"))
        assertTrue(settings.contains("ledger = true"))
        assertTrue(settings.contains("subscriptions = true"))
    }
}
