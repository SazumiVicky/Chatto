package com.sazumi.chatto

import android.Manifest
import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

private val sazumi_halo = Color(0xFFF1FCFE)
private val sazumi_stop = Color(0xFFC22F45)
private val sazumi_go = Color(0xFF0E7F5C)

@Composable
private fun rememberMicrophone(sazumi_action: () -> Unit): () -> Unit {
    val sazumi_context = LocalContext.current
    val sazumi_launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) sazumi_action()
        else Toast.makeText(sazumi_context, "Allow the microphone for Chatto in your phone settings to make calls.", Toast.LENGTH_LONG).show()
    }
    return {
        if (sazumi_context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) sazumi_action()
        else sazumi_launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}

@Composable
fun rememberCall(sazumi_person: String): () -> Unit {
    val sazumi_engine = LocalEngine.current
    return rememberMicrophone { sazumi_engine.sazumi_calls.place(sazumi_person) }
}

@Composable
private fun talkTime(sazumi_call: CallNow): String {
    var sazumi_time by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(sazumi_call.sazumi_phase) {
        while (sazumi_call.sazumi_phase == CallPhase.Talking) {
            sazumi_time = SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    val sazumi_seconds = ((sazumi_time - sazumi_call.sazumi_since) / 1000).toInt().coerceAtLeast(0)
    return when (sazumi_call.sazumi_phase) {
        CallPhase.Ringing -> "Voice call"
        CallPhase.Calling -> "Calling…"
        CallPhase.Connecting -> "Connecting…"
        CallPhase.Talking -> if (sazumi_call.sazumi_weak) "Reconnecting…" else "${(sazumi_seconds / 60).toString().padStart(2, '0')}:${(sazumi_seconds % 60).toString().padStart(2, '0')}"
        CallPhase.Ended -> sazumi_call.sazumi_note
    }
}

@Composable
fun CallFrame(sazumi_content: @Composable () -> Unit) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_call by sazumi_engine.sazumi_calls.sazumi_now.collectAsStateWithLifecycle()
    val sazumi_shown = sazumi_call
    var sazumi_small by rememberSaveable(sazumi_shown?.sazumi_id) { mutableStateOf(false) }
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_person = sazumi_people.firstOrNull { it.sazumi_id == sazumi_shown?.sazumi_person } ?: Person(sazumi_shown?.sazumi_person.orEmpty())
    val sazumi_bar = sazumi_shown != null && sazumi_small
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (sazumi_shown != null && sazumi_small) {
                Row(
                    Modifier.fillMaxWidth().background(sazumi_coral).statusBarsPadding().tap("Return to call") { sazumi_small = false }
                        .heightIn(min = 48.dp).padding(horizontal = 20.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                ) {
                    Glyph(Icons.sazumi_phone, 20.dp)
                    Txt(sazumi_person.sazumi_title, Modifier.weight(1f), sazumi_weight = 700, sazumi_lines = 1)
                    Txt(talkTime(sazumi_shown), sazumi_weight = 600, sazumi_lines = 1)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().then(if (sazumi_bar) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
                sazumi_content()
            }
        }
        if (sazumi_shown != null && !sazumi_small) {
            val sazumi_locked = sazumi_context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
            CallScreen(sazumi_shown, sazumi_person, if (sazumi_locked) null else ({ sazumi_small = true }))
        }
    }
}

@Composable
private fun CallScreen(sazumi_call: CallNow, sazumi_person: Person, sazumi_shrink: (() -> Unit)?) {
    val sazumi_calls = LocalEngine.current.sazumi_calls
    val sazumi_answering by sazumi_calls.sazumi_answering.collectAsStateWithLifecycle()
    val sazumi_accept = rememberMicrophone { sazumi_calls.accept() }
    BackHandler { sazumi_shrink?.invoke() }
    LaunchedEffect(sazumi_answering, sazumi_call.sazumi_id) {
        if (sazumi_answering == sazumi_call.sazumi_id && sazumi_call.sazumi_phase == CallPhase.Ringing) {
            sazumi_calls.sazumi_answering.value = ""
            sazumi_accept()
        }
    }
    val sazumi_live = sazumi_call.sazumi_phase != CallPhase.Ended
    val sazumi_drift = rememberInfiniteTransition(label = "sea").animateFloat(
        0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "sea",
    )
    Column(
        Modifier.fillMaxSize().clipToBounds().sea(sazumi_drift).clickable(remember { MutableInteractionSource() }, null, onClick = {})
            .safeDrawingPadding().padding(20.dp, 8.dp, 20.dp, 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.align(Alignment.Start).height(48.dp)) {
            if (sazumi_shrink != null) IconButton(Icons.sazumi_back, "Back to chat", Modifier.offset(x = (-8).dp), sazumi_action = sazumi_shrink)
        }
        Txt(
            sazumi_person.sazumi_title, Modifier.padding(top = 14.dp), 38, 800,
            sazumi_line_height = 1.2f, sazumi_spacing = -.04f, sazumi_align = TextAlign.Center, sazumi_lines = 2,
        )
        Txt(talkTime(sazumi_call), Modifier.padding(top = 2.dp), 18, 600, sazumi_align = TextAlign.Center)
        TalkBars(sazumi_call.sazumi_phase == CallPhase.Talking && !sazumi_call.sazumi_muted)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val sazumi_size = minOf(maxWidth, maxHeight, 340.dp)
            if (sazumi_live) repeat(3) { Halo(it, Modifier.size(sazumi_size)) }
            Breathing(sazumi_live) {
                Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, sazumi_size * .64f, (sazumi_size.value * .3f).toInt())
            }
        }
        if (sazumi_call.sazumi_phase == CallPhase.Ringing) {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), Arrangement.spacedBy(12.dp)) {
                Wide("Decline", sazumi_stop, Modifier.weight(1f)) { sazumi_calls.hangUp() }
                Wide("Answer", sazumi_go, Modifier.weight(1f), sazumi_accept)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), Arrangement.SpaceEvenly) {
                Tool(Icons.sazumi_mic_off, "Mute", sazumi_call.sazumi_muted) { sazumi_calls.mute() }
                Tool(Icons.sazumi_speaker, "Speaker", sazumi_call.sazumi_speaker) { sazumi_calls.speaker() }
            }
            Wide("End call", sazumi_stop, Modifier.padding(top = 24.dp).fillMaxWidth()) { sazumi_calls.hangUp() }
        }
    }
}

@Composable
private fun Wide(sazumi_text: String, sazumi_fill: Color, sazumi_modifier: Modifier, sazumi_action: () -> Unit) = Box(
    sazumi_modifier.tap(sazumi_action = sazumi_action).clip(RoundedCornerShape(32.dp)).background(sazumi_fill)
        .heightIn(min = 64.dp).padding(horizontal = 16.dp),
    Alignment.Center,
) { Txt(sazumi_text, sazumi_size = 18, sazumi_weight = 800, sazumi_color = Color.White, sazumi_align = TextAlign.Center) }

@Composable
private fun Tool(sazumi_icon: ImageVector, sazumi_text: String, sazumi_on: Boolean, sazumi_action: () -> Unit) {
    val sazumi_fill by animateColorAsState(if (sazumi_on) sazumi_plum else Color.White, tween(160), label = "tool")
    Column(
        Modifier.width(96.dp).tap(sazumi_state = if (sazumi_on) "On" else "Off", sazumi_action = sazumi_action),
        Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(68.dp).background(sazumi_fill, CircleShape), Alignment.Center) {
            Glyph(sazumi_icon, 28.dp, sazumi_color = if (sazumi_on) Color.White else sazumi_plum)
        }
        Txt(sazumi_text, sazumi_size = 15, sazumi_weight = 700, sazumi_lines = 1)
    }
}

@Composable
private fun Halo(sazumi_index: Int, sazumi_modifier: Modifier) {
    val sazumi_wave = rememberInfiniteTransition(label = "halo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "halo",
    )
    Box(sazumi_modifier.graphicsLayer {
        val sazumi_at = (sazumi_wave.value + sazumi_index / 3f) % 1f
        scaleX = .62f + .42f * sazumi_at
        scaleY = scaleX
        alpha = .85f * if (sazumi_at < .25f) sazumi_at * 4 else (1f - sazumi_at) / .75f
    }.background(sazumi_halo, CircleShape))
}

@Composable
private fun Breathing(sazumi_on: Boolean, sazumi_content: @Composable () -> Unit) {
    val sazumi_breath = rememberInfiniteTransition(label = "breath").animateFloat(
        1f, 1.045f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath",
    )
    Box(Modifier.graphicsLayer {
        scaleX = if (sazumi_on) sazumi_breath.value else 1f
        scaleY = scaleX
    }) { sazumi_content() }
}

@Composable
private fun TalkBars(sazumi_on: Boolean) = Row(
    Modifier.padding(top = 8.dp).height(34.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
) {
    if (!sazumi_on) return@Row
    val sazumi_loop = rememberInfiniteTransition(label = "bars")
    listOf(700, 550, 800, 600, 720).forEach { sazumi_length ->
        val sazumi_tall = sazumi_loop.animateFloat(
            1f, 2.6f, infiniteRepeatable(tween(sazumi_length / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bar",
        )
        Box(Modifier.graphicsLayer { scaleY = sazumi_tall.value }.size(5.dp, 9.dp).background(sazumi_plum, RoundedCornerShape(3.dp)))
    }
}

@Composable
fun CallsScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_calls by remember { sazumi_engine.sazumi_dao.watchCalls() }.collectAsStateWithLifecycle(null)
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_names = remember(sazumi_people) { sazumi_people.associateBy { it.sazumi_id } }
    Column(Modifier.fillMaxSize().background(sazumi_paper)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 30.dp, 30.dp)).sea()
                .statusBarsPadding().padding(20.dp, 16.dp, 20.dp, 20.dp).heightIn(min = 48.dp),
            Alignment.CenterStart,
        ) { Txt("Calls", sazumi_size = 30, sazumi_weight = 800, sazumi_spacing = -.04f) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp, 10.dp)) {
            items(sazumi_calls.orEmpty(), { it.sazumi_id }) { sazumi_call ->
                val sazumi_person = sazumi_names[sazumi_call.sazumi_chat] ?: Person(sazumi_call.sazumi_chat)
                CallLogLine(sazumi_call, sazumi_person, sazumi_call.sazumi_sender == sazumi_engine.sazumi_me) {
                    sazumi_nav.go("room:${sazumi_call.sazumi_chat}")
                }
            }
            if (sazumi_calls?.isEmpty() == true) item("empty") {
                Txt(
                    "No calls yet. Open a chat and tap the phone to call a friend.",
                    Modifier.fillMaxWidth().padding(vertical = 40.dp), sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center,
                )
            }
        }
        BottomBar(sazumi_nav, "calls")
    }
}

@Composable
private fun CallLogLine(sazumi_call: Message, sazumi_person: Person, sazumi_own: Boolean, sazumi_open: () -> Unit) {
    val sazumi_dial = rememberCall(sazumi_person.sazumi_id)
    val sazumi_missed = !sazumi_own && sazumi_call.sazumi_text == "Missed call"
    Row(
        Modifier.fillMaxWidth().tap(sazumi_action = sazumi_open).heightIn(min = 74.dp).padding(vertical = 6.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 54.dp, 20)
        Column(Modifier.weight(1f)) {
            Txt(sazumi_person.sazumi_title, sazumi_size = 17, sazumi_weight = 700, sazumi_lines = 1)
            Txt(
                "${if (sazumi_own) "Outgoing" else "Incoming"}, " +
                    Notifier.preview("call", sazumi_call.sazumi_text, sazumi_call.sazumi_seconds).replaceFirstChar { it.lowercase() },
                sazumi_size = 14, sazumi_color = if (sazumi_missed) sazumi_wine else sazumi_quiet, sazumi_lines = 1,
            )
        }
        Txt(shortOf(sazumi_call.sazumi_at), sazumi_size = 13, sazumi_color = sazumi_quiet)
        if (sazumi_person.sazumi_state == Person.sazumi_friend && !sazumi_person.sazumi_blocked) {
            IconButton(Icons.sazumi_phone, "Call ${sazumi_person.sazumi_title}", sazumi_action = sazumi_dial)
        }
    }
}
