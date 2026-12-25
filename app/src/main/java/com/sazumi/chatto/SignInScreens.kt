package com.sazumi.chatto

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SignInFlow() {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    var sazumi_email by rememberSaveable { mutableStateOf("") }
    var sazumi_sent by rememberSaveable { mutableStateOf(false) }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    if (sazumi_sent) {
        BackHandler { sazumi_sent = false }
        CodeEntry(sazumi_email) { sazumi_sent = false }
    } else {
        EmailEntry(sazumi_email, sazumi_problem, sazumi_busy, {
            sazumi_email = it
            sazumi_problem = ""
        }) {
            val sazumi_clean = sazumi_email.trim().lowercase()
            if (!Patterns.EMAIL_ADDRESS.matcher(sazumi_clean).matches()) {
                sazumi_problem = "Please check your email address."
                return@EmailEntry
            }
            sazumi_email = sazumi_clean
            sazumi_busy = true
            sazumi_scope.launch {
                try {
                    sazumi_engine.requestCode(sazumi_clean)
                    sazumi_sent = true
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
private fun EmailEntry(
    sazumi_email: String,
    sazumi_problem: String,
    sazumi_busy: Boolean,
    sazumi_change: (String) -> Unit,
    sazumi_send: () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(sazumi_paper)) {
    val sazumi_full = maxHeight
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).heightIn(min = sazumi_full)) {
        CatPeek(Modifier.fillMaxWidth().height(minOf(446.dp, sazumi_full * .53f)))
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp, 28.dp)) {
            Txt("Welcome to Chatto", sazumi_size = 34, sazumi_weight = 800, sazumi_line_height = 1.12f, sazumi_spacing = -.04f)
            Txt("Enter your email and we’ll send you a code. No password needed.", Modifier.padding(top = 8.dp), sazumi_color = sazumi_soft)
            Txt("Email", Modifier.padding(top = 24.dp), sazumi_weight = 700)
            Field(
                sazumi_email, "name@email.com", Modifier.fillMaxWidth().padding(top = 8.dp), "Email",
                sazumi_size = 17, sazumi_radius = 29.dp, sazumi_height = 58.dp,
                sazumi_keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                sazumi_actions = KeyboardActions { if (!sazumi_busy) sazumi_send() },
                sazumi_change = sazumi_change,
            )
            Txt(
                sazumi_problem,
                Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                15, 600, sazumi_wine,
            )
            MainButton(if (sazumi_busy) "Sending…" else "Send code", sazumi_ready = !sazumi_busy, sazumi_size = 18, sazumi_action = sazumi_send)
        }
    }
}

private fun pathOf(sazumi_text: String): Path = PathParser().parsePathString(sazumi_text).toPath()

@Composable
private fun CatPeek(sazumi_modifier: Modifier) {
    val sazumi_say = remember { Animatable(0f) }
    val sazumi_peek = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { sazumi_peek.animateTo(1f, tween(850, 150, LinearEasing)) }
        sazumi_say.animateTo(1f, tween(500, 850, LinearEasing))
    }
    val sazumi_loop = rememberInfiniteTransition(label = "cat")
    val sazumi_hops = (0..2).map { sazumi_index ->
        sazumi_loop.animateFloat(
            0f, 0f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 1400
                    0f at 0
                    -15f at 392
                    0f at 840
                },
                RepeatMode.Restart,
                StartOffset(1500 + sazumi_index * 150),
            ),
            label = "hop",
        )
    }
    val sazumi_blink = sazumi_loop.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                1f at 3906
                0.06f at 4053
            },
            RepeatMode.Restart,
            StartOffset(1600),
        ),
        label = "blink",
    )
    val sazumi_bubble = remember {
        pathOf("M176 66H296A50 50 0 0 1 346 116V140A50 50 0 0 1 296 190H206L158 224L164 184A50 50 0 0 1 126 140V116A50 50 0 0 1 176 66Z")
    }
    val sazumi_head = remember { pathOf(sazumi_cat_head) }
    val sazumi_ears = remember { pathOf(sazumi_cat_ears) }
    val sazumi_nose = remember { pathOf(sazumi_cat_nose) }
    val sazumi_mouth = remember { pathOf(sazumi_cat_mouth) }
    Box(sazumi_modifier.clip(RoundedCornerShape(0.dp, 0.dp, 36.dp, 36.dp)).background(Color(0xFFFFB59C))) {
        Canvas(Modifier.fillMaxSize()) {
            val sazumi_scale = minOf(size.width / 390f, size.height / 446f)
            withTransform({
                translate(if (size.width > size.height) (size.width - 390f * sazumi_scale) / 2 else 0f, size.height - 446f * sazumi_scale)
                scale(sazumi_scale, sazumi_scale, Offset.Zero)
            }) {
                val sazumi_at = sazumi_say.value
                if (sazumi_at > 0f) {
                    val sazumi_size = along(sazumi_at, .65f, .2f, 1.07f, 1f)
                    val sazumi_alpha = (sazumi_smooth.transform((sazumi_at / .65f).coerceAtMost(1f))).coerceIn(0f, 1f)
                    scale(sazumi_size, sazumi_size, Offset(152f, 224f)) {
                        drawPath(sazumi_bubble, Color.White, sazumi_alpha)
                        drawPath(sazumi_bubble, Color.White, sazumi_alpha, Stroke(12f, join = StrokeJoin.Round))
                        sazumi_hops.forEachIndexed { sazumi_index, sazumi_hop ->
                            drawCircle(sazumi_berry, 16f, Offset(186f + 50f * sazumi_index, 128f + sazumi_hop.value), sazumi_alpha)
                        }
                    }
                }
                val sazumi_in = sazumi_peek.value
                withTransform({
                    translate(along(sazumi_in, .7f, -190f, 8f, 0f), along(sazumi_in, .7f, 240f, -10f, 0f))
                    rotate(along(sazumi_in, .7f, -24f, 2f, 0f), Offset.Zero)
                    translate(134f, 338f)
                    rotate(20f, Offset.Zero)
                    scale(1.02f, 1.02f, Offset.Zero)
                    translate(-256f, -257f)
                }) {
                    drawPath(sazumi_head, Color.White, style = Fill)
                    drawPath(sazumi_head, Color.White, style = Stroke(28f, join = StrokeJoin.Round))
                    drawPath(sazumi_ears, Color(0xFFF7B2AE))
                    drawPath(sazumi_ears, Color(0xFFF7B2AE), style = Stroke(12f, join = StrokeJoin.Round))
                    eye(194f, sazumi_blink.value)
                    eye(318f, sazumi_blink.value)
                    drawPath(sazumi_nose, Color(0xFFF08C8C))
                    drawPath(sazumi_nose, Color(0xFFF08C8C), style = Stroke(8f, join = StrokeJoin.Round))
                    drawPath(sazumi_mouth, Color(0xFF5B5F78), style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

private fun along(sazumi_at: Float, sazumi_turn: Float, sazumi_from: Float, sazumi_middle: Float, sazumi_to: Float): Float {
    if (sazumi_at < sazumi_turn) {
        return sazumi_from + (sazumi_middle - sazumi_from) * sazumi_smooth.transform(sazumi_at / sazumi_turn)
    }
    val sazumi_part = sazumi_smooth.transform(((sazumi_at - sazumi_turn) / (1f - sazumi_turn)).coerceIn(0f, 1f))
    return sazumi_middle + (sazumi_to - sazumi_middle) * sazumi_part
}

private fun DrawScope.eye(sazumi_x: Float, sazumi_open: Float) = scale(1f, sazumi_open, Offset(sazumi_x, 258f)) {
    drawCircle(Color(0xFF4FA8E8), 33f, Offset(sazumi_x, 258f))
    drawCircle(Color(0xFF17181D), 20f, Offset(sazumi_x, 258f))
    drawCircle(Color.White, 9f, Offset(sazumi_x + 10f, 246f))
}

@Composable
private fun CodeEntry(sazumi_email: String, sazumi_back: () -> Unit) {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_keyboard = LocalSoftwareKeyboardController.current
    var sazumi_code by rememberSaveable { mutableStateOf("") }
    var sazumi_wait by rememberSaveable { mutableIntStateOf(30) }
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    val sazumi_shake = remember { Animatable(0f) }
    val sazumi_focus = remember { FocusRequester() }
    val sazumi_full = sazumi_code.length == 6

    LaunchedEffect(Unit) { sazumi_focus.requestFocus() }
    LaunchedEffect(sazumi_wait) {
        if (sazumi_wait > 0) {
            delay(1000)
            sazumi_wait--
        }
    }

    fun check(sazumi_value: String) {
        if (sazumi_busy) return
        sazumi_busy = true
        sazumi_problem = ""
        sazumi_scope.launch {
            try {
                sazumi_engine.enterCode(sazumi_email, sazumi_value)
                sazumi_keyboard?.hide()
            } catch (sazumi_error: CancellationException) {
                throw sazumi_error
            } catch (sazumi_error: Exception) {
                sazumi_problem = explain(sazumi_error)
                sazumi_shake.animateTo(0f, keyframes {
                    durationMillis = 420
                    -10f at 60
                    10f at 140
                    -8f at 220
                    8f at 300
                    -4f at 360
                })
                sazumi_code = ""
            }
            sazumi_busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().background(sazumi_paper).safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(24.dp, 14.dp, 24.dp, 28.dp)
    ) {
        IconButton(Icons.sazumi_back, "Back", Modifier.offset(x = (-10).dp), sazumi_action = sazumi_back)
        Box(Modifier.padding(top = 18.dp).size(72.dp).background(sazumi_peach, CircleShape), Alignment.Center) {
            Glyph(Icons.sazumi_mail, 36.dp)
        }
        Txt("Check your email", Modifier.padding(top = 20.dp), 34, 800, sazumi_line_height = 1.1f, sazumi_spacing = -.04f)
        androidx.compose.foundation.text.BasicText(
            buildAnnotatedString {
                append("We sent a 6-digit code to ")
                withStyle(SpanStyle(color = sazumi_plum, fontWeight = FontWeight.Bold)) { append(sazumi_email) }
            },
            Modifier.padding(top = 10.dp),
            styleOf(sazumi_color = sazumi_soft),
        )
        BasicTextField(
            sazumi_code,
            { sazumi_text ->
                val sazumi_digits = sazumi_text.filter { it in '0'..'9' }.take(6)
                if (!sazumi_busy && sazumi_digits != sazumi_code) {
                    sazumi_code = sazumi_digits
                    if (sazumi_digits.isNotEmpty()) sazumi_problem = ""
                    if (sazumi_digits.length == 6) check(sazumi_digits)
                }
            },
            Modifier.padding(top = 28.dp).fillMaxWidth().focusRequester(sazumi_focus)
                .semantics { contentDescription = "6-digit code" }
                .graphicsLayer { translationX = sazumi_shake.value * density },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            singleLine = true,
            decorationBox = {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    repeat(6) { sazumi_index -> Digit(sazumi_code, sazumi_index, sazumi_full, Modifier.weight(1f)) }
                }
            },
        )
        if (sazumi_problem.isNotEmpty()) {
            Txt(
                sazumi_problem,
                Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                15, 700, sazumi_wine,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 48.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Txt("Works for 10 minutes", Modifier.weight(1f), 15, sazumi_color = sazumi_soft)
            Box(
                Modifier.heightIn(min = 48.dp).tap(sazumi_enabled = sazumi_wait == 0 && !sazumi_busy) {
                    sazumi_wait = 30
                    sazumi_code = ""
                    sazumi_scope.launch {
                        try {
                            sazumi_engine.requestCode(sazumi_email)
                            sazumi_problem = ""
                        } catch (sazumi_error: CancellationException) {
                            throw sazumi_error
                        } catch (sazumi_error: Exception) {
                            sazumi_problem = explain(sazumi_error)
                        }
                    }
                },
                Alignment.Center,
            ) {
                Txt(
                    if (sazumi_wait > 0) "Send again in ${sazumi_wait}s" else "Send again",
                    sazumi_size = 15, sazumi_weight = 700, sazumi_color = if (sazumi_wait > 0) sazumi_soft else sazumi_rose,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        MainButton(if (sazumi_busy) "Signing in…" else "Sign in", sazumi_ready = sazumi_full && !sazumi_busy, sazumi_size = 18) {
            check(sazumi_code)
        }
    }
}

@Composable
private fun Digit(sazumi_code: String, sazumi_index: Int, sazumi_full: Boolean, sazumi_modifier: Modifier) {
    val sazumi_digit = sazumi_code.getOrNull(sazumi_index)?.toString().orEmpty()
    val sazumi_fill by animateColorAsState(
        if (sazumi_full) Color(0xFFD4F2E3) else if (sazumi_digit.isNotEmpty()) sazumi_cream else sazumi_field, tween(200), label = "box",
    )
    val sazumi_jump = remember { Animatable(0f) }
    val sazumi_pop = remember { Animatable(1f) }
    LaunchedEffect(sazumi_full) {
        if (sazumi_full) sazumi_jump.animateTo(0f, keyframes {
            durationMillis = 420
            delayMillis = sazumi_index * 50
            0f at 0 using sazumi_out
            -8f at 168 using sazumi_out
        })
    }
    LaunchedEffect(sazumi_digit) {
        if (sazumi_digit.isNotEmpty()) {
            sazumi_pop.snapTo(.3f)
            sazumi_pop.animateTo(1f, keyframes {
                durationMillis = 280
                0.3f at 0 using sazumi_out
                1.2f at 168 using sazumi_out
            })
        }
    }
    Box(
        sazumi_modifier.offset { IntOffset(0, (sazumi_jump.value * density).roundToInt()) }
            .heightIn(min = 66.dp).clip(RoundedCornerShape(20.dp)).background(sazumi_fill)
            .border(3.dp, if (sazumi_index == sazumi_code.length) sazumi_berry else Color.Transparent, RoundedCornerShape(20.dp)),
        Alignment.Center,
    ) { Txt(sazumi_digit, Modifier.zoom(sazumi_pop), 28, 800) }
}
