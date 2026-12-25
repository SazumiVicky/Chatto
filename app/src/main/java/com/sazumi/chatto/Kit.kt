package com.sazumi.chatto

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import java.util.Calendar
import java.util.Date

val sazumi_plum = Color(0xFF3A2620)
val sazumi_berry = Color(0xFFB84A1F)
val sazumi_rose = Color(0xFFB84A1F)
val sazumi_sure = Color(0xFF1668C7)
val sazumi_wine = Color(0xFFB8323F)
val sazumi_paper = Color(0xFFFFFFFF)
val sazumi_peach = Color(0xFFFFEBE2)
val sazumi_cream = Color(0xFFFFEBE2)
val sazumi_coral = Color(0xFFFFC6AE)
val sazumi_mine = Color(0xFFFFE2D5)
val sazumi_theirs = Color(0xFFFFFFFF)
val sazumi_field = Color(0xFFFAF1EC)
val sazumi_line = Color(0xFFF2E4DD)
val sazumi_soft = Color(0xFF634F48)
val sazumi_quiet = Color(0xFF755F57)
val sazumi_idle = Color(0xFFEBDDD6)
val sazumi_ring_off = Color(0xFFEADAD2)
val sazumi_green = Color(0xFF0FA37F)
val sazumi_top = Color(0xFFFFC6AE)
val sazumi_pale = Color(0xFFFDF7F4)
val sazumi_ring_new = Color(0xFFE8764A)
val sazumi_heart = Color(0xFFE2604A)
val sazumi_ok = Color(0xFF0B7558)
val sazumi_faded = Color(0xFFA38D85)

private val sazumi_palette = listOf(
    Color(0xFFE7DFF8), Color(0xFFFBE7C6), Color(0xFFD3E6FA), Color(0xFFF9DDE7), Color(0xFFFBDDD3), Color(0xFFDDE3F8),
)

val sazumi_smooth = CubicBezierEasing(.2f, .8f, .2f, 1f)

fun <T> quick() = tween<T>(180, easing = sazumi_smooth)

fun <T> calm() = tween<T>(320, easing = sazumi_smooth)

private fun fontOf(sazumi_weight: Int) = Font(
    R.font.plus_jakarta_sans,
    FontWeight(sazumi_weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(sazumi_weight)),
)

val sazumi_font = FontFamily(fontOf(500), fontOf(600), fontOf(700), fontOf(800))

val LocalEngine = compositionLocalOf<Engine> { error("engine") }

fun styleOf(
    sazumi_size: Int = 15,
    sazumi_weight: Int = 500,
    sazumi_color: Color = sazumi_plum,
    sazumi_line_height: Float = 1.35f,
    sazumi_spacing: Float = 0f,
    sazumi_align: TextAlign = TextAlign.Unspecified,
) = TextStyle(
    color = sazumi_color,
    fontSize = sazumi_size.sp,
    fontWeight = FontWeight(sazumi_weight),
    fontFamily = sazumi_font,
    lineHeight = sazumi_line_height.em,
    letterSpacing = if (sazumi_spacing == 0f) TextUnit.Unspecified else sazumi_spacing.em,
    textAlign = sazumi_align,
)

@Composable
fun Txt(
    sazumi_text: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_size: Int = 15,
    sazumi_weight: Int = 500,
    sazumi_color: Color = sazumi_plum,
    sazumi_line_height: Float = 1.35f,
    sazumi_spacing: Float = 0f,
    sazumi_align: TextAlign = TextAlign.Unspecified,
    sazumi_lines: Int = Int.MAX_VALUE,
) = BasicText(
    sazumi_text,
    sazumi_modifier,
    styleOf(sazumi_size, sazumi_weight, sazumi_color, sazumi_line_height, sazumi_spacing, sazumi_align),
    overflow = TextOverflow.Ellipsis,
    maxLines = sazumi_lines,
)

@Composable
fun Modifier.tap(
    sazumi_label: String? = null,
    sazumi_enabled: Boolean = true,
    sazumi_role: Role = Role.Button,
    sazumi_state: String? = null,
    sazumi_hold: (() -> Unit)? = null,
    sazumi_action: () -> Unit,
): Modifier {
    val sazumi_touch = remember { MutableInteractionSource() }
    val sazumi_pressed by sazumi_touch.collectIsPressedAsState()
    val sazumi_scale = animateFloatAsState(if (sazumi_pressed) .96f else 1f, quick(), label = "tap")
    return graphicsLayer {
        scaleX = sazumi_scale.value
        scaleY = sazumi_scale.value
    }
        .combinedClickable(
            interactionSource = sazumi_touch, indication = null, enabled = sazumi_enabled, role = sazumi_role,
            onLongClickLabel = if (sazumi_hold == null) null else "More options", onLongClick = sazumi_hold, onClick = sazumi_action,
        )
        .semantics {
            if (sazumi_label != null) contentDescription = sazumi_label
            if (sazumi_state != null) stateDescription = sazumi_state
        }
}

@Composable
fun rememberPop(sazumi_key: Any?, sazumi_skip_first: Boolean = false, sazumi_delay: Int = 0): Animatable<Float, AnimationVector1D> {
    val sazumi_value = remember { Animatable(if (sazumi_skip_first) 1f else .6f) }
    var sazumi_last by remember { mutableStateOf(if (sazumi_skip_first) sazumi_key else null) }
    LaunchedEffect(sazumi_key) {
        if (sazumi_last == sazumi_key) return@LaunchedEffect
        sazumi_last = sazumi_key
        sazumi_value.snapTo(.6f)
        sazumi_value.animateTo(1f, keyframes {
            durationMillis = 320
            delayMillis = sazumi_delay
            0.6f at 0 using sazumi_smooth
            1.08f at 180 using sazumi_smooth
        })
    }
    return sazumi_value
}

fun Modifier.zoom(sazumi_value: Animatable<Float, AnimationVector1D>) = graphicsLayer {
    scaleX = sazumi_value.value
    scaleY = sazumi_value.value
}

@Composable
fun Modifier.sides() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

fun Modifier.center(sazumi_width: Dp = 600.dp) =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = sazumi_width).fillMaxWidth()

private fun circle(sazumi_x: Float, sazumi_y: Float, sazumi_radius: Float) =
    "M${sazumi_x - sazumi_radius} ${sazumi_y}A$sazumi_radius $sazumi_radius 0 1 0 ${sazumi_x + sazumi_radius} ${sazumi_y}" +
        "A$sazumi_radius $sazumi_radius 0 1 0 ${sazumi_x - sazumi_radius} ${sazumi_y}Z"

private fun nodes(sazumi_path: String) = PathParser().parsePathString(sazumi_path).toNodes()

private fun icon(
    vararg sazumi_paths: String,
    sazumi_stroke: Float = 2.1f,
    sazumi_filled: Boolean = false,
) = ImageVector.Builder("icon", 24.dp, 24.dp, 24f, 24f).apply {
    sazumi_paths.forEach {
        addPath(
            nodes(it),
            fill = if (sazumi_filled) SolidColor(Color.Black) else null,
            stroke = if (sazumi_stroke > 0) SolidColor(Color.Black) else null,
            strokeLineWidth = sazumi_stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}.build()

const val sazumi_heart_path = "M12 21C5 16 2 12 2 8A5 5 0 0 1 12 6A5 5 0 0 1 22 8C22 12 19 16 12 21Z"

object Icons {
    private const val sazumi_sheet = "M7 3h7l5 5v12a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z"
    val sazumi_search = icon(circle(11f, 11f, 6.5f), "M16 16l4.500 4.500")
    val sazumi_plus = icon("M12 5v14M5 12h14")
    val sazumi_add_person = icon(circle(9f, 8f, 3.5f), "M2 20c0-3.5 3-6 7-6s7 2.5 7 6M16 10h6M19 7v6")
    val sazumi_cancel_request = icon(circle(10f, 8f, 3.5f), "M3 20c0-3.5 3-6 7-6s7 2.5 7 6M3 3L21 21")
    val sazumi_chat_lock = icon("M6 10h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2ZM7.5 10V7a4.5 4.5 0 0 1 9 0v3M12 14v3", sazumi_stroke = 1.9f)
    val sazumi_remove_person = icon(circle(9f, 8f, 3.5f), "M2 20c0-3.5 3-6 7-6s7 2.5 7 6M16 10h6")
    val sazumi_chats = icon("M7.500 4H16.500A4.500 4.500 0 0 1 21 8.500V12.500A4.500 4.500 0 0 1 16.500 17H12L7.500 20.500V17A4.500 4.500 0 0 1 3 12.500V8.500A4.500 4.500 0 0 1 7.500 4Z")
    val sazumi_person = icon(circle(12f, 8f, 4f), "M4 20.500C4.500 16.500 7.500 14.500 12 14.500S19.500 16.500 20 20.500")
    val sazumi_back = icon("M15 5l-7 7 7 7")
    val sazumi_next = icon("M9 6l6 6-6 6")
    val sazumi_shrink = icon("M6 9l6 6 6-6")
    val sazumi_up = icon("M6 15l6-6 6 6")
    val sazumi_close = icon("M6 6l12 12M18 6L6 18")
    val sazumi_more = icon(circle(12f, 5f, 2f), circle(12f, 12f, 2f), circle(12f, 19f, 2f), sazumi_stroke = 0f, sazumi_filled = true)
    val sazumi_send = icon("M12 19V5M5.500 11.500L12 5L18.500 11.500", sazumi_stroke = 2.4f)
    val sazumi_plane = icon("M21 3L14 21L10 14L3 10L21 3ZM10 14L21 3", sazumi_stroke = 2f)
    val sazumi_mic = icon("M12 3.500a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0v-5a3 3 0 0 1 3-3z", "M5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3")
    val sazumi_play = icon("M8 5L19 12L8 19Z", sazumi_stroke = 0f, sazumi_filled = true)
    val sazumi_pause = icon("M9 5v14M15 5v14")
    val sazumi_heart = icon(sazumi_heart_path)
    val sazumi_heart_full = icon(sazumi_heart_path, sazumi_filled = true)
    val sazumi_camera = icon(
        "M4 8h3l1.500-2.500h7L17 8h3a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z",
        circle(12f, 13f, 3.5f),
    )
    val sazumi_picture = icon(
        "M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z",
        circle(8.5f, 10f, 1.7f),
        "M4 18l5.500-5 3.500 3 3-2.500 4.500 4",
    )
    val sazumi_eye = icon(
        "M2.500 12C5 7.500 8.300 5.500 12 5.500S19 7.500 21.500 12C19 16.500 15.700 18.500 12 18.500S5 16.500 2.500 12Z",
        circle(12f, 12f, 3f),
    )
    val sazumi_phone = icon("M5 4H9L11 9L8.500 10.500C9.500 13 11 14.500 13.500 15.500L15 13L20 15V19C20 20 19 21 18 21C10 20.500 3.500 14 3 6C3 5 4 4 5 4Z")
    val sazumi_outgoing = icon("M7 17L17 7M9 7h8v8", sazumi_stroke = 2.4f)
    val sazumi_incoming = icon("M17 7L7 17M15 17H7V9", sazumi_stroke = 2.4f)
    val sazumi_mic_off = icon("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M4 4l16 16")
    val sazumi_speaker = icon("M4 9.500v5h3.500L12 19V5L7.500 9.500zM15.500 9a4 4 0 0 1 0 6M18.500 6.500a8 8 0 0 1 0 11")
    val sazumi_bell = icon("M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7zM10 20.500h4")
    val sazumi_bell_off = icon("M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7zM10 20.500h4M4 4l16 16")
    val sazumi_mail = icon("M4 6h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z", "M3.500 7l8.500 6.500L20.500 7")
    val sazumi_save = icon(sazumi_sheet, "M12 10v7M9 14l3 3 3-3")
    val sazumi_load = icon(sazumi_sheet, "M12 17v-7M9 13l3-3 3 3")
    val sazumi_one = icon("M4 12.500L9.500 18L20 6.500", sazumi_stroke = 2.5f)
    val sazumi_two = icon("M1.500 12.500L6.500 17.500L16 7M11.500 16.500L12.500 17.500L22.500 7", sazumi_stroke = 2.5f)
    val sazumi_reply = icon("M9.500 6L4 11.500L9.500 17M4 11.500H14A6 6 0 0 1 20 17.500V19")
    val sazumi_copy = icon("M9 8H18A2 2 0 0 1 20 10V19A2 2 0 0 1 18 21H9A2 2 0 0 1 7 19V10A2 2 0 0 1 9 8Z", "M4 16V5A2 2 0 0 1 6 3H15")
    val sazumi_trash = icon("M4.500 6.500H19.500M9 6.500V4H15V6.500M6.500 6.500L7.500 20H16.500L17.500 6.500")
    val sazumi_once = icon("M14.500 3.360A9 9 0 1 0 20.640 9.500M17.700 5.200L18.800 6.300", "M10.300 9.500L12.300 8.200V16")
    val sazumi_clock = icon(circle(12f, 12f, 8.5f), "M12 7.500V12L15 14")
    val sazumi_story = icon(circle(12f, 12f, 8.5f), "M12 8v8M8 12h8")
    val sazumi_info = icon(circle(12f, 12f, 8.5f), "M12 11v5M12 8v.01")
    val sazumi_block = icon(circle(12f, 12f, 8.5f), "M6 6L18 18")
    val sazumi_leave = icon("M14 4H7A2 2 0 0 0 5 6V18A2 2 0 0 0 7 20H14M10 12H20.500M16.500 8L20.500 12L16.500 16")
    val sazumi_lock = icon("M7 10.500H17A2 2 0 0 1 19 12.500V18A2 2 0 0 1 17 20H7A2 2 0 0 1 5 18V12.500A2 2 0 0 1 7 10.500Z", "M8 10.500V8A4 4 0 0 1 16 8V10.500")
    val sazumi_verified = icon(circle(12f, 12f, 8.5f), "M8.300 12.200L11 14.800L15.700 9.500")
    val sazumi_pin = icon("M9 4H15L14.200 10L17.500 13V15H6.500V13L9.800 10ZM12 15V20.500")
    val sazumi_torch = icon("M7 3.500H17V6.500L14.500 10V20.500H9.500V10L7 6.500ZM7 6.500H17M12 12.500V14.500")
    val sazumi_down = icon("M12 4V14.500M7.500 10.500L12 15L16.500 10.500M5 19.500H19")
}

@Composable
fun Glyph(sazumi_icon: ImageVector, sazumi_size: Dp, sazumi_modifier: Modifier = Modifier, sazumi_color: Color = sazumi_plum) =
    Image(sazumi_icon, null, sazumi_modifier.size(sazumi_size), colorFilter = ColorFilter.tint(sazumi_color))

@Composable
fun IconButton(
    sazumi_icon: ImageVector,
    sazumi_label: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_size: Dp = 23.dp,
    sazumi_color: Color = sazumi_plum,
    sazumi_action: () -> Unit,
) = Box(sazumi_modifier.size(44.dp).tap(sazumi_label, sazumi_action = sazumi_action), Alignment.Center) {
    Glyph(sazumi_icon, sazumi_size, sazumi_color = sazumi_color)
}

@Composable
fun Emoji(sazumi_text: String, sazumi_size: Dp) =
    BasicText(sazumi_text, style = TextStyle(fontSize = with(LocalDensity.current) { sazumi_size.toSp() }), maxLines = 1)

private fun ImageVector.Builder.shape(sazumi_path: String, sazumi_fill: Color?, sazumi_width: Float = 0f, sazumi_stroke: Color? = sazumi_fill) = addPath(
    nodes(sazumi_path),
    PathFillType.NonZero,
    fill = sazumi_fill?.let { SolidColor(it) },
    stroke = if (sazumi_width > 0) sazumi_stroke?.let { SolidColor(it) } else null,
    strokeLineWidth = sazumi_width,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)

val sazumi_badge by lazy {
    ImageVector.Builder("badge", 24.dp, 24.dp, 24f, 24f).apply {
        shape(
            "M12 2.800A4.200 4.200 0 0 1 18.510 5.490A4.200 4.200 0 0 1 21.200 12A4.200 4.200 0 0 1 18.510 18.510" +
                "A4.200 4.200 0 0 1 12 21.200A4.200 4.200 0 0 1 5.490 18.510A4.200 4.200 0 0 1 2.800 12" +
                "A4.200 4.200 0 0 1 5.490 5.490A4.200 4.200 0 0 1 12 2.800Z",
            Color(0xFF1D7BE8),
        )
        shape("M8 12.300L10.800 15L16 9.500", null, 2.2f, Color.White)
    }.build()
}

private fun cat(sazumi_back: Long, sazumi_dots: Long) = ImageVector.Builder("cat", 512.dp, 512.dp, 512f, 512f).apply {
    shape("M0 0H512V512H0Z", Color(sazumi_back))
    shape(sazumi_cat_bubble, Color.White, 12f)
    listOf(271f, 321f, 371f).forEach { shape(circle(it, 142f, 16f), Color(sazumi_dots)) }
    group(rotate = 22f, pivotX = 256f, pivotY = 257f, scaleX = 1.14f, scaleY = 1.14f, translationX = -80f, translationY = 129f) {
        shape(sazumi_cat_neck, Color.White)
        shape(sazumi_cat_head, Color.White, 28f)
        shape(sazumi_cat_ears, Color(0xFFF7B2AE), 12f)
        listOf(194f, 318f).forEach {
            shape(circle(it, 258f, 33f), Color(0xFF4FA8E8))
            shape(circle(it, 258f, 20f), Color(0xFF17181D))
            shape(circle(it + 10f, 246f, 9f), Color.White)
        }
        shape(sazumi_cat_nose, Color(0xFFF08C8C), 8f)
        shape(sazumi_cat_mouth, null, 7f, Color(0xFF5B5F78))
    }
}.build()

const val sazumi_cat_bubble =
    "M262 82H380A50 50 0 0 1 430 132V152A50 50 0 0 1 380 202H290L240 236L246 196A50 50 0 0 1 212 152V132A50 50 0 0 1 262 82Z"
const val sazumi_cat_neck = "M112 262C90 290 50 310 0 330L70 600L470 440C430 420 390 390 372 350Z"
const val sazumi_cat_head =
    "M126 122L206 170Q256 158 306 170L386 122L398 262C398 346 336 392 256 392C176 392 114 346 114 262Z"
const val sazumi_cat_ears = "M140 146L182 172L136 196ZM372 146L330 172L376 196Z"
const val sazumi_cat_nose = "M244 296H268L256 309Z"
const val sazumi_cat_mouth = "M228 320Q242 334 256 320Q270 334 284 320"

class Cat(val sazumi_name: String, val sazumi_key: String, val sazumi_art: ImageVector)

val sazumi_cats by lazy {
    listOf(
        Cat("Lagoon cat", "cat:laguna", cat(0xFF6FD6DA, 0xFF1479C9)),
        Cat("Sunrise cat", "cat:sunrise", cat(0xFFFFAE6B, 0xFFD9466F)),
        Cat("Candy cat", "cat:permen", cat(0xFF93ABFF, 0xFF6A45D8)),
        Cat("Lime cat", "cat:jeruk-nipis", cat(0xFF9BDB74, 0xFF128055)),
    )
}

private val sazumi_face_path = Regex("^[0-9a-f-]{36}/[0-9a-f-]{36}\\.jpg$")

fun faceUrl(sazumi_photo: String) =
    if (sazumi_face_path.matches(sazumi_photo)) "${BuildConfig.SAZUMI_SUPABASE_URL}/storage/v1/object/public/faces/$sazumi_photo" else null

fun colorOf(sazumi_id: String) = sazumi_palette[Math.floorMod(sazumi_id.hashCode(), sazumi_palette.size)]

fun initials(sazumi_name: String) = sazumi_name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
    .joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }.ifEmpty { "?" }

@Composable
fun Avatar(
    sazumi_id: String,
    sazumi_name: String,
    sazumi_photo: String,
    sazumi_size: Dp,
    sazumi_letters: Int,
    sazumi_modifier: Modifier = Modifier,
    sazumi_color: Color = colorOf(sazumi_id),
    sazumi_hidden: Boolean = false,
) {
    val sazumi_round = sazumi_modifier.size(sazumi_size).clip(CircleShape)
    val sazumi_cat = sazumi_cats.firstOrNull { it.sazumi_key == sazumi_photo }
    if (sazumi_cat != null) {
        Image(sazumi_cat.sazumi_art, null, sazumi_round)
        return
    }
    Box(sazumi_round.background(sazumi_color), Alignment.Center) {
        BasicText(
            initials(sazumi_name),
            style = styleOf(sazumi_letters, 700).copy(fontSize = with(LocalDensity.current) { sazumi_letters.dp.toSp() }),
            maxLines = 1,
        )
        val sazumi_model: Any? = when {
            sazumi_hidden -> null
            sazumi_photo.startsWith("{") -> remember(sazumi_photo) { decodeInfo(sazumi_photo) }
            else -> faceUrl(sazumi_photo)
        }
        if (sazumi_model != null) AsyncImage(sazumi_model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun OnlineDot(sazumi_modifier: Modifier) = Box(
    sazumi_modifier.size(16.dp).background(Color.White, CircleShape).padding(2.5.dp).background(sazumi_green, CircleShape)
)

@Composable
fun MainButton(
    sazumi_text: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_ready: Boolean = true,
    sazumi_color: Color = sazumi_plum,
    sazumi_icon: ImageVector? = null,
    sazumi_action: () -> Unit,
) {
    val sazumi_fill by animateColorAsState(if (sazumi_ready) sazumi_color else sazumi_idle, quick(), label = "fill")
    Row(
        sazumi_modifier.fillMaxWidth().tap(sazumi_enabled = sazumi_ready, sazumi_action = sazumi_action)
            .background(sazumi_fill, RoundedCornerShape(16.dp)).heightIn(min = 54.dp).padding(16.dp, 8.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (sazumi_icon != null) Glyph(sazumi_icon, 21.dp, sazumi_color = Color.White)
        Txt(sazumi_text, Modifier.weight(1f, false), 16, 700, if (sazumi_ready) Color.White else sazumi_soft, sazumi_align = TextAlign.Center)
    }
}

@Composable
fun SoftButton(
    sazumi_text: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_color: Color = sazumi_wine,
    sazumi_fill: Color = sazumi_field,
    sazumi_action: () -> Unit,
) = Box(
    sazumi_modifier.fillMaxWidth().tap(sazumi_action = sazumi_action).background(sazumi_fill, RoundedCornerShape(16.dp))
        .heightIn(min = 54.dp).padding(12.dp, 8.dp),
    Alignment.Center,
) { Txt(sazumi_text, sazumi_size = 16, sazumi_weight = 700, sazumi_color = sazumi_color, sazumi_align = TextAlign.Center) }

@Composable
fun Field(
    sazumi_value: String,
    sazumi_hint: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_label: String = sazumi_hint,
    sazumi_size: Int = 16,
    sazumi_radius: Dp = 14.dp,
    sazumi_height: Dp = 54.dp,
    sazumi_fill: Color = sazumi_field,
    sazumi_lines: Int = 1,
    sazumi_keyboard: KeyboardOptions = KeyboardOptions.Default,
    sazumi_actions: KeyboardActions = KeyboardActions.Default,
    sazumi_mask: VisualTransformation = VisualTransformation.None,
    sazumi_start: (@Composable () -> Unit)? = null,
    sazumi_end: (@Composable () -> Unit)? = null,
    sazumi_change: (String) -> Unit,
) = BasicTextField(
    sazumi_value,
    sazumi_change,
    sazumi_modifier.semantics { contentDescription = sazumi_label },
    textStyle = styleOf(sazumi_size),
    keyboardOptions = sazumi_keyboard,
    keyboardActions = sazumi_actions,
    singleLine = sazumi_lines == 1,
    maxLines = sazumi_lines,
    visualTransformation = sazumi_mask,
    cursorBrush = SolidColor(sazumi_berry),
    decorationBox = { sazumi_inner ->
        Row(
            Modifier.background(sazumi_fill, RoundedCornerShape(sazumi_radius)).heightIn(min = sazumi_height)
                .padding(start = if (sazumi_start == null) 16.dp else 2.dp, end = if (sazumi_end == null) 16.dp else 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            sazumi_start?.invoke()
            Box(Modifier.weight(1f).padding(vertical = 10.dp), Alignment.CenterStart) {
                if (sazumi_value.isEmpty()) Txt(sazumi_hint, sazumi_size = sazumi_size, sazumi_color = sazumi_quiet, sazumi_lines = 1)
                Box(Modifier.fillMaxWidth()) { sazumi_inner() }
            }
            sazumi_end?.invoke()
        }
    },
)

@Composable
fun Header(sazumi_title: String, sazumi_back: (() -> Unit)?, sazumi_end: @Composable () -> Unit = {}) = Row(
    Modifier.fillMaxWidth().background(sazumi_top).statusBarsPadding().sides().center().heightIn(min = 56.dp)
        .padding(start = if (sazumi_back == null) 20.dp else 4.dp, top = 6.dp, end = 12.dp, bottom = 6.dp),
    Arrangement.spacedBy(2.dp), Alignment.CenterVertically,
) {
    if (sazumi_back != null) IconButton(Icons.sazumi_back, "Back", sazumi_action = sazumi_back)
    Txt(sazumi_title, Modifier.weight(1f), 20, 800, sazumi_spacing = -.02f, sazumi_lines = 1)
    sazumi_end()
}

@Composable
fun Head(sazumi_content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.background(sazumi_top).sides().center().padding(20.dp, 4.dp, 20.dp, 22.dp),
    Arrangement.Center, Alignment.CenterHorizontally, sazumi_content,
)

@Composable
fun Stack(sazumi_most: Dp, sazumi_head: @Composable () -> Unit, sazumi_body: @Composable () -> Unit) = Layout(
    {
        Box(propagateMinConstraints = true) { sazumi_head() }
        Box(propagateMinConstraints = true) { sazumi_body() }
    },
    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).verticalScroll(rememberScrollState()),
) { sazumi_parts, sazumi_limits ->
    val sazumi_full = sazumi_limits.minHeight
    val sazumi_wide = sazumi_limits.copy(minWidth = sazumi_limits.maxWidth, minHeight = 0)
    val sazumi_left = if (sazumi_most > 0.dp) {
        minOf(sazumi_full - sazumi_parts[1].minIntrinsicHeight(sazumi_limits.maxWidth), sazumi_most.roundToPx()).coerceAtLeast(0)
    } else 0
    val sazumi_above = sazumi_parts[0].measure(sazumi_wide.copy(minHeight = sazumi_left))
    val sazumi_below = sazumi_parts[1].measure(sazumi_wide.copy(minHeight = (sazumi_full - sazumi_above.height).coerceAtLeast(0)))
    layout(sazumi_limits.maxWidth, maxOf(sazumi_full, sazumi_above.height + sazumi_below.height)) {
        sazumi_above.place(0, 0)
        sazumi_below.place(0, sazumi_above.height)
    }
}

@Composable
fun Page(
    sazumi_title: String,
    sazumi_back: (() -> Unit)?,
    sazumi_text: String = "",
    sazumi_cards: Boolean = false,
    sazumi_tall: Boolean = false,
    sazumi_end: @Composable () -> Unit = {},
    sazumi_head: @Composable () -> Unit = {},
    sazumi_content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize().background(if (sazumi_cards) sazumi_pale else sazumi_paper)) {
    Header(sazumi_title, sazumi_back, sazumi_end)
    Box(Modifier.weight(1f)) {
        Stack(if (sazumi_tall) Dp.Infinity else 0.dp, sazumi_head) {
            Column(
                Modifier.sides().center().then(if (sazumi_cards) Modifier.padding(16.dp) else Modifier.padding(20.dp, 18.dp, 20.dp, 16.dp)),
                if (sazumi_cards) Arrangement.spacedBy(12.dp) else Arrangement.Top,
            ) {
                if (sazumi_text.isNotEmpty()) Txt(sazumi_text, Modifier.padding(bottom = 18.dp), sazumi_color = sazumi_quiet)
                sazumi_content()
            }
        }
    }
}

@Composable
fun Card(sazumi_content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(16.dp, 2.dp), content = sazumi_content)

@Composable
fun Switch(sazumi_icon: ImageVector, sazumi_text: String, sazumi_on: Boolean, sazumi_divider: Boolean = true, sazumi_flip: (Boolean) -> Unit) {
    val sazumi_track by animateColorAsState(if (sazumi_on) sazumi_berry else sazumi_faded, quick(), label = "track")
    val sazumi_knob = animateFloatAsState(if (sazumi_on) 20f else 0f, quick(), label = "knob")
    SettingRow({ sazumi_flip(!sazumi_on) }, Role.Switch, if (sazumi_on) "On" else "Off", sazumi_text, sazumi_icon = sazumi_icon, sazumi_divider = sazumi_divider) {
        Box(Modifier.size(48.dp, 28.dp).background(sazumi_track, RoundedCornerShape(14.dp)).padding(3.dp)) {
            Box(Modifier.graphicsLayer { translationX = sazumi_knob.value * density }.size(22.dp).background(Color.White, CircleShape))
        }
    }
}

@Composable
fun SettingRow(
    sazumi_action: (() -> Unit)?,
    sazumi_role: Role = Role.Button,
    sazumi_state: String? = null,
    sazumi_text: String,
    sazumi_color: Color = sazumi_plum,
    sazumi_icon: ImageVector? = null,
    sazumi_divider: Boolean = true,
    sazumi_end: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (sazumi_action == null) Modifier else Modifier.tap(sazumi_role = sazumi_role, sazumi_state = sazumi_state, sazumi_action = sazumi_action))
            .heightIn(min = if (sazumi_icon == null) 54.dp else 56.dp).padding(vertical = 6.dp),
        Arrangement.spacedBy(if (sazumi_icon == null) 10.dp else 14.dp), Alignment.CenterVertically,
    ) {
        if (sazumi_icon != null) Glyph(sazumi_icon, 22.dp, sazumi_color = if (sazumi_color == sazumi_plum) sazumi_quiet else sazumi_color)
        Txt(sazumi_text, Modifier.weight(1f), if (sazumi_icon == null) 15 else 16, 600, sazumi_color)
        sazumi_end()
    }
    if (sazumi_divider) Box(Modifier.fillMaxWidth().height(1.dp).background(sazumi_line))
}

internal val sazumi_dim = Color(0x66000000)

@Composable
fun BoxScope.Popup(
    sazumi_close: () -> Unit,
    sazumi_alignment: Alignment = Alignment.Center,
    sazumi_content: @Composable ColumnScope.((() -> Unit) -> Unit) -> Unit,
) {
    val (sazumi_shown, sazumi_leave) = rememberShown(sazumi_close)
    Box(
        Modifier.matchParentSize().graphicsLayer { alpha = sazumi_shown.value }.background(sazumi_dim)
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close") { sazumi_leave {} }
    )
    Box(Modifier.matchParentSize().safeDrawingPadding().padding(24.dp, 16.dp), sazumi_alignment) {
        Column(
            Modifier.widthIn(max = 336.dp).fillMaxWidth()
                .graphicsLayer {
                    alpha = sazumi_shown.value
                    scaleX = .95f + .05f * sazumi_shown.value
                    scaleY = scaleX
                }
                .clickable(remember { MutableInteractionSource() }, null, onClick = {})
                .clip(RoundedCornerShape(12.dp)).background(Color.White)
                .verticalScroll(rememberScrollState()).padding(10.dp, 20.dp, 10.dp, 6.dp),
        ) { sazumi_content(sazumi_leave) }
    }
}

class Act(val sazumi_text: String, val sazumi_danger: Boolean = false, val sazumi_action: () -> Unit = {})

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BoxScope.Ask(
    sazumi_title: String,
    sazumi_text: String,
    sazumi_acts: List<Act>,
    sazumi_icon: ImageVector? = null,
    sazumi_alignment: Alignment = Alignment.Center,
    sazumi_close: () -> Unit,
) = Popup(sazumi_close, sazumi_alignment) { sazumi_leave ->
    Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (sazumi_icon != null) Image(sazumi_icon, null, Modifier.size(24.dp))
        Txt(sazumi_title, Modifier.weight(1f), 20, 700, sazumi_line_height = 1.25f)
    }
    if (sazumi_text.isNotEmpty()) Txt(
        sazumi_text, Modifier.padding(12.dp, 8.dp, 12.dp, 0.dp), 16,
        sazumi_color = sazumi_soft, sazumi_line_height = 1.375f,
    )
    val sazumi_buttons = @Composable {
        sazumi_acts.forEach { sazumi_act ->
            Box(
                Modifier.tap { sazumi_leave(sazumi_act.sazumi_action) }.widthIn(min = 48.dp).heightIn(min = 48.dp).padding(12.dp, 6.dp),
                Alignment.Center,
            ) {
                Txt(
                    sazumi_act.sazumi_text, sazumi_size = 15, sazumi_weight = 700,
                    sazumi_color = if (sazumi_act.sazumi_danger) sazumi_wine else sazumi_plum,
                    sazumi_align = TextAlign.End,
                )
            }
        }
    }
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        maxItemsInEachRow = if (sazumi_acts.size > 2) 1 else 2,
    ) { sazumi_buttons() }
}

@Composable
fun BoxScope.Ask(
    sazumi_title: String,
    sazumi_text: String,
    sazumi_yes: String,
    sazumi_close: () -> Unit,
    sazumi_alignment: Alignment = Alignment.Center,
    sazumi_action: () -> Unit,
) = Ask(
    sazumi_title, sazumi_text, listOf(Act("Cancel"), Act(sazumi_yes, true, sazumi_action)),
    sazumi_alignment = sazumi_alignment, sazumi_close = sazumi_close,
)

@Composable
fun Named(
    sazumi_name: String,
    sazumi_official: Boolean,
    sazumi_size: Int = 16,
    sazumi_weight: Int = 700,
    sazumi_line_height: Float = 1.35f,
    sazumi_spacing: Float = 0f,
    sazumi_align: TextAlign = TextAlign.Unspecified,
    sazumi_lines: Int = 1,
    sazumi_badge_modifier: Modifier = Modifier,
) = Row(verticalAlignment = Alignment.CenterVertically) {
    Txt(
        sazumi_name, Modifier.weight(1f, false), sazumi_size, sazumi_weight, sazumi_plum,
        sazumi_line_height, sazumi_spacing, sazumi_align, sazumi_lines,
    )
    if (sazumi_official) Box(
        sazumi_badge_modifier.padding(start = 3.dp).semantics { contentDescription = "Official account" },
    ) { Image(sazumi_badge, null, Modifier.size(with(LocalDensity.current) { (sazumi_size * .85f).sp.toDp() })) }
}

@Composable
fun Ring(sazumi_color: Color, sazumi_size: Dp, sazumi_content: @Composable BoxScope.() -> Unit) = Box(
    Modifier.size(sazumi_size).border(2.5.dp, sazumi_color, CircleShape),
    Alignment.Center,
    content = sazumi_content,
)

@Composable
fun StoryRing(sazumi_new: Boolean?, sazumi_size: Dp, sazumi_face: @Composable (Dp) -> Unit) {
    if (sazumi_new == null) sazumi_face(sazumi_size)
    else Ring(if (sazumi_new) sazumi_ring_new else sazumi_ring_off, sazumi_size) { sazumi_face(sazumi_size - 9.dp) }
}

@Composable
fun BoxScope.AskCall(sazumi_name: String, sazumi_close: () -> Unit, sazumi_action: () -> Unit) = Ask(
    "Call $sazumi_name?", "Their phone rings as soon as you tap Call.",
    listOf(Act("Cancel"), Act("Call", sazumi_action = sazumi_action)), sazumi_close = sazumi_close,
)

@Composable
fun PersonLine(
    sazumi_person: Person,
    sazumi_modifier: Modifier = Modifier,
    sazumi_note: String = "@${sazumi_person.sazumi_username}",
    sazumi_end: @Composable () -> Unit = {},
) = Row(
    sazumi_modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 6.dp),
    Arrangement.spacedBy(13.dp),
    Alignment.CenterVertically,
) {
    Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 46.dp, 15, sazumi_hidden = sazumi_person.sazumi_state == Person.sazumi_asking)
    Column(Modifier.weight(1f)) {
        Named(sazumi_person.sazumi_title, sazumi_person.sazumi_official)
        if (sazumi_note.length > 1) Txt(sazumi_note, sazumi_size = 14, sazumi_color = sazumi_quiet, sazumi_lines = 1)
    }
    sazumi_end()
}

@Composable
fun Tickbox(sazumi_on: Boolean) {
    val sazumi_shown = animateFloatAsState(if (sazumi_on) 1f else 0f, quick(), label = "tick")
    Box(Modifier.size(26.dp).border(2.dp, sazumi_faded, CircleShape), Alignment.Center) {
        Box(
            Modifier.size(26.dp).graphicsLayer {
                alpha = sazumi_shown.value
                scaleX = .6f + .4f * sazumi_shown.value
                scaleY = scaleX
            }.background(sazumi_berry, CircleShape),
            Alignment.Center,
        ) { Glyph(Icons.sazumi_one, 16.dp, sazumi_color = Color.White) }
    }
}

fun clock(sazumi_seconds: Int) = "${sazumi_seconds / 60}:${(sazumi_seconds % 60).toString().padStart(2, '0')}"

@Composable
fun hourOf(sazumi_at: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(sazumi_at))

fun daysAgo(sazumi_at: Long): Int {
    fun midnight(sazumi_time: Long) = Calendar.getInstance().apply {
        timeInMillis = sazumi_time
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return Math.round((midnight(System.currentTimeMillis()) - midnight(sazumi_at)) / sazumi_day.toDouble()).toInt()
}

@Composable
fun dayOf(sazumi_at: Long): String = when (daysAgo(sazumi_at)) {
    0 -> "Today"
    1 -> "Yesterday"
    in 2..6 -> DateFormat.format("EEEE", sazumi_at).toString()
    else -> DateFormat.getMediumDateFormat(LocalContext.current).format(Date(sazumi_at))
}

@Composable
fun shortOf(sazumi_at: Long): String = when (daysAgo(sazumi_at)) {
    0 -> hourOf(sazumi_at)
    in 1..6 -> DateFormat.format("EEE", sazumi_at).toString()
    else -> DateFormat.format("d MMM", sazumi_at).toString()
}

fun agoOf(sazumi_at: Long): String {
    val sazumi_minutes = ((System.currentTimeMillis() - sazumi_at) / 60_000).coerceAtLeast(0)
    return when {
        sazumi_minutes < 1 -> "Just now"
        sazumi_minutes == 1L -> "1 minute ago"
        sazumi_minutes < 60 -> "$sazumi_minutes minutes ago"
        sazumi_minutes < 120 -> "1 hour ago"
        else -> "${sazumi_minutes / 60} hours ago"
    }
}
