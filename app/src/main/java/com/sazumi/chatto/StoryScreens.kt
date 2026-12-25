package com.sazumi.chatto

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Paint(val sazumi_name: String, val sazumi_fill: Color, val sazumi_ink: Color)

private val sazumi_paints = listOf(
    Paint("Honey", Color(0xFFFBD9A5), sazumi_plum),
    Paint("Coral", Color(0xFFFBC9B8), sazumi_plum),
    Paint("Plum", Color(0xFF8E3B5E), Color.White),
    Paint("Sky", Color(0xFFBFE0F7), sazumi_plum),
    Paint("Night", Color(0xFF2B2740), Color.White),
)

private val sazumi_audiences = listOf("All friends", "Close friends", "Only me")

private fun inkOf(sazumi_story: Story) =
    if (sazumi_story.sazumi_kind == "photo") Color.White else sazumi_paints[sazumi_story.sazumi_color.coerceIn(0, 4)].sazumi_ink

@Composable
fun LightBars(sazumi_light: Boolean) {
    val sazumi_window = LocalActivity.current?.window ?: return
    DisposableEffect(sazumi_light) {
        val sazumi_bars = WindowCompat.getInsetsController(sazumi_window, sazumi_window.decorView)
        sazumi_bars.isAppearanceLightStatusBars = !sazumi_light
        onDispose { sazumi_bars.isAppearanceLightStatusBars = true }
    }
}

@Composable
private fun StoryPicture(sazumi_story: Story, sazumi_caption: Modifier, sazumi_text_space: Modifier) {
    val sazumi_paint = sazumi_paints[sazumi_story.sazumi_color.coerceIn(0, 4)]
    val sazumi_info = remember(sazumi_story.sazumi_file) { decodeInfo(sazumi_story.sazumi_file) }
    val sazumi_photo = sazumi_story.sazumi_kind == "photo"
    Box(Modifier.fillMaxSize().background(if (sazumi_photo) Color.Black else sazumi_paint.sazumi_fill)) {
        if (sazumi_story.sazumi_local != 1) {
            Txt(
                if (sazumi_story.sazumi_local == 2) "This story is no longer available" else "Loading…",
                Modifier.align(Alignment.Center).padding(34.dp), 17, 700, inkOf(sazumi_story), sazumi_align = TextAlign.Center,
            )
        } else if (sazumi_photo) {
            AsyncImage(sazumi_info, "Photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Box(Modifier.fillMaxSize().background(Color(0x40000000)))
            Box(sazumi_caption.fillMaxSize()) {
                Txt(
                    sazumi_story.sazumi_text, Modifier.align(Alignment.BottomCenter).widthIn(max = 600.dp).padding(horizontal = 32.dp),
                    20, 700, Color.White, sazumi_align = TextAlign.Center,
                )
            }
        } else {
            BoxWithConstraints(sazumi_text_space.fillMaxSize(), Alignment.Center) {
                Txt(
                    sazumi_story.sazumi_text, Modifier.widthIn(max = 600.dp).padding(horizontal = 24.dp),
                    when {
                        maxHeight < 300.dp || sazumi_story.sazumi_text.length > 60 -> 22
                        maxWidth < 340.dp || sazumi_story.sazumi_text.length > 30 -> 26
                        else -> 32
                    }, 700, sazumi_paint.sazumi_ink, 1.25f, -.01f, TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Preload(sazumi_story: Story?) {
    val sazumi_context = LocalContext.current
    LaunchedEffect(sazumi_story?.sazumi_id, sazumi_story?.sazumi_local) {
        if (sazumi_story?.sazumi_kind != "photo" || sazumi_story.sazumi_local != 1) return@LaunchedEffect
        val sazumi_info = decodeInfo(sazumi_story.sazumi_file) ?: return@LaunchedEffect
        SingletonImageLoader.get(sazumi_context).enqueue(ImageRequest.Builder(sazumi_context).data(sazumi_info).build())
    }
}

@Composable
private fun Segments(sazumi_count: Int, sazumi_at: Int, sazumi_ink: Color, sazumi_progress: () -> Float) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(5.dp)) {
        repeat(sazumi_count) { sazumi_index ->
            Box(Modifier.weight(1f).height(3.dp).drawBehind {
                val sazumi_corner = CornerRadius(2.dp.toPx())
                val sazumi_part = if (sazumi_index < sazumi_at) 1f else if (sazumi_index > sazumi_at) 0f else sazumi_progress().coerceIn(0f, 1f)
                drawRoundRect(sazumi_ink.copy(alpha = .3f), cornerRadius = sazumi_corner)
                drawRoundRect(sazumi_ink, size = Size(size.width * sazumi_part, size.height), cornerRadius = sazumi_corner)
            })
        }
    }

@Composable
private fun StoryHead(
    sazumi_name: String,
    sazumi_at: Long,
    sazumi_ink: Color,
    sazumi_face: @Composable () -> Unit,
    sazumi_buttons: @Composable RowScope.() -> Unit,
) = Row(
    Modifier.fillMaxWidth().padding(16.dp, 12.dp, 6.dp, 0.dp),
    Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
) {
    sazumi_face()
    Column(Modifier.weight(1f)) {
        Txt(sazumi_name, sazumi_size = 16, sazumi_weight = 700, sazumi_color = sazumi_ink, sazumi_lines = 1)
        Txt(agoOf(sazumi_at), sazumi_size = 14, sazumi_color = sazumi_ink, sazumi_lines = 1)
    }
    Row(content = sazumi_buttons)
}

@Composable
private fun BoxScope.TapZones(sazumi_hold: (Boolean) -> Unit, sazumi_previous: () -> Unit, sazumi_next: () -> Unit) =
    Row(Modifier.matchParentSize()) {
        TapZone("Previous story", Modifier.weight(1f), sazumi_hold, sazumi_previous)
        TapZone("Next story", Modifier.weight(2f), sazumi_hold, sazumi_next)
    }

@Composable
private fun TapZone(sazumi_label: String, sazumi_modifier: Modifier, sazumi_hold: (Boolean) -> Unit, sazumi_action: () -> Unit) {
    val sazumi_held by rememberUpdatedState(sazumi_hold)
    val sazumi_tapped by rememberUpdatedState(sazumi_action)
    Box(
        sazumi_modifier.fillMaxHeight().semantics {
            contentDescription = sazumi_label
            onClick {
                sazumi_tapped()
                true
            }
        }.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    sazumi_held(true)
                    try {
                        tryAwaitRelease()
                    } finally {
                        sazumi_held(false)
                    }
                },
                onLongPress = {},
                onTap = { sazumi_tapped() },
            )
        },
    )
}

@Composable
private fun Modifier.storyControls(sazumi_held: Boolean): Modifier {
    val sazumi_opacity = animateFloatAsState(
        if (sazumi_held) 0f else 1f,
        tween(170, delayMillis = if (sazumi_held) 160 else 0, easing = sazumi_smooth),
        label = "Story controls",
    )
    return graphicsLayer { alpha = sazumi_opacity.value }
}

@Composable
private fun PlayStory(sazumi_story: Story?, sazumi_paused: Boolean, sazumi_change: (Float) -> Unit, sazumi_next: () -> Unit) {
    val sazumi_life by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val sazumi_stop = sazumi_paused || sazumi_story == null || sazumi_story.sazumi_local == 0 || !sazumi_life.isAtLeast(Lifecycle.State.RESUMED)
    val sazumi_spent = remember(sazumi_story?.sazumi_id) { mutableFloatStateOf(0f) }
    val sazumi_finished by rememberUpdatedState(sazumi_next)
    LaunchedEffect(sazumi_story?.sazumi_id) { sazumi_change(0f) }
    LaunchedEffect(sazumi_story?.sazumi_id, sazumi_stop) {
        if (sazumi_stop) return@LaunchedEffect
        var sazumi_last = withFrameMillis { it }
        while (sazumi_spent.floatValue < 6000f) {
            val sazumi_now = withFrameMillis { it }
            sazumi_spent.floatValue += sazumi_now - sazumi_last
            sazumi_last = sazumi_now
            sazumi_change(sazumi_spent.floatValue / 6000f)
        }
        sazumi_spent.floatValue = 0f
        sazumi_finished()
    }
}

@Composable
fun StoryScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_after = remember { System.currentTimeMillis() - sazumi_day }
    val sazumi_stories by remember { sazumi_dao.watchStories(sazumi_after) }.collectAsStateWithLifecycle(null)
    val sazumi_people by remember { sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(null)
    val sazumi_all = sazumi_stories ?: return
    val sazumi_known = sazumi_people ?: return
    val sazumi_order = remember { orderStories(sazumi_all, sazumi_known, sazumi_engine.sazumi_me).map { it.sazumi_id } }
    if (sazumi_order.isEmpty()) {
        LaunchedEffect(Unit) { sazumi_nav.back() }
        return
    }
    val sazumi_pager = rememberPagerState(sazumi_order.indexOf(sazumi_id).coerceAtLeast(0)) { sazumi_order.size }
    val sazumi_scope = rememberCoroutineScope()
    HorizontalPager(sazumi_pager, Modifier.fillMaxSize().background(Color.Black), beyondViewportPageCount = 1) { sazumi_page ->
        val sazumi_owner = sazumi_order[sazumi_page]
        FriendStory(
            sazumi_known.firstOrNull { it.sazumi_id == sazumi_owner } ?: Person(sazumi_owner),
            sazumi_all.filter { it.sazumi_owner == sazumi_owner },
            sazumi_pager.settledPage == sazumi_page && !sazumi_pager.isScrollInProgress,
            { sazumi_nav.back() },
            { if (sazumi_page > 0) sazumi_scope.launch { sazumi_pager.animateScrollToPage(sazumi_page - 1) } },
        ) {
            if (sazumi_page < sazumi_order.lastIndex) sazumi_scope.launch { sazumi_pager.animateScrollToPage(sazumi_page + 1) }
            else sazumi_nav.back()
        }
    }
}

@Composable
private fun FriendStory(
    sazumi_person: Person,
    sazumi_stories: List<Story>,
    sazumi_active: Boolean,
    sazumi_close: () -> Unit,
    sazumi_before: () -> Unit,
    sazumi_after: () -> Unit,
) {
    val sazumi_engine = LocalEngine.current
    val sazumi_focus = LocalFocusManager.current
    var sazumi_at by rememberSaveable { mutableIntStateOf(sazumi_stories.indexOfFirst { !it.sazumi_seen }.coerceAtLeast(0)) }
    var sazumi_paused by rememberSaveable { mutableStateOf(false) }
    var sazumi_held by remember { mutableStateOf(false) }
    var sazumi_writing by remember { mutableStateOf(false) }
    var sazumi_reply by rememberSaveable { mutableStateOf("") }
    var sazumi_sent by remember { mutableStateOf(false) }
    var sazumi_loved by remember { mutableIntStateOf(0) }
    if (sazumi_stories.isEmpty()) {
        LaunchedEffect(sazumi_active) { if (sazumi_active) sazumi_after() }
        return
    }
    val sazumi_index = sazumi_at.coerceIn(0, sazumi_stories.lastIndex)
    val sazumi_story = sazumi_stories[sazumi_index]
    val sazumi_ink = inkOf(sazumi_story)
    val sazumi_progress = remember(sazumi_story.sazumi_id) { mutableFloatStateOf(0f) }
    Preload(sazumi_stories.getOrNull(sazumi_index + 1))

    fun next() {
        sazumi_sent = false
        if (sazumi_index < sazumi_stories.lastIndex) sazumi_at = sazumi_index + 1 else sazumi_after()
    }

    fun previous() {
        sazumi_sent = false
        if (sazumi_index > 0) sazumi_at = sazumi_index - 1 else sazumi_before()
    }

    if (sazumi_active) LightBars(sazumi_ink == Color.White)
    PlayStory(sazumi_story, !sazumi_active || sazumi_paused || sazumi_held || sazumi_writing, { sazumi_progress.floatValue = it }) { next() }
    LaunchedEffect(sazumi_story.sazumi_id, sazumi_active, sazumi_story.sazumi_local) {
        if (sazumi_active && sazumi_story.sazumi_local == 1) sazumi_engine.viewStory(sazumi_story)
    }
    val sazumi_send = {
        if (sazumi_reply.isNotBlank()) {
            sazumi_engine.replyStory(sazumi_story, sazumi_reply.trim())
            sazumi_reply = ""
            sazumi_sent = true
            sazumi_focus.clearFocus()
        }
    }
    Box(Modifier.fillMaxSize()) {
        StoryPicture(sazumi_story, Modifier.navigationBarsPadding().padding(bottom = 112.dp), Modifier.padding(bottom = 90.dp))
        TapZones({ sazumi_held = it }, { previous() }) { next() }
        Column(Modifier.storyControls(sazumi_held).statusBarsPadding().sides().center().padding(top = 8.dp)) {
            Segments(sazumi_stories.size, sazumi_index, sazumi_ink) { sazumi_progress.floatValue }
            StoryHead(sazumi_person.sazumi_title, sazumi_story.sazumi_at, sazumi_ink, {
                Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 42.dp, 14, sazumi_color = Color.White)
            }) {
                IconButton(
                    if (sazumi_paused) Icons.sazumi_play else Icons.sazumi_pause, if (sazumi_paused) "Play story" else "Pause story", sazumi_color = sazumi_ink,
                ) { sazumi_paused = !sazumi_paused }
                IconButton(Icons.sazumi_close, "Close story", sazumi_color = sazumi_ink, sazumi_action = sazumi_close)
            }
        }
        FlyingHeart(sazumi_loved, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 80.dp))
        Row(
            Modifier.align(Alignment.BottomCenter).storyControls(sazumi_held).imePadding().navigationBarsPadding().sides().center().padding(14.dp, 0.dp, 14.dp, 14.dp),
            Arrangement.spacedBy(8.dp), Alignment.Bottom,
        ) {
            Field(
                sazumi_reply, if (sazumi_sent) "Reply sent" else "Reply to ${sazumi_person.sazumi_title}",
                Modifier.weight(1f).onFocusChanged { sazumi_writing = it.isFocused }, "Reply to ${sazumi_person.sazumi_title}",
                15, 26.dp, 52.dp, Color.White,
                sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                sazumi_actions = KeyboardActions { sazumi_send() },
            ) {
                sazumi_reply = it
                sazumi_sent = false
            }
            if (sazumi_reply.isNotBlank()) {
                Box(Modifier.size(52.dp).tap("Send reply", sazumi_action = sazumi_send).background(sazumi_berry, CircleShape), Alignment.Center) {
                    Glyph(Icons.sazumi_send, 24.dp, sazumi_color = Color.White)
                }
            } else {
                Box(
                    Modifier.size(52.dp).tap("Love this story",sazumi_state = if (sazumi_story.sazumi_loved) "Loved" else "Not loved") {
                        if (!sazumi_story.sazumi_loved) sazumi_loved++
                        sazumi_engine.loveStory(sazumi_story, !sazumi_story.sazumi_loved)
                    }.background(Color.White, CircleShape),
                    Alignment.Center,
                ) {
                    Glyph(
                        if (sazumi_story.sazumi_loved) Icons.sazumi_heart_full else Icons.sazumi_heart, 24.dp,
                        Modifier.zoom(rememberPop(sazumi_story.sazumi_loved, true)), if (sazumi_story.sazumi_loved) sazumi_heart else sazumi_plum,
                    )
                }
            }
        }
    }
}

@Composable
private fun FlyingHeart(sazumi_count: Int, sazumi_modifier: Modifier) {
    val sazumi_fly = remember { Animatable(1f) }
    LaunchedEffect(sazumi_count) {
        if (sazumi_count > 0) {
            sazumi_fly.snapTo(0f)
            sazumi_fly.animateTo(1f, tween(960, easing = LinearEasing))
        }
    }
    Glyph(Icons.sazumi_heart_full, 56.dp, sazumi_modifier.graphicsLayer {
        val sazumi_at = sazumi_fly.value
        alpha = if (sazumi_at < .2f) sazumi_at / .2f else (1f - sazumi_at) / .8f
        translationY = -220.dp.toPx() * sazumi_smooth.transform(sazumi_at)
        scaleX = .6f + .4f * sazumi_smooth.transform(sazumi_at)
        scaleY = scaleX
    }, sazumi_heart)
}

@Composable
fun MyStoryScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_me = sazumi_engine.sazumi_me
    var sazumi_cutoff by remember { mutableStateOf(System.currentTimeMillis() - sazumi_day) }
    val sazumi_all by remember(sazumi_me, sazumi_cutoff) {
        sazumi_engine.sazumi_dao.watchMyStories(sazumi_me, sazumi_cutoff)
    }.collectAsStateWithLifecycle(null)
    val sazumi_rows = sazumi_all ?: return
    if (sazumi_rows.isEmpty()) {
        LaunchedEffect(Unit) { sazumi_nav.back() }
        return
    }
    val sazumi_expiry = sazumi_rows.first().sazumi_story.sazumi_at + sazumi_day
    LaunchedEffect(sazumi_expiry) {
        kotlinx.coroutines.delay((sazumi_expiry - System.currentTimeMillis()).coerceAtLeast(0L))
        sazumi_cutoff = System.currentTimeMillis() - sazumi_day
    }
    var sazumi_current by remember { mutableStateOf(sazumi_rows.singleOrNull()?.sazumi_story?.sazumi_id) }
    val sazumi_state = androidx.compose.foundation.lazy.rememberLazyListState()
    val sazumi_index = sazumi_rows.indexOfFirst { it.sazumi_story.sazumi_id == sazumi_current }
    if (sazumi_index < 0) {
        MyStoryList(sazumi_nav, sazumi_rows, sazumi_state) { sazumi_current = it }
        return
    }
    fun close() {
        if (sazumi_rows.size > 1) sazumi_current = null else sazumi_nav.back()
    }
    androidx.activity.compose.BackHandler { close() }
    MyStoryViewer(sazumi_nav, sazumi_rows, sazumi_index, { sazumi_current = sazumi_rows[it].sazumi_story.sazumi_id }, { close() })
}

@Composable
private fun MyStoryList(
    sazumi_nav: Nav,
    sazumi_rows: List<StorySummary>,
    sazumi_state: androidx.compose.foundation.lazy.LazyListState,
    sazumi_open: (String) -> Unit,
) {
    val sazumi_engine = LocalEngine.current
    var sazumi_selection by remember { mutableStateOf(emptySet<String>()) }
    var sazumi_confirm by remember { mutableStateOf(false) }
    val sazumi_ids = remember(sazumi_rows) { sazumi_rows.mapTo(HashSet()) { it.sazumi_story.sazumi_id } }
    val sazumi_selected = remember(sazumi_ids, sazumi_selection) { sazumi_selection.intersect(sazumi_ids) }
    val sazumi_selecting = sazumi_selected.isNotEmpty()
    LaunchedEffect(sazumi_selecting) { if (!sazumi_selecting) sazumi_confirm = false }
    androidx.activity.compose.BackHandler(sazumi_selecting) { sazumi_selection = emptySet() }
    Box(Modifier.fillMaxSize().background(sazumi_paper)) {
        Column(Modifier.fillMaxSize()) {
            androidx.compose.animation.AnimatedContent(
                targetState = sazumi_selected.size, contentKey = { it > 0 }, label = "Story selection",
            ) { sazumi_count ->
                if (sazumi_count > 0) {
                    Header("$sazumi_count selected", { sazumi_selection = emptySet() }) {
                        IconButton(Icons.sazumi_trash, "Delete selected stories", sazumi_color = sazumi_wine) { sazumi_confirm = true }
                    }
                } else {
                    Header("My story", { sazumi_nav.back() }) {
                        IconButton(Icons.sazumi_plus, "Add story") { sazumi_nav.go("addstory") }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().sides().navigationBarsPadding(), state = sazumi_state) {
                items(sazumi_rows.asReversed(), key = { it.sazumi_story.sazumi_id }) { sazumi_row ->
                    val sazumi_story = sazumi_row.sazumi_story
                    val sazumi_id = sazumi_story.sazumi_id
                    val sazumi_on = sazumi_id in sazumi_selected
                    val sazumi_count = sazumi_row.sazumi_recipients
                    val sazumi_audience = when {
                        sazumi_count == 0 -> "Only me"
                        sazumi_row.sazumi_audience == "0" -> "All friends · $sazumi_count"
                        sazumi_row.sazumi_audience == "1" -> "Close friends · $sazumi_count"
                        sazumi_count == 1 -> "Shared with 1 person"
                        else -> "Shared with $sazumi_count people"
                    }
                    fun toggle() {
                        sazumi_selection = if (sazumi_on) sazumi_selected - sazumi_id else sazumi_selected + sazumi_id
                    }
                    val sazumi_highlight = animateFloatAsState(if (sazumi_on) 1f else 0f, quick(), label = "Story highlight")
                    Row(
                        Modifier.animateItem().center().drawBehind {
                            drawRect(sazumi_mine, alpha = sazumi_highlight.value)
                        }
                            .tap(sazumi_state = if (sazumi_on) "Selected" else null, sazumi_hold = { toggle() }) {
                                if (sazumi_selecting) toggle() else sazumi_open(sazumi_id)
                            }.padding(16.dp, 12.dp),
                        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                    ) {
                        StoryThumbnail(sazumi_story, sazumi_on)
                        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Txt(if (sazumi_row.sazumi_views == 1) "1 view" else "${sazumi_row.sazumi_views} views",
                                    Modifier.weight(1f, false), 16, 700)
                                if (sazumi_row.sazumi_reactions > 0) Emoji("❤️", 16.dp)
                            }
                            Txt("${dayOf(sazumi_story.sazumi_at)}, ${hourOf(sazumi_story.sazumi_at)}", sazumi_size = 13, sazumi_color = sazumi_quiet)
                            Txt(sazumi_audience, sazumi_size = 13, sazumi_weight = 600, sazumi_color = sazumi_soft)
                        }
                    }
                }
            }
        }
        if (sazumi_confirm && sazumi_selecting) {
            Ask(
                if (sazumi_selected.size == 1) "Delete this story?" else "Delete ${sazumi_selected.size} stories?",
                "Deleted stories disappear for everyone.", "Delete", { sazumi_confirm = false },
            ) {
                sazumi_engine.deleteStories(sazumi_selected)
                sazumi_selection = emptySet()
            }
        }
    }
}

@Composable
private fun StoryThumbnail(sazumi_story: Story, sazumi_selected: Boolean) {
    val sazumi_paint = sazumi_paints[sazumi_story.sazumi_color.coerceIn(0, sazumi_paints.lastIndex)]
    val sazumi_progress = animateFloatAsState(if (sazumi_selected) 1f else 0f, quick(), label = "Story check")
    Box(Modifier.size(58.dp)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1f - .08f * sazumi_progress.value
            scaleY = scaleX
        }.clip(CircleShape).background(sazumi_paint.sazumi_fill), Alignment.Center) {
            if (sazumi_story.sazumi_kind == "photo") {
                val sazumi_model = remember(sazumi_story.sazumi_file) { decodeInfo(sazumi_story.sazumi_file) }
                AsyncImage(sazumi_model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Txt(sazumi_story.sazumi_text, Modifier.padding(5.dp), 10, 700, sazumi_paint.sazumi_ink,
                    sazumi_align = TextAlign.Center, sazumi_lines = 2)
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(24.dp).graphicsLayer {
                alpha = sazumi_progress.value
                scaleX = .55f + .45f * sazumi_progress.value
                scaleY = scaleX
            }.background(sazumi_paper, CircleShape)
                .padding(2.dp).background(sazumi_plum, CircleShape), Alignment.Center,
        ) { Glyph(Icons.sazumi_one, 15.dp, sazumi_color = Color.White) }
    }
}

@Composable
private fun MyStoryViewer(
    sazumi_nav: Nav,
    sazumi_rows: List<StorySummary>,
    sazumi_index: Int,
    sazumi_move: (Int) -> Unit,
    sazumi_close: () -> Unit,
) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    var sazumi_open by remember { mutableStateOf(true) }
    var sazumi_held by remember { mutableStateOf(false) }
    var sazumi_asking by remember { mutableStateOf(false) }
    val sazumi_stories = remember(sazumi_rows) { sazumi_rows.map { it.sazumi_story } }
    val sazumi_story = sazumi_stories[sazumi_index]
    val sazumi_ink = inkOf(sazumi_story)
    val sazumi_progress = remember(sazumi_story.sazumi_id) { mutableFloatStateOf(0f) }
    Preload(sazumi_stories.getOrNull(sazumi_index + 1))
    val sazumi_viewers by remember(sazumi_story.sazumi_id) { sazumi_dao.watchViewers(sazumi_story.sazumi_id) }
        .collectAsStateWithLifecycle(emptyList())
    val sazumi_window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val sazumi_list by animateDpAsState(
        if (sazumi_open) minOf(56.dp * sazumi_viewers.size, sazumi_window * .4f) else 0.dp, calm(), label = "sheet",
    )
    val sazumi_sheet = sazumi_list + 64.dp
    LightBars(sazumi_ink == Color.White)
    PlayStory(sazumi_story, sazumi_open || sazumi_held || sazumi_asking, { sazumi_progress.floatValue = it }) {
        if (sazumi_index < sazumi_stories.lastIndex) sazumi_move(sazumi_index + 1) else sazumi_close()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        StoryPicture(sazumi_story, Modifier.navigationBarsPadding().padding(bottom = sazumi_sheet + 24.dp), Modifier.padding(top = 90.dp, bottom = sazumi_sheet))
        TapZones({ sazumi_held = it }, { sazumi_move(maxOf(0, sazumi_index - 1)) }) {
            if (sazumi_index < sazumi_stories.lastIndex) sazumi_move(sazumi_index + 1) else sazumi_close()
        }
        Column(Modifier.storyControls(sazumi_held).statusBarsPadding().sides().center().padding(top = 8.dp)) {
            Segments(sazumi_stories.size, sazumi_index, sazumi_ink) { sazumi_progress.floatValue }
            StoryHead("Your story", sazumi_story.sazumi_at, sazumi_ink, {
                Avatar(sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), 42.dp, 14, sazumi_color = Color.White)
            }) {
                IconButton(Icons.sazumi_plus, "Add to your story", sazumi_color = sazumi_ink) { sazumi_nav.go("addstory") }
                IconButton(Icons.sazumi_close, "Close story", sazumi_color = sazumi_ink, sazumi_action = sazumi_close)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).storyControls(sazumi_held).widthIn(max = 600.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(24.dp, 24.dp))
                .navigationBarsPadding().padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).tap(sazumi_state = if (sazumi_open) "Expanded" else "Collapsed") { sazumi_open = !sazumi_open }.heightIn(min = 44.dp),
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    Glyph(Icons.sazumi_eye, 21.dp)
                    Txt(if (sazumi_viewers.size == 1) "1 view" else "${sazumi_viewers.size} views", sazumi_size = 16, sazumi_weight = 700, sazumi_lines = 1)
                }
                IconButton(Icons.sazumi_trash, "Delete this story", sazumi_size = 21.dp, sazumi_color = sazumi_wine) { sazumi_asking = true }
            }
            LazyColumn(Modifier.height(sazumi_list).fillMaxWidth()) {
                items(sazumi_viewers, { it.sazumi_person }) { sazumi_viewer ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        val sazumi_name = sazumi_viewer.sazumi_name.orEmpty().ifEmpty { "New person" }
                        Avatar(sazumi_viewer.sazumi_person, sazumi_name, sazumi_viewer.sazumi_photo.orEmpty(), 40.dp, 13)
                        Txt(sazumi_name, Modifier.weight(1f), 16, 600, sazumi_lines = 1)
                        if (sazumi_viewer.sazumi_loved) {
                            Glyph(Icons.sazumi_heart_full, 18.dp, Modifier.semantics { contentDescription = "Loved it" }, sazumi_heart)
                        }
                        Txt(hourOf(sazumi_viewer.sazumi_at), sazumi_size = 14, sazumi_color = sazumi_quiet)
                    }
                }
            }
        }
    }
    if (sazumi_asking) Box(Modifier.fillMaxSize()) {
        Ask("Delete this story?", "It disappears for everyone.", "Delete story", sazumi_close = { sazumi_asking = false }) {
            sazumi_engine.deleteStories(setOf(sazumi_story.sazumi_id))
        }
    }
}

@Composable
private fun BoxScope.Audience(
    sazumi_picked: Int,
    sazumi_all: Int,
    sazumi_close: Int,
    sazumi_leave_it: () -> Unit,
    sazumi_choose: () -> Unit,
    sazumi_pick: (Int) -> Unit,
) = Popup(sazumi_leave_it) { sazumi_leave ->
    fun people(sazumi_count: Int) = if (sazumi_count == 1) "1 person" else "$sazumi_count people"
    Txt("Who can see it", Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp), 20, 700)
    listOf(people(sazumi_all), people(sazumi_close), "Nobody else can see it").forEachIndexed { sazumi_index, sazumi_note ->
        val sazumi_on = sazumi_index == sazumi_picked
        Row(
            Modifier.fillMaxWidth().tap(sazumi_role = Role.RadioButton, sazumi_state = if (sazumi_on) "Selected" else "Not selected") {
                sazumi_pick(sazumi_index)
                sazumi_leave { if (sazumi_index == 1 && sazumi_close == 0) sazumi_choose() }
            }.heightIn(min = 60.dp).padding(12.dp, 6.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(20.dp).border(2.dp, if (sazumi_on) sazumi_berry else sazumi_quiet, CircleShape),
                Alignment.Center,
            ) {
                if (sazumi_on) Box(Modifier.size(10.dp).background(sazumi_berry, CircleShape))
            }
            Column(Modifier.weight(1f)) {
                Txt(sazumi_audiences[sazumi_index], sazumi_size = 16, sazumi_weight = 600)
                Txt(sazumi_note, sazumi_size = 13, sazumi_color = sazumi_quiet)
            }
            if (sazumi_index == 1) {
                Box(
                    Modifier.tap("Edit close friends") {
                        sazumi_pick(1)
                        sazumi_leave(sazumi_choose)
                    }.heightIn(min = 44.dp).padding(horizontal = 8.dp),
                    Alignment.Center,
                ) { Txt("Edit", sazumi_weight = 700, sazumi_color = sazumi_wine) }
            }
        }
    }
}

@Composable
fun AddStoryScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    var sazumi_color by rememberSaveable { mutableIntStateOf(0) }
    var sazumi_text by rememberSaveable { mutableStateOf("") }
    var sazumi_audience by rememberSaveable { mutableIntStateOf(0) }
    var sazumi_choosing by remember { mutableStateOf(false) }
    var sazumi_picture by remember { mutableStateOf(sazumi_nav.sazumi_story_photo) }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_friends = remember(sazumi_people) {
        sazumi_people.filter { it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }
    }
    val sazumi_close_count = remember(sazumi_friends) { sazumi_friends.count { it.sazumi_close } }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { sazumi_uri ->
        if (sazumi_uri != null) sazumi_scope.launch {
            val sazumi_new = withContext(Dispatchers.IO) { Media.compress(sazumi_context, sazumi_uri, 1600) }
            if (sazumi_new == null) {
                sazumi_problem = "That photo can’t be opened."
            } else {
                sazumi_picture = sazumi_new.sazumi_bytes
                sazumi_nav.sazumi_story_photo = sazumi_picture
                sazumi_text = ""
                sazumi_problem = ""
            }
        }
    }
    val sazumi_paint = sazumi_paints[sazumi_color]
    val sazumi_photo = sazumi_picture != null
    val sazumi_fill by animateColorAsState(sazumi_paint.sazumi_fill, calm(), label = "paint")
    val sazumi_ink = if (sazumi_photo) Color.White else sazumi_paint.sazumi_ink
    Box(Modifier.fillMaxSize().background(sazumi_paper)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().center().padding(bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(4.dp, 2.dp, 16.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Icons.sazumi_close, "Close") { sazumi_nav.back() }
                Txt("New story", Modifier.weight(1f), 18, 700, sazumi_lines = 1)
                Txt("${sazumi_text.length}/90", sazumi_size = 13, sazumi_color = sazumi_quiet)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(14.dp)).background(if (sazumi_photo) Color.Black else sazumi_fill)) {
                val sazumi_size = when {
                    sazumi_photo -> 17
                    maxHeight < 220.dp || sazumi_text.length > 60 -> 22
                    sazumi_text.length > 30 || maxWidth < 320.dp -> 26
                    else -> 32
                }
                if (sazumi_photo) AsyncImage(sazumi_picture, "Your photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                val sazumi_style = styleOf(sazumi_size, if (sazumi_photo) 600 else 700, sazumi_ink, 1.25f, -.01f, TextAlign.Center)
                BasicTextField(
                    sazumi_text,
                    { sazumi_text = it.take(90) },
                    Modifier.align(if (sazumi_photo) Alignment.BottomCenter else Alignment.Center)
                        .fillMaxWidth().padding(if (sazumi_photo) 16.dp else 12.dp).semantics { contentDescription = "Story text" },
                    textStyle = sazumi_style,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = if (sazumi_photo) 3 else 8,
                    cursorBrush = SolidColor(sazumi_ink),
                    decorationBox = { sazumi_inner ->
                        Box(
                            Modifier.fillMaxWidth().background(if (sazumi_photo) Color(0x99000000) else Color.Transparent, RoundedCornerShape(12.dp))
                                .heightIn(min = if (sazumi_photo) 48.dp else 120.dp).padding(10.dp),
                            Alignment.Center,
                        ) {
                            if (sazumi_text.isEmpty()) {
                                Txt(
                                    if (sazumi_photo) "Add a caption" else "Tap to type", Modifier.fillMaxWidth(), if (sazumi_photo) 17 else 22, 600,
                                    sazumi_ink.copy(alpha = .72f), 1.25f, 0f, TextAlign.Center,
                                )
                            }
                            Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) { sazumi_inner() }
                        }
                    },
                )
            }
            Row(
                Modifier.center(268.dp).padding(8.dp, 6.dp, 8.dp, 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).tap("Add a photo") {
                        sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, Alignment.Center,
                ) { Glyph(Icons.sazumi_picture, 24.dp, sazumi_color = if (sazumi_photo) sazumi_wine else sazumi_plum) }
                sazumi_paints.forEachIndexed { sazumi_index, sazumi_option ->
                    val sazumi_on = sazumi_index == sazumi_color && !sazumi_photo
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).tap(sazumi_option.sazumi_name, sazumi_state = if (sazumi_on) "Selected" else null) {
                            sazumi_color = sazumi_index
                            sazumi_picture = null
                            sazumi_nav.sazumi_story_photo = null
                        }, Alignment.Center,
                    ) {
                        Box(Modifier.size(38.dp).border(2.dp, if (sazumi_on) sazumi_plum else Color.Transparent, CircleShape)
                            .padding(4.dp).background(sazumi_option.sazumi_fill, CircleShape))
                    }
                }
            }
            if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(16.dp, 0.dp, 16.dp, 6.dp), 14, 600, sazumi_wine)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).heightIn(min = 52.dp).tap("Who can see it") { sazumi_choosing = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f, false).padding(end = 6.dp)) {
                        Txt(sazumi_audiences[sazumi_audience], sazumi_weight = 700)
                        Txt("Visible for 24 hours", sazumi_size = 12, sazumi_color = sazumi_quiet)
                    }
                    Glyph(Icons.sazumi_next, 16.dp, sazumi_color = sazumi_quiet)
                }
                val sazumi_ready = !sazumi_busy && (sazumi_photo || sazumi_text.isNotBlank()) && (sazumi_audience != 1 || sazumi_close_count > 0)
                Box(
                    Modifier.size(52.dp).tap(if (sazumi_busy) "Sharing story" else "Share story", sazumi_ready) {
                        sazumi_busy = true
                        sazumi_scope.launch {
                            runCatching { sazumi_engine.shareStory(sazumi_text.trim(), sazumi_color, sazumi_picture, sazumi_audience) }
                                .onSuccess { sazumi_nav.home() }.onFailure { sazumi_problem = explain(it) }
                            sazumi_busy = false
                        }
                    }.background(if (sazumi_ready || sazumi_busy) sazumi_plum else sazumi_idle, CircleShape),
                    Alignment.Center,
                ) {
                    Glyph(if (sazumi_busy) Icons.sazumi_clock else Icons.sazumi_plane, 24.dp,
                        sazumi_color = if (sazumi_ready || sazumi_busy) Color.White else sazumi_soft)
                }
            }
        }
        if (sazumi_choosing) {
            Audience(
                sazumi_audience, sazumi_friends.size, sazumi_close_count, { sazumi_choosing = false }, { sazumi_nav.go("close") },
            ) { sazumi_audience = it }
        }
    }
}
