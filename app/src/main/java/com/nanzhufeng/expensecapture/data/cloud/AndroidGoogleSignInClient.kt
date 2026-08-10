package com.nanzhufeng.expensecapture.data.cloud

import android.content.Context
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom

data class GoogleIdentityToken(
    val idToken: String,
    val rawNonce: String,
    val displayName: String? = null,
    val avatarUrl: String? = null
)

sealed interface GoogleSignInLaunchResult {
    data class Success(val token: GoogleIdentityToken) : GoogleSignInLaunchResult
    data object Cancelled : GoogleSignInLaunchResult
    data class Failure(val message: String, val technicalDetail: String) : GoogleSignInLaunchResult
}

interface NanfengGoogleSignInClient {
    val configured: Boolean
    suspend fun signIn(activityContext: Context): GoogleSignInLaunchResult
    suspend fun clearCredentialState()
}

class AndroidGoogleSignInClient(
    context: Context,
    private val serverClientId: String
) : NanfengGoogleSignInClient {
    private val credentialManager = CredentialManager.create(context.applicationContext)

    override val configured: Boolean
        get() = serverClientId.trim().endsWith(".apps.googleusercontent.com")

    override suspend fun signIn(activityContext: Context): GoogleSignInLaunchResult {
        if (!configured) return GoogleSignInLaunchResult.Failure(
            "Google 登录尚未配置，可暂时使用邮箱登录",
            "missing Google web server client ID"
        )
        val rawNonce = secureNonce()
        val hashedNonce = rawNonce.sha256Hex()
        return try {
            val option = GetSignInWithGoogleOption.Builder(serverClientId.trim())
                .setNonce(hashedNonce)
                .build()
            val response = credentialManager.getCredential(
                context = activityContext,
                request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
            )
            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                GoogleSignInLaunchResult.Failure(
                    "Google 没有返回可验证的账号凭据",
                    "unexpected credential type: ${credential.type}"
                )
            } else {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInLaunchResult.Success(
                    GoogleIdentityToken(
                        idToken = google.idToken,
                        rawNonce = rawNonce,
                        displayName = google.displayName?.trim()?.takeIf(String::isNotBlank),
                        avatarUrl = google.profilePictureUri
                            ?.takeIf { it.scheme == "https" && !it.host.isNullOrBlank() }
                            ?.toString()
                    )
                )
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInLaunchResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInLaunchResult.Failure(
                "设备上没有可用的 Google 账号，可先添加账号或使用邮箱登录",
                "no Google credential available"
            )
        } catch (error: GetCredentialException) {
            GoogleSignInLaunchResult.Failure(
                "无法打开 Google 登录，请稍后重试或使用邮箱登录",
                error.type
            )
        } catch (error: Exception) {
            GoogleSignInLaunchResult.Failure(
                "Google 登录凭据无法识别，请更新 Google Play 服务后重试",
                error.javaClass.simpleName
            )
        }
    }

    override suspend fun clearCredentialState() {
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
    }

    private fun secureNonce(): String {
        val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
        } finally {
            bytes.fill(0)
        }
    }

    private fun String.sha256Hex(): String {
        val bytes = encodeToByteArray()
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            try {
                digest.joinToString("") { "%02x".format(it) }
            } finally {
                digest.fill(0)
            }
        } finally {
            bytes.fill(0)
        }
    }
}
