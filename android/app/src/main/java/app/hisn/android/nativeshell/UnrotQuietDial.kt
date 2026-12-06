package app.hisn.android.nativeshell

import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hisn.android.R
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val DAY = 1440
private const val STEP = 30
private val NightBlue = androidx.compose.ui.graphics.Color(0xFF2B3A6B)
private val NightViolet = androidx.compose.ui.graphics.Color(0xFF5A4E86)
private val NightGold = androidx.compose.ui.graphics.Color(0xFFE7C684)

/** Minutes from [start] to [end] going forward round the clock. */
internal fun quietLength(start: Int, end: Int): Int = ((end - start) % DAY + DAY) % DAY

/**
 * Quiet hours painted on a 24-hour clock: midnight at the top, noon at the bottom, the quiet
 * stretch as a thick arc with a handle at each end. Dragging moves the nearer handle in
 * half-hour steps. TalkBack gets the times read out and four actions (each end earlier or
 * later), so the dial never needs a drag to use.
 */
@Composable
internal fun QuietDial(start: Int, end: Int, onChange: (Int, Int) -> Unit, size: Dp = 272.dp, rich: Boolean = false) {
    // Setup's dial (rich, dark only): stars in the night band, a glow under it, 24 hour marks, a dot at
    // the time now, "Quiet now" or when it starts, and a tick for every half-hour step of a drag.
    val haptics = rememberHisnHaptics()
    val nowMinute = remember { java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) } }
    val reduce = LocalReduceMotion.current
    val twinkle = if (rich && !reduce) {
        val loop = androidx.compose.animation.core.rememberInfiniteTransition(label = "stars")
        loop.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(8400, easing = androidx.compose.animation.core.LinearEasing)), label = "t").value
    } else -1f
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = colors.onSurfaceVariant)
    val current by rememberUpdatedState(start to end)
    val change by rememberUpdatedState(onChange)
    var dragging by remember { mutableIntStateOf(-1) } // 0 start, 1 end
    fun clean(minute: Int) = ((minute % DAY + DAY) % DAY / STEP) * STEP
    fun move(which: Int, minute: Int) {
        val (s, e) = current
        // Clean first: the check must see the minute that is saved, or start can land on end.
        val m = clean(minute)
        if (which == 0) { if (m != s && quietLength(m, e) >= STEP) { change(m, e); if (rich) haptics.tick() } }
        else { if (m != e && quietLength(s, m) >= STEP) { change(s, m); if (rich) haptics.tick() } }
    }
    val hours = quietLength(start, end) / 60f
    val label = stringResource(R.string.quiet_dial_description, time(start), time(end))
    val actions = listOf(
        R.string.quiet_dial_start_earlier to { move(0, start - STEP) },
        R.string.quiet_dial_start_later to { move(0, start + STEP) },
        R.string.quiet_dial_end_earlier to { move(1, end - STEP) },
        R.string.quiet_dial_end_later to { move(1, end + STEP) }
    ).map { (text, run) -> CustomAccessibilityAction(resources.getString(text)) { run(); true } }
    Box(
        Modifier
            .size(size)
            .semantics {
                contentDescription = label
                customActions = actions
            },
        contentAlignment = Alignment.Center
    ) {
        val track = colors.onSurface.copy(alpha = 0.10f)
        // Gold in both themes: the night uses the bright gold, the day a deeper one that holds on ivory.
        val dark = LocalDarkTheme.current
        val arc = if (dark) colors.primary else androidx.compose.ui.graphics.Color(0xFFE0A532)
        val handle = if (dark) colors.onPrimaryContainer else androidx.compose.ui.graphics.Color(0xFFB07A12)
        val handleFill = if (dark) colors.primaryContainer else androidx.compose.ui.graphics.Color.White
        val moon = androidx.compose.ui.res.painterResource(R.drawable.unlure_obj_moon)
        val sun = androidx.compose.ui.res.painterResource(R.drawable.unlure_obj_sun)
        Canvas(
            Modifier
                .size(size)
                .pointerInput(Unit) {
                    fun minuteAt(p: Offset): Int {
                        val c = Offset(this.size.width / 2f, this.size.height / 2f)
                        val angle = Math.toDegrees(atan2((p.x - c.x).toDouble(), -(p.y - c.y).toDouble()))
                        return (((angle + 360) % 360) / 360.0 * DAY).toInt()
                    }
                    detectDragGestures(
                        onDragStart = { p ->
                            val m = minuteAt(p)
                            val (s, e) = current
                            val ds = min(quietLength(s, m), quietLength(m, s))
                            val de = min(quietLength(e, m), quietLength(m, e))
                            dragging = if (ds <= de) 0 else 1
                        },
                        onDragEnd = { dragging = -1 },
                        onDragCancel = { dragging = -1 }
                    ) { change, _ ->
                        change.consume()
                        if (dragging >= 0) move(dragging, minuteAt(change.position) + STEP / 2)
                    }
                }
        ) {
            val stroke = 26.dp.toPx()
            val radius = this.size.minDimension / 2f - stroke / 2f - 24.dp.toPx()
            val topLeft = Offset(center.x - radius, center.y - radius)
            val box = Size(radius * 2, radius * 2)
            drawCircle(track, radius, center, style = Stroke(stroke))
            val sweep = quietLength(start, end) / DAY.toFloat() * 360f
            val from = -90f + start / DAY.toFloat() * 360f
            val extras = rich && dark
            if (extras) {
                // 24 hour marks inside the ring, longer every three hours
                for (h in 0 until 24) {
                    val a = Math.toRadians(h * 15.0 - 90.0)
                    val r1 = radius - stroke / 2f - 6.dp.toPx()
                    val r2 = r1 - (if (h % 3 == 0) 6.dp else 3.dp).toPx()
                    drawLine(androidx.compose.ui.graphics.Color.White.copy(alpha = if (h % 3 == 0) .4f else .14f),
                        Offset(center.x + r1 * cos(a).toFloat(), center.y + r1 * sin(a).toFloat()), Offset(center.x + r2 * cos(a).toFloat(), center.y + r2 * sin(a).toFloat()),
                        1.5.dp.toPx(), cap = StrokeCap.Round)
                }
                // a soft glow under the night band: the same arc, wider and faint, twice
                rotate(from, center) {
                    listOf(2.0f to .07f, 1.5f to .11f).forEach { (w, alpha) ->
                        drawArc(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(NightViolet, NightGold, NightViolet), center = center),
                            0f, sweep, false, topLeft, box, alpha = alpha, style = Stroke(stroke * w, cap = StrokeCap.Round))
                    }
                }
            }
            if (dark) {
                // The quiet stretch is a band of night: deep blue where it starts, gold where the day comes back.
                val part = (sweep / 360f).coerceIn(.02f, .98f)
                rotate(from, center) {
                    drawArc(androidx.compose.ui.graphics.Brush.sweepGradient(
                        0f to NightBlue, part * .55f to NightViolet, part to NightGold, (part + 1f) / 2f to NightGold, 1f to NightBlue, center = center),
                        0f, sweep, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            } else drawArc(arc, from, sweep, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
            if (extras) {
                // about one small star for every quiet hour, twinkling inside the band
                val len = quietLength(start, end)
                val n = maxOf(3, Math.round(len / 60f))
                for (i in 0 until n) {
                    val m = start + len * (i + .5f) / n
                    val a = Math.toRadians(m / DAY.toDouble() * 360.0 - 90.0)
                    val rr = radius + ((i % 3) - 1) * 6.dp.toPx()
                    val alpha = if (twinkle < 0f) .7f else .2f + .8f * (.5f + .5f * sin(2.0 * Math.PI * (twinkle * (2 + i % 4) + i * .3)).toFloat())
                    drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = alpha * .9f), (1f + (i % 2) * .6f).dp.toPx(),
                        Offset(center.x + rr * cos(a).toFloat(), center.y + rr * sin(a).toFloat()))
                }
                // the time now: a small white dot just outside the ring
                val an = Math.toRadians(nowMinute / DAY.toDouble() * 360.0 - 90.0)
                val rn = radius + stroke / 2f + 6.dp.toPx()
                val pn = Offset(center.x + rn * cos(an).toFloat(), center.y + rn * sin(an).toFloat())
                drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = .35f), 6.dp.toPx(), pn)
                drawCircle(androidx.compose.ui.graphics.Color.White, 3.5.dp.toPx(), pn)
            }
            listOf(start, end).forEachIndexed { i, m ->
                val a = Math.toRadians(m / DAY.toDouble() * 360.0 - 90.0)
                val p = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
                val r = if (dragging == i) 20.dp.toPx() else 17.dp.toPx()
                if (extras && dragging == i) drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(NightGold.copy(alpha = .55f), androidx.compose.ui.graphics.Color.Transparent), center = p, radius = r * 1.9f), r * 1.9f, p)
                if (dark) {
                    // a moon where the quiet begins, a sun where it ends
                    drawCircle(androidx.compose.ui.graphics.Color(0xFF15151A), r, p)
                    drawCircle(if (i == 0) NightBlue.copy(alpha = .9f) else NightGold.copy(alpha = .9f), r, p, style = Stroke(1.5.dp.toPx()))
                    val side = r * 1.5f
                    translate(p.x - side / 2f, p.y - side / 2f) { with(if (i == 0) moon else sun) { draw(Size(side, side)) } }
                } else {
                    drawCircle(handleFill, r * .82f, p)
                    drawCircle(handle, r * .82f, p, style = Stroke(2.5.dp.toPx()))
                }
            }
            // Hour marks for 0, 6, 12 and 18, just outside the ring, clear of the centre text.
            listOf(0, 6, 12, 18).forEach { h ->
                val a = Math.toRadians(h * 15.0 - 90.0)
                val inner = radius + stroke / 2f + 12.dp.toPx()
                val layout = measurer.measure("$h", labelStyle)
                val p = Offset(center.x + inner * cos(a).toFloat(), center.y + inner * sin(a).toFloat())
                drawText(layout, topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${time(start)}–${time(end)}", style = if (dark) MaterialTheme.typography.headlineSmall.storySerif().copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal) else MaterialTheme.typography.titleMedium)
            Text(
                if (hours % 1f == 0f) resources.getQuantityString(R.plurals.fxs_quiet_dial_hours, hours.toInt(), formatHours(hours))
                else resources.getString(R.string.quiet_dial_hours, formatHours(hours)),
                style = MaterialTheme.typography.bodySmall,
                color = if (rich && dark) S3Gold2 else colors.onSurfaceVariant
            )
            if (rich && dark) {
                val inside = quietLength(start, nowMinute) < quietLength(start, end)
                val wait = quietLength(nowMinute, start)
                Text(
                    if (inside) stringResource(R.string.s3_quiet_now)
                    else if (wait >= 60) stringResource(R.string.s3_quiet_starts_hm, wait / 60, wait % 60) else stringResource(R.string.s3_quiet_starts_m, wait),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)),
                    color = S3Ink3
                )
            }
        }
    }
}

private fun formatHours(hours: Float): String =
    if (hours % 1f == 0f) "${hours.toInt()}" else String.format(java.util.Locale.getDefault(), "%.1f", hours)

private fun time(minute: Int): String =
    String.format(java.util.Locale.ROOT, "%02d:%02d", minute / 60, minute % 60)
