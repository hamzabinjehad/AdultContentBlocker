package app.hisn.android.nativeshell

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/*
 * How Unrot answers a finger, in four pieces:
 *  - touchLift: a card or button gives under the finger, leaning toward where it was touched, lit
 *    at that point, and comes back with a small bounce;
 *  - JarPlay: the jar on Today can be nudged sideways and rocks back on its base, and it dips when tapped;
 *  - rememberRoomTilt: the room shifts a few points as the phone is tilted, so the jar has depth;
 *  - dockLight: one gold light slides along the tab bar to the chosen tab.
 * All of it is still when Android's "Remove animations" is on.
 */

/**
 * Press feedback with weight: the surface sinks to [pressedScale], leans a few degrees toward the
 * finger and, with [light], shows a soft light where it was touched. A quick tap still plays in full.
 */
@Composable
internal fun Modifier.touchLift(
    interaction: InteractionSource,
    pressedScale: Float = 0.97f,
    light: Shape? = null,
    glow: Float = 0.10f
): Modifier {
    if (LocalReduceMotion.current) return this
    val press = remember { Animatable(0f) }
    var at by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> {
                    at = i.pressPosition
                    launch { press.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 1400f)) }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    // a tap shorter than the press animation still reads as a press
                    if (press.value < 0.7f) press.animateTo(0.85f, tween(70))
                    press.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 420f))
                }
            }
        }
    }
    return this
        .graphicsLayer {
            val p = press.value
            val s = 1f - (1f - pressedScale) * p
            scaleX = s; scaleY = s
            if (at.isSpecified && size.width > 0f && size.height > 0f) {
                // wide rows lean less, or their far edge would swing a long way
                val reach = 150.dp.toPx()
                val fx = ((at.x / size.width) - 0.5f) * 2f
                val fy = ((at.y / size.height) - 0.5f) * 2f
                rotationY = fx * 7f * (reach / size.width).coerceAtMost(1f) * p
                rotationX = -fy * 6f * (reach / size.height).coerceAtMost(1f) * p
                cameraDistance = 14f * density
            }
        }
        .drawWithContent {
            drawContent()
            val p = press.value.coerceIn(0f, 1f)
            if (light != null && p > 0.01f && at.isSpecified) {
                val r = maxOf(size.height * 1.1f, 84.dp.toPx())
                drawOutline(
                    light.createOutline(size, layoutDirection, this),
                    Brush.radialGradient(listOf(Color.White.copy(alpha = glow * p), Color.Transparent), center = at, radius = r)
                )
            }
        }
}

/** The jar's own movement under the hand: [sway] is how far it leans (-1..1), [dip] how far it is pressed down (0..1). */
internal class JarPlay {
    val sway = Animatable(0f)
    val dip = Animatable(0f)
}

@Composable
internal fun rememberJarPlay(interaction: InteractionSource): JarPlay {
    val play = remember { JarPlay() }
    val still = LocalReduceMotion.current
    LaunchedEffect(interaction, still) {
        if (still) return@LaunchedEffect
        interaction.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> launch { play.dip.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 900f)) }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    if (play.dip.value < 0.7f) play.dip.animateTo(0.85f, tween(70))
                    play.dip.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 260f))
                }
            }
        }
    }
    return play
}

/**
 * A sideways drag leans the jar, with more resistance the further it goes; letting go rocks it back
 * upright. Only sideways, so the page under it still scrolls up and down.
 */
@Composable
internal fun Modifier.jarSway(play: JarPlay, enabled: Boolean = true): Modifier {
    if (LocalReduceMotion.current || !enabled) return this
    val view = LocalView.current
    return pointerInput(play) {
        coroutineScope {
            var raw = 0f
            val reach = 150.dp.toPx()
            fun settle() {
                if (abs(raw) > reach * 0.5f) UnrotFeel.buzz(view, UnrotFeel.TICK)
                raw = 0f
                launch { play.sway.animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 110f)) }
            }
            detectHorizontalDragGestures(
                onDragStart = { raw = play.sway.value * reach },
                onDragEnd = { settle() },
                onDragCancel = { settle() }
            ) { change, dx ->
                change.consume()
                raw += dx
                // rubber band: the first points follow the finger, the rest less and less
                val k = abs(raw) / reach
                val shown = sign(raw) * (1f - 1f / (k * 0.9f + 1f))
                launch { play.sway.snapTo(shown.coerceIn(-1f, 1f)) }
            }
        }
    }
}

/**
 * How the phone is leaning away from the way it has been held, as -1..1 on each axis. It follows
 * the hand quickly and forgets a new resting position within a few seconds, so the room always
 * settles level. Listens only while the screen is in front.
 */
@Composable
internal fun rememberRoomTilt(): State<Offset> {
    val tilt = remember { mutableStateOf(Offset.Zero) }
    if (LocalReduceMotion.current) return tilt
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(context, owner) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            var restX = Float.NaN; var restY = 0f
            var x = 0f; var y = 0f
            override fun onSensorChanged(e: SensorEvent) {
                val gx = e.values[0] / SensorManager.GRAVITY_EARTH
                val gy = e.values[1] / SensorManager.GRAVITY_EARTH
                if (restX.isNaN()) { restX = gx; restY = gy }
                restX += (gx - restX) * 0.012f; restY += (gy - restY) * 0.012f
                // a quarter turn of the wrist is the whole range
                val tx = ((restX - gx) * 3.2f).coerceIn(-1f, 1f)
                val ty = ((gy - restY) * 3.2f).coerceIn(-1f, 1f)
                x += (tx - x) * 0.14f; y += (ty - y) * 0.14f
                tilt.value = Offset(x, y)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        var on = false
        fun listen(want: Boolean) {
            if (manager == null || sensor == null || want == on) return
            if (want) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME) else manager.unregisterListener(listener)
            on = want
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> listen(true)
                Lifecycle.Event.ON_PAUSE -> listen(false)
                else -> {}
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) listen(true)
        onDispose { owner.lifecycle.removeObserver(observer); listen(false) }
    }
    return tilt
}

/**
 * The tab bar's light: a short gold bar on the top edge and the glow it casts, which slide to the
 * chosen tab and stretch a little on the way.
 */
@Composable
internal fun Modifier.dockLight(selected: Int, count: Int, color: Color, trailing: androidx.compose.ui.unit.Dp = 0.dp): Modifier {
    val pos by animateFloatAsState(
        selected.toFloat(),
        if (LocalReduceMotion.current) snap() else spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "dock light"
    )
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return drawWithContent {
        drawContent()
        // [trailing] is room at the end for something that is not a tab (Help now in Unrot's dock).
        val end = trailing.toPx()
        val slot = (size.width - end) / count
        val at = if (rtl) count - 1 - pos else pos
        val cx = slot * (at + 0.5f) + (if (rtl) end else 0f)
        val moving = abs(pos - selected).coerceAtMost(1f)
        val w = 24.dp.toPx() + 26.dp.toPx() * moving
        val h = 3.dp.toPx()
        clipRect {
            val r = 44.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.20f), Color.Transparent), center = Offset(cx, 0f), radius = r), r, Offset(cx, 0f))
        }
        drawRoundRect(
            Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color, color.copy(alpha = 0.55f)), startX = cx - w / 2, endX = cx + w / 2),
            Offset(cx - w / 2, 0f), Size(w, h), CornerRadius(h)
        )
    }
}

/** A tab's glyph rises and swells a little when its tab is chosen, without an excessive bounce. */
@Composable
internal fun tabLift(selected: Boolean): State<Float> =
    animateFloatAsState(
        if (selected) 1f else 0f,
        if (LocalReduceMotion.current) snap() else spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "tab lift"
    )
