package com.sazumi.chatto

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.signal.libsignal.protocol.fingerprint.Fingerprint
import java.io.File

@Composable
fun NewChatScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    var sazumi_username by rememberSaveable { mutableStateOf("") }
    var sazumi_found by remember { mutableStateOf<PersonRow?>(null) }
    var sazumi_note by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }
    val sazumi_friends = sazumi_people.filter { it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }

    fun search() {
        if (sazumi_busy || sazumi_username.length < 3) return
        sazumi_busy = true
        sazumi_found = null
        sazumi_note = ""
        sazumi_scope.launch {
            try {
                val sazumi_row = sazumi_engine.find(sazumi_username)
                when {
                    sazumi_row == null -> sazumi_note = "No one has that username. Check the spelling."
                    sazumi_row.sazumi_id == sazumi_engine.sazumi_me -> sazumi_note = "That’s you."
                    else -> sazumi_found = sazumi_row
                }
            } catch (sazumi_error: CancellationException) {
                throw sazumi_error
            } catch (sazumi_error: Exception) {
                sazumi_note = explain(sazumi_error)
            }
            sazumi_busy = false
        }
    }

    Page("New chat", { sazumi_nav.back() }, "Type your friend’s exact username.") {
        Field(
            sazumi_username, "username", Modifier.fillMaxWidth(), "Username",
            sazumi_keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Search, autoCorrectEnabled = false),
            sazumi_actions = KeyboardActions { search() },
            sazumi_start = { IconButton(Icons.sazumi_search, "Find", sazumi_size = 20.dp, sazumi_color = sazumi_quiet) { search() } },
        ) {
            sazumi_username = it.trim().removePrefix("@").lowercase().take(20)
            sazumi_found = null
            sazumi_note = ""
        }
        val sazumi_row = sazumi_found
        if (sazumi_row != null) {
            val sazumi_known = sazumi_people.firstOrNull { it.sazumi_id == sazumi_row.sazumi_id }?.sazumi_state == Person.sazumi_friend
            PersonLine(
                Person(sazumi_row.sazumi_id, sazumi_row.sazumi_username, sazumi_row.sazumi_name, sazumi_row.sazumi_about, sazumi_row.sazumi_photo),
                Modifier.padding(top = 6.dp),
            ) {
                Box(
                    Modifier.tap(if (sazumi_known) "Open chat" else "Add friend") {
                        sazumi_scope.launch {
                            sazumi_engine.addFriend(sazumi_row)
                            sazumi_nav.swap("room:${sazumi_row.sazumi_id}")
                        }
                    }.background(sazumi_berry, RoundedCornerShape(14.dp)).heightIn(min = 44.dp).padding(horizontal = 20.dp),
                    Alignment.Center,
                ) { Txt(if (sazumi_known) "Open" else "Add", sazumi_weight = 700, sazumi_color = Color.White) }
            }
            if (sazumi_row.sazumi_about.isNotEmpty()) Txt(sazumi_row.sazumi_about, Modifier.padding(start = 59.dp, bottom = 6.dp), 14, sazumi_color = sazumi_quiet)
        }
        if (sazumi_busy) Txt("Searching…", Modifier.padding(top = 12.dp), 14, 600, sazumi_quiet)
        if (sazumi_note.isNotEmpty()) Txt(sazumi_note, Modifier.padding(top = 12.dp), 14, 600, sazumi_wine)
        Row(
            Modifier.padding(top = 6.dp).fillMaxWidth().tap { sazumi_nav.go("groupedit:new") }.heightIn(min = 70.dp),
            Arrangement.spacedBy(13.dp), Alignment.CenterVertically,
        ) {
            Box(Modifier.size(46.dp).background(sazumi_field, CircleShape), Alignment.Center) { Glyph(Icons.sazumi_plus, 22.dp, sazumi_color = sazumi_berry) }
            Txt("New group", Modifier.weight(1f), 16, 700)
            Glyph(Icons.sazumi_next, 19.dp, sazumi_color = sazumi_quiet)
        }
        if (sazumi_friends.isNotEmpty()) Txt("Friends", Modifier.padding(top = 6.dp), 14, 700, sazumi_quiet)
        sazumi_friends.forEach { sazumi_person ->
            PersonLine(sazumi_person, Modifier.tap {
                sazumi_scope.launch {
                    sazumi_engine.openWith(sazumi_person.sazumi_id)
                    sazumi_nav.swap("room:${sazumi_person.sazumi_id}")
                }
            })
        }
    }
}

@Composable
fun GroupEditScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_create = sazumi_id == "new"
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    var sazumi_chat by remember { mutableStateOf<Chat?>(null) }
    var sazumi_name by rememberSaveable { mutableStateOf("") }
    var sazumi_chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    var sazumi_loaded by rememberSaveable { mutableStateOf(sazumi_create) }
    var sazumi_picture by remember { mutableStateOf<ByteArray?>(null) }
    var sazumi_problem by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val sazumi_row = withContext(Dispatchers.IO) { sazumi_engine.sazumi_dao.chat(sazumi_id) } ?: return@LaunchedEffect
        sazumi_chat = sazumi_row
        if (!sazumi_loaded) {
            sazumi_name = sazumi_row.sazumi_name
            sazumi_chosen = sazumi_row.sazumi_people - sazumi_engine.sazumi_me
            sazumi_loaded = true
        }
    }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { sazumi_uri: Uri? ->
        if (sazumi_uri != null) sazumi_scope.launch {
            sazumi_picture = withContext(Dispatchers.IO) { Media.face(sazumi_context, sazumi_uri) }
            if (sazumi_picture == null) sazumi_problem = "That photo can’t be opened."
        }
    }
    val sazumi_members = sazumi_chat?.sazumi_people.orEmpty()
    val sazumi_options = sazumi_people.filter {
        !it.sazumi_blocked && it.sazumi_state == Person.sazumi_friend || it.sazumi_id in sazumi_members
    }

    Page(if (sazumi_create) "New group" else "Edit group", { sazumi_nav.back() }) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Box(
                Modifier.size(54.dp).tap("Choose group photo") {
                    sazumi_picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.clip(CircleShape).background(sazumi_field),
                Alignment.Center,
            ) {
                Glyph(Icons.sazumi_camera, 23.dp, sazumi_color = sazumi_berry)
                val sazumi_model: Any? = sazumi_picture ?: remember(sazumi_chat) { decodeInfo(sazumi_chat?.sazumi_photo.orEmpty()) }
                if (sazumi_model != null) AsyncImage(sazumi_model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Field(
                sazumi_name, "Group name", Modifier.weight(1f),
                sazumi_keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            ) { sazumi_name = it.take(40) }
        }
        Txt("People, ${sazumi_chosen.size + 1} of 50", Modifier.padding(top = 20.dp), 14, 700, sazumi_quiet)
        if (sazumi_options.isEmpty()) Txt("Add a friend first, then make a group.", Modifier.padding(vertical = 16.dp), sazumi_color = sazumi_quiet)
        sazumi_options.forEach { sazumi_person ->
            val sazumi_on = sazumi_person.sazumi_id in sazumi_chosen
            PersonLine(sazumi_person, Modifier.tap(sazumi_role = androidx.compose.ui.semantics.Role.Checkbox, sazumi_state = if (sazumi_on) "Selected" else "Not selected") {
                if (sazumi_on) sazumi_chosen -= sazumi_person.sazumi_id
                else if (sazumi_chosen.size < 49) sazumi_chosen += sazumi_person.sazumi_id
                else sazumi_problem = "A group can have up to 50 people."
            }) { Tickbox(sazumi_on) }
        }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(top = 12.dp), 14, 600, sazumi_wine)
        Spacer(Modifier.weight(1f))
        MainButton(
            if (sazumi_create) "Create group" else "Save", Modifier.padding(top = 20.dp),
            !sazumi_busy && sazumi_loaded && sazumi_name.isNotBlank() && sazumi_chosen.isNotEmpty(),
        ) {
            sazumi_busy = true
            sazumi_scope.launch {
                if (sazumi_create) {
                    val sazumi_new = sazumi_engine.createGroup(sazumi_name.trim(), sazumi_picture, sazumi_chosen)
                    sazumi_nav.swap("room:$sazumi_new")
                } else {
                    sazumi_engine.updateGroup(sazumi_id, sazumi_name.trim(), sazumi_picture, listOf(sazumi_engine.sazumi_me) + sazumi_chosen)
                    sazumi_nav.back()
                }
                sazumi_busy = false
            }
        }
    }
}

@Composable
private fun RoundAction(
    sazumi_icon: ImageVector,
    sazumi_text: String,
    sazumi_modifier: Modifier,
    sazumi_action: () -> Unit,
) = Column(
    sazumi_modifier.tap(sazumi_action = sazumi_action).background(Color.White, RoundedCornerShape(16.dp))
        .heightIn(min = 72.dp).padding(horizontal = 6.dp, vertical = 8.dp),
    Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    Glyph(sazumi_icon, 22.dp, sazumi_color = sazumi_berry)
    Txt(sazumi_text, sazumi_size = 14, sazumi_weight = 600, sazumi_lines = 1)
}

@Composable
fun GroupScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_me = sazumi_engine.sazumi_me
    val sazumi_chat by remember { sazumi_engine.sazumi_dao.watchChat(sazumi_id) }.collectAsStateWithLifecycle(null)
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    var sazumi_leaving by remember { mutableStateOf(false) }
    val sazumi_row = sazumi_chat ?: return
    val sazumi_active = sazumi_row.sazumi_state == Chat.sazumi_active
    Box(Modifier.fillMaxSize()) {
        Page("Group info", { sazumi_nav.back() }, sazumi_cards = true, sazumi_head = {
            Head {
                Avatar(
                    sazumi_id, sazumi_row.sazumi_name, sazumi_row.sazumi_photo.takeIf { sazumi_row.sazumi_photo_local == 1 }.orEmpty(),
                    116.dp, 38, sazumi_color = Color.White, sazumi_hidden = sazumi_row.sazumi_state == Chat.sazumi_request,
                )
                Txt(sazumi_row.sazumi_name, Modifier.padding(top = 12.dp), 26, 800, sazumi_line_height = 1.15f, sazumi_spacing = -.03f, sazumi_align = TextAlign.Center)
                Txt("Group, ${sazumi_row.sazumi_people.size} people", Modifier.padding(top = 2.dp), sazumi_weight = 600)
            }
        }) {
            if (sazumi_active && sazumi_row.sazumi_owner == sazumi_me) Card {
                SettingRow(
                    { sazumi_nav.go("groupedit:$sazumi_id") }, sazumi_text = "Edit, add or remove people", sazumi_icon = Icons.sazumi_person, sazumi_divider = false,
                ) { Glyph(Icons.sazumi_next, 19.dp, sazumi_color = sazumi_quiet) }
            }
            Card { sazumi_row.sazumi_people.forEach { sazumi_member ->
                val sazumi_role = if (sazumi_member == sazumi_row.sazumi_owner) "Made this group" else null
                if (sazumi_member == sazumi_me) {
                    PersonLine(
                        Person(sazumi_me, sazumi_profile?.sazumi_username.orEmpty(), "You", sazumi_photo = sazumi_profile?.sazumi_photo.orEmpty()),
                        sazumi_note = sazumi_role ?: "@${sazumi_profile?.sazumi_username.orEmpty()}",
                    )
                } else {
                    val sazumi_person = sazumi_people.firstOrNull { it.sazumi_id == sazumi_member } ?: Person(sazumi_member)
                    PersonLine(sazumi_person, Modifier.tap { sazumi_nav.go("person:$sazumi_member") }, sazumi_role ?: "@${sazumi_person.sazumi_username}")
                }
            } }
            if (sazumi_active) Card {
                SettingRow({ sazumi_leaving = true }, sazumi_text = "Leave group", sazumi_color = sazumi_wine, sazumi_icon = Icons.sazumi_leave, sazumi_divider = false)
            }
        }
        if (sazumi_leaving) {
            Ask(
                "Leave ${sazumi_row.sazumi_name}?",
                if (sazumi_row.sazumi_owner == sazumi_me) "You made this group. After you leave, nobody can change it anymore." else "You won’t get new messages from this group.",
                "Leave group", sazumi_close = { sazumi_leaving = false },
            ) { sazumi_engine.leaveGroup(sazumi_id) }
        }
    }
}

@Composable
fun PersonScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(null)
    val sazumi_chat by remember { sazumi_engine.sazumi_dao.watchChat(sazumi_id) }.collectAsStateWithLifecycle(null)
    val sazumi_online by sazumi_engine.sazumi_online.collectAsStateWithLifecycle()
    val sazumi_dial = rememberCall(sazumi_id)
    var sazumi_asking by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { sazumi_engine.refreshPerson(sazumi_id) }
    val sazumi_list = sazumi_people ?: return
    val sazumi_person = sazumi_list.firstOrNull { it.sazumi_id == sazumi_id } ?: Person(sazumi_id)
    val sazumi_friend = sazumi_person.sazumi_state == Person.sazumi_friend

    fun write() {
        sazumi_scope.launch {
            sazumi_engine.openWith(sazumi_id)
            sazumi_nav.swap("room:$sazumi_id")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Page("Profile", { sazumi_nav.back() }, sazumi_cards = true, sazumi_head = {
            Head {
                Avatar(
                    sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 116.dp, 38,
                    sazumi_color = Color.White, sazumi_hidden = sazumi_person.sazumi_state == Person.sazumi_asking,
                )
                Txt(sazumi_person.sazumi_title, Modifier.padding(top = 12.dp), 26, 800, sazumi_line_height = 1.15f, sazumi_spacing = -.03f, sazumi_align = TextAlign.Center)
                if (sazumi_person.sazumi_username.isNotEmpty()) Txt("@${sazumi_person.sazumi_username}", Modifier.padding(top = 2.dp), sazumi_weight = 600)
                if (sazumi_id in sazumi_online) Txt("Online", Modifier.padding(top = 4.dp), 14, 600)
            }
        }) {
            if (!sazumi_person.sazumi_blocked && sazumi_friend) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                    RoundAction(Icons.sazumi_chats, "Message", Modifier.weight(1f)) { write() }
                    RoundAction(Icons.sazumi_phone, "Call", Modifier.weight(1f), sazumi_dial)
                    sazumi_chat?.let { sazumi_row ->
                        RoundAction(
                            if (sazumi_row.sazumi_muted) Icons.sazumi_bell_off else Icons.sazumi_bell,
                            if (sazumi_row.sazumi_muted) "Unmute" else "Mute", Modifier.weight(1f),
                        ) { sazumi_engine.mute(sazumi_id, !sazumi_row.sazumi_muted) }
                    }
                }
            } else if (!sazumi_person.sazumi_blocked) {
                MainButton("Add friend") { write() }
            }
            if (sazumi_person.sazumi_about.isNotEmpty()) Card {
                Txt("About", Modifier.padding(top = 12.dp), 14, 600, sazumi_quiet)
                Txt(sazumi_person.sazumi_about, Modifier.padding(top = 3.dp, bottom = 13.dp), 16)
            }
            Card {
                SettingRow({ sazumi_nav.go("code:$sazumi_id") }, sazumi_text = "Verify security code", sazumi_icon = Icons.sazumi_shield, sazumi_divider = sazumi_friend) {
                    Txt(if (sazumi_person.sazumi_verified) "Verified" else "Not verified", sazumi_color = sazumi_quiet)
                }
                if (sazumi_friend) Switch(Icons.sazumi_heart, "Close friend", sazumi_person.sazumi_close, false) { sazumi_engine.setClose(sazumi_id, it) }
            }
            Card { SettingRow({
                if (sazumi_person.sazumi_blocked) {
                    sazumi_scope.launch { runCatching { sazumi_engine.unblock(sazumi_id) }.onFailure { sazumi_problem = explain(it) } }
                } else {
                    sazumi_asking = true
                }
            }, sazumi_text = if (sazumi_person.sazumi_blocked) "Unblock" else "Block", sazumi_color = sazumi_wine, sazumi_icon = Icons.sazumi_block, sazumi_divider = false) }
            if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, sazumi_size = 14, sazumi_weight = 600, sazumi_color = sazumi_wine)
        }
        if (sazumi_asking) {
            Ask(
                "Block ${sazumi_person.sazumi_title}?", "They can’t send you messages or stories. They won’t be told.", "Block",
                sazumi_close = { sazumi_asking = false },
            ) { sazumi_scope.launch { runCatching { sazumi_engine.block(sazumi_id) }.onFailure { sazumi_problem = explain(it) } } }
        }
    }
}

@Composable
fun CloseFriendsScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_friends = sazumi_people.filter { it.sazumi_state == Person.sazumi_friend && !it.sazumi_blocked }
    Page("Close friends", { sazumi_nav.back() }, "Only they see stories you share with Close friends. Nobody is told who is on this list.") {
        if (sazumi_friends.isEmpty()) Txt("You haven’t added any friends yet.", Modifier.padding(vertical = 24.dp), sazumi_color = sazumi_quiet)
        sazumi_friends.forEach { sazumi_person ->
            PersonLine(
                sazumi_person,
                Modifier.tap(
                    sazumi_role = androidx.compose.ui.semantics.Role.Checkbox,
                    sazumi_state = if (sazumi_person.sazumi_close) "Selected" else "Not selected",
                ) { sazumi_engine.setClose(sazumi_person.sazumi_id, !sazumi_person.sazumi_close) },
            ) { Tickbox(sazumi_person.sazumi_close) }
        }
        Spacer(Modifier.weight(1f))
        MainButton("Done", Modifier.padding(top = 20.dp)) { sazumi_nav.back() }
    }
}

private fun readCode(sazumi_bitmap: Bitmap): ByteArray? = runCatching {
    val sazumi_pixels = IntArray(sazumi_bitmap.width * sazumi_bitmap.height)
    sazumi_bitmap.getPixels(sazumi_pixels, 0, sazumi_bitmap.width, 0, 0, sazumi_bitmap.width, sazumi_bitmap.height)
    val sazumi_source = RGBLuminanceSource(sazumi_bitmap.width, sazumi_bitmap.height, sazumi_pixels)
    toBytes(QRCodeReader().decode(BinaryBitmap(HybridBinarizer(sazumi_source)), mapOf(DecodeHintType.TRY_HARDER to true)).text)
}.getOrNull()

@Composable
fun CodeScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_person = sazumi_people.firstOrNull { it.sazumi_id == sazumi_id }
    var sazumi_code by remember { mutableStateOf<Fingerprint?>(null) }
    var sazumi_note by remember { mutableStateOf("") }
    var sazumi_match by remember { mutableStateOf(false) }
    val sazumi_shot = remember { File(sazumi_context.cacheDir, "scan/code.jpg") }
    val sazumi_target = remember { FileProvider.getUriForFile(sazumi_context, "com.sazumi.chatto.files", sazumi_shot) }
    LaunchedEffect(Unit) {
        try {
            sazumi_code = sazumi_engine.code(sazumi_id)
            if (sazumi_code == null) sazumi_note = "There is no security code yet. Your friend needs to open Chatto first."
        } catch (sazumi_error: CancellationException) {
            throw sazumi_error
        } catch (sazumi_error: Exception) {
            sazumi_note = explain(sazumi_error)
        }
    }
    val sazumi_camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { sazumi_taken ->
        if (sazumi_taken) sazumi_scope.launch {
            val sazumi_bytes = withContext(Dispatchers.IO) {
                val sazumi_bitmap = runCatching { Media.load(sazumi_context, sazumi_target, 1600) }.getOrNull()
                sazumi_shot.delete()
                sazumi_bitmap?.let(::readCode)
            }
            val sazumi_same = sazumi_bytes?.let { runCatching { sazumi_code?.scannableFingerprint?.compareTo(it) }.getOrNull() }
            sazumi_match = sazumi_same == true
            sazumi_note = when (sazumi_same) {
                true -> "The codes match. This chat is private between you two."
                false -> "The codes are different. Don’t share anything private until you find out why."
                null -> "That photo has no Chatto code. Try again, closer and with more light."
            }
            if (sazumi_same != null) sazumi_engine.verify(sazumi_id, sazumi_same)
        }
    }
    val sazumi_profile by remember { sazumi_engine.watchProfile() }.collectAsStateWithLifecycle(null)
    val sazumi_friend = sazumi_person?.sazumi_title ?: "your friend"
    Page("Security code", { sazumi_nav.back() }, sazumi_cards = true) {
        val sazumi_ready = sazumi_code
        if (sazumi_ready != null) {
            val sazumi_matrix = remember(sazumi_ready) {
                QRCodeWriter().encode(
                    toText(sazumi_ready.scannableFingerprint.serialized), BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0),
                )
            }
            val sazumi_verified = sazumi_person?.sazumi_verified == true
            Column(
                Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(24.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(83.dp, 50.dp)) {
                        Avatar(
                            sazumi_engine.sazumi_me, sazumi_profile?.sazumi_name.orEmpty(), sazumi_profile?.sazumi_photo.orEmpty(), 44.dp, 15,
                            Modifier.align(Alignment.CenterStart), sazumi_peach,
                        )
                        Box(Modifier.align(Alignment.CenterEnd).background(Color.White, CircleShape).padding(3.dp)) {
                            Avatar(sazumi_id, sazumi_friend, sazumi_person?.sazumi_photo.orEmpty(), 44.dp, 15)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Txt("You and $sazumi_friend", sazumi_size = 16, sazumi_weight = 700, sazumi_lines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            val sazumi_ink = if (sazumi_verified) sazumi_ok else sazumi_quiet
                            Glyph(if (sazumi_verified) Icons.sazumi_shield else Icons.sazumi_lock, 14.dp, sazumi_color = sazumi_ink)
                            Txt(if (sazumi_verified) "Verified" else "Not verified yet", sazumi_size = 14, sazumi_color = sazumi_ink)
                        }
                    }
                }
                Spacer(
                    Modifier.padding(top = 22.dp, bottom = 20.dp).widthIn(max = 212.dp).fillMaxWidth().aspectRatio(1f)
                        .semantics { contentDescription = "QR code of your security code" }.qr(sazumi_matrix)
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(sazumi_line))
                Column(Modifier.padding(top = 16.dp).fillMaxWidth(), Arrangement.spacedBy(7.dp)) {
                    sazumi_ready.displayableFingerprint.displayText.chunked(5).chunked(4).forEach { sazumi_groups ->
                        Row {
                            sazumi_groups.forEach {
                                Txt(it, Modifier.weight(1f), 17, 600, sazumi_spacing = .04f, sazumi_align = TextAlign.Center, sazumi_lines = 1)
                            }
                        }
                    }
                }
            }
        }
        Txt(
            sazumi_note.ifEmpty { "Compare this with $sazumi_friend’s phone. If both show the same numbers, nobody else can read your messages." },
            Modifier.fillMaxWidth().padding(8.dp, 2.dp, 8.dp, 0.dp), 14, if (sazumi_note.isEmpty()) 500 else 600,
            if (sazumi_note.isEmpty()) sazumi_soft else if (sazumi_match) sazumi_ok else sazumi_wine, sazumi_align = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        if (sazumi_ready != null) {
            MainButton("Scan their code", sazumi_icon = Icons.sazumi_camera) {
                sazumi_shot.parentFile?.mkdirs()
                runCatching { sazumi_camera.launch(sazumi_target) }.onFailure { sazumi_note = "This phone has no camera app." }
            }
            val sazumi_verified = sazumi_person?.sazumi_verified == true
            SoftButton(if (sazumi_verified) "Remove verification" else "The numbers match", sazumi_color = sazumi_berry, sazumi_fill = Color.White) {
                sazumi_note = ""
                sazumi_engine.verify(sazumi_id, !sazumi_verified)
            }
        }
    }
}

private fun Modifier.qr(sazumi_matrix: BitMatrix) = drawWithCache {
    val sazumi_count = sazumi_matrix.width
    val sazumi_cell = size.width / sazumi_count
    val sazumi_dots = Path()
    for (sazumi_y in 0 until sazumi_count) for (sazumi_x in 0 until sazumi_count) {
        val sazumi_eye = (sazumi_x < 7 || sazumi_x >= sazumi_count - 7) && sazumi_y < 7 || sazumi_x < 7 && sazumi_y >= sazumi_count - 7
        if (!sazumi_eye && sazumi_matrix[sazumi_x, sazumi_y]) {
            sazumi_dots.addRoundRect(
                RoundRect(
                    Rect(Offset(sazumi_x * sazumi_cell, sazumi_y * sazumi_cell), Size(sazumi_cell, sazumi_cell)),
                    CornerRadius(sazumi_cell * .5f),
                )
            )
        }
    }
    onDrawBehind {
        drawPath(sazumi_dots, sazumi_plum)
        val sazumi_far = (sazumi_count - 7) * sazumi_cell
        listOf(Offset.Zero, Offset(sazumi_far, 0f), Offset(0f, sazumi_far)).forEach { sazumi_corner ->
            listOf(sazumi_berry, Color.White, sazumi_berry).forEachIndexed { sazumi_ring, sazumi_ink ->
                val sazumi_inset = sazumi_ring * sazumi_cell
                val sazumi_side = (7 - 2 * sazumi_ring) * sazumi_cell
                drawRoundRect(
                    sazumi_ink, sazumi_corner + Offset(sazumi_inset, sazumi_inset), Size(sazumi_side, sazumi_side),
                    CornerRadius(sazumi_cell * (2f - .5f * sazumi_ring)),
                )
            }
        }
    }
}
