package com.sazumi.chatto

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

class Held(val sazumi_message: Message, val sazumi_place: IntOffset, val sazumi_width: Int)

class Choice(val sazumi_icon: ImageVector, val sazumi_text: String, val sazumi_danger: Boolean = false, val sazumi_action: () -> Unit)

private val sazumi_glass = Color(0xE6FFFFFF)
private val sazumi_edge = Color(0x8CFFFFFF)

@Composable
fun FocusMenu(
    sazumi_held: Held,
    sazumi_own: Boolean,
    sazumi_shift: Animatable<Float, AnimationVector1D>,
    sazumi_mark: String?,
    sazumi_react: ((String) -> Unit)?,
    sazumi_choices: List<Choice>,
    sazumi_close: () -> Unit,
    sazumi_bubble: @Composable () -> Unit,
) {
    BackHandler(onBack = sazumi_close)
    LaunchedEffect(Unit) { sazumi_shift.animateTo(1f, tween(280, easing = sazumi_smooth)) }
    val sazumi_safe = WindowInsets.safeDrawing
    val sazumi_side = if (sazumi_own) 1f else 0f
    Layout(
        {
            Box(Modifier.pop(sazumi_shift, sazumi_side, 1f)) { if (sazumi_react != null) Reactions(sazumi_mark, sazumi_react) }
            Box(Modifier.clipToBounds()) { sazumi_bubble() }
            Box(Modifier.pop(sazumi_shift, sazumi_side, 0f)) { Choices(sazumi_choices) }
        },
        Modifier.fillMaxSize().graphicsLayer { clip = true }
            .background(Color(0x330B2E45))
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close", onClick = sazumi_close),
    ) { sazumi_parts, sazumi_limits ->
        val sazumi_gap = 10.dp.roundToPx()
        val sazumi_edge_gap = 16.dp.roundToPx()
        val sazumi_top = sazumi_safe.getTop(this) + sazumi_gap
        val sazumi_bottom = sazumi_limits.maxHeight - sazumi_safe.getBottom(this) - sazumi_gap
        val sazumi_free = Constraints(maxWidth = (sazumi_limits.maxWidth - 2 * sazumi_edge_gap).coerceAtLeast(0), maxHeight = sazumi_limits.maxHeight)
        val sazumi_row = sazumi_parts[0].measure(sazumi_free)
        val sazumi_list = sazumi_parts[2].measure(sazumi_free)
        val sazumi_above = if (sazumi_row.height > 0) sazumi_row.height + sazumi_gap else 0
        val sazumi_room = (sazumi_bottom - sazumi_top - sazumi_above - sazumi_list.height - sazumi_gap).coerceAtLeast(64.dp.roundToPx())
        val sazumi_body = sazumi_parts[1].measure(Constraints(maxWidth = sazumi_held.sazumi_width, maxHeight = sazumi_room))
        layout(sazumi_limits.maxWidth, sazumi_limits.maxHeight) {
            fun across(sazumi_size: Int) = if (sazumi_own) sazumi_limits.maxWidth - sazumi_edge_gap - sazumi_size else sazumi_edge_gap
            val sazumi_first = sazumi_top + sazumi_above
            val sazumi_last = sazumi_bottom - sazumi_list.height - sazumi_gap - sazumi_body.height
            val sazumi_target = sazumi_held.sazumi_place.y.coerceIn(sazumi_first, maxOf(sazumi_first, sazumi_last))
            val sazumi_now = sazumi_held.sazumi_place.y + ((sazumi_target - sazumi_held.sazumi_place.y) * sazumi_shift.value).roundToInt()
            sazumi_row.place(across(sazumi_row.width), sazumi_now - sazumi_above)
            sazumi_body.place(sazumi_held.sazumi_place.x, sazumi_now)
            sazumi_list.place(across(sazumi_list.width), sazumi_now + sazumi_body.height + sazumi_gap)
        }
    }
}

private fun Modifier.pop(sazumi_shift: Animatable<Float, AnimationVector1D>, sazumi_x: Float, sazumi_y: Float) = graphicsLayer {
    transformOrigin = TransformOrigin(sazumi_x, sazumi_y)
    alpha = sazumi_shift.value
    scaleX = .7f + .3f * sazumi_shift.value
    scaleY = scaleX
}

private fun Modifier.glass(sazumi_radius: Int) = clip(RoundedCornerShape(sazumi_radius.dp)).background(sazumi_glass)
    .border(1.dp, sazumi_edge, RoundedCornerShape(sazumi_radius.dp))

@Composable
private fun Reactions(sazumi_mark: String?, sazumi_react: (String) -> Unit) {
    var sazumi_all by remember { mutableStateOf(false) }
    Column(
        Modifier.glass(28).clickable(remember { MutableInteractionSource() }, null, onClick = {}).padding(5.dp),
        Arrangement.spacedBy(2.dp),
    ) {
        (if (sazumi_all) sazumi_reactions else sazumi_reactions.take(6)).chunked(6).forEachIndexed { sazumi_index, sazumi_line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                sazumi_line.forEach { sazumi_emoji ->
                    Box(
                        Modifier.size(40.dp).tap("React with $sazumi_emoji", sazumi_state = if (sazumi_emoji == sazumi_mark) "Selected" else null) {
                            sazumi_react(sazumi_emoji)
                        }.clip(CircleShape).background(if (sazumi_emoji == sazumi_mark) sazumi_peach else Color.Transparent),
                        Alignment.Center,
                    ) { Txt(sazumi_emoji, sazumi_size = 24, sazumi_line_height = 1.2f, sazumi_lines = 1) }
                }
                if (sazumi_index == 0) {
                    IconButton(if (sazumi_all) Icons.sazumi_up else Icons.sazumi_plus_thin, if (sazumi_all) "Fewer reactions" else "More reactions", Modifier.size(40.dp), 21.dp, sazumi_soft) {
                        sazumi_all = !sazumi_all
                    }
                }
            }
        }
    }
}

@Composable
private fun Choices(sazumi_choices: List<Choice>) = Column(Modifier.width(232.dp).glass(24)) {
    sazumi_choices.forEachIndexed { sazumi_index, sazumi_choice ->
        if (sazumi_index > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(sazumi_line))
        val sazumi_ink = if (sazumi_choice.sazumi_danger) sazumi_wine else sazumi_plum
        Row(
            Modifier.fillMaxWidth().tap(sazumi_action = sazumi_choice.sazumi_action).heightIn(min = 52.dp).padding(horizontal = 18.dp),
            Arrangement.spacedBy(15.dp), Alignment.CenterVertically,
        ) {
            Glyph(sazumi_choice.sazumi_icon, 22.dp, sazumi_color = sazumi_ink)
            Txt(sazumi_choice.sazumi_text, sazumi_weight = 600, sazumi_color = sazumi_ink, sazumi_lines = 1)
        }
    }
}
