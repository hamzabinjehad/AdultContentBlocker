package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.TreeRuns
import kotlinx.coroutines.launch

/*
 * The premium pass (design/unrot-premium-2026-11-29): the glass always shows today's real tree with
 * its state drawn over it (a crack, a gold seal, the night), the morning planting, the stage reached,
 * and the glass for the home-screen widget drawn the same way. Unrot only.
 */

/** What is drawn over today's tree: nothing, the white crack, or the same lines sealed in gold. */
internal const val CRACK_NONE = 0
internal const val CRACK_WHITE = 1
internal const val CRACK_GOLD = 2

private val CGold = Color(0xFFF1CF86)
private val PGoldHi = Color(0xFFF8E8C0)
private val PGold = Color(0xFFE7C684)

/**
 * The crack, in the jar painting's own square (0 to 100 each way): a thin line down the dome's
 * right side with two short branches, where the old cracked painting had its own.
 */
private val CrackPoints = listOf(
    listOf(67.5f to 33f, 66.6f to 35.2f, 67.3f to 37.1f, 65.9f to 39.4f, 66.4f to 41f, 65.1f to 43.6f, 66.2f to 45.8f,
        64.8f to 48.3f, 65.6f to 50.4f, 64.6f to 52.9f, 65.3f to 55.1f, 64.2f to 57.6f, 64.8f to 59.9f, 63.9f to 62.5f),
    listOf(65.9f to 39.4f, 64.2f to 38.6f, 62.9f to 39.5f, 61.8f to 38.9f),
    listOf(64.8f to 48.3f, 63.1f to 49.4f, 62.2f to 48.9f, 60.9f to 50.3f),
    listOf(66.2f to 45.8f, 67.4f to 47.1f, 68.2f to 46.7f),
    listOf(64.2f to 57.6f, 62.9f to 58.8f)
)

internal fun jarCrackPath(w: Float, h: Float, from: Int = 0, to: Int = CrackPoints.size): Path = Path().apply {
    CrackPoints.subList(from, to).forEach { line ->
        line.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x / 100f * w, y / 100f * h) else lineTo(x / 100f * w, y / 100f * h) }
    }
}

/** The crack over the jar: thin white lines with a glint passing now and then, or the same lines in glowing gold. */
internal fun DrawScope.drawJarCrack(kind: Int, glint: Float) {
    if (kind == CRACK_NONE) return
    val main = jarCrackPath(size.width, size.height, 0, 1)
    val branches = jarCrackPath(size.width, size.height, 1)
    val w = size.width
    fun line(path: Path, color: Color, width: Float) = drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (kind == CRACK_GOLD) {
        line(main, CGold.copy(alpha = .20f), w * .016f); line(branches, CGold.copy(alpha = .16f), w * .012f)
        line(main, CGold.copy(alpha = .45f), w * .008f); line(branches, CGold.copy(alpha = .38f), w * .006f)
        line(main, Color(0xFFFFEFC6), (w * .0038f).coerceAtLeast(1.4f)); line(branches, Color(0xFFFFEFC6), (w * .0026f).coerceAtLeast(1.1f))
    } else {
        line(main, Color(0xFFF4F4F4).copy(alpha = .72f), (w * .0028f).coerceAtLeast(1.1f))
        line(branches, Color(0xFFF4F4F4).copy(alpha = .55f), (w * .0019f).coerceAtLeast(1f))
        if (glint > 0f) {
            line(main, Color.White.copy(alpha = .22f * glint), w * .009f)
            line(main, Color.White.copy(alpha = glint), (w * .0036f).coerceAtLeast(1.3f))
            line(branches, Color.White.copy(alpha = .8f * glint), (w * .0024f).coerceAtLeast(1f))
        }
    }
}

/** The crack's glint: dark most of the time, a short bright pass every 4.5 seconds; never with Reduce Motion. */
@Composable
internal fun rememberCrackGlint(on: Boolean): State<Float> {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "glint")
    val raw = t.animateFloat(0f, 1f, infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart), label = "g")
    return remember(on, reduce) {
        derivedStateOf {
            if (!on || reduce) 0f else {
                val v = raw.value
                when {
                    v < .7f -> 0f
                    v < .8f -> (v - .7f) / .1f
                    else -> 1f - (v - .8f) / .2f
                }
            }
        }
    }
}

/** Moonlight on the jar at night: less colour, a little darker, a touch of blue. */
internal val NightJarMatrix: ColorMatrix = ColorMatrix(floatArrayOf(
    .74f, 0f, 0f, 0f, 0f,
    0f, .78f, 0f, 0f, 2f,
    0f, 0f, .94f, 0f, 8f,
    0f, 0f, 0f, 1f, 0f
)).apply { timesAssign(ColorMatrix().apply { setToSaturation(.7f) }) }
internal val NightJarFilter: ColorFilter = ColorFilter.colorMatrix(NightJarMatrix)

/** The painted leaf turned gold, for the leaves that fall when the tree reaches a stage. */
private val GoldLeafFilter: ColorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    1.25f, 0f, 0f, 0f, 70f,
    0f, 1.02f, 0f, 0f, 48f,
    0f, 0f, .6f, 0f, 8f,
    0f, 0f, 0f, 1f, 0f
)).apply { timesAssign(ColorMatrix().apply { setToSaturation(0f) }) })

/** Three small gold leaves falling from the crown; [progress] runs 0 to 1, and 0 or 1 draws nothing. */
internal fun DrawScope.drawFallingLeaves(leaf: ImageBitmap, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val starts = listOf(Triple(.40f, .36f, -.13f), Triple(.56f, .34f, .09f), Triple(.48f, .41f, -.04f))
    starts.forEachIndexed { i, (sx, sy, dx) ->
        val delay = i * .07f
        val p = ((progress - delay) / (1f - .14f)).coerceIn(0f, 1f)
        if (p <= 0f || p >= 1f) return@forEachIndexed
        val alpha = if (p < .15f) p / .15f else 1f - (p - .15f) / .85f
        val fall = FastOutSlowInEasing.transform(p)
        val side = size.width * .07f
        val c = Offset(size.width * (sx + dx * fall), size.height * (sy + .36f * fall))
        rotate(200f * p * (if (i == 1) -1f else 1f), pivot = c) {
            drawImage(leaf, dstOffset = IntOffset((c.x - side / 2).toInt(), (c.y - side / 2).toInt()),
                dstSize = IntSize(side.toInt().coerceAtLeast(1), side.toInt().coerceAtLeast(1)),
                alpha = alpha.coerceIn(0f, 1f), colorFilter = GoldLeafFilter)
        }
    }
}

/** The small painted crescent over the jar at night. */
@Composable
internal fun NightCrescent(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.unrot_3d_moon), contentDescription = null,
        modifier = modifier.size(24.dp).graphicsLayer { alpha = .85f; rotationZ = -20f }
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(Color(0xFFDDE4FF).copy(alpha = .22f), Color.Transparent)), size.width * 1.1f)
            })
}

// ───────────────────────── The stage reached ─────────────────────────

/**
 * The stage today's tree last showed, kept per person's day: on a new day it starts from the seed,
 * and the first day ever stays quiet ([app.hisn.core.GlassEvent.UNSEEN]).
 */
internal object UnrotStageSeen {
    private const val EVENTS = "unrot-glass-events"
    private const val STAGE = "seenTreeStage"
    private const val DAY = "seenTreeStageDay"

    fun seen(context: Context, today: Long): Int = runCatching {
        val p = context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE)
        when {
            p.getLong(DAY, Long.MIN_VALUE) == today -> p.getInt(STAGE, app.hisn.core.GlassEvent.UNSEEN)
            // a day seen before: today began as a seed
            p.contains(DAY) -> 0
            else -> app.hisn.core.GlassEvent.UNSEEN
        }
    }.getOrDefault(app.hisn.core.GlassEvent.UNSEEN)

    fun mark(context: Context, today: Long, stage: Int) {
        runCatching {
            context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).edit().putLong(DAY, today).putInt(STAGE, stage).apply()
        }
    }
}

// ───────────────────────── Fully protected, once ─────────────────────────

/** Whether the fully protected moment has played since the adult-content lines were last all on. */
internal object UnrotProtectMoment {
    private const val EVENTS = "unrot-glass-events"
    private const val SHOWN = "fullyProtectedShown"

    fun shown(context: Context): Boolean = runCatching {
        context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).getBoolean(SHOWN, false)
    }.getOrDefault(false)

    fun set(context: Context, shown: Boolean) {
        runCatching { context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).edit().putBoolean(SHOWN, shown).apply() }
    }
}

// ───────────────────────── The morning planting ─────────────────────────

private const val CEREMONY_MS = 10_000
private const val LAND_AT = .42f
private const val SEED_AT = .68f
private const val END_AT = .76f

/** 0 before [a], 1 after [b], eased between. */
private fun win(t: Float, a: Float, b: Float): Float = FastOutSlowInEasing.transform(((t - a) / (b - a)).coerceIn(0f, 1f))

/** Fades in from [a] to [b] and out from [c] to [d]. */
private fun span(t: Float, a: Float, b: Float, c: Float, d: Float): Float = (win(t, a, b) - win(t, c, d)).coerceIn(0f, 1f)

private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

/**
 * The first open of a new day (design/unrot-premium-2026-11-29, 02): the glass lifts, yesterday's
 * tree rises and lands on the hill ("Tree 21 is planted"), or after a dry day the dry tree goes and
 * the willow comes; then today's seed drops in and the glass closes. About ten seconds; a tap
 * anywhere goes to the end. A haptic on the landing and on the seed. With Reduce Motion nothing
 * travels: the same words cross-fade.
 */
@Composable
internal fun UnrotMorningCeremony(forest: TreeRuns.Forest, onDone: () -> Unit) {
    val yesterday = forest.yesterday() ?: run { LaunchedEffect(Unit) { onDone() }; return }
    val context = LocalContext.current
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val scope = rememberCoroutineScope()
    val t = remember { Animatable(0f) }
    // Before it plays: "Last night's tree is waiting." under a lamp, until the person holds Lift
    // (the 2 Dec morning ritual, as the iPhone app does it). Tapping elsewhere does nothing yet.
    var waiting by remember { mutableStateOf(!skipMorningWait) }
    LaunchedEffect(waiting) { if (!waiting) t.animateTo(1f, tween(CEREMONY_MS, easing = LinearEasing)) }
    LaunchedEffect(Unit) {
        var landed = false; var seeded = false
        snapshotFlow { t.value }.collect { v ->
            if (v >= 1f) return@collect
            if (!landed && v >= LAND_AT) { landed = true; if (yesterday.dry) haptics.confirm() else haptics.celebrate() }
            if (!seeded && v >= SEED_AT) { seeded = true; haptics.confirm() }
        }
    }
    fun skip() { scope.launch { t.stop(); t.snapTo(1f) } }

    val locale = appLocale()
    val stage = remember { UnrotTrees.stage(context) }
    val kindName = stringResource(treeKindName(forest.todayKind))
    val msg1 = if (yesterday.dry) stringResource(R.string.up3_cer_dry) else stringResource(R.string.up3_cer_planted, forest.planted)
    val kicker = if (!yesterday.dry && yesterday.great) stringResource(R.string.tr_great_kicker) else null
    val msg2 = stringResource(R.string.tr_title_seed)
    val line = if (stage <= 0) kindName + " · " + stringResource(treeNextName(0), treeHourWords(context, TreeRuns.stageHour(1))).lowerFirstInSentence(locale)
        else treePlaqueWords(stage, forest.todayKind, forest.todayDry)
    val quiet = when {
        yesterday.dry && forest.planted > 0 -> pluralStringResource(R.plurals.tr_willow_kept, forest.planted, forest.planted)
        yesterday.dry -> null
        else -> pluralStringResource(R.plurals.tr_chip_trees, forest.planted, forest.planted) + " · " +
            pluralStringResource(R.plurals.tr_chip_row, forest.inARow, forest.inARow)
    }
    val goneArt = if (yesterday.dry) R.drawable.unrot_tree_dry else treeKindArt(yesterday.kind)
    val hill = ImageBitmap.imageResource(R.drawable.unrot_wood_hill)
    val treeBitmap = ImageBitmap.imageResource(goneArt)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDone,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val tap = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Box(
            Modifier.fillMaxSize().background(Color(0xFF060607))
                .drawBehind {
                    val c = Offset(size.width / 2f, size.height * .5f)
                    drawCircle(Brush.radialGradient(listOf(PGold.copy(alpha = .16f), Color.Transparent), center = c, radius = size.width * .8f), size.width * .8f, c)
                }
                .clickable(interactionSource = tap, indication = null) { if (!waiting && t.value < 1f) skip() }
        ) {
            // The lamp over the glass while it waits.
            val lampA by androidx.compose.animation.core.animateFloatAsState(if (waiting) 1f else 0f, tween(700), label = "lamp")
            if (lampA > 0f) Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                val beam = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * .36f, 0f); lineTo(w * .64f, 0f); lineTo(w * .98f, h * .62f); lineTo(w * .02f, h * .62f); close()
                }
                drawPath(beam, Brush.verticalGradient(listOf(PGoldHi.copy(alpha = .13f * lampA), Color.Transparent), endY = h * .62f))
            }
            BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
                val w = maxWidth; val h = maxHeight
                val hillW = w - 28.dp
                val hillH = minOf(hillW * .5f, h * .22f)
                val hillTop = 18.dp
                val jar = minOf(w * .74f, h * .40f)
                val titleTop = hillTop + hillH + 12.dp
                val jarTop = titleTop + 62.dp
                val jarLeft = (w - jar) / 2
                val side = jar * .44f
                // today's tree at its stage, each kind its own (seed, sprout, sapling, young), on the grown trees' disc
                val seedSide = jar * treeStageSize(stage, forest.todayDry)
                val v = t.value
                // where the rising tree lands on the hill, and how small it is there
                val landSide = hillH * .42f
                val landCx = 14.dp + hillW * .58f
                val landBottom = hillTop + hillH * .66f

                // The hill, where last night's tree lands.
                val hillA = if (reduce) span(v, .26f, .34f, .56f, .64f) else span(v, .22f, .30f, .55f, .63f)
                Box(
                    Modifier.offset(x = 14.dp, y = hillTop).requiredSize(hillW, hillH)
                        .graphicsLayer { alpha = hillA; translationY = if (reduce) 0f else (1f - win(v, .22f, .30f)) * -10.dp.toPx() }
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    Image(bitmap = hill, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    val land = win(v, .34f, LAND_AT)
                    Image(bitmap = treeBitmap, contentDescription = null,
                        modifier = Modifier.offset(x = hillW * .58f - landSide / 2, y = hillH * .66f - landSide * .9f).requiredSize(landSide)
                            .graphicsLayer {
                                alpha = land
                                if (!reduce) { translationY = (1f - land) * -30.dp.toPx(); val s = .6f + .4f * land; scaleX = s; scaleY = s }
                            })
                }

                // While it waits: the morning words where the hill will come.
                val waitA by androidx.compose.animation.core.animateFloatAsState(if (waiting) 1f else 0f, tween(500), label = "wait")
                if (waitA > 0f) Column(Modifier.fillMaxWidth().offset(y = hillTop + 22.dp).padding(horizontal = 24.dp).graphicsLayer { alpha = waitA },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.bp_morning_eyebrow).uppercase(locale),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.4.sp, fontSize = 12.sp), color = Color(0xFFA9A399))
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(stringResource(R.string.bp_morning_a)); append("\n")
                            pushStyle(androidx.compose.ui.text.SpanStyle(color = PGoldHi)); append(stringResource(R.string.bp_morning_b)); pop()
                        },
                        style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 31.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal),
                        color = Color(0xFFF5F1E9), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp).semantics { heading() }
                    )
                }

                // The words between the hill and the glass.
                Column(Modifier.fillMaxWidth().offset(y = titleTop).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.TopCenter) {
                        val a1 = span(v, .28f, .34f, .56f, .62f)
                        Column(Modifier.graphicsLayer { alpha = a1 }, horizontalAlignment = Alignment.CenterHorizontally) {
                            if (kicker != null) Text(kicker, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = PGold, textAlign = TextAlign.Center)
                            Text(msg1, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = if (yesterday.dry) 21.sp else 28.sp, lineHeight = if (yesterday.dry) 27.sp else 34.sp),
                                color = Color(0xFFF5F1E9), textAlign = TextAlign.Center)
                        }
                        Text(msg2, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 28.sp, lineHeight = 34.sp),
                            color = Color(0xFFF5F1E9), textAlign = TextAlign.Center,
                            modifier = Modifier.graphicsLayer { alpha = win(v, SEED_AT, END_AT) }.semantics { heading() })
                    }
                }

                // The glass in two pieces, as the first planting draws it: the base with its soil, and the
                // dome that lifts while the trees change places and closes over today's seed.
                val rise = if (reduce) 0f else win(v, .10f, .40f)
                val goneA = (if (reduce) 1f - win(v, .30f, .40f) else 1f - win(v, .33f, .40f)).coerceIn(0f, 1f)
                Box(Modifier.offset(x = jarLeft, y = jarTop).requiredSize(jar)) {
                    Image(painterResource(R.drawable.unrot_glass_base), contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().jarFade()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(Brush.verticalGradient(0f to Color.Transparent, .53f to Color.Transparent, .62f to Color.Black, 1f to Color.Black), blendMode = BlendMode.DstIn)
                            })
                    // last night's tree, still under the glass until it rises
                    if (rise <= 0f) Image(bitmap = treeBitmap, contentDescription = null,
                        modifier = Modifier.offset(x = (jar - side) / 2, y = jar * .715f - side * .93f).requiredSize(side).graphicsLayer { alpha = goneA })
                    val seedA = win(v, .58f, SEED_AT)
                    Image(painterResource(treeStageArt(stage, forest.todayKind, forest.todayDry)), contentDescription = null,
                        modifier = Modifier.offset(x = (jar - seedSide) / 2, y = jar * .715f - seedSide * .93f).requiredSize(seedSide)
                            .graphicsLayer { alpha = seedA; if (!reduce) translationY = (1f - seedA) * -150.dp.toPx() })
                    val lid = if (reduce) 0f else win(v, .08f, .18f) - win(v, .62f, .72f)
                    Image(painterResource(R.drawable.unrot_glass_dome), contentDescription = null,
                        modifier = Modifier.fillMaxSize().graphicsLayer { translationY = -lid * size.height * .24f; alpha = 1f - .6f * lid })
                }
                // Last night's tree on its way to the hill, over everything.
                if (rise > 0f) {
                    val startCx = jarLeft + jar / 2; val startBottom = jarTop + jar * .715f + side * .07f
                    val scale = lerp(1f, landSide / side, rise)
                    val cx = lerp(startCx.value, landCx.value, rise).dp
                    val bottom = lerp(startBottom.value, landBottom.value, rise).dp
                    Image(bitmap = treeBitmap, contentDescription = null,
                        modifier = Modifier.offset(x = cx - side / 2, y = bottom - side).requiredSize(side)
                            .graphicsLayer {
                                alpha = goneA; scaleX = scale; scaleY = scale
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .93f)
                            })
                }

                // Under the glass: today's kind and when it sprouts, the forest in a few words.
                Column(Modifier.fillMaxWidth().offset(y = jarTop + jar + 4.dp).padding(horizontal = 28.dp)
                    .graphicsLayer { alpha = win(v, SEED_AT, END_AT) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(line, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = PGoldHi, textAlign = TextAlign.Center)
                    if (quiet != null) Text(quiet, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = Color(0xFFA9A399),
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }

                // Lift: hold the ring and the glass rises. With Reduce Motion a tap is enough.
                if (waitA > 0f) Box(Modifier.fillMaxWidth().offset(y = jarTop + jar + 18.dp).graphicsLayer { alpha = waitA },
                    contentAlignment = Alignment.Center) {
                    MorningLiftRing(reduce) { haptics.confirm(); waiting = false }
                }

                // Start today: the one gold button, there once the seed is in.
                val buttonA = win(v, .74f, .84f)
                UnrotGoldButton(stringResource(R.string.tr_willow_start),
                    Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 20.dp).width(320.dp)
                        .graphicsLayer { alpha = buttonA }) { if (t.value < 1f) skip() else onDone() }
            }
        }
    }
}

/** Shots and tests may skip the morning's wait (UnlureMockShots). */
internal var skipMorningWait = false

/** The Lift ring: a gold ring that fills while held (about a second), then lifts the glass. */
@Composable
private fun MorningLiftRing(reduce: Boolean, onLift: () -> Unit) {
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.bp_morning_lift)
    Box(
        Modifier.size(84.dp).clip(CircleShape)
            .background(Brush.radialGradient(listOf(PGold.copy(alpha = .16f), Color(0x22000000))))
            .semantics { role = androidx.compose.ui.semantics.Role.Button; contentDescription = label
                onClick(label) { onLift(); true } }
            .pointerInput(reduce) {
                detectTapGestures(
                    onTap = { if (reduce) onLift() },
                    onPress = {
                        if (reduce) return@detectTapGestures
                        val run = scope.launch { fill.animateTo(1f, tween(((1f - fill.value) * 900).toInt().coerceAtLeast(1), easing = LinearEasing)); onLift() }
                        val released = tryAwaitRelease()
                        if (fill.value < 1f) { run.cancel(); scope.launch { fill.animateTo(0f, tween(250)) } }
                        if (!released) run.cancel()
                    }
                )
            }
            .drawBehind {
                val w = 2.dp.toPx(); val at = Offset(w / 2, w / 2); val sz = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
                drawArc(PGold.copy(alpha = .55f), 0f, 360f, false, at, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
                if (fill.value > 0f) drawArc(PGoldHi, -90f, 360f * fill.value, false, at, sz,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(w * 2f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            },
        contentAlignment = Alignment.Center
    ) { Text(label, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, fontWeight = FontWeight.Normal), color = Color(0xFFF5F1E9)) }
}

// ───────────────────────── The widget's glass ─────────────────────────

/**
 * The home-screen widget's glass, drawn as Today draws it: the empty jar, today's tree at its stage,
 * the dome over it, and the state on top (the crack, the gold seal, moonlight in quiet hours).
 * Only the tree: nothing about what was closed.
 */
internal fun unrotWidgetJar(context: Context, day: Int): android.graphics.Bitmap? = runCatching {
    val look = app.hisn.android.GlassMoments.now(context).look
    val forest = UnrotTrees.read(context, day)
    val stage = UnrotTrees.stage(context)
    val broken = look == app.hisn.core.GlassState.Look.BROKEN
    val crack = when (look) {
        app.hisn.core.GlassState.Look.CRACKED -> CRACK_WHITE
        app.hisn.core.GlassState.Look.GOLD -> CRACK_GOLD
        else -> CRACK_NONE
    }
    val night = look != app.hisn.core.GlassState.Look.CRACKED && !broken && runCatching {
        val schedule = app.hisn.android.PolicyStore.get(context).snapshot().schedule
        val now = java.time.LocalDateTime.now()
        schedule.enabled && schedule.activeAt(now.hour * 60 + now.minute, now.dayOfWeek)
    }.getOrDefault(false)
    val size = 360
    val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val moon = if (night) android.graphics.ColorMatrixColorFilter(NightJarMatrix.values) else null
    fun draw(res: Int, left: Int, top: Int, side: Int, alpha: Int = 255, mode: android.graphics.PorterDuff.Mode? = null) {
        val d = androidx.core.content.ContextCompat.getDrawable(context, res)?.mutate() ?: return
        d.setBounds(left, top, left + side, top + side)
        d.alpha = alpha
        if (moon != null) d.colorFilter = moon
        if (mode == null) d.draw(canvas) else {
            val paint = android.graphics.Paint().apply { xfermode = android.graphics.PorterDuffXfermode(mode) }
            val layer = canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), paint)
            d.draw(canvas)
            canvas.restoreToCount(layer)
        }
    }
    draw(R.drawable.unrot_glass_empty, 0, 0, size)
    val dry = forest.todayDry || broken
    val side = (size * treeStageSize(stage, dry)).toInt()
    draw(treeStageArt(stage, forest.todayKind, dry), (size - side) / 2, (size * .715f - side * .93f).toInt(), side)
    draw(R.drawable.unrot_glass_dome, 0, 0, size, alpha = 107, mode = android.graphics.PorterDuff.Mode.SCREEN)
    if (crack != CRACK_NONE) {
        val path = android.graphics.Path()
        CrackPoints.forEach { line -> line.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x / 100f * size, y / 100f * size) else path.lineTo(x / 100f * size, y / 100f * size) } }
        fun stroke(color: Int, width: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
            this.color = color; strokeWidth = width
        }
        if (crack == CRACK_GOLD) {
            canvas.drawPath(path, stroke(0x38F1CF86, size * .018f))
            canvas.drawPath(path, stroke(0x73F1CF86, size * .009f))
            canvas.drawPath(path, stroke(0xFFFFEFC6.toInt(), size * .0045f))
        } else canvas.drawPath(path, stroke(0xC8F4F4F4.toInt(), size * .0045f))
    }
    if (night) {
        val m = (size * .09f).toInt()
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.unrot_3d_moon)?.mutate()?.let {
            it.setBounds(size - m - (size * .08f).toInt(), (size * .07f).toInt(), size - (size * .08f).toInt(), (size * .07f).toInt() + m)
            it.alpha = 215; it.draw(canvas)
        }
    }
    bitmap
}.getOrNull()

/**
 * The full tree at 6 pm, or a great tree (BEST-OF-BOTH 13): the old Shield-era stage celebration,
 * full screen and once. The tree's painting in turning rays, gold leaves falling, the stage by name
 * and one button back to the tree. With Reduce Motion the rays and leaves stay still.
 */
@Composable
internal fun UnrotFullTreeReached(kind: String, great: Boolean, inARow: Int, plantedAt: String, onDismiss: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "reached")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "turn")
    val fall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "fall")
    val pop = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) pop.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    val gold = Color(0xFFE7C684); val goldHi = Color(0xFFF8E8C0); val goldLo = Color(0xFFA57F3E)
    val name = treePlaqueWords(TreeRuns.LAST_STAGE, kind, false).lowerInSentence(appLocale())
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF060607)).drawBehind {
            val c = Offset(size.width / 2f, size.height * .32f)
            // rays that turn slowly behind the tree, fading before they reach the edges
            rotate(if (reduce) 0f else turn, c) {
                for (i in 0 until 20) rotate(i * 18f, c) {
                    val p = Path().apply { moveTo(c.x, c.y); lineTo(c.x - 22.dp.toPx(), c.y - size.height * .55f); lineTo(c.x + 22.dp.toPx(), c.y - size.height * .55f); close() }
                    drawPath(p, Brush.radialGradient(listOf(goldHi.copy(alpha = .11f), Color.Transparent), center = c, radius = size.height * .5f))
                }
            }
            drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .30f), Color.Transparent), center = c, radius = size.width * .7f), size.width * .7f, c)
            // gold leaves
            if (!reduce) for (i in 0 until 16) {
                val k = ((fall + i * .0625f * 3.7f) % 1f)
                val x = size.width * (.06f + ((i * 37) % 88) / 100f) + 40.dp.toPx() * k
                val y = size.height * k
                rotate(i * 47f + 420f * k, Offset(x, y)) {
                    drawOval(Brush.linearGradient(listOf(goldHi, goldLo)), topLeft = Offset(x - 5.dp.toPx(), y - 7.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(10.dp.toPx(), 14.dp.toPx()), alpha = (if (k < .1f) k * 9f else 1f - k).coerceIn(0f, .9f))
                }
            }
        }) {
            Column(
                Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Image(
                    painterResource(if (great) R.drawable.unrot_tree_gold else treeKindArt(kind)), contentDescription = null,
                    modifier = Modifier.size(280.dp).graphicsLayer {
                        val p = pop.value; scaleX = .6f + .4f * p; scaleY = scaleX; alpha = p
                        compositingStrategy = CompositingStrategy.Offscreen
                    }.drawWithContent {
                        drawContent()
                        // the painting melts into the rays on every side; no square shows
                        drawRect(
                            Brush.radialGradient(0f to Color.Black, .62f to Color.Black, .84f to Color.Black.copy(alpha = .4f), 1f to Color.Transparent,
                                center = Offset(size.width * .5f, size.height * .52f), radius = size.minDimension * .5f),
                            blendMode = BlendMode.DstIn
                        )
                    }
                )
                Text(stringResource(if (great) R.string.tr_great_kicker else R.string.bo_full_kicker),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = gold)
                Text(
                    if (great) stringResource(R.string.bo_great_title) else stringResource(R.string.ut_grew, stringResource(R.string.tr_stage_full)),
                    style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 32.sp, lineHeight = 38.sp), color = Color(0xFFF5F1E9),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp).semantics { heading() }
                )
                Text(
                    if (great) stringResource(R.string.bo_great_body, inARow) else stringResource(R.string.bo_full_body, name, plantedAt),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp), color = Color(0xFFA9A399),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 26.dp)
                )
                UnrotGoldButton(stringResource(R.string.bo_see_tree), Modifier.width(260.dp), onClick = onDismiss)
            }
        }
    }
}
