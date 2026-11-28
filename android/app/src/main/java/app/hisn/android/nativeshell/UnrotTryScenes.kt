package app.hisn.android.nativeshell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The parts of setup a person does by hand instead of reading (design/unrot-premium-2026-11-26-core/
 * together.html): the four tricks of a feed, each one tried in a little phone; the glass pulled down
 * over a running feed; and the day with Unrot as four moments. Each explains itself with one line and
 * no pointing hand. Nothing here is required: the setup's own button always goes on. Unrot only.
 */

private val TGold = Color(0xFFE7C684)
private val TGoldHi = Color(0xFFF8E8C0)
private val TEmber = Color(0xFFF0A070)

/** A short-video feed as plain shapes, [shift] pixels along: it is another app's screen, not ours to draw in detail. */
private fun DrawScope.drawFeed(shift: Float) {
    val h = 150.dp.toPx(); val gap = 8.dp.toPx(); val period = (h + gap) * 3
    val colours = listOf(Color(0xFF3A2A22) to Color(0xFF7A4A32), Color(0xFF22303A) to Color(0xFF3D6276), Color(0xFF30263A) to Color(0xFF6A4A86))
    val start = -(shift % period)
    for (i in 0..5) {
        val y = start + i * (h + gap); if (y > size.height || y + h < 0f) continue
        val c = colours[i % 3]
        drawRoundRect(Brush.verticalGradient(listOf(c.second, c.first), y, y + h), Offset(6.dp.toPx(), y), Size(size.width - 12.dp.toPx(), h), CornerRadius(12.dp.toPx()))
        for (k in 0..2) drawCircle(Color.White.copy(alpha = .30f), 6.dp.toPx(), Offset(size.width - 20.dp.toPx(), y + h - (22 + k * 22).dp.toPx()))
        drawRoundRect(Color.White.copy(alpha = .35f), Offset(16.dp.toPx(), y + h - 26.dp.toPx()), Size(70.dp.toPx(), 5.dp.toPx()), CornerRadius(3.dp.toPx()))
    }
}

// ── The four tricks, each one tried ──

@Composable
internal fun TrickLab() {
    val titles = listOf(R.string.obg_trick_scroll_title, R.string.obg_trick_reward_title, R.string.obg_trick_autoplay_title, R.string.obg_trick_notify_title)
    val bodies = listOf(R.string.obg_trick_scroll_body, R.string.obg_trick_reward_body, R.string.obg_trick_autoplay_body, R.string.obg_trick_notify_body)
    val prompts = listOf(R.string.tl_scroll, R.string.tl_reward, R.string.tl_autoplay, R.string.tl_notify)
    var trick by rememberSaveable { mutableIntStateOf(0) }
    var tried by remember { mutableStateOf(setOf<Int>()) }
    val haptics = rememberHisnHaptics()
    val did = { k: Int -> if (k !in tried) { tried = tried + k; haptics.confirm() } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        titles.chunked(2).forEachIndexed { r, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { c, t ->
                    val k = r * 2 + c; val on = k == trick; val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.weight(1f).clip(shape).background(if (on) TGold.copy(alpha = .10f) else Color.White.copy(alpha = .05f))
                            .then(if (on) Modifier.border(1.2.dp, TGold.copy(alpha = .5f), shape) else Modifier)
                            .clickable(role = Role.Tab) { haptics.tap(); trick = k }.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        Box(Modifier.size(7.dp).background(if (k in tried) TGold else Color.White.copy(alpha = .18f), CircleShape))
                        Text(stringResource(t), style = MaterialTheme.typography.labelLarge, color = if (on) TGoldHi else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
        val shape = RoundedCornerShape(26.dp)
        Box(Modifier.padding(top = 4.dp).width(210.dp).height(236.dp).unrotFrame(shape).clip(shape).background(Color(0xFF0D0D0F)), contentAlignment = Alignment.Center) {
            when (trick) {
                0 -> ScrollTrick { did(0) }
                1 -> RewardTrick { did(1) }
                2 -> AutoplayTrick { did(2) }
                else -> NotifyTrick { did(3) }
            }
        }
        // First what to do, then, once it has been felt, the plain sentence about it.
        Text(stringResource(if (trick in tried) bodies[trick] else prompts[trick]),
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp), textAlign = TextAlign.Center,
            color = if (trick in tried) TGoldHi else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(horizontal = 6.dp))
    }
}

@Composable
private fun ScrollTrick(onTried: () -> Unit) {
    var pos by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectVerticalDragGestures { change, dy -> change.consume(); pos += abs(dy) * 1.4f } }) {
        Canvas(Modifier.fillMaxSize()) { drawFeed(pos) }
        val post = with(androidx.compose.ui.platform.LocalDensity.current) { (pos / 158.dp.toPx()).toInt() + 1 }
        if (post > 6) LaunchedEffect(Unit) { onTried() }
        Text(stringResource(R.string.tl_post, post), style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).background(Color.Black.copy(alpha = .7f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
private fun RewardTrick(onTried: () -> Unit) {
    var pulls by remember { mutableIntStateOf(0) }
    val spin = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val win = pulls > 0 && pulls % 3 == 0
    val arts = if (win) listOf(R.drawable.unrot_3d_heart, R.drawable.unrot_3d_heart, R.drawable.unrot_3d_heart)
        else listOf(R.drawable.unrot_3d_bell, R.drawable.unrot_3d_people, R.drawable.unrot_3d_notebook)
    Column(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {
            scope.launch { pulls++; spin.snapTo(0f); spin.animateTo(1f, tween(750)); if (pulls >= 3) onTried() }
        } }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            arts.forEachIndexed { i, art ->
                val settled = ((spin.value - .25f * i) / .5f).coerceIn(0f, 1f)
                Box(Modifier.size(52.dp, 64.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1C1C20)).drawBehind {
                    if (settled < 1f) for (k in 0..3) drawRect(Color.White.copy(alpha = .10f), Offset(0f, ((k * 22 + spin.value * 260) % 88).dp.toPx() - 12.dp.toPx()), Size(size.width, 10.dp.toPx()))
                }, contentAlignment = Alignment.Center) {
                    if (pulls > 0) Image(painterResource(art), contentDescription = null, modifier = Modifier.size(36.dp).graphicsLayer { alpha = settled; scaleX = .6f + .4f * settled; scaleY = scaleX })
                }
            }
        }
        Text(stringResource(if (pulls == 0) R.string.tl_pull else if (win && spin.value >= 1f) R.string.tl_reward_yes else R.string.tl_reward_no),
            style = MaterialTheme.typography.labelLarge, color = if (win && spin.value >= 1f) TGoldHi else Color.White.copy(alpha = .7f), modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun AutoplayTrick(onTried: () -> Unit) {
    var count by remember { mutableIntStateOf(3) }
    var video by remember { mutableIntStateOf(1) }
    LaunchedEffect(Unit) {
        while (true) { delay(850); if (count == 0) { count = 3; video++; if (video >= 3) onTried() } else count-- }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(92.dp).drawBehind {
            val w = 4.dp.toPx(); val r = size.minDimension / 2f - w
            drawCircle(Color.White.copy(alpha = .12f), r, style = Stroke(w))
            drawArc(TEmber, -90f, 360f * (3 - count) / 3f, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Text("$count", style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 40.sp, fontWeight = FontWeight.Normal), color = Color.White)
        }
        Text(stringResource(R.string.tl_video, video), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = .7f), modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun NotifyTrick(onTried: () -> Unit) {
    var taps by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val badge = remember { Animatable(1f) }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {
            if (shown) scope.launch { shown = false; badge.animateTo(0f, tween(160)); taps++; delay(1050); shown = true
                badge.animateTo(1f, tween(360, easing = CubicBezierEasing(.3f, 1.7f, .5f, 1f))); if (taps >= 2) onTried() }
        } }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(104.dp)) {
            Image(painterResource(R.drawable.unrot_3d_appcam), contentDescription = null, modifier = Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).size(30.dp).graphicsLayer { scaleX = badge.value; scaleY = badge.value }
                .background(Color(0xFFE5484D), CircleShape), contentAlignment = Alignment.Center) {
                Text("${1 + (taps * 2) % 5}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

// ── The solution in one move: the glass over the feed ──

@Composable
internal fun GlassOverFeedStep() {
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val scope = rememberCoroutineScope()
    var covered by rememberSaveable { mutableStateOf(false) }
    val lid = remember { Animatable(if (covered) 0f else 1f) }
    val run = rememberInfiniteTransition(label = "feed")
    val flow by run.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "flow")
    var frozenAt by remember { mutableFloatStateOf(0f) }
    fun cover() {
        if (covered) return
        covered = true; frozenAt = flow; haptics.confirm()
        scope.launch { if (reduce) lid.snapTo(0f) else lid.animateTo(0f, tween(900, easing = CubicBezierEasing(.4f, 1.4f, .5f, 1f))) }
    }
    SetupHeader(stringResource(R.string.gl_eyebrow), stringResource(if (covered) R.string.gl_done_title else R.string.gl_title), null,
        stringResource(if (covered) R.string.gl_done_body else R.string.gl_body))
    Box(
        Modifier.fillMaxWidth().height(520.dp)
            .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 5f) cover() } }
            .pointerInput(Unit) { detectTapGestures { cover() } },
        contentAlignment = Alignment.BottomCenter
    ) {
        // the little phone with a feed that never stops, until the glass is over it
        val shape = RoundedCornerShape(20.dp)
        Box(Modifier.padding(bottom = 46.dp).width(124.dp).height(160.dp).clip(shape).background(Color(0xFF0D0D0F)).border(1.dp, Color.White.copy(alpha = .14f), shape)) {
            val dim = 1f - lid.value
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - .55f * dim }) { drawFeed((if (covered) frozenAt else flow) * 474.dp.toPx()) }
        }
        // the app's own glass, lifted above it, coming down
        Image(painterResource(R.drawable.unrot_glass_dome), contentDescription = null,
            modifier = Modifier.requiredSize(430.dp).offset(y = 96.dp).graphicsLayer { translationY = -195.dp.toPx() * lid.value })
        if (!covered) Text(stringResource(R.string.gl_pull), style = MaterialTheme.typography.labelLarge, color = TGold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).graphicsLayer { alpha = .5f + .5f * flow.let { kotlin.math.sin(it * 12.56f).toFloat() * .5f + .5f } })
    }
}

// ── What you do each day ──

@Composable
internal fun DayWithUnrotStep() {
    val haptics = rememberHisnHaptics()
    val rows = listOf(
        listOf(R.drawable.unrot_3d_sun, R.string.dy_1_when, R.string.dy_1_do, R.string.dy_1_how),
        listOf(R.drawable.unrot_3d_pause, R.string.dy_2_when, R.string.dy_2_do, R.string.dy_2_how),
        listOf(R.drawable.unrot_3d_lifebuoy, R.string.dy_3_when, R.string.dy_3_do, R.string.dy_3_how),
        listOf(R.drawable.unrot_3d_moon, R.string.dy_4_when, R.string.dy_4_do, R.string.dy_4_how)
    )
    var open by rememberSaveable { mutableIntStateOf(0) }
    SetupHeader(stringResource(R.string.dy_eyebrow), stringResource(R.string.dy_title), null, stringResource(R.string.dy_body))
    Column(Modifier.fillMaxWidth().drawBehind {
        // one line through the day, morning gold to night blue
        drawLine(Brush.verticalGradient(listOf(TGoldHi.copy(alpha = .5f), TEmber.copy(alpha = .5f), Color(0xFF7FA3FF).copy(alpha = .5f))),
            Offset(29.dp.toPx(), 34.dp.toPx()), Offset(29.dp.toPx(), size.height - 34.dp.toPx()), 2.dp.toPx())
    }) {
        rows.forEachIndexed { i, (art, whenText, doText, how) ->
            val on = i == open
            val lit = grow(if (on) 1f else 0f)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { haptics.tap(); open = i }.padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Image(painterResource(art), contentDescription = null, modifier = Modifier.padding(start = 5.dp).size(48.dp).graphicsLayer { val s = 1f + .12f * lit; scaleX = s; scaleY = s; alpha = .55f + .45f * lit })
                Column(Modifier.weight(1f)) {
                    Text(stringResource(whenText), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(doText), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, fontWeight = FontWeight.Normal),
                        color = if (on) TGoldHi else MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
                    AnimatedVisibility(visible = on) {
                        Text(stringResource(how), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

// ── Why it is hard, said one sentence at a time ──

@Composable
internal fun NotWillpowerStep() {
    val lines = listOf(R.string.nw_1, R.string.nw_2, R.string.nw_3, R.string.nw_4)
    var shown by rememberSaveable { mutableIntStateOf(1) }
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    // It also goes on by itself, slowly, so nobody is left waiting on a page that looks finished.
    LaunchedEffect(shown) { if (shown < lines.size) { delay(if (reduce) 0 else 2600); shown++ } }
    Column(
        Modifier.fillMaxWidth().heightIn(min = 470.dp).clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button) { if (shown < lines.size) { haptics.tap(); shown++ } },
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)
    ) {
        lines.forEachIndexed { i, line ->
            val on = grow(if (i < shown) 1f else 0f)
            val last = i == lines.lastIndex
            Text(stringResource(line),
                style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = if (i == 2) 24.sp else 34.sp, lineHeight = if (i == 2) 31.sp else 40.sp, fontWeight = FontWeight.Normal),
                color = if (last || i == 1) TGoldHi else MaterialTheme.colorScheme.onSurface.copy(alpha = if (i == 2) .7f else 1f),
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = on; translationY = 14.dp.toPx() * (1f - on) }
                    .then(if (i == 0) Modifier.semantics { heading() } else Modifier))
        }
    }
}

// ── What the answers changed ──

@Composable
internal fun AnswersStep(goals: Set<String>, whenKey: String, quiet: String) {
    SetupHeader(stringResource(R.string.an_eyebrow), stringResource(R.string.an_title), null, stringResource(R.string.an_body))
    val hours = quiet.split(",").mapNotNull { it.toIntOrNull() }
    val rows = buildList {
        if (hours.size == 2) add(Triple(R.drawable.unrot_3d_moon,
            stringResource(when { whenKey == "night" -> R.string.an_because_night; "sleep" in goals -> R.string.an_because_sleep
                whenKey == "morning" || "mornings" in goals -> R.string.an_because_morning; else -> R.string.an_because_rest }),
            stringResource(R.string.an_quiet, "%02d:%02d".format(hours[0] / 60, hours[0] % 60), "%02d:%02d".format(hours[1] / 60, hours[1] % 60))))
        if ("adult" in goals) add(Triple(R.drawable.unrot_3d_shield, stringResource(R.string.an_because_adult), stringResource(R.string.an_adult)))
        add(Triple(R.drawable.unrot_3d_pause,
            stringResource(when (whenKey) { "bored" -> R.string.an_because_bored; "stressed" -> R.string.an_because_stressed; "between" -> R.string.an_because_between; else -> R.string.an_because_any }),
            stringResource(R.string.an_breath)))
    }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEachIndexed { i, (art, because, what) ->
            val shape = RoundedCornerShape(20.dp)
            Row(Modifier.fillMaxWidth().riseIn(i).unrotFrame(shape).background(Color.White.copy(alpha = .04f), shape).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(art), contentDescription = null, modifier = Modifier.size(52.dp))
                Column(Modifier.weight(1f)) {
                    Text(because, style = MaterialTheme.typography.labelLarge, color = TGold)
                    Text(what, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}
