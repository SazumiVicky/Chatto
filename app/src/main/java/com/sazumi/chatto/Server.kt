package com.sazumi.chatto

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ProfileRow(
    @SerialName("id") val sazumi_id: String,
    @SerialName("username") val sazumi_username: String,
    @SerialName("name") val sazumi_name: String,
    @SerialName("about") val sazumi_about: String,
    @SerialName("photo") val sazumi_photo: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("official") val sazumi_official: Boolean = false,
)

@Serializable
data class PersonRow(
    @SerialName("id") val sazumi_id: String,
    @SerialName("username") val sazumi_username: String,
    @SerialName("name") val sazumi_name: String,
    @SerialName("about") val sazumi_about: String,
    @SerialName("photo") val sazumi_photo: String,
    @SerialName("identity_key") val sazumi_identity: String? = null,
    @SerialName("official") val sazumi_official: Boolean = false,
)

@Serializable
data class EnvelopeIn(
    @SerialName("id") val sazumi_id: String,
    @SerialName("sender") val sazumi_sender: String,
    @SerialName("kind") val sazumi_kind: Int,
    @SerialName("body") val sazumi_body: String,
)

@Serializable
data class EnvelopeOut(
    @SerialName("id") val sazumi_id: String,
    @SerialName("recipient") val sazumi_recipient: String,
    @SerialName("kind") val sazumi_kind: Int,
    @SerialName("body") val sazumi_body: String,
    @SerialName("quiet") val sazumi_quiet: Boolean,
)

@Serializable
data class IdentityRow(@SerialName("identity_key") val sazumi_identity: String)

@Serializable
data class KeyIdRow(@SerialName("key_id") val sazumi_id: Int)

@Serializable
data class PushRow(@SerialName("user_id") val sazumi_user: String, @SerialName("token") val sazumi_token: String)

@Serializable
data class BlockRow(@SerialName("owner") val sazumi_owner: String, @SerialName("target") val sazumi_target: String)

@Serializable
data class TargetRow(@SerialName("target") val sazumi_target: String)

@Serializable
data class FriendRow(@SerialName("friend") val sazumi_friend: String, @SerialName("close") val sazumi_close: Boolean)

@Serializable
data class RelayRow(
    @SerialName("urls") val sazumi_urls: List<String>,
    @SerialName("username") val sazumi_username: String = "",
    @SerialName("credential") val sazumi_credential: String = "",
)

@Serializable
data class RelayReply(@SerialName("iceServers") val sazumi_servers: List<RelayRow>)

class SignedOut : Exception()

class Gone : Exception()

fun explain(sazumi_error: Throwable): String = when {
    sazumi_error is AuthRestException && sazumi_error.errorCode == AuthErrorCode.OtpExpired -> "That code is wrong or has expired."
    sazumi_error is RestException && sazumi_error.statusCode == 429 -> "Too many tries. Wait a minute, then try again."
    sazumi_error is AuthRestException && sazumi_error.error == "email_address_invalid" -> "Please check your email address."
    sazumi_error is RestException && sazumi_error.statusCode >= 500 -> "The server is busy. Please try again."
    sazumi_error is PostgrestRestException && sazumi_error.code == "23505" -> "That username is taken."
    sazumi_error is SignedOut -> "Please sign in again."
    sazumi_error is IOException -> "No internet. Check your connection and try again."
    else -> "Something went wrong. Please try again."
}

private class DatabaseSession(private val sazumi_dao: ChattoDao) : SessionManager {
    override suspend fun saveSession(session: UserSession) = withContext(Dispatchers.IO) {
        sazumi_dao.putSetting(Setting("session", sazumi_json.encodeToString(UserSession.serializer(), session)))
    }

    override suspend fun loadSession(): UserSession = withContext(Dispatchers.IO) {
        val sazumi_text = sazumi_dao.setting("session") ?: throw SignedOut()
        sazumi_json.decodeFromString(UserSession.serializer(), sazumi_text)
    }

    override suspend fun deleteSession() = withContext(Dispatchers.IO) { sazumi_dao.dropSetting("session") }
}

class Server(sazumi_dao: ChattoDao) {
    private val sazumi_sessions = DatabaseSession(sazumi_dao)
    private val sazumi_token_lock = Mutex()

    val sazumi_client = createSupabaseClient(BuildConfig.SAZUMI_SUPABASE_URL, BuildConfig.SAZUMI_SUPABASE_KEY) {
        defaultLogLevel = LogLevel.NONE
        httpEngine = OkHttp.create()
        install(Auth) {
            sessionManager = sazumi_sessions
            codeVerifierCache = MemoryCodeVerifierCache()
            alwaysAutoRefresh = false
            enableLifecycleCallbacks = false
        }
        install(Postgrest)
        install(Realtime)
        install(Storage)
    }

    suspend fun fresh() = sazumi_token_lock.withLock {
        val sazumi_auth = sazumi_client.auth
        sazumi_auth.awaitInitialization()
        val sazumi_session = sazumi_auth.currentSessionOrNull() ?: throw SignedOut()
        if (sazumi_session.expiresAt < Clock.System.now() + 2.minutes) {
            try {
                sazumi_auth.refreshCurrentSession()
            } catch (sazumi_error: RestException) {
                if (sazumi_error.statusCode in 400..404) throw SignedOut()
                throw sazumi_error
            }
        }
    }

    suspend fun requestCode(sazumi_email: String) {
        sazumi_client.auth.signInWith(OTP) {
            email = sazumi_email
            createUser = true
        }
    }

    suspend fun enterCode(sazumi_email: String, sazumi_code: String): UserSession {
        sazumi_client.auth.awaitInitialization()
        sazumi_client.auth.verifyEmailOtp(OtpType.Email.EMAIL, sazumi_email, sazumi_code)
        return sazumi_client.auth.currentSessionOrNull() ?: throw SignedOut()
    }

    suspend fun keepSession(sazumi_session: UserSession) = sazumi_sessions.saveSession(sazumi_session)

    suspend fun signOut() = sazumi_client.auth.signOut()

    suspend fun forgetSession() = sazumi_client.auth.clearSession()

    suspend fun ownProfile(sazumi_me: String): ProfileRow? =
        sazumi_client.from("sazumi_profiles").select { filter { eq("id", sazumi_me) } }.decodeList<ProfileRow>().firstOrNull()

    suspend fun saveProfile(sazumi_row: ProfileRow) {
        sazumi_client.from("sazumi_profiles").upsert(sazumi_row) { onConflict = "id" }
    }

    suspend fun find(sazumi_username: String): PersonRow? =
        sazumi_client.postgrest.rpc("sazumi_find", buildJsonObject { put("sazumi_username", sazumi_username) })
            .decodeList<PersonRow>().firstOrNull()

    suspend fun people(sazumi_ids: List<String>): List<PersonRow> = sazumi_ids.chunked(200).flatMap { sazumi_part ->
        sazumi_client.postgrest.rpc(
            "sazumi_people",
            buildJsonObject { putJsonArray("sazumi_ids") { sazumi_part.forEach { add(it) } } },
        ).decodeList<PersonRow>()
    }

    suspend fun publish(sazumi_bundle: KeyBundle) {
        sazumi_client.postgrest.rpc(
            "sazumi_publish",
            buildJsonObject {
                put("sazumi_bundle", sazumi_json.encodeToJsonElement(KeyBundle.serializer(), sazumi_bundle))
            },
        )
    }

    suspend fun bundle(sazumi_person: String): KeyBundle? {
        val sazumi_text = sazumi_client.postgrest
            .rpc("sazumi_bundle", buildJsonObject { put("sazumi_target", sazumi_person) }).data.trim()
        return if (sazumi_text.isEmpty() || sazumi_text == "null") null
        else sazumi_json.decodeFromString(KeyBundle.serializer(), sazumi_text)
    }

    suspend fun ownIdentity(sazumi_me: String): String? =
        sazumi_client.from("sazumi_keys").select(Columns.list("identity_key")) { filter { eq("user_id", sazumi_me) } }
            .decodeList<IdentityRow>().firstOrNull()?.sazumi_identity

    suspend fun onceLeft(sazumi_me: String): Int =
        sazumi_client.from("sazumi_one_time_keys").select(Columns.list("key_id")) { filter { eq("user_id", sazumi_me) } }
            .decodeList<KeyIdRow>().size

    suspend fun inbox(sazumi_me: String): List<EnvelopeIn> =
        sazumi_client.from("sazumi_envelopes").select(Columns.list("id", "sender", "kind", "body")) {
            filter { eq("recipient", sazumi_me) }
            order("seq", Order.ASCENDING)
            limit(50)
        }.decodeList<EnvelopeIn>()

    suspend fun finish(sazumi_ids: List<String>) {
        sazumi_client.from("sazumi_envelopes").delete { filter { isIn("id", sazumi_ids) } }
    }

    suspend fun send(sazumi_envelope: EnvelopeOut) {
        try {
            sazumi_client.from("sazumi_envelopes").insert(sazumi_envelope)
        } catch (sazumi_error: PostgrestRestException) {
            when (sazumi_error.code) {
                "23505" -> return
                "42501", "23503", "23514" -> throw Gone()
                else -> throw sazumi_error
            }
        }
    }

    suspend fun savePush(sazumi_row: PushRow) {
        sazumi_client.from("sazumi_pushes").upsert(sazumi_row) { onConflict = "user_id" }
    }

    suspend fun dropPush(sazumi_me: String) {
        sazumi_client.from("sazumi_pushes").delete { filter { eq("user_id", sazumi_me) } }
    }

    suspend fun block(sazumi_me: String, sazumi_person: String) {
        try {
            sazumi_client.from("sazumi_blocks").insert(BlockRow(sazumi_me, sazumi_person))
        } catch (sazumi_error: PostgrestRestException) {
            if (sazumi_error.code != "23505") throw sazumi_error
        }
    }

    suspend fun unblock(sazumi_me: String, sazumi_person: String) {
        sazumi_client.from("sazumi_blocks").delete {
            filter {
                eq("owner", sazumi_me)
                eq("target", sazumi_person)
            }
        }
    }

    suspend fun blocked(): List<TargetRow> = sazumi_client.from("sazumi_blocks").select(Columns.list("target")).decodeList<TargetRow>()

    suspend fun friends(): List<FriendRow> =
        sazumi_client.from("sazumi_friends").select(Columns.list("friend", "close")).decodeList<FriendRow>()

    suspend fun saveFriends(sazumi_rows: List<FriendRow>) {
        sazumi_client.postgrest.rpc(
            "sazumi_save_friends",
            buildJsonObject {
                put("sazumi_list", sazumi_json.encodeToJsonElement(ListSerializer(FriendRow.serializer()), sazumi_rows))
            },
        )
    }

    suspend fun leave() {
        sazumi_client.postgrest.rpc("sazumi_leave")
    }

    suspend fun uploadSealed(sazumi_path: String, sazumi_bytes: ByteArray) {
        try {
            sazumi_client.storage.from("sealed").upload(sazumi_path, sazumi_bytes) {
                contentType = ContentType.Application.OctetStream
            }
        } catch (sazumi_error: RestException) {
            val sazumi_exists = sazumi_error.statusCode == 409 ||
                (sazumi_error.error + sazumi_error.description.orEmpty()).contains("exists", ignoreCase = true) ||
                sazumi_error.error.contains("duplicate", ignoreCase = true)
            if (!sazumi_exists) throw sazumi_error
        }
    }

    suspend fun downloadSealed(sazumi_path: String): ByteArray = sazumi_client.storage.from("sealed").downloadPublic(sazumi_path)

    suspend fun deleteSealed(sazumi_paths: List<String>) {
        sazumi_client.storage.from("sealed").delete(sazumi_paths)
    }

    fun relay(): List<RelayRow> {
        val sazumi_token = sazumi_client.auth.currentSessionOrNull()?.accessToken ?: throw SignedOut()
        val sazumi_connection = URL("${BuildConfig.SAZUMI_SUPABASE_URL}/functions/v1/turn").openConnection() as HttpURLConnection
        try {
            sazumi_connection.connectTimeout = 4000
            sazumi_connection.readTimeout = 6000
            sazumi_connection.setRequestProperty("Authorization", "Bearer $sazumi_token")
            sazumi_connection.setRequestProperty("apikey", BuildConfig.SAZUMI_SUPABASE_KEY)
            if (sazumi_connection.responseCode != 200) throw IOException("No relay")
            val sazumi_text = sazumi_connection.inputStream.use { it.readBytes().decodeToString() }
            val sazumi_slow = Regex(":53(\\?|$)")
            return sazumi_json.decodeFromString(RelayReply.serializer(), sazumi_text).sazumi_servers
                .map { sazumi_row -> sazumi_row.copy(sazumi_urls = sazumi_row.sazumi_urls.filterNot { it.contains(sazumi_slow) }) }
                .filter { it.sazumi_urls.isNotEmpty() }
        } finally {
            sazumi_connection.disconnect()
        }
    }

    suspend fun uploadFace(sazumi_me: String, sazumi_bytes: ByteArray): String {
        val sazumi_path = "$sazumi_me/${UUID.randomUUID()}.jpg"
        sazumi_client.storage.from("faces").upload(sazumi_path, sazumi_bytes) { contentType = ContentType.Image.JPEG }
        return sazumi_path
    }

    suspend fun deleteFaces(sazumi_me: String, sazumi_keep: String) {
        val sazumi_bucket = sazumi_client.storage.from("faces")
        val sazumi_old = sazumi_bucket.list(sazumi_me).map { "$sazumi_me/${it.name}" }.filter { it != sazumi_keep }
        if (sazumi_old.isNotEmpty()) sazumi_bucket.delete(sazumi_old)
    }
}
