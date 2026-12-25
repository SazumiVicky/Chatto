package com.sazumi.chatto

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    val sazumi_stories by remember { sazumi_dao.watchStories(System.currentTimeMillis() - sazumi_day) }.collectAsStateWithLifecycle(emptyList())
    val sazumi_ring = sazumi_stories.filter { it.sazumi_owner == sazumi_id }.takeIf { it.isNotEmpty() }?.any { !it.sazumi_seen }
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
    var sazumi_held by remember { mutableStateOf<Held<Message>?>(null) }
    val sazumi_shift = LocalVeil.current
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
    val sazumi_far by remember { derivedStateOf { sazumi_state.firstVisibleItemIndex > 5 } }
    LaunchedEffect(sazumi_near_end) { if (sazumi_near_end && sazumi_list.size >= sazumi_limit) sazumi_limit += 80 }

    val sazumi_picking = remember { arrayOfNulls<Job>(1) }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) sazumi_sending = it else sazumi_picking[0]?.cancel()
    }
    DisposableEffect(Unit) { onDispose { sazumi_picking[0]?.cancel() } }

    fun release(sazumi_after: () -> Unit = {}) {
        if (sazumi_shift.targetValue == 0f) return
        sazumi_scope.launch {
            sazumi_shift.animateTo(0f, quick())
            sazumi_held = null
            sazumi_after()
        }
    }

    fun open(sazumi_message: Message) {
        when {
            sazumi_message.sazumi_type == "call" -> if (sazumi_can_call) sazumi_ask = "call"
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

    Box(Modifier.fillMaxSize().onGloballyPositioned { sazumi_frame[0] = it }) {
        Column(
            Modifier.fillMaxSize().frost(sazumi_shift).paint(
                painter = androidx.compose.ui.res.painterResource(R.drawable.chat_background),
                sizeToIntrinsics = false,
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop,
            ),
        ) {
            Row(
                Modifier.fillMaxWidth().background(sazumi_top).statusBarsPadding().sides().center().padding(4.dp, 7.dp, 6.dp, 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(Icons.sazumi_back, "Back to chats") { sazumi_nav.back() }
                Row(
                    Modifier.weight(1f).tap {
                        sazumi_nav.go(if (sazumi_chat?.sazumi_group == true) "group:$sazumi_id" else "person:$sazumi_id")
                    }.heightIn(min = 48.dp),
                    Arrangement.spacedBy(11.dp),
                    Alignment.CenterVertically,
                ) {
                    StoryRing(sazumi_ring, 42.dp) { sazumi_size ->
                        Avatar(
                            sazumi_id, sazumi_title,
                            if (sazumi_chat?.sazumi_group == true) sazumi_chat?.sazumi_photo?.takeIf { sazumi_chat?.sazumi_photo_local == 1 }.orEmpty()
                            else sazumi_person?.sazumi_photo.orEmpty(),
                            sazumi_size, 14, sazumi_color = Color.White, sazumi_hidden = sazumi_chat?.sazumi_state == Chat.sazumi_request,
                        )
                    }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Named(
                            sazumi_title, sazumi_chat?.sazumi_group == false && sazumi_person?.sazumi_official == true, 17, sazumi_line_height = 1.25f,
                            sazumi_badge_modifier = Modifier.pointerInput(Unit) { detectTapGestures(onTap = {}) }.padding(0.dp, 4.dp, 8.dp, 4.dp),
                        )
                        val sazumi_note = when {
                            sazumi_now_typing != null && sazumi_chat?.sazumi_group == true ->
                                "${sazumi_names[sazumi_now_typing.sazumi_person]?.sazumi_title ?: "Someone"} is ${sazumi_now_typing.sazumi_words}"
                            sazumi_now_typing != null -> sazumi_now_typing.sazumi_words
                            sazumi_id in sazumi_online -> "Online"
                            sazumi_chat?.sazumi_group == true -> "${sazumi_chat?.sazumi_people?.size ?: 0} people"
                            sazumi_person?.sazumi_verified == true -> "Verified"
                            else -> sazumi_person?.sazumi_username?.takeIf { it.isNotEmpty() }?.let { "@$it" }.orEmpty()
                        }
                        if (sazumi_note.isNotEmpty()) Txt(
                            sazumi_note, sazumi_size = 13, sazumi_weight = 600, sazumi_color = sazumi_soft,
                            sazumi_line_height = 1.3f, sazumi_lines = 1,
                        )
                    }
                }
                if (sazumi_can_call) IconButton(Icons.sazumi_phone, "Call $sazumi_title") { sazumi_ask = "call" }
                IconButton(Icons.sazumi_more, "More options") { sazumi_menu = true }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().sides(), sazumi_state, PaddingValues(14.dp, 12.dp, 14.dp, 6.dp),
                reverseLayout = true, verticalArrangement = Arrangement.Bottom,
            ) {
                if (sazumi_now_typing != null) item("typing") {
                    TypingBubble("${sazumi_names[sazumi_now_typing.sazumi_person]?.sazumi_title ?: "Someone"} is ${sazumi_now_typing.sazumi_words}", sazumi_now_typing.sazumi_kind)
                }
                itemsIndexed(sazumi_list, { _, sazumi_message -> sazumi_message.sazumi_id }) { sazumi_index, sazumi_message ->
                    val sazumi_older = sazumi_list.getOrNull(sazumi_index + 1)
                    val sazumi_new_day = sazumi_older == null || daysAgo(sazumi_older.sazumi_at) != daysAgo(sazumi_message.sazumi_at)
                    val sazumi_joined = !sazumi_new_day && sazumi_older?.sazumi_sender == sazumi_message.sazumi_sender &&
                        sazumi_older.sazumi_type != "notice" && sazumi_message.sazumi_type != "notice"
                    val sazumi_newer = sazumi_list.getOrNull(sazumi_index - 1)
                    val sazumi_last = sazumi_newer == null || sazumi_newer.sazumi_sender != sazumi_message.sazumi_sender ||
                        sazumi_newer.sazumi_type == "notice" || daysAgo(sazumi_newer.sazumi_at) != daysAgo(sazumi_message.sazumi_at)
                    Column(Modifier.center().padding(top = if (sazumi_joined) 3.dp else 10.dp), Arrangement.spacedBy(10.dp)) {
                        if (sazumi_new_day) Txt(
                            dayOf(sazumi_message.sazumi_at),
                            Modifier.align(Alignment.CenterHorizontally).background(Color.White, RoundedCornerShape(10.dp)).padding(12.dp, 4.dp),
                            13, 600, sazumi_quiet,
                        )
                        if (sazumi_message.sazumi_type == "notice") {
                            Txt(
                                sazumi_message.sazumi_text, Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp),
                                13, 600, sazumi_quiet, sazumi_align = TextAlign.Center,
                            )
                        } else {
                            Bubble(
                                sazumi_message, sazumi_message.sazumi_sender == sazumi_me, sazumi_last,
                                if (sazumi_chat?.sazumi_group == true && !sazumi_joined) nameOf(sazumi_message, sazumi_names, sazumi_me) else "",
                                quoteOf(sazumi_message, sazumi_by_id, sazumi_names, sazumi_me),
                                sazumi_loves_by[sazumi_message.sazumi_id].orEmpty(),
                                sazumi_me, sazumi_player, sazumi_chat?.sazumi_state == Chat.sazumi_request,
                                sazumi_moving.remove(sazumi_message.sazumi_id), sazumi_held?.sazumi_item?.sazumi_id ==sazumi_message.sazumi_id,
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
            if (sazumi_far) JumpDown {
                sazumi_scope.launch {
                    if (sazumi_state.firstVisibleItemIndex > 30) sazumi_state.scrollToItem(20)
                    sazumi_state.animateScrollToItem(0)
                }
            }
            Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).sides().center()) {
                when {
                    sazumi_chat == null -> Unit
                    sazumi_chat?.sazumi_group == false && sazumi_person != null && !sazumi_person.sazumi_blocked &&
                        (sazumi_person.sazumi_state == Person.sazumi_sent || sazumi_person.sazumi_state == Person.sazumi_known) -> {
                        val sazumi_sent = sazumi_person.sazumi_state == Person.sazumi_sent
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Txt(if (sazumi_sent) "Friend request sent" else "Add as a friend to chat", Modifier.weight(1f), 15, 600, sazumi_soft)
                            IconButton(if (sazumi_sent) Icons.sazumi_cancel_request else Icons.sazumi_add_person,
                                if (sazumi_sent) "Cancel request" else "Add friend") { sazumi_ask = "friend" }
                        }
                    }
                    sazumi_chat?.sazumi_state == Chat.sazumi_request || sazumi_chat?.sazumi_group == false && sazumi_person?.sazumi_state == Person.sazumi_asking -> RequestBar(sazumi_title, sazumi_chat?.sazumi_group == true, {
                        sazumi_engine.accept(sazumi_id)
                    }, {
                        sazumi_engine.deleteChat(sazumi_id)
                        sazumi_nav.back()
                    }) { sazumi_ask = "block" }
                    sazumi_chat?.sazumi_state == Chat.sazumi_left -> Txt(
                        "You can no longer send messages here.", Modifier.fillMaxWidth().padding(20.dp, 18.dp),
                        15, 600, sazumi_quiet, sazumi_align = TextAlign.Center,
                    )
                    sazumi_person?.sazumi_blocked == true -> Box(Modifier.padding(14.dp, 8.dp, 14.dp, 12.dp)) {
                        SoftButton("Unblock $sazumi_title", sazumi_fill = Color.White) {
                            sazumi_scope.launch { runCatching { sazumi_engine.unblock(sazumi_id) }.onFailure { sazumi_problem = explain(it) } }
                        }
                    }
                    else -> {
                        if (sazumi_id in sazumi_packing) {
                            Txt("Preparing to send…", Modifier.fillMaxWidth().padding(top = 8.dp), 13, 600, sazumi_quiet, sazumi_align = TextAlign.Center)
                        }
                        val sazumi_quoted = sazumi_by_id[sazumi_reply]
                        if (sazumi_quoted != null) {
                            Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Quote(
                                    (if (sazumi_quoted.sazumi_sender == sazumi_me) "You" else sazumi_names[sazumi_quoted.sazumi_sender]?.sazumi_title.orEmpty()) to
                                        Notifier.preview(sazumi_quoted.sazumi_type, sazumi_quoted.sazumi_text, sazumi_quoted.sazumi_seconds),
                                    Modifier.weight(1f),
                                    Color.White,
                                )
                                IconButton(Icons.sazumi_close, "Cancel reply", sazumi_size = 20.dp) { sazumi_reply = "" }
                            }
                        }
                        Composer(sazumi_id, {
                            sazumi_picking[0]?.cancel()
                            sazumi_picking[0] = sazumi_engine.doing(sazumi_id, "pick")
                            sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }, { sazumi_text, sazumi_url ->
                            sazumi_engine.sendText(sazumi_id, sazumi_text, sazumi_reply, sazumi_url)
                            sazumi_reply = ""
                        }, { sazumi_problem = it }) {
                            sazumi_engine.sendVoice(sazumi_id, it, sazumi_reply)
                            sazumi_reply = ""
                        }
                    }
                }
            }
        }
        if (sazumi_menu) {
            val sazumi_group = sazumi_chat?.sazumi_group == true
            val sazumi_muted = sazumi_chat?.sazumi_muted == true
            val sazumi_blocked = sazumi_person?.sazumi_blocked == true
            DropMenu(
                buildList {
                    add(Choice(Icons.sazumi_person, if (sazumi_group) "Group info" else "View profile") {
                        sazumi_nav.go(if (sazumi_group) "group:$sazumi_id" else "person:$sazumi_id")
                    })
                    if (!sazumi_group) add(Choice(Icons.sazumi_verified, "Verify security code") { sazumi_nav.go("code:$sazumi_id") })
                    add(Choice(if (sazumi_muted) Icons.sazumi_bell else Icons.sazumi_bell_off, if (sazumi_muted) "Unmute" else "Mute") {
                        sazumi_engine.mute(sazumi_id, !sazumi_muted)
                    })
                    add(Choice(Icons.sazumi_trash, "Clear chat") { sazumi_ask = "clear" })
                    if (sazumi_group && sazumi_chat?.sazumi_state == Chat.sazumi_left) {
                        add(Choice(Icons.sazumi_leave, "Delete chat", true) { sazumi_ask = "delete" })
                    }
                    if (!sazumi_group) {
                        add(Choice(Icons.sazumi_block, if (sazumi_blocked) "Unblock" else "Block", true) {
                            if (!sazumi_blocked) sazumi_ask = "block"
                            else sazumi_scope.launch { runCatching { sazumi_engine.unblock(sazumi_id) }.onFailure { sazumi_problem = explain(it) } }
                        })
                    }
                },
            ) { sazumi_menu = false }
        }
        sazumi_held?.let { sazumi_holding ->
            val sazumi_message = sazumi_by_id[sazumi_holding.sazumi_item.sazumi_id] ?: sazumi_holding.sazumi_item
            val sazumi_own = sazumi_message.sazumi_sender == sazumi_me
            val sazumi_mark = sazumi_loves_by[sazumi_message.sazumi_id]?.firstOrNull { it.sazumi_person == sazumi_me }?.sazumi_emoji?.ifEmpty { "❤️" }
            val sazumi_talk = sazumi_message.sazumi_type != "call" && sazumi_message.sazumi_type != "gone"
            val sazumi_can = sazumi_talk && sazumi_chat?.sazumi_state == Chat.sazumi_active && sazumi_person?.sazumi_blocked != true
            FocusMenu(
                sazumi_holding, sazumi_own, sazumi_shift, sazumi_mark,
                if (sazumi_can) ({ sazumi_emoji ->
                    release { sazumi_engine.love(sazumi_message, sazumi_emoji != sazumi_mark, sazumi_emoji) }
                }) else null,
                buildList {
                    if (sazumi_can) add(Choice(Icons.sazumi_reply, "Reply") { release { sazumi_reply = sazumi_message.sazumi_id } })
                    if (sazumi_talk && sazumi_message.sazumi_text.isNotEmpty()) {
                        add(Choice(Icons.sazumi_copy, "Copy") { copy(sazumi_context, sazumi_message.sazumi_text); release() })
                    }
                    add(Choice(Icons.sazumi_trash, "Delete", true) { release { sazumi_doomed = sazumi_message } })
                },
                { release() },
            ) {
                BubbleBody(
                    sazumi_message, sazumi_own, true, if (sazumi_chat?.sazumi_group == true) nameOf(sazumi_message, sazumi_names, sazumi_me) else "",
                    quoteOf(sazumi_message, sazumi_by_id, sazumi_names, sazumi_me), sazumi_player, sazumi_chat?.sazumi_state == Chat.sazumi_request,
                )
            }
        }
        sazumi_doomed?.let { sazumi_message ->
            val sazumi_all = sazumi_message.sazumi_sender == sazumi_me && sazumi_message.sazumi_type != "call" &&
                sazumi_message.sazumi_type != "gone" && sazumi_chat?.sazumi_state == Chat.sazumi_active && sazumi_person?.sazumi_blocked != true
            val sazumi_mine = Act("Delete for me", true) {
                if (sazumi_player.sazumi_message == sazumi_message.sazumi_id) sazumi_player.stop()
                sazumi_engine.deleteMessage(sazumi_message)
            }
            val sazumi_every = Act("Delete for everyone", true) {
                if (sazumi_player.sazumi_message == sazumi_message.sazumi_id) sazumi_player.stop()
                sazumi_engine.deleteForAll(sazumi_message)
            }
            Ask(
                "Delete message?",
                if (sazumi_all) "Deleting for everyone removes it from their phone the next time it connects. They may have seen it already."
                else "It is removed from this phone only.",
                if (sazumi_all) listOf(sazumi_every, sazumi_mine, Act("Cancel")) else listOf(Act("Cancel"), sazumi_mine),
            ) { sazumi_doomed = null }
        }
        if (sazumi_ask == "friend" && sazumi_person != null) FriendPrompt(sazumi_person) { sazumi_ask = "" }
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
        if (sazumi_ask == "call") AskCall(sazumi_title, { sazumi_ask = "" }, sazumi_dial)
        if (sazumi_ask == "clear" || sazumi_ask == "delete") {
            val sazumi_delete = sazumi_ask == "delete"
            val sazumi_leaving = sazumi_delete && sazumi_chat?.sazumi_group == true && sazumi_chat?.sazumi_state != Chat.sazumi_left
            Ask(
                if (sazumi_delete) "Delete this chat?" else "Clear this chat?",
                if (sazumi_leaving) "You’ll leave the group and permanently delete its messages from this phone."
                else "This permanently removes all messages in this chat from your phone.",
                if (sazumi_delete) "Delete chat" else "Clear chat",
                sazumi_close = { sazumi_ask = "" },
                sazumi_alignment = androidx.compose.ui.BiasAlignment(0f, .14f),
            ) {
                sazumi_player.stop()
                if (sazumi_delete) {
                    sazumi_engine.deleteChat(sazumi_id)
                    sazumi_nav.back()
                } else sazumi_engine.clearChat(sazumi_id)
            }
        }
        if (sazumi_problem.isNotEmpty()) Ask(sazumi_problem, "", listOf(Act("OK"))) { sazumi_problem = "" }
        sazumi_viewed?.let { MediaViewer(it) { sazumi_viewed = null } }
        sazumi_once?.let { OnceViewer(it) { sazumi_once = null } }
        sazumi_sending?.let { sazumi_uri ->
            MediaPreview(sazumi_uri, {
                sazumi_picking[0]?.cancel()
                sazumi_sending = null
            }) {
                sazumi_picking[0]?.cancel()
                sazumi_engine.sendMedia(sazumi_id, sazumi_uri, it, sazumi_reply) { sazumi_text -> sazumi_problem = sazumi_text }
                sazumi_reply = ""
                sazumi_sending = null
            }
        }
    }
}

@Composable
private fun JumpDown(sazumi_action: () -> Unit) = Box(
    Modifier.layout { sazumi_part, sazumi_limits ->
        val sazumi_size = sazumi_part.measure(sazumi_limits.copy(minHeight = 0))
        layout(sazumi_size.width, 0) { sazumi_size.place(0, -sazumi_size.height) }
    }.sides().center().padding(end = 12.dp, bottom = 8.dp),
    Alignment.CenterEnd,
) {
    Box(
        Modifier.zoom(rememberPop(Unit)).size(44.dp).tap("Go to the newest message", sazumi_action = sazumi_action)
            .background(Color.White, CircleShape).border(1.dp, sazumi_line, CircleShape),
        Alignment.Center,
    ) { Glyph(Icons.sazumi_shrink, 22.dp, sazumi_color = sazumi_quiet) }
}

@Composable
private fun LockNote(sazumi_group: Boolean, sazumi_open: () -> Unit) = Box(Modifier.fillMaxWidth(), Alignment.Center) {
    Row(
        Modifier.widthIn(max = 380.dp).background(Color.White, RoundedCornerShape(10.dp))
            .then(if (sazumi_group) Modifier else Modifier.tap(sazumi_action = sazumi_open))
            .heightIn(min = 44.dp).padding(12.dp, 9.dp),
        Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
    ) {
        Glyph(Icons.sazumi_chat_lock, 18.dp, sazumi_color = sazumi_soft)
        Txt(
            if (sazumi_group) "Messages are end-to-end encrypted. Only group members can read them."
            else "Messages are end-to-end encrypted. Tap to verify the security code.",
            Modifier.weight(1f, false), 13, 500, sazumi_soft, sazumi_line_height = 1.4f,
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
    sazumi_modifier.clip(RoundedCornerShape(10.dp)).background(sazumi_fill)
        .drawBehind { drawRect(sazumi_berry, size = Size(4.dp.toPx(), size.height)) }.padding(14.dp, 7.dp, 10.dp, 7.dp),
) {
    Txt(sazumi_quote.first, sazumi_size = 13, sazumi_weight = 700, sazumi_color = sazumi_rose, sazumi_lines = 1)
    Txt(sazumi_quote.second, sazumi_size = 14, sazumi_lines = 2)
}

@Composable
private fun ColumnScope.Bubble(
    sazumi_message: Message,
    sazumi_own: Boolean,
    sazumi_last: Boolean,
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
    LaunchedEffect(Unit) { sazumi_enter.animateTo(1f, calm()) }
    val sazumi_place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val sazumi_loved = sazumi_loves.any { it.sazumi_person == sazumi_me }
    val sazumi_born = remember { SystemClock.uptimeMillis() }
    val sazumi_lift = {
        sazumi_haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        sazumi_place[0]?.let(sazumi_hold)
        Unit
    }
    Column(
        Modifier.align(if (sazumi_own) Alignment.End else Alignment.Start).layout { sazumi_part, sazumi_limits ->
            val sazumi_most = minOf((sazumi_limits.maxWidth * .78f).toInt(), 420.dp.roundToPx())
            val sazumi_size = sazumi_part.measure(sazumi_limits.copy(minWidth = 0, maxWidth = sazumi_most))
            layout(sazumi_size.width, sazumi_size.height) { sazumi_size.place(0, 0) }
        }.graphicsLayer {
            val sazumi_at = sazumi_enter.value
            transformOrigin = TransformOrigin(if (sazumi_own) 1f else 0f, 1f)
            alpha = if (sazumi_lifted) 0f else sazumi_at
            translationY = 24.dp.toPx() * (1f - sazumi_at)
            scaleX = .8f + .2f * sazumi_at
            scaleY = scaleX
        },
        horizontalAlignment = if (sazumi_own) Alignment.End else Alignment.Start,
    ) {
        BubbleBody(
            sazumi_message, sazumi_own, sazumi_last, sazumi_name, sazumi_quote, sazumi_player, sazumi_request,
            Modifier.onGloballyPositioned { sazumi_place[0] = it },
            Modifier.combinedClickable(
                remember { MutableInteractionSource() }, null,
                onLongClickLabel = "Message options",
                onLongClick = sazumi_lift,
                onClick = sazumi_open,
            ),
            sazumi_lift,
        )
        if (sazumi_loves.isNotEmpty()) {
            LoveBadge(sazumi_loved, sazumi_loves, remember { SystemClock.uptimeMillis() - sazumi_born < 600 }) {
                if (!sazumi_request) sazumi_engine.love(sazumi_message, !sazumi_loved, it)
            }
        }
    }
}

@Composable
private fun BubbleBody(
    sazumi_message: Message,
    sazumi_own: Boolean,
    sazumi_last: Boolean,
    sazumi_name: String,
    sazumi_quote: Pair<String, String>?,
    sazumi_player: VoicePlayer,
    sazumi_request: Boolean,
    sazumi_outer: Modifier = Modifier,
    sazumi_inner: Modifier = Modifier,
    sazumi_lift: (() -> Unit)? = null,
) {
    val sazumi_tail = if (sazumi_last) 5.dp else 18.dp
    val sazumi_shape = if (sazumi_own) RoundedCornerShape(18.dp, 18.dp, sazumi_tail, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, sazumi_tail)
    val sazumi_fill = if (sazumi_own) Color(0xFFFFD8C6) else sazumi_theirs
    val sazumi_faint = if (sazumi_own) Color(0xFF5B4840) else sazumi_quiet
    val sazumi_photo = sazumi_message.sazumi_type == "photo" || sazumi_message.sazumi_type == "video"
    val sazumi_info = remember(sazumi_message.sazumi_file) { decodeInfo(sazumi_message.sazumi_file) }
    val sazumi_link = remember(sazumi_message.sazumi_link) { decodeLink(sazumi_message.sazumi_link) }
    val sazumi_width = when {
        sazumi_link != null -> Modifier.widthIn(max = 360.dp)
        sazumi_photo -> Modifier.widthIn(max = 270.dp)
        else -> Modifier
    }
    Column(sazumi_outer.then(sazumi_width).clip(sazumi_shape).background(sazumi_fill).then(sazumi_inner)) {
        if (sazumi_name.isNotEmpty()) Txt(sazumi_name, Modifier.padding(14.dp, 9.dp, 14.dp, if (sazumi_photo) 7.dp else 0.dp), 13, 700, sazumi_rose, sazumi_lines = 1)
        if (sazumi_quote != null) Quote(
            sazumi_quote, Modifier.padding(10.dp, 9.dp, 10.dp, if (sazumi_photo) 8.dp else 1.dp),
            if (sazumi_own) Color(0x8CFFFFFF) else sazumi_field,
        )
        if (sazumi_link != null) LinkPanel(
            sazumi_message, sazumi_link, sazumi_info.takeIf { !sazumi_request && sazumi_message.sazumi_local != 2 },
            if (sazumi_own) Color(0x8CFFFFFF) else sazumi_field, sazumi_faint, sazumi_lift,
        )
        when (sazumi_message.sazumi_type) {
            "photo", "video" -> Box(contentAlignment = Alignment.Center) {
                val sazumi_ratio = if (sazumi_message.sazumi_width > 0 && sazumi_message.sazumi_height > 0)
                    (sazumi_message.sazumi_width.toFloat() / sazumi_message.sazumi_height).coerceIn(.6f, 2f) else 1f
                val sazumi_frame = Modifier.fillMaxWidth().aspectRatio(sazumi_ratio)
                val sazumi_word = if (sazumi_message.sazumi_video) "video" else "photo"
                if (sazumi_message.sazumi_local == 1 && sazumi_info != null) {
                    if (sazumi_message.sazumi_video) {
                        VideoCover(sazumi_info, sazumi_frame)
                        PlayDisc()
                    } else {
                        AsyncImage(sazumi_info, "Photo", sazumi_frame.background(Color.Black), contentScale = ContentScale.Fit)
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
                    Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
                ) {
                    if (sazumi_message.sazumi_video) Txt(clock(sazumi_message.sazumi_seconds), sazumi_size = 12, sazumi_weight = 700, sazumi_color = sazumi_faint)
                    Stamp(sazumi_message, sazumi_own, sazumi_faint)
                }
            }
            "once_photo", "once_video" -> Column(Modifier.padding(14.dp, 9.dp, 14.dp, 7.dp)) {
                val sazumi_ready = !sazumi_own && sazumi_message.sazumi_local == 1
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(if (sazumi_ready) sazumi_berry else Color(0x1AB84A1F), CircleShape), Alignment.Center) {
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
                Row(Modifier.align(Alignment.End), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { Stamp(sazumi_message, sazumi_own, sazumi_faint) }
            }
            "gone" -> Row(Modifier.padding(14.dp, 9.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Glyph(Icons.sazumi_trash, 17.dp, sazumi_color = sazumi_faint)
                Txt(if (sazumi_own) "You deleted this message" else "This message was deleted", Modifier.weight(1f, false), 14, sazumi_color = sazumi_faint)
                Txt(hourOf(sazumi_message.sazumi_at), sazumi_size = 12, sazumi_color = sazumi_faint)
            }
            "voice" -> Column(Modifier.padding(14.dp, 9.dp, 14.dp, 7.dp)) {
                VoiceLine(sazumi_message, sazumi_player, sazumi_request)
                Row(Modifier.align(Alignment.End).padding(top = 2.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { Stamp(sazumi_message, sazumi_own, sazumi_faint) }
            }
            "call" -> Row(Modifier.padding(14.dp, 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val sazumi_missed = !sazumi_own && sazumi_message.sazumi_text == "Missed call"
                Box(Modifier.size(44.dp).background(if (sazumi_missed) sazumi_wine else sazumi_berry, CircleShape), Alignment.Center) {
                    Glyph(Icons.sazumi_phone, 21.dp, sazumi_color = Color.White)
                }
                Column {
                    Txt(sazumi_message.sazumi_text, sazumi_weight = 700)
                    val sazumi_length = if (sazumi_message.sazumi_seconds > 0) ", ${clock(sazumi_message.sazumi_seconds)}" else ""
                    Txt(hourOf(sazumi_message.sazumi_at) + sazumi_length, sazumi_size = 13, sazumi_color = sazumi_faint)
                }
            }
            else -> Column(
                (if (sazumi_link != null) Modifier.fillMaxWidth() else Modifier)
                    .padding(14.dp, if (sazumi_link != null) 7.dp else if (sazumi_quote != null) 5.dp else if (sazumi_name.isNotEmpty()) 2.dp else 9.dp, 12.dp, 7.dp),
            ) {
                val sazumi_places = remember(sazumi_message.sazumi_text) { Links.find(sazumi_message.sazumi_text) }
                if (sazumi_places.isEmpty()) Txt(sazumi_message.sazumi_text) else LinkText(sazumi_message.sazumi_text, sazumi_places, sazumi_lift)
                Row(Modifier.align(Alignment.End).padding(top = 2.dp), Arrangement.spacedBy(4.dp),Alignment.CenterVertically) {
                    Stamp(sazumi_message, sazumi_own, sazumi_faint)
                }
            }
        }
    }
}

@Composable
private fun LinkText(sazumi_text: String, sazumi_places: List<LinkPlace>, sazumi_lift: (() -> Unit)?) {
    val sazumi_web = LocalUriHandler.current
    val sazumi_layout = remember { arrayOfNulls<TextLayoutResult>(1) }
    val sazumi_hold by rememberUpdatedState(sazumi_lift)
    val sazumi_marked = remember(sazumi_text) {
        buildAnnotatedString {
            append(sazumi_text)
            sazumi_places.forEach { addStyle(SpanStyle(sazumi_sure, textDecoration = TextDecoration.Underline), it.sazumi_start, it.sazumi_end) }
        }
    }
    BasicText(
        sazumi_marked,
        if (sazumi_lift == null) Modifier else Modifier.pointerInput(sazumi_text) {
            detectTapGestures(onLongPress = { sazumi_hold?.invoke() }) { sazumi_spot ->
                val sazumi_at = sazumi_layout[0]?.getOffsetForPosition(sazumi_spot) ?: return@detectTapGestures
                sazumi_places.firstOrNull { sazumi_at in it.sazumi_start until it.sazumi_end }?.let { runCatching { sazumi_web.openUri(it.sazumi_url) } }
            }
        },
        styleOf(),
        onTextLayout = { sazumi_layout[0] = it },
    )
}

@Composable
private fun LinkPanel(
    sazumi_message: Message,
    sazumi_link: Link,
    sazumi_info: SealedInfo?,
    sazumi_fill: Color,
    sazumi_faint: Color,
    sazumi_lift: (() -> Unit)?,
) {
    val sazumi_web = LocalUriHandler.current
    val sazumi_host = remember(sazumi_link.sazumi_url) { sazumi_link.sazumi_host }
    val sazumi_ratio = if (sazumi_message.sazumi_height > 0) sazumi_message.sazumi_width.toFloat() / sazumi_message.sazumi_height else 1f
    val sazumi_wide = sazumi_info != null && sazumi_message.sazumi_width >= 300 && sazumi_ratio >= 1.2f
    val sazumi_ready = sazumi_message.sazumi_local == 1
    Column(
        Modifier.padding(5.dp, 5.dp, 5.dp, 0.dp).fillMaxWidth()
            .tap("${sazumi_link.sazumi_title}, open $sazumi_host", sazumi_lift != null, sazumi_hold = sazumi_lift) {
                runCatching { sazumi_web.openUri(sazumi_link.sazumi_url) }
            }.clip(RoundedCornerShape(12.dp)).background(sazumi_fill),
    ) {
        if (sazumi_wide) Box(Modifier.fillMaxWidth().aspectRatio(sazumi_ratio.coerceIn(1.6f, 2.1f)).background(sazumi_line)) {
            if (sazumi_ready) AsyncImage(sazumi_info, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            if (sazumi_info != null && !sazumi_wide) {
                Box(Modifier.fillMaxWidth(.29f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(sazumi_line)) {
                    if (sazumi_ready) AsyncImage(sazumi_info, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Txt(sazumi_link.sazumi_title, sazumi_size = 15, sazumi_weight = 700, sazumi_line_height = 1.26f, sazumi_lines = 2)
                if (sazumi_link.sazumi_text.isNotBlank() && sazumi_link.sazumi_text != sazumi_link.sazumi_title) {
                    Txt(sazumi_link.sazumi_text, sazumi_size = 13, sazumi_color = sazumi_faint, sazumi_lines = 2)
                }
                Txt(sazumi_host, sazumi_size = 12, sazumi_weight = 600, sazumi_color = sazumi_faint, sazumi_lines = 1)
            }
        }
    }
}

@Composable
private fun LinkDraft(sazumi_card: LinkCard, sazumi_close: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(12.dp, 6.dp, 12.dp, 0.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)
        .drawBehind { drawRect(sazumi_berry, size = Size(3.dp.toPx(), size.height)) }.padding(start = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    sazumi_card.sazumi_picture?.let { sazumi_picture ->
        AsyncImage(sazumi_picture.sazumi_bytes, null, Modifier.size(48.dp).clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
    }
    Column(Modifier.weight(1f).padding(9.dp, 8.dp, 2.dp, 8.dp), Arrangement.spacedBy(2.dp)) {
        Txt(sazumi_card.sazumi_link.sazumi_title, sazumi_size = 14, sazumi_weight = 700, sazumi_lines = 2)
        Txt(sazumi_card.sazumi_link.sazumi_host, sazumi_size = 12, sazumi_color = sazumi_quiet, sazumi_lines = 1)
    }
    IconButton(Icons.sazumi_close, "Remove link preview", sazumi_size = 18.dp, sazumi_color = sazumi_quiet, sazumi_action = sazumi_close)
}

@Composable
private fun VideoCover(sazumi_info: SealedInfo, sazumi_modifier: Modifier) {
    val sazumi_engine = LocalEngine.current
    val sazumi_cover by produceState<Bitmap?>(null, sazumi_info) { value = withContext(Dispatchers.IO) { Media.frame(sazumi_engine, sazumi_info) } }
    Box(sazumi_modifier.background(Color.Black)) {
        sazumi_cover?.let { Image(it.asImageBitmap(), "Video", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

@Composable
private fun Stamp(sazumi_message: Message, sazumi_own: Boolean, sazumi_ink: Color) {
    Txt(hourOf(sazumi_message.sazumi_at), sazumi_size = 12, sazumi_color = sazumi_ink)
    if (sazumi_own) StatusMark(sazumi_message.sazumi_status, true)
}

@Composable
private fun LoveBadge(sazumi_loved: Boolean, sazumi_loves: List<Love>, sazumi_calm: Boolean, sazumi_flip: (String) -> Unit) {
    val sazumi_marks = sazumi_loves.map { it.sazumi_emoji.ifEmpty { "❤️" } }.distinct().take(3)
    Row(
        Modifier.layout { sazumi_part, sazumi_limits ->
            val sazumi_size = sazumi_part.measure(sazumi_limits)
            val sazumi_lap = 5.dp.roundToPx()
            layout(sazumi_size.width, sazumi_size.height - sazumi_lap) { sazumi_size.place(0, -sazumi_lap) }
        }.padding(horizontal = 10.dp).zoom(rememberPop(sazumi_marks, sazumi_calm)).tap(
            if (sazumi_loved) "Remove your reaction" else "React with ${sazumi_marks.first()}",
            sazumi_state = sazumi_marks.joinToString(" "),
        ) { sazumi_flip(sazumi_marks.first()) }
            .background(sazumi_pale, RoundedCornerShape(15.dp)).padding(2.dp)
            .background(Color.White, RoundedCornerShape(13.dp)).heightIn(min = 22.dp).padding(9.dp, 2.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        sazumi_marks.forEach { Emoji(it, 14.dp) }
        if (sazumi_loves.size > 1) Txt("${sazumi_loves.size}", sazumi_size = 13, sazumi_weight = 700)
    }
}

@Composable
private fun VoiceLine(sazumi_message: Message, sazumi_player: VoicePlayer, sazumi_request: Boolean) {
    val sazumi_current = sazumi_player.sazumi_message == sazumi_message.sazumi_id
    val sazumi_playing = sazumi_current && sazumi_player.sazumi_playing
    val sazumi_progress = if (sazumi_current) sazumi_player.sazumi_progress else 0f
    val sazumi_ready = sazumi_message.sazumi_local == 1
    val sazumi_bars = remember(sazumi_message.sazumi_wave) {
        sazumi_message.sazumi_wave.split(',').mapNotNull { it.toIntOrNull() }.ifEmpty { List(22) { 6 } }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(44.dp).tap(if (sazumi_playing) "Pause voice message" else "Play voice message", sazumi_ready) { sazumi_player.toggle(sazumi_message) }
                .background(sazumi_berry, CircleShape),
            Alignment.Center,
        ) { Glyph(if (sazumi_playing) Icons.sazumi_pause else Icons.sazumi_play, 20.dp, sazumi_color = Color.White) }
        Bars(sazumi_bars, sazumi_progress, sazumi_playing, Modifier.weight(1f, false))
        Txt(
            when {
                sazumi_request || sazumi_ready -> clock(kotlin.math.ceil(sazumi_message.sazumi_seconds * (1f - sazumi_progress)).toInt())
                sazumi_message.sazumi_local == 2 -> "Gone"
                else -> "…"
            },
            Modifier.widthIn(min = 30.dp), 13, 600, sazumi_lines = 1,
        )
    }
}

@Composable
private fun Bars(sazumi_bars: List<Int>, sazumi_progress: Float, sazumi_playing: Boolean, sazumi_modifier: Modifier) {
    val sazumi_beat = if (!sazumi_playing) null else rememberInfiniteTransition(label = "beat").animateFloat(
        0f, 1f, infiniteRepeatable(tween(520, easing = androidx.compose.animation.core.LinearEasing)), label = "beat",
    )
    Canvas(sazumi_modifier.size(129.dp, 32.dp)) {
        val sazumi_step = (size.width + 3.dp.toPx()) / sazumi_bars.size
        sazumi_bars.forEachIndexed { sazumi_index, sazumi_height ->
            val sazumi_phase = sazumi_beat?.let { ((it.value * 520 + sazumi_index * 97) % 520) / 520f }
            val sazumi_grow = if (sazumi_phase == null) 1f else 1f + .4f * sazumi_smooth.transform(1f - kotlin.math.abs(sazumi_phase * 2 - 1f))
            val sazumi_tall = minOf(sazumi_height.dp.toPx() * sazumi_grow, size.height)
            drawRoundRect(
                if (sazumi_index.toFloat() / sazumi_bars.size < sazumi_progress) sazumi_berry else sazumi_rest,
                Offset(sazumi_index * sazumi_step, (size.height - sazumi_tall) / 2),
                Size(minOf(3.dp.toPx(), sazumi_step * .6f), sazumi_tall),
                CornerRadius(2.dp.toPx()),
            )
        }
    }
}

private val sazumi_rest = Color(0xFFD3BDB4)

@Composable
private fun TypingBubble(sazumi_label: String, sazumi_kind: String) = Box(Modifier.center().padding(top = 10.dp)) {
    val sazumi_enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { sazumi_enter.animateTo(1f, calm()) }
    val sazumi_loop = rememberInfiniteTransition(label = "wave")
    Row(
        Modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0f, 1f)
            scaleX = .8f + .2f * sazumi_enter.value
            scaleY = scaleX
            alpha = sazumi_enter.value
        }.semantics { contentDescription = sazumi_label }.background(sazumi_theirs, RoundedCornerShape(18.dp, 18.dp, 18.dp, 5.dp))
            .height(42.dp).padding(horizontal = 16.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        val sazumi_icon = when (sazumi_kind) {
            "pick", "photo" -> Icons.sazumi_picture
            "video" -> Icons.sazumi_play
            "voice" -> Icons.sazumi_mic
            else -> null
        }
        if (sazumi_icon != null) Glyph(sazumi_icon, 20.dp, Modifier.padding(end = 2.dp), sazumi_berry)
        repeat(3) { sazumi_index ->
            val sazumi_wave = sazumi_loop.animateFloat(
                0f, 0f,
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 1250
                        0f at 0 using sazumi_smooth
                        1f at 320 using sazumi_smooth
                        0f at 640
                    },
                    RepeatMode.Restart,
                    StartOffset(sazumi_index * 160, StartOffsetType.Delay),
                ),
                label = "dot",
            )
            Canvas(Modifier.size(8.dp)) {
                drawCircle(lerp(sazumi_rest, sazumi_berry, sazumi_wave.value), size.width / 2, center + Offset(0f, -5.dp.toPx() * sazumi_wave.value))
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
        SoftButton("Delete", Modifier.weight(1f), sazumi_plum, Color.White, sazumi_delete)
        SoftButton("Block", Modifier.weight(1f), sazumi_fill = Color.White, sazumi_action = sazumi_block)
    }
}

@Composable
private fun Composer(
    sazumi_chat: String,
    sazumi_add: () -> Unit,
    sazumi_send: (String, String) -> Unit,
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
    val sazumi_url = remember(sazumi_draft) { Links.find(sazumi_draft).firstOrNull()?.sazumi_url.orEmpty() }
    var sazumi_skipped by rememberSaveable(sazumi_url) { mutableStateOf("") }
    val sazumi_card by produceState<LinkCard?>(null, sazumi_url, sazumi_skipped) {
        value = null
        if (sazumi_url.isNotEmpty() && sazumi_url != sazumi_skipped) {
            delay(500)
            value = sazumi_engine.preview(sazumi_url).await()
        }
    }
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

    LaunchedEffect(sazumi_sends) { if (sazumi_sends > 0) { sazumi_fly.snapTo(0f); sazumi_fly.animateTo(1f, calm()) } }
    val sazumi_grow = animateFloatAsState(if (sazumi_recording) 1.15f else 1f, quick(), label = "grow")
    LaunchedEffect(sazumi_recording) {
        while (sazumi_recording) {
            sazumi_seconds = sazumi_recorder.sample()
            delay(80)
        }
    }
    DisposableEffect(sazumi_recording) {
        if (sazumi_recording) sazumi_window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val sazumi_note = if (sazumi_recording) sazumi_engine.doing(sazumi_chat, "voice") else null
        onDispose {
            sazumi_note?.cancel()
            sazumi_window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { end(false) } }

    if (!sazumi_recording && sazumi_url != sazumi_skipped) {
        sazumi_card?.takeIf { it.sazumi_link.sazumi_url == sazumi_url }?.let { LinkDraft(it) { sazumi_skipped = sazumi_url } }
    }
    Row(
        Modifier.fillMaxWidth().padding(12.dp, 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.Bottom,
    ) {
        if (sazumi_recording) {
            Row(
                Modifier.weight(1f).heightIn(min = 50.dp).background(Color.White, RoundedCornerShape(25.dp))
                    .padding(start = if (sazumi_free) 4.dp else 18.dp, end = 18.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) {
                if (sazumi_free) IconButton(Icons.sazumi_close, "Cancel recording", sazumi_size = 20.dp) { end(false) }
                Box(Modifier.size(10.dp).background(sazumi_wine, CircleShape))
                Txt(clock(sazumi_seconds), sazumi_weight = 700)
                Txt(if (sazumi_free) "Recording…" else "Slide to cancel", Modifier.weight(1f).graphicsLayer { translationX = sazumi_drag / 2 }, 15, sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center, sazumi_lines = 1)
            }
        } else {
            Field(
                sazumi_draft, "Message", Modifier.weight(1f), sazumi_radius = 25.dp, sazumi_height = 50.dp,
                sazumi_fill = Color.White, sazumi_lines = 5,
                sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                sazumi_start = { IconButton(Icons.sazumi_plus, "Add photo or video", sazumi_color = sazumi_quiet, sazumi_action = sazumi_add) },
            ) {
                sazumi_draft = it
                if (it.isNotBlank()) sazumi_engine.typeIn(sazumi_chat)
            }
        }
        if (sazumi_draft.isNotBlank() && !sazumi_recording) {
            Box(
                Modifier.size(50.dp).tap("Send") {
                    sazumi_send(sazumi_draft, if (sazumi_url == sazumi_skipped) "" else sazumi_url)
                    sazumi_draft = ""
                    sazumi_skipped = ""
                    sazumi_sends++
                }.background(sazumi_berry, CircleShape),
                Alignment.Center,
            ) { Glyph(Icons.sazumi_send, 23.dp, sazumi_color = Color.White) }
        } else {
            Box(
                Modifier.size(50.dp).semantics {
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
                    scaleX = sazumi_grow.value
                    scaleY = scaleX
                }.clip(CircleShape).background(sazumi_berry),
                Alignment.Center,
            ) {
                if (sazumi_recording && sazumi_free) Glyph(Icons.sazumi_send, 23.dp, sazumi_color = Color.White)
                else Glyph(Icons.sazumi_mic, 23.dp, Modifier.graphicsLayer { alpha = sazumi_fly.value }, Color.White)
                Glyph(
                    Icons.sazumi_send, 23.dp,
                    Modifier.graphicsLayer {
                        alpha = 1f - sazumi_fly.value
                        translationY = -30.dp.toPx() * sazumi_fly.value
                    },
                    Color.White,
                )
            }
        }
    }
}
