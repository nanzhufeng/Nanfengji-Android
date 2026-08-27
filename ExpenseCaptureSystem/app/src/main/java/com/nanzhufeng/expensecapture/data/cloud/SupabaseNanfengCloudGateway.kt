package com.nanzhufeng.expensecapture.data.cloud

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class SupabaseCloudConfig(
    val url: String,
    val publishableKey: String,
    val phoneAuthEnabled: Boolean = false
) {
    val configured: Boolean
        get() = runCatching {
            val uri = URI(url)
            uri.scheme == "https" && !uri.host.isNullOrBlank() && publishableKey.isNotBlank()
        }.getOrDefault(false)

    val normalizedUrl: String
        get() = url.trim().removeSuffix("/")
}

internal data class CloudIdentityProfile(
    val displayName: String?,
    val avatarUrl: String?
)

internal fun JsonObject.cloudIdentityProfile(): CloudIdentityProfile {
    val metadata = this["user_metadata"]?.jsonObject
    fun metadataValue(key: String): String? =
        metadata?.get(key)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
    return CloudIdentityProfile(
        displayName = metadataValue("full_name") ?: metadataValue("name"),
        avatarUrl = metadataValue("avatar_url") ?: metadataValue("picture")
    )
}

class SupabaseNanfengCloudGateway(
    private val config: SupabaseCloudConfig,
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
    private val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
) : NanfengCloudGateway {
    override val configured: Boolean
        get() = config.configured

    override val phoneAuthEnabled: Boolean
        get() = configured && config.phoneAuthEnabled

    override suspend fun signUp(email: String, password: CharArray): CloudSignUpResult {
        validateCredentials(email, password)
        val response = request(
            method = "POST",
            path = "/auth/v1/signup",
            body = buildJsonObject {
                put("email", email.trim())
                put("password", password.concatToString())
            }
        )
        val session = response.sessionOrNull(email.trim())
        return session?.let(CloudSignUpResult::SignedIn)
            ?: CloudSignUpResult.AwaitingEmailVerification(email.trim())
    }

    override suspend fun signIn(email: String, password: CharArray): CloudSession {
        validateCredentials(email, password)
        return request(
            method = "POST",
            path = "/auth/v1/token?grant_type=password",
            body = buildJsonObject {
                put("email", email.trim())
                put("password", password.concatToString())
            }
        ).requireSession(email.trim(), CloudAuthMethod.EMAIL_PASSWORD)
    }

    override suspend fun signUpWithPhone(phone: String, password: CharArray): CloudSignUpResult {
        val normalizedPhone = normalizePhone(phone)
        validatePassword(password)
        val response = request(
            method = "POST",
            path = "/auth/v1/signup",
            body = buildJsonObject {
                put("phone", normalizedPhone)
                put("password", password.concatToString())
            }
        )
        val session = response.sessionOrNull(normalizedPhone, CloudAuthMethod.PHONE_PASSWORD)
        return session?.let(CloudSignUpResult::SignedIn)
            ?: CloudSignUpResult.AwaitingPhoneVerification(normalizedPhone)
    }

    override suspend fun signInWithPhone(phone: String, password: CharArray): CloudSession {
        val normalizedPhone = normalizePhone(phone)
        validatePassword(password)
        return request(
            method = "POST",
            path = "/auth/v1/token?grant_type=password",
            body = buildJsonObject {
                put("phone", normalizedPhone)
                put("password", password.concatToString())
            }
        ).requireSession(normalizedPhone, CloudAuthMethod.PHONE_PASSWORD)
    }

    override suspend fun sendPhoneOtp(phone: String) {
        val normalizedPhone = normalizePhone(phone)
        request(
            method = "POST",
            path = "/auth/v1/otp",
            body = buildJsonObject {
                put("phone", normalizedPhone)
                put("should_create_user", false)
            },
            allowEmpty = true
        )
    }

    override suspend fun verifyPhoneOtp(phone: String, code: CharArray): CloudSession {
        val normalizedPhone = normalizePhone(phone)
        validateOtp(code)
        return request(
            method = "POST",
            path = "/auth/v1/verify",
            body = buildJsonObject {
                put("phone", normalizedPhone)
                put("token", code.concatToString())
                put("type", "sms")
            }
        ).requireSession(normalizedPhone, CloudAuthMethod.PHONE_OTP)
    }

    override suspend fun signInWithGoogle(idToken: String, nonce: String): CloudSession {
        if (idToken.isBlank() || nonce.length < 32) throw CloudGatewayException(
            CloudGatewayFailure.InvalidInput("Google 登录凭据无效，请重新选择账号")
        )
        return request(
            method = "POST",
            path = "/auth/v1/token?grant_type=id_token",
            body = buildJsonObject {
                put("provider", "google")
                put("id_token", idToken)
                put("nonce", nonce)
            }
        ).requireSession("", CloudAuthMethod.GOOGLE)
    }

    override suspend fun linkGoogleIdentity(
        session: CloudSession,
        idToken: String,
        nonce: String
    ): CloudSession {
        if (idToken.isBlank() || nonce.length < 32) throw CloudGatewayException(
            CloudGatewayFailure.InvalidInput("Google 绑定凭据无效，请重新选择账号")
        )
        return request(
            method = "POST",
            path = "/auth/v1/token?grant_type=id_token",
            session = session,
            body = buildJsonObject {
                put("provider", "google")
                put("id_token", idToken)
                put("nonce", nonce)
                put("link_identity", true)
            }
        ).requireSession(session.email, session.authMethod).copy(
            hasGoogleIdentity = true
        )
    }

    override suspend fun requestPhoneLink(session: CloudSession, phone: String, password: CharArray?) {
        val normalizedPhone = normalizePhone(phone)
        password?.let(::validatePassword)
        request(
            method = "PUT",
            path = "/auth/v1/user",
            session = session,
            body = buildJsonObject {
                put("phone", normalizedPhone)
                password?.let { put("password", it.concatToString()) }
            },
            allowEmpty = true
        )
    }

    override suspend fun verifyPhoneLink(
        session: CloudSession,
        phone: String,
        code: CharArray
    ): CloudSession {
        val normalizedPhone = normalizePhone(phone)
        validateOtp(code)
        return request(
            method = "POST",
            path = "/auth/v1/verify",
            session = session,
            body = buildJsonObject {
                put("phone", normalizedPhone)
                put("token", code.concatToString())
                put("type", "phone_change")
            }
        ).requireSession(session.email, session.authMethod).copy(phone = normalizedPhone)
    }

    override suspend fun refresh(session: CloudSession): CloudSession = request(
        method = "POST",
        path = "/auth/v1/token?grant_type=refresh_token",
        body = buildJsonObject { put("refresh_token", session.refreshToken) }
    ).requireSession(session.email, session.authMethod).let { refreshed ->
        refreshed.copy(
            displayName = refreshed.displayName ?: session.displayName,
            avatarUrl = refreshed.avatarUrl ?: session.avatarUrl
        )
    }

    override suspend fun signOut(session: CloudSession) {
        request("POST", "/auth/v1/logout", JsonObject(emptyMap()), session, allowEmpty = true)
    }

    override suspend fun fetchGoogleAvatar(session: CloudSession, avatarUrl: String): ByteArray? =
        withContext(Dispatchers.IO) {
            if (!configured || !isAllowedGoogleAvatarUrl(avatarUrl)) return@withContext null
            val connection = (
                URI(config.normalizedUrl + "/functions/v1/google-avatar")
                    .toURL()
                    .openConnection() as HttpURLConnection
                )
            try {
                val body = json.encodeToString(
                    JsonObject.serializer(),
                    buildJsonObject { put("url", avatarUrl.trim()) }
                ).encodeToByteArray()
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.doOutput = true
                connection.setRequestProperty("apikey", config.publishableKey)
                connection.setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                connection.setRequestProperty("Accept", "image/*")
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
                body.fill(0)
                if (connection.responseCode !in 200..299 ||
                    connection.contentType?.startsWith("image/") != true ||
                    connection.contentLengthLong > MaxResponseBytes
                ) return@withContext null
                connection.inputStream.use { input ->
                    input.readAtMost(MaxResponseBytes + 1)
                        .takeIf { it.size <= MaxResponseBytes }
                }
            } catch (_: IOException) {
                null
            } finally {
                connection.disconnect()
            }
        }

    override suspend fun readAccountKey(session: CloudSession): CloudAccountKeyEnvelope? {
        val response = request(
            "GET",
            "/rest/v1/nanfeng_account_keys?user_id=eq.${encode(session.userId)}&select=*",
            session = session
        )
        return response.firstObjectOrNull()?.let {
            json.decodeFromJsonElement(CloudAccountKeyEnvelope.serializer(), it)
        }
    }

    override suspend fun createAccountKey(session: CloudSession, envelope: CloudAccountKeyEnvelope) {
        require(envelope.userId == session.userId) { "账号密钥所有者不匹配" }
        request(
            method = "POST",
            path = "/rest/v1/nanfeng_account_keys",
            body = json.encodeToJsonElement(CloudAccountKeyEnvelope.serializer(), envelope).jsonObject,
            session = session,
            prefer = "return=minimal",
            allowEmpty = true
        )
    }

    override suspend fun updateAccountKey(session: CloudSession, envelope: CloudAccountKeyEnvelope) {
        require(envelope.userId == session.userId) { "账号密钥所有者不匹配" }
        request(
            method = "PATCH",
            path = "/rest/v1/nanfeng_account_keys?user_id=eq.${encode(session.userId)}",
            body = json.encodeToJsonElement(CloudAccountKeyEnvelope.serializer(), envelope).jsonObject,
            session = session,
            prefer = "return=minimal",
            allowEmpty = true
        )
    }

    override suspend fun readDocument(
        session: CloudSession,
        appId: String,
        documentId: String
    ): CloudSyncDocument? {
        val response = request(
            "GET",
            "/rest/v1/nanfeng_sync_documents" +
                "?app_id=eq.${encode(appId)}&document_id=eq.${encode(documentId)}&select=*",
            session = session
        )
        return response.firstObjectOrNull()?.let {
            json.decodeFromJsonElement(CloudSyncDocument.serializer(), it)
        }
    }

    override suspend fun commitDocument(
        session: CloudSession,
        appId: String,
        documentId: String,
        expectedRevision: Long,
        commit: CloudDocumentCommit
    ): CloudCommitResult {
        val response = request(
            method = "POST",
            path = "/rest/v1/rpc/nanfeng_commit_sync_document",
            body = buildJsonObject {
                put("p_app_id", appId)
                put("p_document_id", documentId)
                put("p_expected_revision", expectedRevision)
                put("p_schema_version", commit.schemaVersion)
                put("p_ciphertext", commit.ciphertext)
                put("p_nonce", commit.nonce)
                put("p_ciphertext_sha256", commit.ciphertextSha256)
                put("p_byte_size", commit.byteSize)
                put("p_device_id", commit.deviceId)
            },
            session = session
        ).firstObjectOrNull() ?: throw protocol("云端提交没有返回版本结果")
        val outcome = response.string("outcome")
        return when (outcome) {
            "committed" -> CloudCommitResult.Committed(response.long("committed_revision"))
            "conflict" -> CloudCommitResult.Conflict(response.long("remote_revision"))
            else -> throw protocol("云端返回了未知提交状态")
        }
    }

    private suspend fun request(
        method: String,
        path: String,
        body: JsonObject? = null,
        session: CloudSession? = null,
        prefer: String? = null,
        allowEmpty: Boolean = false
    ): JsonElement = withContext(Dispatchers.IO) {
        if (!configured) throw CloudGatewayException(
            CloudGatewayFailure.Protocol("南枫云尚未部署，当前版本不能登录或同步")
        )
        val connection = (URI(config.normalizedUrl + path).toURL().openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("apikey", config.publishableKey)
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${session?.accessToken ?: config.publishableKey}"
            )
            connection.setRequestProperty("Accept", "application/json")
            if (prefer != null) connection.setRequestProperty("Prefer", prefer)
            if (body != null) {
                val bytes = json.encodeToString(JsonObject.serializer(), body).encodeToByteArray()
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
                bytes.fill(0)
            }
            val status = connection.responseCode
            val responseBytes = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.use { input -> input.readAtMost(MaxResponseBytes + 1) }
                ?: byteArrayOf()
            if (responseBytes.size > MaxResponseBytes) throw protocol("云服务返回内容超过安全上限")
            val responseText = responseBytes.toString(Charsets.UTF_8)
            responseBytes.fill(0)
            if (status !in 200..299) throw failure(status, responseText)
            if (responseText.isBlank()) {
                if (allowEmpty) JsonNull else throw protocol("云服务返回了空结果")
            } else {
                runCatching { json.parseToJsonElement(responseText) }
                    .getOrElse { throw protocol("云服务返回格式无法识别") }
            }
        } catch (error: CloudGatewayException) {
            throw error
        } catch (error: IOException) {
            throw CloudGatewayException(CloudGatewayFailure.Network(error.message ?: "网络连接失败"))
        } finally {
            connection.disconnect()
        }
    }

    private fun failure(status: Int, response: String): CloudGatewayException {
        val detail = runCatching {
            val obj = json.parseToJsonElement(response).jsonObject
            listOf("msg", "message", "error_description", "error")
                .firstNotNullOfOrNull { obj[it]?.jsonPrimitive?.contentOrNull }
        }.getOrNull().orEmpty()
        val safeDetail = detail.take(240).ifBlank { "HTTP $status" }
        val failure = when (status) {
            400, 401, 403 -> CloudGatewayFailure.Authentication(safeDetail)
            409, 422 -> CloudGatewayFailure.InvalidInput(safeDetail)
            429 -> CloudGatewayFailure.RateLimited(safeDetail)
            in 500..599 -> CloudGatewayFailure.Server(safeDetail)
            else -> CloudGatewayFailure.Protocol(safeDetail)
        }
        return CloudGatewayException(failure)
    }

    private fun JsonElement.sessionOrNull(
        fallbackEmail: String,
        fallbackAuthMethod: CloudAuthMethod = CloudAuthMethod.EMAIL_PASSWORD
    ): CloudSession? {
        val obj = jsonObject
        val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull ?: return null
        val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: return null
        val user = obj["user"]?.jsonObject ?: obj
        val userId = user["id"]?.jsonPrimitive?.contentOrNull ?: throw protocol("登录结果缺少账号 ID")
        val phone = user["phone"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
        val email = user["email"]?.jsonPrimitive?.contentOrNull ?: phone ?: fallbackEmail
        val expiresAt = obj["expires_at"]?.jsonPrimitive?.longOrNull
            ?: (nowEpochSeconds() + (obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L))
        val providers = user["app_metadata"]?.jsonObject?.get("providers")
            ?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet().orEmpty()
        val profile = user.cloudIdentityProfile()
        return CloudSession(
            userId = userId,
            email = email,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochSeconds = expiresAt,
            authMethod = fallbackAuthMethod,
            displayName = profile.displayName,
            avatarUrl = profile.avatarUrl,
            phone = phone,
            hasGoogleIdentity = "google" in providers || fallbackAuthMethod == CloudAuthMethod.GOOGLE
        )
    }

    private fun JsonElement.requireSession(
        fallbackEmail: String,
        fallbackAuthMethod: CloudAuthMethod = CloudAuthMethod.EMAIL_PASSWORD
    ): CloudSession =
        sessionOrNull(fallbackEmail, fallbackAuthMethod) ?: throw CloudGatewayException(
            CloudGatewayFailure.EmailVerificationRequired("邮箱尚未验证，请先完成验证后再登录")
        )

    private fun JsonElement.firstObjectOrNull(): JsonObject? = when (this) {
        is JsonArray -> firstOrNull()?.jsonObject
        is JsonObject -> this
        JsonNull -> null
        else -> null
    }

    private fun JsonObject.string(key: String): String = this[key]?.jsonPrimitive?.contentOrNull
        ?: throw protocol("云端结果缺少 $key")

    private fun JsonObject.long(key: String): Long = this[key]?.jsonPrimitive?.longOrNull
        ?: throw protocol("云端结果缺少 $key")

    private fun validateCredentials(email: String, password: CharArray) {
        if (!EmailPattern.matches(email.trim())) throw CloudGatewayException(
            CloudGatewayFailure.InvalidInput("请输入有效邮箱地址")
        )
        validatePassword(password)
    }

    private fun validatePassword(password: CharArray) {
        if (password.size < 10) throw CloudGatewayException(
            CloudGatewayFailure.InvalidInput("密码至少需要 10 个字符")
        )
    }

    private fun validateOtp(code: CharArray) {
        if (code.size !in 6..10 || !code.all(Char::isDigit)) throw CloudGatewayException(
            CloudGatewayFailure.InvalidInput("请输入短信中的 6 位验证码")
        )
    }

    private fun normalizePhone(value: String): String {
        val compact = value.trim().replace(" ", "").replace("-", "")
        val normalized = when {
            compact.matches(ChinaMobilePattern) -> "+86$compact"
            compact.matches(E164Pattern) -> compact
            else -> null
        }
        return normalized ?: throw CloudGatewayException(
            CloudGatewayFailure.InvalidInput("请输入中国大陆 11 位手机号，或以 + 开头的国际号码")
        )
    }

    private fun protocol(detail: String) = CloudGatewayException(CloudGatewayFailure.Protocol(detail))
    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun isAllowedGoogleAvatarUrl(value: String): Boolean = runCatching {
        val uri = URI(value.trim())
        uri.scheme == "https" && uri.host?.lowercase()?.let { host ->
            host == "googleusercontent.com" || host.endsWith(".googleusercontent.com")
        } == true
    }.getOrDefault(false)

    private companion object {
        const val MaxResponseBytes = 2 * 1024 * 1024
        val EmailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val ChinaMobilePattern = Regex("^1[3-9]\\d{9}$")
        val E164Pattern = Regex("^\\+[1-9]\\d{7,14}$")
    }
}
