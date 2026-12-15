package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.android.StepIns
import app.hisn.core.ForestPrizes
import app.hisn.core.ForestRange
import app.hisn.core.PlusGate
import app.hisn.core.TreeRuns
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

// The premium Forest (design/unlure-forest-ux-2026-12-13, canvas row "Premium Forest", approved 13 Dec 2026).
// The tab as it was before is UnrotProgressClassic (UnrotProgress.kt), kept compiled until the owner has seen this.

private val FoGold = Color(0xFFE7C684)
private val FoGoldHi = Color(0xFFF1D79C)
private val FoGoldLo = Color(0xFFB98A2E)
private val FoInk = Color(0xFFF4EBDD)
private val FoInkHi = Color(0xFFF8EEDC)
private val FoSoft = Color(0xFFEDE2CC)
private val FoMuted = Color(0xFFB9AE9A)
private val FoDim = Color(0xFF8D877D)
private val FoOnGold = Color(0xFF1A1408)

/** A card of the premium Forest: dark glass, a faint edge. */
private fun Modifier.forestCard(shape: RoundedCornerShape = RoundedCornerShape(24.dp)): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(Color(0xF21F1E22), Color(0xF2141416))))
    .border(1.dp, Color.White.copy(alpha = .07f), shape)

/**
 * The Forest tab: the hill under a night sky with the Week / Month / All pill, the range's clean
 * days as one big number, today's tree stage by stage, the range's calendar, the next prize and
 * the shelf of nine, this week in three numbers, three helpers, and the doors to the seed box and
 * to Look deeper (which holds everything the tab used to unfold). Today's tree is drawn, never
 * counted ([ForestRange]).
 */
@Composable
internal fun UnrotForestTab(state: HisnState, padding: PaddingValues, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    val usageOn = remember(resumes) { Usage.hasAccess(context) }
    val wins by produceState<WinsSummary?>(null, resumes, usageOn, state.personal.day) {
        value = if (!usageOn) null else withContext(Dispatchers.IO) { runCatching { Wins.read(context, state) }.getOrNull() }
    }
    val forest = remember(resumes, GlassUi.version.intValue, UnrotSeeds.version.intValue, state.personal.day) { UnrotTrees.read(context, state.personal.day) }
    val stage = remember(forest) { UnrotTrees.stage(context) }
    val prizes = remember(forest) { ForestPrizes.of(forest) }
    val rings = remember(forest, UnrotRings.version.intValue) { UnrotRings.count(context) }
    val historyLocked = remember(UnrotPlus.version.intValue) { PlusKeys.locked(context, PlusGate.Feature.LONG_HISTORY) }
    var picked by rememberSaveable { mutableIntStateOf(ForestRange.WEEK) }
    val range = ForestRange.clamp(picked, !historyLocked)
    var monthOf by rememberSaveable { mutableLongStateOf(forest.today) }
    val days = remember(forest, range, monthOf) { ForestRange.days(forest, range, monthOf) }
    val withToday = remember(forest, range, monthOf) { ForestRange.hasToday(forest, range, monthOf) }
    var keyFor by remember { mutableStateOf<PlusGate.Feature?>(null) }
    PlusKeySheet(keyFor) { keyFor = null }
    var help by rememberSaveable { mutableStateOf(false) }
    if (help) ProgressExplainerSheet(onDismiss = { help = false })
    var sheetFor by remember { mutableStateOf<TreeView?>(null) }

    // This week, one window for all three numbers: the 7 dates ending today.
    val now = LocalDate.now()
    val week = remember(resumes) { StepIns.range(context, now.minusDays(6), now) }
    val kept = (week[StepIns.ADULT] ?: 0) + (week[StepIns.SITES] ?: 0)
    val checkIns = remember(resumes, CheckIns.version.intValue) { checkInsLast7(context, now) }
    // no usage data, no "before" yet, or nothing given back: the number is left out (as on iPhone), never "0 m"
    val given = wins?.let { w -> val base = w.base.feedMs; if (base > 0) w.daily.takeLast(7).sumOf { (base - it).coerceAtLeast(0L) } else 0L }?.takeIf { it > 0L }

    val level = stringResource(forestLevelName(TreeRuns.level(forest.planted)))
    val big = pluralStringResource(R.plurals.tr_chip_trees, forest.planted, forest.planted)
    val shareLine = stringResource(R.string.share_sprout_line)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 28.dp)
    ) {
        item(key = "hero") {
            ForestHero(
                forest, stage, range, days, withToday, historyLocked,
                onRange = { r ->
                    if (r > ForestRange.WEEK && historyLocked) { haptics.tap(); keyFor = PlusGate.Feature.LONG_HISTORY }
                    else { haptics.tick(); picked = r; monthOf = forest.today }
                },
                onShare = { haptics.tap(); shareTreeCard(context, treeKindArt(forest.todayKind), level, big, shareLine) },
                onHelp = { help = true },
                onTree = { haptics.tap(); sheetFor = it }
            )
        }
        item(key = "count") {
            // Day one: nothing has finished yet, so no big 0; what tonight brings instead.
            if (forest.trees.isEmpty()) ForestDayOne(forest)
            else ForestCleanCount(ForestRange.clean(days), if (forest.todayDry) 0 else forest.inARow, forest.sealedTrees, rings, countKey = "$range:$monthOf",
                showNumber = days.isNotEmpty())
        }
        item(key = "growing") { TodayGrowthCard(forest, stage) { haptics.tap(); onOpen("seedbox") } }
        item(key = "calendar") {
            ForestRangeCalendar(
                forest, stage, range, monthOf, days,
                onMonth = { haptics.tick(); monthOf = it },
                onOpenMonth = { haptics.tick(); picked = ForestRange.MONTH; monthOf = it },
                onDay = { haptics.tick(); sheetFor = it }
            )
        }
        item(key = "prizes") { NextPrizeCard(prizes) { haptics.tap(); onOpen("prizes") } }
        item(key = "week") { ThisWeekCard(kept, given, checkIns) }
        item(key = "helpers") {
            HelpersRow(
                onSleep = { haptics.tap(); onOpen("schedule") },
                onFocus = { haptics.tap(); FocusRequest.open.value = true },
                onCalm = { haptics.tap(); runCatching { context.startActivity(app.hisn.android.PauseEntry.intent(context)) } }
            )
        }
        item(key = "doors") {
            ForestDoors(forest.todayKind, onSeedBox = { haptics.tap(); onOpen("seedbox") }, onDeeper = { haptics.tap(); onOpen("deeper") })
        }
    }
    // A prize earned since the last look: its reveal, once (UnrotForestPrizes.kt).
    val reveal = remember(prizes, PrizeReveals.version.intValue) { PrizeReveals.pending(context, prizes) }
    reveal?.let { p -> PrizeRevealMoment(p) { PrizeReveals.shownAll(context, prizes) } }
    sheetFor?.let { view ->
        UnrotTreeSheet(
            view,
            onSeedBox = if (view.today && UnrotSeeds.canChangeToday(context, forest)) ({ sheetFor = null; onOpen("seedbox") }) else null,
            onDismiss = { sheetFor = null }
        )
    }
}

/** Days with a check-in among the 7 dates ending today (CheckIns keeps 60 days on this phone). */
private fun checkInsLast7(context: Context, today: LocalDate): Int = runCatching {
    val p = context.applicationContext.getSharedPreferences("check_ins", Context.MODE_PRIVATE)
    (0..6).count { p.contains("${today.minusDays(it.toLong()).toEpochDay()}:mood") }
}.getOrDefault(0)

// ───────────────────────── Hero: sky, title, hill, range pill ─────────────────────────

@Composable
private fun ForestHero(
    forest: TreeRuns.Forest, stage: Int, range: Int, days: List<TreeRuns.Tree>, withToday: Boolean, historyLocked: Boolean,
    onRange: (Int) -> Unit, onShare: () -> Unit, onHelp: () -> Unit, onTree: (TreeView) -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        // the sky darkens from the page's own black, so no edge shows under the status bar
        Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to bg, .16f to Color(0xFF0C0804), .34f to Color(0xFF120C05), .82f to Color(0xFF120C05), 1f to bg))
    ) {
        // a few still stars over the crest
        Canvas(Modifier.matchParentSize()) {
            listOf(Triple(.133f, .17f, .6f), Triple(.362f, .15f, .45f), Triple(.605f, .18f, .55f), Triple(.77f, .16f, .4f), Triple(.913f, .19f, .5f))
                .forEach { (x, y, a) -> drawCircle(Color(0xFFF5E6C4).copy(alpha = a), 1.dp.toPx(), Offset(size.width * x, size.height * y)) }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            ForestHeroTitle(forest.planted, onShare, onHelp)
            ForestHill(forest, stage, range, days, withToday, onTree)
            RangePill(range, historyLocked, onRange, Modifier.offset(y = (-14).dp))
        }
    }
}

@Composable
private fun ForestHeroTitle(planted: Int, onShare: () -> Unit, onHelp: () -> Unit) {
    val level = TreeRuns.level(planted)
    val next = TreeRuns.nextLevelAt(planted)
    val from = TreeRuns.levelStartAt(planted)
    val part = if (next <= 0) 1f else ((planted - from).toFloat() / (next - from)).coerceIn(0f, 1f)
    val trees = pluralStringResource(R.plurals.tr_chip_trees, planted, planted)
    val sub = if (next <= 0) trees else trees + " · " + stringResource(R.string.tr_level_next,
        stringResource(forestLevelName(TreeRuns.level(next))).replaceFirstChar { it.lowercase(appLocale()) }, next)
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(forestLevelName(level)), style = MaterialTheme.typography.headlineLarge.storySerif()
                .copy(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold), color = FoInkHi,
                modifier = Modifier.semantics { heading() })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val shown = grow(part, 300)
                Box(Modifier.width(96.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = .12f))) {
                    Box(Modifier.fillMaxWidth(shown).height(3.dp).clip(CircleShape).background(FoGold))
                }
                Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = FoMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        GlassCircleButton(Icons.Rounded.Share, stringResource(R.string.fr2_share), onShare)
        GlassCircleButton(Icons.AutoMirrored.Rounded.HelpOutline, stringResource(R.string.explain_progress_title), onHelp)
    }
}

@Composable
private fun GlassCircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = .07f)).border(1.dp, Color.White.copy(alpha = .08f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = FoInk, modifier = Modifier.size(18.dp)) }
    }
}

/** One tree as the hill draws it. */
private class HillTree(val view: TreeView, val art: Int, val factor: Float, val now: Boolean)

/** Where a tree stands, in the hill picture's share of width and height, and how big. */
private class HillSpot(val fx: Float, val fy: Float, val scale: Float)

/**
 * The trees' places: the shared rule of both apps ([app.hisn.core.ForestHill], tested in core):
 * up to four rows with depth, the oldest at the back, today's front right; the path stays clear,
 * and no tree stands straight in front of one in the row behind.
 */
private fun hillSpots(n: Int): List<HillSpot> = app.hisn.core.ForestHill.spots(n).map { HillSpot(it.fx, it.fy, it.scale) }

/** A spring that overshoots a little, for trees growing in. */
private fun overshoot(t: Float): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    val s = 1.70158f * 1.2f
    val u = t - 1f
    return 1f + (s + 1f) * u * u * u + s * u * u
}

/**
 * The hill, edge to edge: the range's trees (the newest [ForestRange.HILL_MAX], today's in front
 * at its stage), each swaying a little; fireflies and a slow glow on the crest. A tap on a tree
 * shows its date over it; a tap on that opens the day.
 */
@Composable
private fun ForestHill(forest: TreeRuns.Forest, stage: Int, range: Int, days: List<TreeRuns.Tree>, withToday: Boolean, onTree: (TreeView) -> Unit) {
    val context = LocalContext.current
    val res = context.resources
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val locale = appLocale()
    val bg = MaterialTheme.colorScheme.background
    val trees = remember(days, withToday, forest, stage) {
        ForestRange.hill(days).map { t ->
            HillTree(treeViewOf(t, stage), if (t.dry) R.drawable.unrot_tree_dry else treeKindArt(t.kind),
                when { t.dry -> .82f; t.great -> 1.3f; else -> 1f }, now = false)
        } + (if (withToday) listOf(HillTree(currentTreeView(forest, stage), treeStageArt(stage, forest.todayKind, forest.todayDry),
            if (forest.todayDry) .82f else 1f, now = true)) else emptyList())
    }
    val spots = remember(trees.size) { hillSpots(trees.size) }
    val bitmaps = remember(trees) { trees.map { it.art }.distinct().associateWith { ImageBitmap.imageResource(res, it) } }
    val hill = ImageBitmap.imageResource(R.drawable.unrot_wood_hill)
    var sel by remember(trees) { mutableIntStateOf(-1) }
    val total = remember(trees.size) { .15f + trees.size * .05f + .7f }
    val appear = remember(trees) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(appear) { if (!reduce) appear.animateTo(1f, tween((total * 1000).toInt(), easing = LinearEasing)) }
    val air = rememberInfiniteTransition(label = "forest-air")
    val phase by air.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "sway")
    val fly by air.animateFloat(0f, 1f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "fly")
    val measurer = rememberTextMeasurer()
    val todayWord = stringResource(R.string.tr_cal_today)
    val tonight = stringResource(R.string.up3_forest_tonight)
    val todayStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = FoOnGold)
    val tonightStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = FoGold)
    val desc = stringResource(R.string.tr_forest_desc, forest.planted, forest.dryTrees)
    val dayOne = forest.trees.isEmpty()

    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1080f / 864f)) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        fun side(i: Int) = w * .105f * spots[i].scale * trees[i].factor * 1.3f
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = desc }
                .pointerInput(trees, spots, w, h) {
                    detectTapGestures { tap ->
                        // the front-most tree whose picture holds the tap, else the nearest one close by
                        val hit = spots.indices.filter { i ->
                            val s = side(i); val x = spots[i].fx * w; val y = spots[i].fy * h
                            tap.x in (x - s * .42f)..(x + s * .42f) && tap.y in (y - s * .9f)..(y + s * .12f)
                        }.maxByOrNull { spots[it].fy } ?: spots.indices.minByOrNull { i ->
                            val s = side(i); abs(spots[i].fx * w - tap.x) / s + abs(spots[i].fy * h - s * .45f - tap.y) / s
                        }?.takeIf { i -> val s = side(i); abs(spots[i].fx * w - tap.x) < s * .8f && abs(spots[i].fy * h - s * .45f - tap.y) < s * .8f }
                        if (hit == null || (dayOne && trees.getOrNull(hit)?.now == true)) sel = -1
                        else { haptics.tick(); sel = if (sel == hit) -1 else hit }
                    }
                }
        ) {
            val p = if (reduce) 0f else phase
            drawImage(hill, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium)
            // the crest's warm light, breathing slowly
            val glow = if (reduce) .75f else .55f + .4f * (.5f + .5f * sin(p))
            val gc = Offset(size.width * .5f, size.height * .21f)
            drawOval(Brush.radialGradient(listOf(Color(0xFFFFCE78).copy(alpha = .42f * glow), Color.Transparent), center = gc, radius = size.width * .26f),
                topLeft = Offset(gc.x - size.width * .26f, gc.y - size.height * .19f), size = Size(size.width * .52f, size.height * .38f))
            spots.indices.sortedBy { spots[it].fy }.forEach { i ->
                val spot = spots[i]
                val t = trees[i]
                val x = spot.fx * size.width
                val y = spot.fy * size.height
                val grow = overshoot(((appear.value * total - (.15f + i * .05f)) / .7f).coerceIn(0f, 1f))
                if (grow <= 0f) return@forEach
                val s = side(i) * grow
                if (dayOne && t.now) {
                    // tonight's place: a dashed arch breathing where the first tree will stand
                    val beat = .5f + .5f * sin(p * 2f)
                    val gw = size.width * .13f; val gh = gw * 1.25f
                    val tl = Offset(x - gw / 2, y - gh)
                    drawCircle(Brush.radialGradient(listOf(FoGold.copy(alpha = .10f + .14f * beat), Color.Transparent), center = Offset(x, y - gh / 2), radius = gh), gh, Offset(x, y - gh / 2))
                    val ghost = Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(tl.x, tl.y, tl.x + gw, tl.y + gh,
                            topLeftCornerRadius = CornerRadius(gw / 2), topRightCornerRadius = CornerRadius(gw / 2),
                            bottomLeftCornerRadius = CornerRadius(gw * .14f), bottomRightCornerRadius = CornerRadius(gw * .14f)))
                    }
                    drawPath(ghost, FoGold.copy(alpha = .45f + .35f * beat), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                    val text = measurer.measure(tonight, tonightStyle)
                    drawText(text, topLeft = Offset(x - text.size.width / 2f, y - gh / 2 - text.size.height / 2f))
                    return@forEach
                }
                val c = Offset(x, y - s * .5f)
                // a picked tree and today's tree stand in a soft light (today's breathes)
                if (i == sel || t.now) {
                    val a = if (i == sel) .55f else .30f + .2f * (.5f + .5f * sin(p * 2f))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDD96).copy(alpha = a), Color.Transparent), center = c, radius = s * .95f), s * .95f, c)
                }
                // a great tree stands in a halo of its own
                if (t.view.great) {
                    val hc = Offset(x, y - s * .6f); val hr = s * 1.1f
                    drawCircle(Brush.radialGradient(0f to Color(0xFFFFF4D6).copy(alpha = .7f), .45f to Color(0xFFF8E8C0).copy(alpha = .34f),
                        .75f to FoGold.copy(alpha = .12f), 1f to Color.Transparent, center = hc, radius = hr), hr, hc)
                }
                drawOval(Color.Black.copy(alpha = .45f), Offset(x - s * .35f, y - s * .05f), Size(s * .7f, s * .17f))
                val px = s.toInt().coerceAtLeast(1)
                val bmp = bitmaps[t.art]
                if (bmp != null) rotate(sin(p + i * .9f) * 1.5f, pivot = Offset(x, y)) {
                    drawImage(bmp, dstOffset = IntOffset((x - px / 2f).toInt(), (y - px * .9f).toInt()), dstSize = IntSize(px, px), filterQuality = FilterQuality.Medium)
                }
                // a day sealed with gold wears a gold ring round the grass at its foot
                if (t.view.sealed) {
                    val rw = s * .76f; val rh = rw * .27f
                    val tl = Offset(x - rw / 2, y - s * .02f - rh / 2)
                    drawOval(FoGold.copy(alpha = .30f), tl, Size(rw, rh), style = Stroke(4.dp.toPx()))
                    drawOval(FoGold, tl, Size(rw, rh), style = Stroke(1.5.dp.toPx()))
                }
                // today's small gold tag under its foot
                if (t.now && grow >= 1f) {
                    val text = measurer.measure(todayWord, todayStyle)
                    val tl = Offset(x - text.size.width / 2f, y + 3.dp.toPx())
                    drawRoundRect(FoGold, tl - Offset(6.dp.toPx(), 3.dp.toPx()), Size(text.size.width + 12.dp.toPx(), text.size.height + 6.dp.toPx()), CornerRadius(7.dp.toPx()))
                    drawText(text, topLeft = tl)
                }
            }
            // fireflies drifting up and fading
            if (!reduce) FIREFLIES.forEach { f ->
                val k = ((fly * 18f / f.period) + f.delay) % 1f
                val a = if (k < .2f) k / .2f else 1f - (k - .2f) / .8f
                val c = Offset(size.width * f.x + f.dx.dp.toPx() * k, size.height * f.y + f.dy.dp.toPx() * k)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD98A).copy(alpha = .75f * a), Color.Transparent), center = c, radius = 6.dp.toPx()), 6.dp.toPx(), c)
                drawCircle(Color(0xFFFFE6B0).copy(alpha = a), f.r.dp.toPx(), c)
            }
        }
        // the hill's foot fades into the page
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.16f).background(Brush.verticalGradient(listOf(Color.Transparent, bg))))
        // the picked tree's date over it; a tap opens its day
        if (sel in trees.indices) {
            val t = trees[sel]
            val s = side(sel)
            val bx = (spots[sel].fx * w).coerceIn(w * .2f, w * .8f)
            val by = spots[sel].fy * h - s * .92f - 6f
            val date = if (t.now) stringResource(R.string.tab_today)
                else LocalDate.ofEpochDay(t.view.day).format(DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), locale))
            val note = treePlaqueWords(if (t.now) t.view.stage else TreeRuns.LAST_STAGE, t.view.kind, t.view.dry) +
                (if (t.view.sealed) " · " + stringResource(R.string.tr_cal_sealed) else "") +
                (if (t.view.great) " · " + stringResource(R.string.tr_tp_great) else "")
            val pop = remember(sel) { Animatable(if (reduce) 1f else 0f) }
            LaunchedEffect(sel) { if (!reduce) pop.animateTo(1f, tween(220)) }
            Layout(
                content = {
                    Row(
                        Modifier.graphicsLayer { alpha = pop.value; scaleX = .85f + .15f * pop.value; scaleY = .85f + .15f * pop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) }
                            .clip(RoundedCornerShape(14.dp)).background(Color(0xE6181614)).border(1.dp, FoGold.copy(alpha = .35f), RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { onTree(t.view) }.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(date, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = FoInkHi, maxLines = 1)
                            Text(note, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = FoGold, maxLines = 1)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = FoGold, modifier = Modifier.size(18.dp))
                    }
                },
                modifier = Modifier.matchParentSize()
            ) { measurables, constraints ->
                val placeable = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place((bx - placeable.width / 2f).roundToInt().coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0)),
                        (by - placeable.height).roundToInt().coerceAtLeast(0))
                }
            }
        }
    }
}

private class Firefly(val x: Float, val y: Float, val dx: Float, val dy: Float, val period: Float, val delay: Float, val r: Float)

private val FIREFLIES = listOf(
    Firefly(.10f, .60f, 18f, -40f, 7f, 0f, 2f), Firefly(.31f, .44f, -22f, -52f, 9f, .17f, 1.5f), Firefly(.54f, .70f, 26f, -34f, 8f, .37f, 1.5f),
    Firefly(.77f, .51f, -14f, -46f, 10f, .08f, 2f), Firefly(.90f, .73f, 16f, -30f, 7.5f, .53f, 1.5f), Firefly(.45f, .28f, -20f, -38f, 9.5f, .23f, 1.5f)
)

/** Week, Month, All: a glass pill with a gold slider; Month and All carry the key without Unlimited. */
@Composable
private fun RangePill(range: Int, locked: Boolean, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val labels = listOf(stringResource(R.string.pr_week), stringResource(R.string.pr_month), stringResource(R.string.pr_all))
    val slot = 80.dp
    val reduce = LocalReduceMotion.current
    val x by animateDpAsState(slot * range, if (reduce) tween(0) else spring(dampingRatio = .72f, stiffness = 380f), label = "range-pill")
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.clip(shape).background(Color(0xD91C1A18)).border(1.dp, Color.White.copy(alpha = .08f), shape).padding(4.dp)) {
        Box(Modifier.offset(x = x).size(slot, 40.dp).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(FoGoldHi, Color(0xFFD9B565)))))
        Row {
            labels.forEachIndexed { i, label ->
                val on = i == range
                Row(
                    Modifier.size(slot, 40.dp).clip(RoundedCornerShape(20.dp)).selectable(selected = on, role = Role.Tab) { onPick(i) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = if (on) FoOnGold else FoMuted)
                    if (locked && i > ForestRange.WEEK) Icon(Icons.Rounded.Lock, contentDescription = null, tint = FoMuted, modifier = Modifier.padding(start = 3.dp).size(11.dp))
                }
            }
        }
    }
}

// ───────────────────────── The big number ─────────────────────────

/**
 * The range's clean days as one big number, with days in a row and gold under it. While the range
 * has no finished day yet (Month on the 1st), the number is left out: no big 0, only the chips.
 */
@Composable
private fun ForestCleanCount(clean: Int, inARow: Int, sealed: Int, rings: Int, countKey: String, showNumber: Boolean = true) {
    val reduce = LocalReduceMotion.current
    val shown = remember(countKey) { Animatable(if (reduce) clean.toFloat() else 0f) }
    LaunchedEffect(countKey, clean) {
        if (reduce) shown.snapTo(clean.toFloat()) else shown.animateTo(clean.toFloat(), tween(1100, easing = CubicBezierEasing(.33f, 1f, .68f, 1f)))
    }
    val label = pluralStringResource(R.plurals.fr4_clean_days, clean)
    val rowLabel = pluralStringResource(R.plurals.fr2_in_a_row, inARow)
    val goldLabel = stringResource(R.string.tr_cal_sealed)
    Column(Modifier.fillMaxWidth().padding(top = if (showNumber) 2.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showNumber) Text(
            shown.value.roundToInt().toString(),
            style = MaterialTheme.typography.displayLarge.storySerif().copy(
                fontSize = 96.sp, lineHeight = 96.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-2).sp, fontFeatureSettings = "tnum",
                brush = Brush.verticalGradient(listOf(Color(0xFFFFF3D2), Color(0xFFEBCB86), FoGoldLo)),
                shadow = Shadow(FoGold.copy(alpha = .28f), Offset.Zero, 44f)
            ),
            modifier = Modifier.clearAndSetSemantics { contentDescription = "$clean $label" }
        )
        if (showNumber) Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), color = FoSoft)
        Row(Modifier.padding(top = if (showNumber) 10.dp else 0.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(color = FoInkHi, fontWeight = FontWeight.Bold)) { append(inARow.toString()) }
                append(" "); append(rowLabel)
            }, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = FoMuted)
            Box(Modifier.width(1.dp).height(14.dp).background(Color.White.copy(alpha = .14f)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(width = 16.dp, height = 7.dp).border(1.5.dp, FoGold, androidx.compose.foundation.shape.GenericShape { s, _ -> addOval(androidx.compose.ui.geometry.Rect(0f, 0f, s.width, s.height)) }))
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = FoInkHi, fontWeight = FontWeight.Bold)) { append(sealed.toString()) }
                    append(" "); append(goldLabel)
                }, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = FoMuted)
            }
        }
        // Days the shield stayed closed all day, of all time. A zero is not a record: hidden until the first.
        if (rings > 0) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldRingMark(Modifier.size(16.dp), lit = true)
            Text(pluralStringResource(R.plurals.fr2_closed_days, rings, rings), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = FoMuted)
        }
    }
}

/** Day one: no tree is finished, so no number yet; the first tree's promise instead. */
@Composable
private fun ForestDayOne(forest: TreeRuns.Forest) {
    val kind = stringResource(treeKindName(forest.todayKind)).lowerInSentence(appLocale())
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.padding(horizontal = 16.dp).padding(top = 4.dp).fillMaxWidth().clip(shape).background(Color(0xFF1C1A16))
            .border(1.dp, FoGold.copy(alpha = .55f), shape).padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Text(stringResource(R.string.up3_day1_title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = FoInkHi, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.up3_day1_body, kind), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = FoMuted, modifier = Modifier.padding(top = 2.dp))
    }
}

// ───────────────────────── Today's tree, stage by stage ─────────────────────────

@Composable
private fun TodayGrowthCard(forest: TreeRuns.Forest, stage: Int, onClick: () -> Unit) {
    val context = LocalContext.current
    val locale = appLocale()
    val reduce = LocalReduceMotion.current
    val kind = forest.todayKind
    val name = stringResource(treeKindName(kind)).lowerInSentence(locale)
    val title = stringResource(R.string.fr4_today_kind, name)
    val right = when {
        forest.todayDry -> treePlaqueWords(stage, kind, true)
        stage >= TreeRuns.LAST_STAGE -> treePlaqueWords(stage, kind, false)
        else -> stringResource(R.string.tr_next_full, treeHourWords(context, TreeRuns.stageHour(TreeRuns.LAST_STAGE)))
    }
    val air = rememberInfiniteTransition(label = "growing")
    val beat by air.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(3400, easing = LinearEasing)), label = "beat")
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val nowWord = stringResource(R.string.tr_tree_now)
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 26.dp).fillMaxWidth().forestCard()
            .clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = FoInk,
                modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(right, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = FoGold, maxLines = 1)
        }
        if (forest.todayDry) {
            // A dry day has no stage to show: the dry tree, and tomorrow's willow.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.unrot_tree_dry), contentDescription = null, modifier = Modifier.size(72.dp))
                Text(stringResource(R.string.tr_tomorrow_willow), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp), color = FoMuted)
            }
        } else {
            val reached = grow((stage.coerceIn(0, TreeRuns.LAST_STAGE) / TreeRuns.LAST_STAGE.toFloat()), 500)
            Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                // the line under the stages: gold up to now
                Canvas(Modifier.matchParentSize()) {
                    val y = size.height - 30.dp.toPx()
                    val x0 = size.width * .1f; val x1 = size.width * .9f
                    drawLine(Color.White.copy(alpha = .08f), Offset(x0, y), Offset(x1, y), 2.dp.toPx(), StrokeCap.Round)
                    if (reached > 0f) drawLine(Brush.horizontalGradient(listOf(FoGoldLo, FoGoldHi), x0, x1), Offset(x0, y), Offset(x0 + (x1 - x0) * reached, y), 2.dp.toPx(), StrokeCap.Round)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    for (i in 0..TreeRuns.LAST_STAGE) {
                        val now = i == stage
                        val later = i > stage
                        val time = if (i == 0) treeHourWords(context, UnrotTrees.dayEndHour(context)) else treeHourWords(context, TreeRuns.stageHour(i))
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                if (now) Box(Modifier.size(84.dp).graphicsLayer {
                                    val k = if (reduce) .5f else .5f + .5f * sin(beat)
                                    alpha = .35f + .5f * k; scaleX = .92f + .14f * k; scaleY = .92f + .14f * k
                                }.background(Brush.radialGradient(listOf(Color(0xFFFFDD96).copy(alpha = .45f), Color.Transparent)), CircleShape))
                                Image(
                                    painterResource(treeStageArt(i, kind, false)), contentDescription = treePlaqueWords(i, kind, false) + if (now) ", $nowWord" else "",
                                    colorFilter = if (later) grey else null,
                                    modifier = Modifier.size(if (now) 72.dp else 54.dp).alpha(if (later) .32f else 1f)
                                        .graphicsLayer { if (now && !reduce) translationY = -3.dp.toPx() * (.5f + .5f * sin(beat * 1.4f)) }
                                )
                            }
                            if (now) Text(nowWord, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FoOnGold,
                                modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(FoGold).padding(horizontal = 7.dp, vertical = 3.dp))
                            else Text(time, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = FoDim, maxLines = 1,
                                modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── The range's calendar ─────────────────────────

/**
 * The calendar of the range: a row of the 7 days ending today for Week, a month up to today for
 * Month (arrows page back), and one bar per month for All (a tap opens that month). Every finished
 * day shows its tree; today is outlined in gold at its stage; a tap opens the day.
 */
@Composable
private fun ForestRangeCalendar(
    forest: TreeRuns.Forest, stage: Int, range: Int, monthOf: Long, days: List<TreeRuns.Tree>,
    onMonth: (Long) -> Unit, onOpenMonth: (Long) -> Unit, onDay: (TreeView) -> Unit
) {
    val locale = appLocale()
    val clean = ForestRange.clean(days)
    val todayDate = LocalDate.ofEpochDay(forest.today)
    val shown = YearMonth.from(LocalDate.ofEpochDay(monthOf))
    val first = YearMonth.from(LocalDate.ofEpochDay(forest.trees.firstOrNull()?.day ?: forest.today))
    val title = when (range) {
        ForestRange.MONTH -> shown.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) } +
            (if (shown.year != todayDate.year) " ${shown.year}" else "")
        ForestRange.ALL -> stringResource(R.string.pr_all)
        else -> stringResource(R.string.anp_week_title)
    }
    val sub = if (days.isNotEmpty()) stringResource(R.string.tr_cal_clean, clean, days.size) else null
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().forestCard()
            .padding(start = 12.dp, end = 12.dp, top = if (range == ForestRange.MONTH) 8.dp else 16.dp, bottom = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = FoInk,
                    modifier = Modifier.semantics { heading() })
                if (range == ForestRange.MONTH && sub != null) Text(sub, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = FoGold)
            }
            if (range == ForestRange.MONTH) {
                MonthArrow(left = true, enabled = shown.isAfter(first), label = stringResource(R.string.tr_cal_prev)) { onMonth(shown.minusMonths(1).atDay(1).toEpochDay()) }
                MonthArrow(left = false, enabled = shown.isBefore(YearMonth.from(todayDate)), label = stringResource(R.string.tr_cal_next)) { onMonth(shown.plusMonths(1).atDay(1).toEpochDay()) }
            } else if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = FoGold)
        }
        val byDay = remember(forest) { forest.trees.associateBy { it.day } }
        val res = LocalContext.current.resources
        val dates = DateTimeFormatter.ofPattern(datePattern("EEEE d MMMM"), locale)
        fun viewFor(day: Long): TreeView? = when {
            day == forest.today -> currentTreeView(forest, stage)
            else -> byDay[day]?.let { treeViewOf(it, stage) }
        }
        when (range) {
            ForestRange.ALL -> {
                val months = remember(forest) { ForestRange.months(forest) }
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    months.forEach { m ->
                        val date = LocalDate.ofEpochDay(m.first)
                        val name = date.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) } +
                            (if (date.year != todayDate.year) " ${date.year}" else "")
                        val count = stringResource(R.string.fr4_count_of, m.clean, m.finished)
                        val part = grow(if (m.finished > 0) m.clean.toFloat() / m.finished else 0f, 200)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button, onClickLabel = name) { onOpenMonth(m.first) }
                                .semantics { contentDescription = "$name, $count" },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = FoInk, modifier = Modifier.width(96.dp), maxLines = 1)
                            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f))) {
                                if (part > 0f) Box(Modifier.fillMaxWidth(part).height(8.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(FoGoldLo, FoGoldHi))))
                            }
                            Text(count, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = FoMuted, textAlign = TextAlign.End, modifier = Modifier.width(64.dp), maxLines = 1)
                        }
                    }
                }
            }
            ForestRange.MONTH -> {
                Row(Modifier.fillMaxWidth()) {
                    java.time.DayOfWeek.entries.forEach { d ->
                        Text(d.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = FoDim, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                val start = shown.atDay(1)
                val lead = start.dayOfWeek.value - 1
                val lastShown = if (shown == YearMonth.from(todayDate)) todayDate.dayOfMonth else shown.lengthOfMonth()
                val rows = (lead + lastShown + 6) / 7
                for (row in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val index = row * 7 + col - lead
                            Box(Modifier.weight(1f)) {
                                if (index in 0 until shown.lengthOfMonth()) {
                                    val day = start.toEpochDay() + index
                                    val view = if (day <= forest.today) viewFor(day) else null
                                    ForestDayCell(view, index + 1, day == forest.today, view?.let { LocalDate.ofEpochDay(day).format(dates) + ": " + treeWordsPlain(res, it, locale) }) { view?.let(onDay) }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                Row(Modifier.fillMaxWidth()) {
                    for (k in 6 downTo 0) {
                        val day = forest.today - k
                        val date = LocalDate.ofEpochDay(day)
                        val view = viewFor(day)
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = FoDim, textAlign = TextAlign.Center)
                            ForestDayCell(view, date.dayOfMonth, day == forest.today, view?.let { date.format(dates) + ": " + treeWordsPlain(res, it, locale) }) { view?.let(onDay) }
                        }
                    }
                }
            }
        }
    }
}

/** "Lemon tree", "Dry cherry", "Young olive tree": a day's tree in words, outside composition. */
private fun treeWordsPlain(res: android.content.res.Resources, view: TreeView, locale: java.util.Locale): String {
    val name = res.getString(treeKindName(view.kind)).lowerInSentence(locale)
    val words = when {
        view.dry -> res.getString(R.string.tr_plaque_dry, name)
        else -> when (view.stage.coerceIn(0, TreeRuns.LAST_STAGE)) {
            0 -> res.getString(R.string.tr_plaque_seed, name)
            1 -> res.getString(R.string.tr_plaque_sprout, name)
            2 -> res.getString(R.string.tr_plaque_sapling, name)
            3 -> res.getString(R.string.tr_plaque_young, name)
            else -> res.getString(R.string.tr_plaque_full, name)
        }
    }
    return words.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

@Composable
private fun ForestDayCell(view: TreeView?, number: Int, today: Boolean, words: String?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(.84f).padding(1.5.dp).clip(shape)
            .then(if (today) Modifier.border(1.5.dp, FoGold, shape).background(FoGold.copy(alpha = .08f)) else Modifier)
            .then(if (view != null) Modifier.clickable(role = Role.Button, onClickLabel = words, onClick = onClick).semantics { contentDescription = words ?: "" } else Modifier)
    ) {
        Text(number.toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (view != null) FoDim else FoDim.copy(alpha = .35f), modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp))
        if (view != null) {
            Image(painterResource(view.art), contentDescription = null,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(if (view.great) .98f else .80f).aspectRatio(1f))
            if (view.sealed) GoldRingMark(Modifier.align(Alignment.BottomEnd).padding(2.dp).size(12.dp))
            if (view.great) Image(painterResource(R.drawable.unrot_3d_star), contentDescription = null, modifier = Modifier.align(Alignment.TopEnd).padding(1.dp).size(14.dp))
        }
    }
}

@Composable
private fun MonthArrow(left: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(if (left) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null, tint = Color.White.copy(alpha = if (enabled) .8f else .2f))
    }
}

// ───────────────────────── Prizes: the next one and the shelf ─────────────────────────

/** Each prize's brass object (design/unlure-forest-ux-2026-12-13). */
internal fun prizeArt(kind: ForestPrizes.Kind): Int = when (kind) {
    ForestPrizes.Kind.FIRST_TREE -> R.drawable.unrot_prize_first
    ForestPrizes.Kind.ROW_7 -> R.drawable.unrot_prize_row7
    ForestPrizes.Kind.ROW_14 -> R.drawable.unrot_prize_row14
    ForestPrizes.Kind.ROW_30 -> R.drawable.unrot_prize_row30
    ForestPrizes.Kind.ROW_60 -> R.drawable.unrot_prize_row60
    ForestPrizes.Kind.ROW_90 -> R.drawable.unrot_prize_row90
    ForestPrizes.Kind.GOLD_SEAL -> R.drawable.unrot_prize_seal
    ForestPrizes.Kind.GREAT_TREE -> R.drawable.unrot_prize_great
    ForestPrizes.Kind.ROW_365 -> R.drawable.unrot_prize_year
}

@Composable
internal fun prizeName(kind: ForestPrizes.Kind): String = when (kind) {
    ForestPrizes.Kind.FIRST_TREE -> stringResource(R.string.bo_earned_first)
    ForestPrizes.Kind.GOLD_SEAL -> stringResource(R.string.bo_earned_gold)
    ForestPrizes.Kind.GREAT_TREE -> stringResource(R.string.bo_earned_great)
    else -> ForestPrizes.need(kind).let { pluralStringResource(R.plurals.bo_earned_row, it, it) }
}

/** A prize not yet near: a flat grey shape of it. */
internal val PrizeLockedFilter = ColorFilter.tint(Color(0xFF4A4744), BlendMode.SrcIn)

/** The next prize: the brass, darker until it is earned. */
internal val PrizeNextFilter = ColorFilter.colorMatrix(ColorMatrix().apply {
    setToSaturation(.65f)
    timesAssign(ColorMatrix(floatArrayOf(.6f, 0f, 0f, 0f, 0f, 0f, .6f, 0f, 0f, 0f, 0f, 0f, .6f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
})

@Composable
private fun NextPrizeCard(prizes: List<ForestPrizes.Prize>, onClick: () -> Unit) {
    val next = ForestPrizes.next(prizes)
    val earned = ForestPrizes.earnedCount(prizes)
    val reduce = LocalReduceMotion.current
    val air = rememberInfiniteTransition(label = "prize")
    val bob by air.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "bob")
    val part = grow(next?.part ?: 1f, 600)
    val big = next?.let { pluralStringResource(R.plurals.fr4_days, it.toGo, it.toGo) } ?: stringResource(R.string.fr4_count_of, earned, prizes.size)
    val small = next?.let { stringResource(R.string.fr4_to_prize, prizeName(it.kind)) } ?: stringResource(R.string.fr4_prizes)
    val desc = stringResource(R.string.fr4_prizes) + ", " + stringResource(R.string.fr4_count_of, earned, prizes.size) + ". $big $small"
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().forestCard()
            .clickable(role = Role.Button, onClick = onClick).clearAndSetSemantics { contentDescription = desc }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 3.5.dp.toPx()
                    val inset = stroke / 2 + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(Color.White.copy(alpha = .08f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    if (part > 0f) {
                        drawArc(FoGold.copy(alpha = .25f), -90f, 360f * part, false, Offset(inset, inset), arcSize, style = Stroke(stroke * 2.4f, cap = StrokeCap.Round))
                        drawArc(FoGold, -90f, 360f * part, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
                Image(painterResource(prizeArt(next?.kind ?: ForestPrizes.Kind.ROW_365)), contentDescription = null,
                    colorFilter = if (next != null) PrizeNextFilter else null,
                    modifier = Modifier.size(62.dp).graphicsLayer { if (!reduce) translationY = -3.dp.toPx() * (.5f + .5f * sin(bob)) })
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(big, style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold), color = FoInkHi)
                Text(small, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = FoMuted)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = FoGold)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            prizes.forEach { p ->
                val isNext = next != null && p.kind == next.kind
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Image(painterResource(prizeArt(p.kind)), contentDescription = null,
                        colorFilter = when { p.earned -> null; isNext -> PrizeNextFilter; else -> PrizeLockedFilter },
                        modifier = Modifier.size(32.dp).alpha(if (p.earned || isNext) 1f else .85f)
                            .then(if (p.earned) Modifier.drawBehind {
                                drawCircle(Brush.radialGradient(listOf(FoGold.copy(alpha = .30f), Color.Transparent)), radius = size.minDimension * .75f)
                            } else Modifier))
                }
            }
        }
    }
}

// ───────────────────────── This week, helpers, doors ─────────────────────────

/** This week in three numbers, one window (the 7 dates ending today); kept out stays on this phone. */
@Composable
private fun ThisWeekCard(kept: Int, givenMs: Long?, checkIns: Int) {
    val privateWords = stringResource(R.string.wins_kept_private)
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().forestCard().padding(vertical = 14.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WeekFigure(kept.toString(), stringResource(R.string.fr4_kept_out), Modifier.weight(1f), lock = privateWords)
        if (givenMs != null) {
            Box(Modifier.width(1.dp).height(40.dp).background(Color.White.copy(alpha = .07f)))
            WeekFigure(Wins.short(givenMs), stringResource(R.string.bp_week_given), Modifier.weight(1f))
        }
        Box(Modifier.width(1.dp).height(40.dp).background(Color.White.copy(alpha = .07f)))
        WeekFigure("$checkIns/7", stringResource(R.string.fr4_check_ins), Modifier.weight(1f))
    }
}

@Composable
private fun WeekFigure(value: String, label: String, modifier: Modifier, lock: String? = null) {
    Column(modifier.semantics(mergeDescendants = true) { if (lock != null) contentDescription = "$value $label. $lock" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold), color = FoInk, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = FoMuted, maxLines = 1)
            if (lock != null) Icon(Icons.Rounded.Lock, contentDescription = null, tint = FoMuted, modifier = Modifier.size(10.dp))
        }
    }
}

/** Three helpers as brass objects with their names: quiet hours, a focus, a calm breath. */
@Composable
private fun HelpersRow(onSleep: () -> Unit, onFocus: () -> Unit, onCalm: () -> Unit) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Helper(R.drawable.unrot_3d_moon, stringResource(R.string.anp_sleep), Modifier.weight(1f), onSleep)
        Helper(R.drawable.unrot_3d_target, stringResource(R.string.anp_focus), Modifier.weight(1f), onFocus)
        Helper(R.drawable.unrot_3d_wave, stringResource(R.string.an_calm), Modifier.weight(1f), onCalm)
    }
}

@Composable
private fun Helper(art: Int, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(64.dp, 58.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp).fillMaxWidth().height(12.dp).drawBehind {
                scaleOval { drawCircle(Brush.radialGradient(listOf(FoGold.copy(alpha = .28f), Color.Transparent), center = center, radius = size.height / 2f), size.height / 2f, center) }
            })
            Image(painterResource(art), contentDescription = null, modifier = Modifier.size(52.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = FoSoft, maxLines = 1)
    }
}

/** The two doors: the seed box (today's kind as a seed) and Look deeper. */
@Composable
private fun ForestDoors(todayKind: String, onSeedBox: () -> Unit, onDeeper: () -> Unit) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Door(treeStageArt(0, todayKind, false), stringResource(R.string.bo_more_seeds), Modifier.weight(1f), onSeedBox)
        Door(R.drawable.unrot_3d_chart, stringResource(R.string.fr4_look_deeper), Modifier.weight(1f), onDeeper)
    }
}

@Composable
private fun Door(art: Int, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 58.dp).forestCard(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(34.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = FoInk,
            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = FoDim, modifier = Modifier.size(20.dp))
    }
}
