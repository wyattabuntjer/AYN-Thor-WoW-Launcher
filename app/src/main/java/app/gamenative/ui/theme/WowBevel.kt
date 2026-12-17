package app.gamenative.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The bevel look used on the second-screen pad, for Compose: a gradient face, an edge that is lit at the
 * top left and shadowed at the bottom right, a thin inner line, an inner highlight and shadow, and a gold
 * glow for anything that is on, selected or pressed. The launcher and the side menu are built from these.
 *
 * Selected (lit) and focused are told apart: a selected item glows gold, and the item the controller or
 * keyboard is on also gets a bright cream ring around it, so it is always clear where you are.
 */

/** Face colors of a normal bevel button. */
val WowFaceTop = Color(0xFF2C231B)
val WowFaceBottom = Color(0xFF171210)

private val EdgeMid = Color(0xFF8A6A2C)
private val EdgeDark = Color(0xFF7A5E26)
private val GlowEdge = listOf(Color(0xFFFFE9A8), Color(0xFFE3B24F), Color(0xFFC99A3B))
private val GlowColor = Color(0xFFFFC850)

/**
 * Draws the bevel behind the content. [stroke] is the edge width; [recessed] adds an inner shadow (sunken
 * slots, tracks, panels); [glow] and [pressed] light the edge, tint the face and add a soft outer glow.
 */
fun Modifier.wowBevel(
    radius: Dp = 7.dp,
    stroke: Dp = 2.dp,
    pressed: Boolean = false,
    glow: Boolean = false,
    focused: Boolean = false,
    recessed: Boolean = false,
    faceTop: Color = WowFaceTop,
    faceBottom: Color = WowFaceBottom,
    edgeLight: Color = WowGold,
    edgeDark: Color = EdgeDark,
): Modifier = drawBehind {
    drawBevel(radius, stroke, pressed, glow, focused, recessed, faceTop, faceBottom, edgeLight, edgeDark)
}

private fun DrawScope.drawBevel(
    radius: Dp,
    stroke: Dp,
    pressed: Boolean,
    glow: Boolean,
    focused: Boolean,
    recessed: Boolean,
    faceTop: Color,
    faceBottom: Color,
    edgeLight: Color,
    edgeDark: Color,
) {
    val lit = glow || pressed || focused
    val r = radius.toPx()
    val s = stroke.toPx()
    val w = size.width
    val h = size.height
    if (w <= 2 * s || h <= 2 * s) return

    if (lit) {
        // Soft outer glow: a few widening, fading rings.
        for (i in 1..3) {
            val grow = i * 1.6.dp.toPx()
            drawRoundRect(
                color = GlowColor.copy(alpha = 0.34f - i * 0.09f),
                topLeft = Offset(-grow, -grow),
                size = Size(w + 2 * grow, h + 2 * grow),
                cornerRadius = CornerRadius(r + grow),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
    }

    if (focused) {
        // The focus ring: bright cream, just outside the edge, with a gold halo around it.
        val gap = 2.5.dp.toPx()
        drawRoundRect(
            color = GlowColor.copy(alpha = 0.35f),
            topLeft = Offset(-gap - 2.dp.toPx(), -gap - 2.dp.toPx()),
            size = Size(w + 2 * (gap + 2.dp.toPx()), h + 2 * (gap + 2.dp.toPx())),
            cornerRadius = CornerRadius(r + gap + 2.dp.toPx()),
            style = Stroke(width = 4.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0xFFFFF3C4),
            topLeft = Offset(-gap, -gap),
            size = Size(w + 2 * gap, h + 2 * gap),
            cornerRadius = CornerRadius(r + gap),
            style = Stroke(width = 2.dp.toPx()),
        )
    }

    // The pressed face is the same bright gold as on the pad.
    val top = if (pressed) Color(0xFFC08A28) else faceTop
    val bottom = if (pressed) Color(0xFF70480F) else faceBottom
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(top, bottom)),
        cornerRadius = CornerRadius(r),
        size = size,
    )
    if ((glow || focused) && !pressed) {
        drawRoundRect(color = GlowColor.copy(alpha = 0.13f), cornerRadius = CornerRadius(r), size = size)
    }

    // Inner highlight (top left) and shadow (bottom right), across the face.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0x24FFDC8C), Color.Transparent, Color(0x66000000)),
            start = Offset.Zero,
            end = Offset(w, h),
        ),
        topLeft = Offset(s, s),
        size = Size(w - 2 * s, h - 2 * s),
        cornerRadius = CornerRadius((r - s).coerceAtLeast(0f)),
    )

    if (recessed) {
        // Sunken: a black inner shadow that fades toward the middle.
        for (i in 0..2) {
            val inset = s + i * 1.5.dp.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = (0.47f - i * 0.15f)),
                topLeft = Offset(inset, inset),
                size = Size(w - 2 * inset, h - 2 * inset),
                cornerRadius = CornerRadius((r - inset).coerceAtLeast(0f)),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }

    // The edge: lit at the top left, shadowed at the bottom right.
    val edgeColors = if (lit) GlowEdge else listOf(edgeLight, EdgeMid, edgeDark)
    drawRoundRect(
        brush = Brush.linearGradient(edgeColors, start = Offset.Zero, end = Offset(w, h)),
        topLeft = Offset(s / 2, s / 2),
        size = Size(w - s, h - s),
        cornerRadius = CornerRadius((r - s / 2).coerceAtLeast(0f)),
        style = Stroke(width = s),
    )
    // The thin inner line just inside the edge.
    drawRoundRect(
        color = WowFrameInner.copy(alpha = if (lit) 0.35f else 0.9f),
        topLeft = Offset(s + 0.5f, s + 0.5f),
        size = Size(w - 2 * s - 1f, h - 2 * s - 1f),
        cornerRadius = CornerRadius((r - s).coerceAtLeast(0f)),
        style = Stroke(width = 1.dp.toPx()),
    )
}

/**
 * The [wowPanelFrame] for a panel that slides in from the left edge of the screen: the frame is drawn [bleed]
 * wider on the left, so once the panel clips to its right-rounded shape no left corners or edge show.
 */
fun Modifier.wowSidePanelFrame(radius: Dp = 10.dp, bleed: Dp = 24.dp): Modifier = drawBehind {
    inset(left = -bleed.toPx(), top = 0f, right = 0f, bottom = 0f) {
        drawBevel(
            radius = radius,
            stroke = 3.dp,
            pressed = false,
            glow = false,
            focused = false,
            recessed = true,
            faceTop = WowStoneTop,
            faceBottom = WowStoneBottom,
            edgeLight = lerp(WowFrame, Color.White, 0.3f),
            edgeDark = lerp(WowFrame, Color.Black, 0.5f),
        )
    }
}

/** A sunken list row or slot: darker face, thin dark-gold edge and an inner shadow. */
fun Modifier.wowSlot(radius: Dp = 5.dp): Modifier = wowBevel(
    radius = radius,
    stroke = 1.dp,
    recessed = true,
    faceTop = Color(0xFF241C14),
    faceBottom = Color(0xFF120D09),
    edgeLight = Color(0xFF5E461C),
    edgeDark = Color(0xFF2A200F),
)

/** A framed panel: a heavier edge in [accent], a [innerTop] to [innerBottom] face and an inner shadow. */
fun Modifier.wowPanelFrame(
    radius: Dp = 10.dp,
    accent: Color = WowFrame,
    innerTop: Color = WowStoneTop,
    innerBottom: Color = WowStoneBottom,
): Modifier = wowBevel(
    radius = radius,
    stroke = 3.dp,
    recessed = true,
    faceTop = innerTop,
    faceBottom = innerBottom,
    edgeLight = lerp(accent, Color.White, 0.3f),
    edgeDark = lerp(accent, Color.Black, 0.5f),
)

/** A bevel button. [glow] lights it (selected or on); it also lights while pressed. */
@Composable
fun WowBevelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    glow: Boolean = false,
    radius: Dp = 7.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
    faceTop: Color = WowFaceTop,
    faceBottom: Color = WowFaceBottom,
    edgeLight: Color = WowGold,
    edgeDark: Color = EdgeDark,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .wowBevel(
                radius = radius,
                pressed = pressed && enabled,
                glow = glow,
                focused = focused && enabled,
                faceTop = faceTop,
                faceBottom = faceBottom,
                edgeLight = edgeLight,
                edgeDark = edgeDark,
            )
            .clip(RoundedCornerShape(radius))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        content = content,
    )
}

/** A bevel switch: a sunken track with a small bevel thumb that lights up when on. */
@Composable
fun WowToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val thumbX by animateDpAsState(if (checked) 18.dp else 3.dp, label = "wowToggleThumb")
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(width = 38.dp, height = 20.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .wowBevel(radius = 5.dp, stroke = 2.dp, recessed = true, focused = focused && enabled)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Switch,
                        interactionSource = interaction,
                        indication = null,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbX, y = 4.dp)
                .size(width = 16.dp, height = 12.dp)
                .wowBevel(
                    radius = 4.dp,
                    stroke = 1.dp,
                    glow = checked,
                    faceTop = if (checked) Color(0xFFFFE08A) else Color(0xFFCDA855),
                    faceBottom = if (checked) Color(0xFFC99A3B) else Color(0xFF7A5E26),
                ),
        )
    }
}

/** A bevel slider: a sunken groove with a gold fill for the part that is set, and a raised bevel thumb. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WowSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        steps = steps,
        thumb = {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .alpha(if (enabled) 1f else 0.5f)
                    .wowBevel(radius = 7.dp, stroke = 2.dp),
            )
        },
        track = { state -> WowSliderTrack(state, enabled) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WowSliderTrack(state: SliderState, enabled: Boolean) {
    val span = state.valueRange.endInclusive - state.valueRange.start
    val fraction = if (span <= 0f) 0f else ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .wowBevel(radius = 6.dp, stroke = 2.dp, recessed = true),
    ) {
        Box(
            modifier = Modifier
                .padding(3.dp)
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(WowGold.copy(alpha = 0.82f), RoundedCornerShape(4.dp)),
        )
    }
}

/** A thin gold rule that fades out at both ends, for under a title. */
@Composable
fun WowRule(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, WowGold, Color.Transparent))),
    )
}
