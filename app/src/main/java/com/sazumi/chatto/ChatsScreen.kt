package com.sazumi.chatto

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val sazumi_filters = listOf("All", "Unread", "Groups", "Received", "Sent")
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
    val sazumi_stories by remember { sazumi_dao.watchStories(System.currentTimeMillis() - sazumi_day) }.collectAsStateWithLifecycle(emptyList())
    val sazumi_people by remember { sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    var sazumi_prompt by remember { mutableStateOf<Person?>(null) }
    val sazumi_incoming = remember(sazumi_people) { sazumi_people.filter { it.sazumi_state == Person.sazumi_asking && !it.sazumi_blocked } }
    val sazumi_outgoing = remember(sazumi_people) { sazumi_people.filter { it.sazumi_state == Person.sazumi_sent && !it.sazumi_blocked } }
    val sazumi_requests = remember(sazumi_filter, sazumi_incoming, sazumi_outgoing, sazumi_search) {
        when (sazumi_filter) {
            3 -> sazumi_incoming
            4 -> sazumi_outgoing
            else -> emptyList()
        }.filter { it.sazumi_title.contains(sazumi_search, true) || it.sazumi_username.contains(sazumi_search.removePrefix("@"), true) }
    }
    val sazumi_friends = remember(sazumi_stories, sazumi_people) { orderStories(sazumi_stories, sazumi_people, sazumi_me) }
    val sazumi_rings = remember(sazumi_stories, sazumi_friends) {
        sazumi_friends.associate { sazumi_person ->
            sazumi_person.sazumi_id to sazumi_stories.any { it.sazumi_owner == sazumi_person.sazumi_id && !it.sazumi_seen }
        }
    }
    val sazumi_scope = rememberCoroutineScope()
    var sazumi_held by remember { mutableStateOf<Held<ChatRow>?>(null) }
    var sazumi_doomed by remember { mutableStateOf<ChatRow?>(null) }
    val sazumi_shift = LocalVeil.current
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
        Column(Modifier.fillMaxSize()) {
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
                item("stories") { StoryRow(sazumi_nav, sazumi_profile, sazumi_stories, sazumi_friends) }
                item("filters") {
                    Filters(sazumi_filter, sazumi_incoming.size, sazumi_outgoing.size) {
                        sazumi_fresh = true
                        sazumi_filter = it
                    }
                }
                if (sazumi_filter >= 3) item("requests") {
                    Txt(if (sazumi_filter == 3) "Friend requests" else "Sent requests", Modifier.center().padding(20.dp, 12.dp), 14, 700, sazumi_quiet)
                }
                itemsIndexed(sazumi_requests, { _, sazumi_person -> "request:${sazumi_person.sazumi_id}" }) { _, sazumi_person ->
                    PersonLine(sazumi_person, Modifier.center().padding(horizontal = 20.dp).tap { sazumi_nav.go("person:${sazumi_person.sazumi_id}") }) {
                        if (sazumi_filter == 3) {
                            IconButton(Icons.sazumi_one, "Accept request", sazumi_color = sazumi_sure) { sazumi_engine.accept(sazumi_person.sazumi_id) }
                        }
                        IconButton(if (sazumi_filter == 3) Icons.sazumi_close else Icons.sazumi_cancel_request,
                            if (sazumi_filter == 3) "Review request" else "Cancel request", sazumi_color = sazumi_wine) {
                            sazumi_prompt = sazumi_person
                        }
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
                        sazumi_typing[sazumi_id]?.sazumi_words,
                        sazumi_rings[sazumi_id],
                        Modifier.animateItem(fadeInSpec = null, placementSpec = calm(), fadeOutSpec = quick()).graphicsLayer {
                            alpha = if (sazumi_held?.sazumi_item?.sazumi_chat?.sazumi_id == sazumi_id) 0f else sazumi_enter.value
                            translationY = 16.dp.toPx() * (1f - sazumi_enter.value)
                        },
                        { sazumi_place ->
                            val sazumi_home = sazumi_frame[0]
                            if (sazumi_held == null && sazumi_home?.isAttached == true && sazumi_place.isAttached) {
                                sazumi_held = Held(sazumi_row, sazumi_home.localPositionOf(sazumi_place, Offset.Zero).round(), sazumi_place.size.width)
                            }
                        },
                    ) { sazumi_nav.go("room:$sazumi_id") }
                }
                if (sazumi_chats != null && sazumi_list.isEmpty() && sazumi_requests.isEmpty()) {
                    item("empty") {
                        Txt(
                            when {
                                sazumi_search.isNotEmpty() -> "No results."
                                sazumi_filter == 3 -> "No new friend requests."
                                sazumi_filter == 4 -> "No pending requests."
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
        sazumi_prompt?.let { FriendPrompt(it) { sazumi_prompt = null } }
        sazumi_held?.let { sazumi_holding ->
            val sazumi_row = sazumi_holding.sazumi_item
            val sazumi_id = sazumi_row.sazumi_chat.sazumi_id
            val sazumi_pinned = sazumi_row.sazumi_chat.sazumi_pinned
            FocusMenu(
                sazumi_holding, false, sazumi_shift, null, null,
                buildList {
                    add(Choice(Icons.sazumi_pin, if (sazumi_pinned) "Unpin" else "Pin to top") {
                        release { sazumi_engine.pin(sazumi_id, !sazumi_pinned) }
                    })
                    if (sazumi_row.sazumi_unread > 0 && sazumi_row.sazumi_chat.sazumi_state != Chat.sazumi_request) {
                        add(Choice(Icons.sazumi_two, "Mark as read") { release { sazumi_engine.seen(sazumi_id) } })
                    }
                    add(Choice(Icons.sazumi_trash, "Delete chat", true) { release { sazumi_doomed = sazumi_row } })
                },
                { release() },
                sazumi_frosted = false,
            ) {
                ChatLine(
                    sazumi_row, sazumi_me, sazumi_id in sazumi_online, null, sazumi_rings[sazumi_id],
                    Modifier.drawBehind {
                        val sazumi_inset = 8.dp.toPx()
                        drawRoundRect(Color.White, Offset(sazumi_inset, 0f), Size(size.width - 2 * sazumi_inset, size.height), CornerRadius(18.dp.toPx()))
                    },
                ) { release() }
            }
        }
        sazumi_doomed?.let { sazumi_row ->
            val sazumi_leaving = sazumi_row.sazumi_chat.sazumi_group && sazumi_row.sazumi_chat.sazumi_state != Chat.sazumi_left
            Ask(
                "Delete this chat?",
                if (sazumi_leaving) "You leave ${sazumi_row.sazumi_title} and all its messages are deleted from this phone. They can’t be brought back."
                else "All messages with ${sazumi_row.sazumi_title} are deleted from this phone. They can’t be brought back.",
                "Delete chat", sazumi_close = { sazumi_doomed = null },
            ) { sazumi_engine.deleteChat(sazumi_row.sazumi_chat.sazumi_id) }
        }
    }
}

@Composable
fun BottomBar(sazumi_nav: Nav, sazumi_tab: String) = Column(Modifier.fillMaxWidth().background(Color.White)) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(sazumi_line))
    Row(Modifier.navigationBarsPadding().sides().center(440.dp).padding(horizontal = 20.dp)) {
        Tab(Icons.sazumi_chats, "Chats", sazumi_tab == "chats", Modifier.weight(1f)) { sazumi_nav.home() }
        Tab(Icons.sazumi_story, "Story", sazumi_tab == "stories", Modifier.weight(1f)) { sazumi_nav.go("stories") }
        Tab(Icons.sazumi_phone, "Calls", sazumi_tab == "calls", Modifier.weight(1f)) { sazumi_nav.go("calls") }
    }
}

@Composable
private fun Tab(sazumi_icon: ImageVector, sazumi_text: String, sazumi_on: Boolean?, sazumi_modifier: Modifier, sazumi_action: () -> Unit) {
    val sazumi_ink by animateColorAsState(if (sazumi_on == true) sazumi_plum else sazumi_quiet, quick(), label = "tab")
    val sazumi_fill by animateColorAsState(if (sazumi_on == true) sazumi_mine else Color.White, quick(), label = "pill")
    Column(
        sazumi_modifier.tap(
            sazumi_role = if (sazumi_on == null) Role.Button else Role.Tab,
            sazumi_state = if (sazumi_on == true) "Selected" else null, sazumi_action = sazumi_action,
        ).padding(top = 8.dp, bottom = 9.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = 92.dp).fillMaxWidth(.88f).height(42.dp).background(sazumi_fill, RoundedCornerShape(50)), Alignment.Center) {
            Glyph(sazumi_icon, 24.dp, sazumi_color = sazumi_ink)
        }
        Txt(sazumi_text, sazumi_size = 12, sazumi_weight = if (sazumi_on == true) 700 else 600, sazumi_color = sazumi_ink, sazumi_lines = 1)
    }
}

@Composable
private fun Filters(sazumi_picked: Int, sazumi_received: Int, sazumi_sent: Int, sazumi_pick: (Int) -> Unit) = LazyRow(
    Modifier.center(),
    contentPadding = PaddingValues(20.dp, 10.dp, 20.dp, 2.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    itemsIndexed(sazumi_filters) { sazumi_index, sazumi_name ->
        val sazumi_count = when (sazumi_index) { 3 -> sazumi_received; 4 -> sazumi_sent; else -> 0 }
        val sazumi_on = sazumi_index == sazumi_picked
        val sazumi_fill by animateColorAsState(if (sazumi_on) sazumi_mine else sazumi_field, quick(), label = "chip")
        Box(
            Modifier.tap(sazumi_role = Role.Tab, sazumi_state = if (sazumi_on) "Selected" else null) { if (!sazumi_on) sazumi_pick(sazumi_index) }
                .heightIn(min = 44.dp),
            Alignment.Center,
        ) {
            Txt(
                if (sazumi_count > 0) "$sazumi_name $sazumi_count" else sazumi_name,
                Modifier.background(sazumi_fill, RoundedCornerShape(18.dp)).padding(12.dp, 7.dp),
                sazumi_weight = 600, sazumi_color = if (sazumi_on) sazumi_plum else sazumi_quiet, sazumi_lines = 1,
            )
        }
    }
}

@Composable
fun StoriesScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    val sazumi_stories by remember { sazumi_dao.watchStories(System.currentTimeMillis() - sazumi_day) }.collectAsStateWithLifecycle(emptyList())
    val sazumi_people by remember { sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_by_owner = remember(sazumi_stories) { sazumi_stories.groupBy { it.sazumi_owner } }
    val sazumi_mine = sazumi_by_owner[sazumi_me]?.lastOrNull()
    val sazumi_sections = remember(sazumi_stories, sazumi_people) {
        orderStories(sazumi_stories, sazumi_people, sazumi_me).partition { sazumi_person ->
            sazumi_by_owner[sazumi_person.sazumi_id].orEmpty().any { !it.sazumi_seen }
        }
    }
    Column(Modifier.fillMaxSize().background(sazumi_paper)) {
        Row(
            Modifier.fillMaxWidth().background(sazumi_top).statusBarsPadding().sides().center().padding(20.dp, 6.dp, 12.dp, 16.dp).heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("Story", Modifier.weight(1f), 26, 800, sazumi_spacing = -.03f)
            IconButton(Icons.sazumi_plus, "New story") { sazumi_nav.go("addstory") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().sides()) {
            item("mine") {
                Row(
                    Modifier.center().tap { sazumi_nav.go(if (sazumi_mine == null) "addstory" else "mystory") }.padding(20.dp, 16.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    Box {
                        StoryRing(if (sazumi_mine == null) null else true, 56.dp) { sazumi_size ->
                            Avatar(sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), sazumi_size, 17)
                        }
                        Box(Modifier.align(Alignment.BottomEnd).size(23.dp).background(sazumi_paper, CircleShape).padding(2.dp)
                            .background(sazumi_berry, CircleShape).tap("Add story") { sazumi_nav.go("addstory") }, Alignment.Center) {
                            Glyph(Icons.sazumi_plus, 14.dp, sazumi_color = Color.White)
                        }
                    }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                        Txt("My story", sazumi_size = 17, sazumi_weight = 700)
                        Txt(if (sazumi_mine == null) "Tap to add a story" else shortOf(sazumi_mine.sazumi_at), sazumi_size = 14, sazumi_color = sazumi_quiet)
                    }
                    if (sazumi_mine != null) Glyph(Icons.sazumi_next, 18.dp, sazumi_color = sazumi_quiet)
                }
            }
            listOf(sazumi_sections.first, sazumi_sections.second).forEachIndexed { sazumi_index, sazumi_section ->
                if (sazumi_section.isNotEmpty()) item("section:$sazumi_index") {
                    Txt(if (sazumi_index == 0) "Recent updates" else "Viewed updates", Modifier.center().padding(20.dp, 10.dp), 14, 700, sazumi_quiet)
                }
                itemsIndexed(sazumi_section, { _, sazumi_person -> sazumi_person.sazumi_id }) { _, sazumi_person ->
                    Row(
                        Modifier.center().tap { sazumi_nav.go("story:${sazumi_person.sazumi_id}") }.padding(20.dp, 9.dp),
                        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                    ) {
                        StoryRing(sazumi_index == 0, 56.dp) { sazumi_size ->
                            Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, sazumi_size, 16)
                        }
                        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                            Named(sazumi_person.sazumi_title, sazumi_person.sazumi_official)
                            sazumi_by_owner[sazumi_person.sazumi_id]?.lastOrNull()?.let {
                                Txt(shortOf(it.sazumi_at), sazumi_size = 14, sazumi_color = sazumi_quiet)
                            }
                        }
                    }
                }
            }
            if (sazumi_sections.first.isEmpty() && sazumi_sections.second.isEmpty()) item("empty") {
                Txt("No stories from friends yet.", Modifier.center().padding(24.dp, 36.dp), 15, sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center)
            }
        }
        BottomBar(sazumi_nav, "stories")
    }
}

@Composable
private fun StoryRow(sazumi_nav: Nav, sazumi_profile: ProfileRow?, sazumi_stories: List<Story>, sazumi_friends: List<Person>) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_after = remember { System.currentTimeMillis() - sazumi_day }
    val sazumi_views by remember { sazumi_dao.watchViewTotal(sazumi_after) }.collectAsStateWithLifecycle(0)
    LazyRow(
        Modifier.center().padding(top = 16.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
    sazumi_modifier.width(66.dp).tap(sazumi_label, sazumi_action = sazumi_action),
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
    sazumi_typing: String?,
    sazumi_ring: Boolean?,
    sazumi_modifier: Modifier,
    sazumi_hold: ((LayoutCoordinates) -> Unit)? = null,
    sazumi_action: () -> Unit,
) {
    val sazumi_place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val sazumi_chat = sazumi_row.sazumi_chat
    val sazumi_request = sazumi_chat.sazumi_state == Chat.sazumi_request
    val sazumi_type = sazumi_row.sazumi_last_type
    val sazumi_own = sazumi_type != null && sazumi_type != "notice" && sazumi_type != "call" && sazumi_row.sazumi_last_sender == sazumi_me
    val sazumi_words = when {
        sazumi_typing != null -> sazumi_typing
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
        sazumi_modifier.center().onGloballyPositioned { sazumi_place[0] = it }.tap(
            sazumi_hold = if (sazumi_hold == null) null else ({ sazumi_place[0]?.let(sazumi_hold) }),
            sazumi_action = sazumi_action,
        ).heightIn(min = 72.dp).padding(20.dp, 6.dp),
        Arrangement.spacedBy(13.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp)) {
            StoryRing(sazumi_ring, 50.dp) { sazumi_size ->
                Avatar(
                    sazumi_chat.sazumi_id, sazumi_row.sazumi_title,
                    if (sazumi_chat.sazumi_group) sazumi_chat.sazumi_photo.takeIf { sazumi_chat.sazumi_photo_local == 1 }.orEmpty()
                    else sazumi_row.sazumi_person_photo.orEmpty(),
                    sazumi_size, 16, sazumi_hidden = sazumi_request,
                )
            }
            if (sazumi_online) OnlineDot(Modifier.align(Alignment.BottomEnd).semantics { contentDescription = "Online" })
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Named(sazumi_row.sazumi_title, sazumi_row.sazumi_person_official == true)
                }
                Txt(
                    shortOf(maxOf(sazumi_row.sazumi_last_at ?: 0, sazumi_chat.sazumi_at.takeIf { sazumi_row.sazumi_last_at == null } ?: 0)),
                    sazumi_size = 13, sazumi_weight = if (sazumi_unread > 0) 700 else 500,
                    sazumi_color = if (sazumi_unread > 0) sazumi_wine else sazumi_quiet, sazumi_lines = 1,
                )
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                if (sazumi_own && sazumi_typing == null && sazumi_type != "gone") StatusMark(sazumi_row.sazumi_last_status ?: 0, false)
                Txt(
                    sazumi_words, Modifier.weight(1f),
                    sazumi_weight = if (sazumi_typing != null) 600 else if (sazumi_unread > 0) 700 else 500,
                    sazumi_color = if (sazumi_typing != null) sazumi_berry else if (sazumi_unread > 0) sazumi_plum else sazumi_quiet,
                    sazumi_lines = 1,
                )
                if (sazumi_chat.sazumi_pinned) Glyph(Icons.sazumi_pin, 17.dp, Modifier.semantics { contentDescription = "Pinned" }, sazumi_quiet)
                if (sazumi_unread > 0) {
                    Box(
                        Modifier.zoom(rememberPop(sazumi_unread, true)).heightIn(min = 20.dp).widthIn(min = 20.dp)
                            .background(sazumi_berry, RoundedCornerShape(50)).padding(6.dp, 1.dp),
                        Alignment.Center,
                    ) { Txt(if (sazumi_unread > 99) "99+" else "$sazumi_unread", sazumi_size = 12, sazumi_weight = 700, sazumi_color = Color.White, sazumi_lines = 1) }
                }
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
