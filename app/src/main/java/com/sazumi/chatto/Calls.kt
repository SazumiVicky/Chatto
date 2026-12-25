package com.sazumi.chatto

import android.annotation.SuppressLint
import android.app.Application
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import livekit.org.webrtc.DataChannel
import livekit.org.webrtc.IceCandidate
import livekit.org.webrtc.MediaConstraints
import livekit.org.webrtc.MediaStream
import livekit.org.webrtc.PeerConnection
import livekit.org.webrtc.PeerConnectionFactory
import livekit.org.webrtc.SdpObserver
import livekit.org.webrtc.SessionDescription
import livekit.org.webrtc.audio.JavaAudioDeviceModule
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class CallPhase { Ringing, Calling, Connecting, Talking, Ended }

data class CallNow(
    val sazumi_id: String,
    val sazumi_person: String,
    val sazumi_incoming: Boolean,
    val sazumi_phase: CallPhase,
    val sazumi_since: Long = 0,
    val sazumi_muted: Boolean = false,
    val sazumi_speaker: Boolean = false,
    val sazumi_weak: Boolean = false,
    val sazumi_note: String = "",
)

class Calls(private val sazumi_app: Application, private val sazumi_engine: Engine) {
    private val sazumi_scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> })
    private val sazumi_audio by lazy { sazumi_app.getSystemService(AudioManager::class.java) }
    private val sazumi_ear by lazy {
        sazumi_app.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "chatto:call").apply { setReferenceCounted(false) }
    }
    private val sazumi_focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        ).build()
    }
    private var sazumi_line: CallLine? = null
    private var sazumi_work: Job? = null
    private var sazumi_lost: Job? = null
    private var sazumi_renewal: Job? = null
    private var sazumi_tone: ToneGenerator? = null
    private var sazumi_offer = ""
    private var sazumi_turn = 0
    private val sazumi_early = ArrayList<String>()

    val sazumi_now = MutableStateFlow<CallNow?>(null)
    val sazumi_answering = MutableStateFlow("")

    private fun active() = sazumi_now.value?.takeIf { it.sazumi_phase != CallPhase.Ended }

    private fun change(sazumi_edit: (CallNow) -> CallNow) = sazumi_now.update { it?.let(sazumi_edit) }

    fun place(sazumi_person: String) {
        sazumi_scope.launch {
            if (active() != null) return@launch
            val sazumi_id = UUID.randomUUID().toString()
            sazumi_now.value = CallNow(sazumi_id, sazumi_person, false, CallPhase.Calling)
            begin()
            sazumi_tone = runCatching {
                ToneGenerator(AudioManager.STREAM_VOICE_CALL, 60).apply { startTone(ToneGenerator.TONE_SUP_RINGTONE) }
            }.getOrNull()
            work {
                val sazumi_open = connect(sazumi_id, sazumi_person)
                sazumi_engine.sendCall(sazumi_person, sazumi_id, "offer", sazumi_open.offer(false))
                sazumi_open.release()
                repeat(30) {
                    delay(1500)
                    sazumi_engine.look()
                }
                close("No answer", "No answer", true)
            }
        }
    }

    fun accept() {
        sazumi_scope.launch {
            val sazumi_call = active()?.takeIf { it.sazumi_phase == CallPhase.Ringing } ?: return@launch
            sazumi_work?.cancel()
            Notifier.hush(sazumi_app)
            change { it.copy(sazumi_phase = CallPhase.Connecting) }
            begin()
            work {
                val sazumi_open = connect(sazumi_call.sazumi_id, sazumi_call.sazumi_person)
                sazumi_engine.sendCall(sazumi_call.sazumi_person, sazumi_call.sazumi_id, "answer", sazumi_open.answer(sazumi_offer))
                sazumi_open.release()
                awaitTalking()
            }
        }
    }

    fun hangUp() {
        sazumi_scope.launch {
            when (active()?.sazumi_phase) {
                CallPhase.Ringing -> close("Call declined", "Declined call", true, sazumi_dismiss = true)
                null -> Unit
                else -> close("Call ended", "Cancelled call", true, sazumi_dismiss = true)
            }
        }
    }

    fun mute() {
        val sazumi_on = !(active() ?: return).sazumi_muted
        change { it.copy(sazumi_muted = sazumi_on) }
        sazumi_line?.mute(sazumi_on)
    }

    fun speaker() {
        val sazumi_on = !(active() ?: return).sazumi_speaker
        change { it.copy(sazumi_speaker = sazumi_on) }
        route(sazumi_on)
    }

    fun take(sazumi_sender: String, sazumi_payload: Payload, sazumi_over: Boolean) {
        sazumi_scope.launch {
            val sazumi_id = sazumi_payload.sazumi_target
            val sazumi_call = active()
            if (sazumi_payload.sazumi_kind == "offer") {
                val sazumi_old = System.currentTimeMillis() - sazumi_payload.sazumi_at > 120_000
                when {
                    sazumi_call?.sazumi_id == sazumi_id -> Unit
                    sazumi_over || sazumi_old -> sazumi_engine.logCall(sazumi_id, sazumi_sender, true, "Missed call", 0)
                    sazumi_call != null -> {
                        sazumi_engine.sendCall(sazumi_sender, sazumi_id, "busy")
                        sazumi_engine.logCall(sazumi_id, sazumi_sender, true, "Missed call", 0)
                    }
                    else -> ring(sazumi_id, sazumi_sender, sazumi_payload.sazumi_text)
                }
                return@launch
            }
            if (sazumi_call == null || sazumi_call.sazumi_id != sazumi_id || sazumi_call.sazumi_person != sazumi_sender) return@launch
            when (sazumi_payload.sazumi_kind) {
                "answer" -> if (sazumi_call.sazumi_phase == CallPhase.Calling) {
                    val sazumi_open = sazumi_line ?: return@launch
                    sazumi_work?.cancel()
                    quiet()
                    change { it.copy(sazumi_phase = CallPhase.Connecting) }
                    work {
                        sazumi_open.accept(sazumi_payload.sazumi_text)
                        awaitTalking()
                    }
                }
                "ice" -> sazumi_line?.add(sazumi_payload.sazumi_text) ?: sazumi_early.add(sazumi_payload.sazumi_text)
                "restart" -> if (sazumi_call.sazumi_incoming) {
                    val sazumi_open = sazumi_line ?: return@launch
                    sazumi_renewal?.cancel()
                    sazumi_renewal = launch {
                        val sazumi_text = sazumi_open.answer(sazumi_payload.sazumi_text)
                        sazumi_engine.sendCall(sazumi_sender, sazumi_id, "restarted", sazumi_text, sazumi_payload.sazumi_turn)
                        sazumi_open.release()
                    }
                }
                "restarted" -> if (sazumi_payload.sazumi_turn == sazumi_turn) sazumi_line?.accept(sazumi_payload.sazumi_text)
                "busy" -> close("Busy right now", "Busy", false)
                "end" -> when (sazumi_call.sazumi_phase) {
                    CallPhase.Ringing -> close("Missed call", "Missed call", false)
                    CallPhase.Calling -> close("Call declined", "Declined", false)
                    else -> close("Call ended", "Failed call", false)
                }
            }
        }
    }

    private fun ring(sazumi_id: String, sazumi_person: String, sazumi_text: String) {
        sazumi_offer = sazumi_text
        sazumi_answering.value = ""
        val sazumi_call = CallNow(sazumi_id, sazumi_person, true, CallPhase.Ringing)
        sazumi_now.value = sazumi_call
        sazumi_scope.launch { sazumi_engine.relay() }
        work {
            Notifier.ring(sazumi_app, sazumi_engine.personOf(sazumi_person), sazumi_id)
            repeat(25) {
                delay(2000)
                sazumi_engine.look()
            }
            close("Missed call", "Missed call", false)
        }
    }

    private fun work(sazumi_block: suspend () -> Unit) {
        sazumi_work = sazumi_scope.launch {
            try {
                sazumi_block()
            } catch (sazumi_error: CancellationException) {
                throw sazumi_error
            } catch (sazumi_error: Exception) {
                close("Couldn’t connect", "Failed call", true)
            }
        }
    }

    private suspend fun awaitTalking() {
        repeat(27) {
            if (active()?.sazumi_phase != CallPhase.Connecting) return
            if (it == 6 || it == 16) renew()
            sazumi_engine.look()
            delay(1500)
        }
        if (active()?.sazumi_phase == CallPhase.Connecting) close("Couldn’t connect", "Failed call", true)
    }

    private suspend fun connect(sazumi_id: String, sazumi_person: String): CallLine {
        val sazumi_servers = sazumi_engine.relay()
        val sazumi_new = CallLine(sazumi_app, sazumi_servers, { trickle(sazumi_id, sazumi_person) }) { sazumi_state ->
            sazumi_scope.launch { if (active()?.sazumi_id == sazumi_id) follow(sazumi_state) }
        }
        sazumi_line = sazumi_new
        sazumi_new.mute(active()?.sazumi_muted == true)
        sazumi_early.forEach(sazumi_new::add)
        sazumi_early.clear()
        return sazumi_new
    }

    private fun trickle(sazumi_id: String, sazumi_person: String) {
        sazumi_scope.launch {
            delay(200)
            if (active()?.sazumi_id != sazumi_id) return@launch
            val sazumi_text = sazumi_line?.drain().orEmpty()
            if (sazumi_text.isNotEmpty()) sazumi_engine.sendCall(sazumi_person, sazumi_id, "ice", sazumi_text)
        }
    }

    private fun renew() {
        val sazumi_call = active()?.takeIf { !it.sazumi_incoming } ?: return
        val sazumi_open = sazumi_line ?: return
        val sazumi_mark = ++sazumi_turn
        sazumi_renewal?.cancel()
        sazumi_renewal = sazumi_scope.launch {
            val sazumi_text = sazumi_open.offer(true)
            sazumi_engine.sendCall(sazumi_call.sazumi_person, sazumi_call.sazumi_id, "restart", sazumi_text, sazumi_mark)
            sazumi_open.release()
        }
    }

    private fun follow(sazumi_state: PeerConnection.PeerConnectionState) {
        when (sazumi_state) {
            PeerConnection.PeerConnectionState.CONNECTED -> {
                sazumi_lost?.cancel()
                change {
                    it.copy(
                        sazumi_phase = CallPhase.Talking, sazumi_weak = false,
                        sazumi_since = if (it.sazumi_since > 0) it.sazumi_since else SystemClock.elapsedRealtime(),
                    )
                }
            }
            PeerConnection.PeerConnectionState.DISCONNECTED, PeerConnection.PeerConnectionState.FAILED -> {
                if (active()?.sazumi_phase != CallPhase.Talking || sazumi_lost?.isActive == true) return
                sazumi_lost = sazumi_scope.launch {
                    delay(1500)
                    change { it.copy(sazumi_weak = true) }
                    repeat(3) {
                        renew()
                        repeat(4) {
                            sazumi_engine.look()
                            delay(2000)
                        }
                    }
                    close("Connection lost", "Failed call", true)
                }
            }
            else -> Unit
        }
    }

    private fun begin() {
        runCatching { sazumi_app.startService(Intent(sazumi_app, CallService::class.java)) }
        sazumi_audio.requestAudioFocus(sazumi_focus)
        sazumi_audio.mode = AudioManager.MODE_IN_COMMUNICATION
        route(false)
    }

    @SuppressLint("WakelockTimeout")
    @Suppress("DEPRECATION")
    private fun route(sazumi_loud: Boolean, sazumi_ending: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 31) {
            val sazumi_device = sazumi_audio.availableCommunicationDevices
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (sazumi_loud && sazumi_device != null) sazumi_audio.setCommunicationDevice(sazumi_device)
            else sazumi_audio.clearCommunicationDevice()
        } else {
            sazumi_audio.isSpeakerphoneOn = sazumi_loud
        }
        if (!sazumi_ending) runCatching { if (sazumi_loud) sazumi_ear.release() else sazumi_ear.acquire() }
    }

    private fun quiet() {
        sazumi_tone?.release()
        sazumi_tone = null
    }

    private fun close(sazumi_note: String, sazumi_record: String, sazumi_tell: Boolean, sazumi_dismiss: Boolean = false) {
        val sazumi_call = active() ?: return
        val sazumi_talked = sazumi_call.sazumi_since > 0
        val sazumi_seconds = if (sazumi_talked) ((SystemClock.elapsedRealtime() - sazumi_call.sazumi_since) / 1000).toInt().coerceAtLeast(1) else 0
        sazumi_now.value = if (sazumi_dismiss) null else sazumi_call.copy(sazumi_phase = CallPhase.Ended, sazumi_note = sazumi_note)
        sazumi_lost?.cancel()
        sazumi_work?.cancel()
        sazumi_renewal?.cancel()
        sazumi_answering.value = ""
        sazumi_offer = ""
        sazumi_early.clear()
        sazumi_scope.launch {
            if (sazumi_tell) sazumi_engine.sendCall(sazumi_call.sazumi_person, sazumi_call.sazumi_id, "end")
            sazumi_engine.logCall(
                sazumi_call.sazumi_id, sazumi_call.sazumi_person, sazumi_call.sazumi_incoming,
                if (sazumi_talked) "Voice call" else sazumi_record, sazumi_seconds,
            )
        }
        if (!sazumi_dismiss) sazumi_scope.launch {
            delay(1600)
            sazumi_now.update { if (it?.sazumi_id == sazumi_call.sazumi_id) null else it }
        }
        val sazumi_previous = sazumi_line
        sazumi_line = null
        runCatching { Notifier.hush(sazumi_app) }
        runCatching { quiet() }
        if (sazumi_call.sazumi_phase != CallPhase.Ringing) {
            runCatching { if (sazumi_ear.isHeld) sazumi_ear.release() }
            runCatching { route(false, sazumi_ending = true) }
            runCatching { sazumi_audio.mode = AudioManager.MODE_NORMAL }
            runCatching { sazumi_audio.abandonAudioFocusRequest(sazumi_focus) }
            runCatching { sazumi_app.stopService(Intent(sazumi_app, CallService::class.java)) }
        }
        sazumi_previous?.close()
    }
}

private class CallLine(
    sazumi_context: Context,
    sazumi_relays: List<RelayRow>,
    private val sazumi_found: () -> Unit,
    private val sazumi_change: (PeerConnection.PeerConnectionState) -> Unit,
) : PeerConnection.Observer {
    @Volatile
    private var sazumi_gathered = CompletableDeferred<Unit>()

    @Volatile
    private var sazumi_held = true
    private var sazumi_known = false
    private val sazumi_waiting = ArrayList<String>()
    private val sazumi_paths = ArrayList<String>()
    private val sazumi_module: JavaAudioDeviceModule
    private val sazumi_factory: PeerConnectionFactory
    private val sazumi_peer: PeerConnection

    init {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(sazumi_context).createInitializationOptions()
        )
        sazumi_module = JavaAudioDeviceModule.builder(sazumi_context)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        sazumi_factory = PeerConnectionFactory.builder().setAudioDeviceModule(sazumi_module).createPeerConnectionFactory()
        val sazumi_servers = sazumi_relays.map {
            PeerConnection.IceServer.builder(it.sazumi_urls).setUsername(it.sazumi_username).setPassword(it.sazumi_credential).createIceServer()
        }
        val sazumi_setup = PeerConnection.RTCConfiguration(sazumi_servers).apply {
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        sazumi_peer = sazumi_factory.createPeerConnection(sazumi_setup, this) ?: throw IOException("No connection")
    }

    private val sazumi_source = sazumi_factory.createAudioSource(MediaConstraints())
    private val sazumi_track = sazumi_factory.createAudioTrack("voice", sazumi_source).also { sazumi_peer.addTrack(it, listOf("chatto")) }

    suspend fun offer(sazumi_again: Boolean): String {
        val sazumi_wish = MediaConstraints()
        if (sazumi_again) sazumi_wish.mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
        val sazumi_made = describe { sazumi_peer.createOffer(it, sazumi_wish) }
        return settle(sazumi_made)
    }

    suspend fun answer(sazumi_offer: String): String {
        learn(SessionDescription.Type.OFFER, sazumi_offer)
        val sazumi_made = describe { sazumi_peer.createAnswer(it, MediaConstraints()) }
        return settle(sazumi_made)
    }

    suspend fun accept(sazumi_answer: String) = learn(SessionDescription.Type.ANSWER, sazumi_answer)

    private suspend fun learn(sazumi_type: SessionDescription.Type, sazumi_text: String) {
        describe { sazumi_peer.setRemoteDescription(it, SessionDescription(sazumi_type, sazumi_text)) }
        sazumi_known = true
        sazumi_waiting.forEach(::add)
        sazumi_waiting.clear()
    }

    private suspend fun settle(sazumi_made: SessionDescription?): String {
        if (sazumi_made == null) throw IOException("No description")
        sazumi_held = true
        val sazumi_ready = CompletableDeferred<Unit>()
        sazumi_gathered = sazumi_ready
        describe { sazumi_peer.setLocalDescription(it, sazumi_made) }
        withTimeoutOrNull(1500) { sazumi_ready.await() }
        synchronized(sazumi_paths) { sazumi_paths.clear() }
        return sazumi_peer.localDescription.description
    }

    fun add(sazumi_text: String) {
        if (!sazumi_known) {
            sazumi_waiting += sazumi_text
            return
        }
        sazumi_text.lines().forEach { sazumi_path ->
            val sazumi_parts = sazumi_path.split(' ', limit = 3)
            val sazumi_index = sazumi_parts.getOrNull(1)?.toIntOrNull()
            if (sazumi_parts.size == 3 && sazumi_index != null) {
                sazumi_peer.addIceCandidate(IceCandidate(sazumi_parts[0], sazumi_index, sazumi_parts[2]))
            }
        }
    }

    fun release() {
        sazumi_held = false
        sazumi_found()
    }

    fun drain(): String = if (sazumi_held) "" else synchronized(sazumi_paths) {
        sazumi_paths.joinToString("\n").also { sazumi_paths.clear() }
    }

    private suspend fun describe(sazumi_start: (SdpObserver) -> Unit): SessionDescription? = suspendCancellableCoroutine { sazumi_wait ->
        sazumi_start(object : SdpObserver {
            override fun onCreateSuccess(sazumi_made: SessionDescription) = sazumi_wait.resume(sazumi_made)

            override fun onSetSuccess() = sazumi_wait.resume(null)

            override fun onCreateFailure(sazumi_reason: String) = sazumi_wait.resumeWithException(IOException("Call failed"))

            override fun onSetFailure(sazumi_reason: String) = sazumi_wait.resumeWithException(IOException("Call failed"))
        })
    }

    fun mute(sazumi_on: Boolean) {
        sazumi_track.setEnabled(!sazumi_on)
    }

    fun close() {
        sazumi_peer.dispose()
        sazumi_track.dispose()
        sazumi_source.dispose()
        sazumi_factory.dispose()
        sazumi_module.release()
    }

    override fun onConnectionChange(sazumi_state: PeerConnection.PeerConnectionState) = sazumi_change(sazumi_state)

    override fun onIceGatheringChange(sazumi_state: PeerConnection.IceGatheringState) {
        if (sazumi_state == PeerConnection.IceGatheringState.COMPLETE) sazumi_gathered.complete(Unit)
    }

    override fun onSignalingChange(sazumi_state: PeerConnection.SignalingState) = Unit

    override fun onIceConnectionChange(sazumi_state: PeerConnection.IceConnectionState) = Unit

    override fun onIceConnectionReceivingChange(sazumi_on: Boolean) = Unit

    override fun onIceCandidate(sazumi_candidate: IceCandidate) {
        synchronized(sazumi_paths) {
            sazumi_paths += "${sazumi_candidate.sdpMid} ${sazumi_candidate.sdpMLineIndex} ${sazumi_candidate.sdp}"
        }
        if (" typ relay" in sazumi_candidate.sdp) sazumi_gathered.complete(Unit)
        if (!sazumi_held) sazumi_found()
    }

    override fun onIceCandidatesRemoved(sazumi_candidates: Array<IceCandidate>) = Unit

    override fun onAddStream(sazumi_stream: MediaStream) = Unit

    override fun onRemoveStream(sazumi_stream: MediaStream) = Unit

    override fun onDataChannel(sazumi_channel: DataChannel) = Unit

    override fun onRenegotiationNeeded() = Unit
}

class CallService : Service() {
    override fun onBind(sazumi_intent: Intent?): IBinder? = null

    override fun onStartCommand(sazumi_intent: Intent?, sazumi_flags: Int, sazumi_start: Int): Int {
        val sazumi_calls = (application as App).sazumi_engine.sazumi_calls
        if (sazumi_calls.sazumi_now.value == null) {
            stopSelf()
        } else {
            runCatching {
                ServiceCompat.startForeground(this, 3, Notifier.talking(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            }
        }
        return START_NOT_STICKY
    }
}

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(sazumi_context: Context, sazumi_intent: Intent) =
        (sazumi_context.applicationContext as App).sazumi_engine.sazumi_calls.hangUp()
}
