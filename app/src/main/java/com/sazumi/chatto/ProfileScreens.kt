package com.sazumi.chatto

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
    var sazumi_problem by remember { mutableStateOf("") }
    var sazumi_ask by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_version by remember { mutableStateOf(BuildConfig.VERSION_NAME) }
    val sazumi_permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) sazumi_problem = "Allow notifications for Chatto in your phone settings."
    }
    LaunchedEffect(Unit) { sazumi_engine.refreshProfile() }

    Box(Modifier.fillMaxSize()) {
        Page("", { sazumi_nav.back() }, sazumi_cards = true, sazumi_end = {
            Box(Modifier.heightIn(min = 44.dp).tap("Edit profile") { sazumi_nav.go("edit") }.padding(horizontal = 8.dp), Alignment.Center) {
                Txt("Edit", sazumi_weight = 700)
            }
        }, sazumi_head = {
            Row(
                Modifier.background(sazumi_top).sides().center().padding(20.dp, 2.dp, 20.dp, 22.dp),
                Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
            ) {
                Avatar(
                    sazumi_engine.sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), 76.dp, 25,
                    sazumi_color = Color.White,
                )
                Column(Modifier.weight(1f)) {
                    Named(
                        sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_official == true, 24, 800, 1.15f, -.03f, sazumi_lines = 3,
                    ) { sazumi_ask = "official" }
                    Txt("@${sazumi_profile?.sazumi_username.orEmpty()}", Modifier.padding(top = 3.dp), sazumi_weight = 600)
                    val sazumi_about = sazumi_profile?.sazumi_about.orEmpty()
                    if (sazumi_about.isNotEmpty()) Txt(sazumi_about, Modifier.padding(top = 3.dp))
                }
            }
        }) {
            if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, sazumi_size = 14, sazumi_weight = 600, sazumi_color = sazumi_wine)
            Card {
                Switch(Icons.sazumi_bell, "Notifications", sazumi_notify) {
                    sazumi_engine.flip("notifications", it)
                    if (it && !Notifier.allowed(sazumi_context)) sazumi_permission.launch("android.permission.POST_NOTIFICATIONS")
                }
                Switch(Icons.sazumi_eye, "Show when I’m online", sazumi_visible, false) { sazumi_engine.flip("online", it) }
            }
            Card {
                SettingRow({ sazumi_nav.go("backup") }, sazumi_text = "Back up chats", sazumi_icon = Icons.sazumi_save) {
                    Txt("Locked file", sazumi_color = sazumi_quiet)
                }
                SettingRow({ sazumi_nav.go("blocked") }, sazumi_text = "Blocked people", sazumi_icon = Icons.sazumi_block) {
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
                }, sazumi_text = "Check for updates", sazumi_icon = Icons.sazumi_down) { Txt(sazumi_version, sazumi_color = sazumi_quiet) }
                SettingRow({ sazumi_nav.go("about") }, sazumi_text = "About Chatto", sazumi_icon = Icons.sazumi_info, sazumi_divider = false) {
                    Glyph(Icons.sazumi_next, 19.dp, sazumi_color = sazumi_quiet)
                }
            }
            UpdateCard()
            Card {
                SettingRow(
                    { if (!sazumi_busy) sazumi_ask = "logout" }, sazumi_text = if (sazumi_busy) "Please wait…" else "Log out", sazumi_icon = Icons.sazumi_leave,
                )
                SettingRow({ if (!sazumi_busy) sazumi_ask = "delete" }, sazumi_text = "Delete account", sazumi_color = sazumi_wine, sazumi_icon = Icons.sazumi_trash, sazumi_divider = false)
            }
        }
        if (sazumi_ask == "logout") {
            Ask(
                "Log out?", "Your chats live only on this phone and will be deleted from it. Back them up first if you want to keep them.",
                listOf(
                    Act("Back up first") { sazumi_nav.go("backup") },
                    Act("Log out and delete chats", true) {
                        sazumi_busy = true
                        sazumi_engine.act { sazumi_engine.logOut() }
                    },
                    Act("Cancel"),
                ),
            ) { sazumi_ask = "" }
        }
        if (sazumi_ask == "official") OfficialNote { sazumi_ask = "" }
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
fun AboutScreen(sazumi_nav: Nav) {
    val sazumi_browser = LocalUriHandler.current
    Page("About Chatto", { sazumi_nav.back() }, sazumi_cards = true, sazumi_head = {
        Head {
            Image(
                sazumi_cats.first { it.sazumi_key == "cat:sunrise" }.sazumi_art, null,
                Modifier.padding(top = 10.dp).size(92.dp).clip(RoundedCornerShape(26.dp)),
            )
            Txt("Chatto", Modifier.padding(top = 14.dp), 26, 800, sazumi_line_height = 1.2f, sazumi_spacing = -.03f)
            Txt("Private messaging with end-to-end encryption.", Modifier.padding(top = 6.dp, bottom = 6.dp).widthIn(max = 290.dp), sazumi_align = TextAlign.Center)
        }
    }) {
        Card {
            listOf("Version" to BuildConfig.VERSION_NAME, "Made by" to "Viki", "Company" to "PT Sazumi Cloud Inc.").forEachIndexed { sazumi_index, (sazumi_name, sazumi_value) ->
                SettingRow(null, sazumi_text = sazumi_name, sazumi_divider = sazumi_index < 2) { Txt(sazumi_value, sazumi_color = sazumi_quiet) }
            }
        }
        Card {
            listOf(
                Triple("Source code", "GitHub", "https://github.com/SazumiVicky/Chatto"),
                Triple("License", "GNU AGPL-3.0", "https://www.gnu.org/licenses/agpl-3.0.html"),
            ).forEachIndexed { sazumi_index, (sazumi_name, sazumi_value, sazumi_link) ->
                SettingRow({ runCatching { sazumi_browser.openUri(sazumi_link) } }, sazumi_text = sazumi_name, sazumi_divider = sazumi_index < 1) {
                    Txt(sazumi_value, sazumi_color = sazumi_quiet)
                    Glyph(Icons.sazumi_next, 17.dp, sazumi_color = sazumi_quiet)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Txt("© 2026 PT Sazumi Cloud Inc.", Modifier.fillMaxWidth(), 14, sazumi_color = sazumi_soft, sazumi_align = TextAlign.Center)
    }
}

@Composable
private fun FaceRow(sazumi_photo: String, sazumi_picture: ByteArray?, sazumi_pick: (String) -> Unit, sazumi_own: () -> Unit) = Row(
    Modifier.padding(top = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
) {
    sazumi_cats.forEach { sazumi_cat ->
        val sazumi_on = sazumi_picture == null && sazumi_photo == sazumi_cat.sazumi_key
        val sazumi_ring by animateColorAsState(if (sazumi_on) Color.White else sazumi_top, quick(), label = "ring")
        Image(
            sazumi_cat.sazumi_art, null,
            Modifier.size(48.dp).tap(sazumi_cat.sazumi_name, sazumi_state = if (sazumi_on) "Selected" else null) { sazumi_pick(sazumi_cat.sazumi_key) }
                .border(3.dp, sazumi_ring, CircleShape).padding(3.dp).clip(CircleShape),
        )
    }
    Box(Modifier.size(44.dp).tap("Use your own photo", sazumi_action = sazumi_own).background(Color.White, CircleShape), Alignment.Center) {
        Glyph(Icons.sazumi_camera, 21.dp, sazumi_color = sazumi_berry)
    }
}

private val sazumi_username_rule = Regex("^[a-z0-9_]{5,10}$")

private fun String.profileLength() = codePointCount(0, length)

private fun String.profileLimit(sazumi_limit: Int) =
    if (profileLength() <= sazumi_limit) this else substring(0, offsetByCodePoints(0, sazumi_limit))

@Composable
private fun ProfileLabel(sazumi_title: String, sazumi_length: Int, sazumi_limit: Int) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(sazumi_title, Modifier.weight(1f), sazumi_weight = 700)
        Txt("$sazumi_length/$sazumi_limit", sazumi_size = 13, sazumi_color = if (sazumi_length > sazumi_limit) sazumi_wine else sazumi_quiet)
    }
}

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

    Page(if (sazumi_first) "Set up your profile" else "Edit profile", if (sazumi_first) null else sazumi_done, sazumi_head = {
        Head {
            Box(
                Modifier.zoom(rememberPop(sazumi_picture ?: sazumi_photo, true)).size(116.dp).background(Color.White, CircleShape).padding(4.dp),
            ) {
                if (sazumi_picture != null) AsyncImage(sazumi_picture, "Your photo", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                else Avatar(sazumi_engine.sazumi_me, sazumi_name, sazumi_photo, 108.dp, 36)
            }
            FaceRow(sazumi_photo, sazumi_picture, {
                sazumi_photo = it
                sazumi_picture = null
            }) { sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        }
    }) {
        val sazumi_name_length = sazumi_name.trim().profileLength()
        val sazumi_bio_length = sazumi_about.trim().profileLength()
        ProfileLabel("Name", sazumi_name_length, 25)
        Field(
            sazumi_name, "Your name", Modifier.fillMaxWidth(), "Name",
            sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        ) { sazumi_name = it.profileLimit(maxOf(25, sazumi_name.profileLength())) }
        Txt("Username", Modifier.padding(top = 15.dp, bottom = 8.dp), sazumi_weight = 700)
        val sazumi_official = sazumi_old?.sazumi_official == true
        if (sazumi_official) {
            Box(
                Modifier.fillMaxWidth().background(sazumi_field, RoundedCornerShape(14.dp)).heightIn(min = 54.dp).padding(horizontal = 16.dp),
                Alignment.CenterStart,
            ) { Named(sazumi_username, true, sazumi_weight = 500) }
        } else Field(
            sazumi_username, "5 to 10 letters, numbers or _", Modifier.fillMaxWidth(), "Username",
            sazumi_keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false),
        ) {
            val sazumi_next = it.trim().removePrefix("@").lowercase().take(maxOf(10, sazumi_username.length))
            if (sazumi_next != sazumi_username) {
                sazumi_check = ""
                sazumi_username = sazumi_next
            }
        }
        val sazumi_note = if (sazumi_official) "An official username can’t be changed." else when (sazumi_check) {
            "ok" -> "@$sazumi_username is yours"
            "wait" -> "Checking…"
            "taken" -> "That username is taken."
            "rule" -> "Use 5 to 10 letters a–z, numbers or _."
            "offline" -> "Can’t check right now. We’ll check when you save."
            else -> "Friends type this exactly to find you."
        }
        Txt(
            sazumi_note, Modifier.padding(top = 7.dp), 14, 600,
            if (sazumi_official) sazumi_quiet else if (sazumi_check == "ok") sazumi_sure else if (sazumi_check == "taken" || sazumi_check == "rule") sazumi_wine else sazumi_quiet,
        )
        Spacer(Modifier.padding(top = 15.dp))
        ProfileLabel("Bio", sazumi_bio_length, 50)
        Field(
            sazumi_about, "Write a short bio", Modifier.fillMaxWidth(), "Bio", sazumi_lines = 3,
            sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        ) { sazumi_about = it.profileLimit(maxOf(50, sazumi_about.profileLength())) }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(top = 12.dp), 14, 600, sazumi_wine)
        Spacer(Modifier.weight(1f))
        MainButton(
            if (sazumi_busy) "Saving…" else if (sazumi_first) "Start chatting" else "Save",
            Modifier.padding(top = 20.dp),
            !sazumi_busy && sazumi_name_length in 1..25 && sazumi_bio_length in 1..50 &&
                (sazumi_check == "ok" || sazumi_check == "offline"),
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
    Page("Blocked people", { sazumi_nav.back() }) {
        Txt(
            "They can’t send you messages or stories.", Modifier.fillMaxWidth().padding(bottom = 18.dp),
            sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center,
        )
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(bottom = 10.dp), 14, 600, sazumi_wine)
        if (sazumi_people != null && sazumi_blocked.isEmpty()) {
            Txt("You haven’t blocked anyone.", Modifier.fillMaxWidth().padding(vertical = 40.dp), sazumi_color = sazumi_quiet, sazumi_align = TextAlign.Center)
        }
        sazumi_blocked.forEach { sazumi_person ->
            PersonLine(sazumi_person) {
                Box(
                    Modifier.tap("Unblock ${sazumi_person.sazumi_title}") {
                        sazumi_scope.launch {
                            runCatching { sazumi_engine.unblock(sazumi_person.sazumi_id) }.onFailure { sazumi_problem = explain(it) }
                        }
                    }.heightIn(min = 44.dp).padding(horizontal = 8.dp),
                    Alignment.Center,
                ) { Txt("Unblock", sazumi_weight = 700, sazumi_color = sazumi_berry) }
            }
        }
    }
}
