package com.prismplay.ui.common.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.prismplay.data.repository.GlassStyle
import com.prismplay.ui.theme.IosGreen
import com.prismplay.ui.theme.IosGreenDark
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

// Resting footprint and knob sizes of the iOS 26 switch.
private val TrackWidth = 60.dp
private val TrackHeight = 28.dp
private val ThumbInset = 2.5.dp
private val ThumbRestWidth = 35.dp
private val ThumbRestHeight = 23.dp
// While touched the knob becomes a glass droplet far bigger than the track.
private val DropletWidth = 52.dp
private val DropletHeight = 42.dp
// Without refraction the knob only swells a little.
private val PlainPressWidth = 40.dp
private val PlainPressHeight = 26.dp
private val MaxOvershoot = 3.5.dp

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * iOS 26 style switch. On touch the white knob turns into a clear liquid glass droplet that
 * overflows the track and bends the green or grey track edge against the card behind it.
 * A tap keeps the droplet up while it travels; a drag follows the finger with a soft rubber
 * band at the ends and stretches with speed. A light tick plays when the side flips.
 * Below Android 13, or with the Solid style, the knob swells a little but stays white.
 *
 * [surfaceColor] is the card colour behind the switch, which the droplet refracts at its rim.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    surfaceColor: Color? = null
) {
    val config = LocalLiquidGlassConfig.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val onColor = if (dark) IosGreenDark else IosGreen
    val offColor = if (dark) Color(0xFF39393D) else Color(0xFFE5E5EA)
    val cardColor = surfaceColor ?: if (dark) Color(0xFF1C1C1E) else Color.White
    val glass = isLiquidGlassSupported && config.controlsStyle != GlassStyle.SOLID

    val fraction = remember { Animatable(if (checked) 1f else 0f) }
    val lens = remember { Animatable(0f) }
    val overshoot = remember { Animatable(0f) }
    val stretch = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var pulseJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    val currentCard by rememberUpdatedState(cardColor)
    val currentOff by rememberUpdatedState(offColor)
    val currentOn by rememberUpdatedState(onColor)
    val thumbSpring = remember { spring<Float>(dampingRatio = 0.75f, stiffness = 650f) }
    val lensSpring = remember { spring<Float>(dampingRatio = 0.68f, stiffness = 500f) }

    LaunchedEffect(checked) {
        if (!dragging) fraction.animateTo(if (checked) 1f else 0f, thumbSpring)
    }

    val density = LocalDensity.current
    val trackW = with(density) { TrackWidth.toPx() }
    val trackH = with(density) { TrackHeight.toPx() }
    val insetPx = with(density) { ThumbInset.toPx() }
    val restW = with(density) { ThumbRestWidth.toPx() }
    val restH = with(density) { ThumbRestHeight.toPx() }
    val pressW = with(density) { (if (glass) DropletWidth else PlainPressWidth).toPx() }
    val pressH = with(density) { (if (glass) DropletHeight else PlainPressHeight).toPx() }
    val maxOvershootPx = with(density) { MaxOvershoot.toPx() }
    val extraTravel = with(density) { 1.dp.toPx() }
    val travel = trackW - restW - insetPx * 2f
    val interactive = enabled && onCheckedChange != null

    // Knob geometry in track coordinates, shared by layout and the refraction scene.
    fun squash() = (abs(stretch.value) * 0.08f + abs(overshoot.value) * 0.10f).coerceIn(0f, 0.18f)
    fun knobWidth() = lerpF(restW, pressW, lens.value.coerceIn(0f, 1f)) * (1f + squash() * 0.55f)
    fun knobHeight() = lerpF(restH, pressH, lens.value.coerceIn(0f, 1f)) * (1f - squash() * 0.25f)
    fun knobCentreX(): Float {
        // Pressed, the droplet travels slightly further so it hangs past the track ends.
        val signed = fraction.value.coerceIn(0f, 1f) * 2f - 1f
        val half = travel / 2f + extraTravel * lens.value.coerceIn(0f, 1f)
        return trackW / 2f + signed * half + overshoot.value * maxOvershootPx
    }

    // What the droplet looks through: the card, with the track drawn where it really is.
    val scene = rememberCanvasBackdrop {
        val left = knobCentreX() - size.width / 2f
        val top = trackH / 2f - size.height / 2f
        drawRect(currentCard)
        drawRoundRect(
            color = lerp(currentOff, currentOn, fraction.value.coerceIn(0f, 1f)),
            topLeft = Offset(-left, -top),
            size = Size(trackW, trackH),
            cornerRadius = CornerRadius(trackH / 2f)
        )
    }

    Box(
        modifier = modifier
            .size(TrackWidth, TrackHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (interactive) {
                    onClick {
                        currentOnChange?.invoke(!currentChecked)
                        true
                    }
                }
            }
            .pointerInput(interactive, travel) {
                if (!interactive) return@pointerInput
                awaitEachGesture {
                    // Unconsumed only, so vertical swipes still scroll the settings list.
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    pulseJob?.cancel()
                    scope.launch { lens.animateTo(1f, lensSpring) }
                    val start = fraction.value
                    var moved = false
                    var cancelled = false
                    var lastTime = SystemClock.uptimeMillis()
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                // Swallow the release so a clickable row around us doesn't toggle again.
                                change.consume()
                                break
                            }
                            if (change.isConsumed) {
                                cancelled = true
                                break
                            }
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!moved) {
                                if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx) * 1.15f) {
                                    cancelled = true
                                    break
                                }
                                if (abs(dx) > viewConfiguration.touchSlop * 0.4f) {
                                    moved = true
                                    dragging = true
                                }
                            }
                            if (moved) {
                                change.consume()
                                val now = SystemClock.uptimeMillis()
                                val dt = (now - lastTime).coerceAtLeast(1L) / 1000f
                                lastTime = now
                                val velocity = (change.position.x - change.previousPosition.x) / dt
                                val raw = start + dx / travel
                                val clamped = raw.coerceIn(0f, 1f)
                                val excess = when {
                                    raw < 0f -> raw
                                    raw > 1f -> raw - 1f
                                    else -> 0f
                                }
                                if ((fraction.value < 0.5f) != (clamped < 0.5f)) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                scope.launch {
                                    fraction.snapTo(clamped)
                                    overshoot.snapTo(tanh(excess * 2.2f))
                                    stretch.snapTo((velocity / 1100f).coerceIn(-0.9f, 0.9f))
                                }
                            }
                        }
                    } finally {
                        dragging = false
                    }

                    scope.launch { overshoot.animateTo(0f, lensSpring) }
                    scope.launch { stretch.animateTo(0f, lensSpring) }
                    val tapped = !cancelled && !moved
                    val target = when {
                        cancelled -> currentChecked
                        moved -> fraction.value >= 0.5f
                        else -> !currentChecked
                    }
                    if (tapped) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (target != currentChecked) currentOnChange?.invoke(target)
                    scope.launch { fraction.animateTo(if (target) 1f else 0f, thumbSpring) }
                    // A tap keeps the droplet up while it slides across, then it settles white.
                    pulseJob = scope.launch {
                        if (tapped) delay(250L)
                        lens.animateTo(0f, lensSpring)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .size(TrackWidth, TrackHeight)
                .drawBehind {
                    drawRoundRect(
                        color = lerp(offColor, onColor, fraction.value.coerceIn(0f, 1f)),
                        cornerRadius = CornerRadius(size.height / 2f)
                    )
                }
        )

        // The knob takes no extra room and may hang outside the track.
        val knobLayout = Modifier.layout { measurable, _ ->
            val w = knobWidth().roundToInt().coerceAtLeast(1)
            val h = knobHeight().roundToInt().coerceAtLeast(1)
            val placeable = measurable.measure(Constraints.fixed(w, h))
            layout(trackW.roundToInt(), trackH.roundToInt()) {
                placeable.place(
                    (knobCentreX() - w / 2f).roundToInt(),
                    ((trackH - h) / 2f).roundToInt()
                )
            }
        }

        if (glass) {
            Box(
                knobLayout.drawBackdrop(
                    backdrop = scene,
                    shape = { CircleShape },
                    effects = {
                        val p = lens.value.coerceIn(0f, 1f)
                        val h = (11.dp.toPx() * p).coerceAtMost(size.minDimension * 0.36f)
                        val a = (18.dp.toPx() * p).coerceAtMost(size.minDimension * 0.5f)
                        if (h >= 0.75f && a >= 0.75f) {
                            lens(
                                refractionHeight = h,
                                refractionAmount = a,
                                depthEffect = true,
                                chromaticAberration = config.chromaticAberration
                            )
                        }
                    },
                    highlight = {
                        val p = lens.value.coerceIn(0f, 1f)
                        if (p > 0.02f) Highlight(width = 0.8.dp, alpha = (0.85f * p).coerceIn(0f, 1f)) else null
                    },
                    shadow = {
                        val p = lens.value.coerceIn(0f, 1f)
                        Shadow(
                            radius = lerpF(3f, 10f, p).dp,
                            offset = DpOffset(0.dp, lerpF(1.5f, 3f, p).dp),
                            color = Color.Black.copy(alpha = if (dark) 0.30f else lerpF(0.20f, 0.14f, p))
                        )
                    },
                    // Opaque white at rest, crystal clear once the droplet has grown.
                    onDrawSurface = {
                        val p = lens.value.coerceIn(0f, 1f)
                        val white = 1f - ((p - 0.04f) / 0.64f).coerceIn(0f, 1f)
                        if (white > 0f) drawRect(Color.White.copy(alpha = white))
                    }
                )
            )
        } else {
            Box(
                knobLayout
                    .shadow(2.dp, CircleShape)
                    .background(Color.White, CircleShape)
            )
        }
    }
}
