package com.sazumi.chatto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.AudioAttributes
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.sqrt

class Picture(val sazumi_bytes: ByteArray, val sazumi_width: Int, val sazumi_height: Int)

class Voice(val sazumi_bytes: ByteArray, val sazumi_seconds: Int, val sazumi_wave: List<Int>)

object Media {
    fun compress(sazumi_context: Context, sazumi_uri: Uri, sazumi_longest: Int): Picture? = runCatching {
        val sazumi_bitmap = load(sazumi_context, sazumi_uri, sazumi_longest) ?: return null
        encode(sazumi_bitmap)
    }.getOrNull()

    fun face(sazumi_context: Context, sazumi_uri: Uri): ByteArray? = runCatching {
        val sazumi_bitmap = load(sazumi_context, sazumi_uri, 1024) ?: return null
        val sazumi_side = minOf(sazumi_bitmap.width, sazumi_bitmap.height)
        val sazumi_square = Bitmap.createBitmap(
            sazumi_bitmap, (sazumi_bitmap.width - sazumi_side) / 2, (sazumi_bitmap.height - sazumi_side) / 2, sazumi_side, sazumi_side,
        )
        encode(Bitmap.createScaledBitmap(sazumi_square, 512, 512, true)).sazumi_bytes
    }.getOrNull()

    private fun encode(sazumi_bitmap: Bitmap): Picture {
        val sazumi_out = ByteArrayOutputStream()
        sazumi_bitmap.compress(Bitmap.CompressFormat.JPEG, 80, sazumi_out)
        return Picture(sazumi_out.toByteArray(), sazumi_bitmap.width, sazumi_bitmap.height)
    }

    fun load(sazumi_context: Context, sazumi_uri: Uri, sazumi_longest: Int): Bitmap? {
        val sazumi_resolver = sazumi_context.contentResolver
        val sazumi_options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        sazumi_resolver.openInputStream(sazumi_uri)?.use { BitmapFactory.decodeStream(it, null, sazumi_options) }
        val sazumi_size = maxOf(sazumi_options.outWidth, sazumi_options.outHeight)
        if (sazumi_size <= 0) return null
        sazumi_options.inJustDecodeBounds = false
        sazumi_options.inSampleSize = 1
        while (sazumi_size / (sazumi_options.inSampleSize * 2) >= sazumi_longest) sazumi_options.inSampleSize *= 2
        val sazumi_raw = sazumi_resolver.openInputStream(sazumi_uri)
            ?.use { BitmapFactory.decodeStream(it, null, sazumi_options) } ?: return null
        val sazumi_exif = sazumi_resolver.openInputStream(sazumi_uri)?.use { ExifInterface(it) }
        val sazumi_scale = minOf(1f, sazumi_longest.toFloat() / maxOf(sazumi_raw.width, sazumi_raw.height))
        val sazumi_matrix = Matrix().apply {
            postScale(sazumi_scale, sazumi_scale)
            if (sazumi_exif?.isFlipped == true) postScale(-1f, 1f)
            postRotate((sazumi_exif?.rotationDegrees ?: 0).toFloat())
        }
        return Bitmap.createBitmap(sazumi_raw, 0, 0, sazumi_raw.width, sazumi_raw.height, sazumi_matrix, true)
    }
}

class Recorder(private val sazumi_context: Context) {
    private var sazumi_recorder: MediaRecorder? = null
    private var sazumi_file: File? = null
    private var sazumi_started = 0L
    private val sazumi_levels = ArrayList<Int>()

    fun start(): Boolean = runCatching {
        val sazumi_target = File(sazumi_context.cacheDir, "${UUID.randomUUID()}.m4a")
        sazumi_file = sazumi_target
        sazumi_levels.clear()
        @Suppress("DEPRECATION")
        val sazumi_new = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(sazumi_context) else MediaRecorder()
        sazumi_recorder = sazumi_new
        sazumi_new.setAudioSource(MediaRecorder.AudioSource.MIC)
        sazumi_new.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        sazumi_new.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        sazumi_new.setAudioChannels(1)
        sazumi_new.setAudioSamplingRate(44_100)
        sazumi_new.setAudioEncodingBitRate(32_000)
        sazumi_new.setOutputFile(sazumi_target)
        sazumi_new.prepare()
        sazumi_new.start()
        sazumi_started = SystemClock.elapsedRealtime()
    }.onFailure { cancel() }.isSuccess

    fun sample(): Int {
        sazumi_levels += runCatching { sazumi_recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return ((SystemClock.elapsedRealtime() - sazumi_started) / 1000).toInt()
    }

    fun finish(): Voice? {
        val sazumi_length = SystemClock.elapsedRealtime() - sazumi_started
        val sazumi_target = sazumi_file
        val sazumi_stopped = runCatching { sazumi_recorder?.stop() }.isSuccess
        val sazumi_bytes = if (sazumi_stopped && sazumi_length >= 700) runCatching { sazumi_target?.readBytes() }.getOrNull() else null
        cancel()
        if (sazumi_bytes == null || sazumi_bytes.isEmpty()) return null
        return Voice(sazumi_bytes, ((sazumi_length + 500) / 1000).toInt().coerceAtLeast(1), wave(sazumi_levels))
    }

    fun cancel() {
        runCatching { sazumi_recorder?.release() }
        sazumi_recorder = null
        sazumi_file?.delete()
        sazumi_file = null
    }

    private fun wave(sazumi_all: List<Int>): List<Int> {
        if (sazumi_all.isEmpty()) return List(22) { 6 }
        val sazumi_bars = List(22) { sazumi_index ->
            val sazumi_from = sazumi_index * sazumi_all.size / 22
            val sazumi_to = maxOf(sazumi_from + 1, (sazumi_index + 1) * sazumi_all.size / 22)
            sazumi_all.subList(sazumi_from, minOf(sazumi_to, sazumi_all.size)).max()
        }
        val sazumi_top = sazumi_bars.max().coerceAtLeast(1)
        return sazumi_bars.map { 6 + (22 * sqrt(it.toFloat() / sazumi_top)).toInt() }
    }
}

private class MemorySource(private val sazumi_bytes: ByteArray) : MediaDataSource() {
    override fun readAt(sazumi_position: Long, sazumi_buffer: ByteArray, sazumi_offset: Int, sazumi_size: Int): Int {
        if (sazumi_position >= sazumi_bytes.size) return -1
        val sazumi_count = minOf(sazumi_size, sazumi_bytes.size - sazumi_position.toInt())
        System.arraycopy(sazumi_bytes, sazumi_position.toInt(), sazumi_buffer, sazumi_offset, sazumi_count)
        return sazumi_count
    }

    override fun getSize() = sazumi_bytes.size.toLong()

    override fun close() = Unit
}

class VoicePlayer(
    private val sazumi_engine: Engine,
    private val sazumi_scope: CoroutineScope,
    private val sazumi_failed: () -> Unit,
) {
    private var sazumi_player: MediaPlayer? = null
    private var sazumi_job: Job? = null
    var sazumi_message by mutableStateOf("")
        private set
    var sazumi_playing by mutableStateOf(false)
        private set
    var sazumi_progress by mutableFloatStateOf(0f)
        private set

    fun toggle(sazumi_target: Message) {
        val sazumi_current = sazumi_player
        if (sazumi_message == sazumi_target.sazumi_id && sazumi_current != null) {
            if (sazumi_playing) {
                sazumi_current.pause()
                sazumi_playing = false
            } else {
                sazumi_current.start()
                follow(sazumi_current)
            }
            return
        }
        stop()
        val sazumi_info = decodeInfo(sazumi_target.sazumi_file) ?: return
        sazumi_message = sazumi_target.sazumi_id
        sazumi_job = sazumi_scope.launch {
            val sazumi_new = withContext(Dispatchers.IO) {
                val sazumi_made = MediaPlayer()
                runCatching {
                    sazumi_made.setAudioAttributes(
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                    )
                    sazumi_made.setDataSource(MemorySource(sazumi_engine.plainOf(sazumi_info)))
                    sazumi_made.prepare()
                }.onFailure { sazumi_made.release() }.map { sazumi_made }.getOrNull()
            }
            if (sazumi_new == null) {
                sazumi_message = ""
                sazumi_failed()
                return@launch
            }
            sazumi_player = sazumi_new
            sazumi_new.setOnCompletionListener { stop() }
            sazumi_new.start()
            follow(sazumi_new)
        }
    }

    private fun follow(sazumi_current: MediaPlayer) {
        sazumi_playing = true
        sazumi_job = sazumi_scope.launch {
            while (sazumi_playing && sazumi_player === sazumi_current) {
                sazumi_progress = sazumi_current.currentPosition.toFloat() / sazumi_current.duration.coerceAtLeast(1)
                delay(50)
            }
        }
    }

    fun stop() {
        sazumi_job?.cancel()
        sazumi_player?.release()
        sazumi_player = null
        sazumi_playing = false
        sazumi_progress = 0f
        sazumi_message = ""
    }
}
