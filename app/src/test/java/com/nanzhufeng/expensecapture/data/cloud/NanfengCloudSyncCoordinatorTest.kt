package com.nanzhufeng.expensecapture.data.cloud

import java.util.Base64
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.launch
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class NanfengCloudSyncCoordinatorTest {
    private val session = CloudSession("user-1", "me@example.com", "access", "refresh", Long.MAX_VALUE)
    private val vaultKey = ByteArray(32) { it.toByte() }

    @Test
    fun `confirmed local overwrite is acknowledged after interrupted readback without repeated conflict`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata(264, "a".repeat(64), 100)))
        val gateway = FakeGateway().apply { remote = document(264, "previous"); corruptReadback = true }
        val bridge = FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "b".repeat(64), 1))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)
        coordinator.overwriteRemoteWithLocal()
        assertTrue(coordinator.state.value is CloudSyncState.Failure)
        assertEquals(264L, store.read()!!.syncMetadata.remoteRevision)
        assertEquals(265L, gateway.remote!!.revision)
        gateway.corruptReadback = false
        coordinator.syncNow()
        assertTrue("matching uploaded content must settle the pending version instead of asking overwrite again",
            coordinator.state.value is CloudSyncState.Ready)
        assertEquals(265L, store.read()!!.syncMetadata.remoteRevision)
        assertEquals("b".repeat(64), store.read()!!.syncMetadata.localFingerprint)
        assertEquals(1, gateway.commitCalls)
        assertEquals(0, bridge.restoreCalls)
        coordinator.syncNow()
        assertTrue(coordinator.state.value is CloudSyncState.Ready)
        assertEquals(1, gateway.commitCalls)
    }

    @Test
    fun `failed readback does not advance last verified sync metadata`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val gateway = FakeGateway().apply { corruptReadback = true }
        val bridge = FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "a".repeat(64), 1))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)
        coordinator.syncNow()
        assertTrue(coordinator.state.value is CloudSyncState.Failure)
        assertEquals(CloudSyncMetadata(), store.read()!!.syncMetadata)
    }

    @Test
    fun `canceled remote preview clears decrypted snapshot`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val gateway = FakeGateway().apply { remote = document(4, "remote") }
        val bridge = FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "a".repeat(64), 0))
        var decrypted: ByteArray? = null
        bridge.beforePreview = { bytes -> decrypted = bytes; throw kotlinx.coroutines.CancellationException("preview canceled") }
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)
        val sync = launch { coordinator.syncNow() }
        sync.join()
        assertTrue(sync.isCancelled)
        assertTrue(requireNotNull(decrypted).all { it == 0.toByte() })
    }

    @Test
    fun `overlapping remote confirmations restore once and retain completed state`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata(4, "a".repeat(64), 100)))
        val gateway = FakeGateway().apply { remote = document(5, "remote") }
        val bridge = FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "a".repeat(64), 1), targetIsEmpty = false)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        bridge.beforeRestore = { entered.complete(Unit); release.await() }
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)
        coordinator.syncNow()
        val first = launch { coordinator.applyRemote(false) }
        entered.await()
        val second = launch { coordinator.applyRemote(false) }
        runCurrent()
        release.complete(Unit)
        first.join(); second.join()
        assertEquals(1, bridge.restoreCalls)
        assertTrue(coordinator.state.value is CloudSyncState.Ready)
        assertEquals(5, store.read()!!.syncMetadata.remoteRevision)
    }

    @Test
    fun `late upload after signout cannot resurrect credentials or signed in state`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val gateway = FakeGateway().apply { beforeCommit = { entered.complete(Unit); release.await() } }
        val bridge = FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "a".repeat(64), 1))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)
        val sync = launch { coordinator.syncNow() }
        entered.await()
        coordinator.signOut()
        release.complete(Unit)
        sync.join()
        org.junit.Assert.assertNull(store.read())
        assertEquals(CloudSyncState.SignedOut, coordinator.state.value)
    }

    @Test
    fun `restored local snapshot plaintext is cleared after metadata update`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val gateway = FakeGateway().apply { remote = document(4, "remote") }
        val bridge = FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "a".repeat(64), 0))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)
        coordinator.syncNow()
        assertEquals(2, bridge.capturedPayloads.size)
        assertTrue(bridge.capturedPayloads.all { bytes -> bytes.all { it == 0.toByte() } })
    }

    @Test
    fun `first sync uploads and verifies committed revision`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val gateway = FakeGateway()
        val bridge = FakeBridge(CloudSnapshotFacts("payload".encodeToByteArray(), "a".repeat(64), 1))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge, nowMillis = { 1234 })

        coordinator.syncNow()

        val ready = coordinator.state.value as CloudSyncState.Ready
        assertEquals(1, ready.remoteRevision)
        assertEquals(1234L, ready.lastSyncedAt)
        assertEquals(1, gateway.commitCalls)
        assertEquals(1, store.read()!!.syncMetadata.remoteRevision)
    }

    @Test
    fun `two sided change stops at conflict without upload`() = runTest {
        val baseline = "a".repeat(64)
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata(2, baseline, 100)))
        val gateway = FakeGateway().apply { remote = document(revision = 3, plaintext = "remote") }
        val bridge = FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "b".repeat(64), 1))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)

        coordinator.syncNow()

        assertTrue(coordinator.state.value is CloudSyncState.Conflict)
        assertEquals(0, gateway.commitCalls)
    }

    @Test
    fun `new empty device automatically restores verified remote`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val gateway = FakeGateway().apply { remote = document(revision = 4, plaintext = "remote") }
        val bridge = FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "c".repeat(64), 0))
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge, nowMillis = { 4567 })

        coordinator.syncNow()

        val state = coordinator.state.value as CloudSyncState.Ready
        assertEquals(4, state.remoteRevision)
        assertEquals(4567L, state.lastSyncedAt)
        assertEquals("云端数据已恢复到本机", state.message)
        assertEquals(1, bridge.restoreCalls)
        assertEquals(0, gateway.commitCalls)
    }

    @Test
    fun `nonempty device still requires confirmation before applying newer remote`() = runTest {
        val baseline = "a".repeat(64)
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata(4, baseline, 100)))
        val gateway = FakeGateway().apply { remote = document(revision = 5, plaintext = "remote") }
        val bridge = FakeBridge(
            CloudSnapshotFacts("local".encodeToByteArray(), baseline, 1),
            targetIsEmpty = false
        )
        val coordinator = NanfengCloudSyncCoordinator(gateway, store, bridge)

        coordinator.syncNow()

        val state = coordinator.state.value as CloudSyncState.RemoteUpdateAvailable
        assertEquals(5, state.revision)
        assertEquals(0, bridge.restoreCalls)
        assertEquals(0, gateway.commitCalls)
    }

    @Test
    fun `signup without session remains awaiting email verification`() = runTest {
        val coordinator = NanfengCloudSyncCoordinator(
            FakeGateway().apply { signUpResult = CloudSignUpResult.AwaitingEmailVerification("me@example.com") },
            MemoryCredentialStore(null),
            FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "d".repeat(64), 0))
        )

        coordinator.signUp("me@example.com", "long-password".toCharArray())

        assertEquals(
            CloudSyncState.AwaitingEmailVerification("me@example.com"),
            coordinator.state.value
        )
    }

    @Test
    fun `phone registration waits for SMS then uses password to create the same encrypted vault`() = runTest {
        val gateway = FakeGateway().apply {
            phoneSignUpResult = CloudSignUpResult.AwaitingPhoneVerification("+8613800138000")
            phoneSession = session.copy(
                email = "+8613800138000",
                phone = "+8613800138000",
                authMethod = CloudAuthMethod.PHONE_PASSWORD
            )
        }
        val coordinator = NanfengCloudSyncCoordinator(
            gateway,
            MemoryCredentialStore(null),
            FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "p".repeat(64), 0))
        )

        coordinator.signUpWithPhone("13800138000", "phone-password".toCharArray())
        assertEquals(
            CloudSyncState.AwaitingPhoneVerification("+8613800138000", isRegistration = true),
            coordinator.state.value
        )

        coordinator.verifyPhoneEntry("+8613800138000", "123456".toCharArray())
        val recovery = coordinator.state.value as CloudSyncState.RecoveryCodeReady
        assertEquals("+8613800138000", recovery.email)
        assertTrue(requireNotNull(gateway.accountKey).passwordWrappedKey != null)
    }

    @Test
    fun `linking Google or phone keeps the existing Supabase user id`() = runTest {
        val gateway = FakeGateway().apply {
            accountKey = CloudAccountKeyEnvelope(
                userId = session.userId,
                recoveryWrappedKey = "recovery",
                recoverySalt = "salt",
                recoveryNonce = "nonce"
            )
        }
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata()))
        val coordinator = NanfengCloudSyncCoordinator(
            gateway,
            store,
            FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "q".repeat(64), 0))
        )

        coordinator.linkGoogleIdentity("id-token", "nonce-with-at-least-thirty-two-characters", null, null)
        assertEquals(session.userId, requireNotNull(store.read()).session.userId)
        assertTrue(requireNotNull(store.read()).session.hasGoogleIdentity)

        coordinator.requestPhoneLink("+8613800138000", null)
        coordinator.verifyPhoneLink("+8613800138000", "123456".toCharArray())
        assertEquals(session.userId, requireNotNull(store.read()).session.userId)
        assertEquals("+8613800138000", requireNotNull(store.read()).session.phone)
    }

    @Test
    fun `recovery code rebinds vault key to current auth password`() = runTest {
        val recoveryCode = "NF-RECOVERY-TEST".toCharArray()
        val oldPassword = "old-password".toCharArray()
        val currentPassword = "new-password".toCharArray()
        val passwordWrapped = NanfengCloudCrypto.wrapVaultKey(
            vaultKey,
            oldPassword,
            NanfengCloudCrypto.PasswordKdfIterations
        )
        val recoveryWrapped = NanfengCloudCrypto.wrapVaultKey(
            vaultKey,
            recoveryCode,
            NanfengCloudCrypto.RecoveryKdfIterations
        )
        val gateway = FakeGateway().apply {
            accountKey = CloudAccountKeyEnvelope(
                userId = session.userId,
                passwordWrappedKey = passwordWrapped.ciphertext,
                passwordSalt = passwordWrapped.salt,
                passwordNonce = passwordWrapped.nonce,
                recoveryWrappedKey = recoveryWrapped.ciphertext,
                recoverySalt = recoveryWrapped.salt,
                recoveryNonce = recoveryWrapped.nonce,
                kdfIterations = passwordWrapped.iterations
            )
        }
        val store = MemoryCredentialStore(null)
        val coordinator = NanfengCloudSyncCoordinator(
            gateway,
            store,
            FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "d".repeat(64), 0))
        )

        coordinator.signIn(session.email, currentPassword)
        assertTrue(coordinator.state.value is CloudSyncState.RecoveryCodeRequired)

        coordinator.recoverWithCode(recoveryCode, currentPassword)

        assertTrue(coordinator.state.value is CloudSyncState.Ready)
        val updated = requireNotNull(gateway.updatedAccountKey)
        val recovered = NanfengCloudCrypto.unwrapVaultKey(
            WrappedCloudSecret(
                checkNotNull(updated.passwordWrappedKey),
                checkNotNull(updated.passwordSalt),
                checkNotNull(updated.passwordNonce),
                checkNotNull(updated.kdfIterations)
            ),
            currentPassword
        )
        assertTrue(vaultKey.contentEquals(recovered))
        recovered.fill(0)
        oldPassword.fill('\u0000')
        currentPassword.fill('\u0000')
        recoveryCode.fill('\u0000')
    }

    @Test
    fun `google login uses recovery wrapper instead of storing a provider token or password wrapper`() = runTest {
        val gateway = FakeGateway()
        val store = MemoryCredentialStore(null)
        val bridge = FakeBridge(CloudSnapshotFacts("empty".encodeToByteArray(), "e".repeat(64), 0))
        val coordinator = NanfengCloudSyncCoordinator(
            gateway,
            store,
            bridge
        )

        coordinator.signInWithGoogle("google-id-token", "nonce-with-at-least-thirty-two-characters")

        val firstChoice = coordinator.state.value as CloudSyncState.AccountEntryChoice
        assertEquals(null, firstChoice.remoteRevision)
        coordinator.continueGoogleAccountEntry(CloudAccountEntryMode.UPDATE_REMOTE_FROM_LOCAL)
        val recoveryState = coordinator.state.value as CloudSyncState.RecoveryCodeReady
        val envelope = requireNotNull(gateway.accountKey)
        assertEquals(null, envelope.passwordWrappedKey)
        assertEquals(null, envelope.passwordSalt)
        assertEquals(null, envelope.passwordNonce)
        assertEquals(null, envelope.kdfIterations)

        coordinator.dismissRecoveryCode()
        assertEquals(1, gateway.commitCalls)
        coordinator.signOut()
        coordinator.signInWithGoogle("next-google-id-token", "another-nonce-with-at-least-thirty-two")
        val returningChoice = coordinator.state.value as CloudSyncState.AccountEntryChoice
        assertEquals(1L, returningChoice.remoteRevision)
        coordinator.continueGoogleAccountEntry(CloudAccountEntryMode.REPLACE_LOCAL_WITH_REMOTE)
        val required = coordinator.state.value as CloudSyncState.RecoveryCodeRequired
        assertEquals(CloudAuthMethod.GOOGLE, required.authMethod)

        val recoverySecret = recoveryState.recoveryCode.toCharArray()
        coordinator.recoverWithCode(recoverySecret, currentPassword = null)

        val ready = coordinator.state.value as CloudSyncState.Ready
        assertEquals(1, ready.remoteRevision)
        assertEquals(1, bridge.restoreCalls)
        assertEquals(CloudAuthMethod.GOOGLE, requireNotNull(store.read()).session.authMethod)
        recoverySecret.fill('\u0000')
    }

    @Test
    fun `cancelling a different Google account keeps the current account and local credentials`() = runTest {
        val store = MemoryCredentialStore(credentials(CloudSyncMetadata(1, "a".repeat(64), 10)))
        val gateway = FakeGateway().apply {
            googleSession = session.copy(
                userId = "user-2",
                email = "other@example.com",
                authMethod = CloudAuthMethod.GOOGLE
            )
        }
        val coordinator = NanfengCloudSyncCoordinator(
            gateway,
            store,
            FakeBridge(CloudSnapshotFacts("local".encodeToByteArray(), "a".repeat(64), 1))
        )

        coordinator.signInWithGoogle("google-id-token", "nonce-with-at-least-thirty-two-characters")
        val choice = coordinator.state.value as CloudSyncState.AccountEntryChoice
        assertEquals("other@example.com", choice.email)

        coordinator.cancelGoogleAccountEntry()

        assertEquals(session.userId, requireNotNull(store.read()).session.userId)
        assertEquals(session.email, (coordinator.state.value as CloudSyncState.Ready).email)
    }

    private fun credentials(metadata: CloudSyncMetadata) = StoredCloudCredentials(
        session = session,
        vaultKey = vaultKey.copyOf(),
        deviceId = "00000000-0000-0000-0000-000000000001",
        syncMetadata = metadata
    )

    private fun document(revision: Long, plaintext: String): CloudSyncDocument {
        val encrypted = NanfengCloudCrypto.encryptPayload(
            plaintext.encodeToByteArray(),
            vaultKey,
            NANFENGJI_CLOUD_APP_ID,
            NANFENGJI_CLOUD_SCHEMA_VERSION
        )
        val bytes = Base64.getUrlDecoder().decode(encrypted.ciphertext)
        return CloudSyncDocument(
            userId = session.userId,
            appId = NANFENGJI_CLOUD_APP_ID,
            documentId = NANFENGJI_STRUCTURED_DOCUMENT_ID,
            revision = revision,
            schemaVersion = NANFENGJI_CLOUD_SCHEMA_VERSION,
            ciphertext = encrypted.ciphertext,
            nonce = encrypted.nonce,
            ciphertextSha256 = encrypted.sha256,
            byteSize = bytes.size,
            deviceId = "00000000-0000-0000-0000-000000000002",
            updatedAt = "2026-08-09T00:00:00Z"
        ).also { bytes.fill(0) }
    }

    private class MemoryCredentialStore(initial: StoredCloudCredentials?) : NanfengCloudCredentialStore {
        private var value = initial?.deepCopy()
        override fun read(): StoredCloudCredentials? = value?.deepCopy()
        override fun write(credentials: StoredCloudCredentials) {
            value?.vaultKey?.fill(0)
            value = credentials.deepCopy()
        }
        override fun clear() {
            value?.vaultKey?.fill(0)
            value = null
        }
        private fun StoredCloudCredentials.deepCopy() = copy(vaultKey = vaultKey.copyOf())
    }

    private class FakeBridge(
        private val facts: CloudSnapshotFacts,
        private val targetIsEmpty: Boolean = true
    ) : NanfengCloudSnapshotBridge {
        var restoreCalls = 0
        val capturedPayloads = mutableListOf<ByteArray>()
        var beforePreview: suspend (ByteArray) -> Unit = {}
        var beforeRestore: suspend () -> Unit = {}
        override suspend fun capture() = facts.copy(payload = facts.payload.copyOf().also(capturedPayloads::add))
        override suspend fun fingerprint(payload: ByteArray) =
            if (payload.contentEquals(facts.payload)) facts.fingerprint else NanfengCloudCrypto.sha256(payload)
        override suspend fun preview(payload: ByteArray): CloudRemotePreview {
            beforePreview(payload)
            return CloudRemotePreview(
            targetIsEmpty = targetIsEmpty,
            counts = mapOf("expenses" to 7),
            canMerge = false
            )
        }
        override suspend fun restore(payload: ByteArray, merge: Boolean): CloudRemoteRestoreResult {
            restoreCalls++
            beforeRestore()
            return CloudRemoteRestoreResult.Success(mapOf("expenses" to 7), 0)
        }
    }

    private inner class FakeGateway : NanfengCloudGateway {
        override val configured = true
        override val phoneAuthEnabled = true
        var remote: CloudSyncDocument? = null
        var commitCalls = 0
        var beforeCommit: suspend () -> Unit = {}
        var corruptReadback = false
        var signUpResult: CloudSignUpResult = CloudSignUpResult.AwaitingEmailVerification(session.email)
        var phoneSignUpResult: CloudSignUpResult = CloudSignUpResult.AwaitingPhoneVerification("+8613800138000")
        var googleSession: CloudSession = session.copy(authMethod = CloudAuthMethod.GOOGLE)
        var phoneSession: CloudSession = session.copy(
            email = "+8613800138000",
            phone = "+8613800138000",
            authMethod = CloudAuthMethod.PHONE_PASSWORD
        )
        var accountKey: CloudAccountKeyEnvelope? = null
        var updatedAccountKey: CloudAccountKeyEnvelope? = null

        override suspend fun signUp(email: String, password: CharArray) = signUpResult
        override suspend fun signIn(email: String, password: CharArray) = session
        override suspend fun signUpWithPhone(phone: String, password: CharArray) = phoneSignUpResult
        override suspend fun signInWithPhone(phone: String, password: CharArray) =
            phoneSession
        override suspend fun sendPhoneOtp(phone: String) = Unit
        override suspend fun verifyPhoneOtp(phone: String, code: CharArray) =
            phoneSession.copy(authMethod = CloudAuthMethod.PHONE_OTP)
        override suspend fun signInWithGoogle(idToken: String, nonce: String) =
            googleSession
        override suspend fun linkGoogleIdentity(session: CloudSession, idToken: String, nonce: String) =
            session.copy(hasGoogleIdentity = true)
        override suspend fun requestPhoneLink(session: CloudSession, phone: String, password: CharArray?) = Unit
        override suspend fun verifyPhoneLink(session: CloudSession, phone: String, code: CharArray) =
            session.copy(phone = phone)
        override suspend fun refresh(session: CloudSession) = session
        override suspend fun signOut(session: CloudSession) = Unit
        override suspend fun readAccountKey(session: CloudSession): CloudAccountKeyEnvelope? = accountKey
        override suspend fun createAccountKey(session: CloudSession, envelope: CloudAccountKeyEnvelope) {
            accountKey = envelope
        }
        override suspend fun updateAccountKey(session: CloudSession, envelope: CloudAccountKeyEnvelope) {
            accountKey = envelope
            updatedAccountKey = envelope
        }
        override suspend fun readDocument(session: CloudSession, appId: String, documentId: String) =
            remote?.let { if (corruptReadback && commitCalls > 0) it.copy(ciphertextSha256 = "0".repeat(64)) else it }
        override suspend fun commitDocument(
            session: CloudSession,
            appId: String,
            documentId: String,
            expectedRevision: Long,
            commit: CloudDocumentCommit
        ): CloudCommitResult {
            beforeCommit()
            commitCalls++
            val revision = expectedRevision + 1
            remote = CloudSyncDocument(
                userId = session.userId,
                appId = appId,
                documentId = documentId,
                revision = revision,
                schemaVersion = commit.schemaVersion,
                ciphertext = commit.ciphertext,
                nonce = commit.nonce,
                ciphertextSha256 = commit.ciphertextSha256,
                byteSize = commit.byteSize,
                deviceId = commit.deviceId,
                updatedAt = "2026-08-09T00:00:00Z"
            )
            return CloudCommitResult.Committed(revision)
        }
    }
}
