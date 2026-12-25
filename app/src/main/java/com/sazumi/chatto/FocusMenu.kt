package com.sazumi.chatto

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class Held<T>(val sazumi_item: T, val sazumi_place: IntOffset, val sazumi_width: Int)

class Choice(val sazumi_icon: ImageVector, val sazumi_text: String, val sazumi_danger: Boolean = false, val sazumi_action: () -> Unit)

private val sazumi_shade = if (Build.VERSION.SDK_INT >= 31) Color(0x1A3A2620) else Color(0x803A2620)

@Composable
fun Modifier.frost(sazumi_shift: Animatable<Float, AnimationVector1D>): Modifier {
    if (Build.VERSION.SDK_INT >= 31) return graphicsLayer {
        val sazumi_blur = 22.dp.toPx() * sazumi_shift.value
        clip = true
        renderEffect = if (sazumi_blur > 1f) BlurEffect(sazumi_blur, sazumi_blur, TileMode.Clamp) else null
    }
    val sazumi_layer = rememberGraphicsLayer()
    return clipToBounds().drawWithContent {
        val sazumi_alpha = sazumi_shift.value.coerceIn(0f, 1f)
        if (sazumi_alpha < 1f) drawContent()
        if (sazumi_alpha == 0f || size.isEmpty()) return@drawWithContent
        val sazumi_step = 6.dp.toPx()
        val sazumi_small = androidx.compose.ui.unit.IntSize(
            (size.width / sazumi_step).roundToInt().coerceAtLeast(1),
            (size.height / sazumi_step).roundToInt().coerceAtLeast(1),
        )
        val sazumi_x = size.width / sazumi_small.width
        val sazumi_y = size.height / sazumi_small.height
        sazumi_layer.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
        sazumi_layer.alpha = sazumi_alpha
        sazumi_layer.record(size = sazumi_small) {
            scale(1f / sazumi_x, 1f / sazumi_y, androidx.compose.ui.geometry.Offset.Zero) {
                this@drawWithContent.drawContent()
            }
        }
        scale(sazumi_x, sazumi_y, androidx.compose.ui.geometry.Offset.Zero) { drawLayer(sazumi_layer) }
    }
}

val LocalVeil = staticCompositionLocalOf<Animatable<Float, AnimationVector1D>> { Animatable(0f) }

@Composable
fun rememberShown(sazumi_close: () -> Unit): Pair<Animatable<Float, AnimationVector1D>, (() -> Unit) -> Unit> {
    val sazumi_scope = rememberCoroutineScope()
    val sazumi_shown = remember { Animatable(0f) }
    val sazumi_gone = remember { booleanArrayOf(false) }
    LaunchedEffect(Unit) {
        sazumi_shown.animateTo(1f, quick())
    }
    val sazumi_leave = { sazumi_after: () -> Unit ->
        if (!sazumi_gone[0]) {
            sazumi_gone[0] = true
            sazumi_scope.launch {
                sazumi_shown.animateTo(0f, tween(120))
                sazumi_close()
                sazumi_after()
            }
        }
    }
    BackHandler { sazumi_leave {} }
    return sazumi_shown to sazumi_leave
}

@Composable
fun FocusMenu(
    sazumi_held: Held<*>,
    sazumi_own: Boolean,
    sazumi_shift: Animatable<Float, AnimationVector1D>,
    sazumi_mark: String?,
    sazumi_react: ((String) -> Unit)?,
    sazumi_choices: List<Choice>,
    sazumi_close: () -> Unit,
    sazumi_frosted: Boolean = true,
    sazumi_bubble: @Composable () -> Unit,
) {
    BackHandler(onBack = sazumi_close)
    LaunchedEffect(Unit) { sazumi_shift.animateTo(1f, calm()) }
    val sazumi_safe = WindowInsets.safeDrawing
    val sazumi_side = if (sazumi_own) 1f else 0f
    Layout(
        {
            Box(Modifier.pop(sazumi_shift, sazumi_side, 1f)) { if (sazumi_react != null) Reactions(sazumi_mark, sazumi_react) }
            Box(Modifier.clipToBounds()) { sazumi_bubble() }
            Box(Modifier.pop(sazumi_shift, sazumi_side, 0f)) { Choices(sazumi_choices, sazumi_frosted) }
        },
        Modifier.fillMaxSize().graphicsLayer { clip = true }
            .drawBehind { drawRect(if (sazumi_frosted) sazumi_shade else sazumi_dim, alpha = sazumi_shift.value.coerceIn(0f, 1f)) }
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close", onClick = sazumi_close),
    ) { sazumi_parts, sazumi_limits ->
        val sazumi_gap = 8.dp.roundToPx()
        val sazumi_edge = 14.dp.roundToPx()
        val sazumi_highest = sazumi_safe.getTop(this) + sazumi_gap
        val sazumi_lowest = sazumi_limits.maxHeight - sazumi_safe.getBottom(this) - sazumi_gap
        val sazumi_free = Constraints(maxWidth = (sazumi_limits.maxWidth - 2 * sazumi_edge).coerceAtLeast(0), maxHeight = sazumi_limits.maxHeight)
        val sazumi_row = sazumi_parts[0].measure(sazumi_free)
        val sazumi_list = sazumi_parts[2].measure(sazumi_free)
        val sazumi_above = if (sazumi_row.height > 0) sazumi_row.height + sazumi_gap else 0
        val sazumi_room = (sazumi_lowest - sazumi_highest - sazumi_above - sazumi_list.height - sazumi_gap).coerceAtLeast(64.dp.roundToPx())
        val sazumi_body = sazumi_parts[1].measure(Constraints(maxWidth = sazumi_held.sazumi_width, maxHeight = sazumi_room))
        layout(sazumi_limits.maxWidth, sazumi_limits.maxHeight) {
            fun across(sazumi_size: Int): Int {
                val sazumi_wanted = sazumi_held.sazumi_place.x + if (sazumi_own) sazumi_held.sazumi_width - sazumi_size else 0
                return sazumi_wanted.coerceIn(sazumi_edge, maxOf(sazumi_edge, sazumi_limits.maxWidth - sazumi_edge - sazumi_size))
            }
            val sazumi_first = sazumi_highest + sazumi_above
            val sazumi_last = sazumi_lowest - sazumi_list.height - sazumi_gap - sazumi_body.height
            val sazumi_target = sazumi_held.sazumi_place.y.coerceIn(sazumi_first, maxOf(sazumi_first, sazumi_last))
            val sazumi_now = sazumi_held.sazumi_place.y + ((sazumi_target - sazumi_held.sazumi_place.y) * sazumi_shift.value).roundToInt()
            sazumi_row.place(across(sazumi_row.width), sazumi_now - sazumi_above)
            sazumi_body.place(sazumi_held.sazumi_place.x, sazumi_now)
            sazumi_list.place(across(sazumi_list.width), sazumi_now + sazumi_body.height + sazumi_gap)
        }
    }
}

@Composable
fun BoxScope.DropMenu(sazumi_choices: List<Choice>, sazumi_close: () -> Unit) {
    val (sazumi_shift, sazumi_leave) = rememberShown(sazumi_close)
    Box(
        Modifier.matchParentSize().drawBehind { drawRect(sazumi_dim, alpha = sazumi_shift.value.coerceIn(0f, 1f)) }
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close") { sazumi_leave {} },
    )
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.matchParentSize().safeDrawingPadding().center().padding(horizontal = 12.dp),
        contentAlignment = Alignment.TopEnd,
    ) {
        val sazumi_gap = minOf(62.dp, maxHeight * .18f)
        Box(Modifier.padding(top = sazumi_gap, bottom = 12.dp).pop(sazumi_shift, 1f, 0f).verticalScroll(rememberScrollState())) {
            Choices(sazumi_choices.map { sazumi_choice ->
                Choice(sazumi_choice.sazumi_icon, sazumi_choice.sazumi_text, sazumi_choice.sazumi_danger) { sazumi_leave(sazumi_choice.sazumi_action) }
            })
        }
    }
}

private fun Modifier.pop(sazumi_shift: Animatable<Float, AnimationVector1D>, sazumi_x: Float, sazumi_y: Float) = graphicsLayer {
    transformOrigin = TransformOrigin(sazumi_x, sazumi_y)
    alpha = sazumi_shift.value
    scaleX = .8f + .2f * sazumi_shift.value
    scaleY = scaleX
}

@Composable
private fun Reactions(sazumi_mark: String?, sazumi_react: (String) -> Unit) {
    var sazumi_all by remember { mutableStateOf(false) }
    Column(
        Modifier.widthIn(max = 320.dp).background(Color.White, RoundedCornerShape(24.dp))
            .clickable(remember { MutableInteractionSource() }, null, onClick = {}).animateContentSize(calm()).padding(6.dp, 3.dp),
    ) {
        (if (sazumi_all) sazumi_reactions else sazumi_reactions.take(6)).chunked(6).forEachIndexed { sazumi_index, sazumi_line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                sazumi_line.forEach { sazumi_emoji ->
                    Box(
                        Modifier.weight(1f).height(44.dp).tap("React with $sazumi_emoji", sazumi_state = if (sazumi_emoji == sazumi_mark) "Selected" else null) {
                            sazumi_react(sazumi_emoji)
                        }.background(if (sazumi_emoji == sazumi_mark) sazumi_peach else Color.Transparent, CircleShape),
                        Alignment.Center,
                    ) { Emoji(sazumi_emoji, 26.dp) }
                }
                if (sazumi_index == 0) {
                    IconButton(
                        if (sazumi_all) Icons.sazumi_up else Icons.sazumi_plus, if (sazumi_all) "Fewer reactions" else "More reactions",
                        Modifier.weight(1f), sazumi_color = sazumi_quiet,
                    ) { sazumi_all = !sazumi_all }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Choices(sazumi_choices: List<Choice>, sazumi_frosted: Boolean = false) = Column(
    Modifier.width(if (sazumi_frosted) 242.dp else 232.dp)
        .background(Color.White, RoundedCornerShape(if (sazumi_frosted) 14.dp else 10.dp))
        .padding(vertical = if (sazumi_frosted) 6.dp else 4.dp),
) {
    sazumi_choices.forEach { sazumi_choice ->
        Row(
            Modifier.fillMaxWidth().tap(sazumi_action = sazumi_choice.sazumi_action).heightIn(min = 48.dp).padding(horizontal = 18.dp),
            Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
        ) {
            Glyph(sazumi_choice.sazumi_icon, 23.dp, sazumi_color = if (sazumi_choice.sazumi_danger) sazumi_wine else sazumi_quiet)
            Txt(
                sazumi_choice.sazumi_text, sazumi_size = 16,
                sazumi_color = if (sazumi_choice.sazumi_danger) sazumi_wine else sazumi_plum,
                sazumi_lines = if (sazumi_frosted) 1 else Int.MAX_VALUE,
            )
        }
    }
}
