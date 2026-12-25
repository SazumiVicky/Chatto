package com.sazumi.chatto

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RoomScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_chat by remember { sazumi_dao.watchChat(sazumi_id) }.collectAsStateWithLifecycle(null)
    val sazumi_people by remember { sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    var sazumi_limit by rememberSaveable { mutableIntStateOf(80) }
    val sazumi_messages by remember(sazumi_limit) { sazumi_dao.watchRoom(sazumi_id, sazumi_limit) }.collectAsStateWithLifecycle(null)
    val sazumi_loves by remember { sazumi_dao.watchLoves(sazumi_id) }.collectAsStateWithLifecycle(emptyList())
    val sazumi_online by sazumi_engine.sazumi_online.collectAsStateWithLifecycle()
    val sazumi_typing by sazumi_engine.sazumi_typing.collectAsStateWithLifecycle()
    val sazumi_names = remember(sazumi_people) { sazumi_people.associateBy { it.sazumi_id } }
    val sazumi_person = sazumi_names[sazumi_id]
    val sazumi_list = sazumi_messages.orEmpty()
    val sazumi_by_id = remember(sazumi_list) { sazumi_list.associateBy { it.sazumi_id } }
    val sazumi_loves_by = remember(sazumi_loves) { sazumi_loves.groupBy { it.sazumi_message } }
    val sazumi_known = remember { HashSet<String>() }
    val sazumi_moving = remember { HashSet<String>() }
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_player = remember { VoicePlayer(sazumi_engine, sazumi_scope) { sazumi_problem = "This voice message can’t be played." } }
    val sazumi_dial = rememberCall(sazumi_id)
    val sazumi_state = rememberLazyListState()
    var sazumi_reply by rememberSaveable { mutableStateOf("") }
    var sazumi_menu by remember { mutableStateOf(false) }
    var sazumi_held by remember { mutableStateOf<Held?>(null) }
    val sazumi_shift = remember { Animatable(0f) }
    val sazumi_frame = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var sazumi_doomed by remember { mutableStateOf<Message?>(null) }
    var sazumi_viewed by remember { mutableStateOf<Message?>(null) }
    var sazumi_once by remember { mutableStateOf<Message?>(null) }
    var sazumi_sending by rememberSaveable { mutableStateOf<Uri?>(null) }
    val sazumi_packing by sazumi_engine.sazumi_packing.collectAsStateWithLifecycle()
    var sazumi_ask by remember { mutableStateOf("") }
    val sazumi_now_typing = sazumi_typing[sazumi_id]
    val sazumi_can_call = sazumi_chat?.sazumi_group == false && sazumi_chat?.sazumi_state == Chat.sazumi_active &&
        sazumi_person?.sazumi_state == Person.sazumi_friend && sazumi_person.sazumi_blocked == false
    val sazumi_title = if (sazumi_chat?.sazumi_group == true) sazumi_chat?.sazumi_name.orEmpty() else sazumi_person?.sazumi_title.orEmpty()

    if (sazumi_messages != null) {
        if (sazumi_known.isEmpty()) sazumi_known += ""
        else sazumi_list.take(3).filter { it.sazumi_id !in sazumi_known }.forEach { sazumi_moving += it.sazumi_id }
        sazumi_list.forEach { sazumi_known += it.sazumi_id }
    }

    DisposableEffect(Unit) { onDispose { sazumi_player.stop() } }
    LifecycleResumeEffect(sazumi_id) {
        sazumi_engine.sazumi_open_chat = sazumi_id
        sazumi_engine.seen(sazumi_id)
        onPauseOrDispose { if (sazumi_engine.sazumi_open_chat == sazumi_id) sazumi_engine.sazumi_open_chat = "" }
    }
    LaunchedEffect(sazumi_list.firstOrNull()?.sazumi_id, sazumi_now_typing != null) {
        if (sazumi_engine.sazumi_open_chat == sazumi_id) sazumi_engine.seen(sazumi_id)
        if (sazumi_state.firstVisibleItemIndex <= 2 || sazumi_list.firstOrNull()?.sazumi_sender == sazumi_me) sazumi_state.animateScrollToItem(0)
    }
    LaunchedEffect(sazumi_chat?.sazumi_group) { if (sazumi_chat?.sazumi_group == false) sazumi_engine.refreshPerson(sazumi_id) }
    val sazumi_near_end by remember { derivedStateOf { sazumi_state.firstVisibleItemIndex > sazumi_limit - 40 } }
    LaunchedEffect(sazumi_near_end) { if (sazumi_near_end && sazumi_list.size >= sazumi_limit) sazumi_limit += 80 }

    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) sazumi_sending = it
    }

    fun release() {
        if (sazumi_shift.targetValue == 0f) return
        sazumi_scope.launch {
            sazumi_shift.animateTo(0f, tween(180, easing = sazumi_smooth))
            sazumi_held = null
        }
    }

    fun open(sazumi_message: Message) {
        when {
            sazumi_message.sazumi_type == "call" -> if (sazumi_can_call) sazumi_dial()
            sazumi_message.sazumi_local != 1 -> Unit
            sazumi_message.sazumi_once -> if (sazumi_message.sazumi_sender != sazumi_me) {
                sazumi_player.stop()
                sazumi_once = sazumi_message
            }
            sazumi_message.sazumi_type == "photo" || sazumi_message.sazumi_type == "video" -> {
                sazumi_player.stop()
                sazumi_viewed = sazumi_message
            }
        }
    }

    AskNotifications(sazumi_list.any { it.sazumi_sender == sazumi_me && it.sazumi_type != "notice" })

    Box(Modifier.fillMaxSize().background(sazumi_paper).onGloballyPositioned { sazumi_frame[0] = it }) {
        Column(Modifier.fillMaxSize().graphicsLayer {
            val sazumi_blur = 22.dp.toPx() * sazumi_shift.value
            clip = sazumi_blur > 1f
            renderEffect = if (sazumi_blur > 1f) BlurEffect(sazumi_blur, sazumi_blur, TileMode.Clamp) else null
        }) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 75.dp).padding(6.dp, 6.dp, 8.dp, 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(Icons.sazumi_back, "Back to chats") { sazumi_nav.back() }
                Row(
                    Modifier.weight(1f).tap {
                        sazumi_nav.go(if (sazumi_chat?.sazumi_group == true) "group:$sazumi_id" else "person:$sazumi_id")
                    }.heightIn(min = 48.dp),
                    Arrangement.spacedBy(13.dp),
                    Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(46.dp)) {
                        Avatar(
                            sazumi_id, sazumi_title,
                            if (sazumi_chat?.sazumi_group == true) sazumi_chat?.sazumi_photo?.takeIf { sazumi_chat?.sazumi_photo_local == 1 }.orEmpty()
                            else sazumi_person?.sazumi_photo.orEmpty(),
                            46.dp, 19, sazumi_hidden = sazumi_chat?.sazumi_state == Chat.sazumi_request,
                        )
                        if (sazumi_id in sazumi_online) OnlineDot(Modifier.align(Alignment.BottomEnd).offset(1.dp, 1.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Txt(sazumi_title, sazumi_size = 18, sazumi_weight = 800, sazumi_line_height = 1.25f, sazumi_spacing = -.02f, sazumi_lines = 1)
                        val sazumi_note = when {
                            sazumi_now_typing != null && sazumi_chat?.sazumi_group == true ->
                                "${sazumi_names[sazumi_now_typing.sazumi_person]?.sazumi_title ?: "Someone"} is typing…"
                            sazumi_now_typing != null -> "typing…"
                            sazumi_id in sazumi_online -> "Online"
                            sazumi_chat?.sazumi_group == true -> "${sazumi_chat?.sazumi_people?.size ?: 0} people"
                            sazumi_person?.sazumi_verified == true -> "Verified"
                            else -> sazumi_person?.sazumi_username?.takeIf { it.isNotEmpty() }?.let { "@$it" }.orEmpty()
                        }
                        val sazumi_ink = when {
                            sazumi_now_typing != null -> sazumi_rose
                            sazumi_id in sazumi_online -> Color(0xFF14784F)
                            else -> sazumi_soft
                        }
                        if (sazumi_note.isNotEmpty()) Txt(sazumi_note, sazumi_size = 14, sazumi_weight = 600, sazumi_line_height = 1.3f, sazumi_color = sazumi_ink, sazumi_lines = 1)
                    }
                }
                if (sazumi_can_call) IconButton(Icons.sazumi_phone, "Call $sazumi_title", sazumi_size = 25.dp, sazumi_action = sazumi_dial)
                IconButton(Icons.sazumi_more, "More options") { sazumi_menu = true }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(sazumi_line))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), sazumi_state, PaddingValues(16.dp, 12.dp, 16.dp, 10.dp),
                reverseLayout = true, verticalArrangement = Arrangement.Bottom,
            ) {
                if (sazumi_now_typing != null) item("typing") { TypingBubble("$sazumi_title is typing") }
                itemsIndexed(sazumi_list, { _, sazumi_message -> sazumi_message.sazumi_id }) { sazumi_index, sazumi_message ->
                    val sazumi_older = sazumi_list.getOrNull(sazumi_index + 1)
                    val sazumi_new_day = sazumi_older == null || daysAgo(sazumi_older.sazumi_at) != daysAgo(sazumi_message.sazumi_at)
                    val sazumi_joined = !sazumi_new_day && sazumi_older?.sazumi_sender == sazumi_message.sazumi_sender &&
                        sazumi_older.sazumi_type != "notice" && sazumi_message.sazumi_type != "notice"
                    Column(Modifier.fillMaxWidth().padding(top = if (sazumi_joined) 3.dp else 10.dp), Arrangement.spacedBy(10.dp)) {
                        if (sazumi_new_day) Txt(
                            dayOf(sazumi_message.sazumi_at),
                            Modifier.align(Alignment.CenterHorizontally).padding(vertical = 4.dp).background(sazumi_field, RoundedCornerShape(14.dp)).padding(12.dp, 4.dp),
                            13, 600, sazumi_quiet,
                        )
                        if (sazumi_message.sazumi_type == "notice") {
                            Txt(
                                sazumi_message.sazumi_text, Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp),
                                13, 600, sazumi_quiet, sazumi_align = TextAlign.Center,
                            )
                        } else {
                            Bubble(
                                sazumi_message, sazumi_message.sazumi_sender == sazumi_me,
                                if (sazumi_chat?.sazumi_group == true && !sazumi_joined) nameOf(sazumi_message, sazumi_names, sazumi_me) else "",
                                quoteOf(sazumi_message, sazumi_by_id, sazumi_names, sazumi_me),
                                sazumi_loves_by[sazumi_message.sazumi_id].orEmpty(),
                                sazumi_me, sazumi_player, sazumi_chat?.sazumi_state == Chat.sazumi_request,
                                sazumi_moving.remove(sazumi_message.sazumi_id), sazumi_held?.sazumi_message?.sazumi_id == sazumi_message.sazumi_id,
                                { sazumi_place ->
                                    val sazumi_room = sazumi_frame[0]
                                    if (sazumi_held == null && sazumi_room?.isAttached == true && sazumi_place.isAttached) {
                                        sazumi_held = Held(
                                            sazumi_message, sazumi_room.localPositionOf(sazumi_place, Offset.Zero).round(), sazumi_place.size.width,
                                        )
                                    }
                                }, { open(sazumi_message) },
                            )
                        }
                    }
                }
                if (sazumi_messages != null && sazumi_chat != null && sazumi_list.size < sazumi_limit) item("lock") {
                    LockNote(sazumi_chat?.sazumi_group == true) { sazumi_nav.go("code:$sazumi_id") }
                }
            }
            Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))) {
                when {
                    sazumi_chat == null -> Unit
                    sazumi_chat?.sazumi_state == Chat.sazumi_request -> RequestBar(sazumi_title, sazumi_chat?.sazumi_group == true, {
                        sazumi_engine.accept(sazumi_id)
                    }, {
                        sazumi_engine.deleteChat(sazumi_id)
                        sazumi_nav.back()
                    }) { sazumi_ask = "block" }
                    sazumi_chat?.sazumi_state == Chat.sazumi_left -> Txt(
                        "You can no longer send messages here.", Modifier.fillMaxWidth().padding(20.dp, 18.dp),
                        15, 600, sazumi_quiet, sazumi_align = TextAlign.Center,
                    )
                    sazumi_person?.sazumi_blocked == true -> Box(Modifier.padding(14.dp, 8.dp, 14.dp, 18.dp)) {
                        SoftButton("Unblock $sazumi_title") {
                            sazumi_scope.launch { runCatching { sazumi_engine.unblock(sazumi_id) }.onFailure { sazumi_problem = explain(it) } }
                        }
                    }
                    else -> {
                        if (sazumi_id in sazumi_packing) {
                            Txt("Preparing to send…", Modifier.fillMaxWidth().padding(top = 8.dp), 13, 600, sazumi_quiet, sazumi_align = TextAlign.Center)
                        }
                        val sazumi_quoted = sazumi_by_id[sazumi_reply]
                        if (sazumi_quoted != null) {
                            Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Quote(
                                    (if (sazumi_quoted.sazumi_sender == sazumi_me) "You" else sazumi_names[sazumi_quoted.sazumi_sender]?.sazumi_title.orEmpty()) to
                                        Notifier.preview(sazumi_quoted.sazumi_type, sazumi_quoted.sazumi_text, sazumi_quoted.sazumi_seconds),
                                    Modifier.weight(1f),
                                    sazumi_field,
                                )
                                IconButton(Icons.sazumi_close, "Cancel reply", sazumi_size = 20.dp) { sazumi_reply = "" }
                            }
                        }
                        Composer(sazumi_id, {
                            sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }, {
                            sazumi_engine.sendText(sazumi_id, it, sazumi_reply)
                            sazumi_reply = ""
                        }, { sazumi_problem = it }) {
                            sazumi_engine.sendVoice(sazumi_id, it, sazumi_reply)
                            sazumi_reply = ""
                        }
                    }
                }
            }
        }
        if (sazumi_menu) RoomMenu(sazumi_id, sazumi_chat, sazumi_person, sazumi_nav, { sazumi_menu = false }) { sazumi_ask = it }
        sazumi_held?.let { sazumi_holding ->
            val sazumi_message = sazumi_by_id[sazumi_holding.sazumi_message.sazumi_id] ?: sazumi_holding.sazumi_message
            val sazumi_own = sazumi_message.sazumi_sender == sazumi_me
            val sazumi_mark = sazumi_loves_by[sazumi_message.sazumi_id]?.firstOrNull { it.sazumi_person == sazumi_me }?.sazumi_emoji?.ifEmpty { "❤️" }
            val sazumi_talk = sazumi_message.sazumi_type != "call" && sazumi_message.sazumi_type != "gone"
            val sazumi_can = sazumi_talk && sazumi_chat?.sazumi_state == Chat.sazumi_active && sazumi_person?.sazumi_blocked != true
            FocusMenu(
                sazumi_holding, sazumi_own, sazumi_shift, sazumi_mark,
                if (sazumi_can) ({ sazumi_emoji ->
                    sazumi_engine.love(sazumi_message, sazumi_emoji != sazumi_mark, sazumi_emoji)
                    release()
                }) else null,
                buildList {
                    if (sazumi_can) add(Choice(Icons.sazumi_reply, "Reply") { sazumi_reply = sazumi_message.sazumi_id; release() })
                    if (sazumi_talk && sazumi_message.sazumi_text.isNotEmpty()) {
                        add(Choice(Icons.sazumi_copy, "Copy") { copy(sazumi_context, sazumi_message.sazumi_text); release() })
                    }
                    add(Choice(Icons.sazumi_trash, "Delete", true) {
                        sazumi_doomed = sazumi_message
                        release()
                    })
                },
                ::release,
            ) {
                BubbleBody(
                    sazumi_message, sazumi_own, if (sazumi_chat?.sazumi_group == true) nameOf(sazumi_message, sazumi_names, sazumi_me) else "",
                    quoteOf(sazumi_message, sazumi_by_id, sazumi_names, sazumi_me), sazumi_player, sazumi_chat?.sazumi_state == Chat.sazumi_request,
                )
            }
        }
        sazumi_doomed?.let { sazumi_message ->
            val sazumi_all = sazumi_message.sazumi_sender == sazumi_me && sazumi_message.sazumi_type != "call" &&
                sazumi_message.sazumi_type != "gone" && sazumi_chat?.sazumi_state == Chat.sazumi_active && sazumi_person?.sazumi_blocked != true
            Sheet({ sazumi_doomed = null }) {
                Txt("Delete message?", sazumi_size = 21, sazumi_weight = 800, sazumi_spacing = -.03f)
                Txt(
                    if (sazumi_all) "Deleting for everyone removes it from their phone the next time it connects. They may have seen it already."
                    else "It is removed from this phone only.",
                    Modifier.padding(top = 6.dp, bottom = 18.dp), sazumi_color = sazumi_soft,
                )
                if (sazumi_all) {
                    MainButton("Delete for everyone") {
                        if (sazumi_player.sazumi_message == sazumi_message.sazumi_id) sazumi_player.stop()
                        sazumi_engine.deleteForAll(sazumi_message)
                        sazumi_doomed = null
                    }
                    Spacer(Modifier.height(8.dp))
                }
                SoftButton("Delete for me") {
                    if (sazumi_player.sazumi_message == sazumi_message.sazumi_id) sazumi_player.stop()
                    sazumi_engine.deleteMessage(sazumi_message)
                    sazumi_doomed = null
                }
                Spacer(Modifier.height(8.dp))
                SoftButton("Cancel", sazumi_color = sazumi_plum) { sazumi_doomed = null }
            }
        }
        if (sazumi_ask == "block") {
            Ask("Block $sazumi_title?", "They can’t send you messages or stories. They won’t be told.", "Block", sazumi_close = { sazumi_ask = "" }) {
                sazumi_scope.launch {
                    val sazumi_target = if (sazumi_chat?.sazumi_group == true) sazumi_chat?.sazumi_owner.orEmpty() else sazumi_id
                    val sazumi_leaving = sazumi_chat?.sazumi_state == Chat.sazumi_request
                    runCatching { sazumi_engine.block(sazumi_target) }.onFailure { sazumi_problem = explain(it) }.onSuccess {
                        if (sazumi_leaving) {
                            sazumi_engine.deleteChat(sazumi_id)
                            sazumi_nav.back()
                        }
                    }
                }
            }
        }
        if (sazumi_ask == "clear") {
            Ask("Clear this chat?", "All messages here are deleted from this phone. They can’t be brought back.", "Clear chat", sazumi_close = { sazumi_ask = "" }) {
                sazumi_player.stop()
                sazumi_engine.clearChat(sazumi_id)
            }
        }
        if (sazumi_problem.isNotEmpty()) {
            Sheet({ sazumi_problem = "" }) {
                Txt(sazumi_problem, Modifier.padding(bottom = 18.dp), 17, 700)
                MainButton("OK") { sazumi_problem = "" }
            }
        }
        sazumi_viewed?.let { MediaViewer(it) { sazumi_viewed = null } }
        sazumi_once?.let { OnceViewer(it) { sazumi_once = null } }
        sazumi_sending?.let { sazumi_uri ->
            MediaPreview(sazumi_uri, { sazumi_sending = null }) {
                sazumi_engine.sendMedia(sazumi_id, sazumi_uri, it, sazumi_reply) { sazumi_text -> sazumi_problem = sazumi_text }
                sazumi_reply = ""
                sazumi_sending = null
            }
        }
    }
}

@Composable
private fun LockNote(sazumi_group: Boolean, sazumi_open: () -> Unit) = Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), Alignment.Center) {
    Row(
        Modifier.widthIn(max = 340.dp).then(if (sazumi_group) Modifier else Modifier.tap(sazumi_action = sazumi_open))
            .background(sazumi_cream, RoundedCornerShape(20.dp)).padding(14.dp, 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(Color.White, CircleShape), Alignment.Center) {
            Glyph(Icons.sazumi_lock, 19.dp, sazumi_color = sazumi_berry)
        }
        Txt(
            "Messages and calls are end-to-end encrypted. Only people in this chat can read or listen to them. Not even Chatto can." +
                if (sazumi_group) "" else " Tap to verify.",
            Modifier.weight(1f, false), 13, 600, sazumi_soft,
        )
    }
}

private fun nameOf(sazumi_message: Message, sazumi_names: Map<String, Person>, sazumi_me: String) =
    if (sazumi_message.sazumi_sender == sazumi_me) "" else sazumi_names[sazumi_message.sazumi_sender]?.sazumi_title ?: "New person"

private fun copy(sazumi_context: Context, sazumi_text: String) =
    sazumi_context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Message", sazumi_text))

@Composable
private fun AskNotifications(sazumi_ready: Boolean) {
    val sazumi_context = LocalContext.current
    var sazumi_asked by rememberSaveable { mutableStateOf(false) }
    val sazumi_launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(sazumi_ready) {
        if (sazumi_ready && !sazumi_asked && Build.VERSION.SDK_INT >= 33 && !Notifier.allowed(sazumi_context)) {
            sazumi_asked = true
            sazumi_launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun quoteOf(
    sazumi_message: Message,
    sazumi_all: Map<String, Message>,
    sazumi_names: Map<String, Person>,
    sazumi_me: String,
): Pair<String, String>? {
    if (sazumi_message.sazumi_reply.isEmpty()) return null
    if (sazumi_message.sazumi_type == "story_reply") {
        return "Story" to if (sazumi_message.sazumi_sender == sazumi_me) "You replied to a story" else "Replied to your story"
    }
    val sazumi_target = sazumi_all[sazumi_message.sazumi_reply] ?: return "Reply" to "Earlier message"
    val sazumi_name = if (sazumi_target.sazumi_sender == sazumi_me) "You" else sazumi_names[sazumi_target.sazumi_sender]?.sazumi_title ?: "New person"
    return sazumi_name to Notifier.preview(sazumi_target.sazumi_type, sazumi_target.sazumi_text, sazumi_target.sazumi_seconds)
}

@Composable
private fun Quote(sazumi_quote: Pair<String, String>, sazumi_modifier: Modifier, sazumi_fill: Color) = Column(
    sazumi_modifier.clip(RoundedCornerShape(12.dp)).background(sazumi_fill).padding(10.dp, 7.dp),
) {
    Txt(sazumi_quote.first, sazumi_size = 13, sazumi_weight = 700, sazumi_color = sazumi_rose, sazumi_lines = 1)
    Txt(sazumi_quote.second, sazumi_size = 14, sazumi_lines = 2)
}

@Composable
private fun ColumnScope.Bubble(
    sazumi_message: Message,
    sazumi_own: Boolean,
    sazumi_name: String,
    sazumi_quote: Pair<String, String>?,
    sazumi_loves: List<Love>,
    sazumi_me: String,
    sazumi_player: VoicePlayer,
    sazumi_request: Boolean,
    sazumi_new: Boolean,
    sazumi_lifted: Boolean,
    sazumi_hold: (LayoutCoordinates) -> Unit,
    sazumi_open: () -> Unit,
) {
    val sazumi_engine = LocalEngine.current
    val sazumi_haptic = LocalHapticFeedback.current
    val sazumi_enter = remember { Animatable(if (sazumi_new) 0f else 1f) }
    LaunchedEffect(Unit) { sazumi_enter.animateTo(1f, tween(if (sazumi_own) 460 else 420, easing = androidx.compose.animation.core.LinearEasing)) }
    val sazumi_place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val sazumi_loved = sazumi_loves.any { it.sazumi_person == sazumi_me }
    val sazumi_photo = sazumi_message.sazumi_type == "photo" || sazumi_message.sazumi_type == "video"
    val sazumi_badge = sazumi_loves.isNotEmpty() || sazumi_photo && !sazumi_own && !sazumi_request
    Box(
        Modifier.align(if (sazumi_own) Alignment.End else Alignment.Start).padding(bottom = if (sazumi_badge) 12.dp else 0.dp).graphicsLayer {
            val sazumi_at = sazumi_enter.value
            if (sazumi_at < 1f) {
                transformOrigin = TransformOrigin(if (sazumi_own) 1f else 0f, 1f)
                val sazumi_turn = if (sazumi_own) .6f else .62f
                fun step(sazumi_from: Float, sazumi_middle: Float, sazumi_to: Float) = if (sazumi_at < sazumi_turn) {
                    sazumi_from + (sazumi_middle - sazumi_from) * sazumi_smooth.transform(sazumi_at / sazumi_turn)
                } else {
                    sazumi_middle + (sazumi_to - sazumi_middle) * sazumi_smooth.transform((sazumi_at - sazumi_turn) / (1f - sazumi_turn))
                }
                alpha = step(0f, 1f, 1f).coerceIn(0f, 1f)
                if (sazumi_own) {
                    translationX = step(-56f, 0f, 0f) * density
                    translationY = step(74f, -7f, 0f) * density
                    scaleX = step(1.12f, .98f, 1f)
                    scaleY = step(.8f, 1.03f, 1f)
                } else {
                    scaleX = step(.25f, 1.04f, 1f)
                    scaleY = step(.5f, 1.03f, 1f)
                }
            }
            if (sazumi_lifted) alpha = 0f
        },
    ) {
        BubbleBody(
            sazumi_message, sazumi_own, sazumi_name, sazumi_quote, sazumi_player, sazumi_request,
            Modifier.onGloballyPositioned { sazumi_place[0] = it },
            Modifier.combinedClickable(
                remember { MutableInteractionSource() }, null,
                onLongClickLabel = "Message options",
                onLongClick = {
                    sazumi_haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    sazumi_place[0]?.let(sazumi_hold)
                },
                onClick = sazumi_open,
            ),
        )
        if (sazumi_badge) {
            LoveBadge(sazumi_loved, sazumi_loves, sazumi_photo, Modifier.align(Alignment.BottomStart).offset(8.dp, 20.dp)) {
                if (!sazumi_request) sazumi_engine.love(sazumi_message, !sazumi_loved)
            }
        }
    }
}

@Composable
private fun BubbleBody(
    sazumi_message: Message,
    sazumi_own: Boolean,
    sazumi_name: String,
    sazumi_quote: Pair<String, String>?,
    sazumi_player: VoicePlayer,
    sazumi_request: Boolean,
    sazumi_outer: Modifier = Modifier,
    sazumi_inner: Modifier = Modifier,
) {
    val sazumi_shape = if (sazumi_own) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
    val sazumi_fill = if (sazumi_own) sazumi_mine else sazumi_theirs
    val sazumi_faint = if (sazumi_own) Color(0xFF2C5468) else sazumi_soft
    val sazumi_photo = sazumi_message.sazumi_type == "photo" || sazumi_message.sazumi_type == "video"
    val sazumi_info = remember(sazumi_message.sazumi_file) { decodeInfo(sazumi_message.sazumi_file) }
    Column(sazumi_outer.widthIn(max = 276.dp).clip(sazumi_shape).background(sazumi_fill).then(sazumi_inner)) {
        if (sazumi_name.isNotEmpty()) Txt(sazumi_name, Modifier.padding(15.dp, 9.dp, 15.dp, if (sazumi_photo) 7.dp else 0.dp), 13, 700, sazumi_rose, sazumi_lines = 1)
        if (sazumi_quote != null) Quote(sazumi_quote, Modifier.padding(8.dp, 8.dp, 8.dp, if (sazumi_photo) 8.dp else 0.dp), Color(0x80FFFFFF))
        when (sazumi_message.sazumi_type) {
            "photo", "video" -> Box(contentAlignment = Alignment.Center) {
                val sazumi_ratio = if (sazumi_message.sazumi_width > 0 && sazumi_message.sazumi_height > 0)
                    (sazumi_message.sazumi_width.toFloat() / sazumi_message.sazumi_height).coerceIn(.6f, 2f) else 1f
                val sazumi_frame = Modifier.width(254.dp).aspectRatio(sazumi_ratio)
                val sazumi_word = if (sazumi_message.sazumi_video) "video" else "photo"
                if (sazumi_message.sazumi_local == 1 && sazumi_info != null) {
                    if (sazumi_message.sazumi_video) {
                        VideoCover(sazumi_info, sazumi_frame)
                        PlayDisc()
                    } else {
                        AsyncImage(sazumi_info, "Photo", sazumi_frame, contentScale = ContentScale.Crop)
                    }
                } else {
                    Box(sazumi_frame.padding(16.dp), Alignment.Center) {
                        Txt(
                            when {
                                sazumi_request -> "Accept to see this $sazumi_word"
                                sazumi_message.sazumi_local == 2 -> "This $sazumi_word is no longer available"
                                else -> "Loading $sazumi_word…"
                            },
                            sazumi_size = 14, sazumi_color = sazumi_faint, sazumi_align = TextAlign.Center,
                        )
                    }
                }
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(8.dp).background(sazumi_fill, RoundedCornerShape(12.dp)).padding(8.dp, 2.dp),
                    Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
                ) {
                    if (sazumi_message.sazumi_video) Txt(clock(sazumi_message.sazumi_seconds), sazumi_size = 12, sazumi_weight = 700, sazumi_color = sazumi_faint)
                    Stamp(sazumi_message, sazumi_own, sazumi_faint)
                }
            }
            "once_photo", "once_video" -> Column(Modifier.padding(12.dp, 10.dp, 15.dp, 9.dp)) {
                val sazumi_ready = !sazumi_own && sazumi_message.sazumi_local == 1
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(if (sazumi_ready) sazumi_berry else Color(0x24087A9F), CircleShape), Alignment.Center) {
                        Glyph(Icons.sazumi_once, 25.dp, sazumi_color = if (sazumi_ready) Color.White else sazumi_rose)
                    }
                    Column(Modifier.widthIn(min = 96.dp)) {
                        Txt(if (sazumi_message.sazumi_video) "Video" else "Photo", sazumi_weight = 700, sazumi_lines = 1)
                        Txt(
                            when {
                                sazumi_message.sazumi_local == Message.sazumi_opened -> "Opened"
                                sazumi_own -> "View once"
                                sazumi_request -> "Accept to open"
                                sazumi_message.sazumi_local == 1 -> "Tap to view once"
                                sazumi_message.sazumi_local == 2 -> "No longer available"
                                else -> "Loading…"
                            },
                            sazumi_size = 13, sazumi_color = sazumi_faint, sazumi_lines = 1,
                        )
                    }
                }
                Row(Modifier.align(Alignment.End), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) { Stamp(sazumi_message, sazumi_own, sazumi_faint) }
            }
            "gone" -> Row(Modifier.padding(13.dp, 10.dp, 15.dp, 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Glyph(Icons.sazumi_trash, 17.dp, sazumi_color = sazumi_faint)
                Txt(if (sazumi_own) "You deleted this message" else "This message was deleted", Modifier.weight(1f, false), 14, sazumi_color = sazumi_faint)
                Txt(hourOf(sazumi_message.sazumi_at), sazumi_size = 12, sazumi_color = sazumi_faint)
            }
            "voice" -> Column(Modifier.padding(15.dp, 11.dp)) {
                VoiceLine(sazumi_message, sazumi_player, sazumi_request)
                Row(Modifier.align(Alignment.End), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) { Stamp(sazumi_message, sazumi_own, sazumi_faint) }
            }
            "call" -> Row(Modifier.padding(12.dp, 10.dp, 16.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val sazumi_missed = !sazumi_own && sazumi_message.sazumi_text == "Missed call"
                Box(Modifier.size(44.dp).background(if (sazumi_missed) sazumi_berry else sazumi_plum, CircleShape), Alignment.Center) {
                    Glyph(Icons.sazumi_phone, 21.dp, sazumi_color = Color.White)
                }
                Column {
                    Txt(sazumi_message.sazumi_text, sazumi_weight = 700)
                    val sazumi_length = if (sazumi_message.sazumi_seconds > 0) ", ${clock(sazumi_message.sazumi_seconds)}" else ""
                    Txt(hourOf(sazumi_message.sazumi_at) + sazumi_length, sazumi_size = 13, sazumi_color = sazumi_faint)
                }
            }
            else -> Column(Modifier.padding(15.dp, if (sazumi_name.isNotEmpty() || sazumi_quote != null) 5.dp else 10.dp, 15.dp, 9.dp)) {
                Txt(sazumi_message.sazumi_text)
                Row(Modifier.align(Alignment.End).padding(top = 2.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                    Stamp(sazumi_message, sazumi_own, sazumi_faint)
                }
            }
        }
    }
}

@Composable
private fun VideoCover(sazumi_info: SealedInfo, sazumi_modifier: Modifier) {
    val sazumi_engine = LocalEngine.current
    val sazumi_cover by produceState<Bitmap?>(null, sazumi_info) { value = withContext(Dispatchers.IO) { Media.frame(sazumi_engine, sazumi_info) } }
    Box(sazumi_modifier.background(sazumi_plum)) {
        sazumi_cover?.let { Image(it.asImageBitmap(), "Video", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun Stamp(sazumi_message: Message, sazumi_own: Boolean, sazumi_ink: Color) {
    Txt(hourOf(sazumi_message.sazumi_at), sazumi_size = 12, sazumi_color = sazumi_ink)
    if (sazumi_own) StatusMark(sazumi_message.sazumi_status, 18, Color(0xFF557A8C))
}

@Composable
private fun LoveBadge(sazumi_loved: Boolean, sazumi_loves: List<Love>, sazumi_photo: Boolean, sazumi_modifier: Modifier, sazumi_flip: () -> Unit) {
    val sazumi_count = sazumi_loves.size
    val sazumi_marks = sazumi_loves.map { it.sazumi_emoji.ifEmpty { "❤️" } }.distinct().take(3)
    val sazumi_first = remember { sazumi_loved }
    var sazumi_touched by remember { mutableStateOf(false) }
    val sazumi_burst = remember { Animatable(1f) }
    LaunchedEffect(sazumi_loved) {
        if (sazumi_loved != sazumi_first) sazumi_touched = true
        if (sazumi_loved && sazumi_touched) {
            sazumi_burst.snapTo(0f)
            sazumi_burst.animateTo(1f, tween(600, easing = sazumi_out))
        }
    }
    Box(
        sazumi_modifier.widthIn(min = 48.dp).height(48.dp).tap(
            if (sazumi_photo) "Love this photo" else "Love this message", sazumi_state = if (sazumi_loved) "Loved" else "Not loved", sazumi_action = sazumi_flip,
        ),
        Alignment.Center,
    ) {
        Canvas(Modifier.size(6.dp)) {
            val sazumi_at = sazumi_burst.value
            if (sazumi_at < 1f) {
                val sazumi_grow = .2f + 1.3f * sazumi_at
                listOf(0f to -30f, 26f to -15f, 26f to 15f, 0f to 30f, -26f to 15f, -26f to -15f).forEachIndexed { sazumi_index, (sazumi_x, sazumi_y) ->
                    val sazumi_color = listOf(sazumi_coral, Color(0xFFFFC23D), sazumi_berry)[sazumi_index % 3]
                    drawCircle(
                        sazumi_color, 3.dp.toPx() * sazumi_grow,
                        center + Offset(sazumi_x.dp.toPx() * sazumi_grow, sazumi_y.dp.toPx() * sazumi_grow), 1f - sazumi_at,
                    )
                }
            }
        }
        Row(
            Modifier.widthIn(min = 42.dp).heightIn(min = 28.dp).background(sazumi_paper, RoundedCornerShape(17.dp)).padding(3.dp)
                .background(sazumi_theirs, RoundedCornerShape(14.dp)).padding(horizontal = 6.dp),
            Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
        ) {
            if (sazumi_marks.any { it != "❤️" }) sazumi_marks.forEach { Txt(it, sazumi_size = 14, sazumi_lines = 1) } else Glyph(
                if (sazumi_count > 0) Icons.sazumi_heart_full else Icons.sazumi_heart, 17.dp,
                Modifier.padding(vertical = 2.dp).zoom(rememberPop(sazumi_loved, true)), sazumi_berry,
            )
            if (sazumi_count > 1) Txt("$sazumi_count", sazumi_size = 12, sazumi_weight = 700)
        }
    }
}

@Composable
private fun VoiceLine(sazumi_message: Message, sazumi_player: VoicePlayer, sazumi_request: Boolean) {
    val sazumi_current = sazumi_player.sazumi_message == sazumi_message.sazumi_id
    val sazumi_playing = sazumi_current && sazumi_player.sazumi_playing
    val sazumi_progress = if (sazumi_current) sazumi_player.sazumi_progress else 0f
    val sazumi_ready = sazumi_message.sazumi_local == 1
    val sazumi_corner by animateDpAsState(if (sazumi_playing) 15.dp else 22.dp, tween(300, easing = sazumi_out), label = "corner")
    val sazumi_bars = remember(sazumi_message.sazumi_wave) {
        sazumi_message.sazumi_wave.split(',').mapNotNull { it.toIntOrNull() }.ifEmpty { List(22) { 6 } }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(48.dp).tap(if (sazumi_playing) "Pause voice message" else "Play voice message", sazumi_ready) { sazumi_player.toggle(sazumi_message) },
            Alignment.Center,
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(sazumi_corner)).background(sazumi_plum), Alignment.Center) {
                Glyph(if (sazumi_playing) Icons.sazumi_pause else Icons.sazumi_play, 20.dp, sazumi_color = Color.White)
            }
        }
        Bars(sazumi_bars, sazumi_progress, sazumi_playing)
        Txt(
            when {
                sazumi_request || sazumi_ready -> clock(kotlin.math.ceil(sazumi_message.sazumi_seconds * (1f - sazumi_progress)).toInt())
                sazumi_message.sazumi_local == 2 -> "Gone"
                else -> "…"
            },
            Modifier.widthIn(min = 30.dp), 13, sazumi_color = sazumi_soft, sazumi_lines = 1,
        )
    }
}

@Composable
private fun Bars(sazumi_bars: List<Int>, sazumi_progress: Float, sazumi_playing: Boolean) {
    val sazumi_beat = if (!sazumi_playing) null else rememberInfiniteTransition(label = "beat").animateFloat(
        0f, 1f, infiniteRepeatable(tween(520, easing = androidx.compose.animation.core.LinearEasing)), label = "beat",
    )
    Canvas(Modifier.size(129.dp, 40.dp)) {
        sazumi_bars.forEachIndexed { sazumi_index, sazumi_height ->
            val sazumi_phase = sazumi_beat?.let { ((it.value * 520 + sazumi_index * 97) % 520) / 520f }
            val sazumi_grow = if (sazumi_phase == null) 1f else 1f + .7f * FastOutSlowInEasing.transform(1f - kotlin.math.abs(sazumi_phase * 2 - 1f))
            val sazumi_tall = minOf(sazumi_height.dp.toPx() * sazumi_grow, size.height)
            drawRoundRect(
                if (sazumi_index.toFloat() / sazumi_bars.size < sazumi_progress) sazumi_berry else Color(0xFF93B3C2),
                Offset(sazumi_index * 6.dp.toPx(), (size.height - sazumi_tall) / 2),
                Size(3.5.dp.toPx(), sazumi_tall),
                CornerRadius(2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun TypingBubble(sazumi_label: String) {
    val sazumi_enter = remember { Animatable(.25f) }
    LaunchedEffect(Unit) { sazumi_enter.animateTo(1f, tween(420, easing = sazumi_smooth)) }
    val sazumi_loop = rememberInfiniteTransition(label = "wave")
    Row(
        Modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0f, 1f)
            scaleX = sazumi_enter.value
            scaleY = sazumi_enter.value
            alpha = sazumi_enter.value
        }.semantics { contentDescription = sazumi_label }.background(sazumi_theirs, RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp))
            .height(46.dp).padding(horizontal = 18.dp),
        Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
    ) {
        repeat(3) { sazumi_index ->
            val sazumi_wave = sazumi_loop.animateFloat(
                0f, 0f,
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 1250
                        0f at 0 using FastOutSlowInEasing
                        1f at 312 using FastOutSlowInEasing
                        0f at 687
                    },
                    RepeatMode.Restart,
                    StartOffset(sazumi_index * 160, StartOffsetType.Delay),
                ),
                label = "dot",
            )
            Canvas(Modifier.size(9.dp)) {
                drawCircle(
                    lerp(Color(0xFFA6C8D6), sazumi_berry, sazumi_wave.value),
                    size.width / 2 * (1f + .2f * sazumi_wave.value),
                    center + Offset(0f, -7.dp.toPx() * sazumi_wave.value),
                )
            }
        }
    }
}

@Composable
private fun RequestBar(
    sazumi_title: String,
    sazumi_group: Boolean,
    sazumi_accept: () -> Unit,
    sazumi_delete: () -> Unit,
    sazumi_block: () -> Unit,
) = Column(Modifier.fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 18.dp)) {
    Txt(
        if (sazumi_group) "You were added to $sazumi_title by someone who isn’t your friend yet." else "$sazumi_title wants to chat with you.",
        Modifier.fillMaxWidth().padding(bottom = 12.dp), 15, 600, sazumi_soft, sazumi_align = TextAlign.Center,
    )
    MainButton("Accept", sazumi_action = sazumi_accept)
    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
        SoftButton("Delete", Modifier.weight(1f), sazumi_plum, sazumi_delete)
        SoftButton("Block", Modifier.weight(1f), sazumi_action = sazumi_block)
    }
}

@Composable
private fun BoxScope.RoomMenu(
    sazumi_id: String,
    sazumi_chat: Chat?,
    sazumi_person: Person?,
    sazumi_nav: Nav,
    sazumi_close: () -> Unit,
    sazumi_ask: (String) -> Unit,
) = Sheet(sazumi_close) {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_group = sazumi_chat?.sazumi_group == true
    val sazumi_muted = sazumi_chat?.sazumi_muted == true
    SettingRow({
        sazumi_close()
        sazumi_nav.go(if (sazumi_group) "group:$sazumi_id" else "person:$sazumi_id")
    }, sazumi_text = if (sazumi_group) "Group info" else "View profile")
    if (!sazumi_group) SettingRow({ sazumi_close(); sazumi_nav.go("code:$sazumi_id") }, sazumi_text = "Verify security code")
    SettingRow({ sazumi_engine.mute(sazumi_id, !sazumi_muted); sazumi_close() }, sazumi_text = if (sazumi_muted) "Unmute" else "Mute")
    SettingRow({ sazumi_close(); sazumi_ask("clear") }, sazumi_text = "Clear chat")
    if (sazumi_group && sazumi_chat?.sazumi_state == Chat.sazumi_left) {
        SettingRow({
            sazumi_close()
            sazumi_engine.deleteChat(sazumi_id)
            sazumi_nav.back()
        }, sazumi_text = "Delete chat", sazumi_color = sazumi_wine)
    }
    if (!sazumi_group) {
        val sazumi_blocked = sazumi_person?.sazumi_blocked == true
        SettingRow({
            if (sazumi_blocked) {
                sazumi_scope.launch {
                    runCatching { sazumi_engine.unblock(sazumi_id) }
                    sazumi_close()
                }
            } else {
                sazumi_close()
                sazumi_ask("block")
            }
        }, sazumi_text = if (sazumi_blocked) "Unblock" else "Block", sazumi_color = sazumi_wine)
    }
}

@Composable
private fun Composer(
    sazumi_chat: String,
    sazumi_add: () -> Unit,
    sazumi_send: (String) -> Unit,
    sazumi_warn: (String) -> Unit,
    sazumi_voice: (Voice) -> Unit,
) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_window = LocalActivity.current?.window
    val sazumi_haptic = LocalHapticFeedback.current
    val sazumi_recorder = remember { Recorder(sazumi_context.applicationContext) }
    val sazumi_send_voice by rememberUpdatedState(sazumi_voice)
    var sazumi_draft by rememberSaveable { mutableStateOf("") }
    var sazumi_recording by remember { mutableStateOf(false) }
    var sazumi_seconds by remember { mutableIntStateOf(0) }
    var sazumi_drag by remember { mutableStateOf(0f) }
    var sazumi_sends by remember { mutableLongStateOf(0) }
    val sazumi_fly = remember { Animatable(1f) }
    var sazumi_free by remember { mutableStateOf(false) }
    var sazumi_allowed by remember { mutableStateOf(false) }
    val sazumi_permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) sazumi_allowed = true else sazumi_warn("Allow the microphone for Chatto in your phone settings to record.")
    }

    fun begin(): Boolean {
        if (sazumi_context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            sazumi_permission.launch(Manifest.permission.RECORD_AUDIO)
            return false
        }
        if (sazumi_engine.sazumi_calls.sazumi_now.value != null) {
            sazumi_warn("You can record a voice message after your call.")
            return false
        }
        if (!sazumi_recorder.start()) {
            sazumi_warn("The microphone can’t be used right now. Close other apps that use it and try again.")
            return false
        }
        sazumi_free = false
        sazumi_haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        sazumi_seconds = 0
        sazumi_drag = 0f
        sazumi_recording = true
        return true
    }

    fun end(sazumi_keep: Boolean) {
        if (!sazumi_recording) return
        sazumi_recording = false
        if (!sazumi_keep) {
            sazumi_recorder.cancel()
            return
        }
        val sazumi_made = sazumi_recorder.finish()
        if (sazumi_made != null) sazumi_send_voice(sazumi_made) else sazumi_warn("Nothing was recorded. Try again and speak a little longer.")
    }

    LaunchedEffect(sazumi_allowed) {
        if (sazumi_allowed) {
            sazumi_allowed = false
            if (begin()) sazumi_free = true
        }
    }

    LaunchedEffect(sazumi_sends) { if (sazumi_sends > 0) { sazumi_fly.snapTo(0f); sazumi_fly.animateTo(1f, tween(460)) } }
    LaunchedEffect(sazumi_recording) {
        while (sazumi_recording) {
            sazumi_seconds = sazumi_recorder.sample()
            delay(80)
        }
    }
    DisposableEffect(sazumi_recording) {
        if (sazumi_recording) sazumi_window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { sazumi_window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { end(false) } }

    Row(
        Modifier.fillMaxWidth().padding(14.dp, 8.dp, 14.dp, 12.dp),
        Arrangement.spacedBy(8.dp), Alignment.Bottom,
    ) {
        if (sazumi_recording) {
            Row(
                Modifier.weight(1f).heightIn(min = 52.dp).background(sazumi_field, RoundedCornerShape(26.dp))
                    .padding(start = if (sazumi_free) 4.dp else 18.dp, end = 18.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) {
                if (sazumi_free) IconButton(Icons.sazumi_close, "Cancel recording", sazumi_size = 20.dp) { end(false) }
                Box(Modifier.size(10.dp).background(sazumi_berry, CircleShape))
                Txt(clock(sazumi_seconds), sazumi_weight = 700)
                Txt(if (sazumi_free) "Recording…" else "Slide to cancel", Modifier.weight(1f).graphicsLayer { translationX = sazumi_drag / 2 }, 15, sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center, sazumi_lines = 1)
            }
        } else {
            Box(Modifier.heightIn(min = 52.dp), Alignment.Center) {
                Box(Modifier.size(48.dp).tap("Add photo or video", sazumi_action = sazumi_add).background(sazumi_field, CircleShape), Alignment.Center) {
                    Glyph(Icons.sazumi_plus_thin, 24.dp)
                }
            }
            Field(
                sazumi_draft, "Message", Modifier.weight(1f), sazumi_weight = 500, sazumi_radius = 26.dp, sazumi_height = 52.dp,
                sazumi_padding = 18.dp, sazumi_lines = 5,
                sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            ) {
                sazumi_draft = it
                if (it.isNotBlank()) sazumi_engine.typeIn(sazumi_chat)
            }
        }
        if (sazumi_draft.isNotBlank() && !sazumi_recording) {
            Box(
                Modifier.size(52.dp).tap("Send") {
                    sazumi_send(sazumi_draft)
                    sazumi_draft = ""
                    sazumi_sends++
                }.clip(CircleShape).background(sazumi_berry),
                Alignment.Center,
            ) { Glyph(Icons.sazumi_send, 26.dp, sazumi_color = Color.White) }
        } else {
            Box(
                Modifier.size(52.dp).semantics {
                    contentDescription = if (sazumi_recording) "Send voice message" else "Record voice message"
                    onClick {
                        if (sazumi_recording) end(true) else if (begin()) sazumi_free = true
                        true
                    }
                }.pointerInput(Unit) {
                    val sazumi_limit = 100.dp.toPx()
                    awaitEachGesture {
                        val sazumi_down = awaitFirstDown()
                        sazumi_down.consume()
                        if (sazumi_recording) {
                            end(true)
                            return@awaitEachGesture
                        }
                        if (!begin()) return@awaitEachGesture
                        var sazumi_keep = false
                        while (true) {
                            val sazumi_event = awaitPointerEvent()
                            val sazumi_finger = sazumi_event.changes.firstOrNull { it.id == sazumi_down.id } ?: break
                            sazumi_finger.consume()
                            sazumi_drag = minOf(0f, sazumi_finger.position.x - sazumi_down.position.x)
                            if (sazumi_drag < -sazumi_limit) break
                            if (!sazumi_finger.pressed) {
                                if (sazumi_finger.uptimeMillis - sazumi_down.uptimeMillis < 400) {
                                    sazumi_free = true
                                    sazumi_drag = 0f
                                    return@awaitEachGesture
                                }
                                sazumi_keep = true
                                break
                            }
                        }
                        end(sazumi_keep)
                    }
                }.graphicsLayer {
                    scaleX = if (sazumi_recording) 1.15f else 1f
                    scaleY = scaleX
                }.clip(CircleShape).background(sazumi_berry),
                Alignment.Center,
            ) {
                if (sazumi_recording && sazumi_free) Glyph(Icons.sazumi_send, 26.dp, sazumi_color = Color.White)
                else Glyph(Icons.sazumi_mic, 26.dp, Modifier.graphicsLayer { alpha = ((sazumi_fly.value - .43f) / .2f).coerceIn(0f, 1f) }, Color.White)
                Glyph(
                    Icons.sazumi_send, 26.dp,
                    Modifier.graphicsLayer {
                        val sazumi_at = (sazumi_fly.value / .42f).coerceAtMost(1f)
                        alpha = if (sazumi_at < 1f) 1f else 0f
                        translationY = -44.dp.toPx() * FastOutSlowInEasing.transform(sazumi_at)
                    },
                    Color.White,
                )
            }
        }
    }
}
