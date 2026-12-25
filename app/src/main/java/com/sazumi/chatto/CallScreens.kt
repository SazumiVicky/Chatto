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
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
private fun TalkTime(sazumi_call: CallNow, sazumi_modifier: Modifier, sazumi_size: Int) {
    var sazumi_time by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(sazumi_call.sazumi_phase) {
        while (sazumi_call.sazumi_phase == CallPhase.Talking) {
            sazumi_time = SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    val sazumi_seconds = ((sazumi_time - sazumi_call.sazumi_since) / 1000).toInt().coerceAtLeast(0)
    val sazumi_text = when (sazumi_call.sazumi_phase) {
        CallPhase.Ringing -> "Voice call"
        CallPhase.Calling -> "Calling…"
        CallPhase.Connecting -> "Connecting…"
        CallPhase.Talking -> if (sazumi_call.sazumi_weak) "Reconnecting…" else "${(sazumi_seconds / 60).toString().padStart(2, '0')}:${(sazumi_seconds % 60).toString().padStart(2, '0')}"
        CallPhase.Ended -> sazumi_call.sazumi_note
    }
    Txt(sazumi_text, sazumi_modifier, sazumi_size, 600, sazumi_align = TextAlign.Center)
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
                    Modifier.fillMaxWidth().background(sazumi_peach).statusBarsPadding().sides().tap("Return to call") { sazumi_small = false }
                        .heightIn(min = 48.dp).padding(horizontal = 20.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                ) {
                    Glyph(Icons.sazumi_phone, 20.dp, sazumi_color = sazumi_berry)
                    Txt(sazumi_person.sazumi_title, Modifier.weight(1f), sazumi_weight = 700, sazumi_lines = 1)
                    TalkTime(sazumi_shown, Modifier, 15)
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
    BoxWithConstraints(
        Modifier.fillMaxSize().background(sazumi_top).clickable(remember { MutableInteractionSource() }, null, onClick = {}).safeDrawingPadding(),
    ) {
        val sazumi_wide = maxWidth > maxHeight
        val sazumi_face = minOf(196.dp, maxHeight * if (sazumi_wide) .42f else .32f)
        if (sazumi_wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Caller(sazumi_call, sazumi_person, sazumi_face, Modifier.weight(1f))
                Tools(sazumi_call, sazumi_calls, sazumi_accept, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Caller(sazumi_call, sazumi_person, sazumi_face, Modifier.weight(1f).padding(20.dp, 48.dp, 20.dp, 0.dp))
                Tools(sazumi_call, sazumi_calls, sazumi_accept, Modifier.padding(bottom = 40.dp))
            }
        }
        if (sazumi_shrink != null) IconButton(Icons.sazumi_shrink, "Back to chat", Modifier.padding(start = 8.dp, top = 4.dp), sazumi_action = sazumi_shrink)
    }
}

@Composable
private fun Caller(sazumi_call: CallNow, sazumi_person: Person, sazumi_size: Dp, sazumi_modifier: Modifier) = Column(
    sazumi_modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally,
) {
    Avatar(
        sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, sazumi_size, (sazumi_size.value / 3).toInt(),
        Modifier.zoom(rememberPop(Unit)), Color.White,
    )
    Txt(
        sazumi_person.sazumi_title, Modifier.padding(top = if (sazumi_size < 150.dp) 14.dp else 30.dp), 34, 800,
        sazumi_line_height = 1.15f, sazumi_spacing = -.03f, sazumi_align = TextAlign.Center, sazumi_lines = 2,
    )
    TalkTime(sazumi_call, Modifier.padding(top = 6.dp), 18)
}

@Composable
private fun Tools(sazumi_call: CallNow, sazumi_calls: Calls, sazumi_accept: () -> Unit, sazumi_modifier: Modifier) {
    val sazumi_ringing = sazumi_call.sazumi_phase == CallPhase.Ringing
    Row(sazumi_modifier.center(440.dp).padding(horizontal = if (sazumi_ringing) 48.dp else 20.dp), Arrangement.SpaceBetween) {
        if (sazumi_ringing) {
            Tool(Icons.sazumi_phone, "Decline", sazumi_wine, Color.White, 135f) { sazumi_calls.hangUp() }
            Tool(Icons.sazumi_phone, "Answer", sazumi_ok, Color.White, sazumi_action = sazumi_accept)
        } else {
            Toggle(Icons.sazumi_mic_off, "Mute", sazumi_call.sazumi_muted) { sazumi_calls.mute() }
            Toggle(Icons.sazumi_speaker, "Speaker", sazumi_call.sazumi_speaker) { sazumi_calls.speaker() }
            Tool(Icons.sazumi_phone, "End call", sazumi_wine, Color.White, 135f) { sazumi_calls.hangUp() }
        }
    }
}

@Composable
private fun Toggle(sazumi_icon: ImageVector, sazumi_text: String, sazumi_on: Boolean, sazumi_action: () -> Unit) {
    val sazumi_fill by animateColorAsState(if (sazumi_on) sazumi_plum else Color.White, quick(), label = "fill")
    val sazumi_ink by animateColorAsState(if (sazumi_on) Color.White else sazumi_plum, quick(), label = "ink")
    Tool(sazumi_icon, sazumi_text, sazumi_fill, sazumi_ink, 0f, if (sazumi_on) "On" else "Off", sazumi_action)
}

@Composable
private fun Tool(
    sazumi_icon: ImageVector,
    sazumi_text: String,
    sazumi_fill: Color,
    sazumi_ink: Color,
    sazumi_turn: Float = 0f,
    sazumi_state: String? = null,
    sazumi_action: () -> Unit,
) = Column(
    Modifier.width(92.dp).tap(sazumi_state = sazumi_state, sazumi_action = sazumi_action),
    Arrangement.spacedBy(9.dp), Alignment.CenterHorizontally,
) {
    Box(Modifier.size(68.dp).background(sazumi_fill, CircleShape), Alignment.Center) {
        Glyph(sazumi_icon, 27.dp, Modifier.rotate(sazumi_turn), sazumi_ink)
    }
    Txt(sazumi_text, sazumi_size = 14, sazumi_weight = 600, sazumi_lines = 1)
}

@Composable
fun CallsScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_calls by remember { sazumi_engine.sazumi_dao.watchCalls() }.collectAsStateWithLifecycle(null)
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_names = remember(sazumi_people) { sazumi_people.associateBy { it.sazumi_id } }
    val sazumi_parts = remember(sazumi_calls) { sazumi_calls.orEmpty().partition { daysAgo(it.sazumi_at) == 0 } }
    var sazumi_target by remember { mutableStateOf(Person("")) }
    var sazumi_asking by remember { mutableStateOf(false) }
    val sazumi_dial = rememberCall(sazumi_target.sazumi_id)
    val sazumi_scope = rememberCoroutineScope()
    var sazumi_clearing by remember { mutableStateOf(false) }
    var sazumi_held by remember { mutableStateOf<Held<Message>?>(null) }
    val sazumi_shift = remember { Animatable(0f) }
    val sazumi_frame = remember { arrayOfNulls<LayoutCoordinates>(1) }

    fun release(sazumi_after: () -> Unit = {}) {
        if (sazumi_shift.targetValue == 0f) return
        sazumi_scope.launch {
            sazumi_shift.animateTo(0f, quick())
            sazumi_held = null
            sazumi_after()
        }
    }

    Box(Modifier.fillMaxSize().background(sazumi_paper).onGloballyPositioned { sazumi_frame[0] = it }) {
        Column(Modifier.fillMaxSize().frost(sazumi_shift)) {
            Row(
                Modifier.fillMaxWidth().background(sazumi_top).statusBarsPadding().sides().center().padding(20.dp, 6.dp, 12.dp, 16.dp).heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt("Calls", Modifier.weight(1f), 26, 800, sazumi_spacing = -.03f)
                if (sazumi_calls?.isNotEmpty() == true) {
                    Box(Modifier.tap { sazumi_clearing = true }.heightIn(min = 44.dp).padding(horizontal = 8.dp), Alignment.Center) {
                        Txt("Clear all", sazumi_weight = 700)
                    }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().sides(), contentPadding = PaddingValues(top = 16.dp, bottom = 8.dp)) {
                listOf("Today" to sazumi_parts.first, "Earlier" to sazumi_parts.second).forEach { (sazumi_name, sazumi_list) ->
                    if (sazumi_list.isNotEmpty()) item(sazumi_name) {
                        Txt(sazumi_name, Modifier.center().padding(20.dp, if (sazumi_name == "Today") 0.dp else 12.dp, 20.dp, 4.dp), 14, 700, sazumi_quiet)
                    }
                    items(sazumi_list, { it.sazumi_id }) { sazumi_call ->
                        val sazumi_person = sazumi_names[sazumi_call.sazumi_chat] ?: Person(sazumi_call.sazumi_chat)
                        CallLogLine(
                            sazumi_call, sazumi_person, sazumi_call.sazumi_sender == sazumi_engine.sazumi_me,
                            Modifier.animateItem(fadeInSpec = null, placementSpec = calm(), fadeOutSpec = quick()).graphicsLayer {
                                alpha = if (sazumi_held?.sazumi_item?.sazumi_id == sazumi_call.sazumi_id) 0f else 1f
                            },
                            {
                                sazumi_target = sazumi_person
                                sazumi_asking = true
                            },
                            { sazumi_place ->
                                val sazumi_home = sazumi_frame[0]
                                if (sazumi_held == null && sazumi_home?.isAttached == true && sazumi_place.isAttached) {
                                    sazumi_held = Held(sazumi_call, sazumi_home.localPositionOf(sazumi_place, Offset.Zero).round(), sazumi_place.size.width)
                                }
                            },
                        ) { sazumi_nav.go("room:${sazumi_call.sazumi_chat}") }
                    }
                }
                if (sazumi_calls?.isEmpty() == true) item("empty") {
                    Txt(
                        "No calls yet. Open a chat and tap the phone to call a friend.",
                        Modifier.fillMaxWidth().padding(20.dp, 40.dp), sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center,
                    )
                }
            }
            BottomBar(sazumi_nav, "calls")
        }
        sazumi_held?.let { sazumi_holding ->
            val sazumi_call = sazumi_holding.sazumi_item
            FocusMenu(
                sazumi_holding, false, sazumi_shift, null, null,
                listOf(
                    Choice(Icons.sazumi_chats, "Open chat") { release { sazumi_nav.go("room:${sazumi_call.sazumi_chat}") } },
                    Choice(Icons.sazumi_trash, "Delete call", true) { release { sazumi_engine.deleteMessage(sazumi_call) } },
                ),
                { release() },
            ) {
                CallLogLine(
                    sazumi_call, sazumi_names[sazumi_call.sazumi_chat] ?: Person(sazumi_call.sazumi_chat), sazumi_call.sazumi_sender == sazumi_engine.sazumi_me,
                    Modifier.drawBehind {
                        val sazumi_inset = 8.dp.toPx()
                        drawRoundRect(Color.White, Offset(sazumi_inset, 0f), Size(size.width - 2 * sazumi_inset, size.height), CornerRadius(18.dp.toPx()))
                    },
                    { release() },
                ) { release() }
            }
        }
        if (sazumi_asking) AskCall(sazumi_target.sazumi_title, { sazumi_asking = false }, sazumi_dial)
        if (sazumi_clearing) {
            Ask(
                "Clear call history?", "All calls are removed from this list and from your chats on this phone. They can’t be brought back.", "Clear all",
                sazumi_close = { sazumi_clearing = false },
            ) { sazumi_engine.clearCalls() }
        }
    }
}

@Composable
private fun CallLogLine(
    sazumi_call: Message,
    sazumi_person: Person,
    sazumi_own: Boolean,
    sazumi_modifier: Modifier,
    sazumi_dial: () -> Unit,
    sazumi_hold: ((LayoutCoordinates) -> Unit)? = null,
    sazumi_open: () -> Unit,
) {
    val sazumi_place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val sazumi_ink = if (!sazumi_own && sazumi_call.sazumi_text == "Missed call") sazumi_wine else sazumi_quiet
    Row(
        sazumi_modifier.center().onGloballyPositioned { sazumi_place[0] = it }.tap(
            sazumi_hold = if (sazumi_hold == null) null else ({ sazumi_place[0]?.let(sazumi_hold) }),
            sazumi_action = sazumi_open,
        ).heightIn(min = 70.dp).padding(20.dp, 6.dp, 8.dp, 6.dp),
        Arrangement.spacedBy(13.dp), Alignment.CenterVertically,
    ) {
        Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 50.dp, 16)
        Column(Modifier.weight(1f)) {
            Named(sazumi_person.sazumi_title, sazumi_person.sazumi_official)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(
                    if (sazumi_own) Icons.sazumi_outgoing else Icons.sazumi_incoming, 16.dp,
                    Modifier.semantics { contentDescription = if (sazumi_own) "Outgoing" else "Incoming" }, sazumi_ink,
                )
                Txt(
                    if (sazumi_call.sazumi_seconds > 0) clock(sazumi_call.sazumi_seconds) else sazumi_call.sazumi_text,
                    sazumi_size = 14, sazumi_color = sazumi_ink, sazumi_lines = 1,
                )
            }
        }
        Txt(shortOf(sazumi_call.sazumi_at), sazumi_size = 13, sazumi_color = sazumi_quiet)
        if (sazumi_person.sazumi_state == Person.sazumi_friend && !sazumi_person.sazumi_blocked) {
            IconButton(Icons.sazumi_phone, "Call ${sazumi_person.sazumi_title}", sazumi_color = sazumi_berry, sazumi_action = sazumi_dial)
        }
    }
}
