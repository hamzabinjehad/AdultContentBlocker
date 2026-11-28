package app.hisn.android.nativeshell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.hisn.android.GlassMoments
import app.hisn.android.R
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.drawText
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Your wood (Glasshouse round 11, after Forest): every day with Unrot becomes a tree on the hill
 * around the glasshouse. Its size is that day's time given back; a heavy day is a small bush,
 * never a dead tree. Only the day adult content got through (the glass broke) stays a dry tree.
 * Kinds of tree are earned with days, never bought; in winter pines wear snow. Today is the
 * sapling still growing. Painted trees on a painted hill, swaying in the wind.
 */

internal enum class TreeKind(val unlockDay: Int, val label: Int) {
    OAK(1, R.string.wood_oak), PINE(7, R.string.wood_pine), CHERRY(14, R.string.wood_cherry),
    LEMON(21, R.string.wood_lemon), OLIVE(30, R.string.wood_olive), WILLOW(45, R.string.wood_willow)
}

internal class WoodTree(val date: LocalDate, val gainMs: Long, val kind: TreeKind?, val dry: Boolean, val today: Boolean)

/** The kind of tree a day grew: one of the kinds unlocked by then, picked steadily by its date. */
internal fun treeKindFor(date: LocalDate, dayNumber: Int): TreeKind {
    val open = TreeKind.entries.filter { it.unlockDay <= dayNumber.coerceAtLeast(1) }
    val h = ((date.toEpochDay() * 2654435761L) ushr 7).toInt() and 0x7fffffff
    // The newest kind shows up more often, so a fresh unlock is seen at once.
    return if (h % 3 == 0) open.last() else open[h % open.size]
}

private fun winter(date: LocalDate) = date.month == Month.DECEMBER || date.month == Month.JANUARY || date.month == Month.FEBRUARY

internal fun woodTrees(w: WinsSummary, brokenDay: Long): List<WoodTree> {
    // [WinsSummary.daily] starts at the oldest day Android still remembers, not always at the start.
    val days = w.daily.mapIndexed { i, feed ->
        val date = w.dailyFrom.plusDays(i.toLong())
        val dayNumber = (date.toEpochDay() - w.start.toEpochDay()).toInt() + 1
        WoodTree(date, (w.base.feedMs - feed).coerceAtLeast(0L), treeKindFor(date, dayNumber), date.toEpochDay() == brokenDay, false)
    }
    val today = LocalDate.now()
    return days + WoodTree(today, 0L, null, today.toEpochDay() == brokenDay, true)
}

private val GlassGoldW = Color(0xFFE7C684)

@Composable
internal fun UnrotWoodCard(w: WinsSummary) {
    val context = LocalContext.current
    val all = remember(w) { woodTrees(w, GlassMoments.brokenDay(context)) }
    val trees = remember(all) { all.takeLast(MAX_TREES) }
    // One tree for every day with Unrot, even the days Android no longer remembers; gains count from their own first day.
    UnrotWoodCard(trees, w.day, w.base.feedMs, w.givenBackMs, treeCount = maxOf(all.size, w.day),
        gainDays = if (w.gains.isNotEmpty()) w.gains.size else w.day - 1)
}

/**
 * The wood when Android has given no usage numbers yet: still a tree for every day with Unrot,
 * all one size, so the top of Progress is never empty. The dry tree and today's sapling are real.
 */
@Composable
internal fun UnrotWoodCardByDays(day: Int) {
    val context = LocalContext.current
    val broken = remember { GlassMoments.brokenDay(context) }
    val trees = remember(day, broken) {
        val today = LocalDate.now()
        (day - 1 downTo 1).map { back ->
            val date = today.minusDays(back.toLong())
            WoodTree(date, 30 * 60_000L, treeKindFor(date, day - back), date.toEpochDay() == broken, false)
        }.takeLast(MAX_TREES - 1) + WoodTree(today, 0L, null, today.toEpochDay() == broken, true)
    }
    UnrotWoodCard(trees, day, 60 * 60_000L, 0L, treeCount = maxOf(trees.size, day))
}

/** A wood of sample days, for looking at the trees on a phone with no history (debug builds only). */
@Composable
internal fun UnrotWoodPreview(onBack: () -> Unit) {
    val today = LocalDate.now()
    val trees = remember {
        (22 downTo 1).map { back ->
            val date = today.minusDays(back.toLong()); val n = 23 - back
            WoodTree(date, ((20 + (n * 37) % 70) * 60_000L).takeIf { n % 9 != 4 } ?: 2 * 60_000L, treeKindFor(date, n * 2 + 2), n == 15, false)
        } + WoodTree(today, 0L, null, false, true)
    }
    DetailScaffold(stringResource(R.string.wood_title), onBack) { pad ->
        // The wood, then the week card and the seed box on the same sample days, to look at them on a phone with no history.
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UnrotWoodCard(trees, 46, 110 * 60_000L, 14 * 3_600_000L)
            UnrotWeekCard(trees)
            UnrotSeedBoxCard(9)
        }
    }
}

@Composable
private fun UnrotWoodCard(trees: List<WoodTree>, day: Int, baseFeedMs: Long, givenBackMs: Long,
                          treeCount: Int = trees.size, gainDays: Int = day - 1) {
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    var picked by remember(trees) { mutableIntStateOf(trees.lastIndex) }
    val appear = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) appear.animateTo(1f, tween(1800, easing = LinearEasing)) }
    val wind = rememberInfiniteTransition(label = "wood-wind")
    val phase by wind.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val locale = appLocale()
    val fmt = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM", locale) }
    val names = TreeKind.entries.associateWith { stringResource(it.label) }
    val woodDesc = stringResource(R.string.wood_desc, treeCount, Wins.short(givenBackMs))
    val art = rememberTreeArt()
    val hill = ImageBitmap.imageResource(R.drawable.unrot_wood_hill)

    Column(
        Modifier.fillMaxWidth().background(WoodCard).padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // In the first week the hill shows a plot for each day still to come, so the week has a shape to fill.
        val slots = remember(trees) { placeTrees(maxOf(trees.size, if (day <= 7) 7 else 0)) }
        val layout = remember(slots, trees) { slots.take(trees.size) }
        Box(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1080f / 864f).clipToBounds()
                .semantics { contentDescription = woodDesc }
                .pointerInput(trees) {
                    detectTapGestures { tap ->
                        val wpx = size.width.toFloat(); val hpx = size.height.toFloat()
                        val best = layout.indices.minByOrNull { i ->
                            val (x, y) = layout[i].pos(wpx, hpx)
                            abs(x - tap.x) + abs(y - hpx * .05f - tap.y) * .6f
                        }
                        if (best != null && best != picked) { picked = best; haptics.tick() }
                    }
                }
        ) {
            val p = if (reduce) 0f else phase
            // The hill is the painting the jar and the trees come from, one hand for the whole world.
            drawImage(hill, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
            slots.drop(trees.size).forEach { spot ->
                val (x, y) = spot.pos(size.width, size.height)
                val w = size.width * .062f * spot.scale * appear.value.coerceIn(0f, 1f)
                drawOval(Color(0xFFF8E8C0).copy(alpha = .30f), Offset(x - w / 2, y - w * .17f), androidx.compose.ui.geometry.Size(w, w * .34f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7f, 6f))))
            }
            // Back rows first, so the front trees stand over them.
            layout.indices.sortedBy { layout[it].fy }.forEach { i ->
                val spot = layout[i]
                val t = trees[i]
                val (x, y) = spot.pos(size.width, size.height)
                val grow = easeBack(((appear.value - i * (.7f / layout.size)) / .3f).coerceIn(0f, 1f))
                if (grow <= 0f) return@forEach
                val full = size.width * .105f * spot.scale
                val sizeFactor = if (t.today) .8f else (.62f + .38f * (t.gainMs / (baseFeedMs * .5f).coerceAtLeast(1f))).coerceIn(.62f, 1f)
                val h = full * sizeFactor * grow
                val sway = sin(p + i * .8f) * 2.2f
                val haze = 0f
                if (i == picked) {
                    drawCircle(Brush.radialGradient(listOf(GlassGoldW.copy(alpha = .35f), Color.Transparent), center = Offset(x, y - h * .5f), radius = h * .9f), h * .9f, Offset(x, y - h * .5f))
                }
                // each tree stands in a small pool of lamp light, with its own shadow
                drawOval(Color.Black.copy(alpha = .42f), Offset(x - h * .42f, y - h * .08f), androidx.compose.ui.geometry.Size(h * .9f, h * .24f))
                if (t.today) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDF96).copy(alpha = .30f + .25f * (.5f + .5f * sin(p * 2f))), Color.Transparent), center = Offset(x, y - h * .5f), radius = h), h, Offset(x, y - h * .5f))
                drawTree(t, Offset(x, y), h, sway, haze, art)
            }
            // A few fireflies over the wood.
            if (!reduce) for (k in 0 until 7) {
                val fx = ((k * .173f + p / 12f) % 1f) * size.width
                val fy = size.height * (.25f + .3f * ((k * .41f) % 1f)) + sin(p * 2 + k) * 8f
                val tw = .5f + .5f * sin(p * 3 + k * 2)
                drawStar(Offset(fx, fy), 3f + 3f * tw, Color(0xFFFFE39A).copy(alpha = .3f + .5f * tw))
            }
        }
        // The one number of the page lies over the lower edge of the wood, with the trees and the daily average on glass.
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, .42f to Color.Transparent, .86f to WoodCard.copy(alpha = .9f), 1f to WoodCard)))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(Modifier.weight(1f)) {
                if (givenBackMs > 0) {
                    val since = remember(day, locale) { java.time.LocalDate.now().minusDays((day - 1).coerceAtLeast(0).toLong()).format(DateTimeFormatter.ofPattern("d MMM", locale)) }
                    Text(Wins.short(givenBackMs), style = MaterialTheme.typography.displayLarge.storySerif().copy(
                        fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light,
                        brush = Brush.verticalGradient(listOf(Color(0xFFFFF6DC), Color(0xFFF8E8C0), Color(0xFFE7C684)))),
                        maxLines = 1, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.wins_given_since, since).replaceFirstChar { it.lowercase(locale) },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = Color.White, maxLines = 1)
                } else if (day <= 1) {
                    // Day one: no total yet, so the page says what tonight brings.
                    Text(stringResource(R.string.an_day, 1), style = MaterialTheme.typography.displayMedium.storySerif().copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Light),
                        color = Color.White, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.wood_day1), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 20.sp), color = Color.White.copy(alpha = .86f))
                } else {
                    Text(stringResource(R.string.wood_title), style = MaterialTheme.typography.headlineMedium.storySerif(), color = Color.White,
                        modifier = Modifier.semantics { heading() })
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WoodChip { Image(bitmap = art.oak, contentDescription = null, modifier = Modifier.size(18.dp)); Text(treeCount.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White) }
                val perDay = if (day > 1) givenBackMs / gainDays.coerceAtLeast(1) else 0L
                if (perDay >= 60_000L) WoodChip { Text(stringResource(R.string.start_guess_value, Wins.short(perDay)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White) }
            }
        }
        }
        trees.getOrNull(picked)?.let { t ->
            val label = when {
                t.today -> stringResource(R.string.wood_today)
                t.dry -> stringResource(R.string.wood_dry, fmt.format(t.date))
                t.gainMs < 5 * 60_000L -> stringResource(R.string.wood_small, fmt.format(t.date))
                else -> stringResource(R.string.wood_tree, fmt.format(t.date), Wins.short(t.gainMs), names[t.kind] ?: "")
            }
            // What that day's time was for, when the person said so on Today.
            val purpose = Ahead.purpose(LocalContext.current, t.date)?.takeIf { it != Ahead.SKIP }
            val line = if (purpose != null) label + " " + stringResource(R.string.ah_tree_for, stringResource(UnrotAnswers.insteadTitle(purpose)).lowercase(locale)) else label
            Text(line, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 18.dp))
        }
    }
}

/** A small glass chip that sits on the wood. */
@Composable
private fun WoodChip(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF141416).copy(alpha = .62f))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .24f), Color.White.copy(alpha = .08f))), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), content = content
    )
}

private const val MAX_TREES = 24

/** Where each tree stands: rows from the front (0) back, newest at the front. */
/**
 * Where each tree stands on the painted hill, as fractions of the picture. [row] 0 is the back
 * row near the crest; later rows are lower and nearer. [scale] grows towards the front.
 */
private class Spot(val fx: Float, val fy: Float, val row: Int, val scale: Float) {
    fun pos(w: Float, h: Float): Pair<Float, Float> = Pair(fx * w, fy * h)
}

/** The crest of the painted hill, in the picture's own 360 × 300 units. */
private fun crest(x: Float): Float = 104f + 34f * ((x - 180f) / 180f) * ((x - 180f) / 180f)

/**
 * Oldest days at the back, newest at the front, in one to four rows. Trees stand on the two
 * grass banks only: the painted path down the middle of the hill stays clear.
 */
private fun placeTrees(n: Int): List<Spot> {
    val rows = when { n <= 5 -> 1; n <= 10 -> 2; n <= 18 -> 3; else -> 4 }
    val per = kotlin.math.ceil(n / rows.toFloat()).toInt().coerceAtLeast(1)
    return List(n) { i ->
        val r = i / per; val c = i % per
        val inRow = minOf(per, n - r * per)
        val u = (c + .5f + (if (r % 2 == 1) .22f else -.08f)) / inRow
        val x = if (u < .5f) 38f + u * 2f * 114f else 232f + (u - .5f) * 2f * 92f
        // the painted hill is wide: rows step well down the slope, and trees grow as they come nearer
        val y = crest(x) + (if (rows == 1) 44f else 16f) + r * (if (rows >= 4) 30f else 36f)
        Spot(x / 360f, y / 300f, r, (.78f + r * .17f) * (if (n <= 8) 1.6f else 1f))
    }
}

private fun easeBack(t: Float): Float {
    val c = 1.9f; val x = t - 1f
    return 1f + (c + 1f) * x * x * x + c * x * x
}


/** One tree in the paintings' style: dark outline round the whole crown, flat colour, a light edge. */
/**
 * The hill, drawn (not a generated picture), in the picture's own 360 × 300 units like the
 * prototype's: a glow behind the crest, a far hill, the grass slope, the sandy path down the
 * middle (trees keep off it, see [placeTrees]), grass tufts, flowers and stars that twinkle.
 */
private fun DrawScope.drawHill(phase: Float) {
    val k = size.width / 360f
    fun o(x: Float, y: Float) = Offset(x * k, y * k)
    fun wave(speed: Float, shift: Float = 0f) = .5f + .5f * sin(phase * speed + shift)
    fun oval(c: Color, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float = 1f) =
        drawOval(c, Offset((cx - rx) * k, (cy - ry) * k), androidx.compose.ui.geometry.Size(rx * 2 * k, ry * 2 * k), alpha)
    fun glow(c: Color, cx: Float, cy: Float, r: Float, alpha: Float) =
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = alpha), Color.Transparent), center = o(cx, cy), radius = r * k), r * k, o(cx, cy))
    val brass = Color(0xFFB98F45); val lampLight = Color(0xFFFFDF96); val wood = Color(0xFF6B5836)
    val turn = phase / (2 * PI).toFloat() // 0..1 once per loop

    // the night sky, warm at the horizon
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF05070D), Color(0xFF0B1220), Color(0xFF1A1710)), startY = 0f, endY = 200f * k),
        size = androidx.compose.ui.geometry.Size(size.width, 200f * k)
    )
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFE2A0).copy(alpha = .55f), Color(0xFFE7C684).copy(alpha = .16f), Color.Transparent), center = o(180f, 124f), radius = 150f * k),
        150f * k, o(180f, 124f)
    )
    for (i in 0 until 26) {
        val tw = .25f + .7f * wave(2f, i * 1.7f)
        drawCircle(Color(0xFFFFE9B0).copy(alpha = tw), (if (i % 4 == 0) 1.4f else .8f) * k, o(fieldRnd(i) * 360f, 4f + fieldRnd(i + 40) * 100f))
    }
    // the moon
    drawCircle(Color(0xFFF6E6B8).copy(alpha = .07f), 30f * k, o(300f, 46f))
    drawCircle(Color(0xFFF6E6B8).copy(alpha = .09f), 21f * k, o(300f, 46f))
    drawCircle(Color(0xFFF7ECC9), 13f * k, o(300f, 46f))
    drawCircle(Color(0xFFE3D4A6).copy(alpha = .7f), 3f * k, o(295f, 42f)); drawCircle(Color(0xFFE3D4A6).copy(alpha = .6f), 2f * k, o(304f, 51f))
    // two clouds, drifting
    val drift = (wave(1f) - .5f) * 46f
    for ((cx, cy, c) in listOf(Triple(258f + drift, 56f, Color(0xFF141C2C)), Triple(58f - drift * .6f, 40f, Color(0xFF111827)))) {
        oval(c, cx, cy + 3f, 22f, 5f, .9f); oval(c, cx - 8f, cy, 9f, 6f, .9f); oval(c, cx + 5f, cy - 2f, 11f, 7f, .9f)
    }
    // the far ridge, its pines, a lit glasshouse and an owl
    drawPath(Path().apply {
        moveTo(-20f * k, 138f * k); quadraticTo(26f * k, 92f * k, 92f * k, 134f * k); lineTo(262f * k, 136f * k)
        quadraticTo(326f * k, 90f * k, 380f * k, 120f * k); lineTo(380f * k, 300f * k); lineTo(-20f * k, 300f * k); close()
    }, Color(0xFF0B1811))
    val pines = floatArrayOf(18f, 112f, 34f, 104f, 52f, 112f, 300f, 104f, 318f, 98f, 336f, 106f, 354f, 114f)
    for (i in 0 until pines.size / 2) {
        val x = pines[i * 2]; val y = pines[i * 2 + 1]
        for (d in listOf(0f, 6f)) drawPath(Path().apply {
            moveTo(x * k, (y + d) * k); lineTo((x - 5f - d * .16f) * k, (y + d + 13f) * k); lineTo((x + 5f + d * .16f) * k, (y + d + 13f) * k); close()
        }, Color(0xFF08130D))
    }
    glow(lampLight, 64f, 102f, 16f, .35f + .2f * wave(3f))
    drawPath(Path().apply {
        moveTo(56f * k, 110f * k); lineTo(56f * k, 102f * k); lineTo(64f * k, 96f * k); lineTo(72f * k, 102f * k); lineTo(72f * k, 110f * k); close()
    }, Color(0xFF0B1811))
    drawRect(lampLight.copy(alpha = .85f), o(59f, 103f), androidx.compose.ui.geometry.Size(10f * k, 6f * k))
    drawPath(Path().apply {
        moveTo(56f * k, 110f * k); lineTo(56f * k, 102f * k); lineTo(64f * k, 96f * k); lineTo(72f * k, 102f * k); lineTo(72f * k, 110f * k)
        moveTo(64f * k, 103f * k); lineTo(64f * k, 109f * k); moveTo(59f * k, 106f * k); lineTo(69f * k, 106f * k)
    }, brass, style = Stroke(.8f * k))
    oval(Color(0xFF1C2A22), 318f, 93f, 3.2f, 4.2f)
    if (wave(1f, 2f) < .97f) { drawCircle(lampLight, .9f * k, o(316.8f, 92f)); drawCircle(lampLight, .9f * k, o(319.2f, 92f)) }
    // mist over the valley
    oval(Color(0xFFCFE3C4), 120f + (wave(1f) - .5f) * 60f, 150f, 150f, 13f, .08f)
    oval(Color(0xFFCFE3C4), 260f - (wave(1f, 1f) - .5f) * 50f, 170f, 130f, 10f, .06f)
    // the back hill and the slope
    drawPath(Path().apply {
        moveTo(-20f * k, 178f * k); quadraticTo(70f * k, 128f * k, 150f * k, 150f * k); quadraticTo(230f * k, 172f * k, 380f * k, 160f * k)
        lineTo(380f * k, 300f * k); lineTo(-20f * k, 300f * k); close()
    }, Color(0xFF10241A).copy(alpha = .85f))
    val slope = Path().apply {
        moveTo(-10f * k, 150f * k); quadraticTo(180f * k, 98f * k, 370f * k, 150f * k)
        lineTo(370f * k, 300f * k); lineTo(-10f * k, 300f * k); close()
    }
    drawPath(slope, Brush.verticalGradient(0f to Color(0xFF6B9650), .22f to Color(0xFF3A6B3A), .6f to Color(0xFF1B4027), 1f to Color(0xFF081710), startY = 120f * k, endY = 300f * k))
    // the fields: mown rows that follow the hill, and a little grain so the grass is not flat
    clipPath(slope) {
        for (r in 0 until 7) {
            drawPath(Path().apply {
                moveTo(-10f * k, (166f + r * 21f) * k); quadraticTo(180f * k, (112f + r * 25f) * k, 370f * k, (166f + r * 21f) * k)
            }, if (r % 2 == 1) Color(0xFF0A1A10).copy(alpha = .35f) else Color(0xFF9FC77C).copy(alpha = .10f), style = Stroke((7f + r * 1.5f) * k))
        }
        for (i in 0 until 180) {
            drawCircle(if (i % 2 == 0) Color.White.copy(alpha = .04f) else Color.Black.copy(alpha = .08f), .8f * k, o(fieldRnd(i + 900) * 360f, 108f + fieldRnd(i + 1300) * 192f))
        }
    }
    drawPath(Path().apply {
        moveTo(30f * k, 140f * k); quadraticTo(180f * k, 104f * k, 330f * k, 140f * k); quadraticTo(180f * k, 118f * k, 30f * k, 140f * k); close()
    }, Color(0xFFFFF0B0).copy(alpha = .34f))
    // the path and its stepping stones
    drawPath(Path().apply {
        moveTo(184f * k, 126f * k)
        cubicTo(172f * k, 152f * k, 206f * k, 172f * k, 186f * k, 204f * k)
        cubicTo(170f * k, 230f * k, 136f * k, 250f * k, 140f * k, 300f * k)
        lineTo(190f * k, 300f * k)
        cubicTo(186f * k, 258f * k, 212f * k, 238f * k, 224f * k, 208f * k)
        cubicTo(238f * k, 172f * k, 198f * k, 152f * k, 190f * k, 126f * k)
        close()
    }, Brush.verticalGradient(listOf(Color(0xFFBFA56F), Color(0xFF3C301F)), startY = 126f * k, endY = 300f * k), alpha = .55f)
    val stones = floatArrayOf(183f, 148f, 5f, 192f, 166f, 6f, 198f, 186f, 7f, 190f, 208f, 8f, 176f, 228f, 9f, 164f, 250f, 10f, 158f, 274f, 11f)
    for (i in 0 until stones.size / 3) {
        val x = stones[i * 3]; val y = stones[i * 3 + 1]; val r = stones[i * 3 + 2]
        oval(Color(0xFFD9C08A), x, y, r, r * .42f, .5f); oval(Color(0xFFF3E2B4), x, y - .8f, r - 1.2f, r * .3f, .35f)
    }
    // the gate at the top of the path
    glow(lampLight, 187f, 116f, 9f, .4f + .15f * wave(3f, 1f))
    drawPath(Path().apply {
        moveTo(178f * k, 133f * k); lineTo(178f * k, 122f * k)
        arcTo(androidx.compose.ui.geometry.Rect(178f * k, 113f * k, 196f * k, 131f * k), 180f, 180f, false)
        lineTo(196f * k, 133f * k)
    }, brass, style = Stroke(1.7f * k, cap = StrokeCap.Round))
    drawCircle(Color(0xFFFFE7A6), 1.5f * k, o(187f, 115.5f))
    // the fence along the back of the hill
    for (i in 0 until 8) { val x = 26f + i * 13f; val y = crest(x) + 24f; drawLine(Color(0xFF5B4A2E), o(x, y), o(x, y - 9f), 1.7f * k, StrokeCap.Round) }
    for (d in listOf(18f, 21.5f)) drawPath(Path().apply {
        moveTo(26f * k, (crest(26f) + d) * k); quadraticTo(72f * k, (crest(72f) + d - 3f) * k, 117f * k, (crest(117f) + d) * k)
    }, wood, style = Stroke(1.1f * k))
    // the pond: the moon on the water, lily pads, a ripple, reeds and a bench
    oval(Color(0xFF06100C), 310f, 222f, 34f, 9.5f)
    drawOval(Brush.verticalGradient(listOf(Color(0xFF2B4A63), Color(0xFF0B1A26)), startY = 212.5f * k, endY = 229.5f * k), Offset(278f * k, 212.5f * k), androidx.compose.ui.geometry.Size(64f * k, 17f * k))
    oval(Color(0xFFF7ECC9), 318f, 220f, 7f * (.55f + .45f * wave(1.7f)), 1.4f, .35f + .45f * wave(1.7f))
    oval(Color(0xFFF7ECC9), 304f, 223f, 11f * (.6f + .4f * wave(1.7f, 2f)), 1f, .35f)
    oval(Color(0xFF2F5A38), 296f, 219f, 4f, 1.5f); oval(Color(0xFF2F5A38), 325f, 224f, 3.4f, 1.3f); drawCircle(Color(0xFFF7D7DC), 1f * k, o(297f, 218.4f))
    drawOval(Color(0xFFCFE3FF).copy(alpha = (1f - turn) * .6f), Offset((312f - 6f * (.3f + 2.3f * turn)) * k, (222f - 1.8f * (.3f + 2.3f * turn)) * k),
        androidx.compose.ui.geometry.Size(12f * (.3f + 2.3f * turn) * k, 3.6f * (.3f + 2.3f * turn) * k), style = Stroke(.6f * k))
    for ((x, h) in listOf(280f to 12f, 283f to 9f, 340f to 11f, 337f to 7f)) drawLine(Color(0xFF86B565).copy(alpha = .8f), o(x, 222f), o(x, 222f - h), 1.1f * k, StrokeCap.Round)
    for ((a, b) in listOf(o(260f, 210f) to o(276f, 210f), o(260f, 206f) to o(276f, 206f), o(262f, 210f) to o(262f, 214f), o(274f, 210f) to o(274f, 214f), o(261f, 210f) to o(261f, 204f), o(275f, 210f) to o(275f, 204f)))
        drawLine(wood, a, b, 1.4f * k, StrokeCap.Round)
    // grass that sways, wildflowers, mushrooms and dew
    for (i in 0 until 34) {
        val x = 8f + fieldRnd(i + 3) * 344f; if (x > 150f && x < 226f) continue
        val y = crest(x) + 34f + fieldRnd(i + 70) * 150f; val h = 6f + fieldRnd(i + 9) * 5f; val lean = sin(phase + i * .7f) * 1.6f
        for (dx in listOf(-3.5f, 0f, 3.5f)) drawLine(Color(0xFF8FBD6C).copy(alpha = .7f), o(x, y), o(x + dx + lean, y - h - (if (dx == 0f) 2f else 0f)), 1.2f * k, StrokeCap.Round)
    }
    val petals = listOf(Color(0xFFFFF6D8), Color(0xFFF7E6BB), Color(0xFFE7C684), Color(0xFFCFE3FF))
    for (i in 0 until 30) {
        val x = 6f + fieldRnd(i + 200) * 348f; if (x > 150f && x < 226f) continue
        val y = crest(x) + 40f + fieldRnd(i + 260) * 150f; val lean = sin(phase + i * 1.1f) * 1.2f
        drawLine(Color(0xFF86B565).copy(alpha = .7f), o(x, y), o(x + lean, y - 5f), .9f * k)
        drawCircle(petals[i % 4], (if (i % 3 == 0) 2.1f else 1.5f) * k, o(x + lean, y - 6f))
    }
    for ((x, y, c) in listOf(Triple(84f, 268f, Color(0xFFD9805C)), Triple(90f, 271f, Color(0xFFE7C684)), Triple(262f, 276f, Color(0xFFD9805C)))) {
        drawLine(Color(0xFFE9DFC8), o(x, y), o(x, y - 4f), 1.3f * k, StrokeCap.Round)
        drawArc(c, 180f, 180f, true, Offset((x - 3.2f) * k, (y - 6.6f) * k), androidx.compose.ui.geometry.Size(6.4f * k, 5.2f * k))
    }
    for (i in 0 until 16) {
        val x = 10f + fieldRnd(i + 700) * 340f; if (x > 150f && x < 226f) continue
        val tw = wave(1.5f, i * .9f)
        drawCircle(Color(0xFFFFF6D8).copy(alpha = .2f + .7f * tw), (1f + .8f * tw) * k, o(x, crest(x) + 46f + fieldRnd(i + 740) * 130f))
    }
    // three lanterns on the path, with moths
    val lamps = floatArrayOf(170f, 156f, 214f, 200f, 146f, 250f)
    for (i in 0 until 3) {
        val x = lamps[i * 2]; val y = lamps[i * 2 + 1]
        glow(lampLight, x, y - 15f, 20f, .34f + .2f * wave(3f, i * 1.1f))
        drawLine(Color(0xFF3A2F1C), o(x, y), o(x, y - 13f), 1.6f * k, StrokeCap.Round)
        drawRoundRect(Color(0xFFFFE7A6), o(x - 3.2f, y - 21f), androidx.compose.ui.geometry.Size(6.4f * k, 8f * k), androidx.compose.ui.geometry.CornerRadius(1.6f * k))
        drawPath(Path().apply { moveTo((x - 4.2f) * k, (y - 21f) * k); lineTo((x + 4.2f) * k, (y - 21f) * k); lineTo((x + 2f) * k, (y - 24.4f) * k); lineTo((x - 2f) * k, (y - 24.4f) * k); close() }, brass)
        drawRect(brass, o(x - 4f, y - 13.5f), androidx.compose.ui.geometry.Size(8f * k, 1.6f * k))
        for (j in 0 until 2) { val a = phase * (2f + j) + i * 2f + j * 3f; drawCircle(Color(0xFFFFF3CF), .9f * k, o(x + cos(a) * 6f, y - 17f + sin(a) * 4.5f)) }
    }
    // a rabbit in the grass: two small hops at the start of each loop
    val hop = if (turn < .16f) -abs(sin(turn / .16f * 2f * PI.toFloat())) * 5f else 0f
    val ear = if (turn > .5f && turn < .58f) -2f else 0f
    val rx = 112f; val ry = 236f + hop
    oval(Color.Black, rx, 238.5f, 8f, 2f, .4f)
    oval(Color(0xFFCFC6B4), rx, ry - 3f, 6.5f, 4.8f); drawCircle(Color(0xFFF1EBDC), 2f * k, o(rx - 6.5f, ry - 1.5f))
    drawCircle(Color(0xFFD9D0BE), 3.4f * k, o(rx + 5.5f, ry - 7f))
    oval(Color(0xFFD9D0BE), rx + 4.2f + ear, ry - 12.5f, 1.2f, 3.8f); oval(Color(0xFFC3B9A6), rx + 6.8f + ear, ry - 12.2f, 1.2f, 3.6f)
    drawCircle(Color(0xFF1A1612), .7f * k, o(rx + 6.8f, ry - 7.4f))
    // rocks, and the dark grass at the front edge
    oval(Color(0xFF1C2A20), 72f, 282f, 7f, 3.5f); oval(Color(0xFF3A4C3E), 68f, 280.5f, 4f, 1.6f); oval(Color(0xFF1C2A20), 250f, 286f, 9f, 4f)
    drawPath(Path().apply {
        moveTo(-10f * k, size.height + 4f * k)
        var x = -10f
        for (i in 0 until 48) { val h = 7f + fieldRnd(i + 500) * 13f; lineTo((x + 4f) * k, size.height + (4f - h) * k); lineTo((x + 7.9f) * k, size.height + 4f * k); x += 7.9f }
        lineTo(x * k, size.height + 10f * k); lineTo(-10f * k, size.height + 10f * k); close()
    }, Color(0xFF040A07))
    // the slope sinks into the card
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, WoodCard), startY = size.height * .84f, endY = size.height), topLeft = Offset(0f, size.height * .84f))
}

/** The card the wood sits in: the onyx ground, a shade lifted. */
private val WoodCard = Color(0xFF0B0B0C)

/** A steady pseudo-random 0..1 for [i], so the field is the same field every time it is drawn. */
private fun fieldRnd(i: Int): Float { val v = kotlin.math.sin(i * 127.1 + 311.7) * 43758.5453; return (v - kotlin.math.floor(v)).toFloat() }

/**
 * The painted trees (one family for Android, iPhone and Mac), each on its own patch of grass.
 * They replaced the trees that were drawn in code.
 */
internal class TreeArt(
    val oak: ImageBitmap, val pine: ImageBitmap, val cherry: ImageBitmap, val lemon: ImageBitmap,
    val olive: ImageBitmap, val willow: ImageBitmap, val winter: ImageBitmap, val sapling: ImageBitmap,
    val dry: ImageBitmap
) {
    fun of(t: WoodTree): ImageBitmap = when {
        t.today -> sapling
        t.dry -> dry
        t.gainMs < 5 * 60_000L -> sapling
        else -> when (t.kind) {
            TreeKind.PINE -> if (winter(t.date)) winter else pine
            TreeKind.CHERRY -> cherry
            TreeKind.LEMON -> lemon
            TreeKind.OLIVE -> olive
            TreeKind.WILLOW -> willow
            else -> oak
        }
    }
}

@Composable
internal fun rememberTreeArt(): TreeArt {
    @Composable fun img(id: Int) = ImageBitmap.imageResource(id)
    return TreeArt(
        img(R.drawable.unrot_tree_oak), img(R.drawable.unrot_tree_pine), img(R.drawable.unrot_tree_cherry),
        img(R.drawable.unrot_tree_lemon), img(R.drawable.unrot_tree_olive), img(R.drawable.unrot_tree_willow),
        img(R.drawable.unrot_tree_winter), img(R.drawable.unrot_tree_sapling), img(R.drawable.unrot_tree_dry)
    )
}

private fun DrawScope.drawTree(t: WoodTree, root: Offset, h: Float, sway: Float, haze: Float, art: TreeArt) {
    // The painting is square with the tree standing on a patch of grass near its foot.
    val side = (h * 1.3f).toInt().coerceAtLeast(1)
    rotate(sway * .6f, pivot = root) {
        drawImage(
            art.of(t),
            dstOffset = androidx.compose.ui.unit.IntOffset((root.x - side / 2f).toInt(), (root.y - side * .9f).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(side, side),
            // Trees further up the hill sit back in the evening haze.
            alpha = 1f - haze * .35f,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium
        )
    }
}









private const val FOREST_SHOWN = 7

/** One tree of the forest as the hill draws it: its painting, its height (1 is full), and its small label. */
private class ForestPlace(val art: ImageBitmap, val factor: Float, val label: String, val line: String, val now: Boolean, val view: TreeView)

/**
 * Forest (design/unrot-concept-2026-11-28): the painted hill carries the trees that left the glass,
 * oldest at the back. A tree planted alive stands full size in its own kind; a dry one is as tall
 * as the days it lived, each with its days; today's tree stands at the front by its stage. Over the
 * lower edge, the one number of the page: every clean day, which never goes down.
 */
@Composable
internal fun UnrotForestCard(forest: app.hisn.core.TreeRuns.Forest, givenBackMs: Long, onOpen: (String) -> Unit = {}) {
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val appear = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) appear.animateTo(1f, tween(1800, easing = LinearEasing)) }
    val wind = rememberInfiniteTransition(label = "forest-wind")
    val phase by wind.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val hill = ImageBitmap.imageResource(R.drawable.unrot_wood_hill)
    val kinds = mapOf(
        "oak" to ImageBitmap.imageResource(R.drawable.unrot_tree_oak), "pine" to ImageBitmap.imageResource(R.drawable.unrot_tree_pine),
        "cherry" to ImageBitmap.imageResource(R.drawable.unrot_tree_cherry), "maple" to ImageBitmap.imageResource(R.drawable.unrot_tree_maple),
        "olive" to ImageBitmap.imageResource(R.drawable.unrot_tree_olive), "lemon" to ImageBitmap.imageResource(R.drawable.unrot_tree_lemon),
        app.hisn.core.TreeRuns.WILLOW to ImageBitmap.imageResource(R.drawable.unrot_tree_willow)
    )
    val dryArt = ImageBitmap.imageResource(R.drawable.unrot_tree_dry)
    val saplingArt = ImageBitmap.imageResource(R.drawable.unrot_tree_sapling)
    val soilArt = ImageBitmap.imageResource(R.drawable.unrot_tree_soil)
    val context = LocalContext.current
    // The kind the person chose for a run, else the rule's kind (UnrotSeeds).
    val chosen = remember(forest, UnrotSeeds.version.intValue) { UnrotSeeds.runKinds(context) }
    val rings = remember(forest, UnrotRings.version.intValue) { UnrotRings.count(context) }
    var sheetFor by remember { mutableStateOf<TreeView?>(null) }
    val places = remember(forest, chosen) {
        val res = context.resources
        // the newest seven that left the glass, as the iPhone draws them
        val finished = forest.trees.takeLast(FOREST_SHOWN).map { t ->
            val view = treeViewOf(t, chosen)
            val art = if (t.safe) kinds[view.kind] ?: kinds.getValue("oak") else dryArt
            // a dry tree is as tall as the days it lived, never so small it cannot be seen
            val factor = if (t.safe) 1f else (t.days / app.hisn.core.TreeRuns.SAFE_DAYS.toFloat()).coerceIn(.38f, 1f)
            val line = if (t.safe) res.getString(R.string.tr_pick_safe, res.getString(treeKindName(view.kind)), t.days)
                else res.getQuantityString(R.plurals.tr_pick_dry, t.days, t.days)
            ForestPlace(art, factor, res.getString(R.string.tr_tree_days, t.days), line, false, view)
        }
        val stage = forest.stage()
        val nowArt = when {
            forest.currentDay <= 0 || stage == 0 -> soilArt
            stage <= 2 -> saplingArt
            else -> kinds[UnrotSeeds.kindOf(chosen, forest.currentStart, forest.currentKind)] ?: kinds.getValue("oak")
        }
        val nowFactor = when { forest.currentDay <= 0 || stage == 0 -> .55f; stage <= 2 -> .7f; stage == 3 -> .8f; else -> 1f }
        finished + ForestPlace(nowArt, nowFactor, res.getString(R.string.tr_tree_now),
            res.getString(R.string.tr_pick_now, forest.currentDay), true, currentTreeView(forest, chosen))
    }
    var picked by remember(places) { mutableIntStateOf(places.lastIndex) }
    val desc = stringResource(R.string.tr_forest_desc, forest.cleanDays, forest.safeTrees, forest.dryTrees)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFF8E8C0))

    Column(Modifier.fillMaxWidth().background(WoodCard).padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // The one number of the page first: every clean day, which never goes down.
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(forest.cleanDays.toString(), style = MaterialTheme.typography.displayLarge.storySerif().copy(
                    fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light,
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF6DC), Color(0xFFF8E8C0), Color(0xFFE7C684)))),
                    maxLines = 1, modifier = Modifier.semantics { heading() })
                Text(androidx.compose.ui.res.pluralStringResource(R.plurals.tr_clean_days_label, forest.cleanDays),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = Color.White, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (forest.safeTrees > 0) WoodChip { Image(bitmap = kinds.getValue("oak"), contentDescription = null, modifier = Modifier.size(18.dp)); Text(forest.safeTrees.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White) }
                if (givenBackMs >= 60_000L) WoodChip {
                    Image(androidx.compose.ui.res.painterResource(R.drawable.unrot_3d_hourglass), contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(Wins.short(givenBackMs), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
        val layout = remember(places) { placeTrees(places.size) }
        Box(Modifier.fillMaxWidth()) {
            Canvas(
                Modifier.fillMaxWidth().aspectRatio(1080f / 864f).clipToBounds()
                    .semantics { contentDescription = desc }
                    .pointerInput(places) {
                        detectTapGestures { tap ->
                            val wpx = size.width.toFloat(); val hpx = size.height.toFloat()
                            val best = layout.indices.minByOrNull { i ->
                                val (x, y) = layout[i].pos(wpx, hpx)
                                abs(x - tap.x) + abs(y - hpx * .05f - tap.y) * .6f
                            }
                            // a tap picks the tree and opens its page
                            if (best != null) { picked = best; haptics.tick(); sheetFor = places.getOrNull(best)?.view }
                        }
                    }
            ) {
                val p = if (reduce) 0f else phase
                drawImage(hill, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                // Back rows first, so the front trees stand over them.
                layout.indices.sortedBy { layout[it].fy }.forEach { i ->
                    val spot = layout[i]
                    val t = places[i]
                    val (x, y) = spot.pos(size.width, size.height)
                    val grow = easeBack(((appear.value - i * (.7f / layout.size)) / .3f).coerceIn(0f, 1f))
                    if (grow <= 0f) return@forEach
                    val h = size.width * .105f * spot.scale * t.factor * grow
                    if (i == picked) drawCircle(Brush.radialGradient(listOf(GlassGoldW.copy(alpha = .35f), Color.Transparent), center = Offset(x, y - h * .5f), radius = h * .9f), h * .9f, Offset(x, y - h * .5f))
                    drawOval(Color.Black.copy(alpha = .42f), Offset(x - h * .42f, y - h * .08f), androidx.compose.ui.geometry.Size(h * .9f, h * .24f))
                    if (t.now) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDF96).copy(alpha = .30f + .25f * (.5f + .5f * sin(p * 2f))), Color.Transparent), center = Offset(x, y - h * .5f), radius = h), h, Offset(x, y - h * .5f))
                    val side = (h * 1.3f).toInt().coerceAtLeast(1)
                    rotate(sin(p + i * .8f) * 2.2f * .6f, pivot = Offset(x, y)) {
                        drawImage(t.art, dstOffset = androidx.compose.ui.unit.IntOffset((x - side / 2f).toInt(), (y - side * .9f).toInt()),
                            dstSize = androidx.compose.ui.unit.IntSize(side, side), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                    }
                    // its days, small, just under its foot
                    if (grow >= 1f) {
                        val text = measurer.measure(t.label, labelStyle)
                        val tl = Offset(x - text.size.width / 2f, y + 2.dp.toPx())
                        drawRoundRect(Color(0xFF141416).copy(alpha = .62f), tl - Offset(4.dp.toPx(), 1.dp.toPx()),
                            androidx.compose.ui.geometry.Size(text.size.width + 8.dp.toPx(), text.size.height + 2.dp.toPx()),
                            androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
                        drawText(text, topLeft = tl)
                    }
                }
            }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, .78f to Color.Transparent, 1f to WoodCard)))
        }
        places.getOrNull(picked)?.let { t ->
            Text(t.line, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp))
        }
        // Days the shield stayed closed all day, of all time. A zero is not a record: hidden until the first ring.
        if (rings > 0) Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldRingMark(Modifier.size(16.dp), lit = rings > 0)
            Text(stringResource(R.string.tr_rings_count, rings), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF8E8C0))
        }
    }
    sheetFor?.let { view ->
        UnrotTreeSheet(
            view,
            onSeedBox = if (view.status == TreeView.GROWING && UnrotSeeds.canChangeNow(forest)) ({ onOpen("seedbox") }) else null,
            onDismiss = { sheetFor = null }
        )
    }
}
