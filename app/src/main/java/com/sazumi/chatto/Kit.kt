package com.sazumi.chatto

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

val sazumi_plum = Color(0xFF0B2E45)
val sazumi_berry = Color(0xFF087A9F)
val sazumi_rose = Color(0xFF076A8A)
val sazumi_wine = Color(0xFFBA3445)
val sazumi_paper = Color(0xFFF6FBFD)
val sazumi_peach = Color(0xFFC9ECF5)
val sazumi_cream = Color(0xFFE2F4F9)
val sazumi_coral = Color(0xFF6FD9E3)
val sazumi_mine = Color(0xFFC6EBF6)
val sazumi_theirs = Color(0xFFE8F0F4)
val sazumi_field = Color(0xFFE9F3F7)
val sazumi_line = Color(0xFFDCE9EF)
val sazumi_soft = Color(0xFF3F5B6B)
val sazumi_quiet = Color(0xFF4F6B7A)
val sazumi_idle = Color(0xFFD5E3EA)
val sazumi_ring_off = Color(0xFFC3D6DF)
val sazumi_green = Color(0xFF12A67A)

private val sazumi_palette = listOf(
    Color(0xFFFFE0A3), Color(0xFFFFCBB9), Color(0xFFBFE1F8), Color(0xFFBCEBDB),
    Color(0xFFD6D9F8), Color(0xFFA9E3EA), Color(0xFFD5E4EB),
)

private val sazumi_water = Brush.verticalGradient(listOf(Color(0xFFA5E1F1), Color(0xFFD6F3F4)))

fun Modifier.sea(sazumi_drift: State<Float>? = null) = drawWithCache {
    val sazumi_long = size.width.coerceAtLeast(1f)
    fun wave(sazumi_level: Float, sazumi_tall: Float) = Path().apply {
        var sazumi_x = -sazumi_long
        moveTo(sazumi_x, sazumi_level)
        while (sazumi_x < size.width) {
            quadraticTo(sazumi_x + sazumi_long * .25f, sazumi_level - sazumi_tall, sazumi_x + sazumi_long * .5f, sazumi_level)
            quadraticTo(sazumi_x + sazumi_long * .75f, sazumi_level + sazumi_tall, sazumi_x + sazumi_long, sazumi_level)
            sazumi_x += sazumi_long
        }
        lineTo(sazumi_x, size.height)
        lineTo(-sazumi_long, size.height)
        close()
    }
    val sazumi_tall = minOf(size.height * .16f, 34.dp.toPx())
    val sazumi_back = wave(size.height * .58f, sazumi_tall)
    val sazumi_front = wave(size.height * .76f, sazumi_tall * .8f)
    onDrawBehind {
        val sazumi_at = sazumi_drift?.value ?: .2f
        drawRect(sazumi_water)
        translate(sazumi_long * sazumi_at) { drawPath(sazumi_back, Color.White, .26f) }
        translate(sazumi_long * ((1.45f - sazumi_at) % 1f)) { drawPath(sazumi_front, Color.White, .3f) }
    }
}

val sazumi_smooth = CubicBezierEasing(.2f, .8f, .2f, 1f)
val sazumi_spring = CubicBezierEasing(.34f, 1.5f, .5f, 1f)
val sazumi_out = CubicBezierEasing(0f, 0f, .58f, 1f)

private fun fontOf(sazumi_weight: Int) = Font(
    R.font.plus_jakarta_sans,
    FontWeight(sazumi_weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(sazumi_weight)),
)

val sazumi_font = FontFamily(fontOf(500), fontOf(600), fontOf(700), fontOf(800))

val LocalEngine = compositionLocalOf<Engine> { error("engine") }

fun styleOf(
    sazumi_size: Int = 16,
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
    sazumi_size: Int = 16,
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
    sazumi_action: () -> Unit,
): Modifier {
    val sazumi_touch = remember { MutableInteractionSource() }
    val sazumi_pressed by sazumi_touch.collectIsPressedAsState()
    val sazumi_scale = animateFloatAsState(if (sazumi_pressed) .95f else 1f, tween(180, easing = sazumi_out), label = "tap")
    return graphicsLayer {
        scaleX = sazumi_scale.value
        scaleY = sazumi_scale.value
    }
        .clickable(sazumi_touch, null, sazumi_enabled, role = sazumi_role, onClick = sazumi_action)
        .semantics {
            if (sazumi_label != null) contentDescription = sazumi_label
            if (sazumi_state != null) stateDescription = sazumi_state
        }
}

@Composable
fun rememberPop(sazumi_key: Any?, sazumi_skip_first: Boolean = false, sazumi_delay: Int = 0): Animatable<Float, AnimationVector1D> {
    val sazumi_value = remember { Animatable(if (sazumi_skip_first) 1f else .4f) }
    var sazumi_last by remember { mutableStateOf(if (sazumi_skip_first) sazumi_key else null) }
    LaunchedEffect(sazumi_key) {
        if (sazumi_last == sazumi_key) return@LaunchedEffect
        sazumi_last = sazumi_key
        sazumi_value.snapTo(.4f)
        sazumi_value.animateTo(1f, keyframes {
            durationMillis = 500
            delayMillis = sazumi_delay
            0.4f at 0 using sazumi_out
            1.18f at 275 using sazumi_out
        })
    }
    return sazumi_value
}

fun Modifier.zoom(sazumi_value: Animatable<Float, AnimationVector1D>) = graphicsLayer {
    scaleX = sazumi_value.value
    scaleY = sazumi_value.value
}

private fun circle(sazumi_x: Float, sazumi_y: Float, sazumi_radius: Float) =
    "M${sazumi_x - sazumi_radius} ${sazumi_y}A$sazumi_radius $sazumi_radius 0 1 0 ${sazumi_x + sazumi_radius} ${sazumi_y}" +
        "A$sazumi_radius $sazumi_radius 0 1 0 ${sazumi_x - sazumi_radius} ${sazumi_y}Z"

private fun nodes(sazumi_path: String) = PathParser().parsePathString(sazumi_path).toNodes()

private fun icon(
    sazumi_stroke: Float,
    vararg sazumi_paths: String,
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
    val sazumi_search = icon(2.2f, circle(11f, 11f, 6.5f), "M16 16l4.500 4.500")
    val sazumi_plus = icon(2.8f, "M12 5v14M5 12h14")
    val sazumi_plus_thin = icon(2.6f, "M12 5v14M5 12h14")
    val sazumi_chats = icon(2f, "M5 5L9 7H15L19 5L20 12C20 16 17 18 13 18H10L6 21V17C4.500 15.500 4 14 4 12Z", sazumi_filled = true)
    val sazumi_person = icon(2f, circle(12f, 8f, 4f), "M4 20.500C4.500 16.500 7.500 14.500 12 14.500S19.500 16.500 20 20.500")
    val sazumi_back = icon(2.8f, "M15 5l-7 7 7 7")
    val sazumi_close = icon(2.6f, "M6 6l12 12M18 6L6 18")
    val sazumi_more = icon(0f, circle(12f, 5f, 2f), circle(12f, 12f, 2f), circle(12f, 19f, 2f), sazumi_filled = true)
    val sazumi_send = icon(2.8f, "M12 19V5M5.500 11.500L12 5L18.500 11.500")
    val sazumi_mic = icon(2.4f, "M12 3.500a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0v-5a3 3 0 0 1 3-3z", "M5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3")
    val sazumi_play = icon(0f, "M8 5L19 12L8 19Z", sazumi_filled = true)
    val sazumi_pause = icon(0f, "M7 5h3.500v14H7zM13.500 5H17v14h-3.500z", sazumi_filled = true)
    val sazumi_heart = icon(2.5f, sazumi_heart_path)
    val sazumi_heart_full = icon(2.5f, sazumi_heart_path, sazumi_filled = true)
    val sazumi_camera = icon(
        2.2f,
        "M4 8h3l1.500-2.500h7L17 8h3a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z",
        circle(12f, 13f, 3.5f),
    )
    val sazumi_picture = icon(
        2.1f,
        "M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z",
        circle(8.5f, 10f, 1.7f),
        "M4 18l5.500-5 3.500 3 3-2.500 4.500 4",
    )
    val sazumi_eye = icon(
        2.2f,
        "M2.500 12C5 7.500 8.300 5.500 12 5.500S19 7.500 21.500 12C19 16.500 15.700 18.500 12 18.500S5 16.500 2.500 12Z",
        circle(12f, 12f, 3f),
    )
    val sazumi_phone = icon(
        2.1f,
        "M5 4H9L11 9L8.500 10.500C9.500 13 11 14.500 13.500 15.500L15 13L20 15V19C20 20 19 21 18 21C10 20.500 3.500 14 3 6C3 5 4 4 5 4Z",
    )
    val sazumi_mic_off = icon(2.2f, "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M4 4l16 16")
    val sazumi_speaker = icon(2.2f, "M4 9.500v5h3.500L12 19V5L7.500 9.500zM15.500 9a4 4 0 0 1 0 6M18.500 6.500a8 8 0 0 1 0 11")
    val sazumi_bell = icon(2.2f, "M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7zM10 20.500h4")
    val sazumi_bell_off = icon(2.2f, "M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7zM10 20.500h4M4 4l16 16")
    val sazumi_up = icon(2.6f, "M6 15l6-6 6 6")
    val sazumi_mail = icon(
        1.9f,
        "M4 6h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z",
        "M3.500 7l8.500 6.500L20.500 7",
    )
    private const val sazumi_sheet = "M7 3h7l5 5v12a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z"
    val sazumi_save = icon(1.8f, sazumi_sheet, "M12 10v7M9 14l3 3 3-3")
    val sazumi_load = icon(1.8f, sazumi_sheet, "M12 17v-7M9 13l3-3 3 3")
    val sazumi_one = icon(2.6f, "M4 12.500L9.500 18L20 6.500")
    val sazumi_two = icon(2.6f, "M1.500 12.500L6.500 17.500L16 7M11.500 16.500L12.500 17.500L22.500 7")
    val sazumi_reply = icon(2.2f, "M9.500 6L4 11.500L9.500 17M4 11.500H14A6 6 0 0 1 20 17.500V19")
    val sazumi_copy = icon(2f, "M9 8H18A2 2 0 0 1 20 10V19A2 2 0 0 1 18 21H9A2 2 0 0 1 7 19V10A2 2 0 0 1 9 8Z", "M4 16V5A2 2 0 0 1 6 3H15")
    val sazumi_trash = icon(2f, "M4.500 6.500H19.500M9 6.500V4H15V6.500M6.500 6.500L7.500 20H16.500L17.500 6.500M10.300 10.500V16M13.700 10.500V16")
    val sazumi_once = icon(2f, "M14.500 3.360A9 9 0 1 0 20.640 9.500M17.700 5.200L18.800 6.300", "M10.300 9.500L12.300 8.200V16")
    val sazumi_clock = icon(2.2f, circle(12f, 12f, 8.5f), "M12 7.500V12L15 14")
    val sazumi_lock = icon(2.2f, "M7 10.500H17A2 2 0 0 1 19 12.500V18A2 2 0 0 1 17 20H7A2 2 0 0 1 5 18V12.500A2 2 0 0 1 7 10.500Z", "M8 10.500V8A4 4 0 0 1 16 8V10.500")
    val sazumi_shield = icon(2.1f, "M12 3L19.500 6V11.500C19.500 16 16.500 19.300 12 21C7.500 19.300 4.500 16 4.500 11.500V6Z", "M8.500 12L11 14.500L15.500 9.500")
    val sazumi_down = icon(2.4f, "M12 4V14.500M7.500 10.500L12 15L16.500 10.500M5 19.500H19")
    val sazumi_phone_full = icon(
        2.1f,
        "M5 4H9L11 9L8.500 10.500C9.500 13 11 14.500 13.500 15.500L15 13L20 15V19C20 20 19 21 18 21C10 20.500 3.500 14 3 6C3 5 4 4 5 4Z",
        sazumi_filled = true,
    )
    val sazumi_chats_line = icon(2f, "M5 5L9 7H15L19 5L20 12C20 16 17 18 13 18H10L6 21V17C4.500 15.500 4 14 4 12Z")
}

@Composable
fun Glyph(sazumi_icon: ImageVector, sazumi_size: Dp, sazumi_modifier: Modifier = Modifier, sazumi_color: Color = sazumi_plum) =
    Image(
        sazumi_icon, null, sazumi_modifier.size(sazumi_size),
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(sazumi_color),
    )

@Composable
fun IconButton(
    sazumi_icon: ImageVector,
    sazumi_label: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_size: Dp = 24.dp,
    sazumi_color: Color = sazumi_plum,
    sazumi_action: () -> Unit,
) = Box(sazumi_modifier.size(48.dp).tap(sazumi_label, sazumi_action = sazumi_action), Alignment.Center) {
    Glyph(sazumi_icon, sazumi_size, sazumi_color = sazumi_color)
}

private fun ImageVector.Builder.shape(
    sazumi_path: String,
    sazumi_fill: Brush?,
    sazumi_width: Float = 0f,
    sazumi_stroke: Brush? = sazumi_fill,
) = addPath(
    nodes(sazumi_path),
    PathFillType.NonZero,
    fill = sazumi_fill,
    stroke = if (sazumi_width > 0) sazumi_stroke else null,
    strokeLineWidth = sazumi_width,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)

private fun cat(sazumi_top: Long, sazumi_bottom: Long, sazumi_dots: Long) =
    ImageVector.Builder("cat", 512.dp, 512.dp, 512f, 512f).apply {
        val sazumi_fur = Brush.linearGradient(
            listOf(Color.White, Color(0xFFE3E6F7)),
            androidx.compose.ui.geometry.Offset(256f, 100f),
            androidx.compose.ui.geometry.Offset(256f, 420f),
        )
        shape(
            "M0 0H512V512H0Z",
            Brush.linearGradient(
                listOf(Color(sazumi_top), Color(sazumi_bottom)),
                androidx.compose.ui.geometry.Offset(80f, 0f),
                androidx.compose.ui.geometry.Offset(432f, 512f),
            ),
        )
        shape(
            "M262 82H380A50 50 0 0 1 430 132V152A50 50 0 0 1 380 202H290L240 236L246 196A50 50 0 0 1 212 152V132A50 50 0 0 1 262 82Z",
            SolidColor(Color.White), 12f,
        )
        listOf(271f, 321f, 371f).forEach { shape(circle(it, 142f, 16f), SolidColor(Color(sazumi_dots))) }
        group(rotate = 22f, pivotX = 256f, pivotY = 257f, scaleX = 1.14f, scaleY = 1.14f, translationX = -80f, translationY = 129f) {
            shape(sazumi_cat_head, sazumi_fur, 28f)
            shape(sazumi_cat_ears, SolidColor(Color(0xFFF7B2AE)), 12f)
            listOf(194f, 318f).forEach {
                shape(circle(it, 258f, 33f), SolidColor(Color(0xFF4FA8E8)))
                shape(circle(it, 258f, 20f), SolidColor(Color(0xFF17181D)))
                shape(circle(it + 10f, 246f, 9f), SolidColor(Color.White))
            }
            shape(sazumi_cat_nose, SolidColor(Color(0xFFF08C8C)), 8f)
            shape(sazumi_cat_mouth, null, 7f, SolidColor(Color(0xFF5B5F78)))
        }
    }.build()

const val sazumi_cat_head =
    "M126 122L206 170Q256 158 306 170L386 122L398 262C398 346 336 392 256 392C176 392 114 346 114 262Z"
const val sazumi_cat_ears = "M140 146L182 172L136 196ZM372 146L330 172L376 196Z"
const val sazumi_cat_nose = "M244 296H268L256 309Z"
const val sazumi_cat_mouth = "M228 320Q242 334 256 320Q270 334 284 320"

class Cat(val sazumi_name: String, val sazumi_key: String, val sazumi_art: ImageVector)

val sazumi_cats by lazy {
    listOf(
        Cat("Lagoon cat", "cat:laguna", cat(0xFF7BE8C8, 0xFF2FB6F0, 0xFF1479C9)),
        Cat("Sunrise cat", "cat:sunrise", cat(0xFFFFD36B, 0xFFFF8A6B, 0xFFD9466F)),
        Cat("Candy cat", "cat:permen", cat(0xFF7FD0FF, 0xFFA08BFF, 0xFF6A45D8)),
        Cat("Lime cat", "cat:jeruk-nipis", cat(0xFFE9F06A, 0xFF4CCB7A, 0xFF128055)),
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
            style = styleOf(sazumi_letters, 800, sazumi_spacing = -.02f).copy(
                fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { sazumi_letters.dp.toSp() },
            ),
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
    sazumi_modifier.size(17.dp).background(Color.White, CircleShape).padding(3.dp).background(sazumi_green, CircleShape)
)

@Composable
fun MainButton(
    sazumi_text: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_ready: Boolean = true,
    sazumi_size: Int = 17,
    sazumi_action: () -> Unit,
) {
    val sazumi_fill by animateColorAsState(if (sazumi_ready) sazumi_berry else sazumi_idle, tween(200), label = "fill")
    Box(
        sazumi_modifier.fillMaxWidth().tap(sazumi_enabled = sazumi_ready, sazumi_action = sazumi_action)
            .clip(RoundedCornerShape(30.dp)).background(sazumi_fill).heightIn(min = 60.dp).padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        Txt(sazumi_text, sazumi_size = sazumi_size, sazumi_weight = 800, sazumi_color = if (sazumi_ready) Color.White else sazumi_soft, sazumi_align = TextAlign.Center)
    }
}

@Composable
fun SoftButton(
    sazumi_text: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_color: Color = sazumi_wine,
    sazumi_action: () -> Unit,
) = Box(
    sazumi_modifier.fillMaxWidth().tap(sazumi_action = sazumi_action).clip(RoundedCornerShape(27.dp)).background(sazumi_field)
        .heightIn(min = 54.dp).padding(horizontal = 12.dp),
    Alignment.Center,
) { Txt(sazumi_text, sazumi_weight = 800, sazumi_color = sazumi_color, sazumi_align = TextAlign.Center) }

@Composable
fun Field(
    sazumi_value: String,
    sazumi_hint: String,
    sazumi_modifier: Modifier = Modifier,
    sazumi_label: String = sazumi_hint,
    sazumi_weight: Int = 600,
    sazumi_size: Int = 16,
    sazumi_radius: Dp = 22.dp,
    sazumi_height: Dp = 56.dp,
    sazumi_padding: Dp = 20.dp,
    sazumi_fill: Color = sazumi_field,
    sazumi_hint_color: Color = sazumi_quiet,
    sazumi_lines: Int = 1,
    sazumi_keyboard: KeyboardOptions = KeyboardOptions.Default,
    sazumi_actions: KeyboardActions = KeyboardActions.Default,
    sazumi_mask: VisualTransformation = VisualTransformation.None,
    sazumi_change: (String) -> Unit,
) = BasicTextField(
    sazumi_value,
    sazumi_change,
    sazumi_modifier.semantics { contentDescription = sazumi_label },
    textStyle = styleOf(sazumi_size, sazumi_weight),
    keyboardOptions = sazumi_keyboard,
    keyboardActions = sazumi_actions,
    singleLine = sazumi_lines == 1,
    maxLines = sazumi_lines,
    visualTransformation = sazumi_mask,
    cursorBrush = SolidColor(sazumi_berry),
    decorationBox = { sazumi_inner ->
        Box(
            Modifier.clip(RoundedCornerShape(sazumi_radius)).background(sazumi_fill).heightIn(min = sazumi_height)
                .padding(horizontal = sazumi_padding, vertical = 12.dp),
            Alignment.CenterStart,
        ) {
            if (sazumi_value.isEmpty()) {
                Txt(sazumi_hint, sazumi_size = sazumi_size, sazumi_weight = sazumi_weight, sazumi_color = sazumi_hint_color, sazumi_lines = 1)
            }
            Box(Modifier.fillMaxWidth()) { sazumi_inner() }
        }
    },
)

@Composable
fun Switch(sazumi_text: String, sazumi_on: Boolean, sazumi_flip: (Boolean) -> Unit) {
    val sazumi_track by animateColorAsState(if (sazumi_on) sazumi_berry else Color(0xFF86A0AE), tween(160), label = "track")
    val sazumi_knob by animateDpAsState(if (sazumi_on) 26.dp else 4.dp, tween(360, easing = sazumi_spring), label = "knob")
    SettingRow({ sazumi_flip(!sazumi_on) }, Role.Switch, if (sazumi_on) "On" else "Off", sazumi_text) {
        Box(Modifier.size(54.dp, 32.dp).clip(RoundedCornerShape(16.dp)).background(sazumi_track)) {
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(sazumi_knob.roundToPx(), 4.dp.roundToPx()) }.size(24.dp).background(Color.White, CircleShape))
        }
    }
}

@Composable
fun SettingRow(
    sazumi_action: () -> Unit,
    sazumi_role: Role = Role.Button,
    sazumi_state: String? = null,
    sazumi_text: String,
    sazumi_color: Color = sazumi_plum,
    sazumi_end: @Composable () -> Unit = {},
) = Column(Modifier.fillMaxWidth().tap(sazumi_role = sazumi_role, sazumi_state = sazumi_state, sazumi_action = sazumi_action)) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 57.dp).padding(vertical = 6.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Txt(sazumi_text, Modifier.weight(1f), sazumi_weight = 600, sazumi_color = sazumi_color)
        sazumi_end()
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(sazumi_line))
}

@Composable
fun BoxScope.Sheet(sazumi_close: () -> Unit, sazumi_content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = sazumi_close)
    val sazumi_shift = remember { Animatable(1f) }
    LaunchedEffect(Unit) { sazumi_shift.animateTo(0f, tween(420, easing = sazumi_smooth)) }
    Box(
        Modifier.matchParentSize().graphicsLayer { alpha = 1f - sazumi_shift.value }.background(Color(0x660B2E45))
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close", onClick = sazumi_close)
    )
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .graphicsLayer { translationY = size.height * sazumi_shift.value }
            .clickable(remember { MutableInteractionSource() }, null, onClick = {})
            .clip(RoundedCornerShape(28.dp, 28.dp)).background(Color.White).navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp, 10.dp, 20.dp, 18.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(44.dp, 5.dp).background(sazumi_ring_off, CircleShape))
        Spacer(Modifier.height(10.dp))
        sazumi_content()
    }
}

@Composable
fun BoxScope.Ask(
    sazumi_title: String,
    sazumi_text: String,
    sazumi_yes: String,
    sazumi_no: String = "Cancel",
    sazumi_close: () -> Unit,
    sazumi_action: () -> Unit,
) = Sheet(sazumi_close) {
    Txt(sazumi_title, sazumi_size = 21, sazumi_weight = 800, sazumi_spacing = -.03f)
    Txt(sazumi_text, Modifier.padding(top = 6.dp, bottom = 18.dp), sazumi_color = sazumi_soft)
    MainButton(sazumi_yes) {
        sazumi_close()
        sazumi_action()
    }
    Spacer(Modifier.height(8.dp))
    SoftButton(sazumi_no, sazumi_color = sazumi_plum, sazumi_action = sazumi_close)
}

@Composable
fun Ring(sazumi_color: Color, sazumi_size: Dp, sazumi_modifier: Modifier = Modifier, sazumi_content: @Composable BoxScope.() -> Unit) = Box(
    sazumi_modifier.size(sazumi_size + 12.dp).border(3.dp, sazumi_color, CircleShape),
    Alignment.Center,
    content = sazumi_content,
)

@Composable
fun PersonLine(
    sazumi_person: Person,
    sazumi_modifier: Modifier = Modifier,
    sazumi_note: String = "@${sazumi_person.sazumi_username}",
    sazumi_end: @Composable () -> Unit = {},
) = Row(
    sazumi_modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 6.dp),
    Arrangement.spacedBy(13.dp),
    Alignment.CenterVertically,
) {
    Avatar(sazumi_person.sazumi_id, sazumi_person.sazumi_title, sazumi_person.sazumi_photo, 44.dp, 17)
    Column(Modifier.weight(1f)) {
        Txt(sazumi_person.sazumi_title, sazumi_weight = 700, sazumi_lines = 1)
        if (sazumi_note.length > 1) Txt(sazumi_note, sazumi_size = 14, sazumi_color = sazumi_soft, sazumi_lines = 1)
    }
    sazumi_end()
}

@Composable
fun Tickbox(sazumi_on: Boolean) = Box(
    Modifier.size(28.dp).clip(CircleShape).background(if (sazumi_on) sazumi_berry else sazumi_field),
    Alignment.Center,
) { if (sazumi_on) Glyph(Icons.sazumi_one, 18.dp, sazumi_color = Color.White) }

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
