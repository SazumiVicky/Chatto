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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    Page("Back up your chats", { sazumi_nav.back() }, "Your chats live only on this phone. Save a locked file to move them to a new one.") {
        Row(
            Modifier.padding(top = 22.dp).fillMaxWidth().background(sazumi_cream, RoundedCornerShape(28.dp)).padding(20.dp, 22.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
        ) {
            Glyph(Icons.sazumi_save, 40.dp)
            Column(Modifier.weight(1f)) {
                val sazumi_at = sazumi_last?.toLongOrNull()
                Txt(if (sazumi_busy) "Saving…" else if (sazumi_at != null) "Backup saved" else "No backup yet", sazumi_size = 18, sazumi_weight = 800)
                Txt(
                    if (sazumi_at != null) "${dayOf(sazumi_at)}, ${hourOf(sazumi_at)}" else "Chats, contacts and photos",
                    sazumi_size = 15, sazumi_color = Color(0xFF6B4A58),
                )
            }
        }
        Txt("Backup password", Modifier.padding(top = 24.dp), sazumi_weight = 700)
        Field(
            sazumi_password, "At least 8 characters", Modifier.fillMaxWidth().padding(top = 8.dp), "Backup password",
            sazumi_keyboard = sazumi_password_keys, sazumi_mask = PasswordVisualTransformation(),
        ) { if (!sazumi_busy) sazumi_password = it }
        Txt("Keep it somewhere safe. Without it nobody can open the file, not even us.", Modifier.padding(top = 10.dp), 14, sazumi_color = sazumi_soft)
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(top = 12.dp), 15, 700, sazumi_wine)
        Spacer(Modifier.weight(1f))
        MainButton("Save backup file", Modifier.padding(top = 24.dp), sazumi_ready = sazumi_password.length >= 8 && !sazumi_busy) { sazumi_picker.launch("chatto-backup.chatto") }
        Box(Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 48.dp).tap { if (!sazumi_busy) sazumi_restoring = true }, Alignment.Center) {
            Txt("Restore from a file", sazumi_weight = 700)
        }
    }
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
    Page("Restore your chats", sazumi_back, "New phone? Choose the backup file from your old one.") {
        Column(
            Modifier.padding(top = 22.dp).fillMaxWidth().tap("Choose backup file") { if (!sazumi_busy) sazumi_picker.launch(arrayOf("*/*")) }
                .clip(RoundedCornerShape(28.dp)).background(sazumi_cream).heightIn(min = 180.dp).padding(16.dp),
            Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            Glyph(Icons.sazumi_load, 42.dp)
            Txt(sazumi_name, Modifier.widthIn(max = 300.dp), 18, 800, sazumi_lines = 1)
            Txt("Chats, contacts and photos", sazumi_size = 15, sazumi_color = Color(0xFF6B4A58), sazumi_align = TextAlign.Center)
        }
        Txt("Backup password", Modifier.padding(top = 24.dp), sazumi_weight = 700)
        Field(
            sazumi_password, "The one you made for this file", Modifier.fillMaxWidth().padding(top = 8.dp), "Backup password",
            sazumi_keyboard = sazumi_password_keys, sazumi_mask = PasswordVisualTransformation(),
        ) { if (!sazumi_busy) sazumi_password = it }
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(top = 12.dp), 15, 700, sazumi_wine)
        Spacer(Modifier.weight(1f))
        MainButton(if (sazumi_busy) "Please wait…" else "Restore chats", Modifier.padding(top = 24.dp), sazumi_ready = !sazumi_busy && sazumi_uri != null && sazumi_password.length >= 8) {
            run(true)
        }
        if (sazumi_enter != null) {
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 48.dp).tap(sazumi_enabled = !sazumi_busy) { run(false) }, Alignment.Center) {
                Txt("Start without old chats", sazumi_weight = 700)
            }
        }
    }
}
