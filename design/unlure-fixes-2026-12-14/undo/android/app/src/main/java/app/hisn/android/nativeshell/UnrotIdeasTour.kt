package app.hisn.android.nativeshell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/*
 * Idea 1 (CleanPath study): a three-stop tour of Today, once, right after setup. The screen dims and a
 * soft round hole lights the real control under it, measured where it is drawn: today's tree, the gold
 * Help now and the Protect tab. One line each and a small "1 of 3". A tap anywhere or Next goes on,
 * Skip ends it; it is kept as done ([Tour]) and comes back only from You, "Show the tour again".
 */

internal object CpTour {
    /** For screenshots only: open the tour on this stop (0, 1 or 2). */
    val debugStop = mutableStateOf<Int?>(null)
}

/** A stop: what it lights, its one line, and the words of that line shown in pale gold (as the iPhone tour). */
private class CpStop(val target: String, val title: Int, val body: Int, val round: Boolean)

private val CpStops = listOf(
    CpStop("today-plant", R.string.bp_tour_1, R.string.bp_tour_1_em, round = true),
    CpStop("today-helpnow", R.string.bp_tour_2, R.string.bp_tour_2_em, round = false),
    CpStop("tab-protect", R.string.bp_tour_3, R.string.bp_tour_3_em, round = true)
)

/** The tour over Today. Call it last, over the whole shell (NativeShell), only while Today shows. */
@Composable
internal fun UnrotIdeasTour() {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var show by remember { mutableStateOf(true) }
    var index by remember { mutableIntStateOf(CpTour.debugStop.value ?: 0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (!show) return
    // Never over a hard moment: the dried-tree sheet waits for the tour, and the tour for it.
    if (UnrotTrees.slip.value != null) return
    val live = CpStops.filter { Coach.targets.containsKey(it.target) }
    if (live.isEmpty()) return
    val at = index.coerceIn(0, live.lastIndex)
    val stop = live[at]
    val raw = Coach.targets[stop.target] ?: return
    val last = at >= live.lastIndex
    fun finish() { haptics.confirm(); Tour.finish(context); CpTour.debugStop.value = null; show = false }
    fun next() { if (last) finish() else { haptics.tick(); index = at + 1 } }
    androidx.activity.compose.BackHandler { finish() }

    val density = LocalDensity.current
    val nextLabel = stringResource(if (last) R.string.cp_tour_done else R.string.cp_tour_next)
    val appear by animateFloatAsState(1f, tween(if (reduce) 0 else 380), label = "tour in")
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .graphicsLayer { alpha = appear }
            // A tap anywhere goes on, like the Next button.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = nextLabel, role = Role.Button) { next() }
    ) {
        val r = raw.translate(-origin.x, -origin.y)
        val pad = with(density) { 12.dp.toPx() }
        val spec = tween<Float>(if (reduce) 0 else 480)
        val side = maxOf(r.width, r.height)
        val cx by animateFloatAsState(r.center.x, spec, label = "cx")
        val cy by animateFloatAsState(r.center.y, spec, label = "cy")
        val w by animateFloatAsState(if (stop.round) side + pad * 2 else r.width + pad * 2, spec, label = "w")
        val h by animateFloatAsState(if (stop.round) side + pad * 2 else r.height + pad * 2, spec, label = "h")
        val gold = Color(0xFFE7C684)
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color(0xFF050403).copy(alpha = .80f))
            val corner = minOf(w, h) / 2f
            // The hole: clear in the middle, its edge feathered over a few soft steps, so the light
            // falls on the real control with no hard cut.
            val feather = 18.dp.toPx()
            val steps = 6
            for (i in steps downTo 1) {
                val grow = feather * i / steps
                drawRoundRect(
                    Color.Black.copy(alpha = 1f / steps + .02f), Offset(cx - w / 2f - grow, cy - h / 2f - grow),
                    Size(w + grow * 2, h + grow * 2), CornerRadius(corner + grow, corner + grow), blendMode = BlendMode.DstOut
                )
            }
            drawRoundRect(Color.Black, Offset(cx - w / 2f, cy - h / 2f), Size(w, h), CornerRadius(corner, corner), blendMode = BlendMode.DstOut)
            // A warm soft light round the hole and one fine gold line on its edge.
            drawRoundRect(gold.copy(alpha = .16f), Offset(cx - w / 2f - 3.dp.toPx(), cy - h / 2f - 3.dp.toPx()),
                Size(w + 6.dp.toPx(), h + 6.dp.toPx()), CornerRadius(corner + 3.dp.toPx(), corner + 3.dp.toPx()), style = Stroke(6.dp.toPx()))
            drawRoundRect(gold.copy(alpha = .7f), Offset(cx - w / 2f, cy - h / 2f), Size(w, h), CornerRadius(corner, corner), style = Stroke(1.5.dp.toPx()))
        }
        val heightPx = with(density) { maxHeight.toPx() }
        val below = cy < heightPx * .45f
        val cardTop = with(density) { if (below) (cy + h / 2f).toDp() + 28.dp else (cy - h / 2f).toDp() - 150.dp }
        CpTourCard(
            step = at + 1, of = live.size, title = stringResource(stop.title), body = stringResource(stop.body),
            nextLabel = nextLabel, showSkip = !last,
            onNext = ::next, onSkip = ::finish,
            modifier = Modifier.offset(y = cardTop.coerceIn(24.dp, maxHeight - 160.dp)).padding(horizontal = 20.dp)
                .widthIn(max = 520.dp).fillMaxWidth().align(Alignment.TopCenter)
        )
    }
}

/** The caption, as the iPhone's: one serif line with its key words in pale gold, then "1 of 3", Skip and a gold Next. */
@Composable
private fun CpTourCard(step: Int, of: Int, title: String, body: String, nextLabel: String, showSkip: Boolean,
    onNext: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF26231E), Color(0xFF181715))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .03f))), shape)
            .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        // [title] is the whole line; [body] is the part of it in gold.
        val at = title.indexOf(body)
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                if (at < 0) append(title) else {
                    append(title.substring(0, at))
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = S3Gold2)); append(body); pop()
                    append(title.substring(at + body.length))
                }
            },
            style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Normal),
            color = S3Ink, modifier = Modifier.padding(end = 6.dp).semantics { heading() }
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.cp_tour_step, step, of), style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = S3Ink3)
            Spacer(Modifier.weight(1f))
            if (showSkip) Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSkip).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(R.string.cp_tour_skip), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), color = S3Ink2) }
            Box(
                Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFF8E8C0), Color(0xFFE4C079), Color(0xFFC59A4F))))
                    .clickable(role = Role.Button, onClick = onNext)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(nextLabel, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = Color(0xFF1C1404))
            }
        }
    }
}
