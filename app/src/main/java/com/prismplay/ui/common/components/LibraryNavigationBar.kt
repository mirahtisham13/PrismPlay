package com.prismplay.ui.common.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.prismplay.data.repository.GlassStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class LibraryDestination(val label: String, val icon: ImageVector) {
    FOLDERS("Folders", Icons.Filled.Folder),
    VIDEOS("Videos", Icons.Filled.VideoLibrary),
    SETTINGS("Settings", Icons.Filled.Settings)
}

private val BarHeight = 60.dp
private val ContainerHeight = 76.dp
private val DropletHeight = 72.dp
private val InnerPadding = 4.dp
private val MaxJellyX = 8.dp
private val MaxJellyY = 3.dp

/**
 * Each tab screen draws its own bar, and tab switches are instant. The bar that leaves hands
 * its droplet state over here so the new bar carries on the same motion without a jump.
 */
private object TabBarHandoff {
    var position = -1f
    var velocity = 0f
    var expand = 0f
}

/**
 * Spring physics for the selection droplet, in tab-slot units. Runs on frame callbacks and
 * writes plain float states that are only read in draw/layout, so it never recomposes.
 */
@Stable
private class TabBarMotion(
    private val scope: CoroutineScope,
    start: Float,
    startVelocity: Float,
    startExpand: Float
) {
    val position = mutableFloatStateOf(start)
    val expand = mutableFloatStateOf(startExpand)
    val stretch = mutableFloatStateOf(0f)
    val jellyX = mutableFloatStateOf(0f)
    val jellyY = mutableFloatStateOf(0f)
    val arrivalSlot = mutableIntStateOf(-1)
    val arrivalTick = mutableIntStateOf(0)

    var liquid = true
    var velocity = startVelocity
        private set

    private var target = start
    private var expandVelocity = 0f
    private var jellyVelocityX = 0f
    private var jellyVelocityY = 0f
    private var jellyTargetX = 0f
    private var jellyTargetY = 0f
    private var pressed = false
    private var gliding = false
    private var flying = startExpand > 0.01f
    private var pendingArrival = -1
    private var job: Job? = null

    fun flyTo(index: Int) {
        if (pressed) return
        target = index.toFloat()
        val distance = abs(position.floatValue - target)
        if (distance > 0.02f) {
            flying = distance > 0.15f
            pendingArrival = index
        }
        wake()
    }

    fun press(at: Float) {
        pressed = true
        gliding = abs(at - position.floatValue) > 0.3f
        flying = false
        pendingArrival = -1
        target = at
        jellyTargetX = 0f
        jellyTargetY = 0f
        wake()
    }

    fun drag(at: Float, jellyX: Float, jellyY: Float) {
        target = at
        if (abs(position.floatValue - at) < 0.1f) gliding = false
        jellyTargetX = jellyX
        jellyTargetY = jellyY
        wake()
    }

    fun release(index: Int) {
        pressed = false
        gliding = false
        jellyTargetX = 0f
        jellyTargetY = 0f
        target = index.toFloat()
        flying = abs(position.floatValue - target) > 0.15f
        pendingArrival = index
        wake()
    }

    private fun wake() {
        if (job?.isActive == true) return
        job = scope.launch {
            var last = -1L
            var running = true
            while (running) {
                withFrameNanos { now ->
                    val dt = if (last < 0L) 1f / 120f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                    last = now
                    running = step(dt)
                }
            }
        }
    }

    /** Damped spring, two half steps per frame for stability. Returns position and velocity. */
    private fun spring(x: Float, v: Float, to: Float, stiffness: Float, damping: Float, dt: Float): Pair<Float, Float> {
        val friction = 2f * damping * sqrt(stiffness)
        var p = x
        var vel = v
        val h = dt / 2f
        repeat(2) {
            vel += (stiffness * (to - p) - friction * vel) * h
            p += vel * h
        }
        return p to vel
    }

    private fun step(dt: Float): Boolean {
        // Follows the finger tightly, glides softer towards a first touch or a released tab.
        val stiffness = when {
            pressed && !gliding -> 1250f
            pressed -> 620f
            else -> 540f
        }
        val damping = when {
            pressed && !gliding -> 0.90f
            pressed -> 0.84f
            else -> 0.80f
        }
        val (p, v) = spring(position.floatValue, velocity, target, stiffness, damping, dt)
        position.floatValue = p
        velocity = v
        if (abs(target - p) < 0.12f) gliding = false

        if (pendingArrival >= 0 && !pressed && abs(target - p) < 0.06f) {
            flying = false
            arrivalSlot.intValue = pendingArrival
            arrivalTick.intValue += 1
            pendingArrival = -1
        }

        // The droplet swells while touched or travelling, then settles back into the bar.
        val expandTarget = if (liquid && (pressed || flying)) 1f else 0f
        val (e, ev) = spring(
            expand.floatValue, expandVelocity, expandTarget,
            if (expandTarget > 0.5f) 520f else 360f,
            if (expandTarget > 0.5f) 0.72f else 0.76f,
            dt
        )
        expand.floatValue = e.coerceIn(0f, 1.15f)
        expandVelocity = ev

        val jellyStiffness = if (pressed) 680f else 340f
        val jellyDamping = if (pressed) 0.84f else 0.65f
        val (jx, jvx) = spring(jellyX.floatValue, jellyVelocityX, jellyTargetX, jellyStiffness, jellyDamping, dt)
        val (jy, jvy) = spring(jellyY.floatValue, jellyVelocityY, jellyTargetY, jellyStiffness, jellyDamping, dt)
        jellyX.floatValue = jx
        jellyY.floatValue = jy
        jellyVelocityX = jvx
        jellyVelocityY = jvy

        // Speed in slots per second, smoothed, drives the stretch of the droplet.
        val rawStretch = (v / 9f).coerceIn(-1f, 1f)
        val smoothing = (1f - exp(-dt * 22f)).coerceIn(0.15f, 1f)
        stretch.floatValue += (rawStretch - stretch.floatValue) * smoothing

        val settled = !pressed && !flying &&
            abs(target - p) < 0.002f && abs(v) < 0.02f &&
            abs(expandTarget - expand.floatValue) < 0.002f && abs(ev) < 0.01f &&
            abs(jx) < 0.1f && abs(jvx) < 2f && abs(jy) < 0.1f && abs(jvy) < 2f &&
            abs(stretch.floatValue) < 0.004f
        if (settled) {
            position.floatValue = target
            velocity = 0f
            expand.floatValue = expandTarget
            expandVelocity = 0f
            jellyX.floatValue = 0f
            jellyY.floatValue = 0f
            jellyVelocityX = 0f
            jellyVelocityY = 0f
            stretch.floatValue = 0f
            return false
        }
        return true
    }
}

/** Grows towards [limit] but never past it, so the bar wobbles without flying off. */
private fun softLimit(value: Float, limit: Float, scale: Float): Float {
    val n = value / scale.coerceAtLeast(1f)
    return limit * n / (1f + abs(n))
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Floating liquid glass tab bar. Tap or drag across it: the selection swells into a clear
 * glass droplet that magnifies the tabs under it, stretches with speed, wobbles the bar and
 * pops the icon when it lands. Its look follows the Liquid Glass settings.
 *
 * [backdrop] is the screen content behind the bar. [shareMotion] hands the droplet over to
 * the next tab screen's bar; previews turn it off.
 */
@Composable
fun LibraryNavigationBar(
    selected: LibraryDestination,
    onSelect: (LibraryDestination) -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    shareMotion: Boolean = true
) {
    val config = LocalLiquidGlassConfig.current
    val style = if (backdrop == null) GlassStyle.SOLID else config.navBarStyle.supported()
    val dropletEnabled = config.liquidSelection && (style == GlassStyle.LIQUID || style == GlassStyle.CLEAR)

    val destinations = LibraryDestination.entries
    val count = destinations.size
    val selectedIndex = selected.ordinal
    val scope = rememberCoroutineScope()
    val motion = remember {
        val resume = shareMotion && TabBarHandoff.position >= 0f
        TabBarMotion(
            scope = scope,
            start = if (resume) TabBarHandoff.position else selectedIndex.toFloat(),
            startVelocity = if (resume) TabBarHandoff.velocity else 0f,
            startExpand = if (resume) TabBarHandoff.expand else 0f
        )
    }
    motion.liquid = config.liquidSelection && style != GlassStyle.SOLID
    if (shareMotion) {
        DisposableEffect(motion) {
            onDispose {
                TabBarHandoff.position = motion.position.floatValue
                TabBarHandoff.velocity = motion.velocity
                TabBarHandoff.expand = motion.expand.floatValue
            }
        }
    }
    LaunchedEffect(selectedIndex) { motion.flyTo(selectedIndex) }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val dragEnabled by rememberUpdatedState(config.dragToSwitch)

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val activeTint = if (config.accentIcons) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val inactiveTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val surfaceTint = MaterialTheme.colorScheme.surfaceContainerHigh
    val pillColor = if (dark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.07f)
    val rimColor = Color.White.copy(alpha = if (dark) 0.22f else 0.70f)

    val tabsBackdrop = rememberLayerBackdrop()
    val dropletBackdrop = if (backdrop != null) rememberCombinedBackdrop(backdrop, tabsBackdrop) else tabsBackdrop
    val dropletVisible by remember { derivedStateOf { motion.expand.floatValue > 0.005f } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .height(ContainerHeight),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val padPx = with(density) { InnerPadding.toPx() }
        val slotPx = (widthPx - padPx * 2f) / count
        val idleWidth = slotPx - with(density) { 4.dp.toPx() }
        val idleHeight = with(density) { (BarHeight - 8.dp).toPx() }
        val activeWidth = idleWidth * 1.22f
        val activeHeight = with(density) { DropletHeight.toPx() }
        val jellyLimitX = with(density) { MaxJellyX.toPx() }
        val jellyLimitY = with(density) { MaxJellyY.toPx() }
        val flightNudge = with(density) { 4.dp.toPx() }
        fun centerOf(pos: Float) = padPx + slotPx * (pos + 0.5f)

        // Both layers move together so the droplet stays locked onto the recorded tabs.
        val jellyTranslation = Modifier.graphicsLayer {
            val e = motion.expand.floatValue.coerceIn(0f, 1f)
            translationX = motion.jellyX.floatValue + motion.stretch.floatValue * flightNudge * e
            translationY = if (style == GlassStyle.SOLID) 0f else motion.jellyY.floatValue
        }

        // Layer 1: the bar, its resting pill and the tabs. Recorded so the droplet can magnify it.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .then(jellyTranslation)
                .then(if (dropletEnabled) Modifier.layerBackdrop(tabsBackdrop) else Modifier)
                .pointerInput(count) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slot = (size.width - padPx * 2f) / count
                        fun posOf(x: Float) = ((x - padPx) / slot - 0.5f).coerceIn(0f, count - 1f)
                        motion.press(posOf(down.position.x))
                        var lastX = down.position.x
                        var dragging = false
                        var cancelled = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                cancelled = true
                                break
                            }
                            if (!change.pressed) {
                                lastX = change.position.x
                                break
                            }
                            if (!dragEnabled) continue
                            if (!dragging && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                                dragging = true
                            }
                            if (dragging) {
                                change.consume()
                                lastX = change.position.x
                                motion.drag(
                                    at = posOf(lastX),
                                    jellyX = softLimit(lastX - size.width / 2f, jellyLimitX, size.width * 0.45f),
                                    jellyY = softLimit(change.position.y - down.position.y, jellyLimitY, size.height.toFloat())
                                )
                            }
                        }
                        val index = if (cancelled) currentSelected else posOf(lastX).roundToInt()
                        motion.release(index)
                        if (index != currentSelected) currentOnSelect(destinations[index])
                    }
                }
        ) {
            // Bar surface: live glass, or an opaque pill for Solid.
            val surface = Modifier
                .matchParentSize()
                .graphicsLayer {
                    if (style != GlassStyle.SOLID) {
                        val e = motion.expand.floatValue.coerceIn(0f, 1f)
                        val pull = (abs(motion.jellyX.floatValue) / widthPx.coerceAtLeast(1f)).coerceAtMost(0.35f) * 0.05f
                        scaleX = 1f + pull + 0.016f * e
                        scaleY = 1f - 0.008f * e
                    }
                }
            val glass = backdrop
            if (style == GlassStyle.SOLID || glass == null) {
                Box(
                    surface
                        .shadow(if (config.shadow) 10.dp else 0.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(surfaceTint.copy(alpha = 0.97f))
                        .then(
                            if (config.edgeHighlight) {
                                Modifier.border(
                                    0.75.dp,
                                    Brush.verticalGradient(listOf(rimColor, Color.White.copy(alpha = 0.04f))),
                                    CircleShape
                                )
                            } else {
                                Modifier
                            }
                        )
                )
            } else {
                Box(
                    surface.drawBackdrop(
                        backdrop = glass,
                        shape = { CircleShape },
                        effects = { glassEffects(style, config) },
                        highlight = if (config.edgeHighlight) {
                            { Highlight.Default }
                        } else {
                            null
                        },
                        shadow = if (config.shadow) {
                            {
                                Shadow(
                                    radius = if (dark) 14.dp else 10.dp,
                                    offset = DpOffset(0.dp, 4.dp),
                                    color = Color.Black.copy(alpha = if (dark) 0.36f else 0.12f)
                                )
                            }
                        } else {
                            null
                        },
                        onDrawSurface = { glassSurface(style, config, surfaceTint, dark) }
                    )
                )
            }

            // Resting selection pill. With the droplet on it fades out as the droplet swells.
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val e = motion.expand.floatValue.coerceIn(0f, 1f)
                        val fade = if (dropletEnabled) (1f - e * 3f).coerceIn(0f, 1f) else 1f
                        if (fade <= 0f) return@drawBehind
                        val speed = abs(motion.stretch.floatValue)
                        val swell = if (!dropletEnabled && motion.liquid) lerp(1f, 1.05f, e) else 1f
                        val w = idleWidth * (1f + speed * 0.06f) * swell
                        val h = size.height - 8.dp.toPx()
                        val topLeft = Offset(centerOf(motion.position.floatValue) - w / 2f, (size.height - h) / 2f)
                        val radius = CornerRadius(h / 2f)
                        drawRoundRect(pillColor.copy(alpha = pillColor.alpha * fade), topLeft, Size(w, h), radius)
                        if (config.edgeHighlight && style == GlassStyle.FROSTED) {
                            drawRoundRect(
                                rimColor.copy(alpha = rimColor.alpha * fade),
                                topLeft, Size(w, h), radius,
                                style = Stroke(0.75.dp.toPx())
                            )
                        }
                    }
            )

            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = InnerPadding)
            ) {
                destinations.forEachIndexed { index, destination ->
                    TabItem(
                        index = index,
                        destination = destination,
                        motion = motion,
                        selected = index == selectedIndex,
                        activeTint = activeTint,
                        inactiveTint = inactiveTint,
                        onClick = {
                            motion.release(index)
                            if (index != currentSelected) currentOnSelect(destination)
                        }
                    )
                }
            }
        }

        // Layer 2: the clear droplet. Only exists while it is swollen, so it costs nothing at rest.
        if (dropletEnabled && dropletVisible) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(jellyTranslation)
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .layout { measurable, _ ->
                            val e = motion.expand.floatValue.coerceIn(0f, 1f)
                            val speed = abs(motion.stretch.floatValue)
                            val w = (lerp(idleWidth, activeWidth, e) * (1f + speed * 0.14f * e)).roundToInt().coerceAtLeast(1)
                            val h = (lerp(idleHeight, activeHeight, e) * (1f - speed * 0.06f * e)).roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(Constraints.fixed(w, h))
                            layout(w, h) { placeable.place(0, 0) }
                        }
                        .graphicsLayer {
                            translationX = centerOf(motion.position.floatValue) - size.width / 2f
                        }
                        .drawBackdrop(
                            backdrop = dropletBackdrop,
                            shape = { CircleShape },
                            effects = {
                                val e = motion.expand.floatValue.coerceIn(0f, 1f)
                                if (config.vibrancy && e > 0.02f) vibrancy()
                                val h = (config.refractionHeight.dp.toPx() * e).coerceAtMost(size.minDimension * 0.34f)
                                val a = (config.refractionAmount.dp.toPx() * e).coerceAtMost(size.minDimension * 0.48f)
                                if (h >= 0.75f && a >= 0.75f) {
                                    lens(
                                        refractionHeight = h,
                                        refractionAmount = a,
                                        depthEffect = config.depthEffect,
                                        chromaticAberration = config.chromaticAberration
                                    )
                                }
                            },
                            highlight = {
                                val e = motion.expand.floatValue.coerceIn(0f, 1f)
                                if (config.edgeHighlight && e > 0.02f) {
                                    Highlight(width = 0.75.dp, alpha = (0.9f * e).coerceIn(0f, 1f))
                                } else {
                                    null
                                }
                            },
                            shadow = {
                                val e = motion.expand.floatValue.coerceIn(0f, 1f)
                                if (config.shadow && e > 0.02f) {
                                    Shadow(
                                        radius = 10.dp,
                                        offset = DpOffset(0.dp, 3.dp),
                                        color = Color.Black.copy(alpha = (0.16f * e).coerceIn(0f, 1f))
                                    )
                                } else {
                                    null
                                }
                            },
                            onDrawSurface = {
                                val e = motion.expand.floatValue.coerceIn(0f, 1f)
                                drawRect(Color.White.copy(alpha = (if (dark) 0.10f else 0.05f) * e))
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(
    index: Int,
    destination: LibraryDestination,
    motion: TabBarMotion,
    selected: Boolean,
    activeTint: Color,
    inactiveTint: Color,
    onClick: () -> Unit
) {
    // Small pop when the droplet lands on this tab.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(motion) {
        var seen = motion.arrivalTick.intValue
        snapshotFlow { motion.arrivalTick.intValue }.collect { tick ->
            if (tick != seen) {
                seen = tick
                if (motion.arrivalSlot.intValue == index) {
                    pop.snapTo(1.12f)
                    pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 400f))
                }
            }
        }
    }
    val proximity = { (1f - abs(motion.position.floatValue - index)).coerceIn(0f, 1f) }
    val faceScale = Modifier.graphicsLayer {
        val e = motion.expand.floatValue.coerceIn(0f, 1f)
        val s = lerp(1f, 1.08f, proximity() * e) * pop.value
        scaleX = s
        scaleY = s
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .semantics {
                role = Role.Tab
                this.selected = selected
                onClick(label = destination.label) {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Two faces crossfade by how close the droplet is, so the colour follows the finger.
        TabFace(destination, inactiveTint, faceScale.graphicsLayer { alpha = 1f - proximity() })
        TabFace(destination, activeTint, faceScale.graphicsLayer { alpha = proximity() })
    }
}

@Composable
private fun TabFace(destination: LibraryDestination, tint: Color, modifier: Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(destination.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
        Text(
            destination.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1
        )
    }
}
