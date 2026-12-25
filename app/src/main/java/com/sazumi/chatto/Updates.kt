package com.sazumi.chatto

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val sazumi_releases = "https://github.com/SazumiVicky/Chatto/releases"
private val sazumi_release_rule = Regex("/releases/tag/(v[0-9.]+-build\\.(\\d{1,9})\\.\\d+)$")

fun releaseOf(sazumi_link: String): Pair<String, Int>? =
    sazumi_release_rule.find(sazumi_link)?.let { it.groupValues[1] to it.groupValues[2].toInt() }

data class Update(val sazumi_tag: String, val sazumi_progress: Int = -1, val sazumi_problem: String = "")

class Updates(private val sazumi_app: Application) {
    private var sazumi_checked = 0L
    val sazumi_found = MutableStateFlow<Update?>(null)

    suspend fun checkSometimes() {
        val sazumi_time = SystemClock.elapsedRealtime()
        if (sazumi_checked != 0L && sazumi_time - sazumi_checked < 3_600_000) return
        check()
        sazumi_checked = sazumi_time
    }

    suspend fun check(): Boolean = withContext(Dispatchers.IO) {
        val sazumi_link = open("$sazumi_releases/latest") { sazumi_connection ->
            sazumi_connection.instanceFollowRedirects = false
            if (sazumi_connection.responseCode !in 300..399) throw IOException("No release")
            sazumi_connection.getHeaderField("Location").orEmpty()
        }
        val sazumi_release = releaseOf(sazumi_link)
        if (sazumi_release == null || sazumi_release.second <= BuildConfig.VERSION_CODE) return@withContext false
        sazumi_found.update { if (it?.sazumi_tag == sazumi_release.first) it else Update(sazumi_release.first) }
        true
    }

    private fun <T> open(sazumi_link: String, sazumi_use: (HttpURLConnection) -> T): T {
        val sazumi_connection = URL(sazumi_link).openConnection() as HttpURLConnection
        sazumi_connection.connectTimeout = 15_000
        sazumi_connection.readTimeout = 30_000
        return try {
            sazumi_use(sazumi_connection)
        } finally {
            sazumi_connection.disconnect()
        }
    }

    suspend fun install() = withContext(Dispatchers.IO) {
        val sazumi_update = sazumi_found.value ?: return@withContext
        if (sazumi_update.sazumi_progress >= 0) return@withContext
        val sazumi_tag = sazumi_update.sazumi_tag
        val sazumi_folder = File(sazumi_app.cacheDir, "update").apply { mkdirs() }
        val sazumi_file = File(sazumi_folder, "$sazumi_tag.apk")
        sazumi_found.value = Update(sazumi_tag, 0)
        try {
            if (!sazumi_file.exists()) {
                sazumi_folder.listFiles().orEmpty().forEach { it.delete() }
                val sazumi_draft = File(sazumi_folder, "draft")
                download(sazumi_tag, sazumi_draft)
                if (!newer(sazumi_draft)) throw IOException("Damaged file")
                if (!sazumi_draft.renameTo(sazumi_file)) throw IOException("No space")
            }
            sazumi_app.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        FileProvider.getUriForFile(sazumi_app, "com.sazumi.chatto.files", sazumi_file),
                        "application/vnd.android.package-archive",
                    )
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            sazumi_found.value = Update(sazumi_tag)
        } catch (sazumi_error: CancellationException) {
            sazumi_found.value = Update(sazumi_tag)
            throw sazumi_error
        } catch (sazumi_error: Exception) {
            sazumi_found.value = Update(sazumi_tag, sazumi_problem = "The update didn’t download. Check your connection and try again.")
        }
    }

    private fun download(sazumi_tag: String, sazumi_target: File) = open("$sazumi_releases/download/$sazumi_tag/Chatto.apk") { sazumi_connection ->
        if (sazumi_connection.responseCode != 200) throw IOException("No file")
        val sazumi_total = sazumi_connection.contentLengthLong
        val sazumi_buffer = ByteArray(65_536)
        var sazumi_done = 0L
        sazumi_connection.inputStream.use { sazumi_in ->
            sazumi_target.outputStream().use { sazumi_out ->
                while (true) {
                    val sazumi_count = sazumi_in.read(sazumi_buffer)
                    if (sazumi_count < 0) break
                    sazumi_out.write(sazumi_buffer, 0, sazumi_count)
                    sazumi_done += sazumi_count
                    if (sazumi_total > 0) sazumi_found.value = Update(sazumi_tag, (sazumi_done * 100 / sazumi_total).toInt().coerceIn(0, 100))
                }
            }
        }
        if (sazumi_total > 0 && sazumi_done != sazumi_total) throw IOException("Cut off")
    }

    private fun newer(sazumi_file: File): Boolean {
        val sazumi_info = sazumi_app.packageManager.getPackageArchiveInfo(sazumi_file.path, 0) ?: return false
        return sazumi_info.packageName == sazumi_app.packageName &&
            PackageInfoCompat.getLongVersionCode(sazumi_info) > BuildConfig.VERSION_CODE
    }
}

@Composable
fun UpdateCard(sazumi_modifier: Modifier = Modifier) {
    val sazumi_engine = LocalEngine.current
    val sazumi_update by sazumi_engine.sazumi_updates.sazumi_found.collectAsStateWithLifecycle()
    val sazumi_shown = sazumi_update ?: return
    val sazumi_busy = sazumi_shown.sazumi_progress >= 0
    Row(
        sazumi_modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(sazumi_cream).padding(16.dp, 12.dp, 12.dp, 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt("Update available", sazumi_weight = 800)
            Txt(
                sazumi_shown.sazumi_problem.ifEmpty { "Your chats stay on this phone." },
                sazumi_size = 14, sazumi_color = if (sazumi_shown.sazumi_problem.isEmpty()) sazumi_soft else sazumi_wine,
            )
        }
        Box(
            Modifier.tap(sazumi_enabled = !sazumi_busy) { sazumi_engine.act { sazumi_engine.sazumi_updates.install() } }
                .clip(RoundedCornerShape(24.dp)).background(if (sazumi_busy) sazumi_idle else sazumi_berry)
                .heightIn(min = 48.dp).padding(horizontal = 18.dp),
            Alignment.Center,
        ) {
            Txt(
                if (sazumi_busy) "${sazumi_shown.sazumi_progress}%" else "Update",
                sazumi_weight = 800, sazumi_color = if (sazumi_busy) sazumi_soft else Color.White, sazumi_lines = 1,
            )
        }
    }
}
