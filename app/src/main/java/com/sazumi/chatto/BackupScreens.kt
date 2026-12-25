package com.sazumi.chatto

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private val sazumi_password_keys = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)

@Composable
fun BackupScreen(sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_last by remember { sazumi_engine.sazumi_dao.watchSetting("backup") }.collectAsStateWithLifecycle(null)
    var sazumi_password by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_restoring by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { sazumi_uri ->
        if (sazumi_uri == null) return@rememberLauncherForActivityResult
        if (sazumi_password.length < 8) {
            sazumi_problem = "Type your backup password and try again."
            return@rememberLauncherForActivityResult
        }
        sazumi_busy = true
        sazumi_problem = ""
        sazumi_scope.launch {
            try {
                val sazumi_stream = withContext(Dispatchers.IO) { sazumi_context.contentResolver.openOutputStream(sazumi_uri, "wt") }
                    ?: throw IOException()
                sazumi_stream.use { sazumi_engine.backup(it, sazumi_password) }
                sazumi_password = ""
            } catch (sazumi_error: CancellationException) {
                throw sazumi_error
            } catch (sazumi_error: Exception) {
                sazumi_problem = "The backup couldn’t be saved. Check your free space and try again."
            }
            sazumi_busy = false
        }
    }
    if (sazumi_restoring) {
        RestoreForm({ sazumi_restoring = false }, null) { sazumi_nav.home() }
        return
    }
    val sazumi_at = sazumi_last?.toLongOrNull()
    Page("Back up your chats", { sazumi_nav.back() }, sazumi_cards = true, sazumi_head = {
        FileHead(
            Icons.sazumi_save, if (sazumi_busy) "Saving…" else if (sazumi_at != null) "Backup saved" else "No backup yet",
            if (sazumi_at != null) "${dayOf(sazumi_at)}, ${hourOf(sazumi_at)}" else "",
        )
    }) {
        FileNote("Your chats live only on this phone. Save a locked file to move them to a new one.")
        PasswordCard(sazumi_password, "At least 8 characters", "Keep it somewhere safe. Without it nobody can open the file, not even us.") {
            if (!sazumi_busy) sazumi_password = it
        }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, sazumi_size = 14, sazumi_weight = 600, sazumi_color = sazumi_wine)
        Spacer(Modifier.weight(1f))
        MainButton("Save backup file", sazumi_ready = sazumi_password.length >= 8 && !sazumi_busy) { sazumi_picker.launch("chatto-backup.chatto") }
        SoftButton("Restore from a file", sazumi_color = sazumi_berry, sazumi_fill = Color.White) { if (!sazumi_busy) sazumi_restoring = true }
    }
}

@Composable
private fun FileHead(sazumi_icon: ImageVector, sazumi_title: String, sazumi_text: String) = Head {
    Box(Modifier.size(84.dp).background(Color.White, CircleShape), Alignment.Center) { Glyph(sazumi_icon, 40.dp, sazumi_color = sazumi_berry) }
    Txt(sazumi_title, Modifier.padding(top = 12.dp), 22, 800, sazumi_spacing = -.02f, sazumi_align = TextAlign.Center, sazumi_lines = 2)
    if (sazumi_text.isNotEmpty()) Txt(sazumi_text, Modifier.padding(top = 2.dp), sazumi_weight = 600, sazumi_align = TextAlign.Center)
}

@Composable
private fun FileNote(sazumi_text: String) = Card {
    Row(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(14.dp)) {
        Glyph(Icons.sazumi_chats, 22.dp, sazumi_color = sazumi_berry)
        Column(Modifier.weight(1f)) {
            Txt("Chats, contacts and photos", sazumi_weight = 700)
            Txt(sazumi_text, Modifier.padding(top = 2.dp), 14, sazumi_color = sazumi_quiet)
        }
    }
}

@Composable
private fun PasswordCard(sazumi_password: String, sazumi_hint: String, sazumi_text: String, sazumi_change: (String) -> Unit) = Card {
    Txt("Backup password", Modifier.padding(top = 14.dp, bottom = 8.dp), sazumi_weight = 700)
    Field(
        sazumi_password, sazumi_hint, Modifier.fillMaxWidth(), "Backup password",
        sazumi_keyboard = sazumi_password_keys, sazumi_mask = PasswordVisualTransformation(), sazumi_change = sazumi_change,
    )
    if (sazumi_text.isNotEmpty()) Txt(sazumi_text, Modifier.padding(top = 10.dp), 14, sazumi_color = sazumi_soft)
    Spacer(Modifier.height(14.dp))
}

@Composable
fun RestoreScreen() {
    val sazumi_engine = LocalEngine.current
    RestoreForm(null, { sazumi_engine.enter() }) {}
}

private fun nameOf(sazumi_context: Context, sazumi_uri: Uri): String = runCatching {
    sazumi_context.contentResolver.query(sazumi_uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
}.getOrNull() ?: "Backup file"

@Composable
private fun RestoreForm(sazumi_back: (() -> Unit)?, sazumi_enter: (suspend () -> Unit)?, sazumi_done: () -> Unit) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_scope = rememberCoroutineScope()
    var sazumi_uri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var sazumi_password by remember { mutableStateOf("") }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) {
            sazumi_uri = it
            sazumi_problem = ""
        }
    }
    val sazumi_name = remember(sazumi_uri) { sazumi_uri?.let { nameOf(sazumi_context, it) } ?: "Choose backup file" }

    fun run(sazumi_restore: Boolean) {
        if (sazumi_busy) return
        sazumi_busy = true
        sazumi_problem = ""
        sazumi_scope.launch {
            try {
                val sazumi_source = sazumi_uri
                if (sazumi_restore && sazumi_source != null) {
                    val sazumi_stream = withContext(Dispatchers.IO) { sazumi_context.contentResolver.openInputStream(sazumi_source) }
                        ?: throw IOException()
                    try {
                        sazumi_stream.use { sazumi_engine.restore(it, sazumi_password) }
                    } catch (sazumi_error: OtherAccount) {
                        sazumi_problem = "This backup belongs to another account."
                    } catch (sazumi_error: CancellationException) {
                        throw sazumi_error
                    } catch (sazumi_error: Exception) {
                        sazumi_problem = "Wrong password, or the file is damaged. Nothing was changed."
                    }
                }
                if (sazumi_problem.isEmpty()) {
                    sazumi_enter?.invoke()
                    sazumi_done()
                }
            } catch (sazumi_error: CancellationException) {
                throw sazumi_error
            } catch (sazumi_error: Exception) {
                sazumi_problem = explain(sazumi_error)
            }
            sazumi_busy = false
        }
    }

    if (sazumi_back != null) androidx.activity.compose.BackHandler(onBack = sazumi_back)
    Page("Restore your chats", sazumi_back, sazumi_cards = true, sazumi_head = {
        Box(Modifier.background(sazumi_top).tap("Choose backup file") { if (!sazumi_busy) sazumi_picker.launch(arrayOf("*/*")) }) {
            FileHead(Icons.sazumi_load, sazumi_name, "")
        }
    }) {
        FileNote("New phone? Choose the backup file from your old one.")
        PasswordCard(sazumi_password, "The one you made for this file", "") { if (!sazumi_busy) sazumi_password = it }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, sazumi_size = 14, sazumi_weight = 600, sazumi_color = sazumi_wine)
        Spacer(Modifier.weight(1f))
        MainButton(if (sazumi_busy) "Please wait…" else "Restore chats", sazumi_ready = !sazumi_busy && sazumi_uri != null && sazumi_password.length >= 8) {
            run(true)
        }
        if (sazumi_enter != null) {
            SoftButton("Start without old chats", sazumi_color = sazumi_berry, sazumi_fill = Color.White) { run(false) }
        }
    }
}
