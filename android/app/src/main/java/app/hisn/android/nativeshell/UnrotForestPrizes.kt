package app.hisn.android.nativeshell

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import kotlinx.coroutines.launch
import app.hisn.android.R
import app.hisn.core.ForestPrizes
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PzGold = Color(0xFFE7C684)
private val PzGoldHi = Color(0xFFF1D79C)
private val PzInk = Color(0xFFF8EEDC)
private val PzSoft = Color(0xFFEDE2CC)
private val PzDim = Color(0xFF8D877D)

/** Where a prize stands, in words: "Earned 26 Nov", "6 days to go" or "Not yet". */
@Composable
internal fun prizeStatus(p: ForestPrizes.Prize): String {
    val locale = appLocale()
    return when {
        p.earned -> stringResource(R.string.fr4_earned_on, LocalDate.ofEpochDay(p.earnedDay).format(DateTimeFormatter.ofPattern(datePattern("d MMM"), locale)))
        p.toGo > 0 -> pluralStringResource(R.plurals.fr4_to_go, p.toGo, p.toGo)
        else -> stringResource(R.string.bo_earned_not_yet).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
}

/**
 * Prizes (design/unlure-forest-ux-2026-12-13, Prizes board): the nine brass prizes, one large over
 * the grid with its name and where it stands. Earned ones shine with light behind them, the next
 * one is darker with a ring that fills with today's run, the rest are grey shapes. Only what really
 * happened is earned ([ForestPrizes]).
 */
@Composable
internal fun UnrotPrizesPage(state: HisnState, onBack: () -> Unit) {
    val context = LocalContext.current
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val forest = remember(GlassUi.version.intValue, state.personal.day) { UnrotTrees.read(context, state.personal.day) }
    val prizes = remember(forest) { ForestPrizes.of(forest) }
    val next = ForestPrizes.next(prizes)
    var sel by rememberSaveable { mutableIntStateOf(next?.kind?.ordinal ?: prizes.indexOfLast { it.earned }.coerceAtLeast(0)) }
    val cur = prizes[sel.coerceIn(0, prizes.lastIndex)]
    val air = rememberInfiniteTransition(label = "prizes")
    val turn by air.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "turn")
    val float by air.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(6400, easing = LinearEasing)), label = "float")
    val pop = remember(sel) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(sel) { if (!reduce) pop.animateTo(1f, tween(420)) }

    Box(
        Modifier.fillMaxSize().background(Color(0xFF0B0A09)).drawBehind {
            drawRect(Brush.radialGradient(0f to Color(0xFF261D0F), .34f to Color(0xFF120D07), .64f to Color(0xFF0B0A09),
                center = Offset(size.width * .5f, size.height * .24f), radius = size.height * .62f))
        }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 20.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.tab_forest), onClick = onBack)
                        .semantics { contentDescription = context.getString(R.string.tab_forest) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = PzInk) }
                Text(stringResource(R.string.fr4_prizes), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 30.sp, fontWeight = FontWeight.SemiBold),
                    color = PzInk, modifier = Modifier.weight(1f).semantics { heading() })
                Text(stringResource(R.string.fr4_count_of, ForestPrizes.earnedCount(prizes), prizes.size),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = PzGold)
            }
            // The chosen prize, large: light behind an earned one, and it floats.
            Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.BottomCenter) {
                if (cur.earned) Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height * .52f)
                    val r = size.height * .62f
                    rotate(if (reduce) 0f else turn, pivot = c) {
                        for (k in 0 until 24) {
                            val a0 = Math.toRadians(k * 15.0).toFloat(); val a1 = Math.toRadians(k * 15.0 + 5).toFloat()
                            val ray = Path().apply {
                                moveTo(c.x, c.y); lineTo(c.x + r * cos(a0), c.y + r * sin(a0)); lineTo(c.x + r * cos(a1), c.y + r * sin(a1)); close()
                            }
                            drawPath(ray, Brush.radialGradient(listOf(Color(0xFFFFDE96).copy(alpha = .16f), Color.Transparent), center = c, radius = r))
                        }
                    }
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDE96).copy(alpha = .35f), Color.Transparent), center = c, radius = size.height * .45f), size.height * .45f, c)
                }
                Box(Modifier.padding(bottom = 4.dp).size(width = 170.dp, height = 26.dp).drawBehind {
                    scaleOval { drawCircle(Brush.radialGradient(listOf(PzGold.copy(alpha = .30f), Color.Transparent), center = center, radius = size.height / 2f), size.height / 2f, center) }
                })
                Image(
                    painterResource(prizeArt(cur.kind)), contentDescription = prizeName(cur.kind),
                    colorFilter = when { cur.earned -> null; next != null && cur.kind == next.kind -> PrizeNextFilter; else -> PrizeLockedFilter },
                    modifier = Modifier.padding(bottom = 16.dp).size(180.dp).alpha(if (cur.earned || cur.kind == next?.kind) 1f else .85f)
                        .graphicsLayer {
                            val k = pop.value
                            alpha = k; scaleX = .85f + .15f * k; scaleY = .85f + .15f * k
                            if (cur.earned && !reduce) translationY = -6.dp.toPx() * (.5f + .5f * sin(float))
                        }
                )
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(prizeName(cur.kind), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                    color = PzInk, textAlign = TextAlign.Center)
                Text(prizeStatus(cur), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = when { cur.earned -> PzGold; cur.toGo > 0 -> PzGoldHi; else -> PzDim })
            }
            // The nine, three by three.
            val shape = RoundedCornerShape(26.dp)
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp).fillMaxWidth().clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xF21F1E22), Color(0xF2141416)))).border(1.dp, Color.White.copy(alpha = .07f), shape)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                prizes.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { p ->
                            val i = p.kind.ordinal
                            val on = i == sel
                            val isNext = next != null && p.kind == next.kind
                            val words = prizeName(p.kind) + ", " + prizeStatus(p)
                            val cellShape = RoundedCornerShape(20.dp)
                            Column(
                                Modifier.weight(1f).heightIn(min = 112.dp).clip(cellShape)
                                    .then(if (on) Modifier.background(PzGold.copy(alpha = .10f)).border(1.5.dp, PzGold.copy(alpha = .6f), cellShape) else Modifier)
                                    .selectable(selected = on, role = Role.Button) { haptics.tick(); sel = i }
                                    .semantics { contentDescription = words }
                                    .padding(top = 8.dp, bottom = 10.dp, start = 2.dp, end = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                                    if (isNext) {
                                        val part = grow(p.part, 400)
                                        Canvas(Modifier.fillMaxSize()) {
                                            val stroke = 2.5.dp.toPx(); val inset = stroke / 2 + 1.dp.toPx()
                                            val arc = Size(size.width - inset * 2, size.height - inset * 2)
                                            drawArc(Color.White.copy(alpha = .08f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                                            if (part > 0f) drawArc(PzGold, -90f, 360f * part, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                                        }
                                    }
                                    if (p.earned) Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp).fillMaxWidth().height(12.dp).drawBehind {
                                        scaleOval { drawCircle(Brush.radialGradient(listOf(PzGold.copy(alpha = .35f), Color.Transparent), center = center, radius = size.height / 2f), size.height / 2f, center) }
                                    })
                                    Image(painterResource(prizeArt(p.kind)), contentDescription = null,
                                        colorFilter = when { p.earned -> null; isNext -> PrizeNextFilter; else -> PrizeLockedFilter },
                                        modifier = Modifier.size(56.dp).alpha(if (p.earned || isNext) 1f else .85f))
                                }
                                Text(prizeName(p.kind), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                    color = if (p.earned) PzSoft else PzDim, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── The reveal: a new prize, once ─────────────────────────

/** Which prizes have had their reveal, on this phone (Forest tab, design/unlure-forest-ux-2026-12-13). */
internal object PrizeReveals {
    private const val PREFS = "unrot-prizes"
    private const val SHOWN = "shown"
    private const val READY = "ready"
    val version = androidx.compose.runtime.mutableIntStateOf(0)
    private fun prefs(context: android.content.Context) = context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    /**
     * The newly earned prize to reveal, or null. The first time this runs, the prizes already
     * earned count as shown: nobody who updates gets a pile of reveals at once.
     */
    fun pending(context: android.content.Context, prizes: List<ForestPrizes.Prize>): ForestPrizes.Prize? = runCatching {
        val p = prefs(context)
        if (!p.getBoolean(READY, false)) {
            p.edit().putStringSet(SHOWN, ForestPrizes.earnedNames(prizes).toSet()).putBoolean(READY, true).apply()
            return@runCatching null
        }
        ForestPrizes.toReveal(prizes, p.getStringSet(SHOWN, emptySet()).orEmpty())
    }.getOrNull()

    /** After a reveal: every prize earned so far counts as shown, so one day brings one reveal at most. */
    fun shownAll(context: android.content.Context, prizes: List<ForestPrizes.Prize>) {
        runCatching {
            val p = prefs(context)
            val set = HashSet(p.getStringSet(SHOWN, emptySet()).orEmpty()).apply { addAll(ForestPrizes.earnedNames(prizes)) }
            p.edit().putStringSet(SHOWN, set).apply()
        }
        version.intValue++
    }
}

/**
 * A prize just earned (Milestone board): its dark shape in a gold ring; holding it fills the ring
 * (letting go lets it drain), then light bursts, sparks fly and the prize shows itself, with its
 * name and the day. A double tap with a screen reader opens it at once. Shown once per prize.
 */
@Composable
internal fun PrizeRevealMoment(prize: ForestPrizes.Prize, onDone: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDone,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val reduce = LocalReduceMotion.current
        val haptics = rememberHisnHaptics()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val hold = remember { Animatable(0f) }
        var done by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        val burst = remember { Animatable(0f) }
        val pop = remember { Animatable(0f) }
        LaunchedEffect(done) {
            if (!done) return@LaunchedEffect
            haptics.celebrate()
            if (reduce) { burst.snapTo(1f); pop.snapTo(1f) }
            else {
                launch { burst.animateTo(1f, tween(1200)) }
                pop.animateTo(1f, tween(900, easing = androidx.compose.animation.core.CubicBezierEasing(.3f, 1.4f, .5f, 1f)))
            }
        }
        val air = rememberInfiniteTransition(label = "reveal")
        val turn by air.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "turn")
        val float by air.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(7200, easing = LinearEasing)), label = "float")
        val pulse by air.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "pulse")
        val name = prizeName(prize.kind)
        val holdWords = stringResource(R.string.fr4_hold)
        // While locked, the prize is a dark grey shape that lightens as the ring fills.
        val dark = remember(hold.value) {
            val b = .16f + hold.value * .3f
            androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
                .2126f * b, .7152f * b, .0722f * b, 0f, 0f,
                .2126f * b, .7152f * b, .0722f * b, 0f, 0f,
                .2126f * b, .7152f * b, .0722f * b, 0f, 0f,
                0f, 0f, 0f, 1f, 0f)))
        }
        Box(
            Modifier.fillMaxSize().background(Color(0xFF0B0A09)).drawBehind {
                drawRect(Brush.radialGradient(0f to Color(0xFF2B2111), .36f to Color(0xFF140E07), .68f to Color(0xFF0B0A09),
                    center = Offset(size.width * .5f, size.height * .34f), radius = size.height * .6f))
            }
        ) {
            Box(
                Modifier.statusBarsPadding().padding(start = 8.dp, top = 4.dp).size(48.dp).clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.fr4_close), onClick = onDone),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.fr4_close), tint = Color(0xFFB9AE9A)) }
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                    if (done) Canvas(Modifier.requiredSize(440.dp)) {
                        val c = center
                        val r = size.minDimension / 2f
                        // rays turning slowly, and a burst of warm light
                        rotate(if (reduce) 0f else turn, pivot = c) {
                            for (k in 0 until 24) {
                                val a0 = Math.toRadians(k * 15.0).toFloat(); val a1 = Math.toRadians(k * 15.0 + 5).toFloat()
                                val ray = Path().apply { moveTo(c.x, c.y); lineTo(c.x + r * cos(a0), c.y + r * sin(a0)); lineTo(c.x + r * cos(a1), c.y + r * sin(a1)); close() }
                                drawPath(ray, Brush.radialGradient(listOf(Color(0xFFFFDE96).copy(alpha = .14f * burst.value), Color.Transparent), center = c, radius = r))
                            }
                        }
                        val b = burst.value
                        val gr = r * (.3f + .7f * b) * .86f
                        drawCircle(Brush.radialGradient(0f to Color(0xFFFFE0A0).copy(alpha = .55f * (1f - .4f * b)), .5f to Color(0xFFFFC86E).copy(alpha = .18f), 1f to Color.Transparent,
                            center = c, radius = gr), gr, c)
                        // sparks flying out
                        if (!reduce && b < 1f) for (i in 0 until 12) {
                            val a = i / 12f * 2f * PI.toFloat() + .3f
                            val d = (120f + (i % 3) * 30f) * density * b
                            drawCircle(Color(0xFFFFE3A6).copy(alpha = 1f - b), ((if (i % 2 == 0) 2f else 3f) * density) * (1f - .7f * b),
                                Offset(c.x + cos(a) * d, c.y + sin(a) * d))
                        }
                    }
                    // the ring that fills while held
                    Canvas(Modifier.size(260.dp)) {
                        val stroke = 3.dp.toPx(); val inset = stroke / 2 + 4.dp.toPx()
                        val arc = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
                        drawArc(Color.White.copy(alpha = .07f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                        val part = if (done) 1f else hold.value
                        if (part > 0f) {
                            drawArc(Color(0xFFE7C684).copy(alpha = .3f), -90f, 360f * part, false, Offset(inset, inset), arc, style = Stroke(stroke * 3f, cap = StrokeCap.Round))
                            drawArc(Color(0xFFE7C684), -90f, 360f * part, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                    }
                    Box(
                        Modifier.size(220.dp).clip(CircleShape)
                            .pointerInput(done) {
                                if (done) return@pointerInput
                                detectTapGestures(onPress = {
                                    haptics.tick()
                                    val filling = scope.launch {
                                        hold.animateTo(1f, tween(((1f - hold.value) * 1100).toInt().coerceAtLeast(1), easing = LinearEasing))
                                        done = true
                                    }
                                    tryAwaitRelease()
                                    if (!done) {
                                        filling.cancel()
                                        scope.launch { hold.animateTo(0f, tween((hold.value * 320).toInt().coerceAtLeast(1))) }
                                    }
                                })
                            }
                            .semantics {
                                contentDescription = if (done) name else holdWords
                                if (!done) onClick(label = holdWords) { done = true; true }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painterResource(prizeArt(prize.kind)), contentDescription = null, colorFilter = if (done) null else dark,
                            modifier = Modifier.size(184.dp).graphicsLayer {
                                if (done) {
                                    val k = pop.value
                                    scaleX = .86f + .14f * k; scaleY = .86f + .14f * k
                                    if (!reduce) translationY = -8.dp.toPx() * (.5f + .5f * sin(float))
                                } else { scaleX = 1f - hold.value * .06f; scaleY = 1f - hold.value * .06f }
                            }
                        )
                    }
                }
                if (!done) {
                    Box(Modifier.padding(top = 26.dp).size(14.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(14.dp).graphicsLayer { alpha = if (reduce) .5f else .7f * (1f - pulse); scaleX = .8f + .7f * pulse; scaleY = .8f + .7f * pulse }
                            .border(1.5.dp, Color(0xFFE7C684), CircleShape))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFE7C684)))
                    }
                    Text(holdWords, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFEDE2CC), modifier = Modifier.padding(top = 12.dp))
                } else {
                    Column(Modifier.padding(top = 20.dp, start = 24.dp, end = 24.dp).graphicsLayer { alpha = burst.value.coerceIn(0f, 1f) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(name, style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold),
                            color = PzInk, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                        Text(prizeStatus(prize), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), color = Color(0xFFB9AE9A), textAlign = TextAlign.Center)
                    }
                }
            }
            if (done) Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 32.dp).fillMaxWidth().height(56.dp)
                    .graphicsLayer { alpha = burst.value.coerceIn(0f, 1f) }
                    .clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(PzGoldHi, Color(0xFFD9B565))))
                    .clickable(role = Role.Button) { haptics.confirm(); onDone() },
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.fr4_keep_growing), style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = Color(0xFF1A1408))
            }
        }
    }
}
