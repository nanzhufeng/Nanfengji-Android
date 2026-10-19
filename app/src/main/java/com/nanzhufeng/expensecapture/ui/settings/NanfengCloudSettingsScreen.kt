package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.ui.common.appFormFieldColors

import androidx.compose.foundation.layout.statusBarsPadding

import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import com.nanzhufeng.expensecapture.ui.common.BackIconButton
import android.graphics.BitmapFactory
import android.util.Log
import android.content.Context
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.nanzhufeng.expensecapture.ui.common.AppSecondaryButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.data.cloud.CloudAccountEntryMode
import com.nanzhufeng.expensecapture.data.cloud.CloudRemotePreview
import com.nanzhufeng.expensecapture.data.cloud.CloudAuthMethod
import com.nanzhufeng.expensecapture.data.cloud.CloudSyncState
import com.nanzhufeng.expensecapture.data.cloud.GoogleSignInLaunchResult
import com.nanzhufeng.expensecapture.data.cloud.NanfengCloudSyncCoordinator
import com.nanzhufeng.expensecapture.data.cloud.NanfengGoogleSignInClient
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun NanfengCloudSettingsScreen(
    coordinator: NanfengCloudSyncCoordinator,
    googleSignInClient: NanfengGoogleSignInClient,
    onClearLocalData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by coordinator.state.collectAsState()
    val phoneAuthEnabled = coordinator.phoneAuthEnabled
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var registerMode by rememberSaveable { mutableStateOf(false) }
    var emailFallbackVisible by rememberSaveable { mutableStateOf(false) }
    var phone by rememberSaveable { mutableStateOf("") }
    var phonePassword by rememberSaveable { mutableStateOf("") }
    var phoneRegisterMode by rememberSaveable { mutableStateOf(true) }
    var phoneOtpMode by rememberSaveable { mutableStateOf(false) }
    var phoneFallbackVisible by rememberSaveable { mutableStateOf(false) }
    var smsCode by rememberSaveable { mutableStateOf("") }
    var bindPhoneDialogVisible by rememberSaveable { mutableStateOf(false) }
    var bindPhonePassword by rememberSaveable { mutableStateOf("") }
    var googleLinkMode by rememberSaveable { mutableStateOf(false) }
    var googleSignInMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var googlePickerBusy by rememberSaveable { mutableStateOf(false) }
    var recoveryCode by rememberSaveable { mutableStateOf("") }
    var recoveryPassword by rememberSaveable { mutableStateOf("") }
    var confirmReplace by rememberSaveable { mutableStateOf(false) }
    var confirmOverwriteCloud by rememberSaveable { mutableStateOf(false) }
    var confirmSwitchGoogleAccount by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmSignOutAndClear by rememberSaveable { mutableStateOf(false) }

    fun launchGooglePicker(resetCredentialSelection: Boolean) {
        if (googlePickerBusy) return
        googleSignInMessage = null
        googlePickerBusy = true
        scope.launch {
            try {
                if (resetCredentialSelection) googleSignInClient.clearCredentialState()
                when (val result = googleSignInClient.signIn(context)) {
                    GoogleSignInLaunchResult.Cancelled -> Unit
                    is GoogleSignInLaunchResult.Failure -> googleSignInMessage = result.message
                    is GoogleSignInLaunchResult.Success -> if (googleLinkMode) {
                        coordinator.linkGoogleIdentity(
                            result.token.idToken,
                            result.token.rawNonce,
                            result.token.displayName,
                            result.token.avatarUrl
                        )
                    } else {
                        coordinator.signInWithGoogle(
                            result.token.idToken,
                            result.token.rawNonce,
                            result.token.displayName,
                            result.token.avatarUrl
                        )
                    }
                }
            } finally {
                googlePickerBusy = false
                googleLinkMode = false
            }
        }
    }

    fun performSignOut(clearLocalData: Boolean) {
        scope.launch {
            try {
                coordinator.signOut()
            } finally {
                googleSignInClient.clearCredentialState()
            }
            if (clearLocalData && coordinator.state.value == CloudSyncState.SignedOut) {
                onClearLocalData()
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SecondaryPageHeader(title = "南枫账号", onBack = onBack)

        }

        when (val current = state) {
            CloudSyncState.Unconfigured -> item { UnconfiguredCard() }
            CloudSyncState.SignedOut -> item {
                SignInCard(
                    googleConfigured = googleSignInClient.configured,
                    googlePickerBusy = googlePickerBusy,
                    googleSignInMessage = googleSignInMessage,
                    emailFallbackVisible = emailFallbackVisible,
                    phoneAuthEnabled = phoneAuthEnabled,
                    phoneFallbackVisible = phoneFallbackVisible,
                    email = email,
                    password = password,
                    registerMode = registerMode,
                    phone = phone,
                    phonePassword = phonePassword,
                    phoneRegisterMode = phoneRegisterMode,
                    phoneOtpMode = phoneOtpMode,
                    onEmailChange = { email = it },
                    onPasswordChange = { password = it },
                    onToggleMode = { registerMode = !registerMode },
                    onToggleEmailFallback = { emailFallbackVisible = !emailFallbackVisible },
                    onTogglePhoneFallback = { phoneFallbackVisible = !phoneFallbackVisible },
                    onPhoneChange = { phone = it },
                    onPhonePasswordChange = { phonePassword = it },
                    onTogglePhoneRegisterMode = { phoneRegisterMode = !phoneRegisterMode },
                    onTogglePhoneOtpMode = { phoneOtpMode = !phoneOtpMode },
                    onGoogleSignIn = { launchGooglePicker(resetCredentialSelection = false) },
                    onSubmit = {
                        val secret = password.toCharArray()
                        password = ""
                        scope.launch {
                            try {
                                if (registerMode) coordinator.signUp(email, secret)
                                else coordinator.signIn(email, secret)
                            } finally {
                                secret.fill('\u0000')
                            }
                        }
                    },
                    onPhoneSubmit = {
                        val secret = phonePassword.toCharArray()
                        phonePassword = ""
                        scope.launch {
                            try {
                                when {
                                    phoneOtpMode -> coordinator.requestPhoneOtp(phone)
                                    phoneRegisterMode -> coordinator.signUpWithPhone(phone, secret)
                                    else -> coordinator.signInWithPhonePassword(phone, secret)
                                }
                            } finally {
                                secret.fill('\u0000')
                            }
                        }
                    }
                )
            }
            is CloudSyncState.AwaitingEmailVerification -> item {
                AwaitingEmailCard(current.email) {
                    email = current.email
                    registerMode = false
                    coordinator.returnToAccountState()
                }
            }
            is CloudSyncState.AwaitingPhoneVerification -> item {
                PhoneVerificationCard(
                    phone = current.phone,
                    isRegistration = current.isRegistration,
                    errorMessage = current.errorMessage,
                    code = smsCode,
                    onCodeChange = { smsCode = it.filter(Char::isDigit).take(10) },
                    onVerify = {
                        val code = smsCode.toCharArray()
                        smsCode = ""
                        scope.launch {
                            try {
                                coordinator.verifyPhoneEntry(current.phone, code)
                            } finally {
                                code.fill('\u0000')
                            }
                        }
                    },
                    onCancel = coordinator::returnToAccountState
                )
            }
            is CloudSyncState.AwaitingPhoneLinkVerification -> item {
                PhoneVerificationCard(
                    phone = current.phone,
                    isRegistration = false,
                    errorMessage = current.errorMessage,
                    code = smsCode,
                    onCodeChange = { smsCode = it.filter(Char::isDigit).take(10) },
                    onVerify = {
                        val code = smsCode.toCharArray()
                        smsCode = ""
                        scope.launch {
                            try {
                                coordinator.verifyPhoneLink(current.phone, code)
                            } finally {
                                code.fill('\u0000')
                            }
                        }
                    },
                    onCancel = coordinator::returnToAccountState
                )
            }
            is CloudSyncState.Working -> item { WorkingCard(current.message) }
            is CloudSyncState.RecoveryCodeReady -> item {
                RecoveryCodeCard(current.recoveryCode) {
                    scope.launch { coordinator.dismissRecoveryCode() }
                }
            }
            is CloudSyncState.RecoveryCodeRequired -> item {
                RecoveryRequiredCard(
                    email = current.email,
                    authMethod = current.authMethod,
                    recoveryCode = recoveryCode,
                    currentPassword = recoveryPassword,
                    onRecoveryCodeChange = { recoveryCode = it },
                    onPasswordChange = { recoveryPassword = it },
                    onRecover = {
                        val codeSecret = recoveryCode.filterNot(Char::isWhitespace).toCharArray()
                        val passwordSecret = if (current.authMethod == CloudAuthMethod.EMAIL_PASSWORD ||
                            current.authMethod == CloudAuthMethod.PHONE_PASSWORD
                        ) {
                            recoveryPassword.toCharArray()
                        } else {
                            null
                        }
                        recoveryCode = ""
                        recoveryPassword = ""
                        scope.launch {
                            try {
                                coordinator.recoverWithCode(codeSecret, passwordSecret)
                            } finally {
                                codeSecret.fill('\u0000')
                                passwordSecret?.fill('\u0000')
                            }
                        }
                    },
                    onCancel = coordinator::returnToAccountState
                )
            }
            is CloudSyncState.AccountEntryChoice -> item {
                AccountEntryChoiceCard(
                    state = current,
                    loadAvatar = coordinator::loadGoogleAvatar,
                    onUpdateRemote = {
                        scope.launch {
                            coordinator.continueGoogleAccountEntry(
                                CloudAccountEntryMode.UPDATE_REMOTE_FROM_LOCAL
                            )
                        }
                    },
                    onReplaceLocal = {
                        scope.launch {
                            coordinator.continueGoogleAccountEntry(
                                CloudAccountEntryMode.REPLACE_LOCAL_WITH_REMOTE
                            )
                        }
                    },
                    onCancel = { scope.launch { coordinator.cancelGoogleAccountEntry() } }
                )
            }
            is CloudSyncState.Ready -> item {
                ReadyCard(
                    state = current,
                    loadAvatar = coordinator::loadGoogleAvatar,
                    googlePickerBusy = googlePickerBusy,
                    googleSignInMessage = googleSignInMessage,
                    onManageGoogleAccount = {
                        runCatching { uriHandler.openUri("https://myaccount.google.com/") }
                            .onFailure { googleSignInMessage = "无法打开 Google 账号管理页面" }
                    },
                    onSwitchGoogleAccount = { confirmSwitchGoogleAccount = true },
                    onBindPhone = { bindPhoneDialogVisible = true },
                    phoneAuthEnabled = phoneAuthEnabled,
                    onBindGoogle = {
                        googleLinkMode = true
                        launchGooglePicker(resetCredentialSelection = false)
                    },
                    onSync = { scope.launch { coordinator.syncNow() } },
                    onSignOut = { confirmSignOut = true }
                )
            }
            is CloudSyncState.RemoteUpdateAvailable -> item {
                RemoteUpdateCard(
                    state = current,
                    onMerge = { scope.launch { coordinator.applyRemote(merge = true) } },
                    onReplace = {
                        if (current.preview.targetIsEmpty) scope.launch { coordinator.applyRemote(merge = false) }
                        else confirmReplace = true
                    },
                    onCancel = coordinator::returnToAccountState
                )
            }
            is CloudSyncState.Conflict -> item {
                ConflictCard(
                    state = current,
                    onReviewRemote = { scope.launch { coordinator.reviewRemoteForConflict() } },
                    onKeepLocal = { confirmOverwriteCloud = true },
                    onCancel = coordinator::returnToAccountState
                )
            }
            is CloudSyncState.Failure -> item {
                FailureCard(
                    state = current,
                    onRetry = {
                        if (current.signedInEmail != null) scope.launch { coordinator.syncNow() }
                        else coordinator.returnToAccountState()
                    }
                )
            }
        }
    }

    if (confirmReplace) {
        AppAlertDialog(
            onDismissRequest = { confirmReplace = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("替换本机账本？") },
            text = { Text("将先创建内部回滚快照，再用云端结构化数据替换本机账本。原图不会从云端恢复。") },
            confirmButton = {
                Button(onClick = {
                    confirmReplace = false
                    scope.launch { coordinator.applyRemote(merge = false) }
                }) { Text("确认替换") }
            },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("取消") } }
        )
    }

    if (bindPhoneDialogVisible && phoneAuthEnabled) {
        val requiresNewPassword = (state as? CloudSyncState.Ready)?.authMethod == CloudAuthMethod.GOOGLE
        AppAlertDialog(
            onDismissRequest = { bindPhoneDialogVisible = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("绑定手机号") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("绑定后可使用手机号和密码，或短信验证码登录同一个南枫云账号。")
                    OutlinedTextField(
                        colors = appFormFieldColors(),
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("手机号（中国大陆）") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (requiresNewPassword) {
                        OutlinedTextField(
                            colors = appFormFieldColors(),
                            value = bindPhonePassword,
                            onValueChange = { bindPhonePassword = it },
                            label = { Text("设置手机号登录密码（至少 10 个字符）") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            "将沿用当前账号密码；验证码只用于确认手机号归属。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val secret = bindPhonePassword.toCharArray()
                        bindPhonePassword = ""
                        bindPhoneDialogVisible = false
                        scope.launch {
                            try {
                                coordinator.requestPhoneLink(phone, secret.takeIf { requiresNewPassword })
                            } finally {
                                secret.fill('\u0000')
                            }
                        }
                    },
                    enabled = phone.isNotBlank() && (!requiresNewPassword || bindPhonePassword.length >= 10)
                ) { Text("发送绑定验证码") }
            },
            dismissButton = {
                TextButton(onClick = { bindPhoneDialogVisible = false }) { Text("取消") }
            }
        )
    }
    if (confirmOverwriteCloud) {
        AppAlertDialog(
            onDismissRequest = { confirmOverwriteCloud = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("以本机数据覆盖云端？") },
            text = { Text("云端冲突版本将被新的加密版本替代。仅当你确认本机账本更完整时使用。") },
            confirmButton = {
                Button(onClick = {
                    confirmOverwriteCloud = false
                    scope.launch { coordinator.overwriteRemoteWithLocal() }
                }) { Text("覆盖云端") }
            },
            dismissButton = { TextButton(onClick = { confirmOverwriteCloud = false }) { Text("取消") } }
        )
    }
    if (confirmSwitchGoogleAccount) {
        AppAlertDialog(
            onDismissRequest = { confirmSwitchGoogleAccount = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("切换 Google 账号？") },
            text = {
                Text("本机账本不会删除。选择其他账号后，南枫云将切换到该账号的加密空间；已有云端数据时会要求恢复码或确认合并。")
            },
            confirmButton = {
                Button(onClick = {
                    confirmSwitchGoogleAccount = false
                    googleLinkMode = false
                    launchGooglePicker(resetCredentialSelection = true)
                }) { Text("选择其他账号") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSwitchGoogleAccount = false }) { Text("取消") }
            }
        )
    }
    if (confirmSignOut) {
        AppAlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("退出 Google 账号？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("默认只退出账号并保留全部本机数据。退出后会停止南枫云自动同步。")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                confirmSignOut = false
                                performSignOut(clearLocalData = false)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("仅退出，保留本机数据", fontSize = 12.sp, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                confirmSignOut = false
                                confirmSignOutAndClear = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("退出并清空本地数据", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    TextButton(
                        onClick = { confirmSignOut = false },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("取消") }
                }
            },
            confirmButton = {}
        )
    }
    if (confirmSignOutAndClear) {
        AppAlertDialog(
            onDismissRequest = { confirmSignOutAndClear = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("确认清空本地数据？") },
            text = {
                Text("将退出账号，并清空本机账本、学习数据、自定义分类、导入报告和订阅。此操作不会删除云端加密数据。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmSignOutAndClear = false
                        performSignOut(clearLocalData = true)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("确认清空并退出") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOutAndClear = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun UnconfiguredCard() = CloudCard {
    Text("云服务待部署", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text(
        "当前安装包没有南枫云连接配置，因此不会显示假登录或上传按钮。部署完成后重新构建即可启用。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SignInCard(
    googleConfigured: Boolean,
    googlePickerBusy: Boolean,
    googleSignInMessage: String?,
    emailFallbackVisible: Boolean,
    phoneAuthEnabled: Boolean,
    phoneFallbackVisible: Boolean,
    email: String,
    password: String,
    registerMode: Boolean,
    phone: String,
    phonePassword: String,
    phoneRegisterMode: Boolean,
    phoneOtpMode: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleMode: () -> Unit,
    onToggleEmailFallback: () -> Unit,
    onTogglePhoneFallback: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onPhonePasswordChange: (String) -> Unit,
    onTogglePhoneRegisterMode: () -> Unit,
    onTogglePhoneOtpMode: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSubmit: () -> Unit,
    onPhoneSubmit: () -> Unit
) = CloudCard {
    Text("使用 Google 账号继续", style = MaterialTheme.typography.titleMedium)
    Text(
        "选择此设备上的 Google 账号，登录后即可启用南枫云同步。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    GoogleSignInButton(
        onClick = onGoogleSignIn,
        enabled = googleConfigured && !googlePickerBusy,
        text = when {
            googlePickerBusy -> "正在打开 Google…"
            googleConfigured -> "使用 Google 账号登录"
            else -> "Google 登录待配置"
        }
    )
    Text(
        "Google 只验证账号身份；账本仍由独立恢复码端到端加密。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    googleSignInMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (phoneAuthEnabled) {
        TextButton(onClick = onTogglePhoneFallback, modifier = Modifier.fillMaxWidth()) {
            Text(if (phoneFallbackVisible) "收起手机号登录" else "使用手机号登录或注册")
        }
    }
    if (phoneAuthEnabled && phoneFallbackVisible) {
        Text(
            when {
                phoneOtpMode -> "手机号验证码登录"
                phoneRegisterMode -> "注册手机号账号"
                else -> "手机号和密码登录"
            },
            style = MaterialTheme.typography.titleSmall
        )
        OutlinedTextField(
            colors = appFormFieldColors(),
            value = phone,
            onValueChange = onPhoneChange,
            label = { Text("手机号（中国大陆）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (!phoneOtpMode) {
            OutlinedTextField(
                colors = appFormFieldColors(),
                value = phonePassword,
                onValueChange = onPhonePasswordChange,
                label = { Text("密码（至少 10 个字符）") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        AppSecondaryButton(
            onClick = onPhoneSubmit,
            enabled = phone.isNotBlank() && (phoneOtpMode || phonePassword.length >= 10),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    phoneOtpMode -> "发送验证码"
                    phoneRegisterMode -> "注册并发送验证码"
                    else -> "手机号登录"
                }
            )
        }
        TextButton(onClick = onTogglePhoneOtpMode, modifier = Modifier.fillMaxWidth()) {
            Text(if (phoneOtpMode) "改用手机号和密码" else "改用短信验证码登录")
        }
        if (!phoneOtpMode) {
            TextButton(onClick = onTogglePhoneRegisterMode, modifier = Modifier.fillMaxWidth()) {
                Text(if (phoneRegisterMode) "已有手机号账号，去登录" else "没有手机号账号，注册")
            }
        }
        Text(
            "验证码只用于登录或确认归属，不会上传账本内容。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    TextButton(onClick = onToggleEmailFallback, modifier = Modifier.fillMaxWidth()) {
        Text(if (emailFallbackVisible) "收起其他登录方式" else "其他登录方式（邮箱）")
    }
    if (emailFallbackVisible) {
        Text(if (registerMode) "注册邮箱账号" else "邮箱账号登录", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            colors = appFormFieldColors(),
            value = email,
            onValueChange = onEmailChange,
            label = { Text("邮箱") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            colors = appFormFieldColors(),
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("密码（至少 10 个字符）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        AppSecondaryButton(
            onClick = onSubmit,
            enabled = email.isNotBlank() && password.length >= 10,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (registerMode) "注册并创建加密保险库" else "邮箱登录") }
        if (registerMode) {
            BackIconButton(onClick = onToggleMode, contentDescription = "返回登录")
        } else {
            TextButton(onClick = onToggleMode, modifier = Modifier.fillMaxWidth()) { Text("没有邮箱账号，注册") }
        }
    }
}

@Composable
private fun GoogleSignInButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val skin = LocalAppSkinTokens.current
    AppSecondaryButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        shape = RoundedCornerShape(24.dp),

        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = skin.controlSurface,
            contentColor = if (skin.isDark) skin.textPrimary else SuishoujiColors.GoogleButtonText,
            disabledContainerColor = if (skin.isDark) skin.surfaceRaised else SuishoujiColors.GoogleButtonDisabledSurface,
            disabledContentColor = if (skin.isDark) skin.textSecondary.copy(alpha = 0.60f) else SuishoujiColors.GoogleButtonDisabledText
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.google_g_logo),
            contentDescription = null,
            modifier = Modifier.size(30.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun GoogleAccountHero(
    email: String,
    displayName: String,
    avatarUrl: String?,
    loadAvatar: suspend (String) -> ByteArray?,
    isGoogleAccount: Boolean,
    onManageGoogleAccount: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            GoogleAccountAvatar(
                avatarUrl = avatarUrl,
                fallbackText = displayName.ifBlank { email },
                loadAvatar = loadAvatar
            )
            Text(
                "$displayName，您好！",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            if (isGoogleAccount) {
                AppSecondaryButton(
                    onClick = onManageGoogleAccount,
                    shape = RoundedCornerShape(24.dp)
                ) { Text("管理您的 Google 账号") }
            } else {
                Text(
                    "当前通过手机号或邮箱登录",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GoogleAccountAvatar(
    avatarUrl: String?,
    fallbackText: String,
    loadAvatar: suspend (String) -> ByteArray?
) {
    val context = LocalContext.current.applicationContext
    val avatar by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = avatarUrl
    ) {
        val normalized = avatarUrl?.trim()?.takeIf(String::isNotBlank)
        value = normalized?.let { readCachedGoogleAvatar(context, it) }
        if (normalized != null) {
            refreshGoogleAvatar(normalized, loadAvatar)?.let { bytes ->
                try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bitmap ->
                        writeCachedGoogleAvatar(context, normalized, bytes)
                        value = bitmap.asImageBitmap()
                    }
                } finally {
                    bytes.fill(0)
                }
            }
        }
    }
    Surface(
        modifier = Modifier.size(82.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
        if (avatar != null) {
            Image(
                bitmap = checkNotNull(avatar),
                contentDescription = "Google 账号头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    fallbackText.trim().firstOrNull()?.uppercase() ?: "G",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private suspend fun refreshGoogleAvatar(
    avatarUrl: String,
    cloudLoader: suspend (String) -> ByteArray?
): ByteArray? =
    withContext(Dispatchers.IO) {
        val uri = runCatching { URI(avatarUrl) }.getOrNull()
        if (uri?.scheme != "https" || uri.host.isNullOrBlank()) {
            Log.w(GoogleAvatarLogTag, "Google avatar URL is not a valid HTTPS URL")
            return@withContext null
        }
        cloudLoader(avatarUrl)?.let { bytes -> return@withContext bytes }
        val connection = runCatching { URL(avatarUrl).openConnection() as HttpURLConnection }.getOrNull()
            ?: return@withContext null
        try {
            connection.connectTimeout = GoogleAvatarFallbackTimeoutMillis
            connection.readTimeout = GoogleAvatarFallbackTimeoutMillis
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "image/*")
            connection.setRequestProperty("User-Agent", "Nanfengji-Android/1.0")
            connection.connect()
            if (connection.responseCode !in 200..299 ||
                connection.contentLengthLong > MaxGoogleAvatarBytes
            ) {
                Log.w(
                    GoogleAvatarLogTag,
                    "Google avatar request failed: host=${uri.host}, status=${connection.responseCode}"
                )
                return@withContext null
            }
            connection.inputStream.use(::readBoundedGoogleAvatar)
        } catch (error: Exception) {
            Log.w(GoogleAvatarLogTag, "Google avatar load failed: ${error.javaClass.simpleName}")
            null
        } finally {
            connection.disconnect()
        }
    }

private fun readCachedGoogleAvatar(context: Context, avatarUrl: String): androidx.compose.ui.graphics.ImageBitmap? {
    val file = googleAvatarCacheFile(context, avatarUrl)
    if (!file.isFile) return null
    return runCatching {
        if (file.length() !in 1..MaxGoogleAvatarBytes) return@runCatching null
        file.inputStream().use(::readBoundedGoogleAvatar)
            ?.let { bytes ->
                try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } finally {
                    bytes.fill(0)
                }
            }
    }.getOrElse {
        file.delete()
        null
    }
}

private fun writeCachedGoogleAvatar(context: Context, avatarUrl: String, bytes: ByteArray) {
    if (bytes.isEmpty() || bytes.size > MaxGoogleAvatarBytes) return
    val target = googleAvatarCacheFile(context, avatarUrl)
    val directory = requireNotNull(target.parentFile)
    if (!directory.exists() && !directory.mkdirs()) return
    val temporary = File(directory, "${target.name}.tmp")
    runCatching {
        temporary.outputStream().use { it.write(bytes) }
        if (target.exists() && !target.delete()) return@runCatching
        if (!temporary.renameTo(target)) temporary.delete()
    }
}

private fun googleAvatarCacheFile(context: Context, avatarUrl: String): File {
    val key = MessageDigest.getInstance("SHA-256")
        .digest(avatarUrl.encodeToByteArray())
        .joinToString(separator = "") { "%02x".format(it.toInt() and 0xff) }
    return context.cacheDir.resolve("google-account-avatars").resolve("$key.image")
}

private fun readBoundedGoogleAvatar(input: InputStream): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read.toLong()
        if (total > MaxGoogleAvatarBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

private fun accountDisplayName(displayName: String?, email: String): String =
    displayName?.trim()?.takeIf(String::isNotBlank)
        ?: email.substringBefore('@').ifBlank { "Google 用户" }

private const val MaxGoogleAvatarBytes = 2L * 1024L * 1024L
private const val GoogleAvatarFallbackTimeoutMillis = 8_000
private const val GoogleAvatarLogTag = "NanfengGoogleAvatar"

@Composable
private fun AwaitingEmailCard(email: String, onContinue: () -> Unit) = CloudCard {
    Text("等待邮箱验证", style = MaterialTheme.typography.titleMedium)
    Text("验证邮件已发送到 $email。完成验证后返回登录；尚未产生有效会话，也不会上传数据。")
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("我已验证，去登录") }
}

@Composable
private fun PhoneVerificationCard(
    phone: String,
    isRegistration: Boolean,
    errorMessage: String?,
    code: String,
    onCodeChange: (String) -> Unit,
    onVerify: () -> Unit,
    onCancel: () -> Unit
) = CloudCard {
    Text(if (isRegistration) "验证手机号并完成注册" else "验证短信验证码", style = MaterialTheme.typography.titleMedium)
    Text("验证码已发送至 $phone。请在有效期内输入；本机账本不会因此被上传或覆盖。")
    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    OutlinedTextField(
        colors = appFormFieldColors(),
        value = code,
        onValueChange = onCodeChange,
        label = { Text("短信验证码") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Button(onClick = onVerify, enabled = code.length in 6..10, modifier = Modifier.fillMaxWidth()) {
        Text(if (isRegistration) "确认注册" else "确认登录")
    }
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("取消") }
}

@Composable
private fun WorkingCard(message: String) = CloudCard {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(modifier = Modifier.widthIn(max = 22.dp))
        Column {
            Text(message, style = MaterialTheme.typography.titleMedium)
            Text("本地账本仍可读取；请勿重复提交。", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RecoveryCodeCard(recoveryCode: String, onSaved: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(recoveryCode) { mutableStateOf(false) }
    CloudCard {
        Text("保存一次性恢复码", style = MaterialTheme.typography.titleMedium, color = SuishoujiColors.WarmOrange)
        Text("新设备或忘记密码时需要它解锁云端密文。南枫云无法替你找回，请离线保存。")
        Text(recoveryCode.chunked(11).joinToString(" "), style = MaterialTheme.typography.bodyLarge)
        Button(
            onClick = {
                clipboard.setText(AnnotatedString(recoveryCode))
                copied = true
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (copied) "已复制恢复码" else "复制恢复码") }
        if (copied) {
            Text(
                "已复制到系统剪贴板，请粘贴到安全位置确认后再继续。",
                style = MaterialTheme.typography.bodySmall,
                color = SuishoujiColors.MossGreen
            )
        }
        AppSecondaryButton(onClick = onSaved, modifier = Modifier.fillMaxWidth()) { Text("我已保存") }
    }
}

@Composable
private fun RecoveryRequiredCard(
    email: String,
    authMethod: CloudAuthMethod,
    recoveryCode: String,
    currentPassword: String,
    onRecoveryCodeChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onRecover: () -> Unit,
    onCancel: () -> Unit
) = CloudCard {
    Text("需要恢复码", style = MaterialTheme.typography.titleMedium, color = SuishoujiColors.WarmOrange)
    Text(
        when (authMethod) {
            CloudAuthMethod.GOOGLE -> "$email 已通过 Google 验证。为防止云服务读取账本，新设备仍需输入首次登录时保存的恢复码。"
            CloudAuthMethod.PHONE_OTP -> "$email 已通过短信验证。为防止云服务读取账本，新设备仍需输入首次登录时保存的恢复码。"
            else -> "$email 已登录，但当前密码无法解锁原有云端密文。请输入首次注册时保存的恢复码。"
        }
    )
    OutlinedTextField(
        colors = appFormFieldColors(),
        value = recoveryCode,
        onValueChange = onRecoveryCodeChange,
        label = { Text("恢复码") },
        singleLine = false,
        modifier = Modifier.fillMaxWidth()
    )
    val needsCurrentPassword = authMethod == CloudAuthMethod.EMAIL_PASSWORD ||
        authMethod == CloudAuthMethod.PHONE_PASSWORD
    if (needsCurrentPassword) {
        OutlinedTextField(
            colors = appFormFieldColors(),
            value = currentPassword,
            onValueChange = onPasswordChange,
            label = { Text("当前账号密码") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Button(
        onClick = onRecover,
        enabled = recoveryCode.filterNot(Char::isWhitespace).length >= 40 &&
            (!needsCurrentPassword || currentPassword.length >= 10),
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (needsCurrentPassword) "解锁并重新绑定" else "解锁加密保险库") }
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("取消") }
}

@Composable
private fun AccountEntryChoiceCard(
    state: CloudSyncState.AccountEntryChoice,
    loadAvatar: suspend (String) -> ByteArray?,
    onUpdateRemote: () -> Unit,
    onReplaceLocal: () -> Unit,
    onCancel: () -> Unit
) = CloudCard {
    Text("选择新账号的数据方向", style = MaterialTheme.typography.titleMedium)
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GoogleAccountAvatar(
            avatarUrl = state.avatarUrl,
            fallbackText = accountDisplayName(state.displayName, state.email),
            loadAvatar = loadAvatar
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                accountDisplayName(state.displayName, state.email),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                state.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Text(
        "Google 身份已验证，但当前同步账号尚未更换。请选择数据方向后再进入。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(onClick = onUpdateRemote, modifier = Modifier.fillMaxWidth()) {
        Text("保留本机并更新新账号")
    }
    Text(
        "保留当前本机账本，并用它更新这个 Google 账号的南枫云数据。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    AppSecondaryButton(
        onClick = onReplaceLocal,
        enabled = state.remoteRevision != null,
        modifier = Modifier.fillMaxWidth()
    ) { Text("用新账号云端数据覆盖本机") }
    Text(
        state.remoteRevision?.let {
            "云端版本 $it 将先完成解密校验，并建立本机回滚快照后再覆盖。"
        } ?: "这个账号尚无云端数据，不能用它覆盖本机。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
        Text("取消，保留当前账号")
    }
}

@Composable
internal fun ReadyCard(
    state: CloudSyncState.Ready,
    loadAvatar: suspend (String) -> ByteArray?,
    googlePickerBusy: Boolean,
    googleSignInMessage: String?,
    onManageGoogleAccount: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onBindPhone: () -> Unit,
    onBindGoogle: () -> Unit,
    phoneAuthEnabled: Boolean,
    onSync: () -> Unit,
    onSignOut: () -> Unit
) {
    val isGoogleAccount = state.hasGoogleIdentity
    val displayName = accountDisplayName(state.displayName, state.email)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GoogleAccountHero(
            email = state.email,
            displayName = displayName,
            avatarUrl = state.avatarUrl,
            loadAvatar = loadAvatar,
            isGoogleAccount = isGoogleAccount,
            onManageGoogleAccount = onManageGoogleAccount
        )
        SettingsActionGroup(
            items = buildList {
                if (isGoogleAccount) add(
                    SettingsActionItem(
                        key = "switch-google-account",
                        title = if (googlePickerBusy) "正在打开账号选择器…" else "切换 Google 账号",
                        supportingText = "从此设备上的账号中重新选择",
                        enabled = !googlePickerBusy,
                        accent = SuishoujiColors.MistBlue,
                        icon = { AppIcon(Icons.Outlined.SwitchAccount, null, tint = SuishoujiColors.MistBlue, modifier = Modifier.size(30.dp)) },
                        onClick = onSwitchGoogleAccount
                    )
                ) else add(
                    SettingsActionItem(
                        key = "bind-google-account",
                        title = if (googlePickerBusy) "正在打开 Google…" else "绑定 Google 账号",
                        supportingText = "绑定后可任选 Google 或当前方式登录",
                        enabled = !googlePickerBusy,
                        accent = SuishoujiColors.MistBlue,
                        icon = { AppIcon(Icons.Outlined.SwitchAccount, null, tint = SuishoujiColors.MistBlue, modifier = Modifier.size(30.dp)) },
                        onClick = onBindGoogle
                    )
                )
                if (phoneAuthEnabled && state.phone.isNullOrBlank()) add(
                    SettingsActionItem(
                        key = "bind-phone-account",
                        title = "绑定手机号",
                        supportingText = "增加手机号密码和短信验证码登录",
                        accent = SuishoujiColors.MossGreen,
                        icon = { AppIcon(Icons.Outlined.SwitchAccount, null, tint = SuishoujiColors.MossGreen, modifier = Modifier.size(30.dp)) },
                        onClick = onBindPhone
                    )
                )
                add(
                    SettingsActionItem(
                        key = "sign-out-account",
                        title = "退出南枫账号",
                        supportingText = "保留本机账本并停止自动同步",
                        showsDisclosure = false,
                        accent = SuishoujiColors.DustyRed,
                        icon = { AppIcon(Icons.AutoMirrored.Outlined.Logout, null, tint = SuishoujiColors.DustyRed, modifier = Modifier.size(30.dp)) },
                        onClick = onSignOut
                    )
                )
            }
        )
        googleSignInMessage?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        CloudCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("南枫云同步", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (state.lastSyncedAt == null) {
                            "尚未建立云端同步版本"
                        } else {
                            "上次同步：${formatSyncTime(state.lastSyncedAt)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Text(
                "账本变化后约 30 秒自动同步；系统每 12 小时再检查一次。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onSync, modifier = Modifier.fillMaxWidth()) { Text("立即同步") }
            Text(
                "上传前会压缩并端到端加密；原图、AI Key 和系统权限不上传。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RemoteUpdateCard(
    state: CloudSyncState.RemoteUpdateAvailable,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onCancel: () -> Unit
) = CloudCard {
    Text("云端有较新数据", style = MaterialTheme.typography.titleMedium)
    Text("云端版本 ${state.revision} 已完成解密和结构校验，但尚未写入本机。")
    PreviewCounts(state.preview)
    if (state.preview.canMerge) {
        Button(onClick = onMerge, modifier = Modifier.fillMaxWidth()) { Text("安全合并到本机") }
    }
    AppSecondaryButton(onClick = onReplace, modifier = Modifier.fillMaxWidth()) {
        Text(if (state.preview.targetIsEmpty) "恢复到本机" else "用云端替换本机")
    }
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("暂不处理") }
}

@Composable
private fun ConflictCard(
    state: CloudSyncState.Conflict,
    onReviewRemote: () -> Unit,
    onKeepLocal: () -> Unit,
    onCancel: () -> Unit
) = CloudCard {
    Text("检测到双端变化", style = MaterialTheme.typography.titleMedium, color = SuishoujiColors.WarmOrange)
    Text("本机基线版本 ${state.localRevision}，云端当前版本 ${state.remoteRevision}。系统已停止自动覆盖。")
    Button(onClick = onReviewRemote, modifier = Modifier.fillMaxWidth()) { Text("查看云端并安全合并") }
    AppSecondaryButton(onClick = onKeepLocal, modifier = Modifier.fillMaxWidth()) { Text("以本机数据覆盖云端") }
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("暂不处理") }
}

@Composable
private fun FailureCard(state: CloudSyncState.Failure, onRetry: () -> Unit) = CloudCard {
    Text("同步未完成", style = MaterialTheme.typography.titleMedium, color = SuishoujiColors.DustyRed)
    Text(state.message)
    Text("本地数据未被删除或覆盖。", style = MaterialTheme.typography.bodySmall)
    if (state.signedInEmail != null) {
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("重试同步") }
    } else {
        BackIconButton(onClick = onRetry, contentDescription = "返回账号")
    }
}

@Composable
private fun PreviewCounts(preview: CloudRemotePreview) {
    val total = preview.counts.values.sum()
    Text("结构化记录 $total 条；不含原始截图和附件。", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun CloudCard(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

internal fun cloudSyncStateLabel(state: CloudSyncState): String = when (state) {
    CloudSyncState.Unconfigured -> "待部署"
    CloudSyncState.SignedOut -> "未登录"
    is CloudSyncState.AwaitingEmailVerification -> "待验证"
    is CloudSyncState.AwaitingPhoneVerification -> "待短信验证"
    is CloudSyncState.AwaitingPhoneLinkVerification -> "待绑定确认"
    is CloudSyncState.Working -> "处理中"
    is CloudSyncState.RecoveryCodeReady -> "待保存恢复码"
    is CloudSyncState.RecoveryCodeRequired -> "需恢复码"
    is CloudSyncState.AccountEntryChoice -> "待选择数据方向"
    is CloudSyncState.Ready -> if (state.lastSyncedAt == null) "已登录" else "已同步"
    is CloudSyncState.RemoteUpdateAvailable -> "待下载"
    is CloudSyncState.Conflict -> "需处理冲突"
    is CloudSyncState.Failure -> "未完成"
}

private fun formatSyncTime(timestamp: Long): String = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    .withZone(ZoneId.systemDefault())
    .format(Instant.ofEpochMilli(timestamp))
