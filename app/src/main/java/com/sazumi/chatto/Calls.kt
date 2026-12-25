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
    private var sazumi_tone: ToneGenerator? = null
    private var sazumi_offer = ""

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
                val sazumi_text = connect(sazumi_id).offer()
                sazumi_engine.sendCall(sazumi_person, sazumi_id, "offer", sazumi_text)
                repeat(15) {
                    delay(3000)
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
                val sazumi_text = connect(sazumi_call.sazumi_id).answer(sazumi_offer)
                sazumi_engine.sendCall(sazumi_call.sazumi_person, sazumi_call.sazumi_id, "answer", sazumi_text)
                awaitTalking()
            }
        }
    }

    fun hangUp() {
        sazumi_scope.launch {
            when (active()?.sazumi_phase) {
                CallPhase.Ringing -> close("Call declined", "Declined call", true)
                null -> Unit
                else -> close("Call ended", "Cancelled call", true)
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
        work {
            Notifier.ring(sazumi_app, sazumi_engine.personOf(sazumi_person), sazumi_id)
            delay(50_000)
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
        delay(35_000)
        if (active()?.sazumi_phase == CallPhase.Connecting) close("Couldn’t connect", "Failed call", true)
    }

    private suspend fun connect(sazumi_id: String): CallLine {
        val sazumi_servers = sazumi_engine.relay()
        val sazumi_new = CallLine(sazumi_app, sazumi_servers) { sazumi_state ->
            sazumi_scope.launch { if (active()?.sazumi_id == sazumi_id) follow(sazumi_state) }
        }
        sazumi_line = sazumi_new
        sazumi_new.mute(active()?.sazumi_muted == true)
        return sazumi_new
    }

    private fun follow(sazumi_state: PeerConnection.PeerConnectionState) {
        when (sazumi_state) {
            PeerConnection.PeerConnectionState.CONNECTED -> {
                sazumi_lost?.cancel()
                change {
                    if (it.sazumi_since > 0) it
                    else it.copy(sazumi_phase = CallPhase.Talking, sazumi_since = SystemClock.elapsedRealtime())
                }
            }
            PeerConnection.PeerConnectionState.DISCONNECTED -> {
                sazumi_lost?.cancel()
                sazumi_lost = sazumi_scope.launch {
                    delay(12_000)
                    close("Connection lost", "Failed call", true)
                }
            }
            PeerConnection.PeerConnectionState.FAILED ->
                if (active()?.sazumi_phase == CallPhase.Talking) close("Connection lost", "Failed call", true)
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
    private fun route(sazumi_loud: Boolean) {
        if (Build.VERSION.SDK_INT >= 31) {
            val sazumi_device = sazumi_audio.availableCommunicationDevices
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (sazumi_loud && sazumi_device != null) sazumi_audio.setCommunicationDevice(sazumi_device)
            else sazumi_audio.clearCommunicationDevice()
        } else {
            sazumi_audio.isSpeakerphoneOn = sazumi_loud
        }
        runCatching { if (sazumi_loud) sazumi_ear.release() else sazumi_ear.acquire() }
    }

    private fun quiet() {
        sazumi_tone?.release()
        sazumi_tone = null
    }

    private fun close(sazumi_note: String, sazumi_record: String, sazumi_tell: Boolean) {
        val sazumi_call = active() ?: return
        val sazumi_talked = sazumi_call.sazumi_since > 0
        val sazumi_seconds = if (sazumi_talked) ((SystemClock.elapsedRealtime() - sazumi_call.sazumi_since) / 1000).toInt().coerceAtLeast(1) else 0
        sazumi_now.value = sazumi_call.copy(sazumi_phase = CallPhase.Ended, sazumi_note = sazumi_note)
        sazumi_answering.value = ""
        sazumi_offer = ""
        Notifier.hush(sazumi_app)
        quiet()
        sazumi_line?.close()
        sazumi_line = null
        if (sazumi_call.sazumi_phase != CallPhase.Ringing) {
            route(false)
            runCatching { sazumi_ear.release() }
            sazumi_audio.mode = AudioManager.MODE_NORMAL
            sazumi_audio.abandonAudioFocusRequest(sazumi_focus)
            sazumi_app.stopService(Intent(sazumi_app, CallService::class.java))
        }
        sazumi_scope.launch {
            if (sazumi_tell) sazumi_engine.sendCall(sazumi_call.sazumi_person, sazumi_call.sazumi_id, "end")
            sazumi_engine.logCall(
                sazumi_call.sazumi_id, sazumi_call.sazumi_person, sazumi_call.sazumi_incoming,
                if (sazumi_talked) "Voice call" else sazumi_record, sazumi_seconds,
            )
        }
        sazumi_scope.launch {
            delay(1600)
            sazumi_now.update { if (it?.sazumi_id == sazumi_call.sazumi_id) null else it }
        }
        sazumi_lost?.cancel()
        sazumi_work?.cancel()
    }
}

private class CallLine(
    sazumi_context: Context,
    sazumi_relays: List<RelayRow>,
    private val sazumi_change: (PeerConnection.PeerConnectionState) -> Unit,
) : PeerConnection.Observer {
    private val sazumi_gathered = CompletableDeferred<Unit>()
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
        sazumi_peer = sazumi_factory.createPeerConnection(PeerConnection.RTCConfiguration(sazumi_servers), this)
            ?: throw IOException("No connection")
    }

    private val sazumi_source = sazumi_factory.createAudioSource(MediaConstraints())
    private val sazumi_track = sazumi_factory.createAudioTrack("voice", sazumi_source).also { sazumi_peer.addTrack(it, listOf("chatto")) }

    suspend fun offer(): String {
        val sazumi_made = describe { sazumi_peer.createOffer(it, MediaConstraints()) }
        return settle(sazumi_made)
    }

    suspend fun answer(sazumi_offer: String): String {
        describe { sazumi_peer.setRemoteDescription(it, SessionDescription(SessionDescription.Type.OFFER, sazumi_offer)) }
        val sazumi_made = describe { sazumi_peer.createAnswer(it, MediaConstraints()) }
        return settle(sazumi_made)
    }

    suspend fun accept(sazumi_answer: String) {
        describe { sazumi_peer.setRemoteDescription(it, SessionDescription(SessionDescription.Type.ANSWER, sazumi_answer)) }
    }

    private suspend fun settle(sazumi_made: SessionDescription?): String {
        if (sazumi_made == null) throw IOException("No description")
        describe { sazumi_peer.setLocalDescription(it, sazumi_made) }
        withTimeoutOrNull(3000) { sazumi_gathered.await() }
        return sazumi_peer.localDescription.description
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

    override fun onIceCandidate(sazumi_candidate: IceCandidate) = Unit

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
