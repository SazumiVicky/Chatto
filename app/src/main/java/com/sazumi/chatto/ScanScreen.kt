@file:Suppress("DEPRECATION")

package com.sazumi.chatto

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.net.Uri
import android.provider.Settings
import android.view.TextureView
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.signal.libsignal.protocol.fingerprint.Fingerprint
import java.util.concurrent.Executors
import kotlin.math.abs

private enum class Scan { Closed, Looking, Checking, Same, Different }

private val sazumi_dark = Color(0xFF3F2E2C)
private val sazumi_veil = Color(0xB3281A17)
private val sazumi_work = Executors.newSingleThreadExecutor()

private fun work(sazumi_task: () -> Unit) = sazumi_work.execute { runCatching(sazumi_task) }

private class Lens(private val sazumi_failed: () -> Unit, private val sazumi_found: (String) -> Boolean) : TextureView.SurfaceTextureListener {
    var sazumi_flash by mutableStateOf(false)
    private var sazumi_view: TextureView? = null
    private var sazumi_on = true
    private var sazumi_camera: Camera? = null
    private var sazumi_wide = 0
    private var sazumi_tall = 0

    fun view(sazumi_context: Context) = TextureView(sazumi_context).also {
        sazumi_view = it
        it.surfaceTextureListener = this
    }

    fun open() {
        val sazumi_screen = sazumi_view ?: return
        val sazumi_surface = sazumi_screen.surfaceTexture ?: return
        if (!sazumi_on) return
        val sazumi_turn = (sazumi_screen.display?.rotation ?: 0) * 90
        work {
            if (sazumi_camera == null) runCatching { start(sazumi_screen, sazumi_surface, sazumi_turn) }.onFailure {
                stop()
                sazumi_screen.post(sazumi_failed)
            }
        }
    }

    private fun start(sazumi_screen: TextureView, sazumi_surface: SurfaceTexture, sazumi_turn: Int) {
        val sazumi_info = Camera.CameraInfo()
        val sazumi_back = (0 until Camera.getNumberOfCameras()).first {
            Camera.getCameraInfo(it, sazumi_info)
            sazumi_info.facing == Camera.CameraInfo.CAMERA_FACING_BACK
        }
        val sazumi_opened = Camera.open(sazumi_back)
        sazumi_camera = sazumi_opened
        val sazumi_angle = (sazumi_info.orientation - sazumi_turn + 360) % 360
        sazumi_opened.setDisplayOrientation(sazumi_angle)
        val sazumi_options = sazumi_opened.parameters
        val sazumi_sizes = sazumi_options.supportedPreviewSizes
        val sazumi_size = sazumi_sizes.filter { it.width * it.height <= 1280 * 960 }.maxByOrNull { it.width * it.height }
            ?: sazumi_sizes.minBy { it.width * it.height }
        sazumi_options.setPreviewSize(sazumi_size.width, sazumi_size.height)
        listOf(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE, Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO, Camera.Parameters.FOCUS_MODE_AUTO)
            .firstOrNull { it in sazumi_options.supportedFocusModes.orEmpty() }?.let { sazumi_options.focusMode = it }
        val sazumi_lamp = Camera.Parameters.FLASH_MODE_TORCH in sazumi_options.supportedFlashModes.orEmpty()
        sazumi_opened.parameters = sazumi_options
        sazumi_opened.setPreviewTexture(sazumi_surface)
        sazumi_opened.startPreview()
        read(sazumi_screen, sazumi_opened, sazumi_size.width, sazumi_size.height)
        sazumi_screen.post {
            sazumi_flash = sazumi_lamp
            sazumi_wide = if (sazumi_angle % 180 == 0) sazumi_size.width else sazumi_size.height
            sazumi_tall = if (sazumi_angle % 180 == 0) sazumi_size.height else sazumi_size.width
            fit(sazumi_screen)
        }
    }

    private fun read(sazumi_screen: TextureView, sazumi_source: Camera, sazumi_width: Int, sazumi_height: Int) {
        sazumi_source.setOneShotPreviewCallback { sazumi_bytes, _ ->
            work {
                if (sazumi_camera === sazumi_source) {
                    val sazumi_text = runCatching {
                        val sazumi_light = PlanarYUVLuminanceSource(
                            sazumi_bytes, sazumi_width, sazumi_height, 0, 0, sazumi_width, sazumi_height, false,
                        )
                        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(sazumi_light)), mapOf(DecodeHintType.TRY_HARDER to true)).text
                    }.getOrNull()
                    if (sazumi_text == null) read(sazumi_screen, sazumi_source, sazumi_width, sazumi_height)
                    else sazumi_screen.post {
                        if (sazumi_on && sazumi_found(sazumi_text)) {
                            sazumi_on = false
                            work { sazumi_camera?.stopPreview() }
                        } else {
                            work { if (sazumi_camera === sazumi_source) read(sazumi_screen, sazumi_source, sazumi_width, sazumi_height) }
                        }
                    }
                }
            }
        }
    }

    private fun fit(sazumi_screen: TextureView) {
        if (sazumi_wide == 0 || sazumi_screen.width == 0 || sazumi_screen.height == 0) return
        val sazumi_width = sazumi_screen.width.toFloat()
        val sazumi_height = sazumi_screen.height.toFloat()
        val sazumi_scale = maxOf(sazumi_width / sazumi_wide, sazumi_height / sazumi_tall)
        sazumi_screen.setTransform(Matrix().apply {
            setScale(sazumi_wide * sazumi_scale / sazumi_width, sazumi_tall * sazumi_scale / sazumi_height, sazumi_width / 2, sazumi_height / 2)
        })
    }

    private fun stop() {
        sazumi_camera?.let { sazumi_old ->
            runCatching {
                sazumi_old.setOneShotPreviewCallback(null)
                sazumi_old.stopPreview()
            }
            sazumi_old.release()
        }
        sazumi_camera = null
    }

    fun close() = work { stop() }

    fun again() {
        close()
        sazumi_on = true
        open()
    }

    fun light(sazumi_lit: Boolean) = work {
        sazumi_camera?.let {
            val sazumi_options = it.parameters
            sazumi_options.flashMode = if (sazumi_lit) Camera.Parameters.FLASH_MODE_TORCH else Camera.Parameters.FLASH_MODE_OFF
            it.parameters = sazumi_options
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) = open()

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        sazumi_view?.let(::fit)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        work {
            stop()
            surface.release()
        }
        return false
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

private fun canSee(sazumi_context: Context) =
    sazumi_context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
fun ScanScreen(sazumi_id: String, sazumi_nav: Nav) {
    val sazumi_engine = LocalEngine.current
    val sazumi_context = LocalContext.current
    val sazumi_activity = LocalActivity.current
    val sazumi_haptic = LocalHapticFeedback.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_people by remember { sazumi_engine.sazumi_dao.watchPeople() }.collectAsStateWithLifecycle(emptyList())
    val sazumi_person = sazumi_people.firstOrNull { it.sazumi_id == sazumi_id } ?: Person(sazumi_id)
    var sazumi_code by remember { mutableStateOf<Fingerprint?>(null) }
    var sazumi_note by remember { mutableStateOf("") }
    var sazumi_phase by remember { mutableStateOf(if (canSee(sazumi_context)) Scan.Looking else Scan.Closed) }
    var sazumi_lit by remember { mutableStateOf(false) }
    var sazumi_pressed by remember { mutableStateOf(false) }
    val sazumi_join = remember { Animatable(0f) }
    val sazumi_sweep = remember { Animatable(0f) }
    val sazumi_mark = remember { Animatable(0f) }

    fun check(sazumi_text: String): Boolean {
        val sazumi_mine = sazumi_code ?: return false
        val sazumi_same = runCatching { sazumi_mine.scannableFingerprint.compareTo(toBytes(sazumi_text)) }.getOrNull()
        if (sazumi_same == null) {
            sazumi_note = "That isn’t a Chatto security code for this chat."
            return false
        }
        sazumi_engine.verify(sazumi_id, sazumi_same)
        sazumi_note = ""
        sazumi_lit = false
        sazumi_phase = Scan.Checking
        sazumi_haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        sazumi_scope.launch {
            launch { sazumi_join.animateTo(1f, calm()) }
            sazumi_sweep.animateTo(1f, tween(1100, easing = LinearEasing))
            sazumi_phase = if (sazumi_same) Scan.Same else Scan.Different
            sazumi_haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            sazumi_mark.animateTo(1f, tween(800, easing = LinearEasing))
        }
        return true
    }

    val sazumi_lens = remember { Lens({ sazumi_note = "The camera can’t be opened. Close other camera apps and try again." }, ::check) }
    val sazumi_asker = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) sazumi_phase = Scan.Looking
        else if (sazumi_pressed && sazumi_activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false) {
            sazumi_context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", sazumi_context.packageName, null)))
        }
    }
    LaunchedEffect(Unit) {
        if (sazumi_phase == Scan.Closed) sazumi_asker.launch(Manifest.permission.CAMERA)
        try {
            sazumi_code = sazumi_engine.code(sazumi_id)
            if (sazumi_code == null) sazumi_note = "There is no security code yet. Your friend needs to open Chatto first."
        } catch (sazumi_error: CancellationException) {
            throw sazumi_error
        } catch (sazumi_error: Exception) {
            sazumi_note = explain(sazumi_error)
        }
    }
    LifecycleResumeEffect(Unit) {
        if (sazumi_phase == Scan.Closed && canSee(sazumi_context)) sazumi_phase = Scan.Looking
        sazumi_lens.open()
        onPauseOrDispose {
            sazumi_lit = false
            sazumi_lens.close()
        }
    }
    LightBars(true)

    val sazumi_window = LocalWindowInfo.current.containerSize
    val sazumi_flat = sazumi_window.width > sazumi_window.height
    val sazumi_stage: @Composable (Modifier) -> Unit = { sazumi_modifier ->
        Column(sazumi_modifier.statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().sides().heightIn(min = 56.dp).padding(start = 4.dp, top = 4.dp, end = 8.dp, bottom = 8.dp),
                Arrangement.spacedBy(2.dp), Alignment.CenterVertically,
            ) {
                IconButton(Icons.sazumi_back, "Back", sazumi_color = Color.White) { sazumi_nav.back() }
                Txt("Scan code", Modifier.weight(1f), 20, 800, Color.White, sazumi_spacing = -.02f, sazumi_lines = 1)
                if (sazumi_lens.sazumi_flash && sazumi_phase == Scan.Looking) {
                    IconButton(
                        Icons.sazumi_torch, if (sazumi_lit) "Turn off the light" else "Turn on the light",
                        sazumi_color = if (sazumi_lit) sazumi_coral else Color.White,
                    ) {
                        sazumi_lit = !sazumi_lit
                        sazumi_lens.light(sazumi_lit)
                    }
                }
            }
            Finder(Modifier.weight(1f), sazumi_phase, sazumi_join, sazumi_sweep, sazumi_mark)
        }
    }
    val sazumi_panel: @Composable (Modifier) -> Unit = { sazumi_modifier ->
        Panel(sazumi_modifier, sazumi_phase, sazumi_person, sazumi_note, {
            sazumi_pressed = true
            sazumi_asker.launch(Manifest.permission.CAMERA)
        }, {
            sazumi_scope.launch {
                sazumi_join.snapTo(0f)
                sazumi_sweep.snapTo(0f)
                sazumi_mark.snapTo(0f)
                sazumi_phase = Scan.Looking
                sazumi_lens.again()
            }
        }) { sazumi_nav.back() }
    }
    Box(Modifier.fillMaxSize().clipToBounds().background(sazumi_dark)) {
        if (sazumi_phase != Scan.Closed) AndroidView(sazumi_lens::view, Modifier.fillMaxSize())
        if (sazumi_flat) {
            Row(Modifier.fillMaxSize()) {
                sazumi_stage(Modifier.weight(1f).fillMaxHeight())
                sazumi_panel(
                    Modifier.width(360.dp).fillMaxHeight().background(Color.White, RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                        .statusBarsPadding(),
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                sazumi_stage(Modifier.weight(1f).fillMaxWidth())
                sazumi_panel(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(24.dp, 24.dp)))
            }
        }
    }
}

@Composable
private fun Finder(
    sazumi_modifier: Modifier,
    sazumi_phase: Scan,
    sazumi_join: Animatable<Float, AnimationVector1D>,
    sazumi_sweep: Animatable<Float, AnimationVector1D>,
    sazumi_mark: Animatable<Float, AnimationVector1D>,
) = BoxWithConstraints(sazumi_modifier.fillMaxWidth().zIndex(-1f), BiasAlignment(0f, -.3f)) {
    val sazumi_side = minOf(maxWidth * .68f, maxHeight - 32.dp, 340.dp).coerceAtLeast(80.dp)
    val sazumi_ink by animateColorAsState(
        when (sazumi_phase) {
            Scan.Same -> sazumi_sure
            Scan.Different -> sazumi_wine
            else -> sazumi_coral
        },
        calm(), label = "frame",
    )
    val sazumi_breath = if (sazumi_phase != Scan.Looking) null else rememberInfiniteTransition(label = "breath").animateFloat(
        1f, 1.04f, infiniteRepeatable(tween(1100, easing = sazumi_smooth), RepeatMode.Reverse), label = "breath",
    )
    val sazumi_window = LocalWindowInfo.current.containerSize
    Spacer(Modifier.size(sazumi_side).drawBehind {
        val sazumi_round = 32.dp.toPx()
        val sazumi_far = maxOf(sazumi_window.width, sazumi_window.height).toFloat()
        val sazumi_done = sazumi_mark.value
        drawPath(
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(-sazumi_far, -sazumi_far, size.width + sazumi_far, size.height + sazumi_far))
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(sazumi_round)))
            },
            sazumi_veil,
        )
        drawRoundRect(Color.White, alpha = .94f * (sazumi_done * 4).coerceAtMost(1f), cornerRadius = CornerRadius(sazumi_round))

        val sazumi_arm = 60.dp.toPx() + (size.width / 2 - 60.dp.toPx()).coerceAtLeast(0f) * sazumi_join.value
        val sazumi_corner = Path().apply {
            moveTo(0f, sazumi_arm)
            lineTo(0f, sazumi_round)
            arcTo(Rect(0f, 0f, sazumi_round * 2, sazumi_round * 2), 180f, 90f, false)
            lineTo(sazumi_arm, 0f)
        }
        scale(sazumi_breath?.value ?: 1f) {
            repeat(4) { sazumi_turn ->
                rotate(90f * sazumi_turn) { drawPath(sazumi_corner, sazumi_ink, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)) }
            }
        }

        val sazumi_line_at = sazumi_sweep.value
        if (sazumi_line_at > 0f && sazumi_line_at < 1f) {
            val sazumi_y = 16.dp.toPx() + (size.height - 32.dp.toPx()) * (1f - abs(1f - 2f * sazumi_line_at))
            drawLine(sazumi_coral, Offset(20.dp.toPx(), sazumi_y), Offset(size.width - 20.dp.toPx(), sazumi_y), 4.dp.toPx(), StrokeCap.Round)
        }

        if (sazumi_done > 0f) {
            val sazumi_disc = minOf(44.dp.toPx(), size.width * .3f)
            val sazumi_wave = sazumi_smooth.transform(sazumi_done)
            drawCircle(sazumi_ink, sazumi_disc * (1f + 1.1f * sazumi_wave), alpha = .5f * (1f - sazumi_done), style = Stroke(4.dp.toPx()))
            drawCircle(sazumi_ink, sazumi_disc * sazumi_smooth.transform((sazumi_done / .45f).coerceAtMost(1f)))
            val sazumi_unit = sazumi_disc / 44f
            val sazumi_lines = if (sazumi_phase == Scan.Same) listOf(-19f to 1f, -6f to 14f, -6f to 14f, 20f to -13f)
            else listOf(-14f to -14f, 14f to 14f, 14f to -14f, -14f to 14f)
            val sazumi_drawn = ((sazumi_done - .3f) / .5f).coerceIn(0f, 1f) * 2
            sazumi_lines.chunked(2).forEachIndexed { sazumi_index, (sazumi_from, sazumi_to) ->
                val sazumi_part = (sazumi_drawn - sazumi_index).coerceIn(0f, 1f)
                val sazumi_start = center + Offset(sazumi_from.first, sazumi_from.second) * sazumi_unit
                val sazumi_end = center + Offset(sazumi_to.first, sazumi_to.second) * sazumi_unit
                if (sazumi_part > 0f) {
                    drawLine(Color.White, sazumi_start, sazumi_start + (sazumi_end - sazumi_start) * sazumi_part, 7f * sazumi_unit, StrokeCap.Round)
                }
            }
        }
    })
}

@Composable
private fun Panel(
    sazumi_modifier: Modifier,
    sazumi_phase: Scan,
    sazumi_person: Person,
    sazumi_note: String,
    sazumi_allow: () -> Unit,
    sazumi_again: () -> Unit,
    sazumi_back: () -> Unit,
) = AnimatedContent(
    sazumi_phase, sazumi_modifier, transitionSpec = { fadeIn(calm()) togetherWith fadeOut(quick()) },
    contentAlignment = Alignment.Center, label = "panel",
) { sazumi_now ->
    val sazumi_name = sazumi_person.sazumi_title
    Column(
        Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().sides().center().padding(20.dp, 24.dp, 20.dp, 20.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(13.dp), Alignment.CenterVertically,
        ) {
            if (sazumi_now == Scan.Same) BothFaces(sazumi_person.sazumi_id, sazumi_name, sazumi_person.sazumi_photo)
            else Avatar(sazumi_person.sazumi_id, sazumi_name, sazumi_person.sazumi_photo, 48.dp, 16)
            Column(Modifier.weight(1f)) {
                Txt(
                    when (sazumi_now) {
                        Scan.Closed -> "Allow the camera"
                        Scan.Looking -> "Scan $sazumi_name’s code"
                        Scan.Checking -> "Checking the code"
                        Scan.Same -> "The codes match"
                        Scan.Different -> "The codes are different"
                    },
                    sazumi_size = 18, sazumi_weight = 700, sazumi_spacing = -.01f,
                    sazumi_color = if (sazumi_now == Scan.Same) sazumi_sure else if (sazumi_now == Scan.Different) sazumi_wine else sazumi_plum,
                )
                Txt(
                    when (sazumi_now) {
                        Scan.Closed -> "Chatto uses it to scan $sazumi_name’s code."
                        Scan.Looking -> sazumi_note.ifEmpty { "On their phone, open Security code and hold it inside the frame." }
                        Scan.Checking -> "Comparing it with the code on this phone."
                        Scan.Same -> "This chat is private between you two."
                        Scan.Different -> "Don’t share anything private until you find out why."
                    },
                    Modifier.padding(top = 2.dp),
                    sazumi_color = if (sazumi_now == Scan.Looking && sazumi_note.isNotEmpty()) sazumi_wine else sazumi_quiet,
                )
            }
        }
        if (sazumi_now == Scan.Closed) MainButton("Allow camera", sazumi_icon = Icons.sazumi_camera, sazumi_action = sazumi_allow)
        if (sazumi_now == Scan.Different) MainButton("Scan again", sazumi_action = sazumi_again)
        if (sazumi_now == Scan.Same) MainButton("Done", sazumi_action = sazumi_back)
        else SoftButton("Compare numbers instead", sazumi_color = sazumi_berry, sazumi_action = sazumi_back)
    }
}
