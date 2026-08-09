package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.launch

@Composable
internal fun NanfengCloudSettingsScreen(
    coordinator: NanfengCloudSyncCoordinator,
    googleSignInClient: NanfengGoogleSignInClient,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by coordinator.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var registerMode by rememberSaveable { mutableStateOf(false) }
    var emailFallbackVisible by rememberSaveable { mutableStateOf(false) }
    var googleSignInMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var googlePickerBusy by rememberSaveable { mutableStateOf(false) }
    var recoveryCode by rememberSaveable { mutableStateOf("") }
    var recoveryPassword by rememberSaveable { mutableStateOf("") }
    var confirmReplace by rememberSaveable { mutableStateOf(false) }
    var confirmOverwriteCloud by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = SettingsBottomContentInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                Text("‹ 返回设置")
            }
            Text("南枫账号与同步", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "本地账本始终可用；上传前会压缩并端到端加密。原图、AI Key 和系统权限不上传。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        when (val current = state) {
            CloudSyncState.Unconfigured -> item { UnconfiguredCard() }
            CloudSyncState.SignedOut -> item {
                SignInCard(
                    googleConfigured = googleSignInClient.configured,
                    googlePickerBusy = googlePickerBusy,
                    googleSignInMessage = googleSignInMessage,
                    emailFallbackVisible = emailFallbackVisible,
                    email = email,
                    password = password,
                    registerMode = registerMode,
                    onEmailChange = { email = it },
                    onPasswordChange = { password = it },
                    onToggleMode = { registerMode = !registerMode },
                    onToggleEmailFallback = { emailFallbackVisible = !emailFallbackVisible },
                    onGoogleSignIn = {
                        googleSignInMessage = null
                        googlePickerBusy = true
                        scope.launch {
                            try {
                                when (val result = googleSignInClient.signIn(context)) {
                                    GoogleSignInLaunchResult.Cancelled -> Unit
                                    is GoogleSignInLaunchResult.Failure -> {
                                        googleSignInMessage = result.message
                                    }
                                    is GoogleSignInLaunchResult.Success -> {
                                        coordinator.signInWithGoogle(
                                            result.token.idToken,
                                            result.token.rawNonce
                                        )
                                    }
                                }
                            } finally {
                                googlePickerBusy = false
                            }
                        }
                    },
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
                        val passwordSecret = if (current.authMethod == CloudAuthMethod.EMAIL_PASSWORD) {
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
            is CloudSyncState.Ready -> item {
                ReadyCard(
                    state = current,
                    onSync = { scope.launch { coordinator.syncNow() } },
                    onSignOut = {
                        scope.launch {
                            try {
                                coordinator.signOut()
                            } finally {
                                googleSignInClient.clearCredentialState()
                            }
                        }
                    }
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
    email: String,
    password: String,
    registerMode: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleMode: () -> Unit,
    onToggleEmailFallback: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSubmit: () -> Unit
) = CloudCard {
    Text("登录南枫账号", style = MaterialTheme.typography.titleMedium)
    Button(
        onClick = onGoogleSignIn,
        enabled = googleConfigured && !googlePickerBusy,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            when {
                googlePickerBusy -> "正在打开 Google…"
                googleConfigured -> "使用 Google 账号登录"
                else -> "Google 登录待配置"
            }
        )
    }
    Text(
        "Google 只验证账号身份；账本仍由独立恢复码端到端加密。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    googleSignInMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    TextButton(onClick = onToggleEmailFallback, modifier = Modifier.fillMaxWidth()) {
        Text(if (emailFallbackVisible) "收起邮箱登录" else "使用邮箱登录或注册")
    }
    if (emailFallbackVisible) {
        Text(if (registerMode) "注册邮箱账号" else "邮箱账号登录", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("邮箱") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("密码（至少 10 个字符）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = onSubmit,
            enabled = email.isNotBlank() && password.length >= 10,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (registerMode) "注册并创建加密保险库" else "邮箱登录") }
        TextButton(onClick = onToggleMode, modifier = Modifier.fillMaxWidth()) {
            Text(if (registerMode) "已有邮箱账号，返回登录" else "没有邮箱账号，注册")
        }
    }
}

@Composable
private fun AwaitingEmailCard(email: String, onContinue: () -> Unit) = CloudCard {
    Text("等待邮箱验证", style = MaterialTheme.typography.titleMedium)
    Text("验证邮件已发送到 $email。完成验证后返回登录；尚未产生有效会话，也不会上传数据。")
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("我已验证，去登录") }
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
        OutlinedButton(onClick = onSaved, modifier = Modifier.fillMaxWidth()) { Text("我已保存") }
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
        if (authMethod == CloudAuthMethod.GOOGLE) {
            "$email 已通过 Google 验证。为防止云服务读取账本，新设备仍需输入首次登录时保存的恢复码。"
        } else {
            "$email 已登录，但当前密码无法解锁原有云端密文。请输入首次注册时保存的恢复码。"
        }
    )
    OutlinedTextField(
        value = recoveryCode,
        onValueChange = onRecoveryCodeChange,
        label = { Text("恢复码") },
        singleLine = false,
        modifier = Modifier.fillMaxWidth()
    )
    if (authMethod == CloudAuthMethod.EMAIL_PASSWORD) {
        OutlinedTextField(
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
            (authMethod == CloudAuthMethod.GOOGLE || currentPassword.length >= 10),
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (authMethod == CloudAuthMethod.GOOGLE) "解锁加密保险库" else "解锁并重新绑定") }
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("取消") }
}

@Composable
private fun ReadyCard(state: CloudSyncState.Ready, onSync: () -> Unit, onSignOut: () -> Unit) = CloudCard {
    Text("已登录", style = MaterialTheme.typography.titleMedium, color = SuishoujiColors.MossGreen)
    Text(
        "${if (state.authMethod == CloudAuthMethod.GOOGLE) "Google 账号" else "邮箱账号"} · ${state.email}",
        style = MaterialTheme.typography.bodyLarge
    )
    Text(
        when {
            state.lastSyncedAt == null -> "尚未建立云端同步版本"
            else -> "上次同步：${formatSyncTime(state.lastSyncedAt)} · 云端版本 ${state.remoteRevision}"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    Text(
        "账本变化后约 30 秒自动同步；系统每 12 小时再检查一次。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(onClick = onSync, modifier = Modifier.fillMaxWidth()) { Text("立即同步") }
    TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("退出账号") }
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
    OutlinedButton(onClick = onReplace, modifier = Modifier.fillMaxWidth()) {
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
    OutlinedButton(onClick = onKeepLocal, modifier = Modifier.fillMaxWidth()) { Text("以本机数据覆盖云端") }
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("暂不处理") }
}

@Composable
private fun FailureCard(state: CloudSyncState.Failure, onRetry: () -> Unit) = CloudCard {
    Text("同步未完成", style = MaterialTheme.typography.titleMedium, color = SuishoujiColors.DustyRed)
    Text(state.message)
    Text("本地数据未被删除或覆盖。", style = MaterialTheme.typography.bodySmall)
    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
        Text(if (state.signedInEmail != null) "重试同步" else "返回账号")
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
    is CloudSyncState.Working -> "处理中"
    is CloudSyncState.RecoveryCodeReady -> "待保存恢复码"
    is CloudSyncState.RecoveryCodeRequired -> "需恢复码"
    is CloudSyncState.Ready -> if (state.lastSyncedAt == null) "已登录" else "已同步"
    is CloudSyncState.RemoteUpdateAvailable -> "待下载"
    is CloudSyncState.Conflict -> "需处理冲突"
    is CloudSyncState.Failure -> "未完成"
}

private fun formatSyncTime(timestamp: Long): String = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    .withZone(ZoneId.systemDefault())
    .format(Instant.ofEpochMilli(timestamp))
