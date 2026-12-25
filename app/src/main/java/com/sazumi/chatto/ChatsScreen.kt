package com.sazumi.chatto

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.flowOf

private val sazumi_filters = listOf("All", "Unread", "Groups")
private val sazumi_blush = Color(0xFFFFF0E9)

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
    var sazumi_query by rememberSaveable { mutableStateOf("") }
    val sazumi_search = sazumi_query.trim()
    val sazumi_found by remember(sazumi_search) {
        if (sazumi_search.isEmpty()) flowOf(emptyList<String>()) else sazumi_dao.searchChats(sazumi_search)
    }.collectAsStateWithLifecycle(emptyList())
    val sazumi_list = remember(sazumi_chats, sazumi_filter, sazumi_search, sazumi_found) {
        sazumi_chats.orEmpty().filter {
            (sazumi_filter == 0 || sazumi_filter == 1 && it.sazumi_unread > 0 || sazumi_filter == 2 && it.sazumi_chat.sazumi_group) &&
                (sazumi_search.isEmpty() || it.sazumi_title.contains(sazumi_search, true) || it.sazumi_chat.sazumi_id in sazumi_found)
        }
    }
    var sazumi_fresh by rememberSaveable { mutableStateOf(true) }
    val sazumi_born = remember(sazumi_filter, sazumi_chats == null) { if (sazumi_fresh) SystemClock.uptimeMillis() else 0L }
    LaunchedEffect(sazumi_chats == null) { if (sazumi_chats != null) sazumi_fresh = false }

    Column(Modifier.fillMaxSize().background(sazumi_paper)) {
        Column(
            Modifier.fillMaxWidth().background(sazumi_top).statusBarsPadding().sides().center().padding(20.dp, 6.dp, 20.dp, 16.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Txt("Chatto", Modifier.weight(1f), 26, 800, sazumi_spacing = -.03f, sazumi_lines = 1)
                IconButton(Icons.sazumi_plus, "New chat", sazumi_size = 25.dp) { sazumi_nav.go("new") }
                Avatar(
                    sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo ?: "cat:sunrise", 44.dp, 14,
                    Modifier.tap("Your profile") { sazumi_nav.go("profile") }, Color.White,
                )
            }
            Field(
                sazumi_query, "Search name or message", Modifier.fillMaxWidth(), "Search chats", 15,
                sazumi_height = 46.dp, sazumi_fill = Color.White,
                sazumi_keyboard = KeyboardOptions(imeAction = ImeAction.Search),
                sazumi_start = { Box(Modifier.size(44.dp), Alignment.Center) { Glyph(Icons.sazumi_search, 20.dp, sazumi_color = sazumi_quiet) } },
                sazumi_end = if (sazumi_query.isEmpty()) null else ({
                    IconButton(Icons.sazumi_close, "Clear search", sazumi_size = 18.dp, sazumi_color = sazumi_quiet) { sazumi_query = "" }
                }),
            ) { sazumi_query = it }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().sides().imePadding()) {
            item("update") { UpdateCard(Modifier.center().padding(20.dp, 16.dp, 20.dp, 0.dp)) }
            item("stories") { StoryRow(sazumi_nav, sazumi_profile) }
            item("filters") {
                Filters(sazumi_filter) {
                    sazumi_fresh = true
                    sazumi_filter = it
                }
            }
            itemsIndexed(sazumi_list, { _, sazumi_row -> sazumi_row.sazumi_chat.sazumi_id }) { sazumi_index, sazumi_row ->
                val sazumi_id = sazumi_row.sazumi_chat.sazumi_id
                val sazumi_enter = remember(sazumi_born) {
                    Animatable(if (sazumi_index < 12 && SystemClock.uptimeMillis() - sazumi_born < 400) 0f else 1f)
                }
                LaunchedEffect(sazumi_enter) {
                    if (sazumi_enter.value < 1f) sazumi_enter.animateTo(1f, tween(320, sazumi_index * 25, sazumi_smooth))
                }
                ChatLine(
                    sazumi_row,
                    sazumi_me,
                    sazumi_id in sazumi_online,
                    sazumi_typing.containsKey(sazumi_id),
                    Modifier.animateItem(fadeInSpec = null, placementSpec = calm(), fadeOutSpec = quick()).graphicsLayer {
                        alpha = sazumi_enter.value
                        translationY = 16.dp.toPx() * (1f - sazumi_enter.value)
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
fun BottomBar(sazumi_nav: Nav, sazumi_tab: String) = Column(Modifier.fillMaxWidth().background(Color.White)) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(sazumi_line))
    Row(Modifier.navigationBarsPadding().sides().center(440.dp).padding(horizontal = 20.dp)) {
        Tab(Icons.sazumi_chats, "Chats", sazumi_tab == "chats", Modifier.weight(1f)) { sazumi_nav.home() }
        Tab(Icons.sazumi_story, "Story", null, Modifier.weight(1f)) { sazumi_nav.go("addstory") }
        Tab(Icons.sazumi_phone, "Calls", sazumi_tab == "calls", Modifier.weight(1f)) { sazumi_nav.go("calls") }
    }
}

@Composable
private fun Tab(sazumi_icon: ImageVector, sazumi_text: String, sazumi_on: Boolean?, sazumi_modifier: Modifier, sazumi_action: () -> Unit) {
    val sazumi_ink by animateColorAsState(if (sazumi_on == true) sazumi_berry else sazumi_quiet, quick(), label = "tab")
    Column(
        sazumi_modifier.tap(
            sazumi_role = if (sazumi_on == null) Role.Button else Role.Tab,
            sazumi_state = if (sazumi_on == true) "Selected" else null, sazumi_action = sazumi_action,
        ).heightIn(min = 54.dp).padding(top = 8.dp, bottom = 4.dp),
        Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally,
    ) {
        Glyph(sazumi_icon, 23.dp, sazumi_color = sazumi_ink)
        Txt(sazumi_text, sazumi_size = 12, sazumi_weight = if (sazumi_on == true) 700 else 600, sazumi_color = sazumi_ink, sazumi_lines = 1)
    }
}

@Composable
private fun Filters(sazumi_picked: Int, sazumi_pick: (Int) -> Unit) = Row(
    Modifier.center().padding(6.dp, 10.dp, 6.dp, 2.dp), Arrangement.spacedBy(4.dp),
) {
    sazumi_filters.forEachIndexed { sazumi_index, sazumi_name ->
        val sazumi_on = sazumi_index == sazumi_picked
        val sazumi_ink by animateColorAsState(if (sazumi_on) sazumi_berry else sazumi_quiet, quick(), label = "ink")
        val sazumi_mark = animateFloatAsState(if (sazumi_on) 1f else 0f, calm(), label = "mark")
        Box(
            Modifier.tap(sazumi_role = Role.Tab, sazumi_state = if (sazumi_on) "Selected" else null) { if (!sazumi_on) sazumi_pick(sazumi_index) }
                .heightIn(min = 44.dp).padding(horizontal = 14.dp),
            Alignment.Center,
        ) {
            Txt(
                sazumi_name,
                Modifier.drawBehind {
                    val sazumi_wide = size.width * sazumi_mark.value
                    drawRect(sazumi_berry, Offset((size.width - sazumi_wide) / 2, size.height - 2.dp.toPx()), Size(sazumi_wide, 2.dp.toPx()))
                }.padding(vertical = 7.dp),
                sazumi_weight = if (sazumi_on) 700 else 600, sazumi_color = sazumi_ink, sazumi_lines = 1,
            )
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
    val sazumi_friends = remember(sazumi_stories, sazumi_people) { orderStories(sazumi_stories, sazumi_people, sazumi_me) }
    LazyRow(
        Modifier.center().padding(top = 16.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item("add") {
            StoryDot("Add", "Add story", { sazumi_nav.go("addstory") }) {
                Box(Modifier.size(58.dp).background(sazumi_blush, CircleShape), Alignment.Center) { Glyph(Icons.sazumi_plus, 23.dp, sazumi_color = sazumi_berry) }
            }
        }
        if (sazumi_stories.any { it.sazumi_owner == sazumi_me }) {
            item("mine") {
                StoryDot(if (sazumi_views == 1) "1 view" else "$sazumi_views views", "Your story", { sazumi_nav.go("mystory") }) {
                    Avatar(sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), 58.dp, 18)
                }
            }
        }
        itemsIndexed(sazumi_friends, { _, sazumi_person -> sazumi_person.sazumi_id }) { sazumi_index, sazumi_person ->
            val sazumi_new = sazumi_stories.any { it.sazumi_owner == sazumi_person.sazumi_id && !it.sazumi_seen }
            StoryDot(
                sazumi_person.sazumi_title.substringBefore(' '), "Story from ${sazumi_person.sazumi_title}",
                { sazumi_nav.go("story:${sazumi_person.sazumi_id}") },
                Modifier.zoom(rememberPop(Unit, sazumi_delay = sazumi_index.coerceAtMost(8) * 25)),
            ) {
                Ring(if (sazumi_new) sazumi_ring_new else sazumi_ring_off, 58.dp) {
                    Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 47.dp, 16)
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
    sazumi_modifier.width(58.dp).tap(sazumi_label, sazumi_action = sazumi_action),
    Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
) {
    sazumi_content()
    Txt(sazumi_text, sazumi_size = 13, sazumi_weight = 600, sazumi_align = TextAlign.Center, sazumi_lines = 1)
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
        sazumi_modifier.center().tap(sazumi_action = sazumi_action).heightIn(min = 72.dp).padding(20.dp, 6.dp),
        Arrangement.spacedBy(13.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp)) {
            Avatar(
                sazumi_chat.sazumi_id, sazumi_row.sazumi_title,
                if (sazumi_chat.sazumi_group) sazumi_chat.sazumi_photo.takeIf { sazumi_chat.sazumi_photo_local == 1 }.orEmpty()
                else sazumi_row.sazumi_person_photo.orEmpty(),
                50.dp, 16, sazumi_hidden = sazumi_request,
            )
            if (sazumi_online) OnlineDot(Modifier.align(Alignment.BottomEnd).semantics { contentDescription = "Online" })
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Txt(sazumi_row.sazumi_title, sazumi_size = 16, sazumi_weight = 700, sazumi_lines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (sazumi_own && !sazumi_typing && sazumi_type != "gone") StatusMark(sazumi_row.sazumi_last_status ?: 0, false)
                Txt(
                    sazumi_words,
                    sazumi_weight = if (sazumi_typing) 600 else if (sazumi_unread > 0) 700 else 500,
                    sazumi_color = if (sazumi_typing) sazumi_berry else if (sazumi_unread > 0) sazumi_plum else sazumi_quiet,
                    sazumi_lines = 1,
                )
            }
        }
        Column(Modifier.heightIn(min = 42.dp), Arrangement.spacedBy(5.dp), Alignment.End) {
            Txt(
                shortOf(maxOf(sazumi_row.sazumi_last_at ?: 0, sazumi_chat.sazumi_at.takeIf { sazumi_row.sazumi_last_at == null } ?: 0)),
                sazumi_size = 13, sazumi_color = sazumi_quiet, sazumi_lines = 1,
            )
            if (sazumi_unread > 0) {
                Box(
                    Modifier.zoom(rememberPop(sazumi_unread, true)).heightIn(min = 20.dp).widthIn(min = 20.dp)
                        .background(sazumi_berry, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp),
                    Alignment.Center,
                ) { Txt(if (sazumi_unread > 99) "99+" else "$sazumi_unread", sazumi_size = 12, sazumi_weight = 700, sazumi_color = Color.White, sazumi_lines = 1) }
            }
        }
    }
}

@Composable
fun StatusMark(sazumi_status: Int, sazumi_bubble: Boolean) {
    val sazumi_label = listOf("Waiting", "Sent", "Delivered", "Seen")[sazumi_status.coerceIn(0, 3)]
    val sazumi_ink by animateColorAsState(
        when (sazumi_status) {
            Status.sazumi_waiting, Status.sazumi_sent -> if (sazumi_bubble) sazumi_quiet else sazumi_faded
            Status.sazumi_seen -> if (sazumi_bubble) Color(0xFF005FC7) else Color(0xFF006BE0)
            else -> sazumi_plum
        },
        quick(), label = "status",
    )
    Glyph(
        when (sazumi_status) {
            Status.sazumi_waiting -> Icons.sazumi_clock
            Status.sazumi_sent -> Icons.sazumi_one
            else -> Icons.sazumi_two
        },
        if (sazumi_bubble) 16.dp else 17.dp,
        Modifier.zoom(rememberPop(sazumi_status, true)).semantics { contentDescription = sazumi_label },
        sazumi_ink,
    )
}
