package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Setup, third pass: the story pages (prototype v120). Each one explains itself in a few seconds
 * with nothing to do: it plays by itself, the button works from the first moment, and a tap replays
 * or hurries it. Nothing here asks for a long hold.
 */

// ───────────────────────────── An urge is a wave ─────────────────────────────

/**
 * The wave plays by itself in about four seconds: a dot rides up and over, one large line changes
 * with it ("It rises." "It peaks." "It passes."), then one sentence stays. Tapping the wave plays it
 * again with the phone humming along it.
 */
@Composable
internal fun ColumnScope.S3Wave() {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val t = remember { Animatable(if (reduce) 1f else 0f) }
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(run) {
        if (reduce) return@LaunchedEffect
        if (run == 0) delay(350)
        t.snapTo(0f); t.animateTo(1f, tween(4200, easing = LinearEasing))
    }
    val phase = if (t.value < .36f) 0 else if (t.value < .64f) 1 else 2
    val done = t.value >= 1f
    LaunchedEffect(phase, run) { if (!reduce) { if (phase == 1) haptics.confirm() else haptics.tick() } }
    // Played again by a tap, the phone hums along the wave: faster and nearer the top.
    // Round 4: each buzz also draws a gold ring at the dot, growing from 10 to 10 + 22 × level in 450 ms.
    val ring = remember { Animatable(1f) }
    var ringAt by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(run) {
        if (run > 0 && !reduce) while (t.value < 1f) {
            val lv = sin01(t.value); delay((420 - 300 * lv).toLong()); haptics.tick()
            ringAt = t.value; launch { ring.snapTo(0f); ring.animateTo(1f, tween(450, easing = LinearOutSlowInEasing)) }
        }
    }
    val replay = stringResource(R.string.s3_wave_replay)
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_wave_title), stringResource(R.string.s3_wave_title_em))
    S3AirAbove()
    Column(Modifier.fillMaxWidth().padding(top = 18.dp).s3Lit(22.dp).clickable(role = Role.Button, onClickLabel = replay) { run++ }.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(2f).clearAndSetSemantics {}) {
            val k = size.width / 300f
            val wave = Path().apply { moveTo(0f, 135f * k); cubicTo(60f * k, 135f * k, 100f * k, 15f * k, 150f * k, 15f * k); cubicTo(200f * k, 15f * k, 240f * k, 135f * k, 300f * k, 135f * k) }
            drawPath(wave, Color(0x24FFFFFF), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            val m = PathMeasure().apply { setPath(wave, false) }
            val at = m.getPosition(m.length * t.value)
            clipRect(right = at.x) {
                val fill = Path().apply { addPath(wave); lineTo(300f * k, 150f * k); lineTo(0f, 150f * k); close() }
                drawPath(fill, S3Gold.copy(alpha = .13f))
                drawPath(wave, Brush.horizontalGradient(listOf(S3Gold, Color(0xFFEFD6A0))), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            val lv = ((135f * k - at.y) / (120f * k)).coerceIn(0f, 1f)
            if (run > 0 && ring.value < 1f) {
                val rp = m.getPosition(m.length * ringAt)
                val rl = ((135f * k - rp.y) / (120f * k)).coerceIn(0f, 1f)
                drawCircle(S3Gold.copy(alpha = .8f * (1f - ring.value)), (10f + 22f * rl * ring.value) * k / 1.2f, rp, style = Stroke(2.dp.toPx()))
            }
            drawCircle(S3Gold.copy(alpha = .35f), (16f + 8f * lv) * k / 1.2f, at)
            drawCircle(Color(0xFFFFF4D8), (8f + 3f * lv) * k / 1.2f, at)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(R.string.s3_wave_p0, R.string.s3_wave_p1, R.string.s3_wave_p2).forEachIndexed { i, word ->
                Text(stringResource(word).uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
                    color = if (done || i == phase) S3Gold2 else if (i < phase) S3Ink2 else S3Ink3)
            }
        }
    }
    val say = listOf(R.string.s3_wave_s0, R.string.s3_wave_s1, R.string.s3_wave_s2)
    androidx.compose.animation.Crossfade(if (done) 3 else phase, animationSpec = tween(350), label = "wave line", modifier = Modifier.padding(top = 26.dp)) { n ->
        if (n == 3) S3Title(stringResource(R.string.s3_wave_end), stringResource(R.string.s3_wave_end_em), center = true, size = 30.sp)
        else Text(stringResource(say[n]), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 30.sp, fontWeight = FontWeight.Normal), color = if (n == 1) S3Gold2 else S3Ink,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    val sub by animateFloatAsState(if (done) 1f else 0f, tween(600), label = "obey")
    S3Sub(stringResource(R.string.s3_wave_sub), Modifier.padding(top = 8.dp).graphicsLayer { alpha = sub }, center = true)
    S3AirBelow()
    Text(stringResource(if (done) R.string.s3_wave_fine_again else R.string.s3_wave_fine), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
}

private fun sin01(t: Float): Float = kotlin.math.sin(t * Math.PI).toFloat().coerceIn(0f, 1f)

// ───────────────────────────── It is not willpower ─────────────────────────────

/**
 * Four short lines, one every 1.8 seconds (a tap brings the next at once), over a feed that scrolls
 * dimly behind and stops when the last line lands. The button is there from the start.
 */
@Composable
internal fun ColumnScope.S3Hard() {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var k by rememberSaveable { mutableIntStateOf(if (reduce) 4 else 0) }
    LaunchedEffect(Unit) { if (k == 0) { delay(400); k = 1 }; while (k < 4) { delay(1800); if (k < 4) k++ } }
    LaunchedEffect(k) { if (k in 1..3) haptics.tick() else if (k == 4 && !reduce) haptics.confirm() }
    val done = k >= 4
    val calm by animateFloatAsState(if (done) 1f else 0f, tween(1600), label = "calm")
    val loop = rememberInfiniteTransition(label = "feed")
    val scroll by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "y")
    val frozen = remember { mutableFloatStateOf(0f) }
    if (!done) frozen.floatValue = scroll
    val gold = S3Gold2
    val lines = listOf(
        buildAnnotatedString { append(stringResource(R.string.s3_hard_1)) },
        buildAnnotatedString { append(stringResource(R.string.s3_hard_2a).trim() + " "); pushStyle(SpanStyle(color = gold)); append(stringResource(R.string.s3_hard_2b)); pop(); append(".") },
        buildAnnotatedString { append(stringResource(R.string.s3_hard_3a).trim() + " "); pushStyle(SpanStyle(color = S3Ember)); append(stringResource(R.string.s3_hard_3b)); pop(); append(".") },
        buildAnnotatedString { append(stringResource(R.string.s3_hard_4)) }
    )
    Box(Modifier.weight(1f).fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (k < 4) k++ }) {
        // The feed behind: plain grey cards drifting up, a picture of the thing being named.
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen; alpha = .40f - .33f * calm }.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .18f to Color.Black, .70f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }) {
            val card = 150.dp.toPx(); val gap = 12.dp.toPx(); val total = (card + gap) * 8
            val y0 = -total * (if (reduce) 0f else frozen.floatValue)
            repeat(16) { i ->
                val y = y0 + i * (card + gap)
                if (y > size.height || y + card < 0f) return@repeat
                val l = 18.dp.toPx(); val w = size.width - l * 2
                drawRoundRect(Color(0xFF1B1B1E), Offset(l, y), Size(w, card), CornerRadius(16.dp.toPx(), 16.dp.toPx()))
                drawCircle(Color(0xFF2C2C30), 11.dp.toPx(), Offset(l + 23.dp.toPx(), y + 23.dp.toPx()))
                drawRoundRect(Color(0xFF2C2C30), Offset(l + 42.dp.toPx(), y + 19.dp.toPx()), Size(w * (.3f + (i * 17 % 40) / 100f), 7.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                drawRoundRect(Brush.linearGradient(listOf(Color(0xFF26262A), Color(0xFF1D1D20))), Offset(l + 12.dp.toPx(), y + 44.dp.toPx()), Size(w - 24.dp.toPx(), card - 56.dp.toPx()), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
            }
        }
        Canvas(Modifier.fillMaxSize()) { drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .22f * calm), Color.Transparent), radius = size.width * .6f * (.6f + .4f * calm)), size.width * .6f * (.6f + .4f * calm)) }
        // The last line glows softly once it has landed.
        val glowIn by animateFloatAsState(if (done) 1f else 0f, tween(if (reduce) 0 else 600, delayMillis = if (reduce) 0 else 1000), label = "glow in")
        val glowLoop = rememberInfiniteTransition(label = "glow")
        val glowWave by glowLoop.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
        val glow = glowIn * (if (reduce) .5f else glowWave)
        val designAt = stringResource(R.string.s3_hard_2a).trim().length + 1
        val designEnd = designAt + stringResource(R.string.s3_hard_2b).length
        Column(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            lines.forEachIndexed { i, line ->
                // Each line drops in out of a blur; the ones before it step back to 30%.
                val on by animateFloatAsState(if (k > i) 1f else 0f, if (reduce) snap() else tween(1500, easing = CubicBezierEasing(.2f, .9f, .3f, 1.1f)), label = "line $i")
                val old by animateFloatAsState(if (k > i + 1) .3f else 1f, if (reduce) snap() else tween(1400), label = "old $i")
                val under by animateFloatAsState(if (i == 1 && k > 1) 1f else 0f, if (reduce) snap() else tween(700, delayMillis = 500, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)), label = "under $i")
                var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
                val small = i >= 2
                val base = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = if (small) 21.sp else 33.sp, lineHeight = if (small) 28.sp else 39.sp, fontWeight = FontWeight.Normal)
                Text(line,
                    style = if (i == 3 && glow > 0f) base.copy(shadow = androidx.compose.ui.graphics.Shadow(S3Gold.copy(alpha = .55f * glow), Offset.Zero, 18.dp.value * androidx.compose.ui.platform.LocalDensity.current.density)) else base,
                    color = if (i == 3) S3Gold2 else if (i == 1) S3Ink2 else S3Ink, textAlign = TextAlign.Center,
                    onTextLayout = { layout = it },
                    modifier = Modifier.then(if (i == 0) Modifier.semantics { heading() } else Modifier)
                        .graphicsLayer {
                            alpha = on.coerceIn(0f, 1f) * old
                            translationY = (1f - on) * 40.dp.toPx()
                            val sc = .96f + .04f * on; scaleX = sc; scaleY = sc
                            val blur = 8.dp.toPx() * (1f - on.coerceIn(0f, 1f))
                            // A real blur where Android has one (12+); below that the fade and the drop carry it.
                            renderEffect = if (android.os.Build.VERSION.SDK_INT >= 31 && blur > .5f) androidx.compose.ui.graphics.BlurEffect(blur, blur, androidx.compose.ui.graphics.TileMode.Decal) else null
                        }
                        .drawBehind {
                            // the gold line under "design" draws in from the left
                            val l = layout
                            if (i == 1 && under > 0f && l != null && designEnd <= l.layoutInput.text.length) {
                                val a = l.getBoundingBox(designAt); val b = l.getBoundingBox(designEnd - 1)
                                val y = a.bottom + 2.dp.toPx()
                                drawLine(S3Gold, Offset(a.left, y), Offset(a.left + (b.right - a.left) * under, y), 2.dp.toPx(), cap = StrokeCap.Round)
                            }
                        })
            }
        }
    }
}

// ───────────────────────────── Every hook, cut ─────────────────────────────

/**
 * Five hooks, each named in ember. One after another the hook drops away, the brass object of the
 * answer lands in its place and the answer is written in gold, so the page ends as five answers you can see.
 */
@Composable
internal fun ColumnScope.S3Solve() {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val rows = listOf(
        Triple(R.string.s3_solve_q1, R.string.s3_solve_a1, R.drawable.unlure_obj_phone as Int?), Triple(R.string.s3_solve_q2, R.string.s3_solve_a2, R.drawable.unlure_obj_pause as Int?),
        Triple(R.string.s3_solve_q3, R.string.s3_solve_a3, R.drawable.unlure_obj_moon as Int?), Triple(R.string.s3_solve_q4, R.string.s3_solve_a4, R.drawable.unlure_obj_hourglass as Int?),
        Triple(R.string.s3_solve_q5, R.string.s3_solve_a5, null as Int?)
    )
    var cut by rememberSaveable { mutableIntStateOf(if (reduce) rows.size else 0) }
    LaunchedEffect(Unit) { if (cut < rows.size) { delay(500); while (cut < rows.size) { cut++; haptics.tick(); delay(650) } } }
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_solve_title), stringResource(R.string.s3_solve_title_em))
    S3AirAbove()
    Column(Modifier.fillMaxWidth().padding(top = 18.dp).s3Lit(22.dp)) {
        rows.forEachIndexed { i, (q, a, art) ->
            val on = cut > i
            val fall by animateFloatAsState(if (on) 1f else 0f, tween(if (reduce) 0 else 650, easing = CubicBezierEasing(.5f, 0f, .8f, .5f)), label = "fall")
            val land by animateFloatAsState(if (on) 1f else 0f, if (reduce) snap() else spring(dampingRatio = .5f, stiffness = 300f), label = "land")
            Row(Modifier.fillMaxWidth().drawBehind { if (i > 0) drawLine(S3Edge, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }.padding(horizontal = 12.dp, vertical = 9.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    if (fall < 1f) Canvas(Modifier.size(width = 18.dp, height = 40.dp)) {
                        translate(top = 40.dp.toPx() * fall) { rotate(-20f * minOf(fall * 5f, 1f) + 50f * fall, Offset(size.width / 2, 0f)) { s3Hook(size.width, S3Ember.copy(alpha = 1f - fall), false) } }
                    }
                    Box(Modifier.graphicsLayer { alpha = land.coerceIn(0f, 1f); val s = .6f + .4f * land; scaleX = s; scaleY = s }) { S3Well(art, 56.dp) }
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(q), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, textDecoration = if (on) TextDecoration.LineThrough else TextDecoration.None), color = lerp(Color(0xFFFF9A90), S3Ink3, fall))
                    Text(stringResource(a), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp, fontWeight = FontWeight.Normal), color = S3Gold2,
                        modifier = Modifier.graphicsLayer { alpha = fall; translationX = (fall - 1f) * 6.dp.toPx() })
                }
            }
        }
    }
    S3AirBelow()
}

// ───────────────────────────── Can we nudge you ─────────────────────────────

/** A big bell that rings gently, one question, the three kinds of nudge as objects, and what is never sent. */
@Composable
internal fun ColumnScope.S3Notify() {
    val reduce = LocalReduceMotion.current
    val loop = rememberInfiniteTransition(label = "bell")
    val ring by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "ring")
    Spacer(Modifier.weight(.6f))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(190.dp)) { drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .24f), Color.Transparent))) }
        Image(painterResource(R.drawable.unlure_obj_bell), contentDescription = null, modifier = Modifier.size(118.dp).graphicsLayer {
            // two soft swings, then a rest
            val p = if (reduce) 0f else if (ring < .28f) kotlin.math.sin(ring / .28f * 4f * Math.PI.toFloat()) * (1f - ring / .28f) else 0f
            rotationZ = 9f * p; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .1f)
        })
    }
    S3Title(stringResource(R.string.s3_notify_title), stringResource(R.string.s3_notify_title_em), Modifier.padding(top = 14.dp), center = true, size = 33.sp)
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(R.drawable.unlure_obj_moon to R.string.s3_notify_k1, R.drawable.unlure_obj_sprout to R.string.s3_notify_k2, R.drawable.unlure_obj_shield to R.string.s3_notify_k3).forEachIndexed { i, (art, text) ->
            Column(Modifier.weight(1f).riseIn(i).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StoneWell(art, 60.dp)
                Text(stringResource(text), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp), color = S3Ink, textAlign = TextAlign.Center)
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 22.dp).s3Lit(16.dp).padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        S3Label(stringResource(R.string.s3_notify_never))
        Text(stringResource(R.string.s3_notify_never_line), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp), color = S3Ink2)
    }
    Spacer(Modifier.weight(1f))
}

// ───────────────────────────── Your starting point ─────────────────────────────
