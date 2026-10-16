package com.nanzhufeng.expensecapture.data.cloud

import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface CloudSyncState {
    data object Unconfigured : CloudSyncState
    data object SignedOut : CloudSyncState
    data class AwaitingEmailVerification(val email: String) : CloudSyncState
    data class AwaitingPhoneVerification(
        val phone: String,
        val isRegistration: Boolean,
        val errorMessage: String? = null
    ) : CloudSyncState
    data class AwaitingPhoneLinkVerification(val phone: String, val errorMessage: String? = null) : CloudSyncState
    data class Working(val message: String) : CloudSyncState
    data class RecoveryCodeReady(val email: String, val recoveryCode: String) : CloudSyncState
    data class RecoveryCodeRequired(
        val email: String,
        val authMethod: CloudAuthMethod
    ) : CloudSyncState
    data class AccountEntryChoice(
        val email: String,
        val displayName: String?,
        val avatarUrl: String?,
        val remoteRevision: Long?
    ) : CloudSyncState
    data class Ready(
        val email: String,
        val remoteRevision: Long,
        val lastSyncedAt: Long?,
        val message: String? = null,
        val authMethod: CloudAuthMethod = CloudAuthMethod.EMAIL_PASSWORD,
        val displayName: String? = null,
        val avatarUrl: String? = null,
        val phone: String? = null,
        val hasGoogleIdentity: Boolean = authMethod == CloudAuthMethod.GOOGLE
    ) : CloudSyncState
    data class RemoteUpdateAvailable(
        val email: String,
        val revision: Long,
        val preview: CloudRemotePreview
    ) : CloudSyncState
    data class Conflict(
        val email: String,
        val localRevision: Long,
        val remoteRevision: Long
    ) : CloudSyncState
    data class Failure(
        val message: String,
        val technicalDetail: String,
        val signedInEmail: String? = null
    ) : CloudSyncState
}

class NanfengCloudSyncCoordinator(
    private val gateway: NanfengCloudGateway,
    private val credentialStore: NanfengCloudCredentialStore,
    private val snapshotBridge: NanfengCloudSnapshotBridge,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
    private val onSignedIn: () -> Unit = {},
    private val onSignedOut: () -> Unit = {}
) {
    private val mutableState = MutableStateFlow(initialState())
    val state: StateFlow<CloudSyncState> = mutableState.asStateFlow()
    val phoneAuthEnabled: Boolean get() = gateway.phoneAuthEnabled

    private var pendingRemotePayload: ByteArray? = null
    private var pendingRemoteRevision: Long = 0
    private var pendingRecoverySession: CloudSession? = null
    private var pendingRecoveryEnvelope: CloudAccountKeyEnvelope? = null
    private var pendingAccountSession: CloudSession? = null
    private var pendingAccountEnvelope: CloudAccountKeyEnvelope? = null
    private var pendingAccountRemote: CloudSyncDocument? = null
    private var pendingAccountEntryMode: CloudAccountEntryMode? = null
    private var pendingPhonePassword: CharArray? = null
    private var pendingPhoneLinkSession: CloudSession? = null
    private val syncMutex = Mutex()

    suspend fun signUp(email: String, password: CharArray) {
        if (!gateway.configured) {
            mutableState.value = CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在创建南枫账号…")
        try {
            when (val result = gateway.signUp(email, password)) {
                is CloudSignUpResult.AwaitingEmailVerification -> {
                    mutableState.value = CloudSyncState.AwaitingEmailVerification(result.email)
                }
                is CloudSignUpResult.AwaitingPhoneVerification -> {
                    error("邮箱注册返回了手机号验证状态")
                }
                is CloudSignUpResult.SignedIn -> bootstrapSignedIn(result.session, password)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error)
        }
    }

    suspend fun signIn(email: String, password: CharArray) {
        if (!gateway.configured) {
            mutableState.value = CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在验证账号…")
        try {
            bootstrapSignedIn(gateway.signIn(email, password), password)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error)
        }
    }

    suspend fun signUpWithPhone(phone: String, password: CharArray) {
        if (!requirePhoneAuthEnabled()) return
        if (!gateway.configured) {
            mutableState.value = CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在创建手机号账号…")
        try {
            when (val result = gateway.signUpWithPhone(phone, password)) {
                is CloudSignUpResult.AwaitingPhoneVerification -> {
                    clearPendingPhonePassword()
                    pendingPhonePassword = password.copyOf()
                    mutableState.value = CloudSyncState.AwaitingPhoneVerification(result.phone, isRegistration = true)
                }
                is CloudSignUpResult.SignedIn -> bootstrapSignedIn(result.session, password)
                is CloudSignUpResult.AwaitingEmailVerification -> error("手机号注册返回了邮箱验证状态")
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error)
        }
    }

    suspend fun signInWithPhonePassword(phone: String, password: CharArray) {
        if (!requirePhoneAuthEnabled()) return
        if (!gateway.configured) {
            mutableState.value = CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在验证手机号和密码…")
        try {
            bootstrapSignedIn(gateway.signInWithPhone(phone, password), password)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error)
        }
    }

    suspend fun requestPhoneOtp(phone: String) {
        if (!requirePhoneAuthEnabled()) return
        if (!gateway.configured) {
            mutableState.value = CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在发送短信验证码…")
        try {
            gateway.sendPhoneOtp(phone)
            mutableState.value = CloudSyncState.AwaitingPhoneVerification(phone, isRegistration = false)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error)
        }
    }

    suspend fun verifyPhoneEntry(phone: String, code: CharArray) {
        if (!requirePhoneAuthEnabled()) return
        mutableState.value = CloudSyncState.Working("正在验证短信验证码…")
        try {
            val password = pendingPhonePassword
            val session = gateway.verifyPhoneOtp(phone, code)
            try {
                bootstrapSignedIn(session, password)
            } finally {
                clearPendingPhonePassword()
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            val registration = pendingPhonePassword != null
            mutableState.value = CloudSyncState.AwaitingPhoneVerification(
                phone,
                registration,
                "验证码未通过或已失效，请检查后重试"
            )
        }
    }

    suspend fun requestPhoneLink(phone: String, password: CharArray?) {
        if (!requirePhoneAuthEnabled()) return
        val stored = runCatching { credentialStore.read() }.getOrNull() ?: run {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working("正在发送绑定验证码…")
        try {
            gateway.requestPhoneLink(stored.session, phone, password)
            clearPendingPhonePassword()
            pendingPhonePassword = password?.copyOf()
            pendingPhoneLinkSession = stored.session
            mutableState.value = CloudSyncState.AwaitingPhoneLinkVerification(
                phone,
                "验证码未通过或已失效，请检查后重试"
            )
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun verifyPhoneLink(phone: String, code: CharArray) {
        if (!requirePhoneAuthEnabled()) return
        val originalSession = pendingPhoneLinkSession ?: run {
            mutableState.value = CloudSyncState.Failure("手机号绑定已失效，请重新开始", "pending phone link session missing")
            return
        }
        val stored = runCatching { credentialStore.read() }.getOrNull() ?: run {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working("正在确认手机号绑定…")
        try {
            val linked = gateway.verifyPhoneLink(originalSession, phone, code)
            check(linked.userId == stored.session.userId) { "绑定结果不属于当前账号" }
            val password = pendingPhonePassword
            if (password != null) {
                val wrapped = NanfengCloudCrypto.wrapVaultKey(
                    stored.vaultKey,
                    password,
                    NanfengCloudCrypto.PasswordKdfIterations
                )
                val envelope = gateway.readAccountKey(linked) ?: error("账号加密密钥资料不存在")
                gateway.updateAccountKey(
                    linked,
                    envelope.copy(
                        passwordWrappedKey = wrapped.ciphertext,
                        passwordSalt = wrapped.salt,
                        passwordNonce = wrapped.nonce,
                        kdfIterations = wrapped.iterations
                    )
                )
            }
            val savedSession = linked.copy(
                authMethod = stored.session.authMethod,
                hasGoogleIdentity = stored.session.hasGoogleIdentity || linked.hasGoogleIdentity
            )
            ensureCurrentOwner(stored)
            credentialStore.write(stored.copy(session = savedSession))
            clearPendingPhoneLink()
            mutableState.value = readyState(stored.copy(session = savedSession), "手机号已绑定，可用密码或验证码登录")
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            mutableState.value = CloudSyncState.AwaitingPhoneLinkVerification(phone)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun linkGoogleIdentity(idToken: String, nonce: String, displayName: String?, avatarUrl: String?) {
        val stored = runCatching { credentialStore.read() }.getOrNull() ?: run {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working("正在绑定 Google 账号…")
        try {
            val linked = gateway.linkGoogleIdentity(stored.session, idToken, nonce).copy(
                displayName = stored.session.displayName ?: displayName?.trim()?.takeIf(String::isNotBlank),
                avatarUrl = stored.session.avatarUrl ?: avatarUrl?.trim()?.takeIf { it.startsWith("https://") },
                hasGoogleIdentity = true
            )
            check(linked.userId == stored.session.userId) { "Google 绑定结果不属于当前账号" }
            ensureCurrentOwner(stored)
            credentialStore.write(stored.copy(session = linked))
            mutableState.value = readyState(stored.copy(session = linked), "Google 账号已绑定")
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun signInWithGoogle(
        idToken: String,
        nonce: String,
        displayName: String? = null,
        avatarUrl: String? = null
    ) {
        if (!gateway.configured) {
            mutableState.value = CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在验证 Google 账号…")
        try {
            val verifiedSession = gateway.signInWithGoogle(idToken, nonce)
            val session = verifiedSession.copy(
                displayName = verifiedSession.displayName
                    ?: displayName?.trim()?.takeIf(String::isNotBlank),
                avatarUrl = verifiedSession.avatarUrl
                    ?: avatarUrl?.trim()?.takeIf { it.startsWith("https://") }
            )
            val current = runCatching { credentialStore.read() }.getOrNull()
            try {
                if (current?.session?.userId == session.userId) {
                    credentialStore.write(current.copy(session = session))
                    onSignedIn()
                    syncNow()
                } else {
                    val envelope = gateway.readAccountKey(session)
                    val remote = gateway.readDocument(
                        session,
                        NANFENGJI_CLOUD_APP_ID,
                        NANFENGJI_STRUCTURED_DOCUMENT_ID
                    )
                    check(remote == null || envelope != null) { "新账号云端数据缺少加密密钥资料" }
                    pendingAccountSession = session
                    pendingAccountEnvelope = envelope
                    pendingAccountRemote = remote
                    pendingAccountEntryMode = null
                    mutableState.value = CloudSyncState.AccountEntryChoice(
                        email = session.email,
                        displayName = session.displayName,
                        avatarUrl = session.avatarUrl,
                        remoteRevision = remote?.revision
                    )
                }
            } finally {
                current?.vaultKey?.fill(0)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error)
        }
    }

    suspend fun continueGoogleAccountEntry(mode: CloudAccountEntryMode) {
        val session = pendingAccountSession ?: run {
            mutableState.value = CloudSyncState.Failure(
                "账号选择已失效，请重新选择 Google 账号",
                "pending Google account session missing"
            )
            return
        }
        if (mode == CloudAccountEntryMode.REPLACE_LOCAL_WITH_REMOTE && pendingAccountRemote == null) {
            mutableState.value = CloudSyncState.AccountEntryChoice(
                email = session.email,
                displayName = session.displayName,
                avatarUrl = session.avatarUrl,
                remoteRevision = null
            )
            return
        }
        pendingAccountEntryMode = mode
        val envelope = pendingAccountEnvelope
        if (envelope == null) {
            bootstrapSignedIn(session, password = null)
        } else {
            pendingRecoverySession = session
            pendingRecoveryEnvelope = envelope
            mutableState.value = CloudSyncState.RecoveryCodeRequired(session.email, session.authMethod)
        }
    }

    suspend fun cancelGoogleAccountEntry() {
        val session = pendingAccountSession
        if (session != null) runCatching { gateway.signOut(session) }
        clearPendingAccountEntry()
        mutableState.value = initialState()
    }

    suspend fun loadGoogleAvatar(avatarUrl: String): ByteArray? {
        val pending = pendingAccountSession?.takeIf { it.avatarUrl == avatarUrl }
        if (pending != null) return gateway.fetchGoogleAvatar(pending, avatarUrl)
        val stored = runCatching { credentialStore.read() }.getOrNull() ?: return null
        return try {
            gateway.fetchGoogleAvatar(stored.session, avatarUrl)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun syncNow() = syncMutex.withLock { syncNowLocked() }

    private suspend fun syncNowLocked() {
        if (pendingAccountSession != null) return
        clearPendingRemote()
        val stored = runCatching { credentialStore.read() }.getOrElse {
            showFailure(it)
            return
        } ?: run {
            mutableState.value = if (gateway.configured) CloudSyncState.SignedOut else CloudSyncState.Unconfigured
            return
        }
        mutableState.value = CloudSyncState.Working("正在汇总并加密本机数据…")
        try {
            val credentials = refreshIfNeeded(stored)
            val local = snapshotBridge.capture()
            try {
                ensureCurrentOwner(credentials)
                val remote = gateway.readDocument(
                    credentials.session,
                    NANFENGJI_CLOUD_APP_ID,
                    NANFENGJI_STRUCTURED_DOCUMENT_ID
                )
                ensureCurrentOwner(credentials)
                if (remote != null && credentials.syncMetadata.remoteRevision > 0 &&
                    remote.revision > credentials.syncMetadata.remoteRevision &&
                    acknowledgeMatchingRemote(credentials, local, remote)) return
                when (
                    NanfengCloudSyncPolicy.decide(
                        credentials.syncMetadata,
                        local.fingerprint,
                        local.meaningfulRecordCount > 0,
                        remote?.revision
                    )
                ) {
                    CloudSyncDecision.CREATE_REMOTE -> upload(credentials, local, 0)
                    CloudSyncDecision.UPDATE_REMOTE -> upload(credentials, local, checkNotNull(remote).revision)
                    CloudSyncDecision.UP_TO_DATE -> mutableState.value = CloudSyncState.Ready(
                        email = credentials.session.email,
                        remoteRevision = credentials.syncMetadata.remoteRevision,
                        lastSyncedAt = credentials.syncMetadata.lastSyncedAt,
                        message = "本机与云端数据一致",
                        authMethod = credentials.session.authMethod,
                        displayName = credentials.session.displayName,
                        avatarUrl = credentials.session.avatarUrl
                    )
                    CloudSyncDecision.DOWNLOAD_REMOTE -> prepareRemote(credentials, checkNotNull(remote))
                    CloudSyncDecision.CONFLICT -> mutableState.value = CloudSyncState.Conflict(
                        email = credentials.session.email,
                        localRevision = credentials.syncMetadata.remoteRevision,
                        remoteRevision = remote?.revision ?: 0
                    )
                }
            } finally {
                local.payload.fill(0)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun applyRemote(merge: Boolean) = syncMutex.withLock {
        // A second queued confirmation has no work after the first consumes the same preview.
        if (pendingRemotePayload != null) applyRemoteLocked(merge)
    }

    private suspend fun applyRemoteLocked(merge: Boolean) {
        val encryptedPayload = pendingRemotePayload?.copyOf() ?: run {
            mutableState.value = CloudSyncState.Failure("没有可恢复的云端数据", "pending remote payload missing")
            return
        }
        val stored = credentialStore.read() ?: run {
            encryptedPayload.fill(0)
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working(if (merge) "正在安全合并云端数据…" else "正在恢复云端数据…")
        try {
            ensureCurrentOwner(stored)
            when (val result = snapshotBridge.restore(encryptedPayload, merge).also { ensureCurrentOwner(stored) }) {
                is CloudRemoteRestoreResult.Rejected -> mutableState.value = CloudSyncState.Failure(
                    message = "云端数据没有写入：${result.reason}",
                    technicalDetail = result.reason,
                    signedInEmail = stored.session.email
                )
                is CloudRemoteRestoreResult.Success -> {
                    val local = snapshotBridge.capture()
                    try {
                        ensureCurrentOwner(stored)
                        val metadata = CloudSyncMetadata(
                            remoteRevision = pendingRemoteRevision,
                            localFingerprint = if (merge) "remote-merge-pending-upload" else local.fingerprint,
                            lastSyncedAt = nowMillis()
                        )
                        credentialStore.write(stored.copy(syncMetadata = metadata))
                        clearPendingRemote()
                        if (merge) {
                            syncNowLocked()
                        } else {
                            mutableState.value = CloudSyncState.Ready(
                                email = stored.session.email,
                                remoteRevision = metadata.remoteRevision,
                                lastSyncedAt = metadata.lastSyncedAt,
                                message = "云端数据已恢复到本机",
                                authMethod = stored.session.authMethod,
                                displayName = stored.session.displayName,
                                avatarUrl = stored.session.avatarUrl
                            )
                        }
                    } finally {
                        local.payload.fill(0)
                    }
                }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            encryptedPayload.fill(0)
            stored.vaultKey.fill(0)
        }
    }

    suspend fun reviewRemoteForConflict() = syncMutex.withLock { reviewRemoteForConflictLocked() }

    private suspend fun reviewRemoteForConflictLocked() {
        clearPendingRemote()
        val stored = credentialStore.read() ?: run {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working("正在读取云端冲突版本…")
        try {
            val credentials = refreshIfNeeded(stored)
            val remote = gateway.readDocument(
                credentials.session,
                NANFENGJI_CLOUD_APP_ID,
                NANFENGJI_STRUCTURED_DOCUMENT_ID
            ) ?: error("云端冲突版本已不存在，请重新同步")
            prepareRemote(credentials, remote)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun overwriteRemoteWithLocal() = syncMutex.withLock { overwriteRemoteWithLocalLocked() }

    private suspend fun overwriteRemoteWithLocalLocked() {
        clearPendingRemote()
        val stored = credentialStore.read() ?: run {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working("正在重新读取云端版本…")
        try {
            val credentials = refreshIfNeeded(stored)
            val remote = gateway.readDocument(
                credentials.session,
                NANFENGJI_CLOUD_APP_ID,
                NANFENGJI_STRUCTURED_DOCUMENT_ID
            )
            val local = snapshotBridge.capture()
            try {
                upload(credentials, local, remote?.revision ?: 0)
            } finally {
                local.payload.fill(0)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    suspend fun signOut() {
        val stored = runCatching { credentialStore.read() }.getOrNull()
        mutableState.value = CloudSyncState.Working("正在退出南枫账号…")
        try {
            credentialStore.clear()
            onSignedOut()
            clearPendingRemote()
            clearPendingRecovery()
            clearPendingAccountEntry()
            clearPendingPhonePassword()
            clearPendingPhoneLink()
            mutableState.value = CloudSyncState.SignedOut
            if (stored != null) {
                try { gateway.signOut(stored.session) }
                catch (error: Exception) { if (error is CancellationException) throw error }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            showFailure(error, stored?.session?.email)
        } finally {
            stored?.vaultKey?.fill(0)
        }
    }

    suspend fun recoverWithCode(recoveryCode: CharArray, currentPassword: CharArray?) {
        val session = pendingRecoverySession ?: run {
            mutableState.value = CloudSyncState.Failure("恢复会话已失效，请重新登录", "pending recovery session missing")
            return
        }
        val envelope = pendingRecoveryEnvelope ?: run {
            mutableState.value = CloudSyncState.Failure("恢复资料已失效，请重新登录", "pending recovery envelope missing")
            return
        }
        mutableState.value = CloudSyncState.Working("正在验证恢复码并更新加密封装…")
        try {
            val vaultKey = NanfengCloudCrypto.unwrapVaultKey(
                WrappedCloudSecret(
                    envelope.recoveryWrappedKey,
                    envelope.recoverySalt,
                    envelope.recoveryNonce,
                    NanfengCloudCrypto.RecoveryKdfIterations
                ),
                recoveryCode
            )
            try {
                if (session.authMethod == CloudAuthMethod.EMAIL_PASSWORD ||
                    session.authMethod == CloudAuthMethod.PHONE_PASSWORD
                ) {
                    require(currentPassword != null && currentPassword.size >= 10) {
                        "密码登录恢复时需要当前密码"
                    }
                    val passwordWrapped = NanfengCloudCrypto.wrapVaultKey(
                        vaultKey,
                        currentPassword,
                        NanfengCloudCrypto.PasswordKdfIterations
                    )
                    gateway.updateAccountKey(
                        session,
                        envelope.copy(
                            passwordWrappedKey = passwordWrapped.ciphertext,
                            passwordSalt = passwordWrapped.salt,
                            passwordNonce = passwordWrapped.nonce,
                            kdfIterations = passwordWrapped.iterations
                        )
                    )
                }
                credentialStore.write(
                    StoredCloudCredentials(
                        session = session,
                        vaultKey = vaultKey,
                        deviceId = UUID.randomUUID().toString(),
                        syncMetadata = CloudSyncMetadata()
                    )
                )
                clearPendingRecovery()
                onSignedIn()
                completePendingAccountEntryOrSync()
            } finally {
                vaultKey.fill(0)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            mutableState.value = CloudSyncState.RecoveryCodeRequired(session.email, session.authMethod)
        }
    }

    suspend fun dismissRecoveryCode() {
        val stored = credentialStore.read()
        if (stored == null) {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        stored.vaultKey.fill(0)
        completePendingAccountEntryOrSync()
    }

    fun returnToAccountState() {
        clearPendingRemote()
        clearPendingRecovery()
        clearPendingAccountEntry()
        clearPendingPhonePassword()
        clearPendingPhoneLink()
        mutableState.value = initialState()
    }

    private suspend fun bootstrapSignedIn(session: CloudSession, password: CharArray?) {
        val existing = gateway.readAccountKey(session)
        if (existing == null) {
            val vaultKey = NanfengCloudCrypto.generateVaultKey()
            val recovery = NanfengCloudCrypto.generateRecoveryCode()
            try {
                val passwordWrapped = password?.let {
                    NanfengCloudCrypto.wrapVaultKey(
                        vaultKey,
                        it,
                        NanfengCloudCrypto.PasswordKdfIterations
                    )
                }
                val recoveryWrapped = NanfengCloudCrypto.wrapVaultKey(
                    vaultKey,
                    recovery,
                    NanfengCloudCrypto.RecoveryKdfIterations
                )
                gateway.createAccountKey(
                    session,
                    CloudAccountKeyEnvelope(
                        userId = session.userId,
                        passwordWrappedKey = passwordWrapped?.ciphertext,
                        passwordSalt = passwordWrapped?.salt,
                        passwordNonce = passwordWrapped?.nonce,
                        recoveryWrappedKey = recoveryWrapped.ciphertext,
                        recoverySalt = recoveryWrapped.salt,
                        recoveryNonce = recoveryWrapped.nonce,
                        kdfIterations = passwordWrapped?.iterations
                    )
                )
                credentialStore.write(
                    StoredCloudCredentials(
                        session = session,
                        vaultKey = vaultKey,
                        deviceId = UUID.randomUUID().toString(),
                        syncMetadata = CloudSyncMetadata()
                    )
                )
                onSignedIn()
                mutableState.value = CloudSyncState.RecoveryCodeReady(
                    session.email,
                    recovery.concatToString()
                )
            } finally {
                vaultKey.fill(0)
                recovery.fill('\u0000')
            }
        } else {
            val passwordWrapperComplete = existing.passwordWrappedKey != null &&
                existing.passwordSalt != null && existing.passwordNonce != null &&
                existing.kdfIterations != null
            if (password == null || !passwordWrapperComplete) {
                pendingRecoverySession = session
                pendingRecoveryEnvelope = existing
                mutableState.value = CloudSyncState.RecoveryCodeRequired(session.email, session.authMethod)
                return
            }
            val vaultKey = runCatching {
                NanfengCloudCrypto.unwrapVaultKey(
                    WrappedCloudSecret(
                        checkNotNull(existing.passwordWrappedKey),
                        checkNotNull(existing.passwordSalt),
                        checkNotNull(existing.passwordNonce),
                        checkNotNull(existing.kdfIterations)
                    ),
                    password
                )
            }.getOrElse {
                pendingRecoverySession = session
                pendingRecoveryEnvelope = existing
                mutableState.value = CloudSyncState.RecoveryCodeRequired(session.email, session.authMethod)
                return
            }
            try {
                val previous = runCatching { credentialStore.read() }.getOrNull()
                credentialStore.write(
                    StoredCloudCredentials(
                        session = session,
                        vaultKey = vaultKey,
                        deviceId = previous?.deviceId ?: UUID.randomUUID().toString(),
                        syncMetadata = previous?.takeIf { it.session.userId == session.userId }?.syncMetadata
                            ?: CloudSyncMetadata()
                    )
                )
                onSignedIn()
            } finally {
                vaultKey.fill(0)
            }
            val verified = credentialStore.read() ?: error("登录会话没有安全保存")
            try {
                syncNow()
            } finally {
                verified.vaultKey.fill(0)
            }
        }
    }

    /** A commit can succeed remotely while its response/readback or local checkpoint is interrupted. */
    private suspend fun acknowledgeMatchingRemote(
        credentials: StoredCloudCredentials,
        local: CloudSnapshotFacts,
        remote: CloudSyncDocument
    ): Boolean {
        check(remote.userId == credentials.session.userId && remote.appId == NANFENGJI_CLOUD_APP_ID &&
            remote.documentId == NANFENGJI_STRUCTURED_DOCUMENT_ID && remote.schemaVersion == NANFENGJI_CLOUD_SCHEMA_VERSION) {
            "云端文档身份或格式不一致"
        }
        mutableState.value = CloudSyncState.Working("正在核对云端数据…")
        val plaintext = NanfengCloudCrypto.decryptPayload(
            EncryptedCloudPayload(remote.ciphertext, remote.nonce, remote.ciphertextSha256, remote.byteSize),
            credentials.vaultKey, remote.appId, remote.schemaVersion
        )
        val matches = try { snapshotBridge.fingerprint(plaintext) == local.fingerprint }
            finally { plaintext.fill(0) }
        ensureCurrentOwner(credentials)
        if (!matches) return false
        val metadata = CloudSyncMetadata(remote.revision, local.fingerprint, nowMillis())
        credentialStore.write(credentials.copy(syncMetadata = metadata))
        mutableState.value = readyState(credentials.copy(syncMetadata = metadata), "本机与云端数据一致")
        return true
    }

    private suspend fun upload(
        credentials: StoredCloudCredentials,
        local: CloudSnapshotFacts,
        expectedRevision: Long
    ) {
        ensureCurrentOwner(credentials)
        mutableState.value = CloudSyncState.Working("正在上传端到端加密数据…")
        val encrypted = NanfengCloudCrypto.encryptPayload(
            local.payload,
            credentials.vaultKey,
            NANFENGJI_CLOUD_APP_ID,
            NANFENGJI_CLOUD_SCHEMA_VERSION
        )
        val ciphertextBytes = Base64.getUrlDecoder().decode(encrypted.ciphertext)
        val byteSize = ciphertextBytes.size
        ciphertextBytes.fill(0)
        require(byteSize <= MaxCloudDocumentBytes) { "结构化同步数据超过 16MB 安全上限" }
        when (
            val result = gateway.commitDocument(
                credentials.session,
                NANFENGJI_CLOUD_APP_ID,
                NANFENGJI_STRUCTURED_DOCUMENT_ID,
                expectedRevision,
                CloudDocumentCommit(
                    schemaVersion = NANFENGJI_CLOUD_SCHEMA_VERSION,
                    ciphertext = encrypted.ciphertext,
                    nonce = encrypted.nonce,
                    ciphertextSha256 = encrypted.sha256,
                    byteSize = byteSize,
                    deviceId = credentials.deviceId
                )
            ).also { ensureCurrentOwner(credentials) }
        ) {
            is CloudCommitResult.Conflict -> mutableState.value = CloudSyncState.Conflict(
                credentials.session.email,
                credentials.syncMetadata.remoteRevision,
                result.remoteRevision
            )
            is CloudCommitResult.Committed -> {
                ensureCurrentOwner(credentials)
                val metadata = CloudSyncMetadata(result.revision, local.fingerprint, nowMillis())
                val readBack = gateway.readDocument(
                    credentials.session,
                    NANFENGJI_CLOUD_APP_ID,
                    NANFENGJI_STRUCTURED_DOCUMENT_ID
                )
                ensureCurrentOwner(credentials)
                check(readBack?.revision == result.revision && readBack.ciphertextSha256 == encrypted.sha256) {
                    "云端回读版本或密文哈希不一致"
                }
                credentialStore.write(credentials.copy(syncMetadata = metadata))
                mutableState.value = CloudSyncState.Ready(
                    email = credentials.session.email,
                    remoteRevision = result.revision,
                    lastSyncedAt = metadata.lastSyncedAt,
                    message = "加密数据已上传并完成回读校验",
                    authMethod = credentials.session.authMethod,
                    displayName = credentials.session.displayName,
                    avatarUrl = credentials.session.avatarUrl
                )
            }
        }
    }

    private suspend fun prepareRemote(
        credentials: StoredCloudCredentials,
        remote: CloudSyncDocument,
        replaceImmediately: Boolean = false
    ) {
        ensureCurrentOwner(credentials)
        mutableState.value = CloudSyncState.Working("正在下载并校验云端数据…")
        val decrypted = NanfengCloudCrypto.decryptPayload(
            EncryptedCloudPayload(remote.ciphertext, remote.nonce, remote.ciphertextSha256, remote.byteSize),
            credentials.vaultKey,
            remote.appId,
            remote.schemaVersion
        )
        val preview = try {
            snapshotBridge.preview(decrypted).also { ensureCurrentOwner(credentials) }
        } catch (error: Exception) {
            decrypted.fill(0)
            throw error
        }
        pendingRemotePayload = decrypted
        pendingRemoteRevision = remote.revision
        if (replaceImmediately || preview.targetIsEmpty) {
            applyRemoteLocked(merge = false)
            return
        }
        mutableState.value = CloudSyncState.RemoteUpdateAvailable(
            credentials.session.email,
            remote.revision,
            preview
        )
    }

    private suspend fun completePendingAccountEntryOrSync() {
        val mode = pendingAccountEntryMode
        if (mode == null) {
            syncNow()
            return
        }
        try {
            when (mode) {
                CloudAccountEntryMode.UPDATE_REMOTE_FROM_LOCAL -> overwriteRemoteWithLocal()
                CloudAccountEntryMode.REPLACE_LOCAL_WITH_REMOTE -> replaceLocalWithRemote()
            }
        } finally {
            clearPendingAccountEntry()
        }
    }

    private suspend fun replaceLocalWithRemote() = syncMutex.withLock { replaceLocalWithRemoteLocked() }

    private suspend fun replaceLocalWithRemoteLocked() {
        clearPendingRemote()
        val stored = credentialStore.read() ?: run {
            mutableState.value = CloudSyncState.SignedOut
            return
        }
        mutableState.value = CloudSyncState.Working("正在读取新账号的云端数据…")
        try {
            val credentials = refreshIfNeeded(stored)
            val remote = gateway.readDocument(
                credentials.session,
                NANFENGJI_CLOUD_APP_ID,
                NANFENGJI_STRUCTURED_DOCUMENT_ID
            ) ?: error("新账号没有可覆盖到本机的云端数据")
            prepareRemote(credentials, remote, replaceImmediately = true)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            ensureCurrentOwner(stored)
            showFailure(error, stored.session.email)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    private suspend fun refreshIfNeeded(credentials: StoredCloudCredentials): StoredCloudCredentials {
        ensureCurrentOwner(credentials)
        if (credentials.session.expiresAtEpochSeconds > nowEpochSeconds() + 60) return credentials
        val refreshed = gateway.refresh(credentials.session)
        ensureCurrentOwner(credentials)
        return credentials.copy(session = refreshed).also(credentialStore::write)
    }

    /** A suspended request must not restore credentials belonging to a logged-out/switched account. */
    private fun ensureCurrentOwner(credentials: StoredCloudCredentials) {
        val current = credentialStore.read()
        try {
            if (current == null || current.session.userId != credentials.session.userId ||
                current.deviceId != credentials.deviceId) {
                throw CancellationException("Cloud account session changed")
            }
        } finally {
            current?.vaultKey?.fill(0)
        }
    }

    private fun initialState(): CloudSyncState {
        if (!gateway.configured) return CloudSyncState.Unconfigured
        val stored = runCatching { credentialStore.read() }.getOrNull() ?: return CloudSyncState.SignedOut
        return try {
            readyState(stored)
        } finally {
            stored.vaultKey.fill(0)
        }
    }

    private fun requirePhoneAuthEnabled(): Boolean {
        if (gateway.phoneAuthEnabled) return true
        mutableState.value = CloudSyncState.Failure(
            "手机号登录暂未开通，请继续使用 Google 登录",
            "phone auth disabled in local configuration"
        )
        return false
    }

    private fun readyState(credentials: StoredCloudCredentials, message: String? = null) = CloudSyncState.Ready(
        email = credentials.session.email,
        remoteRevision = credentials.syncMetadata.remoteRevision,
        lastSyncedAt = credentials.syncMetadata.lastSyncedAt,
        message = message,
        authMethod = credentials.session.authMethod,
        displayName = credentials.session.displayName,
        avatarUrl = credentials.session.avatarUrl,
        phone = credentials.session.phone,
        hasGoogleIdentity = credentials.session.hasGoogleIdentity
    )

    private fun showFailure(error: Throwable, signedInEmail: String? = null) {
        val failure = (error as? CloudGatewayException)?.failure
        val message = when (failure) {
            is CloudGatewayFailure.InvalidInput -> failure.detail
            is CloudGatewayFailure.Authentication -> "账号验证失败，请检查手机号、邮箱、密码或重新登录"
            is CloudGatewayFailure.EmailVerificationRequired -> "账号尚未验证，请完成邮箱或短信验证后重试"
            is CloudGatewayFailure.Network -> "无法连接南枫云，本地记账不受影响；网络恢复后可重试"
            is CloudGatewayFailure.RateLimited -> "请求过于频繁，请稍后再试"
            is CloudGatewayFailure.Server -> "南枫云暂时不可用，本地数据没有丢失"
            is CloudGatewayFailure.Protocol -> failure.detail
            null -> error.message ?: "南枫云操作失败"
        }
        mutableState.value = CloudSyncState.Failure(
            message = message,
            technicalDetail = failure?.detail ?: (error.message ?: error.javaClass.simpleName),
            signedInEmail = signedInEmail
        )
    }

    private fun clearPendingRemote() {
        pendingRemotePayload?.fill(0)
        pendingRemotePayload = null
        pendingRemoteRevision = 0
    }

    private fun clearPendingRecovery() {
        pendingRecoverySession = null
        pendingRecoveryEnvelope = null
    }

    private fun clearPendingAccountEntry() {
        pendingAccountSession = null
        pendingAccountEnvelope = null
        pendingAccountRemote = null
        pendingAccountEntryMode = null
    }

    private fun clearPendingPhonePassword() {
        pendingPhonePassword?.fill('\u0000')
        pendingPhonePassword = null
    }

    private fun clearPendingPhoneLink() {
        pendingPhoneLinkSession = null
    }

    private companion object {
        const val MaxCloudDocumentBytes = 16 * 1024 * 1024
    }
}
