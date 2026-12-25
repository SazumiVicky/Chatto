package com.sazumi.chatto

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
) = Box(Modifier.fillMaxSize().background(sazumi_paper)) {
    Stack(430.dp, { CatPeek() }) {
        Column(Modifier.sides().center().padding(24.dp, 32.dp, 24.dp, 16.dp)) {
            Txt("Welcome to Chatto", sazumi_size = 32, sazumi_weight = 800, sazumi_line_height = 1.15f, sazumi_spacing = -.03f)
            Txt("Enter your email and we’ll send you a code. No password needed.", Modifier.padding(top = 8.dp), 16, sazumi_color = sazumi_quiet)
            Txt("Email", Modifier.padding(top = 22.dp, bottom = 8.dp), sazumi_weight = 700)
            Field(
                sazumi_email, "name@email.com", Modifier.fillMaxWidth(), "Email",
                sazumi_keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                sazumi_actions = KeyboardActions { if (!sazumi_busy) sazumi_send() },
                sazumi_change = sazumi_change,
            )
            Txt(
                sazumi_problem,
                Modifier.padding(top = 8.dp, bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                14, 600, sazumi_wine,
            )
            Spacer(Modifier.weight(1f))
            MainButton(if (sazumi_busy) "Sending…" else "Send code", sazumi_ready = !sazumi_busy, sazumi_action = sazumi_send)
        }
    }
}

private fun pathOf(sazumi_text: String): Path = PathParser().parsePathString(sazumi_text).toPath()

@Composable
private fun CatPeek() {
    val sazumi_say = remember { Animatable(0f) }
    val sazumi_peek = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { sazumi_peek.animateTo(1f, tween(640, 100, sazumi_smooth)) }
        sazumi_say.animateTo(1f, tween(320, 560, sazumi_smooth))
    }
    val sazumi_loop = rememberInfiniteTransition(label = "cat")
    val sazumi_hops = (0..2).map { sazumi_index ->
        sazumi_loop.animateFloat(
            0f, 0f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 1400
                    0f at 0 using sazumi_smooth
                    -15f at 320 using sazumi_smooth
                    0f at 640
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
    val sazumi_bubble = remember { pathOf(sazumi_cat_bubble) }
    val sazumi_neck = remember { pathOf(sazumi_cat_neck) }
    val sazumi_head = remember { pathOf(sazumi_cat_head) }
    val sazumi_ears = remember { pathOf(sazumi_cat_ears) }
    val sazumi_nose = remember { pathOf(sazumi_cat_nose) }
    val sazumi_mouth = remember { pathOf(sazumi_cat_mouth) }
    Box(Modifier.fillMaxWidth().background(sazumi_top).heightIn(min = 180.dp)) {
        Canvas(Modifier.matchParentSize().clipToBounds()) {
            val sazumi_scale = minOf(size.width / 500f, size.height / 477f)
            withTransform({
                translate(0f, size.height - 477f * sazumi_scale)
                scale(sazumi_scale, sazumi_scale, Offset.Zero)
                translate(-12f, -28f)
            }) {
                val sazumi_alpha = sazumi_say.value
                if (sazumi_alpha > 0f) {
                    val sazumi_size = .6f + .4f * sazumi_alpha
                    scale(sazumi_size, sazumi_size, Offset(240f, 236f)) {
                        drawPath(sazumi_bubble, Color.White, sazumi_alpha)
                        drawPath(sazumi_bubble, Color.White, sazumi_alpha, Stroke(12f, join = StrokeJoin.Round))
                        sazumi_hops.forEachIndexed { sazumi_index, sazumi_hop ->
                            drawCircle(sazumi_berry, 16f, Offset(271f + 50f * sazumi_index, 142f + sazumi_hop.value), sazumi_alpha)
                        }
                    }
                }
                val sazumi_away = 1f - sazumi_peek.value
                withTransform({
                    translate(176f - 190f * sazumi_away, 386f + 240f * sazumi_away)
                    rotate(22f - 24f * sazumi_away, Offset.Zero)
                    scale(1.14f, 1.14f, Offset.Zero)
                    translate(-256f, -257f)
                }) {
                    drawPath(sazumi_neck, Color.White)
                    drawPath(sazumi_head, Color.White)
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
                    durationMillis = 320
                    -8f at 60
                    8f at 130
                    -5f at 200
                    5f at 260
                })
                sazumi_code = ""
            }
            sazumi_busy = false
        }
    }

    Page("Check your email", sazumi_back, sazumi_tall = true, sazumi_head = {
        BoxWithConstraints(propagateMinConstraints = true) {
            val sazumi_roomy = minHeight >= 200.dp
            Head {
                if (sazumi_roomy) {
                    Box(Modifier.size(104.dp).background(Color.White, CircleShape), Alignment.Center) {
                        Glyph(Icons.sazumi_mail, 44.dp, sazumi_color = sazumi_berry)
                    }
                }
                Txt("We sent a 6-digit code to", Modifier.padding(top = if (sazumi_roomy) 16.dp else 0.dp))
                Txt(sazumi_email, Modifier.padding(top = 2.dp), 18, 700, sazumi_align = TextAlign.Center, sazumi_lines = 1)
            }
        }
    }) {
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
            Modifier.padding(top = 8.dp).center(420.dp).focusRequester(sazumi_focus)
                .semantics { contentDescription = "6-digit code" }
                .graphicsLayer { translationX = sazumi_shake.value * density },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            singleLine = true,
            decorationBox = {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    repeat(6) { sazumi_index -> Digit(sazumi_code, sazumi_index, Modifier.weight(1f)) }
                }
            },
        )
        if (sazumi_problem.isNotEmpty()) {
            Txt(
                sazumi_problem,
                Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                14, 600, sazumi_wine,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp).heightIn(min = 48.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Txt("Works for 10 minutes", Modifier.weight(1f), 14, sazumi_color = sazumi_quiet)
            Box(
                Modifier.tap(sazumi_enabled = sazumi_wait == 0 && !sazumi_busy) {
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
                }.heightIn(min = 48.dp),
                Alignment.Center,
            ) {
                Txt(
                    if (sazumi_wait > 0) "Send again in ${sazumi_wait}s" else "Send again",
                    sazumi_size = 14, sazumi_weight = if (sazumi_wait > 0) 600 else 700, sazumi_color = if (sazumi_wait > 0) sazumi_quiet else sazumi_berry,
                )
            }
        }
        MainButton(if (sazumi_busy) "Signing in…" else "Sign in", sazumi_ready = sazumi_full && !sazumi_busy) { check(sazumi_code) }
    }
}

@Composable
private fun Digit(sazumi_code: String, sazumi_index: Int, sazumi_modifier: Modifier) {
    val sazumi_digit = sazumi_code.getOrNull(sazumi_index)?.toString().orEmpty()
    val sazumi_edge by animateColorAsState(if (sazumi_index == sazumi_code.length) sazumi_berry else sazumi_field, quick(), label = "edge")
    Box(
        sazumi_modifier.background(sazumi_field, RoundedCornerShape(14.dp)).border(2.dp, sazumi_edge, RoundedCornerShape(14.dp)).heightIn(min = 62.dp),
        Alignment.Center,
    ) { Txt(sazumi_digit, Modifier.zoom(rememberPop(sazumi_digit, true)), 26, 700) }
}
