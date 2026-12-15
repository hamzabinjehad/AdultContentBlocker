package app.hisn.android.nativeshell

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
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
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.layout.fillMaxSize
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
    val fmt = remember(locale) { DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), locale) }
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
                    val since = remember(day, locale) { java.time.LocalDate.now().minusDays((day - 1).coerceAtLeast(0).toLong()).format(DateTimeFormatter.ofPattern(datePattern("d MMM"), locale)) }
                    Text(Wins.short(givenBackMs), style = MaterialTheme.typography.displayLarge.storySerif().copy(
                        fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light,
                        brush = Brush.verticalGradient(listOf(Color(0xFFFFF6DC), Color(0xFFF8E8C0), Color(0xFFE7C684)))),
                        maxLines = 1, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.wins_given_since, since).lowerFirstInSentence(locale),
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
            val line = if (purpose != null) label + " " + stringResource(R.string.ah_tree_for, stringResource(UnrotAnswers.insteadTitle(purpose)).lowerInSentence(locale)) else label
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

/** The card the wood sits in: the onyx ground, a shade lifted. */
private val WoodCard = Color(0xFF0B0B0C)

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









/** Finished trees on the hill: the newest nine, and today's at the front makes ten. */
private const val FOREST_SHOWN = 9

/** One tree of the forest as the hill draws it: its painting, its height (1 is full), and its small label. */
private class ForestPlace(val art: ImageBitmap, val factor: Float, val label: String, val line: String, val now: Boolean, val view: TreeView)

/**
 * Where the forest's trees stand (premium pass, 04): two rows with depth. The older half stands in
 * the back row, smaller and higher up the hill; the newer half, today's last, in the front row,
 * bigger and lower. Up to four trees stand in one front row. The path down the middle stays clear.
 */
private fun placeForest(n: Int): List<Spot> {
    val back = if (n <= 4) 0 else n / 2
    val front = n - back
    fun bank(u: Float) = if (u < .5f) 40f + u * 2f * 112f else 228f + (u - .5f) * 2f * 98f
    return List(n) { i ->
        val inBack = i < back
        val c = if (inBack) i else i - back
        val inRow = if (inBack) back else front
        val u = (c + (if (inBack) .62f else .5f)) / (inRow + (if (inBack) .24f else 0f))
        // one place alone (day one) stands on the open grass right of the path
        val x = if (n == 1) 292f else bank(u.coerceIn(0f, 1f))
        val y = crest(x) + when { back == 0 -> 62f; inBack -> 22f; else -> 78f }
        Spot(x / 360f, y / 300f, if (inBack) 0 else 1, when { back == 0 -> 1.5f; inBack -> .92f; else -> 1.38f })
    }
}

/**
 * Forest (design/unrot-daily-tree-2026-11-28): one tree for every day. Over the top, the trees
 * planted (a count that only goes up), days in a row and days sealed with gold, and the forest's
 * level; the painted hill carries the last week's trees, today's at the front by its stage; under
 * it a month calendar of trees. Tapping a tree opens its day.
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
    val locale = appLocale()
    val rings = remember(forest, UnrotRings.version.intValue) { UnrotRings.count(context) }
    val stage = remember(forest) { UnrotTrees.stage(context) }
    var sheetFor by remember { mutableStateOf<TreeView?>(null) }
    val places = remember(forest, stage, locale) {
        val res = context.resources
        val short = DateTimeFormatter.ofPattern("d MMM", locale)
        // the last week's trees, as the iPhone draws them, and today's at the front
        val finished = forest.trees.takeLast(FOREST_SHOWN).map { t ->
            val view = treeViewOf(t, stage)
            val art = if (t.dry) dryArt else kinds[t.kind] ?: kinds.getValue("oak")
            val factor = when { t.dry -> .82f; t.great -> 1.3f; else -> 1f }
            val date = LocalDate.ofEpochDay(t.day)
            ForestPlace(art, factor, date.dayOfMonth.toString(), treeLine(res, view, locale) + " · " + date.format(short), false, view)
        }
        val nowArt = when {
            forest.todayDry -> dryArt
            stage == 0 -> soilArt
            stage < app.hisn.core.TreeRuns.LAST_STAGE -> saplingArt
            else -> kinds[forest.todayKind] ?: kinds.getValue("oak")
        }
        val nowFactor = when { forest.todayDry -> .82f; stage == 0 -> .55f; stage <= 2 -> .7f; stage == 3 -> .8f; else -> 1f }
        val today = currentTreeView(forest, stage)
        finished + ForestPlace(nowArt, nowFactor, res.getString(R.string.tr_tree_now), treeLine(res, today, locale), true, today)
    }
    var picked by remember(places) { mutableIntStateOf(places.lastIndex) }
    val desc = stringResource(R.string.tr_forest_desc, forest.planted, forest.dryTrees)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFF8E8C0))

    Column(Modifier.fillMaxWidth().background(WoodCard).padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val layout = remember(places) { placeForest(places.size) }
        // Day one: no tree is finished yet, so today's place on the hill is a dashed spot for tonight.
        val dayOne = forest.trees.isEmpty()
        val tonight = stringResource(R.string.up3_forest_tonight)
        val tonightStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = GlassGoldW)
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
                            // a tap picks the tree and opens its day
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
                    if (dayOne && t.now) {
                        // the ghost spot: a dashed arch where tonight's tree will stand, breathing slowly
                        val beat = .5f + .5f * sin(p * 2f)
                        val gw = size.width * .13f; val gh = gw * 1.25f
                        val tl = Offset(x - gw / 2, y - gh)
                        drawCircle(Brush.radialGradient(listOf(GlassGoldW.copy(alpha = .10f + .14f * beat), Color.Transparent), center = Offset(x, y - gh / 2), radius = gh),
                            gh, Offset(x, y - gh / 2))
                        val ghost = Path().apply {
                            addRoundRect(androidx.compose.ui.geometry.RoundRect(tl.x, tl.y, tl.x + gw, tl.y + gh,
                                topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(gw / 2), topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(gw / 2),
                                bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(gw * .14f), bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(gw * .14f)))
                        }
                        drawPath(ghost, GlassGoldW.copy(alpha = .45f + .35f * beat), style = Stroke(1.5.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                        val text = measurer.measure(tonight, tonightStyle)
                        drawText(text, topLeft = Offset(x - text.size.width / 2f, y - gh / 2 - text.size.height / 2f))
                        return@forEach
                    }
                    if (i == picked) drawCircle(Brush.radialGradient(listOf(GlassGoldW.copy(alpha = .35f), Color.Transparent), center = Offset(x, y - h * .5f), radius = h * .9f), h * .9f, Offset(x, y - h * .5f))
                    drawOval(Color.Black.copy(alpha = .42f), Offset(x - h * .42f, y - h * .08f), androidx.compose.ui.geometry.Size(h * .9f, h * .24f))
                    // a great tree stands in a soft halo of its own
                    if (t.view.great) {
                        val hc = Offset(x, y - h * .6f); val hr = h * 1.2f
                        drawCircle(Brush.radialGradient(0f to Color(0xFFFFF4D6).copy(alpha = .75f), .45f to Color(0xFFF8E8C0).copy(alpha = .38f),
                            .75f to Color(0xFFE7C684).copy(alpha = .12f), 1f to Color.Transparent, center = hc, radius = hr), hr, hc)
                    }
                    // today's tree breathes with a slow light
                    if (t.now) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDF96).copy(alpha = .30f + .25f * (.5f + .5f * sin(p * 2f))), Color.Transparent), center = Offset(x, y - h * .5f), radius = h), h, Offset(x, y - h * .5f))
                    val side = (h * 1.3f).toInt().coerceAtLeast(1)
                    rotate(sin(p + i * .8f) * 2.2f * .6f, pivot = Offset(x, y)) {
                        drawImage(t.art, dstOffset = androidx.compose.ui.unit.IntOffset((x - side / 2f).toInt(), (y - side * .9f).toInt()),
                            dstSize = androidx.compose.ui.unit.IntSize(side, side), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                    }
                    // a day sealed with gold wears a thin gold ring round the grass at its foot
                    if (t.view.sealed) {
                        val rw = side * .78f; val rh = rw * .28f
                        val tl = Offset(x - rw / 2, y - side * .02f - rh / 2)
                        drawOval(GlassGoldW.copy(alpha = .30f), tl, androidx.compose.ui.geometry.Size(rw, rh), style = Stroke(4.dp.toPx()))
                        drawOval(GlassGoldW, tl, androidx.compose.ui.geometry.Size(rw, rh), style = Stroke(1.5.dp.toPx()))
                    }
                    // its day of the month, small, just under its foot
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
        if (dayOne) {
            // "Stay clean today": what tonight brings, in gold, where the first tree's line will be.
            val kind = stringResource(treeKindName(forest.todayKind)).lowercase(locale)
            val cardShape = RoundedCornerShape(16.dp)
            Column(
                Modifier.padding(horizontal = 14.dp).fillMaxWidth().clip(cardShape).background(Color(0xFF1C1A16))
                    .border(1.dp, GlassGoldW.copy(alpha = .55f), cardShape).padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Text(stringResource(R.string.up3_day1_title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFF5F1E9), modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.up3_day1_body, kind), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    color = Color(0xFFB9AE9A), modifier = Modifier.padding(top = 2.dp))
            }
        } else places.getOrNull(picked)?.let { t ->
            Text(t.line, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp))
        }
        // Three counts: trees planted (it never goes down), days in a row, and days sealed with gold.
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ForestCount(forest.planted.toString(), androidx.compose.ui.res.pluralStringResource(R.plurals.tr_stat_planted, forest.planted), Modifier.weight(1f))
            ForestCount(forest.inARow.toString(), androidx.compose.ui.res.pluralStringResource(R.plurals.fr2_in_a_row, forest.inARow), Modifier.weight(1f))
            ForestCount(forest.sealedTrees.toString(), stringResource(R.string.tr_cal_sealed), Modifier.weight(1f))
        }
        // Days the shield stayed closed all day, of all time. A zero is not a record: hidden until the first.
        if (rings > 0) Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldRingMark(Modifier.size(16.dp), lit = rings > 0)
            Text(androidx.compose.ui.res.pluralStringResource(R.plurals.fr2_closed_days, rings, rings), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF8E8C0))
        }
        ForestCalendar(forest, stage, Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp)) { view -> haptics.tick(); sheetFor = view }
    }
    sheetFor?.let { view ->
        UnrotTreeSheet(
            view,
            onSeedBox = if (view.today && UnrotSeeds.canChangeToday(context, forest)) ({ onOpen("seedbox") }) else null,
            onDismiss = { sheetFor = null }
        )
    }
}

/** One of Forest's three counts: a number in the serif and what it counts. */
@Composable
private fun ForestCount(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .05f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 24.sp), color = Color(0xFFF8E8C0), maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp), color = Color(0xFFB9AE9A), maxLines = 2)
    }
}

/**
 * Forest's title is its level (design/unrot-app-v2-2026-11-29): "A grove", "19 trees · a wood at
 * 30", and a thin bar to the next level.
 */
@Composable
internal fun ForestLevelTitle(planted: Int, onShare: (() -> Unit)? = null, onHelp: () -> Unit) {
    val level = app.hisn.core.TreeRuns.level(planted)
    val next = app.hisn.core.TreeRuns.nextLevelAt(planted)
    val from = app.hisn.core.TreeRuns.levelStartAt(planted)
    val part = if (next <= 0) 1f else ((planted - from).toFloat() / (next - from)).coerceIn(0f, 1f)
    val trees = androidx.compose.ui.res.pluralStringResource(R.plurals.tr_chip_trees, planted, planted)
    val sub = if (next <= 0) trees else trees + " · " + stringResource(R.string.tr_level_next,
        stringResource(forestLevelName(app.hisn.core.TreeRuns.level(next))).replaceFirstChar { it.lowercase(appLocale()) }, next)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(forestLevelName(level)), style = MaterialTheme.typography.headlineLarge.storySerif().copy(fontSize = 32.sp, lineHeight = 38.sp),
                modifier = Modifier.weight(1f).semantics { heading() })
            // Share sits in the title bar again, beside "?" (BEST-OF-BOTH 10). Only the trees go out.
            if (onShare != null) androidx.compose.material3.IconButton(onClick = onShare) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.fr2_share), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.IconButton(onClick = onHelp) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = stringResource(R.string.explain_progress_title), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val gold = MaterialTheme.colorScheme.primary
        val shown = grow(part, 300)
        Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(4.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White.copy(alpha = .10f))) {
            Box(Modifier.fillMaxWidth(shown).height(4.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFFA57F3E), gold))))
        }
    }
}

/** "Lemon tree", "Dry cherry", "Young olive tree": a day's tree in words, outside composition. */
private fun treeLine(res: android.content.res.Resources, view: TreeView, locale: java.util.Locale): String {
    val name = res.getString(treeKindName(view.kind)).lowerInSentence(locale)
    val words = when {
        view.dry -> res.getString(R.string.tr_plaque_dry, name)
        else -> when (view.stage) {
            0 -> res.getString(R.string.tr_plaque_seed, name)
            1 -> res.getString(R.string.tr_plaque_sprout, name)
            2 -> res.getString(R.string.tr_plaque_sapling, name)
            3 -> res.getString(R.string.tr_plaque_young, name)
            else -> res.getString(R.string.tr_plaque_full, name)
        }
    }
    return words.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

/**
 * A month of trees, Monday first: each finished day shows the tree it grew (its kind, a willow
 * after a dry day, a dry tree), a small gold ring on a day sealed with gold and a star on a great
 * tree; today is outlined in gold at its stage. Days before the first one stay blank.
 */
@Composable
private fun ForestCalendar(forest: app.hisn.core.TreeRuns.Forest, stage: Int, modifier: Modifier = Modifier, onDay: (TreeView) -> Unit) {
    val locale = appLocale()
    val haptics = rememberHisnHaptics()
    val byDay = remember(forest) { forest.trees.associateBy { it.day } }
    val first = forest.trees.firstOrNull()?.day ?: forest.today
    val firstMonth = java.time.YearMonth.from(LocalDate.ofEpochDay(first))
    val lastMonth = java.time.YearMonth.from(LocalDate.ofEpochDay(forest.today))
    var shown by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(lastMonth.toString()) }
    val month = java.time.YearMonth.parse(shown).let { if (it.isAfter(lastMonth)) lastMonth else if (it.isBefore(firstMonth)) firstMonth else it }
    val from = month.atDay(1).toEpochDay(); val to = month.atEndOfMonth().toEpochDay()
    val finished = forest.trees.filter { it.day in from..to }
    val clean = finished.count { !it.dry }
    val gold = Color(0xFFE7C684)
    val muted = Color(0xFFA9A399)
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = .045f)).padding(horizontal = 10.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CalendarArrow(left = true, enabled = month.isAfter(firstMonth), label = stringResource(R.string.tr_cal_prev)) { haptics.tick(); shown = month.minusMonths(1).toString() }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val title = month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
                    .replaceFirstChar { it.titlecase(locale) } + (if (month.year != lastMonth.year) " ${month.year}" else "")
                Text(title, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp), color = Color.White,
                    modifier = Modifier.semantics { heading() })
                if (finished.isNotEmpty()) Text(stringResource(R.string.tr_cal_clean, clean, finished.size),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = muted)
            }
            CalendarArrow(left = false, enabled = month.isBefore(lastMonth), label = stringResource(R.string.tr_cal_next)) { haptics.tick(); shown = month.plusMonths(1).toString() }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)) {
            java.time.DayOfWeek.entries.forEach { d ->
                Text(d.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall,
                    color = muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells = lead + month.lengthOfMonth()
        val dates = DateTimeFormatter.ofPattern(datePattern("EEEE d MMMM"), locale)
        val res = LocalContext.current.resources
        for (row in 0 until (cells + 6) / 7) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val index = row * 7 + col - lead
                    Box(Modifier.weight(1f).aspectRatio(.84f).padding(1.5.dp), contentAlignment = Alignment.Center) {
                        if (index in 0 until month.lengthOfMonth()) {
                            val day = from + index
                            val tree = byDay[day]
                            val today = day == forest.today
                            val view = when {
                                tree != null -> treeViewOf(tree, stage)
                                today -> currentTreeView(forest, stage)
                                else -> null
                            }
                            val cellShape = RoundedCornerShape(12.dp)
                            val words = view?.let { LocalDate.ofEpochDay(day).format(dates) + ": " + treeLine(res, it, locale) }
                            Box(
                                Modifier.fillMaxSize().clip(cellShape)
                                    .then(if (today) Modifier.border(1.5.dp, gold, cellShape).background(gold.copy(alpha = .08f)) else Modifier)
                                    .then(if (view != null) Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = words) { onDay(view) }
                                        .semantics { contentDescription = words ?: "" } else Modifier)
                            ) {
                                Text((index + 1).toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = if (view != null) muted else muted.copy(alpha = .35f),
                                    modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp))
                                if (view != null) {
                                    Image(androidx.compose.ui.res.painterResource(view.art), contentDescription = null,
                                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(if (view.great) .98f else .80f).aspectRatio(1f))
                                    if (view.sealed) GoldRingMark(Modifier.align(Alignment.BottomEnd).padding(2.dp).size(12.dp))
                                    if (view.great) Image(androidx.compose.ui.res.painterResource(R.drawable.unrot_3d_star), contentDescription = null,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(1.dp).size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        // What the marks mean, once.
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Legend({ GoldRingMark(Modifier.size(12.dp)) }, stringResource(R.string.tr_cal_sealed))
            Legend({ Image(androidx.compose.ui.res.painterResource(R.drawable.unrot_tree_willow), null, Modifier.size(16.dp)) }, stringResource(R.string.tr_cal_willow))
            Legend({ Image(androidx.compose.ui.res.painterResource(R.drawable.unrot_tree_dry), null, Modifier.size(16.dp)) }, stringResource(R.string.tr_cal_dry))
            Legend({ Box(Modifier.size(12.dp).border(1.5.dp, gold, RoundedCornerShape(3.dp))) }, stringResource(R.string.tr_cal_today))
        }
    }
}

@Composable
private fun Legend(mark: @Composable () -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        mark()
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = Color(0xFFA9A399), maxLines = 1)
    }
}

@Composable
private fun CalendarArrow(left: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            if (left) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowLeft else androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null, tint = Color.White.copy(alpha = if (enabled) .8f else .2f)
        )
    }
}
