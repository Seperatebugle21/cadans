package app.cadans.sync

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Address and public key of the Supabase project. Without it the app simply runs offline. */
data class CloudConfig(val url: String, val publicKey: String) {
    companion object {
        fun orNull(url: String?, publicKey: String?): CloudConfig? =
            if (url.isNullOrBlank() || publicKey.isNullOrBlank() || !url.startsWith("http")) null else CloudConfig(url.trimEnd('/'), publicKey)
    }
}

enum class CloudProblem { Offline, WrongCredentials, WrongCode, EmailNotConfirmed, EmailTaken, WeakPassword, SignedOut, TooManyRequests, StorageFull, Server, Suspended, WrongGroup, UnknownFriendCode, TooOften, FilesLeft, NotUnder18 }

/** What a code from an e-mail is for. */
enum class CodePurpose(internal val type: String) { ConfirmEmail("signup"), NewPassword("recovery") }

class CloudException(val problem: CloudProblem, detail: String = "") : Exception("$problem $detail".trim())

@Serializable
data class Session(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    val user: SessionUser,
    val expiresAtMs: Long = 0,
)

@Serializable
data class SessionUser(val id: String, val email: String? = null)

@Serializable
data class CloudItem(val key: String, val clock: String, val body: String, val seq: Long = 0)

@Serializable
data class KeyEnvelope(val salt: String, val rounds: Int, val wrapped: String)

@Serializable
data class CloudDevice(val id: String, val name: String, val platform: String, @SerialName("last_seen") val lastSeen: String? = null)

/** Thin client for the Supabase HTTP API. Holds the session and renews it when needed. */
class Cloud(private val config: CloudConfig, engine: HttpClientEngine, private val secrets: SecretStore, private val nowMs: () -> Long) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val http = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 10_000
        }
        expectSuccess = false
    }
    private val renewing = kotlinx.coroutines.sync.Mutex()

    var session: Session? = secrets.read(SESSION)?.let { runCatching { json.decodeFromString<Session>(it) }.getOrNull() }
        private set

    /** Returns false when the address still has to be confirmed by e-mail, which is written in [language]. */
    @Throws(Exception::class)
    suspend fun signUp(email: String, password: String, language: String): Boolean {
        val about = JsonObject(mapOf("language" to JsonPrimitive(language)))
        val request = JsonObject(mapOf("email" to JsonPrimitive(email.trim()), "password" to JsonPrimitive(password), "data" to about))
        val response = send(HttpMethod.Post, "auth/v1/signup", request)
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        if ("access_token" !in body) return false
        keep(json.decodeFromJsonElement(Session.serializer(), body))
        return true
    }

    @Throws(Exception::class)
    suspend fun signIn(email: String, password: String) =
        keep(send(HttpMethod.Post, "auth/v1/token?grant_type=password", mapOf("email" to email.trim(), "password" to password)).body())

    /** [provider] is "apple" or "google"; [idToken] comes from the platform's own sign-in sheet. */
    @Throws(Exception::class)
    suspend fun signInWithToken(provider: String, idToken: String, nonce: String?) =
        keep(send(HttpMethod.Post, "auth/v1/token?grant_type=id_token", buildMap { put("provider", provider); put("id_token", idToken); nonce?.let { put("nonce", it) } }).body())

    @Throws(Exception::class)
    suspend fun requestPasswordReset(email: String) {
        send(HttpMethod.Post, "auth/v1/recover", mapOf("email" to email.trim()))
    }

    @Throws(Exception::class)
    suspend fun sendConfirmationAgain(email: String) {
        send(HttpMethod.Post, "auth/v1/resend", mapOf("type" to "signup", "email" to email.trim()))
    }

    /** Signs in with a code from an e-mail. A code works once. */
    @Throws(Exception::class)
    suspend fun signInWithCode(email: String, code: String, purpose: CodePurpose) =
        keep(send(HttpMethod.Post, "auth/v1/verify", mapOf("type" to purpose.type, "email" to email.trim(), "token" to code)).body())

    @Throws(Exception::class)
    suspend fun changePassword(password: String) {
        try {
            authorized(HttpMethod.Put, "auth/v1/user", JsonObject(mapOf("password" to JsonPrimitive(password))))
        } catch (e: CloudException) {
            // The old password was typed again, so it already is what the user wants.
            if (!e.message.orEmpty().contains("same_password")) throw e
        }
    }

    /** [everywhere] also ends the sessions on all other devices. The local session always ends. */
    @Throws(Exception::class)
    suspend fun signOut(everywhere: Boolean) {
        try {
            if (session != null) authorized(HttpMethod.Post, "auth/v1/logout?scope=${if (everywhere) "global" else "local"}", null)
        } finally {
            keep(null)
        }
    }

    /** Returns the keys of items the server refused because it has a newer version. */
    @Throws(Exception::class)
    suspend fun push(items: List<CloudItem>): List<String> = authorized(HttpMethod.Post, "rest/v1/rpc/push_items", PushRequest(items)).body()

    @Throws(Exception::class)
    suspend fun pull(after: Long, max: Int): List<CloudItem> = authorized(HttpMethod.Post, "rest/v1/rpc/pull_items", PullRequest(after, max)).body()

    @Throws(Exception::class)
    suspend fun envelope(): KeyEnvelope? =
        authorized(HttpMethod.Get, "rest/v1/key_envelope?select=salt,rounds,wrapped", null).body<List<KeyEnvelope>>().firstOrNull()

    @Throws(Exception::class)
    suspend fun saveEnvelope(envelope: KeyEnvelope) {
        authorized(HttpMethod.Post, "rest/v1/key_envelope", envelope)
    }

    @Throws(Exception::class)
    suspend fun registerDevice(device: CloudDevice) {
        authorized(HttpMethod.Post, "rest/v1/rpc/register_device", RegisterDevice(device.id, device.name, device.platform))
    }

    @Throws(Exception::class)
    suspend fun devices(): List<CloudDevice> = authorized(HttpMethod.Get, "rest/v1/device?select=id,name,platform,last_seen&order=last_seen.desc", null).body()

    @Throws(Exception::class)
    suspend fun deleteAccount() {
        authorized(HttpMethod.Post, "rest/v1/rpc/delete_account", JsonObject(emptyMap()))
        keep(null)
    }

    /** Calls a function of the database and returns its JSON. */
    internal suspend fun call(function: String, arguments: JsonObject): String = authorized(HttpMethod.Post, "rest/v1/rpc/$function", arguments).bodyAsText()

    // Photos and videos. The server only opens a file for people who may see the post or proof that it belongs to.

    internal suspend fun sendFile(name: String, bytes: ByteArray, type: ContentType) {
        authorized(HttpMethod.Post, "storage/v1/object/$MEDIA/$name", FileBody(bytes, type))
    }

    internal suspend fun file(name: String): ByteArray = authorized(HttpMethod.Get, "storage/v1/object/authenticated/$MEDIA/$name", null).body()

    /** An address that opens without signing in, for a player that loads a video by itself. It stops working after an hour. */
    internal suspend fun fileAddress(name: String): String {
        val answer = authorized(HttpMethod.Post, "storage/v1/object/sign/$MEDIA/$name", JsonObject(mapOf("expiresIn" to JsonPrimitive(3600)))).bodyAsText()
        return config.url + "/storage/v1" + json.parseToJsonElement(answer).jsonObject.getValue("signedURL").jsonPrimitive.content
    }

    internal suspend fun removeFiles(names: List<String>) {
        if (names.isNotEmpty()) authorized(HttpMethod.Delete, "storage/v1/object/$MEDIA", JsonObject(mapOf("prefixes" to JsonArray(names.map(::JsonPrimitive)))))
    }

    private class FileBody(val bytes: ByteArray, val type: ContentType)

    private suspend fun authorized(method: HttpMethod, path: String, body: Any?): HttpResponse {
        val current = session ?: throw CloudException(CloudProblem.SignedOut)
        val fresh = if (current.expiresAtMs - nowMs() < 60_000) renew(current) else current
        return send(method, path, body, fresh.accessToken)
    }

    /** One renewal at a time: a refresh token works once, so two parallel calls would sign the user out. */
    private suspend fun renew(stale: Session): Session {
        renewing.lock()
        try {
            session?.takeIf { it.refreshToken != stale.refreshToken }?.let { return it }
            try {
                keep(send(HttpMethod.Post, "auth/v1/token?grant_type=refresh_token", mapOf("refresh_token" to stale.refreshToken)).body())
            } catch (e: CloudException) {
                if (e.problem == CloudProblem.WrongCredentials) {
                    keep(null)
                    throw CloudException(CloudProblem.SignedOut)
                }
                throw e
            }
            return session ?: throw CloudException(CloudProblem.SignedOut)
        } finally {
            renewing.unlock()
        }
    }

    private suspend fun send(method: HttpMethod, path: String, payload: Any?, token: String? = null): HttpResponse {
        val response = try {
            http.request("${config.url}/$path") {
                this.method = method
                header("apikey", config.publicKey)
                // The public keys that Supabase gives out now are not tokens, so only a signed-in person sends one.
                if (token != null) header("Authorization", "Bearer $token")
                if (payload != null) attach(payload)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw CloudException(CloudProblem.Offline, e.message ?: "")
        }
        if (!response.status.isSuccess()) throw problem(response)
        return response
    }

    private fun HttpRequestBuilder.attach(payload: Any) {
        contentType((payload as? FileBody)?.type ?: ContentType.Application.Json)
        when (payload) {
            is FileBody -> setBody(payload.bytes)
            is PushRequest -> setBody(payload)
            is PullRequest -> setBody(payload)
            is KeyEnvelope -> setBody(payload)
            is RegisterDevice -> setBody(payload)
            is JsonObject -> setBody(payload)
            is Map<*, *> -> setBody(JsonObject(payload.entries.associate { (k, v) -> k.toString() to JsonPrimitive(v.toString()) }))
            else -> error("Unsupported payload ${payload::class}")
        }
    }

    private suspend fun problem(response: HttpResponse): CloudException {
        val text = response.bodyAsText()
        val body = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
        val code = listOf("error_code", "code", "error").firstNotNullOfOrNull { key -> runCatching { body?.get(key)?.jsonPrimitive?.content }.getOrNull() } ?: ""
        val problem = when {
            code == "email_not_confirmed" -> CloudProblem.EmailNotConfirmed
            code in setOf("user_already_exists", "email_exists") -> CloudProblem.EmailTaken
            code == "otp_expired" -> CloudProblem.WrongCode
            code == "weak_password" -> CloudProblem.WeakPassword
            code == "CDN01" -> CloudProblem.StorageFull
            code == "CDN02" -> CloudProblem.Suspended
            code == "CDN03" -> CloudProblem.WrongGroup
            code == "CDN04" -> CloudProblem.UnknownFriendCode
            code == "CDN05" -> CloudProblem.TooOften
            code == "CDN07" -> CloudProblem.FilesLeft
            code == "CDN08" -> CloudProblem.NotUnder18
            code in setOf("invalid_credentials", "invalid_grant", "refresh_token_not_found", "refresh_token_already_used") -> CloudProblem.WrongCredentials
            response.status.value == 429 -> CloudProblem.TooManyRequests
            response.status.value == 401 -> CloudProblem.SignedOut
            else -> CloudProblem.Server
        }
        return CloudException(problem, "${response.status.value} $code")
    }

    private fun keep(value: Session?) {
        session = value?.copy(expiresAtMs = nowMs() + value.expiresIn * 1000)
        secrets.write(SESSION, session?.let { json.encodeToString(Session.serializer(), it) })
    }

    private companion object {
        const val SESSION = "session"
        const val MEDIA = "media"
    }
}

@Serializable
internal data class PushRequest(val items: List<CloudItem>)

@Serializable
internal data class PullRequest(@SerialName("after_seq") val afterSeq: Long, @SerialName("max_items") val maxItems: Int)

@Serializable
internal data class RegisterDevice(@SerialName("device_id") val deviceId: String, @SerialName("device_name") val deviceName: String, @SerialName("device_platform") val devicePlatform: String)
