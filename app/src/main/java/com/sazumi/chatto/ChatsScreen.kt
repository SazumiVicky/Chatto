package com.sazumi.chatto

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.flowOf

private val sazumi_filters = listOf("All", "Unread", "Groups")

@Composable
fun ChatsScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    val sazumi_chats by remember { sazumi_dao.watchChats(sazumi_me) }.collectAsStateWithLifecycle(null)
    val sazumi_online by sazumi_engine.sazumi_online.collectAsStateWithLifecycle()
    val sazumi_typing by sazumi_engine.sazumi_typing.collectAsStateWithLifecycle()
    var sazumi_filter by rememberSaveable { mutableIntStateOf(0) }
    var sazumi_moved by rememberSaveable { mutableStateOf(false) }
    var sazumi_query by rememberSaveable { mutableStateOf("") }
    val sazumi_search = sazumi_query.trim()
    val sazumi_found by remember(sazumi_search) {
        if (sazumi_search.isEmpty()) flowOf(emptyList<String>()) else sazumi_dao.searchChats(sazumi_search)
    }.collectAsStateWithLifecycle(emptyList())
    val sazumi_list = sazumi_chats.orEmpty().filter {
        (sazumi_filter == 0 || sazumi_filter == 1 && it.sazumi_unread > 0 || sazumi_filter == 2 && it.sazumi_chat.sazumi_group) &&
            (sazumi_search.isEmpty() || it.sazumi_title.contains(sazumi_search, true) || it.sazumi_chat.sazumi_id in sazumi_found)
    }
    var sazumi_fresh by rememberSaveable { mutableStateOf(true) }
    val sazumi_born = remember(sazumi_filter, sazumi_chats == null) { if (sazumi_fresh) SystemClock.uptimeMillis() else 0L }
    LaunchedEffect(sazumi_chats == null) { if (sazumi_chats != null) sazumi_fresh = false }

    Column(Modifier.fillMaxSize().background(sazumi_paper)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 30.dp, 30.dp)).sea()
                .statusBarsPadding().padding(20.dp, 16.dp, 20.dp, 20.dp),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Txt("Chatto", sazumi_size = 30, sazumi_weight = 800, sazumi_spacing = -.04f)
                Avatar(
                    sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo ?: "cat:sunrise", 48.dp, 18,
                    Modifier.tap("Your profile") { sazumi_nav.go("profile") },
                )
            }
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(Color.White)
                    .heightIn(min = 50.dp).padding(start = 16.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Glyph(Icons.sazumi_search, 22.dp)
                Field(
                    sazumi_query, "Search name or message", Modifier.weight(1f), "Search chats", 500,
                    sazumi_radius = 0.dp, sazumi_height = 48.dp, sazumi_padding = 0.dp, sazumi_fill = Color.White,
                    sazumi_keyboard = KeyboardOptions(imeAction = ImeAction.Search),
                ) { sazumi_query = it }
                if (sazumi_query.isNotEmpty()) IconButton(Icons.sazumi_close, "Clear search", sazumi_size = 18.dp) { sazumi_query = "" }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().imePadding()) {
            item("update") { UpdateCard(Modifier.padding(20.dp, 14.dp, 20.dp, 0.dp)) }
            item("stories") { StoryRow(sazumi_nav, sazumi_profile) }
            item("filters") {
                Filters(sazumi_filter) {
                    sazumi_fresh = true
                    sazumi_moved = true
                    sazumi_filter = it
                }
            }
            itemsIndexed(sazumi_list, { _, sazumi_row -> sazumi_row.sazumi_chat.sazumi_id }) { sazumi_index, sazumi_row ->
                val sazumi_id = sazumi_row.sazumi_chat.sazumi_id
                val sazumi_enter = remember(sazumi_born) {
                    Animatable(if (sazumi_index < 14 && SystemClock.uptimeMillis() - sazumi_born < 400) 0f else 1f)
                }
                LaunchedEffect(sazumi_enter) {
                    if (sazumi_enter.value < 1f) {
                        sazumi_enter.animateTo(1f, tween(if (sazumi_moved) 400 else 500, sazumi_index * 55, sazumi_smooth))
                    }
                }
                val sazumi_side = sazumi_moved && sazumi_filter != 1
                ChatLine(
                    sazumi_row,
                    sazumi_me,
                    sazumi_id in sazumi_online,
                    sazumi_typing.containsKey(sazumi_id),
                    Modifier.animateItem(fadeInSpec = null).graphicsLayer {
                        alpha = sazumi_enter.value
                        val sazumi_left = 1f - sazumi_enter.value
                        if (sazumi_side) translationX = 26.dp.toPx() * sazumi_left else translationY = 22.dp.toPx() * sazumi_left
                    },
                ) { sazumi_nav.go("room:$sazumi_id") }
            }
            if (sazumi_chats != null && sazumi_list.isEmpty()) {
                item("empty") {
                    Txt(
                        when {
                            sazumi_search.isNotEmpty() -> "No chats match your search."
                            sazumi_filter == 1 -> "You’re all caught up."
                            sazumi_filter == 2 -> "No groups yet."
                            else -> "No chats yet. Tap New chat to find a friend."
                        },
                        Modifier.fillMaxWidth().padding(20.dp, 40.dp), sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center,
                    )
                }
            }
        }
        BottomBar(sazumi_nav, "chats")
    }
}

@Composable
fun BottomBar(sazumi_nav: Nav, sazumi_tab: String) = Row(
    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 6.dp, 16.dp, 12.dp)
        .shadow(14.dp, RoundedCornerShape(34.dp), ambientColor = sazumi_berry, spotColor = sazumi_berry)
        .background(Color.White, RoundedCornerShape(34.dp)).padding(8.dp, 7.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val sazumi_chats = sazumi_tab == "chats"
    Tab(if (sazumi_chats) Icons.sazumi_chats else Icons.sazumi_chats_line, "Chats", sazumi_chats, Modifier.weight(1f)) { sazumi_nav.home() }
    Box(
        Modifier.size(56.dp).tap("New chat") { sazumi_nav.go("new") }
            .background(Brush.linearGradient(listOf(Color(0xFF0A8DB0), Color(0xFF076A8A))), CircleShape),
        Alignment.Center,
    ) { Glyph(Icons.sazumi_plus, 26.dp, sazumi_color = Color.White) }
    Tab(if (sazumi_chats) Icons.sazumi_phone else Icons.sazumi_phone_full, "Calls", !sazumi_chats, Modifier.weight(1f)) { sazumi_nav.go("calls") }
}

@Composable
private fun Tab(
    sazumi_icon: androidx.compose.ui.graphics.vector.ImageVector,
    sazumi_text: String,
    sazumi_on: Boolean,
    sazumi_modifier: Modifier,
    sazumi_action: () -> Unit,
) = Column(
    sazumi_modifier.tap(sazumi_role = Role.Tab, sazumi_state = if (sazumi_on) "Selected" else null, sazumi_action = sazumi_action)
        .heightIn(min = 54.dp),
    Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    val sazumi_ink = if (sazumi_on) sazumi_rose else sazumi_quiet
    val sazumi_grow = remember { Animatable(0f) }
    LaunchedEffect(sazumi_on) { if (sazumi_on) sazumi_grow.animateTo(1f, tween(380, easing = sazumi_spring)) }
    Box(Modifier.size(60.dp, 31.dp), Alignment.Center) {
        if (sazumi_on) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                scaleX = .5f + .5f * sazumi_grow.value
                alpha = sazumi_grow.value.coerceIn(0f, 1f)
            }.background(sazumi_peach, RoundedCornerShape(16.dp)))
        }
        Glyph(sazumi_icon, 23.dp, sazumi_color = sazumi_ink)
    }
    Txt(sazumi_text, sazumi_size = 12, sazumi_weight = if (sazumi_on) 800 else 600, sazumi_color = sazumi_ink, sazumi_lines = 1)
}

@Composable
private fun Filters(sazumi_picked: Int, sazumi_pick: (Int) -> Unit) = BoxWithConstraints(
    Modifier.padding(20.dp, 14.dp, 20.dp, 6.dp).fillMaxWidth().height(48.dp)
        .clip(RoundedCornerShape(24.dp)).background(sazumi_field),
) {
    val sazumi_width = (maxWidth - 8.dp) / 3
    val sazumi_pill = animateFloatAsState(sazumi_picked.toFloat(), tween(420, easing = sazumi_spring), label = "pill")
    Box(
        Modifier.graphicsLayer { translationX = 4.dp.toPx() + sazumi_width.toPx() * sazumi_pill.value }
            .padding(vertical = 4.dp).width(sazumi_width).height(40.dp).background(sazumi_plum, RoundedCornerShape(20.dp))
    )
    Row(Modifier.fillMaxWidth()) {
        sazumi_filters.forEachIndexed { sazumi_index, sazumi_name ->
            val sazumi_ink by animateColorAsState(if (sazumi_index == sazumi_picked) Color.White else sazumi_plum, tween(250), label = "ink")
            Box(
                Modifier.weight(1f).tap(
                    sazumi_role = Role.Tab, sazumi_state = if (sazumi_index == sazumi_picked) "Selected" else null,
                ) { if (sazumi_index != sazumi_picked) sazumi_pick(sazumi_index) }.height(48.dp),
                Alignment.Center,
            ) { Txt(sazumi_name, sazumi_size = 15, sazumi_weight = 700, sazumi_color = sazumi_ink, sazumi_lines = 1) }
        }
    }
}

@Composable
private fun StoryRow(sazumi_nav: Nav, sazumi_profile: ProfileRow?) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_after = remember { System.currentTimeMillis() - sazumi_day }
    val sazumi_stories by remember { sazumi_dao.watchStories(sazumi_after) }.collectAsStateWithLifecycle(emptyList())
    val sazumi_people by remember { sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_views by remember { sazumi_dao.watchViewTotal(sazumi_after) }.collectAsStateWithLifecycle(0)
    val sazumi_friends = orderStories(sazumi_stories, sazumi_people, sazumi_me)
    LazyRow(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item("add") {
            StoryDot("Add", "Add story", { sazumi_nav.go("addstory") }) {
                Box(Modifier.size(56.dp).background(sazumi_coral, CircleShape), Alignment.Center) { Glyph(Icons.sazumi_plus, 26.dp) }
            }
        }
        if (sazumi_stories.any { it.sazumi_owner == sazumi_me }) {
            item("mine") {
                StoryDot(if (sazumi_views == 1) "1 view" else "$sazumi_views views", "Your story", { sazumi_nav.go("mystory") }) {
                    Avatar(sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), 56.dp, 20)
                }
            }
        }
        itemsIndexed(sazumi_friends, { _, sazumi_person -> sazumi_person.sazumi_id }) { sazumi_index, sazumi_person ->
            val sazumi_new = sazumi_stories.any { it.sazumi_owner == sazumi_person.sazumi_id && !it.sazumi_seen }
            StoryDot(
                sazumi_person.sazumi_title.substringBefore(' '), "Story from ${sazumi_person.sazumi_title}",
                { sazumi_nav.go("story:${sazumi_person.sazumi_id}") },
                Modifier.zoom(rememberPop(Unit, sazumi_delay = 60 + sazumi_index.coerceAtMost(8) * 60)),
            ) {
                Ring(if (sazumi_new) sazumi_berry else sazumi_ring_off, 50.dp) {
                    Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 50.dp, 19)
                }
            }
        }
    }
}

fun orderStories(sazumi_stories: List<Story>, sazumi_people: List<Person>, sazumi_me: String): List<Person> {
    val sazumi_known = sazumi_people.filter { it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }.associateBy { it.sazumi_id }
    return sazumi_stories.filter { it.sazumi_owner != sazumi_me && it.sazumi_owner in sazumi_known }
        .groupBy { it.sazumi_owner }.entries
        .sortedWith(
            compareBy<Map.Entry<String, List<Story>>> { sazumi_entry -> sazumi_entry.value.all { it.sazumi_seen } }
                .thenByDescending { sazumi_entry -> sazumi_entry.value.maxOf { it.sazumi_at } }
        )
        .mapNotNull { sazumi_known[it.key] }
}

@Composable
private fun StoryDot(
    sazumi_text: String,
    sazumi_label: String,
    sazumi_action: () -> Unit,
    sazumi_modifier: Modifier = Modifier,
    sazumi_content: @Composable () -> Unit,
) = Column(
    sazumi_modifier.width(62.dp).tap(sazumi_label, sazumi_action = sazumi_action),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.size(62.dp), Alignment.Center) { sazumi_content() }
    Txt(sazumi_text, Modifier.padding(top = 4.dp), 13, 700, sazumi_align = TextAlign.Center, sazumi_lines = 1)
}

@Composable
private fun ChatLine(
    sazumi_row: ChatRow,
    sazumi_me: String,
    sazumi_online: Boolean,
    sazumi_typing: Boolean,
    sazumi_modifier: Modifier,
    sazumi_action: () -> Unit,
) {
    val sazumi_chat = sazumi_row.sazumi_chat
    val sazumi_request = sazumi_chat.sazumi_state == Chat.sazumi_request
    val sazumi_type = sazumi_row.sazumi_last_type
    val sazumi_own = sazumi_type != null && sazumi_type != "notice" && sazumi_type != "call" && sazumi_row.sazumi_last_sender == sazumi_me
    val sazumi_words = when {
        sazumi_typing -> "typing…"
        sazumi_type == null -> if (sazumi_request) "Wants to add you" else "Say hello"
        else -> {
            val sazumi_preview = Notifier.preview(sazumi_type, sazumi_row.sazumi_last_text.orEmpty(), sazumi_row.sazumi_last_seconds ?: 0)
                .replace('\n', ' ')
            when {
                sazumi_own && sazumi_type == "gone" -> "You deleted this message"
                sazumi_own -> "You: ${if (sazumi_type in sazumi_media_types) sazumi_preview.replaceFirstChar { it.lowercase() } else sazumi_preview}"
                sazumi_chat.sazumi_group && sazumi_type != "notice" && sazumi_type != "call" -> "${sazumi_row.sazumi_last_name.orEmpty().ifEmpty { "New person" }}: $sazumi_preview"
                else -> sazumi_preview
            }
        }
    }
    val sazumi_unread = sazumi_row.sazumi_unread
    Row(
        sazumi_modifier.fillMaxWidth().tap(sazumi_action = sazumi_action).padding(horizontal = 20.dp)
            .heightIn(min = 74.dp).padding(vertical = 6.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(54.dp)) {
            Avatar(
                sazumi_chat.sazumi_id, sazumi_row.sazumi_title,
                if (sazumi_chat.sazumi_group) sazumi_chat.sazumi_photo.takeIf { sazumi_chat.sazumi_photo_local == 1 }.orEmpty()
                else sazumi_row.sazumi_person_photo.orEmpty(),
                54.dp, 20, sazumi_hidden = sazumi_request,
            )
            if (sazumi_online) OnlineDot(Modifier.align(Alignment.BottomEnd).semantics { contentDescription = "Online" })
        }
        Column(Modifier.weight(1f)) {
            Txt(sazumi_row.sazumi_title, sazumi_size = 17, sazumi_weight = 700, sazumi_spacing = -.01f, sazumi_lines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (sazumi_own && !sazumi_typing && sazumi_type != "gone") StatusMark(sazumi_row.sazumi_last_status ?: 0, 18, Color(0xFF6D8797))
                Txt(
                    sazumi_words,
                    sazumi_weight = if (sazumi_unread > 0) 700 else 500,
                    sazumi_color = if (sazumi_typing) sazumi_rose else if (sazumi_unread > 0) sazumi_plum else sazumi_quiet,
                    sazumi_lines = 1,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Txt(shortOf(maxOf(sazumi_row.sazumi_last_at ?: 0, sazumi_chat.sazumi_at.takeIf { sazumi_row.sazumi_last_at == null } ?: 0)), sazumi_size = 13, sazumi_color = sazumi_quiet)
            if (sazumi_unread > 0) {
                Box(
                    Modifier.zoom(rememberPop(sazumi_unread, sazumi_delay = 260)).heightIn(min = 24.dp).widthIn(min = 24.dp)
                        .background(sazumi_berry, RoundedCornerShape(12.dp)).padding(horizontal = 7.dp),
                    Alignment.Center,
                ) { Txt(if (sazumi_unread > 99) "99+" else "$sazumi_unread", sazumi_size = 13, sazumi_weight = 800, sazumi_color = Color.White) }
            } else {
                Box(Modifier.size(24.dp))
            }
        }
    }
}

@Composable
fun StatusMark(sazumi_status: Int, sazumi_size: Int, sazumi_gray: Color) {
    val sazumi_label = listOf("Waiting", "Sent", "Delivered", "Seen")[sazumi_status.coerceIn(0, 3)]
    val sazumi_ink by animateColorAsState(
        when (sazumi_status) {
            Status.sazumi_seen -> Color(0xFF006FE0)
            else -> sazumi_gray
        },
        tween(300), label = "status",
    )
    Glyph(
        when (sazumi_status) {
            Status.sazumi_waiting -> Icons.sazumi_clock
            Status.sazumi_sent -> Icons.sazumi_one
            else -> Icons.sazumi_two
        },
        sazumi_size.dp,
        Modifier.zoom(rememberPop(sazumi_status, true)).semantics { contentDescription = sazumi_label },
        sazumi_ink,
    )
}
