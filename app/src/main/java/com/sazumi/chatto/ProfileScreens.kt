package com.sazumi.chatto

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    val sazumi_notify by remember { sazumi_engine.watchSwitch("notifications") }.collectAsStateWithLifecycle(true)
    val sazumi_visible by remember { sazumi_engine.watchSwitch("online") }.collectAsStateWithLifecycle(true)
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    var sazumi_pending by remember { mutableStateOf<String?>(null) }
    var sazumi_problem by remember { mutableStateOf("") }
    var sazumi_ask by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_version by remember { mutableStateOf("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") }
    val sazumi_shown = sazumi_pending ?:sazumi_profile?.sazumi_photo.orEmpty()

    fun change(sazumi_photo: String, sazumi_picture: ByteArray?) {
        val sazumi_row = sazumi_profile ?: return
        if (sazumi_busy) return
        sazumi_busy = true
        sazumi_pending = sazumi_photo.ifEmpty { null }
        sazumi_problem = ""
        sazumi_scope.launch {
            try {
                sazumi_engine.saveProfile(sazumi_row.sazumi_name, sazumi_row.sazumi_username, sazumi_row.sazumi_about, sazumi_photo, sazumi_picture)
            } catch (sazumi_error: CancellationException) {
                throw sazumi_error
            } catch (sazumi_error: Exception) {
                sazumi_problem = explain(sazumi_error)
            }
            sazumi_pending = null
            sazumi_busy = false
        }
    }

    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { sazumi_uri ->
        if (sazumi_uri != null) sazumi_scope.launch {
            val sazumi_face = withContext(Dispatchers.IO) { Media.face(sazumi_context, sazumi_uri) }
            if (sazumi_face == null) sazumi_problem = "That photo can’t be opened." else change("", sazumi_face)
        }
    }
    val sazumi_permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) sazumi_problem = "Allow notifications for Chatto in your phone settings."
    }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sazumi_full = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = sazumi_full)) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 28.dp, 28.dp)).background(sazumi_peach)
                        .statusBarsPadding().padding(20.dp, 14.dp, 20.dp, 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        IconButton(Icons.sazumi_back, "Back to chats", Modifier.offset(x = (-8).dp)) { sazumi_nav.back() }
                        Box(Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).tap("Edit profile") { sazumi_nav.go("edit") }, Alignment.Center) {
                            Txt("Edit", sazumi_weight = 700)
                        }
                    }
                    SwapFace(sazumi_shown) {
                        Avatar(sazumi_engine.sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), it, 132.dp, 44)
                    }
                    Txt(sazumi_profile?.sazumi_name.orEmpty(), Modifier.padding(top = 14.dp), 28, 800, sazumi_spacing = -.03f, sazumi_align = TextAlign.Center)
                    Txt("@${sazumi_profile?.sazumi_username.orEmpty()}", sazumi_weight = 700, sazumi_color = sazumi_wine)
                    val sazumi_about = sazumi_profile?.sazumi_about.orEmpty()
                    if (sazumi_about.isNotEmpty()) Txt(sazumi_about, Modifier.padding(top = 2.dp), sazumi_align = TextAlign.Center)
                }
                Column(Modifier.fillMaxWidth().padding(20.dp, 20.dp, 20.dp, 0.dp)) {
                    Txt("Profile picture", Modifier.padding(bottom = 8.dp), 17, 800)
                    FaceRow(sazumi_shown, null, { change(it, null) }) {
                        sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(top = 10.dp), 15, 700, sazumi_wine)
                    Txt("Settings", Modifier.padding(top = 18.dp), 17, 800)
                    Switch("Notifications", sazumi_notify) {
                        sazumi_engine.flip("notifications", it)
                        if (it && !Notifier.allowed(sazumi_context)) sazumi_permission.launch("android.permission.POST_NOTIFICATIONS")
                    }
                    Switch("Show when I’m online", sazumi_visible) { sazumi_engine.flip("online", it) }
                    SettingRow({ sazumi_nav.go("backup") }, sazumi_text = "Back up chats") { Txt("Locked file", sazumi_color = sazumi_quiet) }
                    SettingRow({ sazumi_nav.go("blocked") }, sazumi_text = "Blocked people") {
                        Txt("${sazumi_people.count { it.sazumi_blocked }}", sazumi_color = sazumi_quiet)
                    }
                    SettingRow({
                        if (sazumi_version != "Checking…") {
                            sazumi_version = "Checking…"
                            sazumi_scope.launch {
                                sazumi_version = runCatching { sazumi_engine.sazumi_updates.check() }
                                    .fold({ if (it) "New version" else "Up to date" }, { "No connection" })
                            }
                        }
                    }, sazumi_text = "Check for updates") { Txt(sazumi_version, sazumi_color = sazumi_quiet) }
                    UpdateCard(Modifier.padding(vertical = 12.dp))
                    SettingRow({ sazumi_ask = "delete" }, sazumi_text = "Delete account")
                }
                Spacer(Modifier.weight(1f).heightIn(min = 20.dp))
                Box(Modifier.navigationBarsPadding().padding(20.dp, 16.dp, 20.dp, 22.dp)) {
                    SoftButton(if (sazumi_busy) "Please wait…" else "Log out") { if (!sazumi_busy) sazumi_ask = "logout" }
                }
            }
        }
        if (sazumi_ask == "logout") {
            Sheet({ sazumi_ask = "" }) {
                Txt("Log out?", sazumi_size = 21, sazumi_weight = 800, sazumi_spacing = -.03f)
                Txt(
                    "Your chats live only on this phone and will be deleted from it. Back them up first if you want to keep them.",
                    Modifier.padding(top = 6.dp, bottom = 18.dp), sazumi_color = sazumi_soft,
                )
                MainButton("Back up first") {
                    sazumi_ask = ""
                    sazumi_nav.go("backup")
                }
                Spacer(Modifier.height(8.dp))
                SoftButton("Log out and delete chats") {
                    sazumi_ask = ""
                    sazumi_busy = true
                    sazumi_engine.act { sazumi_engine.logOut() }
                }
            }
        }
        if (sazumi_ask == "delete") {
            Ask(
                "Delete your account?",
                "Your profile, keys and waiting messages are removed from the server, and all chats are deleted from this phone. This can’t be undone.",
                "Delete account", sazumi_close = { sazumi_ask = "" },
            ) {
                sazumi_busy = true
                sazumi_scope.launch {
                    try {
                        sazumi_engine.deleteAccount()
                    } catch (sazumi_error: CancellationException) {
                        throw sazumi_error
                    } catch (sazumi_error: Exception) {
                        sazumi_problem = explain(sazumi_error)
                    }
                    sazumi_busy = false
                }
            }
        }
    }
}

@Composable
private fun SwapFace(sazumi_photo: String, sazumi_content: @Composable (String) -> Unit) {
    val sazumi_turn = remember { Animatable(1f) }
    var sazumi_last by remember { mutableStateOf(sazumi_photo) }
    var sazumi_side by remember { mutableStateOf(1f) }
    LaunchedEffect(sazumi_photo) {
        if (sazumi_photo == sazumi_last) return@LaunchedEffect
        val sazumi_animate = sazumi_last.isNotEmpty()
        sazumi_last = sazumi_photo
        sazumi_side = -sazumi_side
        if (sazumi_animate) {
            sazumi_turn.snapTo(0f)
            sazumi_turn.animateTo(1f, tween(500, easing = LinearEasing))
        }
    }
    Box(Modifier.graphicsLayer {
        val sazumi_at = sazumi_turn.value
        val sazumi_first = sazumi_at < .6f
        val sazumi_part = sazumi_smooth.transform(if (sazumi_first) sazumi_at / .6f else (sazumi_at - .6f) / .4f)
        alpha = if (sazumi_first) sazumi_part.coerceIn(0f, 1f) else 1f
        scaleX = if (sazumi_first) .6f + .48f * sazumi_part else 1.08f - .08f * sazumi_part
        scaleY = scaleX
        rotationZ = sazumi_side * if (sazumi_first) -14f + 17f * sazumi_part else 3f - 3f * sazumi_part
    }) { sazumi_content(sazumi_photo) }
}

@Composable
fun FaceRow(sazumi_photo: String, sazumi_picture: ByteArray?, sazumi_pick: (String) -> Unit, sazumi_own: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val sazumi_gap = ((maxWidth - 370.dp) / 4).coerceIn(0.dp, 20.dp)
    val sazumi_small = if (maxWidth < 370.dp) 58.dp else 62.dp
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(sazumi_gap)) {
        sazumi_cats.forEach { sazumi_cat ->
            val sazumi_on = sazumi_picture == null && sazumi_photo == sazumi_cat.sazumi_key
            val sazumi_ring by animateColorAsState(if (sazumi_on) sazumi_berry else Color.White, tween(160), label = "ring")
            Ring(sazumi_ring, sazumi_small, Modifier.tap(sazumi_cat.sazumi_name, sazumi_state = if (sazumi_on) "Selected" else null) { sazumi_pick(sazumi_cat.sazumi_key) }) {
                Image(sazumi_cat.sazumi_art, null, Modifier.size(sazumi_small).clip(CircleShape))
            }
        }
        val sazumi_mine_on = sazumi_picture != null || sazumi_photo.contains('/')
        Ring(if (sazumi_mine_on) sazumi_berry else Color.White, sazumi_small, Modifier.tap("Use your own photo", sazumi_action = sazumi_own)) {
            Box(Modifier.size(sazumi_small).clip(CircleShape).background(sazumi_peach), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Glyph(Icons.sazumi_camera, 26.dp)
                    Txt("Photo", sazumi_size = 13, sazumi_weight = 700, sazumi_lines = 1)
                }
                if (sazumi_picture != null) AsyncImage(sazumi_picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
fun Page(
    sazumi_title: String,
    sazumi_back: (() -> Unit)?,
    sazumi_text: String = "",
    sazumi_content: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(sazumi_paper).safeDrawingPadding()) {
    val sazumi_full = maxHeight
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = sazumi_full).padding(20.dp, 14.dp, 20.dp, 24.dp)) {
        if (sazumi_back != null) IconButton(Icons.sazumi_back, "Back", Modifier.offset(x = (-10).dp), sazumi_action = sazumi_back)
        Txt(sazumi_title, Modifier.padding(top = 8.dp), 32, 800, sazumi_line_height = 1.1f, sazumi_spacing = -.04f)
        if (sazumi_text.isNotEmpty()) Txt(sazumi_text, Modifier.padding(top = 10.dp), sazumi_color = sazumi_soft)
        sazumi_content()
    }
}

private val sazumi_username_rule = Regex("^[a-z0-9_]{3,20}$")

@Composable
fun EditScreen(sazumi_nav: Nav?, sazumi_done: () -> Unit) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_first = sazumi_nav == null
    var sazumi_old by remember { mutableStateOf<ProfileRow?>(null) }
    var sazumi_loaded by rememberSaveable { mutableStateOf(sazumi_first) }
    var sazumi_name by rememberSaveable { mutableStateOf("") }
    var sazumi_username by rememberSaveable { mutableStateOf("") }
    var sazumi_about by rememberSaveable { mutableStateOf("") }
    var sazumi_photo by rememberSaveable { mutableStateOf("cat:sunrise") }
    var sazumi_picture by remember { mutableStateOf<ByteArray?>(null) }
    var sazumi_check by remember { mutableStateOf("") }
    var sazumi_problem by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        sazumi_old = withContext(Dispatchers.IO) { sazumi_engine.profile() }
        val sazumi_row = sazumi_old
        if (!sazumi_loaded && sazumi_row != null) {
            sazumi_name = sazumi_row.sazumi_name
            sazumi_username = sazumi_row.sazumi_username
            sazumi_about = sazumi_row.sazumi_about
            sazumi_photo = sazumi_row.sazumi_photo
            sazumi_loaded = true
        }
    }
    LaunchedEffect(sazumi_username, sazumi_old) {
        sazumi_check = when {
            sazumi_username.isEmpty() -> ""
            sazumi_username == sazumi_old?.sazumi_username -> "ok"
            !sazumi_username_rule.matches(sazumi_username) -> "rule"
            else -> "wait"
        }
        if (sazumi_check != "wait") return@LaunchedEffect
        delay(400)
        sazumi_check = try {
            val sazumi_owner = sazumi_engine.find(sazumi_username)
            if (sazumi_owner == null || sazumi_owner.sazumi_id == sazumi_engine.sazumi_me) "ok" else "taken"
        } catch (sazumi_error: CancellationException) {
            throw sazumi_error
        } catch (sazumi_error: Exception) {
            "offline"
        }
    }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { sazumi_uri: Uri? ->
        if (sazumi_uri != null) sazumi_scope.launch {
            sazumi_picture = withContext(Dispatchers.IO) { Media.face(sazumi_context, sazumi_uri) }
            if (sazumi_picture == null) sazumi_problem = "That photo can’t be opened."
        }
    }

    Page(if (sazumi_first) "Set up your profile" else "Edit profile", if (sazumi_first) null else sazumi_done, if (sazumi_first) "This is how friends find and see you." else "") {
        Txt("Profile picture", Modifier.padding(top = 22.dp, bottom = 8.dp), sazumi_weight = 700)
        FaceRow(sazumi_photo, sazumi_picture, {
            sazumi_photo = it
            sazumi_picture = null
        }) { sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        Txt("Name", Modifier.padding(top = 18.dp), sazumi_weight = 700)
        Field(
            sazumi_name, "Your name", Modifier.fillMaxWidth().padding(top = 8.dp), "Name",
            sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        ) { sazumi_name = it.take(40) }
        Txt("Username", Modifier.padding(top = 18.dp), sazumi_weight = 700)
        Field(
            sazumi_username, "3 to 20 letters, numbers or _", Modifier.fillMaxWidth().padding(top = 8.dp), "Username",
            sazumi_keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false),
        ) { sazumi_username = it.trim().removePrefix("@").lowercase().take(20) }
        val sazumi_note = when (sazumi_check) {
            "ok" -> "@$sazumi_username is yours"
            "wait" -> "Checking…"
            "taken" -> "That username is taken."
            "rule" -> "Use 3 to 20 letters a–z, numbers or _."
            "offline" -> "Can’t check right now. We’ll check when you save."
            else -> "Friends type this exactly to find you."
        }
        Txt(
            sazumi_note, Modifier.padding(top = 8.dp), 14, 600,
            if (sazumi_check == "ok") Color(0xFF14784F) else if (sazumi_check == "taken" || sazumi_check == "rule") sazumi_wine else sazumi_soft,
        )
        Txt("About", Modifier.padding(top = 18.dp), sazumi_weight = 700)
        Field(
            sazumi_about, "A few words, if you like", Modifier.fillMaxWidth().padding(top = 8.dp), "About", sazumi_lines = 3,
            sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        ) { sazumi_about = it.take(100) }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(top = 12.dp), 15, 700, sazumi_wine)
        Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
        MainButton(
            if (sazumi_busy) "Saving…" else if (sazumi_first) "Start chatting" else "Save",
            Modifier.padding(top = 24.dp),
            !sazumi_busy && sazumi_name.isNotBlank() && (sazumi_check == "ok" || sazumi_check == "offline"),
        ) {
            sazumi_busy = true
            sazumi_problem = ""
            sazumi_scope.launch {
                try {
                    sazumi_engine.saveProfile(sazumi_name.trim(), sazumi_username, sazumi_about.trim(), sazumi_photo, sazumi_picture)
                    sazumi_done()
                } catch (sazumi_error: CancellationException) {
                    throw sazumi_error
                } catch (sazumi_error: Exception) {
                    sazumi_problem = explain(sazumi_error)
                }
                sazumi_busy = false
            }
        }
    }
}

@Composable
fun BlockedScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(null)
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_blocked = sazumi_people.orEmpty().filter { it.sazumi_blocked }
    Page("Blocked people", { sazumi_nav.back() }, "They can’t send you messages or stories.") {
        Spacer(Modifier.height(14.dp))
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(bottom = 10.dp), 15, 700, sazumi_wine)
        if (sazumi_people != null && sazumi_blocked.isEmpty()) {
            Txt("You haven’t blocked anyone.", Modifier.fillMaxWidth().padding(vertical = 40.dp), sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center)
        }
        sazumi_blocked.forEach { sazumi_person ->
            PersonLine(sazumi_person) {
                Box(
                    Modifier.heightIn(min = 48.dp).tap("Unblock ${sazumi_person.sazumi_title}") {
                        sazumi_scope.launch {
                            runCatching { sazumi_engine.unblock(sazumi_person.sazumi_id) }.onFailure { sazumi_problem = explain(it) }
                        }
                    }.padding(horizontal = 8.dp),
                    Alignment.Center,
                ) { Txt("Unblock", sazumi_weight = 700, sazumi_color = sazumi_rose) }
            }
        }
    }
}
