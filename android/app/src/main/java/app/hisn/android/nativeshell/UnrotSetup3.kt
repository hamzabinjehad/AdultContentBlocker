package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/*
 * Setup, third pass (prototype v120, design/unlure-onboarding-premium-2026-12-02): the shared pieces
 * and the four opening pages. The rules every page here follows:
 *  - the page says what it is in one title; the gold button works from the first moment;
 *  - one whole object in the middle, never loose cut-outs moved by code;
 *  - soft lights only; every loop rests when the system asks for no motion.
 * Unlure only. The Islamic edition never shows these.
 */

internal val S3Gold = Color(0xFFE7C684)
internal val S3Gold2 = Color(0xFFF3DFA8)
internal val S3Ink = Color(0xFFF5F1E9)
internal val S3Ink2 = Color(0xBDF5F1E9)
internal val S3Ink3 = Color(0x8FF5F1E9)
internal val S3Stone = Color(0xFF1B1B1D)
internal val S3Pit = Color(0xFF111113)
internal val S3Edge = Color(0x14FFFFFF)
internal val S3Ember = Color(0xFFFF7A6E)

/** The page title: one serif line, with the words that matter in pale gold. */
@Composable
internal fun S3Title(text: String, em: String? = null, modifier: Modifier = Modifier, center: Boolean = false, size: TextUnit = 31.sp) {
    val at = if (em.isNullOrEmpty()) -1 else text.indexOf(em)
    Text(
        buildAnnotatedString {
            if (at < 0) append(text) else {
                append(text.substring(0, at))
                pushStyle(SpanStyle(color = S3Gold2)); append(em!!); pop()
                append(text.substring(at + em.length))
            }
        },
        style = MaterialTheme.typography.headlineLarge.storySerif().copy(fontSize = size, lineHeight = size * 1.16f, fontWeight = FontWeight.Normal),
        color = S3Ink,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        modifier = modifier.fillMaxWidth().semantics { heading() }
    )
}

@Composable
internal fun S3Sub(text: String, modifier: Modifier = Modifier, center: Boolean = false) {
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 22.sp), color = S3Ink2,
        textAlign = if (center) TextAlign.Center else TextAlign.Start, modifier = modifier.fillMaxWidth())
}

/** A small spaced label in gold: "WHAT THIS CHANGES", "SUGGESTED FOR YOU". */
@Composable
internal fun S3Label(text: String, modifier: Modifier = Modifier, color: Color = S3Gold) {
    Text(text.uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium),
        color = color, modifier = modifier)
}

/** The lit stone card every answer and fact sits on: stone, a hairline, a little lamp light on the top edge. */
internal fun Modifier.s3Lit(radius: Dp = 18.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape)
        .background(Brush.verticalGradient(if (selected) listOf(Color(0xFF2E2718), Color(0xFF1E1A11)) else listOf(Color(0xFF202022), Color(0xFF161617))))
        .drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(listOf(Color(0x1AFFF0D2), Color.Transparent), endY = size.height * .2f))
            val r = radius.toPx()
            drawRoundRect(if (selected) S3Gold.copy(alpha = .85f) else S3Edge, cornerRadius = CornerRadius(r, r), style = Stroke((if (selected) 1.5.dp else 1.dp).toPx()))
        }
}

/** "What this changes": the answer's effect, said at once, so every question feels listened to. */
@Composable
internal fun S3Changes(lines: List<String>, empty: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().s3Lit().padding(horizontal = 15.dp, vertical = 13.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        S3Label(stringResource(R.string.s3_changes))
        if (lines.isEmpty()) Text(empty, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 16.sp), color = S3Ink2)
        lines.forEachIndexed { i, line ->
            Row(Modifier.riseIn(i), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                S3Tick(Modifier.padding(top = 4.dp).size(13.dp))
                Text(line, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = S3Ink)
            }
        }
    }
}

/** A small gold tick, drawn: used inside lines of text where a painted object would be too small to read. */
@Composable
internal fun S3Tick(modifier: Modifier = Modifier, color: Color = S3Gold) {
    Canvas(modifier) {
        val p = Path().apply { moveTo(size.width * .12f, size.height * .55f); lineTo(size.width * .40f, size.height * .82f); lineTo(size.width * .90f, size.height * .20f) }
        drawPath(p, color, style = Stroke(size.width * .16f, cap = StrokeCap.Round))
    }
}

/** A small padlock, drawn, for the fine print under a button. */
@Composable
internal fun S3Lock(modifier: Modifier = Modifier, color: Color = S3Gold) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawArc(color, 180f, 180f, false, Offset(w * .26f, h * .08f), Size(w * .48f, h * .62f), style = Stroke(w * .12f, cap = StrokeCap.Round))
        drawRoundRect(color, Offset(w * .14f, h * .44f), Size(w * .72f, h * .50f), CornerRadius(w * .14f, w * .14f))
    }
}

/** "Only this phone knows." with the small lock. */
@Composable
internal fun S3Private(text: String, modifier: Modifier = Modifier) {
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        S3Lock(Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2)
    }
}

/** The painted bell jar: one whole picture, its black ground faded into the page. */
@Composable
internal fun Jar3(art: Int, size: Dp, modifier: Modifier = Modifier, description: String? = null) {
    Image(painterResource(art), contentDescription = description, modifier = modifier.requiredSize(size).jarFade())
}

/**
 * A brass object shown whole and free-standing (prototype `.bobj`): no tile, no crop, a soft gold
 * light on the floor under it. [art] null is adult content: the brass eye with a gold strike.
 */
@Composable
internal fun S3Obj(art: Int?, size: Dp = 56.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clearAndSetSemantics {}.drawBehind {
            val w = this.size.width; val h = this.size.height
            val c = Offset(w / 2f, h * .91f)
            scale(1f, .29f, c) {
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .30f), S3Gold.copy(alpha = .08f), Color.Transparent), c, w * .38f), w * .38f, c)
            }
        },
        contentAlignment = Alignment.Center
    ) {
        if (art == null) S3AdultEye(size) else Image(painterResource(art), contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

/** The brass eye's paint, a little quieter (prototype: saturate .8, brightness .9). */
private val S3EyeDim: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply {
    setToSaturation(.8f)
    timesAssign(ColorMatrix(floatArrayOf(.9f, 0f, 0f, 0f, 0f, 0f, .9f, 0f, 0f, 0f, 0f, 0f, .9f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
})

/** Adult content: the brass eye, crossed by a gold strike (the problem, closed). Never the "18+" coin. */
@Composable
internal fun S3AdultEye(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painterResource(R.drawable.unlure_obj_eye), contentDescription = null, colorFilter = S3EyeDim,
        modifier = modifier.size(size).clearAndSetSemantics {}.drawWithContent {
            drawContent()
            val w = this.size.width
            val thick = maxOf(2.5.dp.toPx(), w * .085f)
            rotate(-38f, center) {
                val a = Offset(w * .04f, center.y); val b = Offset(w * .96f, center.y)
                drawLine(S3Gold.copy(alpha = .35f), a, b, thick * 2.6f, StrokeCap.Round)
                drawLine(Color(0x80000000), a + Offset(0f, 1.dp.toPx()), b + Offset(0f, 1.dp.toPx()), thick, StrokeCap.Round)
                drawLine(Brush.horizontalGradient(listOf(S3Gold, Color(0xFFF6DFA6)), a.x, b.x), a, b, thick, StrokeCap.Round)
            }
        }
    )
}

/** A brass object for a list or a card: the same whole, free-standing object (it once sat on a stone tile). */
@Composable
internal fun S3Well(art: Int?, size: Dp = 56.dp, modifier: Modifier = Modifier) = S3Obj(art, size, modifier)

/** A few sparks of light rising from one point: the app's one way of saying "that worked". */
@Composable
internal fun S3Sparks(fire: Int, modifier: Modifier = Modifier, count: Int = 12) {
    if (fire == 0 || LocalReduceMotion.current) return
    val t = remember(fire) { Animatable(0f) }
    val seeds = remember(fire) { List(count) { floatArrayOf(Random.nextFloat() - .5f, Random.nextFloat(), Random.nextFloat(), Random.nextFloat() - .5f) } }
    LaunchedEffect(fire) { t.animateTo(1f, tween(2100, easing = LinearEasing)) }
    Canvas(modifier) {
        seeds.forEach { s ->
            val p = ((t.value - s[2] * .18f) / (.62f + s[2] * .2f)).coerceIn(0f, 1f)
            if (p <= 0f || p >= 1f) return@forEach
            val ease = 1f - (1f - p) * (1f - p)
            val a = if (p < .15f) p / .15f else 1f - (p - .15f) / .85f
            val at = Offset(center.x + s[0] * 46.dp.toPx() + s[3] * 90.dp.toPx() * ease, center.y - (50f + s[1] * 110f).dp.toPx() * ease)
            drawCircle(Color(0xFFFFD68C).copy(alpha = .45f * a), 7.dp.toPx(), at)
            drawCircle(Color(0xFFFFF3CF).copy(alpha = a), 2.dp.toPx(), at)
        }
    }
}

/** The brass plaque under a jar: "Planted 3 Dec". */
@Composable
internal fun S3Plaque(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(7.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF2D79C), Color(0xFFC9A257), Color(0xFFA9843C))))
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color(0x80FFFFFF), Color.Transparent), endY = 2.dp.toPx()))
                val r = 1.6.dp.toPx(); val y = size.height / 2
                drawCircle(Color(0x8C3A2A08), r, Offset(7.dp.toPx(), y)); drawCircle(Color(0x8C3A2A08), r, Offset(size.width - 7.dp.toPx(), y))
            }
            .padding(horizontal = 20.dp, vertical = 7.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.storySerif().copy(fontSize = 15.sp, letterSpacing = .4.sp), color = Color(0xFF2B1F06), maxLines = 1)
    }
}

@Composable
internal fun s3DayLong(at: Long = System.currentTimeMillis()): String =
    java.text.SimpleDateFormat("d MMMM", appLocale()).format(java.util.Date(at))

@Composable
internal fun s3DayShort(at: Long = System.currentTimeMillis()): String =
    java.text.SimpleDateFormat("d MMM", appLocale()).format(java.util.Date(at))

/** A slow 0..1..0 breath that rests at the middle when motion is off. */
@Composable
internal fun s3Breath(ms: Int = 5000): Float {
    if (LocalReduceMotion.current) return .5f
    val loop = rememberInfiniteTransition(label = "s3 breath")
    val v by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "v")
    return v
}

// ───────────────────────────── 1. Welcome ─────────────────────────────

/**
 * The first screen: what Unlure is, in one title and three pictures, with the seed jar arriving under
 * the lamp. Three short promises sit right above the button (drawn by the page that hosts this).
 */
@Composable
internal fun ColumnScope.S3Hello() {
    val reduce = LocalReduceMotion.current
    val arrive = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { arrive.animateTo(1f, tween(1400, 150, CubicBezierEasing(.2f, .75f, .2f, 1f))) }
    val lift = s3Breath(4200)
    val loop = rememberInfiniteTransition(label = "glint")
    val glint by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "x")
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        // A little larger where the phone is tall enough (prototype: 372).
        val jar = minOf(maxHeight * 1.28f, 430.dp)
        // Round 4: the lamp comes on with a flicker, and a soft glow breathes behind the jar.
        S3HelloLamp(jar * 1.05f)
        SetupStage(Modifier.size(jar * .92f)) {
            Jar3(R.drawable.unlure_jar3_seed, jar, Modifier.graphicsLayer {
                alpha = arrive.value
                val s = .94f + .06f * arrive.value; scaleX = s; scaleY = s
                translationY = (1f - arrive.value) * 24.dp.toPx() - 5.dp.toPx() * (lift - .5f)
            }.drawWithContent {
                drawContent()
                // One slow glint crossing the glass, then a long rest.
                if (!reduce && glint > .62f) {
                    val p = (glint - .62f) / .38f
                    val dome = Path().apply { addRoundRect(RoundRect(Rect(size.width * .31f, size.height * .14f, size.width * .69f, size.height * .64f), CornerRadius(size.width * .19f, size.width * .19f))) }
                    clipPath(dome) {
                        val x = size.width * (.2f + .7f * p)
                        drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x52FFF6DC), Color.Transparent), start = Offset(x - size.width * .08f, 0f), end = Offset(x + size.width * .08f, size.height * .3f)), blendMode = BlendMode.Screen)
                    }
                }
            })
        }
    }
    Text(stringResource(R.string.s3_brand).uppercase(appLocale()), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 5.sp), color = S3Gold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().riseIn(0))
    val spoken = stringResource(R.string.s3_hello_spoken)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).riseIn(1).semantics(mergeDescendants = true) { contentDescription = spoken; heading() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.clearAndSetSemantics {}) {
            val big = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 42.sp, lineHeight = 46.sp, fontWeight = FontWeight.Normal)
            Text(stringResource(R.string.s3_hello_block), style = big, color = S3Ink)
            S3Struck18(big)
        }
        Text(stringResource(R.string.s3_hello_win), style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Normal),
            color = S3Gold2, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics {})
    }
    Text(stringResource(R.string.s3_hello_side), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp), color = S3Ink2, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).riseIn(2))
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(null to R.string.s3_hello_p1, R.drawable.unlure_obj_hourglass to R.string.s3_hello_p2, R.drawable.unlure_obj_sprout to R.string.s3_hello_p3).forEachIndexed { i, (art, text) ->
            Column(Modifier.weight(1f).riseIn(3 + i).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                S3Obj(art, 60.dp)
                Text(stringResource(text), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = S3Ink2, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/**
 * The "18+" in the first title, struck through (prototype `.x18`): ember red with a soft glow, and a
 * gold strike drawn across it a moment after the page opens.
 */
@Composable
internal fun S3Struck18(style: androidx.compose.ui.text.TextStyle) {
    val reduce = LocalReduceMotion.current
    val strike = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { strike.animateTo(1f, tween(700, 500, CubicBezierEasing(.3f, .8f, .3f, 1f))) }
    Text(
        "18+",
        style = style.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0x73E5484D), Offset.Zero, 24f)),
        color = Color(0xFFFF6B5E), maxLines = 1, softWrap = false,
        modifier = Modifier.drawWithContent {
            drawContent()
            val em = style.fontSize.toPx()
            val y = size.height * .52f
            val l = -.08f * em; val r = size.width + .08f * em
            val mid = Offset((l + r) / 2f, y)
            val half = (r - l) / 2f * strike.value
            rotate(-14f, mid) {
                drawLine(S3Gold.copy(alpha = .45f), Offset(mid.x - half, y), Offset(mid.x + half, y), .075f * em * 3f, StrokeCap.Round)
                drawLine(Brush.horizontalGradient(listOf(S3Gold, Color(0xFFF6DFA6)), mid.x - half, mid.x + half), Offset(mid.x - half, y), Offset(mid.x + half, y), .075f * em, StrokeCap.Round)
            }
        }
    )
}

/** The three short promises under the first button: no account, private, off any time. */
@Composable
internal fun S3TrustLine(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
        listOf(R.string.s3_trust_1, R.string.s3_trust_2, R.string.s3_trust_3).forEach { S3Private(stringResource(it)) }
    }
}

// ───────────────────────────── 2. What Unlure can see ─────────────────────────────

/**
 * Trust by demonstration, not by a list of promises: three small pictures of a website, an app and a
 * chat, a light passes over each, and only the part Unlure reads lights up. It plays through the three
 * once by itself; the tabs let the person look again. Every line is checked against what the code reads.
 */
@Composable
internal fun ColumnScope.S3Sees() {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var touched by rememberSaveable { mutableStateOf(false) }
    var lit by remember { mutableStateOf(reduce) }
    val scan = remember { Animatable(0f) }
    LaunchedEffect(tab) {
        lit = reduce
        if (!reduce) { scan.snapTo(0f); scan.animateTo(1f, tween(1100, easing = CubicBezierEasing(.4f, 0f, .6f, 1f))) }
    }
    LaunchedEffect(tab) { if (!reduce) { delay(700); lit = true; haptics.tick() } }
    // It walks through the three once, then waits for the person.
    LaunchedEffect(Unit) { delay(3200); if (!touched && tab == 0) tab = 1; delay(3000); if (!touched && tab == 1) tab = 2 }
    val tabs = listOf(R.string.s3_sees_t1, R.string.s3_sees_t2, R.string.s3_sees_t3)
    val caps = listOf(R.string.s3_sees_c1 to R.string.s3_sees_c1_em, R.string.s3_sees_c2 to R.string.s3_sees_c2_em, R.string.s3_sees_c3 to R.string.s3_sees_c3_em)
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_sees_title), stringResource(R.string.s3_sees_title_em))
    Row(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(14.dp)).background(S3Pit).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        tabs.forEachIndexed { i, label ->
            val on = tab == i
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp)).background(if (on) Color(0x33E7C684) else Color.Transparent)
                    .clickable(role = Role.Tab) { touched = true; tab = i; haptics.tick() }
                    .semantics { stateDescription = if (on) "selected" else "" },
                contentAlignment = Alignment.Center
            ) {
                // Three tabs share the width: the label keeps its size when text is enlarged, so "Words on screen" is never cut.
                val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge.copy(fontSize = (13.5f / maxOf(scale, 1f)).sp), color = if (on) S3Gold2 else S3Ink3, maxLines = 1)
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().padding(top = 12.dp).weight(1f, fill = false).heightIn(min = 200.dp, max = 262.dp).fillMaxHeight().clip(RoundedCornerShape(22.dp)).background(S3Pit)
            .drawWithContent {
                drawContent()
                drawRoundRect(S3Edge, cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()), style = Stroke(1.dp.toPx()))
                if (!reduce && scan.value > 0f && scan.value < 1f) {
                    val y = -46.dp.toPx() + (size.height + 46.dp.toPx()) * scan.value
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x29E7C684), Color.Transparent), startY = y, endY = y + 46.dp.toPx()), Offset(0f, y), Size(size.width, 46.dp.toPx()))
                }
            }.clearAndSetSemantics {}
    ) {
        val glow by animateFloatAsState(if (lit) 1f else 0f, tween(500), label = "lit")
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            when (tab) {
                0 -> {
                    SeenRow(stringResource(R.string.s3_sees_site), glow, lock = true)
                    Box(Modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF34303A), Color(0xFF1E2530)))).graphicsLayer { alpha = .5f })
                    HiddenBars(5)
                }
                1 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1D1D21)).drawBehind {
                            // a plain play mark: an app, not a brand
                            val p = Path().apply { moveTo(size.width * .40f, size.height * .32f); lineTo(size.width * .68f, size.height * .5f); lineTo(size.width * .40f, size.height * .68f); close() }
                            drawPath(p, S3Ink3)
                        })
                        SeenRow(stringResource(R.string.s3_sees_app), glow, lock = false, wide = false)
                    }
                    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = .5f }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) { i -> Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(if (i == 0) Color(0xFF3A3530) else Color(0xFF303A35), Color(0xFF17171A))))) }
                    }
                    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = .5f }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) { i -> Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(if (i == 0) Color(0xFF30353A) else Color(0xFF3A3038), Color(0xFF17171A))))) }
                    }
                }
                else -> listOf(.64f, .46f, .72f, .38f, .58f).forEachIndexed { i, w ->
                    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = .42f }, horizontalArrangement = if (i % 2 == 1) Arrangement.End else Arrangement.Start) {
                        Box(Modifier.fillMaxWidth(w).height(30.dp).clip(CircleShape).background(if (i % 2 == 1) Color(0xFF2A3442) else Color(0xFF26262A)))
                    }
                }
            }
        }
        if (tab < 2) {
            SeeTag(stringResource(R.string.s3_sees_read), true, glow, Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 12.dp))
            SeeTag(stringResource(R.string.s3_sees_never), false, glow, Modifier.align(Alignment.TopEnd).padding(top = 112.dp, end = 12.dp))
        } else {
            Column(Modifier.align(Alignment.Center).graphicsLayer { alpha = glow; val s = .8f + .2f * glow; scaleX = s; scaleY = s }, horizontalAlignment = Alignment.CenterHorizontally) {
                StoneWell(R.drawable.unlure_obj_lock, 84.dp)
                S3Label(stringResource(R.string.s3_sees_closed), Modifier.padding(top = 8.dp), color = S3Ink2)
            }
        }
    }
    val (cap, em) = caps[tab]
    val shown by animateFloatAsState(if (lit) 1f else 0f, tween(400), label = "cap")
    S3Title(stringResource(cap), stringResource(em), Modifier.padding(top = 12.dp).heightIn(min = 50.dp).graphicsLayer { alpha = shown; translationY = (1f - shown) * 6.dp.toPx() }, center = true, size = 18.5.sp)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(R.drawable.unlure_obj_lock to R.string.s3_sees_p1, R.drawable.unlure_obj_shield to R.string.s3_sees_p2, R.drawable.unlure_obj_door to R.string.s3_sees_p3).forEach { (art, text) ->
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StoneWell(art, 56.dp)
                Text(stringResource(text), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.5.sp), color = S3Ink2, textAlign = TextAlign.Center)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

/** The one thing Unlure reads on the little screen: it lights gold when the light has passed. */
@Composable
private fun SeenRow(text: String, glow: Float, lock: Boolean, wide: Boolean = true) {
    Row(
        (if (wide) Modifier.fillMaxWidth() else Modifier).clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1D1D21)).background(S3Gold.copy(alpha = .10f * glow))
            .drawWithContent { drawContent(); drawRoundRect(S3Gold.copy(alpha = .9f * glow), cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()), style = Stroke(1.5.dp.toPx())) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (lock) S3Lock(Modifier.size(12.dp), S3Ink3)
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp), color = androidx.compose.ui.graphics.lerp(S3Ink2, S3Gold2, glow), maxLines = 1)
    }
}

@Composable
private fun HiddenBars(n: Int) {
    val widths = listOf(.92f, .78f, .96f, .64f, .88f, .70f)
    Column(Modifier.graphicsLayer { alpha = .5f }, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        repeat(n) { i -> Box(Modifier.fillMaxWidth(widths[i % widths.size]).height(9.dp).clip(CircleShape).background(Color(0xFF26262A))) }
    }
}

@Composable
private fun SeeTag(text: String, gold: Boolean, glow: Float, modifier: Modifier) {
    Text(text.uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.SemiBold),
        color = if (gold) S3Gold2 else S3Ink2,
        modifier = modifier.graphicsLayer { alpha = glow }.clip(RoundedCornerShape(6.dp)).background(if (gold) Color(0x24E7C684) else Color(0x14FFFFFF)).padding(horizontal = 8.dp, vertical = 4.dp))
}

// ───────────────────────────── 3. Plant today's seed ─────────────────────────────

/**
 * One painted picture and one button. The bell jar stands whole in the middle, empty, with today's
 * date under it. One tap (the gold button, or the jar itself): a warm light opens inside the glass,
 * the sprout is there, a few sparks rise, the date turns into the brass plaque. Only the two matching
 * paintings are used and faded between: nothing is assembled from cut-outs.
 */
@Composable
internal fun ColumnScope.S3Plant(planted: Boolean, onPlant: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val breath = s3Breath(5000)
    val grown by animateFloatAsState(if (planted) 1f else 0f, tween(if (reduce) 0 else 1000), label = "sprout")
    val flash = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    var fire by remember { mutableIntStateOf(0) }
    var words by remember { mutableStateOf(planted) }
    var plaque by remember { mutableStateOf(planted) }
    LaunchedEffect(planted) {
        if (!planted) return@LaunchedEffect
        if (words && plaque) return@LaunchedEffect
        haptics.confirm(); fire++
        if (!reduce) {
            kotlinx.coroutines.coroutineScope {
                launch { flash.snapTo(0f); flash.animateTo(1f, tween(1300, easing = LinearOutSlowInEasing)) }
                launch { pop.snapTo(0f); pop.animateTo(1f, tween(900, easing = CubicBezierEasing(.3f, 1.3f, .5f, 1f))) }
                launch { delay(260); words = true }
                launch { delay(700); plaque = true; haptics.tick() }
            }
        } else { words = true; plaque = true }
    }
    val plantLabel = stringResource(R.string.s3_plant_go)
    Text(stringResource(R.string.s3_brand).uppercase(appLocale()), style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, letterSpacing = 5.sp), color = S3Gold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
    androidx.compose.animation.Crossfade(words, animationSpec = tween(if (reduce) 0 else 450), label = "plant words", modifier = Modifier.padding(top = 8.dp)) { done ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            S3Title(stringResource(if (done) R.string.s3_plant_done else R.string.s3_plant_title), stringResource(if (done) R.string.s3_plant_done_em else R.string.s3_plant_title_em), center = true)
            S3Sub(stringResource(if (done) R.string.s3_plant_done_sub else R.string.s3_plant_sub), center = true)
        }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        val jar = minOf(maxHeight * 1.05f, maxWidth * 1.18f, 400.dp)
        Box(Modifier.requiredSize(jar * .92f).graphicsLayer {
            val s = if (planted) 1.3f else 1f + .08f * breath
            scaleX = s; scaleY = s; alpha = if (planted) 1f else 1f - .25f * breath
        }.drawBehind {
            drawCircle(Brush.radialGradient(listOf(Color(0x33FFD68C), Color(0x12E7C684), Color.Transparent)))
        })
        Box(
            Modifier.requiredSize(jar)
                .graphicsLayer { val s = 1f + .035f * sin(pop.value * PI.toFloat()); scaleX = s; scaleY = s }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !planted, onClickLabel = plantLabel, role = Role.Button) { onPlant() }
                .semantics { contentDescription = plantLabel },
            contentAlignment = Alignment.Center
        ) {
            Jar3(R.drawable.unlure_jar3_empty, jar, Modifier.graphicsLayer { alpha = 1f - grown })
            Jar3(R.drawable.unlure_jar3_seed, jar, Modifier.graphicsLayer { alpha = grown })
            Canvas(Modifier.fillMaxSize()) {
                val f = flash.value
                if (f > 0f && f < 1f) {
                    val a = if (f < .3f) f / .3f else 1f - (f - .3f) / .7f
                    val r = size.minDimension * .30f * (.3f + 1.05f * f)
                    val c = Offset(size.width / 2, size.height * .64f)
                    drawCircle(Brush.radialGradient(listOf(Color(0xE6FFF6DC), Color(0x4DFFDC96), Color.Transparent), center = c, radius = r), r, c, alpha = a, blendMode = BlendMode.Screen)
                }
            }
            S3Sparks(fire, Modifier.fillMaxSize().graphicsLayer { translationY = size.height * .12f })
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
            val q by animateFloatAsState(if (plaque) 1f else 0f, if (reduce) snap() else spring(dampingRatio = .55f, stiffness = 260f), label = "plaque")
            Text(stringResource(R.string.s3_plant_day, s3DayLong()), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = S3Ink2,
                modifier = Modifier.graphicsLayer { alpha = 1f - q.coerceIn(0f, 1f) }.clip(CircleShape).background(Color(0x0FFFFFFF))
                    .drawWithContent { drawContent(); drawRoundRect(Color(0x47E7C684), cornerRadius = CornerRadius(size.height / 2, size.height / 2), style = Stroke(1.dp.toPx())) }
                    .padding(horizontal = 16.dp, vertical = 7.dp))
            S3Plaque(stringResource(R.string.s3_planted_on, s3DayShort()), Modifier.graphicsLayer {
                alpha = q.coerceIn(0f, 1f); translationY = (1f - q) * 14.dp.toPx(); val s = .92f + .08f * q; scaleX = s; scaleY = s
            })
        }
    }
}

// ───────────────────────────── 4. Today's seed ─────────────────────────────

/**
 * The day in one picture: it plays by itself from 9 am to night in about six seconds. A soft sun crosses
 * far behind the jar, the light turns from warm morning to amber to deep blue, and the jar grows from
 * seed to young tree to full tree, then is planted with a few sparks. The line under it can be dragged.
 */
@Composable
internal fun ColumnScope.S3Grown() {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var v by rememberSaveable { mutableFloatStateOf(if (reduce) 3f else 0f) }
    var auto by rememberSaveable { mutableStateOf(!reduce) }
    var fire by remember { mutableIntStateOf(0) }
    val stage = v.let { kotlin.math.round(it).toInt().coerceIn(0, 3) }
    LaunchedEffect(Unit) {
        if (!auto) return@LaunchedEffect
        delay(700)
        val t0 = withFrameNanos { it }
        while (auto && v < 3f) { val now = withFrameNanos { it }; v = ((now - t0) / 2_000_000_000f).coerceAtMost(3f) }
        auto = false
    }
    LaunchedEffect(stage) { if (stage == 3) { fire++; haptics.confirm() } else haptics.tick() }
    val labels = listOf(R.string.s3_grown_l0, R.string.s3_grown_l1, R.string.s3_grown_l2, R.string.s3_grown_l3)
    val jars = listOf(R.drawable.unlure_jar3_seed, R.drawable.unlure_jar3_sapling, R.drawable.unlure_jar3_tree, R.drawable.unlure_jar3_tree)
    S3Title(stringResource(R.string.s3_grown_title), center = true, modifier = Modifier.padding(top = 22.dp))
    S3Sub(stringResource(R.string.s3_grown_sub), Modifier.padding(top = 6.dp), center = true)
    val sky = listOf(Color(0xFFFFC478), Color(0xFFFFECBE), Color(0xFFFF9646), Color(0xFF465AAA))
    val skyA = listOf(.16f, .20f, .18f, .22f)
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val jar = minOf(maxHeight * .98f, maxWidth * 1.0f, 340.dp)
        // The sky runs past the page's side padding and fades out at every edge, so no light is ever cut off square.
        Canvas(Modifier.requiredWidth(maxWidth + 44.dp).fillMaxHeight().graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .14f to Color.Black, .86f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, .12f to Color.Black, .88f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }) {
            val i = v.toInt().coerceIn(0, 2); val f = (v - i).coerceIn(0f, 1f)
            val c = androidx.compose.ui.graphics.lerp(sky[i], sky[i + 1], f); val a = skyA[i] + (skyA[i + 1] - skyA[i]) * f
            val t = (v / 2.6f).coerceIn(0f, 1f); val night = v > 2.6f
            val x = if (night) size.width * .85f else size.width * (-.05f + 1.1f * t)
            val y = if (night) size.height * .22f else size.height * (.44f - 4f * .22f * t * (1f - t))
            // the light of the hour, falling from where the sun is
            drawRect(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center = Offset(x, size.height * .08f), radius = size.width * 1.1f))
            // the sun, or at night a pale moon: a soft light far behind, never a hard disc
            val r = size.width * .30f
            drawCircle(Brush.radialGradient(if (night) listOf(Color(0x8CC8D2FF), Color(0x2E8C96C8), Color.Transparent) else listOf(Color(0xB3FFECBE), Color(0x40FFBE64), Color.Transparent), center = Offset(x, y), radius = r), r, Offset(x, y))
            // the floor light under the jar takes the same colour
            drawOval(Brush.radialGradient(listOf(c.copy(alpha = (a * 2f).coerceAtMost(.5f)), Color.Transparent), center = Offset(size.width / 2, size.height * .92f), radius = size.width * .4f),
                Offset(size.width * .1f, size.height * .86f), Size(size.width * .8f, size.height * .12f))
        }
        Box(Modifier.requiredSize(jar), contentAlignment = Alignment.Center) {
            jars.forEachIndexed { i, art ->
                val on by animateFloatAsState(if (stage == i) 1f else 0f, tween(if (reduce) 0 else 500), label = "stage $i")
                if (on > 0f) Jar3(art, jar, Modifier.graphicsLayer { alpha = on })
            }
            val glow by animateFloatAsState(if (stage == 3) 1f else 0f, tween(600), label = "planted")
            Canvas(Modifier.fillMaxSize()) {
                if (glow > 0f) drawCircle(Brush.radialGradient(listOf(Color(0x73FFDC96), Color.Transparent), radius = size.minDimension * .34f), size.minDimension * .34f, alpha = glow, blendMode = BlendMode.Screen)
            }
            S3Sparks(fire, Modifier.fillMaxSize(), count = 14)
        }
    }
    val spoken = stringResource(labels[stage])
    Slider(
        value = v, onValueChange = { auto = false; v = it }, valueRange = 0f..3f,
        colors = SliderDefaults.colors(thumbColor = S3Gold2, activeTrackColor = S3Gold, inactiveTrackColor = Color(0xFF2A2722)),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = spoken }
    )
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(R.string.s3_grown_h0, R.string.s3_grown_h1, R.string.s3_grown_h2, R.string.s3_grown_h3).forEachIndexed { i, h ->
            Text(stringResource(h), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = if (i == stage) S3Gold2 else S3Ink3)
        }
    }
    androidx.compose.animation.Crossfade(stage, label = "stage label", modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)) { s ->
        Text(stringResource(labels[s]), style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 17.sp), color = if (s == 3) S3Gold2 else S3Ink2,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clearAndSetSemantics {})
    }
}

// ───────────────────────────── Where a page puts its free height ─────────────────────────────

/**
 * On a tall phone a short page used to hang at the top over an empty half. The free height is now
 * shared about 1 : 2 above and below the body, so the body sits in the upper middle, nearer the thumb.
 */
@Composable internal fun ColumnScope.S3AirAbove() = Spacer(Modifier.weight(.28f))
@Composable internal fun ColumnScope.S3AirBelow() = Spacer(Modifier.weight(.72f))

/** The same for pages that scroll: the first child (the title) stays at the top, the rest shares the free height. */
internal class S3TitleThenMid(private val gap: Dp, private val share: Float = .28f, private val after: Int = 1) : Arrangement.Vertical {
    override val spacing: Dp get() = gap
    override fun androidx.compose.ui.unit.Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val g = gap.roundToPx()
        val free = (totalSize - sizes.sum() - g * (sizes.size - 1).coerceAtLeast(0)).coerceAtLeast(0)
        var y = 0
        sizes.forEachIndexed { i, size -> if (i == after) y += (free * share).toInt(); outPositions[i] = y; y += size + g }
    }
}
