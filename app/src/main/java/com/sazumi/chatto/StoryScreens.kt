package com.sazumi.chatto

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalFocusManager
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
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Paint(val sazumi_name: String, val sazumi_fill: Color, val sazumi_ink: Color)

private val sazumi_paints = listOf(
    Paint("Honey", Color(0xFFFFD98A), sazumi_plum),
    Paint("Peach", Color(0xFFFFB59C), sazumi_plum),
    Paint("Berry", sazumi_berry, Color.White),
    Paint("Sky", Color(0xFFBFE0F7), sazumi_plum),
    Paint("Plum", sazumi_plum, Color.White),
)

private fun inkOf(sazumi_story: Story) =
    if (sazumi_story.sazumi_kind == "photo") Color.White else sazumi_paints[sazumi_story.sazumi_color.coerceIn(0, 4)].sazumi_ink

@Composable
private fun LightBars(sazumi_light: Boolean) {
    val sazumi_window = LocalActivity.current?.window ?: return
    DisposableEffect(sazumi_light) {
        val sazumi_bars = WindowCompat.getInsetsController(sazumi_window, sazumi_window.decorView)
        sazumi_bars.isAppearanceLightStatusBars = !sazumi_light
        onDispose { sazumi_bars.isAppearanceLightStatusBars = true }
    }
}

@Composable
private fun StoryPicture(sazumi_story: Story, sazumi_caption: Modifier, sazumi_text_space: Modifier) {
    val sazumi_enter = remember(sazumi_story.sazumi_id) { Animatable(0f) }
    LaunchedEffect(sazumi_story.sazumi_id) { sazumi_enter.animateTo(1f, tween(500, easing = sazumi_smooth)) }
    val sazumi_paint = sazumi_paints[sazumi_story.sazumi_color.coerceIn(0, 4)]
    val sazumi_info = remember(sazumi_story.sazumi_file) { decodeInfo(sazumi_story.sazumi_file) }
    val sazumi_photo = sazumi_story.sazumi_kind == "photo"
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = .2f + .8f * sazumi_enter.value
            scaleX = 1.07f - .07f * sazumi_enter.value
            scaleY = scaleX
        }.background(if (sazumi_photo) sazumi_plum else sazumi_paint.sazumi_fill),
    ) {
        if (sazumi_story.sazumi_local != 1) {
            Txt(
                if (sazumi_story.sazumi_local == 2) "This story is no longer available" else "Loading…",
                Modifier.align(Alignment.Center).padding(34.dp), 17, 700, inkOf(sazumi_story), sazumi_align = TextAlign.Center,
            )
        } else if (sazumi_photo) {
            AsyncImage(sazumi_info, "Photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x403A1730)))
            Box(sazumi_caption.fillMaxSize()) {
                Txt(
                    sazumi_story.sazumi_text, Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp),
                    21, 700, Color.White, sazumi_align = TextAlign.Center,
                )
            }
        } else {
            Box(sazumi_text_space.fillMaxSize(), Alignment.Center) {
                Txt(
                    sazumi_story.sazumi_text, Modifier.padding(horizontal = 34.dp), 42, 800, sazumi_paint.sazumi_ink, 1.15f, -.04f, TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Segments(sazumi_count: Int, sazumi_at: Int, sazumi_ink: Color, sazumi_progress: () -> Float) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.spacedBy(5.dp)) {
        repeat(sazumi_count) { sazumi_index ->
            Box(Modifier.weight(1f).height(5.dp).drawBehind {
                val sazumi_corner = CornerRadius(3.dp.toPx())
                val sazumi_part = if (sazumi_index < sazumi_at) 1f else if (sazumi_index > sazumi_at) 0f else sazumi_progress().coerceIn(0f, 1f)
                drawRoundRect(sazumi_ink.copy(alpha = if (sazumi_ink == Color.White) .35f else .22f), cornerRadius = sazumi_corner)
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
    Modifier.fillMaxWidth().padding(14.dp, 11.dp, 6.dp, 0.dp),
    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
) {
    sazumi_face()
    Column(Modifier.weight(1f)) {
        Txt(sazumi_name, sazumi_size = 17, sazumi_weight = 800, sazumi_color = sazumi_ink, sazumi_lines = 1)
        Txt(agoOf(sazumi_at), sazumi_size = 14, sazumi_weight = 600, sazumi_color = sazumi_ink, sazumi_lines = 1)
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
                    tryAwaitRelease()
                    sazumi_held(false)
                },
                onLongPress = {},
                onTap = { sazumi_tapped() },
            )
        },
    )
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
    HorizontalPager(sazumi_pager, Modifier.fillMaxSize().background(sazumi_plum)) { sazumi_page ->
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
    val sazumi_progress = remember { mutableFloatStateOf(0f) }
    if (sazumi_stories.isEmpty()) {
        LaunchedEffect(sazumi_active) { if (sazumi_active) sazumi_after() }
        return
    }
    val sazumi_index = sazumi_at.coerceIn(0, sazumi_stories.lastIndex)
    val sazumi_story = sazumi_stories[sazumi_index]
    val sazumi_ink = inkOf(sazumi_story)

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
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 16.dp)) {
            Segments(sazumi_stories.size, sazumi_index, sazumi_ink) { sazumi_progress.floatValue }
            StoryHead(sazumi_person.sazumi_title, sazumi_story.sazumi_at, sazumi_ink, {
                Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 44.dp, 18, sazumi_color = Color.White)
            }) {
                IconButton(
                    if (sazumi_paused) Icons.sazumi_play else Icons.sazumi_pause, if (sazumi_paused) "Play story" else "Pause story", sazumi_color = sazumi_ink,
                ) { sazumi_paused = !sazumi_paused }
                IconButton(Icons.sazumi_close, "Close story", sazumi_color = sazumi_ink, sazumi_action = sazumi_close)
            }
        }
        FlyingHeart(sazumi_loved, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 80.dp))
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().navigationBarsPadding().padding(14.dp, 0.dp, 14.dp, 22.dp),
            Arrangement.spacedBy(8.dp), Alignment.Bottom,
        ) {
            Field(
                sazumi_reply, if (sazumi_sent) "Reply sent" else "Reply to ${sazumi_person.sazumi_title}",
                Modifier.weight(1f).onFocusChanged { sazumi_writing = it.isFocused }, "Reply to ${sazumi_person.sazumi_title}",
                sazumi_radius = 28.dp, sazumi_fill = Color.White, sazumi_hint_color = Color(0xFF5E4354),
                sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                sazumi_actions = KeyboardActions { sazumi_send() },
            ) {
                sazumi_reply = it
                sazumi_sent = false
            }
            if (sazumi_reply.isNotBlank()) {
                Box(Modifier.size(56.dp).tap("Send reply", sazumi_action = sazumi_send).background(sazumi_berry, CircleShape), Alignment.Center) {
                    Glyph(Icons.sazumi_send, 26.dp, sazumi_color = Color.White)
                }
            } else {
                Box(
                    Modifier.size(56.dp).tap("Love this story", sazumi_state = if (sazumi_story.sazumi_loved) "Loved" else "Not loved") {
                        if (!sazumi_story.sazumi_loved) sazumi_loved++
                        sazumi_engine.loveStory(sazumi_story, !sazumi_story.sazumi_loved)
                    }.background(Color.White, CircleShape),
                    Alignment.Center,
                ) { Glyph(if (sazumi_story.sazumi_loved) Icons.sazumi_heart_full else Icons.sazumi_heart, 26.dp, sazumi_color = sazumi_berry) }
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
            sazumi_fly.animateTo(1f, tween(1300, easing = LinearEasing))
        }
    }
    Glyph(Icons.sazumi_heart_full, 60.dp, sazumi_modifier.graphicsLayer {
        val sazumi_at = sazumi_fly.value
        val sazumi_first = sazumi_at < .2f
        val sazumi_part = sazumi_out.transform(if (sazumi_first) sazumi_at / .2f else (sazumi_at - .2f) / .8f)
        alpha = if (sazumi_first) sazumi_part else 1f - sazumi_part
        translationY = (if (sazumi_first) -60f * sazumi_part else -60f - 260f * sazumi_part) * density
        scaleX = if (sazumi_first) .5f + .7f * sazumi_part else 1.2f - .2f * sazumi_part
        scaleY = scaleX
    }, sazumi_berry)
}

@Composable
fun MyStoryScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_dao = sazumi_engine.sazumi_dao
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_after = remember { System.currentTimeMillis() - sazumi_day }
    val sazumi_all by remember { sazumi_dao.watchStories(sazumi_after) }.collectAsStateWithLifecycle(null)
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    var sazumi_at by rememberSaveable { mutableIntStateOf(0) }
    var sazumi_open by rememberSaveable { mutableStateOf(true) }
    var sazumi_held by remember { mutableStateOf(false) }
    var sazumi_asking by remember { mutableStateOf(false) }
    val sazumi_progress = remember { mutableFloatStateOf(0f) }
    val sazumi_stories = sazumi_all?.filter { it.sazumi_owner == sazumi_me } ?: return
    if (sazumi_stories.isEmpty()) {
        LaunchedEffect(Unit) { sazumi_nav.back() }
        return
    }
    val sazumi_index = sazumi_at.coerceIn(0, sazumi_stories.lastIndex)
    val sazumi_story = sazumi_stories[sazumi_index]
    val sazumi_ink = inkOf(sazumi_story)
    val sazumi_viewers by remember(sazumi_story.sazumi_id) { sazumi_dao.watchViewers(sazumi_story.sazumi_id) }
        .collectAsStateWithLifecycle(emptyList())
    val sazumi_sheet by animateDpAsState(if (sazumi_open) 398.dp else 96.dp, tween(420, easing = CubicBezierEasing(.2f, .9f, .2f, 1f)), label = "sheet")
    val sazumi_arrow by animateFloatAsState(if (sazumi_open) 180f else 0f, tween(300), label = "arrow")
    LightBars(sazumi_ink == Color.White)
    PlayStory(sazumi_story, sazumi_open || sazumi_held || sazumi_asking, { sazumi_progress.floatValue = it }) {
        if (sazumi_index < sazumi_stories.lastIndex) sazumi_at = sazumi_index + 1 else sazumi_nav.back()
    }
    Box(Modifier.fillMaxSize().background(sazumi_plum)) {
        StoryPicture(sazumi_story, Modifier.navigationBarsPadding().padding(bottom = sazumi_sheet + 24.dp), Modifier.padding(top = 90.dp, bottom = sazumi_sheet))
        TapZones({ sazumi_held = it }, { sazumi_at = maxOf(0, sazumi_index - 1) }) {
            if (sazumi_index < sazumi_stories.lastIndex) sazumi_at = sazumi_index + 1 else sazumi_nav.back()
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 16.dp)) {
            Segments(sazumi_stories.size, sazumi_index, sazumi_ink) { sazumi_progress.floatValue }
            StoryHead("Your story", sazumi_story.sazumi_at, sazumi_ink, {
                Avatar(sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), 44.dp, 18)
            }) {
                IconButton(Icons.sazumi_plus_thin, "Add to your story", sazumi_size = 26.dp, sazumi_color = sazumi_ink) { sazumi_nav.go("addstory") }
                IconButton(Icons.sazumi_close, "Close story", sazumi_color = sazumi_ink) { sazumi_nav.back() }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(28.dp, 28.dp)).background(Color.White)
                .navigationBarsPadding().height(sazumi_sheet),
        ) {
            Box(Modifier.fillMaxWidth().tap(sazumi_state = if (sazumi_open) "Expanded" else "Collapsed") { sazumi_open = !sazumi_open }) {
                Box(Modifier.align(Alignment.TopCenter).offset(y = 9.dp).size(44.dp, 5.dp).background(sazumi_ring_off, CircleShape))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(20.dp, 10.dp, 20.dp, 0.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(46.dp).background(sazumi_peach, RoundedCornerShape(15.dp)), Alignment.Center) { Glyph(Icons.sazumi_eye, 26.dp) }
                    Column(Modifier.weight(1f)) {
                        Txt(
                            if (sazumi_viewers.size == 1) "1 person viewed" else "${sazumi_viewers.size} people viewed",
                            sazumi_size = 21, sazumi_weight = 800, sazumi_spacing = -.03f, sazumi_lines = 1,
                        )
                        Txt("${sazumi_viewers.count { it.sazumi_loved }} loved it", sazumi_size = 15, sazumi_color = sazumi_soft, sazumi_lines = 1)
                    }
                    Glyph(Icons.sazumi_up, 24.dp, Modifier.graphicsLayer { rotationZ = sazumi_arrow })
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)) {
                items(sazumi_viewers, { it.sazumi_person }) { sazumi_viewer ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
                        val sazumi_name = sazumi_viewer.sazumi_name.orEmpty().ifEmpty { "New person" }
                        Avatar(sazumi_viewer.sazumi_person, sazumi_name, sazumi_viewer.sazumi_photo.orEmpty(), 44.dp, 17)
                        Txt(sazumi_name, Modifier.weight(1f), sazumi_weight = 700, sazumi_lines = 1)
                        if (sazumi_viewer.sazumi_loved) {
                            Glyph(Icons.sazumi_heart_full, 20.dp, Modifier.semantics { contentDescription = "Loved it" }, sazumi_berry)
                        }
                        Txt(hourOf(sazumi_viewer.sazumi_at), sazumi_size = 14, sazumi_color = sazumi_soft)
                    }
                }
                item("delete") {
                    SoftButton("Delete this story", Modifier.padding(top = 12.dp, bottom = 18.dp)) { sazumi_asking = true }
                }
            }
        }
        if (sazumi_asking) {
            Ask("Delete this story?", "It disappears for everyone.", "Delete story", sazumi_close = { sazumi_asking = false }) {
                sazumi_engine.deleteStory(sazumi_story)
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
    var sazumi_picture by remember { mutableStateOf<ByteArray?>(null) }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_close_count = sazumi_people.count { it.sazumi_close && it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { sazumi_uri ->
        if (sazumi_uri != null) sazumi_scope.launch {
            val sazumi_new = withContext(Dispatchers.IO) { Media.compress(sazumi_context, sazumi_uri, 1600) }
            if (sazumi_new == null) {
                sazumi_problem = "That photo can’t be opened."
            } else {
                sazumi_picture = sazumi_new.sazumi_bytes
                sazumi_text = ""
                sazumi_problem = ""
            }
        }
    }
    val sazumi_paint = sazumi_paints[sazumi_color]
    val sazumi_photo = sazumi_picture != null
    val sazumi_fill by animateColorAsState(sazumi_paint.sazumi_fill, tween(300), label = "paint")
    val sazumi_ink = if (sazumi_photo) sazumi_plum else sazumi_paint.sazumi_ink
    Column(Modifier.fillMaxSize().background(sazumi_paper).safeDrawingPadding().padding(16.dp, 14.dp, 16.dp, 22.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            IconButton(Icons.sazumi_close, "Close", Modifier.align(Alignment.CenterStart).offset(x = (-10).dp)) { sazumi_nav.back() }
            Txt("New story", Modifier.align(Alignment.Center), 19, 800, sazumi_spacing = -.02f)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(30.dp)).background(sazumi_fill)) {
            if (sazumi_photo) AsyncImage(sazumi_picture, "Your photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            val sazumi_style = styleOf(if (sazumi_photo) 20 else 40, 800, sazumi_ink, 1.18f, -.035f, TextAlign.Center)
            BasicTextField(
                sazumi_text,
                { sazumi_text = it.take(90) },
                Modifier.align(if (sazumi_photo) Alignment.BottomCenter else androidx.compose.ui.BiasAlignment(0f, -.25f))
                    .fillMaxWidth().padding(18.dp).semantics { contentDescription = "Story text" },
                textStyle = sazumi_style,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = if (sazumi_photo) 3 else 8,
                cursorBrush = SolidColor(sazumi_ink),
                decorationBox = { sazumi_inner ->
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (sazumi_photo) Color.White else Color.Transparent)
                            .heightIn(min = if (sazumi_photo) 76.dp else 120.dp).padding(12.dp),
                        Alignment.Center,
                    ) {
                        if (sazumi_text.isEmpty()) {
                            Txt(
                                if (sazumi_photo) "Add a caption" else "Type something", Modifier.fillMaxWidth(), if (sazumi_photo) 20 else 40, 800,
                                sazumi_ink.copy(alpha = .75f), 1.18f, -.035f, TextAlign.Center,
                            )
                        }
                        Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) { sazumi_inner() }
                    }
                },
            )
        }
        Row(
            Modifier.padding(top = 8.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
            Arrangement.spacedBy(0.dp), Alignment.CenterVertically,
        ) {
            sazumi_paints.forEachIndexed { sazumi_index, sazumi_option ->
                val sazumi_on = sazumi_index == sazumi_color && !sazumi_photo
                val sazumi_ring by animateColorAsState(if (sazumi_on) sazumi_plum else Color.White, tween(160), label = "ring")
                Box(
                    Modifier.size(60.dp).tap(sazumi_option.sazumi_name, sazumi_state = if (sazumi_on) "Selected" else null) {
                        sazumi_color = sazumi_index
                        sazumi_picture = null
                    }.background(sazumi_ring, RoundedCornerShape(23.dp)).padding(3.dp).background(Color.White, RoundedCornerShape(20.dp))
                        .padding(3.dp).background(sazumi_option.sazumi_fill, RoundedCornerShape(17.dp)),
                )
            }
            Box(
                Modifier.size(58.dp, 52.dp).tap("Add a photo") {
                    sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.background(sazumi_field, RoundedCornerShape(17.dp)),
                Alignment.Center,
            ) { Glyph(Icons.sazumi_picture, 26.dp) }
        }
        Row(
            Modifier.padding(top = 6.dp).fillMaxWidth().tap { sazumi_audience = (sazumi_audience + 1) % 3 }.heightIn(min = 54.dp).padding(horizontal = 4.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Txt("Who can see it", Modifier.weight(1f), sazumi_weight = 600)
            Txt(listOf("All friends", "Close friends", "Only me")[sazumi_audience], sazumi_weight = 800, sazumi_color = sazumi_rose)
        }
        if (sazumi_audience == 1) {
            Row(
                Modifier.fillMaxWidth().tap { sazumi_nav.go("close") }.heightIn(min = 48.dp).padding(horizontal = 4.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Txt("Choose close friends", Modifier.weight(1f), sazumi_weight = 600)
                Txt("$sazumi_close_count", sazumi_weight = 800, sazumi_color = sazumi_rose)
            }
        }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(bottom = 6.dp), 15, 700, sazumi_wine)
        Spacer(Modifier.height(6.dp))
        MainButton(
            "Share story",
            sazumi_ready = !sazumi_busy && (sazumi_photo || sazumi_text.isNotBlank()) && (sazumi_audience != 1 || sazumi_close_count > 0),
        ) {
            sazumi_busy = true
            sazumi_scope.launch {
                runCatching { sazumi_engine.shareStory(sazumi_text.trim(), sazumi_color, sazumi_picture, sazumi_audience) }
                    .onSuccess { sazumi_nav.home() }.onFailure { sazumi_problem = explain(it) }
                sazumi_busy = false
            }
        }
        Txt("Disappears after 24 hours", Modifier.fillMaxWidth().padding(top = 10.dp), 14, sazumi_color = sazumi_soft, sazumi_align = TextAlign.Center)
    }
}
