package com.sazumi.chatto

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.httpSend
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.fingerprint.Fingerprint
import org.signal.libsignal.protocol.util.KeyHelper
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Callable
import kotlin.coroutines.resume

enum class Stage { Loading, SignIn, Restore, Profile, Home, Elsewhere }

@Serializable
data class Typing(
    @SerialName("from") val sazumi_from: String,
    @SerialName("chat") val sazumi_chat: String,
    @SerialName("kind") val sazumi_kind: String = "",
)

data class TypingNow(val sazumi_person: String, val sazumi_at: Long, val sazumi_kind: String) {
    val sazumi_words
        get() = when (sazumi_kind) {
            "pick" -> "choosing a photo…"
            "voice" -> "recording a voice message…"
            "photo" -> "sending a photo…"
            "video" -> "sending a video…"
            else -> "typing…"
        }
}

const val sazumi_day = 86_400_000L

val sazumi_media_types = setOf("photo", "video", "voice", "once_photo", "once_video")

val sazumi_reactions = listOf(
    "👍", "❤️", "😂", "😮", "😢", "🙏", "🎉", "🔥", "🥰", "😍", "😭", "😡",
    "👏", "💯", "🤔", "😴", "😎", "🤝", "👀", "✨", "💔", "🤣", "😘", "🐱",
)

class Engine(private val sazumi_app: Application) {
    private val sazumi_scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })
    private val sazumi_db by lazy { Vault.open(sazumi_app) }
    val sazumi_dao by lazy { sazumi_db.dao() }
    private val sazumi_server by lazy { Server(sazumi_dao) }
    private val sazumi_store by lazy { RoomStore(sazumi_dao, ::identityChanged) }

    private val sazumi_ready = CompletableDeferred<Unit>()
    private val sazumi_crypto = Mutex()
    private val sazumi_in_lock = Mutex()
    private val sazumi_out_lock = Mutex()
    private val sazumi_file_lock = Mutex()
    private val sazumi_in = Channel<Unit>(Channel.CONFLATED)
    private val sazumi_out = Channel<Unit>(Channel.CONFLATED)
    private val sazumi_files = Channel<Unit>(Channel.CONFLATED)

    private val sazumi_front = MutableStateFlow(false)
    private val sazumi_network = MutableStateFlow(false)
    private val sazumi_restart = MutableStateFlow(0)
    private val sazumi_typed = HashMap<String, Long>()
    private val sazumi_call_news = ArrayList<Pair<String, Payload>>()
    private val sazumi_relay_lock = Mutex()
    private var sazumi_relays = emptyList<RelayRow>()
    private var sazumi_relays_at = 0L
    private var sazumi_friends_wait = 0L
    private val sazumi_pack_lock = Mutex()
    val sazumi_packing = MutableStateFlow<List<String>>(emptyList())
    private val sazumi_previews = LruCache<String, Deferred<LinkCard?>>(20)
    val sazumi_calls = Calls(sazumi_app, this)
    val sazumi_updates = Updates(sazumi_app)

    val sazumi_stage = MutableStateFlow(Stage.Loading)
    val sazumi_online = MutableStateFlow<Set<String>>(emptySet())
    val sazumi_typing = MutableStateFlow<Map<String, TypingNow>>(emptyMap())

    @Volatile
    var sazumi_me = ""
        private set

    @Volatile
    var sazumi_open_chat = ""

    fun start() {
        act {
            sazumi_me = sazumi_dao.setting("me").orEmpty()
            sazumi_stage.value = if (sazumi_me.isEmpty()) Stage.SignIn else when (sazumi_dao.setting("stage")) {
                "home" -> Stage.Home
                "restore" -> Stage.Restore
                "profile" -> Stage.Profile
                "elsewhere" -> Stage.Elsewhere
                else -> Stage.SignIn
            }
            sazumi_ready.complete(Unit)
            sazumi_in.trySend(Unit)
        }
        act { for (sazumi_signal in sazumi_in) attempt { receive() } }
        act { for (sazumi_signal in sazumi_out) attempt { send() } }
        act { for (sazumi_signal in sazumi_files) attempt { download() } }
        watchPhone()
        act { sazumi_ready.await(); stayConnected() }
    }

    fun act(sazumi_block: suspend CoroutineScope.() -> Unit) = sazumi_scope.launch(block = sazumi_block)

    private suspend fun attempt(sazumi_block: suspend () -> Unit): Boolean = try {
        sazumi_block()
        true
    } catch (sazumi_error: CancellationException) {
        throw sazumi_error
    } catch (sazumi_error: SignedOut) {
        if (sazumi_stage.value == Stage.Home) sazumi_stage.value = Stage.SignIn
        false
    } catch (sazumi_error: Exception) {
        false
    }

    private fun <T> tx(sazumi_block: () -> T): T = sazumi_db.runInTransaction(Callable { sazumi_block() })

    private fun put(sazumi_key: String, sazumi_value: String) = sazumi_dao.putSetting(Setting(sazumi_key, sazumi_value))

    private fun now() = System.currentTimeMillis()

    private fun newId() = UUID.randomUUID().toString()

    private fun move(sazumi_name: String, sazumi_to: Stage) {
        put("stage", sazumi_name)
        sazumi_stage.value = sazumi_to
    }

    private fun watchPhone() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                sazumi_front.value = true
                sazumi_in.trySend(Unit)
                act { attempt { sazumi_updates.checkSometimes() } }
            }

            override fun onStop(owner: LifecycleOwner) {
                sazumi_front.value = false
            }
        })
        sazumi_app.getSystemService(ConnectivityManager::class.java)
            .registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    sazumi_network.value = true
                    sazumi_in.trySend(Unit)
                }

                override fun onLost(network: Network) {
                    sazumi_network.value = false
                }
            })
    }

    suspend fun awaitReady() = sazumi_ready.await()

    suspend fun sync(): Boolean {
        sazumi_ready.await()
        val sazumi_received = attempt { receive() }
        val sazumi_sent = attempt { send() }
        val sazumi_loaded = attempt { download() }
        return sazumi_received && sazumi_sent && sazumi_loaded
    }

    suspend fun requestCode(sazumi_email: String) = sazumi_server.requestCode(sazumi_email)

    suspend fun enterCode(sazumi_email: String, sazumi_code: String): Unit = withContext(Dispatchers.IO) {
        val sazumi_session = sazumi_server.enterCode(sazumi_email, sazumi_code)
        val sazumi_user = sazumi_session.user?.id ?: throw SignedOut()
        if (sazumi_me != sazumi_user) {
            wipe()
            sazumi_server.keepSession(sazumi_session)
            put("me", sazumi_user)
            sazumi_me = sazumi_user
        }
        if (sazumi_dao.setting("stage") == "home") {
            sazumi_stage.value = Stage.Home
            sazumi_in.trySend(Unit)
            return@withContext
        }
        val sazumi_profile = sazumi_server.ownProfile(sazumi_user)
        if (sazumi_profile == null) {
            move("profile", Stage.Profile)
        } else {
            keepProfile(sazumi_profile)
            move("restore", Stage.Restore)
        }
    }

    private fun keepProfile(sazumi_row: ProfileRow) =
        put("profile", sazumi_json.encodeToString(ProfileRow.serializer(), sazumi_row))

    fun profile(): ProfileRow? =
        sazumi_dao.setting("profile")?.let { sazumi_json.decodeFromString(ProfileRow.serializer(), it) }

    fun watchProfile() = sazumi_dao.watchSetting("profile")
        .map { sazumi_text -> sazumi_text?.let { sazumi_json.decodeFromString(ProfileRow.serializer(), it) } }

    fun refreshProfile() = act {
        sazumi_server.fresh()
        sazumi_server.ownProfile(sazumi_me)?.let(::keepProfile)
    }

    fun watchSwitch(sazumi_key: String) = sazumi_dao.watchSetting(sazumi_key).map { it != "0" }

    fun flip(sazumi_key: String, sazumi_on: Boolean) = act { put(sazumi_key, if (sazumi_on) "1" else "0") }

    suspend fun find(sazumi_username: String) = withContext(Dispatchers.IO) {
        sazumi_server.fresh()
        sazumi_server.find(sazumi_username)
    }

    suspend fun saveProfile(
        sazumi_name: String,
        sazumi_username: String,
        sazumi_about: String,
        sazumi_photo: String,
        sazumi_picture: ByteArray?,
    ) = withContext(Dispatchers.IO) {
        sazumi_server.fresh()
        val sazumi_face = sazumi_picture?.let { sazumi_server.uploadFace(sazumi_me, it) } ?: sazumi_photo
        val sazumi_row = ProfileRow(sazumi_me, sazumi_username, sazumi_name, sazumi_about, sazumi_face, profile()?.sazumi_official == true)
        sazumi_server.saveProfile(sazumi_row)
        keepProfile(sazumi_row)
        attempt { sazumi_server.deleteFaces(sazumi_me, sazumi_face) }
        if (sazumi_stage.value == Stage.Profile) enter()
    }

    suspend fun enter() = withContext(Dispatchers.IO) {
        sazumi_server.fresh()
        publish(100)
        move("home", Stage.Home)
        sazumi_in.trySend(Unit)
    }

    private suspend fun publish(sazumi_count: Int) {
        val sazumi_bundle = sazumi_crypto.withLock {
            tx {
                if (sazumi_dao.setting("identity") == null) {
                    put("identity", toText(IdentityKeyPair.generate().serialize()))
                    put("registration", KeyHelper.generateRegistrationId(false).toString())
                }
                if (sazumi_dao.lastKey("signed") == 0) Signal.makeSigned(sazumi_store, 1)
                val sazumi_first = sazumi_dao.setting("once")?.toInt() ?: 1
                put("once", (sazumi_first + sazumi_count).toString())
                Signal.bundle(
                    sazumi_store, sazumi_dao.lastKey("signed"), Signal.makeOnce(sazumi_store, sazumi_first, sazumi_count),
                )
            }
        }
        sazumi_server.publish(sazumi_bundle)
        sazumi_dao.dropSetting("pushed")
    }

    private suspend fun ownsAccount(): Boolean {
        val sazumi_theirs = sazumi_server.ownIdentity(sazumi_me)
        val sazumi_mine = toText(sazumi_store.identityKeyPair.publicKey.serialize())
        if (sazumi_theirs == null) publish(100)
        if (sazumi_theirs != null && sazumi_theirs != sazumi_mine) {
            move("elsewhere", Stage.Elsewhere)
            return false
        }
        return true
    }

    private fun identityChanged(sazumi_person: String) {
        sazumi_dao.person(sazumi_person)?.let { sazumi_dao.updatePerson(it.copy(sazumi_verified = false)) }
        if (sazumi_dao.chat(sazumi_person) != null) notice(sazumi_person, sazumi_person, "Security code changed")
        sazumi_dao.undelivered(sazumi_person).forEach { repeatRow(it) }
    }

    private fun repeatRow(sazumi_row: Outbox) {
        sazumi_dao.updateOutbox(sazumi_row.copy(sazumi_again = true))
        sazumi_dao.addOutbox(
            sazumi_row.copy(
                sazumi_id = 0, sazumi_envelope = newId(), sazumi_kind = 0, sazumi_locked = "",
                sazumi_state = 0, sazumi_again = true, sazumi_at = now(),
            )
        )
    }

    private fun notice(sazumi_chat: String, sazumi_sender: String, sazumi_text: String) {
        sazumi_dao.addMessage(
            Message(
                newId(), sazumi_chat, sazumi_sender, "notice", sazumi_text,
                sazumi_at = now(), sazumi_status = Status.sazumi_seen,
            )
        )
    }

    private suspend fun receive(): Unit = sazumi_in_lock.withLock {
        if (sazumi_stage.value != Stage.Home) return@withLock
        sazumi_server.fresh()
        val (sazumi_owned, sazumi_first) = coroutineScope {
            val sazumi_check = async { ownsAccount() }
            val sazumi_rows = async { sazumi_server.inbox(sazumi_me) }
            sazumi_check.await() to sazumi_rows.await()
        }
        if (!sazumi_owned) return@withLock
        attempt { syncFriends() }
        val sazumi_news = ArrayList<Message>()
        try {
            var sazumi_rows = sazumi_first
            while (sazumi_rows.isNotEmpty()) {
                sazumi_rows.forEach { open(it)?.let(sazumi_news::add) }
                takeCalls()
                sazumi_server.finish(sazumi_rows.map { it.sazumi_id })
                sazumi_rows = sazumi_server.inbox(sazumi_me)
            }
            sendReceipts()
            attempt { refresh(sazumi_dao.people().filter { it.sazumi_username.isEmpty() }.map { it.sazumi_id }) }
        } finally {
            withContext(NonCancellable) { Notifier.show(sazumi_app, this@Engine, sazumi_news) }
        }
        sazumi_files.trySend(Unit)
        sazumi_out.trySend(Unit)
        if (sazumi_calls.sazumi_now.value != null) return@withLock
        attempt { registerPush() }
        attempt { upkeep() }
    }

    private suspend fun syncFriends() {
        if (now() < sazumi_friends_wait) return
        sazumi_friends_wait = now() + 60_000
        val sazumi_saved = sazumi_dao.setting("friends")
        if (sazumi_saved == null) {
            val sazumi_rows = sazumi_server.friends()
            val sazumi_blocked = sazumi_server.blocked()
            tx {
                sazumi_rows.forEach { sazumi_row ->
                    sazumi_dao.addPerson(Person(sazumi_row.sazumi_friend, sazumi_close = sazumi_row.sazumi_close))
                    val sazumi_id = sazumi_row.sazumi_friend
                    if (sazumi_dao.person(sazumi_id)?.sazumi_state == Person.sazumi_known) {
                        confirmFriend(sazumi_id)
                    }
                }
                sazumi_blocked.forEach { sazumi_row ->
                    sazumi_dao.addPerson(Person(sazumi_row.sazumi_target))
                    sazumi_dao.person(sazumi_row.sazumi_target)?.let { sazumi_dao.updatePerson(it.copy(sazumi_blocked = true)) }
                }
            }
        }
        if (sazumi_dao.setting("friend_checks") == null) tx {
            sazumi_dao.people().filter { it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }.forEach {
                val sazumi_id = it.sazumi_id
                if (!sazumi_dao.receivedFrom(sazumi_id)) {
                    put("check:$sazumi_id", friendEvent(sazumi_id, "check"))
                }
            }
            put("friend_checks", "1")
        }
        val sazumi_mine = sazumi_dao.people().filter { it.sazumi_state == Person.sazumi_friend }
            .map { FriendRow(it.sazumi_id, it.sazumi_close) }.sortedBy { it.sazumi_friend }
        val sazumi_text = sazumi_mine.joinToString(",") { "${it.sazumi_friend}:${it.sazumi_close}" }
        if (sazumi_text != sazumi_saved) {
            if (sazumi_mine.isNotEmpty()) sazumi_server.saveFriends(sazumi_mine)
            put("friends", sazumi_text)
        }
        sazumi_friends_wait = 0
    }

    private fun takeCalls() {
        val sazumi_all = sazumi_call_news.toList()
        sazumi_call_news.clear()
        val sazumi_over = sazumi_all.filter { it.second.sazumi_kind == "end" }.map { it.second.sazumi_target }
        sazumi_all.forEach { (sazumi_sender, sazumi_payload) ->
            val sazumi_person = sazumi_dao.person(sazumi_sender) ?: return@forEach
            if (sazumi_person.sazumi_state != Person.sazumi_friend || sazumi_person.sazumi_blocked) return@forEach
            sazumi_calls.take(sazumi_sender, sazumi_payload, sazumi_payload.sazumi_target in sazumi_over)
        }
    }

    suspend fun sendCall(sazumi_person: String, sazumi_id: String, sazumi_kind: String, sazumi_text: String = "", sazumi_turn: Int = 0) =
        withContext(Dispatchers.IO) {
            val sazumi_payload = Payload(
                newId(), "call", "", now(), sazumi_text, sazumi_target = sazumi_id, sazumi_kind = sazumi_kind, sazumi_turn = sazumi_turn,
            )
            val sazumi_envelope = tx { queue(sazumi_person, sazumi_payload, sazumi_kind != "offer") }
            val sazumi_sent = attempt {
                sazumi_server.fresh()
                sazumi_dao.outboxOf(sazumi_envelope)?.takeIf { it.sazumi_state == 0 }?.let { check(deliver(it)) }
            }
            if (!sazumi_sent) flush()
        }

    suspend fun logCall(sazumi_id: String, sazumi_person: String, sazumi_incoming: Boolean, sazumi_text: String, sazumi_seconds: Int): Unit =
        withContext(Dispatchers.IO) {
            val sazumi_missed = sazumi_incoming && sazumi_text == "Missed call"
            val sazumi_message = Message(
                sazumi_id, sazumi_person, if (sazumi_incoming) sazumi_person else sazumi_me, "call", sazumi_text,
                sazumi_seconds = sazumi_seconds, sazumi_at = now(),
                sazumi_status = if (sazumi_missed) Status.sazumi_delivered else Status.sazumi_seen,
            )
            val sazumi_new = tx {
                sazumi_dao.addChat(Chat(sazumi_person, sazumi_at = now()))
                sazumi_dao.addMessage(sazumi_message) >= 0
            }
            if (sazumi_new && sazumi_missed) Notifier.show(sazumi_app, this@Engine, listOf(sazumi_message))
        }

    suspend fun personOf(sazumi_person: String) = withContext(Dispatchers.IO) { sazumi_dao.person(sazumi_person) ?: Person(sazumi_person) }

    fun look() = sazumi_in.trySend(Unit)

    suspend fun relay(): List<RelayRow> = withContext(Dispatchers.IO) {
        sazumi_relay_lock.withLock {
            var sazumi_tries = 0
            while (now() - sazumi_relays_at > 43_200_000 && sazumi_tries++ < 2) {
                attempt {
                    sazumi_server.fresh()
                    sazumi_relays = sazumi_server.relay()
                    if (sazumi_relays.isNotEmpty()) sazumi_relays_at = now()
                }
            }
            sazumi_relays.ifEmpty { listOf(RelayRow(listOf("stun:stun.cloudflare.com:3478", "stun:stun.l.google.com:19302"))) }
        }
    }

    private suspend fun open(sazumi_row: EnvelopeIn): Message? {
        val sazumi_sender = sazumi_row.sazumi_sender
        if (sazumi_dao.person(sazumi_sender)?.sazumi_blocked == true) return null
        return sazumi_crypto.withLock {
            try {
                tx {
                    Signal.unlock(sazumi_store, sazumi_me, sazumi_sender, sazumi_row.sazumi_kind, sazumi_row.sazumi_body)
                        ?.let(::decode)?.let { handle(sazumi_sender, it) }
                }
            } catch (sazumi_error: SignalFailure) {
                tx {
                    sazumi_dao.dropSession(sazumi_sender)
                    queue(sazumi_sender, Payload(newId(), "resend", "", now(), sazumi_target = sazumi_row.sazumi_id), true)
                }
                null
            }
        }
    }

    private fun handle(sazumi_sender: String, sazumi_payload: Payload): Message? {
        when (sazumi_payload.sazumi_type) {
            "friend" -> takeFriend(sazumi_sender, sazumi_payload)
            "text", "story_reply", in sazumi_media_types -> return takeMessage(sazumi_sender, sazumi_payload)
            "love" -> takeLove(sazumi_sender, sazumi_payload)
            "opened" -> takeOpened(sazumi_sender, sazumi_payload)
            "erase" -> takeErase(sazumi_sender, sazumi_payload)
            "receipt" -> takeReceipt(sazumi_sender, sazumi_payload)
            "story" -> takeStory(sazumi_sender, sazumi_payload)
            "story_view", "story_love" -> takeStoryView(sazumi_sender, sazumi_payload)
            "story_delete" -> sazumi_dao.story(sazumi_payload.sazumi_target)
                ?.takeIf { it.sazumi_owner == sazumi_sender }?.let(::dropStory)
            "group" -> takeGroup(sazumi_sender, sazumi_payload)
            "call" -> if (isUuid(sazumi_payload.sazumi_target)) sazumi_call_news += sazumi_sender to sazumi_payload
            "resend" -> sazumi_dao.outboxOf(sazumi_payload.sazumi_target)?.takeIf {
                it.sazumi_recipient == sazumi_sender && it.sazumi_state == 1 && !it.sazumi_again &&
                    decode(it.sazumi_body)?.sazumi_type != "resend"
            }?.let(::repeatRow)
        }
        return null
    }

    private fun takeMessage(sazumi_sender: String, sazumi_payload: Payload): Message? {
        val sazumi_group = sazumi_payload.sazumi_chat.isNotEmpty()
        val sazumi_chat_id = if (sazumi_group) sazumi_payload.sazumi_chat else sazumi_sender
        if (!isUuid(sazumi_chat_id)) return null
        val sazumi_chat = sazumi_dao.chat(sazumi_chat_id)
        if (sazumi_group) {
            if (sazumi_chat != null && (!sazumi_chat.sazumi_group || sazumi_sender !in sazumi_chat.sazumi_people)) return null
            if (sazumi_chat?.sazumi_state == Chat.sazumi_left) return null
        } else {
            sazumi_dao.addPerson(Person(sazumi_sender))
            val sazumi_person = sazumi_dao.person(sazumi_sender)!!
            val sazumi_friend = sazumi_person.sazumi_state == Person.sazumi_friend
            if (sazumi_person.sazumi_state == Person.sazumi_known) sazumi_dao.updatePerson(sazumi_person.copy(sazumi_state = Person.sazumi_asking))
            sazumi_dao.addChat(
                Chat(sazumi_sender, sazumi_state = if (sazumi_friend) Chat.sazumi_active else Chat.sazumi_request, sazumi_at = now())
            )
        }
        val sazumi_file = sazumi_payload.sazumi_file?.takeIf { it.belongsTo(sazumi_sender) }
        val sazumi_media = sazumi_payload.sazumi_type in sazumi_media_types
        if (sazumi_media && sazumi_file == null) return null
        val sazumi_link = sazumi_payload.sazumi_link?.takeIf { sazumi_payload.sazumi_type == "text" }
            ?.let { Links.accept(it, sazumi_payload.sazumi_text) }
        val sazumi_message = Message(
            sazumi_payload.sazumi_id,
            sazumi_chat_id,
            sazumi_sender,
            sazumi_payload.sazumi_type,
            sazumi_payload.sazumi_text.take(10_000),
            if (sazumi_media || sazumi_link != null) encodeInfo(sazumi_file) else "",
            0,
            sazumi_payload.sazumi_reply.take(36),
            sazumi_payload.sazumi_seconds.coerceIn(0, 36_000),
            sazumi_payload.sazumi_wave.take(22).joinToString(",") { it.coerceIn(6, 28).toString() },
            sazumi_payload.sazumi_width.coerceIn(0, 10_000),
            sazumi_payload.sazumi_height.coerceIn(0, 10_000),
            minOf(sazumi_payload.sazumi_at, now()),
            Status.sazumi_sent,
            encodeLink(sazumi_link),
        )
        if (sazumi_dao.addMessage(sazumi_message) < 0) return null
        sazumi_typing.update { it - sazumi_chat_id }
        return sazumi_message.takeIf { sazumi_dao.chat(sazumi_chat_id) != null }
    }

    private fun takeLove(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_message = sazumi_dao.message(sazumi_payload.sazumi_target) ?: return
        val sazumi_chat = sazumi_dao.chat(sazumi_message.sazumi_chat) ?: return
        if (sazumi_chat.sazumi_id != sazumi_sender && sazumi_sender !in sazumi_chat.sazumi_people) return
        val sazumi_emoji = sazumi_payload.sazumi_text.takeIf { it in sazumi_reactions }.orEmpty()
        if (sazumi_payload.sazumi_on) sazumi_dao.putLove(Love(sazumi_message.sazumi_id, sazumi_sender, sazumi_emoji))
        else sazumi_dao.dropLove(sazumi_message.sazumi_id, sazumi_sender)
    }

    private fun takeOpened(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_message = sazumi_dao.message(sazumi_payload.sazumi_target)
            ?.takeIf { it.sazumi_once && it.sazumi_sender == sazumi_me } ?: return
        val sazumi_chat = sazumi_dao.chat(sazumi_message.sazumi_chat) ?: return
        if (sazumi_sender !in recipients(sazumi_chat)) return
        if (sazumi_chat.sazumi_group) {
            sazumi_dao.localMessage(sazumi_message.sazumi_id, Message.sazumi_opened)
        } else {
            decodeInfo(sazumi_message.sazumi_file)?.let { sazumi_dao.addTrash(Trash(it.sazumi_path)) }
            sazumi_dao.finishOnce(sazumi_message.sazumi_id)
        }
    }

    private fun takeErase(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_message = sazumi_dao.message(sazumi_payload.sazumi_target)
            ?.takeIf { it.sazumi_sender == sazumi_sender && it.sazumi_type != "notice" && it.sazumi_type != "call" } ?: return
        if (sazumi_message.sazumi_status < Status.sazumi_seen) Notifier.clear(sazumi_app, sazumi_message.sazumi_chat)
        erase(sazumi_message)
    }

    private fun erase(sazumi_message: Message) {
        clean(sazumi_message)
        sazumi_dao.eraseMessage(sazumi_message.sazumi_id)
    }

    private fun takeReceipt(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_status = sazumi_payload.sazumi_status
        if (sazumi_status != Status.sazumi_delivered && sazumi_status != Status.sazumi_seen) return
        sazumi_payload.sazumi_ids.forEach {
            if (sazumi_dao.raiseTick(it, sazumi_sender, sazumi_status) > 0) refreshStatus(it)
        }
    }

    private fun refreshStatus(sazumi_message: String) {
        val sazumi_old = sazumi_dao.message(sazumi_message)?.sazumi_status ?: return
        sazumi_dao.raiseMessage(sazumi_message, Status.raise(sazumi_old, sazumi_dao.ticks(sazumi_message).map { it.sazumi_status }))
    }

    private fun takeStory(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_file = sazumi_payload.sazumi_file?.takeIf { it.belongsTo(sazumi_sender) } ?: return
        val sazumi_at = minOf(sazumi_payload.sazumi_at, now())
        if (sazumi_dao.person(sazumi_sender)?.sazumi_state != Person.sazumi_friend || sazumi_at < now() - sazumi_day) return
        val sazumi_kind = if (sazumi_payload.sazumi_kind == "photo") "photo" else "text"
        sazumi_dao.addStory(
            Story(
                sazumi_payload.sazumi_id, sazumi_sender, sazumi_kind, sazumi_payload.sazumi_text.take(90),
                sazumi_payload.sazumi_color.coerceIn(0, 4), encodeInfo(sazumi_file), 0, sazumi_at,
            )
        )
    }

    private fun takeStoryView(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_story = sazumi_dao.story(sazumi_payload.sazumi_target) ?: return
        if (sazumi_story.sazumi_owner != sazumi_me || sazumi_dao.isTarget(sazumi_story.sazumi_id, sazumi_sender) == 0) return
        sazumi_dao.addView(StoryView(sazumi_story.sazumi_id, sazumi_sender, minOf(sazumi_payload.sazumi_at, now())))
        if (sazumi_payload.sazumi_type == "story_love") {
            sazumi_dao.loveView(sazumi_story.sazumi_id, sazumi_sender, sazumi_payload.sazumi_on)
        }
    }

    private fun takeGroup(sazumi_sender: String, sazumi_payload: Payload) {
        val sazumi_id = sazumi_payload.sazumi_chat
        if (!isUuid(sazumi_id)) return
        val sazumi_old = sazumi_dao.chat(sazumi_id)
        if (sazumi_payload.sazumi_left) {
            if (sazumi_old != null && sazumi_old.sazumi_group && sazumi_sender in sazumi_old.sazumi_people) {
                changeMembers(sazumi_old, sazumi_old.sazumi_people - sazumi_sender)
            }
            return
        }
        val sazumi_members = sazumi_payload.sazumi_members.filter(::isUuid).distinct()
        if (sazumi_members.size > 50 || sazumi_sender !in sazumi_members) return
        if (sazumi_old != null && (!sazumi_old.sazumi_group || sazumi_old.sazumi_owner != sazumi_sender)) return
        if (sazumi_me !in sazumi_members) {
            if (sazumi_old != null && sazumi_old.sazumi_state != Chat.sazumi_left) {
                sazumi_dao.updateChat(sazumi_old.copy(sazumi_state = Chat.sazumi_left))
                notice(sazumi_id, sazumi_sender, "You were removed from this group")
            }
            return
        }
        sazumi_dao.addPerson(Person(sazumi_sender))
        val sazumi_friend = sazumi_dao.person(sazumi_sender)?.sazumi_state == Person.sazumi_friend
        val sazumi_file = encodeInfo(sazumi_payload.sazumi_file?.takeIf { it.belongsTo(sazumi_sender) })
        val sazumi_fresh_state = if (sazumi_friend) Chat.sazumi_active else Chat.sazumi_request
        val sazumi_base = sazumi_old ?: Chat(
            sazumi_id, true, sazumi_owner = sazumi_sender, sazumi_state = sazumi_fresh_state, sazumi_at = now(),
        ).also { sazumi_dao.addChat(it) }
        if (sazumi_file != sazumi_base.sazumi_photo) decodeInfo(sazumi_base.sazumi_photo)?.let { fileOf(it).delete() }
        changeMembers(
            sazumi_base.copy(
                sazumi_name = sazumi_payload.sazumi_name.take(40).ifBlank { "Group" },
                sazumi_photo = sazumi_file,
                sazumi_photo_local = if (sazumi_file == sazumi_base.sazumi_photo) sazumi_base.sazumi_photo_local else 0,
                sazumi_state = if (sazumi_base.sazumi_state == Chat.sazumi_left) sazumi_fresh_state else sazumi_base.sazumi_state,
            ),
            sazumi_members,
        )
        if (sazumi_old == null) {
            sazumi_dao.messagesOf(sazumi_id)
                .filter { it.sazumi_type != "notice" && it.sazumi_sender !in sazumi_members }.forEach(::dropMessage)
        }
    }

    private fun changeMembers(sazumi_chat: Chat, sazumi_members: List<String>) {
        val sazumi_before = sazumi_chat.sazumi_people
        val sazumi_joined = sazumi_members - sazumi_before.toSet()
        val sazumi_gone = sazumi_before - sazumi_members.toSet()
        sazumi_dao.updateChat(sazumi_chat.copy(sazumi_members = sazumi_members.joinToString(",")))
        sazumi_joined.filter { it != sazumi_me }.forEach { sazumi_dao.addPerson(Person(it)) }
        if (sazumi_before.isEmpty()) {
            notice(sazumi_chat.sazumi_id, sazumi_chat.sazumi_owner, "Group created")
        } else {
            if (sazumi_joined.isNotEmpty()) {
                notice(sazumi_chat.sazumi_id, sazumi_chat.sazumi_owner, "${sazumi_joined.size} joined the group")
            }
            sazumi_gone.forEach {
                val sazumi_name = sazumi_dao.person(it)?.sazumi_title ?: "Someone"
                notice(sazumi_chat.sazumi_id, it, "$sazumi_name is no longer in the group")
            }
        }
        sazumi_gone.forEach { sazumi_person ->
            sazumi_dao.ticksIn(sazumi_chat.sazumi_id, sazumi_person).forEach {
                sazumi_dao.dropTick(it.sazumi_message, sazumi_person)
                refreshStatus(it.sazumi_message)
            }
        }
    }

    private fun sendReceipts() = tx {
        val sazumi_fresh = sazumi_dao.unreceipted(sazumi_me)
        queueReceipts(sazumi_fresh, Status.sazumi_delivered)
        sazumi_fresh.forEach { sazumi_dao.raiseMessage(it.sazumi_id, Status.sazumi_delivered) }
    }

    private fun queueReceipts(sazumi_messages: List<Message>, sazumi_status: Int) {
        sazumi_messages.groupBy { it.sazumi_sender }.forEach { (sazumi_sender, sazumi_group) ->
            sazumi_group.map { it.sazumi_id }.chunked(500).forEach { sazumi_ids ->
                queue(
                    sazumi_sender,
                    Payload(newId(), "receipt", "", now(), sazumi_ids = sazumi_ids, sazumi_status = sazumi_status),
                    true,
                )
            }
        }
    }

    fun seen(sazumi_chat: String) = act {
        val sazumi_any = tx {
            val sazumi_state = sazumi_dao.chat(sazumi_chat)?.sazumi_state
            val sazumi_fresh = if (sazumi_state == Chat.sazumi_request) emptyList() else sazumi_dao.unseen(sazumi_chat, sazumi_me)
            queueReceipts(sazumi_fresh, Status.sazumi_seen)
            sazumi_fresh.forEach { sazumi_dao.raiseMessage(it.sazumi_id, Status.sazumi_seen) }
            sazumi_fresh.isNotEmpty()
        }
        Notifier.clear(sazumi_app, sazumi_chat)
        if (sazumi_any) flush()
    }

    private fun queue(
        sazumi_person: String,
        sazumi_payload: Payload,
        sazumi_quiet: Boolean,
        sazumi_message: String = "",
    ): String {
        if (sazumi_person == sazumi_me || sazumi_dao.person(sazumi_person)?.sazumi_blocked == true) return ""
        val sazumi_envelope = newId()
        sazumi_dao.addOutbox(
            Outbox(
                sazumi_envelope = sazumi_envelope,
                sazumi_recipient = sazumi_person,
                sazumi_body = encode(sazumi_payload),
                sazumi_quiet = sazumi_quiet,
                sazumi_message = sazumi_message,
                sazumi_file = sazumi_payload.sazumi_file?.sazumi_path.orEmpty(),
                sazumi_at = now(),
            )
        )
        return sazumi_envelope
    }

    private fun flush() {
        sazumi_out.trySend(Unit)
        SyncWorker.soon(sazumi_app)
    }

    private suspend fun send(): Unit = sazumi_out_lock.withLock {
        if (sazumi_stage.value != Stage.Home) return@withLock
        val sazumi_rows = sazumi_dao.waiting()
        if (sazumi_rows.isEmpty()) return@withLock
        sazumi_server.fresh()
        if (!ownsAccount()) return@withLock
        val sazumi_skip = HashSet<String>()
        for (sazumi_row in sazumi_rows) {
            if (sazumi_row.sazumi_recipient in sazumi_skip) continue
            if (sazumi_dao.stillWaiting(sazumi_row.sazumi_id) == null) continue
            try {
                if (!deliver(sazumi_row)) {
                    sazumi_skip += sazumi_row.sazumi_recipient
                    continue
                }
            } catch (sazumi_error: Gone) {
                markSent(sazumi_row)
            }
        }
    }

    private suspend fun deliver(sazumi_row: Outbox): Boolean {
        if (sazumi_row.sazumi_file.isNotEmpty() && sazumi_dao.needsUpload(sazumi_row.sazumi_file) > 0) {
            val sazumi_local = File(sealedFolder(), sazumi_row.sazumi_file.substringAfterLast('/'))
            if (!sazumi_local.exists()) throw Gone()
            sazumi_server.uploadSealed(sazumi_row.sazumi_file, sazumi_local.readBytes())
            sazumi_dao.dropUpload(sazumi_row.sazumi_file)
            if (sazumi_dao.message(sazumi_row.sazumi_message)?.sazumi_once == true) sazumi_local.delete()
        }
        var sazumi_ready_row = sazumi_row
        if (sazumi_row.sazumi_locked.isEmpty()) {
            if (!hasSession(sazumi_row.sazumi_recipient) && !openSession(sazumi_row.sazumi_recipient)) return false
            sazumi_ready_row = sazumi_crypto.withLock {
                tx {
                    val sazumi_text = Signal.lock(sazumi_store, sazumi_me, sazumi_row.sazumi_recipient, sazumi_row.sazumi_body)
                    sazumi_row.copy(sazumi_kind = sazumi_text.sazumi_kind, sazumi_locked = sazumi_text.sazumi_body)
                        .also { sazumi_dao.updateOutbox(it) }
                }
            }
        }
        sazumi_server.send(
            EnvelopeOut(
                sazumi_ready_row.sazumi_envelope, sazumi_ready_row.sazumi_recipient, sazumi_ready_row.sazumi_kind,
                sazumi_ready_row.sazumi_locked, sazumi_ready_row.sazumi_quiet,
            )
        )
        markSent(sazumi_ready_row)
        return true
    }

    private fun markSent(sazumi_row: Outbox) = tx {
        if (sazumi_dao.stillWaiting(sazumi_row.sazumi_id) != null) {
            sazumi_dao.updateOutbox(sazumi_row.copy(sazumi_state = 1, sazumi_locked = "", sazumi_at = now()))
        }
        if (sazumi_row.sazumi_message.isNotEmpty()) {
            sazumi_dao.raiseTick(sazumi_row.sazumi_message, sazumi_row.sazumi_recipient, Status.sazumi_sent)
            refreshStatus(sazumi_row.sazumi_message)
        }
    }

    private suspend fun hasSession(sazumi_person: String) = sazumi_crypto.withLock {
        sazumi_store.loadSession(Signal.address(sazumi_person)).hasSenderChain()
    }

    private suspend fun openSession(sazumi_person: String): Boolean {
        val sazumi_bundle = sazumi_server.bundle(sazumi_person)
        if (sazumi_bundle == null) {
            val sazumi_row = sazumi_server.people(listOf(sazumi_person)).firstOrNull() ?: throw Gone()
            if (sazumi_row.sazumi_identity == null) return false
            throw Gone()
        }
        try {
            sazumi_crypto.withLock { tx { Signal.openSession(sazumi_store, sazumi_me, sazumi_person, sazumi_bundle) } }
        } catch (sazumi_error: SignalFailure) {
            throw Gone()
        }
        return true
    }

    private fun sealedFolder() = File(sazumi_app.filesDir, "sealed").apply { mkdirs() }

    private fun fileOf(sazumi_info: SealedInfo) = File(sealedFolder(), sazumi_info.sazumi_name)

    fun plainOf(sazumi_info: SealedInfo): ByteArray = SealedFile.unlock(sazumi_info, fileOf(sazumi_info).readBytes())

    private fun writeSealed(sazumi_name: String, sazumi_bytes: ByteArray) {
        val sazumi_draft = File(sealedFolder(), "$sazumi_name.part")
        sazumi_draft.writeBytes(sazumi_bytes)
        check(sazumi_draft.renameTo(File(sealedFolder(), sazumi_name)))
    }

    private fun seal(sazumi_plain: ByteArray, sazumi_folder: String): SealedInfo {
        val (sazumi_info, sazumi_sealed) = SealedFile.lock(sazumi_plain, "$sazumi_me/$sazumi_folder/${newId()}")
        writeSealed(sazumi_info.sazumi_name, sazumi_sealed)
        return sazumi_info
    }

    private suspend fun download(): Unit = sazumi_file_lock.withLock {
        if (sazumi_stage.value != Stage.Home) return@withLock
        for (sazumi_message in sazumi_dao.missingFiles()) {
            val sazumi_local = fetch(decodeInfo(sazumi_message.sazumi_file))
            sazumi_dao.localMessage(sazumi_message.sazumi_id, sazumi_local)
        }
        for (sazumi_story in sazumi_dao.missingStories()) {
            val sazumi_info = decodeInfo(sazumi_story.sazumi_file)
            val sazumi_local = fetch(sazumi_info)
            val sazumi_text = if (sazumi_local == 1 && sazumi_story.sazumi_kind == "text" && sazumi_info != null) {
                runCatching { plainOf(sazumi_info).decodeToString().take(90) }.getOrDefault("")
            } else {
                sazumi_story.sazumi_text
            }
            tx {
                sazumi_dao.story(sazumi_story.sazumi_id)
                    ?.let { sazumi_dao.updateStory(it.copy(sazumi_local = sazumi_local, sazumi_text = sazumi_text)) }
            }
        }
        for (sazumi_chat in sazumi_dao.chats()) {
            val sazumi_wanted = sazumi_chat.sazumi_photo.isNotEmpty() && sazumi_chat.sazumi_photo_local == 0
            if (!sazumi_wanted || sazumi_chat.sazumi_state == Chat.sazumi_request) continue
            val sazumi_local = fetch(decodeInfo(sazumi_chat.sazumi_photo))
            tx {
                sazumi_dao.chat(sazumi_chat.sazumi_id)?.takeIf { it.sazumi_photo == sazumi_chat.sazumi_photo }
                    ?.let { sazumi_dao.updateChat(it.copy(sazumi_photo_local = sazumi_local)) }
            }
        }
    }

    private suspend fun fetch(sazumi_info: SealedInfo?): Int {
        if (sazumi_info == null) return 2
        if (fileOf(sazumi_info).exists()) return 1
        val sazumi_bytes = try {
            sazumi_server.downloadSealed(sazumi_info.sazumi_path)
        } catch (sazumi_error: RestException) {
            if (sazumi_error.statusCode in 400..404) return 2
            throw sazumi_error
        }
        if (!SealedFile.matches(sazumi_info, sazumi_bytes)) return 2
        writeSealed(sazumi_info.sazumi_name, sazumi_bytes)
        return 1
    }

    private suspend fun registerPush() {
        if (FirebaseApp.getApps(sazumi_app).isEmpty()) return
        val sazumi_token = suspendCancellableCoroutine<String?> { sazumi_wait ->
            @Suppress("DEPRECATION")
            FirebaseMessaging.getInstance().token.addOnCompleteListener {
                sazumi_wait.resume(if (it.isSuccessful) it.result else null)
            }
        } ?: return
        if (sazumi_dao.setting("pushed") == sazumi_token) return
        sazumi_server.savePush(PushRow(sazumi_me, sazumi_token))
        put("pushed", sazumi_token)
    }

    private suspend fun upkeep() {
        val sazumi_now = now()
        sazumi_dao.oldStories(sazumi_now - sazumi_day).forEach { sazumi_story -> tx { dropStory(sazumi_story) } }
        val sazumi_trash = sazumi_dao.trash()
        if (sazumi_trash.isNotEmpty()) {
            sazumi_server.deleteSealed(sazumi_trash)
            sazumi_dao.dropTrash(sazumi_trash)
        }
        if (sazumi_now - (sazumi_dao.setting("upkeep")?.toLong() ?: 0) < 3_600_000) return
        val sazumi_last = sazumi_dao.lastKey("signed")
        val sazumi_rotate = sazumi_now - (sazumi_dao.key("signed", sazumi_last)?.sazumi_at ?: 0) > 7 * sazumi_day
        if (sazumi_rotate) sazumi_crypto.withLock { tx { Signal.makeSigned(sazumi_store, sazumi_last + 1) } }
        val sazumi_low = sazumi_server.onceLeft(sazumi_me) < 20
        if (sazumi_rotate || sazumi_low) publish(if (sazumi_low) 100 else 0)
        sazumi_dao.dropOldKeys(sazumi_now - 37 * sazumi_day)
        sazumi_dao.dropOldBases(sazumi_now - 37 * sazumi_day)
        sazumi_dao.dropOldOutbox(sazumi_now - 7 * sazumi_day)
        sazumi_dao.dropLost(sazumi_now - 7 * sazumi_day)
        refresh(sazumi_dao.people().map { it.sazumi_id })
        put("upkeep", sazumi_now.toString())
    }

    private suspend fun refresh(sazumi_ids: List<String>) {
        if (sazumi_ids.isEmpty()) return
        sazumi_server.people(sazumi_ids).forEach { sazumi_row ->
            sazumi_crypto.withLock {
                tx {
                    sazumi_dao.person(sazumi_row.sazumi_id)?.let { sazumi_dao.updatePerson(filled(it, sazumi_row)) }
                    val sazumi_known = sazumi_dao.identity(sazumi_row.sazumi_id)?.let { toText(it.sazumi_key) }
                    if (sazumi_row.sazumi_identity != null && sazumi_known != null && sazumi_known != sazumi_row.sazumi_identity) {
                        sazumi_dao.dropSession(sazumi_row.sazumi_id)
                        runCatching { IdentityKey(toBytes(sazumi_row.sazumi_identity)) }.getOrNull()
                            ?.let { sazumi_store.saveIdentity(Signal.address(sazumi_row.sazumi_id), it) }
                    }
                }
            }
        }
    }

    fun refreshPerson(sazumi_person: String) = act {
        sazumi_server.fresh()
        refresh(listOf(sazumi_person))
        sazumi_out.trySend(Unit)
    }

    private fun filled(sazumi_person: Person, sazumi_row: PersonRow) = sazumi_person.copy(
        sazumi_username = sazumi_row.sazumi_username,
        sazumi_name = sazumi_row.sazumi_name,
        sazumi_about = sazumi_row.sazumi_about,
        sazumi_photo = sazumi_row.sazumi_photo,
        sazumi_official = sazumi_row.sazumi_official,
    )

    private fun recipients(sazumi_chat: Chat) =
        if (sazumi_chat.sazumi_group) sazumi_chat.sazumi_people - sazumi_me else listOf(sazumi_chat.sazumi_id)

    private fun post(sazumi_chat_id: String, sazumi_payload: Payload) {
        tx {
            val sazumi_chat = sazumi_dao.chat(sazumi_chat_id) ?: return@tx
            if (sazumi_chat.sazumi_state != Chat.sazumi_active) return@tx
            if (!sazumi_chat.sazumi_group && sazumi_dao.person(sazumi_chat_id)?.sazumi_state != Person.sazumi_friend) return@tx
            sazumi_payload.sazumi_file?.let { sazumi_dao.addUpload(Upload(it.sazumi_path)) }
            sazumi_dao.addMessage(
                Message(
                    sazumi_payload.sazumi_id, sazumi_chat_id, sazumi_me, sazumi_payload.sazumi_type, sazumi_payload.sazumi_text,
                    encodeInfo(sazumi_payload.sazumi_file), 1, sazumi_payload.sazumi_reply, sazumi_payload.sazumi_seconds,
                    sazumi_payload.sazumi_wave.joinToString(","), sazumi_payload.sazumi_width, sazumi_payload.sazumi_height,
                    sazumi_payload.sazumi_at, sazumi_link = encodeLink(sazumi_payload.sazumi_link),
                )
            )
            queueMessage(sazumi_chat, sazumi_payload)
        }
        flush()
    }

    private fun queueMessage(sazumi_chat: Chat, sazumi_payload: Payload) {
        val sazumi_people = recipients(sazumi_chat)
        sazumi_people.forEach {
            sazumi_dao.addTick(Tick(sazumi_payload.sazumi_id, it, Status.sazumi_waiting))
            queue(it, sazumi_payload, false, sazumi_payload.sazumi_id)
        }
        if (sazumi_people.isEmpty()) sazumi_dao.raiseMessage(sazumi_payload.sazumi_id, Status.sazumi_sent)
    }

    private fun wire(sazumi_chat: String) = if (sazumi_dao.chat(sazumi_chat)?.sazumi_group == true) sazumi_chat else ""

    fun preview(sazumi_url: String): Deferred<LinkCard?> = synchronized(sazumi_previews) {
        sazumi_previews[sazumi_url] ?: sazumi_scope.async {
            Links.load(sazumi_url).also { if (it == null) synchronized(sazumi_previews) { sazumi_previews.remove(sazumi_url) } }
        }.also { sazumi_previews.put(sazumi_url, it) }
    }

    private suspend fun cardFor(sazumi_chat: String, sazumi_url: String): LinkCard? {
        if (sazumi_url.isEmpty()) return null
        sazumi_packing.update { it + sazumi_chat }
        try {
            return withTimeoutOrNull(4000) { preview(sazumi_url).await() }
        } finally {
            sazumi_packing.update { it - sazumi_chat }
        }
    }

    fun sendText(sazumi_chat: String, sazumi_text: String, sazumi_reply: String = "", sazumi_url: String = "") = act {
        val sazumi_at = now()
        val sazumi_card = cardFor(sazumi_chat, sazumi_url)
        val sazumi_picture = sazumi_card?.sazumi_picture
        sazumi_text.trim().chunked(10_000).forEachIndexed { sazumi_index, sazumi_part ->
            val sazumi_first = sazumi_index == 0
            post(
                sazumi_chat,
                Payload(
                    newId(), "text", wire(sazumi_chat), sazumi_at + sazumi_index, sazumi_part,
                    if (sazumi_first && sazumi_picture != null) seal(sazumi_picture.sazumi_bytes, "chat") else null,
                    if (sazumi_first) sazumi_reply else "",
                    sazumi_width = if (sazumi_first) sazumi_picture?.sazumi_width ?: 0 else 0,
                    sazumi_height = if (sazumi_first) sazumi_picture?.sazumi_height ?: 0 else 0,
                    sazumi_link = if (sazumi_first) sazumi_card?.sazumi_link else null,
                ),
            )
        }
    }

    fun sendMedia(sazumi_chat: String, sazumi_uri: Uri, sazumi_once: Boolean, sazumi_reply: String, sazumi_warn: (String) -> Unit) = act {
        val sazumi_moving = Media.isVideo(sazumi_app, sazumi_uri)
        sazumi_packing.update { it + sazumi_chat }
        val sazumi_note = doing(sazumi_chat, if (sazumi_moving) "video" else "photo")
        try {
            val sazumi_picture = if (sazumi_moving) {
                sazumi_pack_lock.withLock { Media.video(sazumi_app, sazumi_uri) }
            } else {
                Media.compress(sazumi_app, sazumi_uri, 1600)
            } ?: return@act sazumi_warn(if (sazumi_moving) "This video can’t be prepared on your phone. Try another one." else "This photo can’t be opened.")
            post(
                sazumi_chat,
                Payload(
                    newId(), (if (sazumi_once) "once_" else "") + if (sazumi_moving) "video" else "photo", wire(sazumi_chat), now(), "",
                    seal(sazumi_picture.sazumi_bytes, "chat"), sazumi_reply, sazumi_seconds = sazumi_picture.sazumi_seconds,
                    sazumi_width = sazumi_picture.sazumi_width, sazumi_height = sazumi_picture.sazumi_height,
                ),
            )
        } catch (sazumi_error: TooLong) {
            sazumi_warn("Videos can be up to 3 minutes long. Trim it and try again.")
        } finally {
            sazumi_note.cancel()
            sazumi_packing.update { it - sazumi_chat }
        }
    }

    suspend fun openOnce(sazumi_id: String): ByteArray? = withContext(Dispatchers.IO) {
        val sazumi_message = sazumi_dao.message(sazumi_id)
            ?.takeIf { it.sazumi_once && it.sazumi_local == 1 && it.sazumi_sender != sazumi_me } ?: return@withContext null
        val sazumi_info = decodeInfo(sazumi_message.sazumi_file) ?: return@withContext null
        val sazumi_plain = runCatching { plainOf(sazumi_info) }.getOrNull() ?: return@withContext null
        tx {
            sazumi_dao.finishOnce(sazumi_id)
            queue(sazumi_message.sazumi_sender, Payload(newId(), "opened", wire(sazumi_message.sazumi_chat), now(), sazumi_target = sazumi_id), true)
        }
        fileOf(sazumi_info).delete()
        flush()
        sazumi_plain
    }

    fun sendVoice(sazumi_chat: String, sazumi_voice: Voice, sazumi_reply: String = "") = act {
        post(
            sazumi_chat,
            Payload(
                newId(), "voice", wire(sazumi_chat), now(), "", seal(sazumi_voice.sazumi_bytes, "chat"), sazumi_reply,
                sazumi_seconds = sazumi_voice.sazumi_seconds, sazumi_wave = sazumi_voice.sazumi_wave,
            ),
        )
    }

    fun love(sazumi_message: Message, sazumi_on: Boolean, sazumi_emoji: String = "") = act {
        tx {
            if (sazumi_on) sazumi_dao.putLove(Love(sazumi_message.sazumi_id, sazumi_me, sazumi_emoji))
            else sazumi_dao.dropLove(sazumi_message.sazumi_id, sazumi_me)
            val sazumi_chat = sazumi_dao.chat(sazumi_message.sazumi_chat) ?: return@tx
            recipients(sazumi_chat).forEach {
                queue(
                    it,
                    Payload(newId(), "love", wire(sazumi_chat.sazumi_id), now(), sazumi_emoji, sazumi_target = sazumi_message.sazumi_id, sazumi_on = sazumi_on),
                    true,
                )
            }
        }
        flush()
    }

    private fun dropMessage(sazumi_message: Message) {
        clean(sazumi_message)
        sazumi_dao.dropMessage(sazumi_message.sazumi_id)
    }

    private fun clean(sazumi_message: Message) {
        decodeInfo(sazumi_message.sazumi_file)?.let {
            fileOf(it).delete()
            sazumi_dao.dropUpload(it.sazumi_path)
        }
        sazumi_dao.dropOutboxOf(sazumi_message.sazumi_id)
        sazumi_dao.dropLoves(sazumi_message.sazumi_id)
        sazumi_dao.dropTicks(sazumi_message.sazumi_id)
    }

    fun deleteMessage(sazumi_message: Message) = act { tx { dropMessage(sazumi_message) } }

    fun deleteForAll(sazumi_message: Message) = act {
        tx {
            val sazumi_chat = sazumi_dao.chat(sazumi_message.sazumi_chat) ?: return@tx
            if (sazumi_message.sazumi_sender != sazumi_me) return@tx
            decodeInfo(sazumi_message.sazumi_file)?.let { sazumi_dao.addTrash(Trash(it.sazumi_path)) }
            erase(sazumi_message)
            recipients(sazumi_chat).forEach {
                queue(it, Payload(newId(), "erase", wire(sazumi_chat.sazumi_id), now(), sazumi_target = sazumi_message.sazumi_id), true)
            }
        }
        flush()
    }

    fun clearChat(sazumi_chat: String) = act { tx { sazumi_dao.messagesOf(sazumi_chat).forEach(::dropMessage) } }

    fun clearCalls() = act { tx { sazumi_dao.calls().forEach(::dropMessage) } }

    fun mute(sazumi_chat: String, sazumi_on: Boolean) = act {
        tx { sazumi_dao.chat(sazumi_chat)?.let { sazumi_dao.updateChat(it.copy(sazumi_muted = sazumi_on)) } }
    }

    fun pin(sazumi_chat: String, sazumi_on: Boolean) = act {
        tx { sazumi_dao.chat(sazumi_chat)?.let { sazumi_dao.updateChat(it.copy(sazumi_pinned = sazumi_on)) } }
    }

    private fun friendEvent(sazumi_id: String, sazumi_kind: String, sazumi_target: String = ""): String {
        val sazumi_event = Payload(newId(), "friend", "", now(), sazumi_kind = sazumi_kind, sazumi_target = sazumi_target)
        queue(sazumi_id, sazumi_event, sazumi_kind != "request" && sazumi_kind != "accept")
        return sazumi_event.sazumi_id
    }

    private fun takeFriend(sazumi_id: String, sazumi_event: Payload) {
        if (sazumi_id == sazumi_me) return
        val sazumi_person = sazumi_dao.person(sazumi_id) ?: Person(sazumi_id)
        val sazumi_token = sazumi_dao.setting("request:$sazumi_id")
        when (sazumi_event.sazumi_kind) {
            "check" -> friendEvent(sazumi_id, if (sazumi_person.sazumi_state == Person.sazumi_friend) "mutual" else "unknown", sazumi_event.sazumi_id)
            "unknown", "mutual" -> {
                if (sazumi_dao.setting("check:$sazumi_id") != sazumi_event.sazumi_target) return
                sazumi_dao.dropSetting("check:$sazumi_id")
                if (sazumi_event.sazumi_kind == "unknown" && sazumi_person.sazumi_state == Person.sazumi_friend) {
                    sazumi_dao.updatePerson(sazumi_person.copy(sazumi_state = Person.sazumi_known, sazumi_close = false))
                }
            }
            "request" -> {
                if (sazumi_person.sazumi_state == Person.sazumi_friend || sazumi_person.sazumi_state == Person.sazumi_sent) {
                    friendEvent(sazumi_id, "accept", sazumi_event.sazumi_id)
                    if (sazumi_person.sazumi_state == Person.sazumi_sent) confirmFriend(sazumi_id)
                } else {
                    sazumi_dao.addPerson(sazumi_person)
                    sazumi_dao.updatePerson(sazumi_person.copy(sazumi_state = Person.sazumi_asking))
                    put("request:$sazumi_id", sazumi_event.sazumi_id)
                }
            }
            "accept", "cancel", "decline" -> {
                val sazumi_result = sazumi_person.requestResult(sazumi_event.sazumi_kind, sazumi_event.sazumi_target, sazumi_token)
                if (sazumi_result != sazumi_person.sazumi_state) {
                    if (sazumi_result == Person.sazumi_friend) confirmFriend(sazumi_id) else clearRequest(sazumi_person)
                }
            }
        }
    }

    fun requestFriend(sazumi_contact: Person) = act {
        val sazumi_id = sazumi_contact.sazumi_id
        if (sazumi_id == sazumi_me) return@act
        tx {
            sazumi_dao.addPerson(sazumi_contact)
            val sazumi_person = sazumi_dao.person(sazumi_id) ?: return@tx
            if (sazumi_person.sazumi_blocked || sazumi_person.sazumi_state != Person.sazumi_known) return@tx
            put("request:$sazumi_id", friendEvent(sazumi_id, "request"))
            sazumi_dao.updatePerson(sazumi_person.copy(sazumi_state = Person.sazumi_sent))
        }
        flush()
    }

    private fun clearRequest(sazumi_person: Person) {
        sazumi_dao.dropSetting("request:${sazumi_person.sazumi_id}")
        sazumi_dao.updatePerson(sazumi_person.copy(sazumi_state = Person.sazumi_known, sazumi_close = false))
    }

    private fun dismissRequest(sazumi_person: Person) {
        val sazumi_id = sazumi_person.sazumi_id
        val sazumi_request = sazumi_dao.setting("request:$sazumi_id")
        if (sazumi_request != null) {
            friendEvent(sazumi_id, if (sazumi_person.sazumi_state == Person.sazumi_sent) "cancel" else "decline", sazumi_request)
        }
        clearRequest(sazumi_person)
    }

    fun cancelRequest(sazumi_id: String, sazumi_state: Int) = act {
        tx {
            val sazumi_person = sazumi_dao.person(sazumi_id) ?: return@tx
            if (sazumi_person.sazumi_state == sazumi_state && (sazumi_state == Person.sazumi_sent || sazumi_state == Person.sazumi_asking)) {
                dismissRequest(sazumi_person)
            }
        }
        flush()
    }

    suspend fun openWith(sazumi_person: String) = withContext(Dispatchers.IO) { tx { openChat(sazumi_person) } }

    private fun confirmFriend(sazumi_id: String) {
        val sazumi_person = sazumi_dao.person(sazumi_id) ?: return
        sazumi_dao.dropSetting("request:$sazumi_id")
        sazumi_dao.dropSetting("check:$sazumi_id")
        sazumi_dao.updatePerson(sazumi_person.copy(sazumi_state = Person.sazumi_friend))
        openChat(sazumi_id)
    }

    private fun openChat(sazumi_person: String) {
        if (sazumi_dao.person(sazumi_person)?.sazumi_state != Person.sazumi_friend) return
        sazumi_dao.addChat(Chat(sazumi_person, sazumi_at = now()))
        sazumi_dao.chat(sazumi_person)?.takeIf { it.sazumi_state == Chat.sazumi_request }
            ?.let { sazumi_dao.updateChat(it.copy(sazumi_state = Chat.sazumi_active)) }
    }

    fun accept(sazumi_chat: String) = act {
        tx {
            val sazumi_row = sazumi_dao.chat(sazumi_chat)
            if (sazumi_row?.sazumi_group == true) {
                if (sazumi_row.sazumi_state == Chat.sazumi_request) sazumi_dao.updateChat(sazumi_row.copy(sazumi_state = Chat.sazumi_active))
            } else {
                val sazumi_person = sazumi_dao.person(sazumi_chat) ?: return@tx
                if (sazumi_person.sazumi_blocked || sazumi_person.sazumi_state != Person.sazumi_asking) return@tx
                sazumi_dao.setting("request:$sazumi_chat")?.let { friendEvent(sazumi_chat, "accept", it) }
                confirmFriend(sazumi_chat)
            }
        }
        flush()
        sazumi_files.trySend(Unit)
        look()
        seen(sazumi_chat)
    }

    fun deleteChat(sazumi_chat: String) = act {
        tx { dropChat(sazumi_chat) }
        flush()
    }

    private fun dropChat(sazumi_chat: String) {
        val sazumi_row = sazumi_dao.chat(sazumi_chat) ?: return
        if (sazumi_row.sazumi_group && sazumi_row.sazumi_state != Chat.sazumi_left) sayLeft(sazumi_row)
        sazumi_dao.messagesOf(sazumi_chat).forEach(::dropMessage)
        decodeInfo(sazumi_row.sazumi_photo)?.let { fileOf(it).delete() }
        sazumi_dao.dropChat(sazumi_chat)
        Notifier.forget(sazumi_app, listOf(sazumi_chat))
        sazumi_dao.person(sazumi_chat)?.takeIf { it.sazumi_state == Person.sazumi_asking }
            ?.let { dismissRequest(it) }
    }

    suspend fun block(sazumi_person: String) = withContext(Dispatchers.IO) {
        sazumi_server.fresh()
        sazumi_server.block(sazumi_me, sazumi_person)
        tx {
            sazumi_dao.dropWaitingFor(sazumi_person)
            sazumi_dao.person(sazumi_person)?.takeIf { it.sazumi_state == Person.sazumi_sent || it.sazumi_state == Person.sazumi_asking }?.let { clearRequest(it) }
            sazumi_dao.storiesOf(sazumi_person).forEach(::dropStory)
            if (sazumi_dao.chat(sazumi_person)?.sazumi_state == Chat.sazumi_request) dropChat(sazumi_person)
            sazumi_dao.person(sazumi_person)?.let { sazumi_dao.updatePerson(it.copy(sazumi_blocked = true)) }
        }
    }

    suspend fun unblock(sazumi_person: String) = withContext(Dispatchers.IO) {
        sazumi_server.fresh()
        sazumi_server.unblock(sazumi_me, sazumi_person)
        tx { sazumi_dao.person(sazumi_person)?.let { sazumi_dao.updatePerson(it.copy(sazumi_blocked = false)) } }
    }

    suspend fun code(sazumi_person: String): Fingerprint? = withContext(Dispatchers.IO) {
        if (sazumi_dao.identity(sazumi_person) == null) {
            sazumi_server.fresh()
            val sazumi_key = sazumi_server.people(listOf(sazumi_person)).firstOrNull()?.sazumi_identity ?: return@withContext null
            sazumi_crypto.withLock {
                tx { sazumi_store.saveIdentity(Signal.address(sazumi_person), IdentityKey(toBytes(sazumi_key))) }
            }
        }
        val sazumi_theirs = sazumi_store.getIdentity(Signal.address(sazumi_person)) ?: return@withContext null
        Signal.code(sazumi_me, sazumi_store.identityKeyPair.publicKey, sazumi_person, sazumi_theirs)
    }

    fun verify(sazumi_person: String, sazumi_on: Boolean) = act {
        tx { sazumi_dao.person(sazumi_person)?.let { sazumi_dao.updatePerson(it.copy(sazumi_verified = sazumi_on)) } }
    }

    suspend fun createGroup(sazumi_name: String, sazumi_picture: ByteArray?, sazumi_members: List<String>): String =
        withContext(Dispatchers.IO) {
            val sazumi_id = newId()
            updateGroup(sazumi_id, sazumi_name, sazumi_picture, listOf(sazumi_me) + sazumi_members, sazumi_create = true)
            sazumi_id
        }

    suspend fun updateGroup(
        sazumi_id: String,
        sazumi_name: String,
        sazumi_picture: ByteArray?,
        sazumi_members: List<String>,
        sazumi_create: Boolean = false,
    ): Unit = withContext(Dispatchers.IO) {
        val sazumi_old = if (sazumi_create) Chat(sazumi_id, true, sazumi_owner = sazumi_me, sazumi_at = now())
            else checkNotNull(sazumi_dao.chat(sazumi_id))
        check(sazumi_old.sazumi_group && sazumi_old.sazumi_owner == sazumi_me && sazumi_old.sazumi_state == Chat.sazumi_active)
        check(sazumi_me in sazumi_members && sazumi_members.size <= 50 && sazumi_members.distinct().size == sazumi_members.size)
        val sazumi_added = sazumi_members - sazumi_old.sazumi_people.toSet() - sazumi_me
        val sazumi_previous = decodeInfo(sazumi_old.sazumi_photo)
        val sazumi_plain = sazumi_picture ?: sazumi_previous?.let { plainOf(it) }
        tx {
            if (sazumi_create) check(sazumi_dao.addChat(sazumi_old) >= 0)
            else check(sazumi_dao.chat(sazumi_id) == sazumi_old)
            for (sazumi_id_new in sazumi_added) {
                val sazumi_person = sazumi_dao.person(sazumi_id_new)
                check(sazumi_person?.canInvite() == true)
            }
            val sazumi_info = sazumi_plain?.let { seal(it, "chat") }
            changeMembers(
                sazumi_old.copy(sazumi_name = sazumi_name, sazumi_photo = encodeInfo(sazumi_info), sazumi_photo_local = 1),
                sazumi_members,
            )
            sazumi_info?.let { sazumi_dao.addUpload(Upload(it.sazumi_path)) }
            val sazumi_payload = Payload(
                newId(), "group", sazumi_id, now(), sazumi_file = sazumi_info, sazumi_name = sazumi_name, sazumi_members = sazumi_members,
            )
            (sazumi_members - sazumi_me).forEach { queue(it, sazumi_payload, false) }
            (sazumi_old.sazumi_people - sazumi_members.toSet()).forEach { queue(it, sazumi_payload.copy(sazumi_file = null), false) }
        }
        if (sazumi_previous != null && sazumi_dao.waitingFile(sazumi_previous.sazumi_path) == 0) fileOf(sazumi_previous).delete()
        flush()
    }

    private fun sayLeft(sazumi_chat: Chat) = (sazumi_chat.sazumi_people - sazumi_me).forEach {
        queue(it, Payload(newId(), "group", sazumi_chat.sazumi_id, now(), sazumi_left = true), false)
    }

    fun leaveGroup(sazumi_id: String) = act {
        tx {
            val sazumi_chat = sazumi_dao.chat(sazumi_id)?.takeIf { it.sazumi_state != Chat.sazumi_left } ?: return@tx
            sayLeft(sazumi_chat)
            sazumi_dao.updateChat(sazumi_chat.copy(sazumi_state = Chat.sazumi_left))
            notice(sazumi_id, sazumi_me, "You left this group")
        }
        flush()
    }

    suspend fun shareStory(sazumi_text: String, sazumi_color: Int, sazumi_picture: ByteArray?, sazumi_audience: Int) =
        withContext(Dispatchers.IO) {
            val sazumi_kind = if (sazumi_picture == null) "text" else "photo"
            val sazumi_info = seal(sazumi_picture ?: sazumi_text.toByteArray(), "story")
            val sazumi_id = newId()
            val sazumi_at = now()
            tx {
                sazumi_dao.addStory(
                    Story(sazumi_id, sazumi_me, sazumi_kind, sazumi_text, sazumi_color, encodeInfo(sazumi_info), 1, sazumi_at, true)
                )
                put("audience:$sazumi_id", sazumi_audience.toString())
                val sazumi_targets = sazumi_dao.people().filter {
                    it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked &&
                        (sazumi_audience == 0 || sazumi_audience == 1 && it.sazumi_close)
                }
                if (sazumi_targets.isNotEmpty()) sazumi_dao.addUpload(Upload(sazumi_info.sazumi_path))
                val sazumi_payload = Payload(
                    sazumi_id, "story", "", sazumi_at, if (sazumi_picture == null) "" else sazumi_text,
                    sazumi_info, sazumi_kind = sazumi_kind, sazumi_color = sazumi_color,
                )
                sazumi_targets.forEach {
                    sazumi_dao.addTarget(StoryTarget(sazumi_id, it.sazumi_id))
                    queue(it.sazumi_id, sazumi_payload, true)
                }
            }
            flush()
        }

    private fun dropStory(sazumi_story: Story) {
        decodeInfo(sazumi_story.sazumi_file)?.let {
            fileOf(it).delete()
            if (sazumi_story.sazumi_owner == sazumi_me && sazumi_dao.targets(sazumi_story.sazumi_id).isNotEmpty()) {
                sazumi_dao.addTrash(Trash(it.sazumi_path))
            }
        }
        if (sazumi_story.sazumi_owner == sazumi_me) sazumi_dao.dropSetting("audience:${sazumi_story.sazumi_id}")
        sazumi_dao.dropTargets(sazumi_story.sazumi_id)
        sazumi_dao.dropViews(sazumi_story.sazumi_id)
        sazumi_dao.dropStory(sazumi_story.sazumi_id)
    }

    fun deleteStories(sazumi_ids: Set<String>) = act {
        tx {
            for (sazumi_id in sazumi_ids) {
                val sazumi_story = sazumi_dao.story(sazumi_id) ?: continue
                if (sazumi_story.sazumi_owner != sazumi_me) continue
                val sazumi_event = Payload(newId(), "story_delete", "", now(), sazumi_target = sazumi_id)
                sazumi_dao.targets(sazumi_id).forEach { queue(it.sazumi_person, sazumi_event, true) }
                dropStory(sazumi_story)
            }
        }
        sazumi_in.trySend(Unit)
        flush()
    }

    fun viewStory(sazumi_story: Story) = act {
        val sazumi_new = tx {
            val sazumi_row = sazumi_dao.story(sazumi_story.sazumi_id)?.takeIf { !it.sazumi_seen } ?: return@tx false
            sazumi_dao.updateStory(sazumi_row.copy(sazumi_seen = true))
            queue(sazumi_row.sazumi_owner, Payload(newId(), "story_view", "", now(), sazumi_target = sazumi_row.sazumi_id), true)
            true
        }
        if (sazumi_new) flush()
    }

    fun loveStory(sazumi_story: Story, sazumi_on: Boolean) = act {
        tx {
            val sazumi_row = sazumi_dao.story(sazumi_story.sazumi_id) ?: return@tx
            sazumi_dao.updateStory(sazumi_row.copy(sazumi_loved = sazumi_on))
            queue(
                sazumi_row.sazumi_owner,
                Payload(newId(), "story_love", "", now(), sazumi_target = sazumi_row.sazumi_id, sazumi_on = sazumi_on),
                true,
            )
        }
        flush()
    }

    fun replyStory(sazumi_story: Story, sazumi_text: String) = act {
        tx { openChat(sazumi_story.sazumi_owner) }
        post(
            sazumi_story.sazumi_owner,
            Payload(newId(), "story_reply", "", now(), sazumi_text.take(10_000), sazumi_reply = sazumi_story.sazumi_id),
        )
    }

    fun setClose(sazumi_person: String, sazumi_on: Boolean) = act {
        tx { sazumi_dao.person(sazumi_person)?.let { sazumi_dao.updatePerson(it.copy(sazumi_close = sazumi_on)) } }
    }

    fun typeIn(sazumi_chat_id: String) = act {
        val sazumi_now = now()
        synchronized(sazumi_typed) {
            if (sazumi_now - (sazumi_typed[sazumi_chat_id] ?: 0) < 3000) return@act
            sazumi_typed[sazumi_chat_id] = sazumi_now
        }
        tell(sazumi_chat_id, "")
    }

    fun doing(sazumi_chat_id: String, sazumi_kind: String) = act {
        repeat(40) {
            attempt { tell(sazumi_chat_id, sazumi_kind) }
            delay(3000)
        }
    }

    private suspend fun tell(sazumi_chat_id: String, sazumi_kind: String) {
        val sazumi_chat = sazumi_dao.chat(sazumi_chat_id) ?: return
        recipients(sazumi_chat).filter { sazumi_dao.person(it)?.sazumi_blocked == false }.take(10).forEach { sazumi_person ->
            sazumi_server.sazumi_client.channel("inbox:$sazumi_person") { isPrivate = true }
                .httpSend("typing", Typing(sazumi_me, wire(sazumi_chat_id), sazumi_kind))
        }
    }

    private fun showTyping(sazumi_note: Typing) {
        if (sazumi_dao.person(sazumi_note.sazumi_from)?.sazumi_blocked != false) return
        val sazumi_id = sazumi_note.sazumi_chat.ifEmpty { sazumi_note.sazumi_from }
        val sazumi_chat = sazumi_dao.chat(sazumi_id)?.takeIf { it.sazumi_state == Chat.sazumi_active } ?: return
        if (sazumi_chat.sazumi_group && sazumi_note.sazumi_from !in sazumi_chat.sazumi_people) return
        val sazumi_mark = TypingNow(sazumi_note.sazumi_from, now(), sazumi_note.sazumi_kind)
        sazumi_typing.update { it + (sazumi_id to sazumi_mark) }
        act {
            delay(5000)
            sazumi_typing.update { if (it[sazumi_id] == sazumi_mark) it - sazumi_id else it }
        }
    }

    private suspend fun stayConnected() {
        combine(
            combine(sazumi_front, sazumi_network, sazumi_stage, sazumi_calls.sazumi_now) { sazumi_a, sazumi_b, sazumi_c, sazumi_d ->
                (sazumi_a || sazumi_d != null) && sazumi_b && sazumi_c == Stage.Home
            }.distinctUntilChanged(),
            watchSwitch("online").distinctUntilChanged(),
            sazumi_restart,
        ) { sazumi_active, sazumi_visible, sazumi_turn -> Triple(sazumi_active, sazumi_visible, sazumi_turn) }
            .collectLatest { (sazumi_active, sazumi_visible) ->
                if (!sazumi_active) return@collectLatest
                try {
                    while (!attempt { sazumi_server.fresh() }) delay(5000)
                    attempt { live(sazumi_visible) }
                    delay(5000)
                    sazumi_restart.update { it + 1 }
                } finally {
                    withContext(NonCancellable) {
                        sazumi_online.value = emptySet()
                        attempt { sazumi_server.sazumi_client.realtime.removeAllChannels() }
                        sazumi_server.sazumi_client.realtime.disconnect()
                    }
                }
            }
    }

    private suspend fun live(sazumi_visible: Boolean): Unit = coroutineScope {
        val sazumi_client = sazumi_server.sazumi_client
        val sazumi_inbox = sazumi_client.channel("inbox:$sazumi_me") { isPrivate = true }
        val sazumi_rows = sazumi_inbox.postgresChangeFlow<PostgresAction.Insert>("public") {
            table = "sazumi_envelopes"
            filter("recipient", FilterOperator.EQ, sazumi_me)
        }
        launch { sazumi_rows.collect { sazumi_in.trySend(Unit) } }
        launch { sazumi_inbox.broadcastFlow<Typing>("typing").collect { showTyping(it) } }
        launch {
            sazumi_inbox.status.collect { if (it == RealtimeChannel.Status.SUBSCRIBED) sazumi_in.trySend(Unit) }
        }
        delay(100)
        sazumi_inbox.subscribe()
        launch { relay() }
        if (sazumi_visible) launch { sharePresence() }
        launch {
            while (true) {
                delay(30_000)
                sazumi_server.fresh()
                if (sazumi_dao.waiting().isNotEmpty()) sazumi_out.trySend(Unit)
                if (sazumi_client.realtime.status.value == Realtime.Status.DISCONNECTED) throw IllegalStateException()
            }
        }
        awaitCancellation()
    }

    private suspend fun sharePresence(): Unit = coroutineScope {
        val sazumi_client = sazumi_server.sazumi_client
        val sazumi_own = sazumi_client.channel("online:$sazumi_me") {
            isPrivate = true
            presence { key = sazumi_me }
        }
        launch { sazumi_own.presenceChangeFlow().collect {} }
        launch {
            sazumi_own.status.collect {
                if (it == RealtimeChannel.Status.SUBSCRIBED) {
                    attempt { sazumi_own.track(buildJsonObject { put("on", true) }) }
                }
            }
        }
        delay(100)
        sazumi_own.subscribe()
        val sazumi_watched = HashSet<String>()
        sazumi_dao.watchPeople().map { sazumi_people ->
            sazumi_people.filter { it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }.map { it.sazumi_id }.take(80)
        }.distinctUntilChanged().collect { sazumi_friends ->
            sazumi_friends.filter { sazumi_watched.add(it) }.forEach { sazumi_friend ->
                launch { watchFriend(sazumi_friend) }
            }
        }
    }

    private suspend fun watchFriend(sazumi_friend: String): Unit = coroutineScope {
        val sazumi_channel = sazumi_server.sazumi_client.channel("online:$sazumi_friend") { isPrivate = true }
        launch {
            sazumi_channel.presenceChangeFlow().collect { sazumi_change ->
                sazumi_online.update { sazumi_now ->
                    when (sazumi_friend) {
                        in sazumi_change.joins -> sazumi_now + sazumi_friend
                        in sazumi_change.leaves -> sazumi_now - sazumi_friend
                        else -> sazumi_now
                    }
                }
            }
        }
        delay(100)
        sazumi_channel.subscribe()
        awaitCancellation()
    }

    suspend fun backup(sazumi_stream: OutputStream, sazumi_password: String) = withContext(Dispatchers.IO) {
        Backup.write(sazumi_dao, sazumi_me, sealedFolder(), sazumi_stream, sazumi_password)
        put("backup", now().toString())
    }

    suspend fun restore(sazumi_stream: InputStream, sazumi_password: String) = withContext(Dispatchers.IO) {
        val sazumi_draft = File(sazumi_app.cacheDir, "restore")
        try {
            val sazumi_parts = Backup.read(sazumi_me, sazumi_draft, sazumi_stream, sazumi_password)
            sazumi_draft.listFiles().orEmpty().forEach {
                val sazumi_target = File(sealedFolder(), it.name)
                if (!sazumi_target.exists()) it.copyTo(sazumi_target)
            }
            tx {
                sazumi_parts.forEach { sazumi_part ->
                    Backup.merge(sazumi_dao, sazumi_part) { sazumi_message ->
                        val sazumi_chat = sazumi_dao.chat(sazumi_message.sazumi_chat)
                        if (sazumi_chat != null && sazumi_message.sazumi_sender == sazumi_me) resume(sazumi_chat, sazumi_message)
                    }
                }
            }
        } finally {
            sazumi_draft.deleteRecursively()
        }
        sazumi_files.trySend(Unit)
        sazumi_out.trySend(Unit)
        Unit
    }

    private fun resume(sazumi_chat: Chat, sazumi_message: Message) {
        val sazumi_info = decodeInfo(sazumi_message.sazumi_file)
        sazumi_info?.let { sazumi_dao.addUpload(Upload(it.sazumi_path)) }
        queueMessage(
            sazumi_chat,
            Payload(
                sazumi_message.sazumi_id, sazumi_message.sazumi_type, if (sazumi_chat.sazumi_group) sazumi_chat.sazumi_id else "",
                sazumi_message.sazumi_at, sazumi_message.sazumi_text, sazumi_info, sazumi_message.sazumi_reply,
                sazumi_seconds = sazumi_message.sazumi_seconds,
                sazumi_wave = sazumi_message.sazumi_wave.split(',').mapNotNull { it.toIntOrNull() },
                sazumi_width = sazumi_message.sazumi_width, sazumi_height = sazumi_message.sazumi_height,
                sazumi_link = decodeLink(sazumi_message.sazumi_link),
            ),
        )
    }

    suspend fun logOut() = withContext(Dispatchers.IO) {
        sazumi_calls.hangUp()
        withTimeoutOrNull(8000) {
            attempt { sazumi_server.fresh(); sazumi_server.dropPush(sazumi_me) }
            attempt { sazumi_server.signOut() }
        }
        sazumi_stage.value = Stage.Loading
        attempt { sazumi_server.forgetSession() }
        wipe()
        sazumi_stage.value = Stage.SignIn
    }

    suspend fun deleteAccount() = withContext(Dispatchers.IO) {
        sazumi_server.fresh()
        sazumi_server.deleteFaces(sazumi_me, "")
        sazumi_server.leave()
        sazumi_stage.value = Stage.Loading
        attempt { sazumi_server.forgetSession() }
        wipe()
        sazumi_stage.value = Stage.SignIn
    }

    private suspend fun wipe() = sazumi_in_lock.withLock {
        sazumi_out_lock.withLock {
            sazumi_file_lock.withLock {
                Notifier.clearAll(sazumi_app)
                sazumi_db.clearAllTables()
                File(sazumi_app.filesDir, "sealed").deleteRecursively()
                sazumi_app.cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
                sazumi_me = ""
            }
        }
    }
}
