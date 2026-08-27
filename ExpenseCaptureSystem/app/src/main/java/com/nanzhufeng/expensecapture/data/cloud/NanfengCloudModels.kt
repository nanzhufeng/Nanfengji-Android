package com.nanzhufeng.expensecapture.data.cloud

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val NANFENGJI_CLOUD_APP_ID = "nanfengji.android"
const val NANFENGJI_STRUCTURED_DOCUMENT_ID = "structured-state"
const val NANFENGJI_CLOUD_SCHEMA_VERSION = 1

enum class CloudAuthMethod {
    GOOGLE,
    EMAIL_PASSWORD,
    PHONE_PASSWORD,
    PHONE_OTP
}

enum class CloudAccountEntryMode {
    UPDATE_REMOTE_FROM_LOCAL,
    REPLACE_LOCAL_WITH_REMOTE
}

data class CloudSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long,
    val authMethod: CloudAuthMethod = CloudAuthMethod.EMAIL_PASSWORD,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val phone: String? = null,
    val hasGoogleIdentity: Boolean = authMethod == CloudAuthMethod.GOOGLE
)

sealed interface CloudSignUpResult {
    data class AwaitingEmailVerification(val email: String) : CloudSignUpResult
    data class AwaitingPhoneVerification(val phone: String) : CloudSignUpResult
    data class SignedIn(val session: CloudSession) : CloudSignUpResult
}

@Serializable
data class CloudAccountKeyEnvelope(
    @SerialName("user_id") val userId: String,
    @SerialName("key_version") val keyVersion: Int = 1,
    @SerialName("password_wrapped_key") val passwordWrappedKey: String? = null,
    @SerialName("password_salt") val passwordSalt: String? = null,
    @SerialName("password_nonce") val passwordNonce: String? = null,
    @SerialName("recovery_wrapped_key") val recoveryWrappedKey: String,
    @SerialName("recovery_salt") val recoverySalt: String,
    @SerialName("recovery_nonce") val recoveryNonce: String,
    @SerialName("kdf_iterations") val kdfIterations: Int? = null
)

@Serializable
data class CloudSyncDocument(
    @SerialName("user_id") val userId: String,
    @SerialName("app_id") val appId: String,
    @SerialName("document_id") val documentId: String,
    val revision: Long,
    @SerialName("schema_version") val schemaVersion: Int,
    val ciphertext: String,
    val nonce: String,
    @SerialName("ciphertext_sha256") val ciphertextSha256: String,
    @SerialName("byte_size") val byteSize: Int,
    @SerialName("device_id") val deviceId: String,
    @SerialName("updated_at") val updatedAt: String
)

data class CloudDocumentCommit(
    val schemaVersion: Int,
    val ciphertext: String,
    val nonce: String,
    val ciphertextSha256: String,
    val byteSize: Int,
    val deviceId: String
)

sealed interface CloudCommitResult {
    data class Committed(val revision: Long) : CloudCommitResult
    data class Conflict(val remoteRevision: Long) : CloudCommitResult
}

data class CloudSyncMetadata(
    val remoteRevision: Long = 0,
    val localFingerprint: String = "",
    val lastSyncedAt: Long? = null
)

enum class CloudSyncDecision {
    CREATE_REMOTE,
    UPDATE_REMOTE,
    UP_TO_DATE,
    DOWNLOAD_REMOTE,
    CONFLICT
}

sealed interface CloudGatewayFailure {
    val detail: String

    data class InvalidInput(override val detail: String) : CloudGatewayFailure
    data class Authentication(override val detail: String) : CloudGatewayFailure
    data class EmailVerificationRequired(override val detail: String) : CloudGatewayFailure
    data class Network(override val detail: String) : CloudGatewayFailure
    data class RateLimited(override val detail: String) : CloudGatewayFailure
    data class Server(override val detail: String) : CloudGatewayFailure
    data class Protocol(override val detail: String) : CloudGatewayFailure
}

class CloudGatewayException(val failure: CloudGatewayFailure) : Exception(failure.detail)

interface NanfengCloudGateway {
    val configured: Boolean
    val phoneAuthEnabled: Boolean get() = false

    suspend fun signUp(email: String, password: CharArray): CloudSignUpResult
    suspend fun signIn(email: String, password: CharArray): CloudSession
    suspend fun signUpWithPhone(phone: String, password: CharArray): CloudSignUpResult
    suspend fun signInWithPhone(phone: String, password: CharArray): CloudSession
    suspend fun sendPhoneOtp(phone: String)
    suspend fun verifyPhoneOtp(phone: String, code: CharArray): CloudSession
    suspend fun signInWithGoogle(idToken: String, nonce: String): CloudSession
    suspend fun linkGoogleIdentity(session: CloudSession, idToken: String, nonce: String): CloudSession
    suspend fun requestPhoneLink(session: CloudSession, phone: String, password: CharArray?)
    suspend fun verifyPhoneLink(session: CloudSession, phone: String, code: CharArray): CloudSession
    suspend fun refresh(session: CloudSession): CloudSession
    suspend fun signOut(session: CloudSession)
    suspend fun fetchGoogleAvatar(session: CloudSession, avatarUrl: String): ByteArray? = null
    suspend fun readAccountKey(session: CloudSession): CloudAccountKeyEnvelope?
    suspend fun createAccountKey(session: CloudSession, envelope: CloudAccountKeyEnvelope)
    suspend fun updateAccountKey(session: CloudSession, envelope: CloudAccountKeyEnvelope)
    suspend fun readDocument(
        session: CloudSession,
        appId: String,
        documentId: String
    ): CloudSyncDocument?

    suspend fun commitDocument(
        session: CloudSession,
        appId: String,
        documentId: String,
        expectedRevision: Long,
        commit: CloudDocumentCommit
    ): CloudCommitResult
}
