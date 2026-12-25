package com.sazumi.chatto

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val sazumi_night = Color(0xFF061A28)
private val sazumi_mist = Color(0x33FFFFFF)

@Composable
fun MediaPreview(sazumi_uri: Uri, sazumi_close: () -> Unit, sazumi_send: (Boolean) -> Unit) {
    val sazumi_context = LocalContext.current
    val sazumi_video = remember(sazumi_uri) { Media.isVideo(sazumi_context, sazumi_uri) }
    var sazumi_once by rememberSaveable { mutableStateOf(false) }
    val sazumi_fill by animateColorAsState(if (sazumi_once) sazumi_coral else sazumi_mist, tween(200), label = "once")
    val sazumi_ink = if (sazumi_once) sazumi_plum else Color.White
    BackHandler(onBack = sazumi_close)
    Column(Modifier.fillMaxSize().background(sazumi_night).block().safeDrawingPadding()) {
        IconButton(Icons.sazumi_close, "Cancel", Modifier.padding(6.dp), sazumi_color = Color.White, sazumi_action = sazumi_close)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), Alignment.Center) {
            if (sazumi_video) {
                Movie({ it.setDataSource(sazumi_context, sazumi_uri) }, Modifier.fillMaxSize())
            } else {
                AsyncImage(sazumi_uri, "Photo to send", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        Txt(
            if (sazumi_once) "It can be opened one time, then it’s gone." else " ",
            Modifier.fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 0.dp), 14, 600, Color(0xFFD3E6EF), sazumi_align = TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 18.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(
                Modifier.tap("View once", sazumi_role = Role.Switch, sazumi_state = if (sazumi_once) "On" else "Off") { sazumi_once = !sazumi_once }
                    .clip(RoundedCornerShape(26.dp)).background(sazumi_fill).heightIn(min = 52.dp).padding(horizontal = 18.dp),
                Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
            ) {
                Glyph(Icons.sazumi_once, 24.dp, sazumi_color = sazumi_ink)
                Txt("View once", sazumi_weight = 700, sazumi_color = sazumi_ink, sazumi_lines = 1)
            }
            Box(
                Modifier.size(56.dp).tap("Send") { sazumi_send(sazumi_once) }.clip(CircleShape).background(sazumi_berry),
                Alignment.Center,
            ) { Glyph(Icons.sazumi_send, 27.dp, sazumi_color = Color.White) }
        }
    }
}

@Composable
fun MediaViewer(sazumi_message: Message, sazumi_close: () -> Unit) {
    val sazumi_engine = LocalEngine.current
    val sazumi_info = remember(sazumi_message.sazumi_file) { decodeInfo(sazumi_message.sazumi_file) }
    BackHandler(onBack = sazumi_close)
    Box(Modifier.fillMaxSize().background(sazumi_night).block().safeDrawingPadding(), Alignment.Center) {
        if (sazumi_info != null && sazumi_message.sazumi_video) {
            Movie({ it.setDataSource(MemorySource(sazumi_engine.plainOf(sazumi_info))) }, Modifier.fillMaxSize())
        } else {
            AsyncImage(sazumi_info, "Photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        IconButton(Icons.sazumi_close, "Close", Modifier.align(Alignment.TopEnd).padding(6.dp), sazumi_color = Color.White, sazumi_action = sazumi_close)
    }
}

@Composable
fun OnceViewer(sazumi_message: Message, sazumi_close: () -> Unit) {
    val sazumi_engine = LocalEngine.current
    val sazumi_activity = LocalActivity.current
    var sazumi_plain by remember { mutableStateOf<ByteArray?>(null) }
    var sazumi_failed by remember { mutableStateOf(false) }
    BackHandler(onBack = sazumi_close)
    DisposableEffect(Unit) {
        val sazumi_turn = sazumi_activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        sazumi_activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        sazumi_activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose {
            sazumi_plain = null
            sazumi_activity?.requestedOrientation = sazumi_turn
            sazumi_activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { sazumi_close() } }
    LaunchedEffect(Unit) {
        repeat(3) { withFrameNanos {} }
        val sazumi_opened = sazumi_engine.openOnce(sazumi_message.sazumi_id)
        if (sazumi_opened == null) sazumi_failed = true else sazumi_plain = sazumi_opened
    }
    Column(Modifier.fillMaxSize().background(sazumi_night).block().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Icons.sazumi_close, "Close", sazumi_color = Color.White, sazumi_action = sazumi_close)
            Row(
                Modifier.weight(1f).padding(end = 48.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
            ) {
                Glyph(Icons.sazumi_once, 22.dp, sazumi_color = sazumi_coral)
                Txt("View once", sazumi_weight = 700, sazumi_color = Color.White, sazumi_lines = 1)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), Alignment.Center) {
            val sazumi_bytes = sazumi_plain
            when {
                sazumi_failed -> Txt("This can’t be opened anymore.", sazumi_weight = 600, sazumi_color = Color.White, sazumi_align = TextAlign.Center)
                sazumi_bytes == null -> Txt("Opening…", sazumi_weight = 600, sazumi_color = Color.White)
                sazumi_message.sazumi_video -> Movie({ it.setDataSource(MemorySource(sazumi_bytes)) }, Modifier.fillMaxSize())
                else -> {
                    val sazumi_picture by produceState<Bitmap?>(null, sazumi_bytes) {
                        value = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(sazumi_bytes, 0, sazumi_bytes.size) }
                    }
                    sazumi_picture?.let { Image(it.asImageBitmap(), "Photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                }
            }
        }
        Txt(
            "It disappears when you close it.",
            Modifier.fillMaxWidth().padding(20.dp, 14.dp, 20.dp, 18.dp), 14, 600, Color(0xFFD3E6EF), sazumi_align = TextAlign.Center,
        )
    }
}

@Composable
private fun Modifier.block() = clickable(remember { MutableInteractionSource() }, null, onClick = {})

@Composable
private fun Movie(sazumi_open: (MediaPlayer) -> Unit, sazumi_modifier: Modifier) {
    val sazumi_player = remember { MediaPlayer() }
    var sazumi_ratio by remember { mutableFloatStateOf(0f) }
    var sazumi_playing by remember { mutableStateOf(false) }
    var sazumi_failed by remember { mutableStateOf(false) }
    var sazumi_progress by remember { mutableFloatStateOf(0f) }

    fun play(sazumi_on: Boolean) {
        if (sazumi_ratio == 0f) return
        sazumi_playing = sazumi_on
        runCatching { if (sazumi_on) sazumi_player.start() else sazumi_player.pause() }
    }

    LaunchedEffect(Unit) {
        val sazumi_ready = withContext(Dispatchers.IO) {
            runCatching {
                sazumi_player.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
                )
                sazumi_open(sazumi_player)
                sazumi_player.prepare()
                sazumi_player.videoWidth > 0 && sazumi_player.videoHeight > 0
            }.getOrDefault(false)
        }
        if (!sazumi_ready) {
            sazumi_failed = true
            return@LaunchedEffect
        }
        sazumi_ratio = sazumi_player.videoWidth.toFloat() / sazumi_player.videoHeight
        sazumi_player.setOnCompletionListener {
            sazumi_playing = false
            sazumi_progress = 0f
        }
        play(true)
        while (true) {
            if (sazumi_playing) sazumi_progress = sazumi_player.currentPosition.toFloat() / sazumi_player.duration.coerceAtLeast(1)
            delay(50)
        }
    }
    DisposableEffect(Unit) { onDispose { sazumi_player.release() } }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { play(false) } }

    Box(sazumi_modifier, Alignment.Center) {
        if (sazumi_failed) Txt("This video can’t be played.", sazumi_weight = 600, sazumi_color = Color.White, sazumi_align = TextAlign.Center)
        if (sazumi_ratio > 0f) {
            Box(
                Modifier.aspectRatio(sazumi_ratio).clip(RoundedCornerShape(14.dp))
                    .clickable(remember { MutableInteractionSource() }, null, onClickLabel = if (sazumi_playing) "Pause" else "Play") { play(!sazumi_playing) },
                Alignment.Center,
            ) {
                AndroidView(
                    {
                        TextureView(it).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                                    runCatching { sazumi_player.setSurface(Surface(surface)) }
                                }

                                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                    runCatching { sazumi_player.setSurface(null) }
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                            }
                        }
                    },
                    Modifier.fillMaxSize(),
                )
                if (!sazumi_playing) PlayDisc()
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(sazumi_mist))
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(sazumi_progress.coerceIn(0f, 1f)).height(4.dp).background(sazumi_coral))
            }
        }
    }
}

@Composable
fun PlayDisc() = Box(Modifier.size(58.dp).background(Color(0x990B2E45), CircleShape), Alignment.Center) {
    Glyph(Icons.sazumi_play, 28.dp, sazumi_color = Color.White)
}
