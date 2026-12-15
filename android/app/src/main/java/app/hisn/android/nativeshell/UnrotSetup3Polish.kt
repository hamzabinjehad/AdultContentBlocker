package app.hisn.android.nativeshell

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.launch

/*
 * Setup, third pass, second round (3 Dec): the pages that were still in the old look. The glass over
 * the feed with the clear painted dome, and the first weeks told in trees.
 */

// ───────────────────────────── Put the glass over it ─────────────────────────────

private val GlassFeed = listOf(
    Color(0xFF2F6E7C) to Color(0xFF0D2329), Color(0xFF7A3566) to Color(0xFF240E1F), Color(0xFF8A6128) to Color(0xFF261A0A)
)

/**
 * The whole idea in one move. A feed runs in a small phone; the clear dome hangs above it. Pull it
 * down, or tap, and it lands over the phone: the feed stops and the real "Feed closed" card comes up.
 * The button under the page is live from the first moment; nothing here has to be done to go on.
 */
@Composable
internal fun ColumnScope.S3Glass() {
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var covered by rememberSaveable { mutableStateOf(false) }
    val down = remember { Animatable(if (covered) 1f else 0f) }
    val closed by animateFloatAsState(if (covered) 1f else 0f, tween(650, delayMillis = if (reduce) 0 else 650), label = "closed")
    val run = rememberInfiniteTransition(label = "feed")
    // A cut to the next video every 1.7 s, as the prototype's feed does.
    val clock by run.animateFloat(0f, S3FeedCount.toFloat(), infiniteRepeatable(tween(1700 * S3FeedCount, easing = LinearEasing)), label = "feed clock")
    val glint by run.animateFloat(0f, 1f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "glint")
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val words = s3FeedWords()
    // The landing: a small squash (1.025 wide, 0.97 tall), a rebound, then still.
    val squash = remember { Animatable(if (covered) 1f else 0f) }
    var frozen by remember { mutableFloatStateOf(.4f) }
    var travelPx by remember { mutableFloatStateOf(1f) }
    fun land() {
        if (covered) return
        covered = true; frozen = clock; haptics.confirm()
        scope.launch {
            if (reduce) { down.snapTo(1f); squash.snapTo(1f) }
            else { down.animateTo(1f, spring(dampingRatio = .62f, stiffness = 170f)); squash.snapTo(0f); squash.animateTo(1f, tween(600, easing = LinearOutSlowInEasing)) }
        }
    }
    val pull = stringResource(R.string.gl_pull)
    Spacer(Modifier.height(12.dp))
    Crossfade(covered, animationSpec = tween(450), label = "glass title", modifier = Modifier.heightIn(min = 76.dp)) { done ->
        if (done) S3Title(stringResource(R.string.gl_done_title), stringResource(R.string.s3_glass_done_em))
        else S3Title(stringResource(R.string.gl_title), stringResource(R.string.s3_glass_em))
    }
    // Fewer words: the dome and the phone say it; one line only once the glass is down.
    Crossfade(covered, animationSpec = tween(450), label = "glass sub", modifier = Modifier.padding(top = 6.dp)) { done ->
        if (done) S3Sub(stringResource(R.string.gl_done_body)) else Spacer(Modifier.fillMaxWidth())
    }
    BoxWithConstraints(
        Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp)
            .draggable(
                rememberDraggableState { dy -> if (!covered) scope.launch { down.snapTo((down.value + dy / travelPx).coerceIn(0f, 1f)) } },
                Orientation.Vertical, enabled = !covered,
                onDragStopped = { if (down.value > .3f) land() else down.animateTo(0f, spring(dampingRatio = .7f)) }
            )
            .semantics { if (!covered) contentDescription = pull }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !covered, role = Role.Button, onClickLabel = pull) { land() }
    ) {
        // One object in the middle of the page: the dome and the phone as large as the height allows.
        val domeH = minOf(maxHeight * .97f, 600.dp)
        val domeW = domeH * (470f / 889f)
        // The lifted dome, "Pull down" and the phone read as one object: a little air between them, no overlap.
        val phoneH = domeH * .55f
        val phoneW = phoneH * .5f
        val rest = (maxHeight - domeH) * .5f          // air under the landed dome
        travelPx = with(density) { (maxHeight - domeH - rest).toPx() }.coerceAtLeast(1f)
        // the lamp under the glass, lit when it lands
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = rest - 10.dp).size(domeW * 1.5f, domeH * .16f).drawBehind {
            drawOval(Brush.radialGradient(listOf(Color(0xFFFFE2A0).copy(alpha = .50f * closed), Color(0xFFE7C684).copy(alpha = .12f * closed), Color.Transparent), center, size.width / 2f), Offset.Zero, size)
        })
        // the phone, with a feed that never stops until the glass is over it
        val shape = RoundedCornerShape(phoneW * .15f)
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = rest + domeH * .052f).size(phoneW, phoneH).clip(shape).background(Color.Black).clearAndSetSemantics {}) {
            // Under the glass the feed stops: its colour drains, it dims, and a gold sheen lies over it.
            val still by animateFloatAsState(if (covered) 1f else 0f, tween(if (reduce) 0 else 500, delayMillis = if (reduce) 0 else 800), label = "still")
            Canvas(Modifier.fillMaxSize().s3Desaturate { .7f * still }) {
                s3Feed(if (covered) frozen else clock, measurer, words)
                drawRect(Color(0xFF0B0906).copy(alpha = .62f * down.value.coerceIn(0f, 1f) * (1f - still) + .4f * still))
                if (still > 0f) {
                    drawRect(Color(0xFF141008).copy(alpha = .25f * still))
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x59FFF6DC), Color.Transparent),
                        start = Offset(size.width * .25f, 0f), end = Offset(size.width * .75f, size.height * .45f)), alpha = still)
                }
            }
            Column(
                Modifier.fillMaxSize().graphicsLayer { translationY = size.height * (1f - closed); alpha = closed }.background(Color(0xFF0E0D0B)),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Image(painterResource(R.drawable.unlure_obj_pause), contentDescription = null, modifier = Modifier.size(phoneW * .46f))
                Text(stringResource(R.string.s3_glass_closed), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 15.sp, fontWeight = FontWeight.Normal), color = S3Ink,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.s3_glass_stays), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp), color = S3Ink2, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, start = 10.dp, end = 10.dp))
            }
            // a dark metal bezel, lit at the top, as the prototype's phone
            Box(Modifier.fillMaxSize().border(phoneW * .035f, Brush.verticalGradient(listOf(Color(0xFF4A4A50), Color(0xFF1C1C1F), Color(0xFF2C2C30))), shape)
                .border(1.2.dp, Color.White.copy(alpha = .16f), shape).border(1.5.dp, S3Gold.copy(alpha = .5f * closed), shape))
        }
        // the dome: small and lifted, then full size over the phone
        Image(painterResource(R.drawable.unlure_jar3_dome), contentDescription = null,
            modifier = Modifier.align(Alignment.TopCenter).size(domeW, domeH).graphicsLayer {
                val p = down.value
                transformOrigin = TransformOrigin(.5f, 0f)
                val s = .30f + .70f * p.coerceAtMost(1f)
                // lifted, it sways a little: the one thing on the page that asks to be moved
                val sway = if (p < .02f && !reduce) kotlin.math.sin(clock / 3f * 2f * Math.PI.toFloat() * 2f) * 5.dp.toPx() else 0f
                // after landing: 1.025 / 0.97 with a 5 dp dip, then 0.99 / 1.015 with a 3 dp lift, then still
                val q = squash.value
                val (sx, sy, dy) = when {
                    q <= 0f || q >= 1f -> Triple(1f, 1f, 0f)
                    q < .35f -> (q / .35f).let { Triple(1f + .025f * it, 1f - .03f * it, 5f * it) }
                    q < .65f -> ((q - .35f) / .3f).let { Triple(1.025f - .035f * it, .97f + .045f * it, 5f - 8f * it) }
                    else -> ((q - .65f) / .35f).let { Triple(.99f + .01f * it, 1.015f - .015f * it, -3f + 3f * it) }
                }
                scaleX = s * sx; scaleY = s * sy
                // the squash keeps the rim on the table: the top moves, not the bottom
                translationY = travelPx * p + sway + size.height * s * (1f - sy) + dy.dp.toPx()
            }.drawWithContent { if (reduce) drawContent() else s3DomeGlint(glint) })
        // "Pull down", between the lifted dome and the phone, as in the prototype. Gone as soon as the dome moves.
        if (!covered) Text(pull.uppercase(appLocale()), style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold), color = S3Gold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = domeH * .30f + 8.dp).clearAndSetSemantics {}.graphicsLayer {
                val bob = kotlin.math.sin(clock / 3f * 2f * Math.PI.toFloat() * 3f) * .5f + .5f
                translationY = 6.dp.toPx() * bob; alpha = (1f - down.value * 4f).coerceIn(0f, 1f) * (.6f + .4f * (1f - bob))
            })
    }
}

// ───────────────────────────── The first weeks, honestly ─────────────────────────────

/**
 * Four stops, each with the tree it usually brings: a dry one in week one, a young one, a full one,
 * and the first great tree with the real date it can stand on. Short lines: the trees say the rest.
 */
@Composable
internal fun ColumnScope.S3Expect() {
    val rows = listOf(
        listOf(R.string.obg_expect_1, R.string.s3_expect_1t, R.string.s3_expect_1b, R.drawable.unrot_tree_dry, 58),
        listOf(R.string.obg_expect_2, R.string.s3_expect_2t, R.string.s3_expect_2b, R.drawable.unrot_tree_olive, 66),
        listOf(R.string.obg_expect_3, R.string.s3_expect_3t, 0, R.drawable.unrot_tree_oak, 74),
        listOf(0, R.string.s3_expect_4t, 0, R.drawable.unrot_tree_gold, 88)
    )
    val day30 = stringResource(R.string.s3_expect_day30, s3DayShort(System.currentTimeMillis() + 29L * 86_400_000L))
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.obg_expect_title), stringResource(R.string.obg_expect_title_mark))
    S3Sub(stringResource(R.string.obg_expect_body), Modifier.padding(top = 6.dp))
    S3AirAbove()
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).drawBehind {
        // one thread through the weeks, thin at the start and gold at the end
        val x = 7.dp.toPx()
        drawLine(Brush.verticalGradient(listOf(S3Gold.copy(alpha = .12f), S3Gold.copy(alpha = .55f))), Offset(x, 44.dp.toPx()), Offset(x, size.height - 50.dp.toPx()), 2.dp.toPx())
    }) {
        rows.forEachIndexed { i, (whenRes, title, body, art, artSize) ->
            val last = i == rows.lastIndex
            Row(Modifier.fillMaxWidth().riseIn(i).heightIn(min = if (last) 104.dp else 88.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(if (last) S3Gold2 else S3Pit).border(2.dp, S3Gold.copy(alpha = if (last) 1f else .35f + .2f * i), CircleShape))
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (last) Text(day30, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF241A06),
                        modifier = Modifier.clip(CircleShape).background(S3Gold).padding(horizontal = 10.dp, vertical = 3.dp))
                    else S3Label(stringResource(whenRes))
                    Text(stringResource(title), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = if (last) 22.sp else 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Normal),
                        color = if (last) S3Gold2 else S3Ink, modifier = Modifier.padding(top = if (last) 5.dp else 0.dp))
                    // Week 4 and day 30 say it in the title alone.
                    if (body != 0) Text(stringResource(body), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp), color = S3Ink2)
                }
                Box(Modifier.width(92.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(art), contentDescription = null, modifier = Modifier.size(artSize.dp).drawBehind {
                        if (last) drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .30f), Color.Transparent), center, size.width * .75f), size.width * .75f)
                    })
                }
            }
        }
    }
    S3AirBelow()
}

// ───────────────────────────── What it does to you ─────────────────────────────

private class CostFrame(val art: Int?, val label: Int, val head: String, val em: Int, val cause: Int, val source: Int, val mine: Boolean)

/**
 * One effect at a time instead of a wall of four cards: a brass object, one sentence, one line of
 * what the study found, and its source. The ones the person's own answers named come first and
 * carry "yours". The adult card is there only for someone who asked for adult content to be closed.
 */
@Composable
internal fun ColumnScope.S3Cost(at: Int, adult: Boolean, goals: Set<String>, whens: Set<String>, feel: Set<String>, feelOwn: String, sleepSet: Boolean, onNext: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val words = S3Feel.map { it.first }.filter { it in feel && it != "fine" }.map { stringResource(UnrotAnswers.feelWord(it)) } + listOfNotNull(feelOwn.takeIf { it.isNotBlank() })
    val moodArt = S3Feel.firstOrNull { it.first in feel && it.first != "fine" }?.second ?: R.drawable.unlure_obj_broken
    val all = listOfNotNull(
        if (adult) CostFrame(null, R.string.s3_cost_adult, stringResource(R.string.s3_cost_adult_h), R.string.s3_cost_adult_em, R.string.s3_cost_adult_b, R.string.s3_cost_adult_s, "adult" in goals) else null,
        CostFrame(R.drawable.unlure_obj_target, R.string.s3_cost_focus, stringResource(R.string.s3_cost_focus_h), R.string.s3_cost_focus_em, R.string.s3_cost_focus_b, R.string.s3_cost_focus_s,
            "between" in whens || "bored" in whens || "less" in goals),
        CostFrame(R.drawable.unlure_obj_bed, R.string.s3_cost_sleep, stringResource(R.string.s3_cost_sleep_h), R.string.s3_cost_sleep_em, R.string.s3_cost_sleep_b, R.string.s3_cost_sleep_s,
            "night" in whens || sleepSet || "sleep" in goals || "evenings" in goals),
        CostFrame(moodArt, R.string.s3_cost_mood, if (words.isEmpty()) stringResource(R.string.s3_cost_mood_h) else stringResource(R.string.s3_cost_mood_h_own, words.take(2).joinToString(stringResource(R.string.answers_and))),
            R.string.s3_cost_mood_em, R.string.s3_cost_mood_b, R.string.s3_cost_mood_s, words.isNotEmpty())
    )
    val frames = all.filter { it.mine } + all.filterNot { it.mine }
    val k = at.coerceIn(0, frames.lastIndex)
    LaunchedEffect(k) { if (k > 0) haptics.tick() }
    val next = stringResource(R.string.unrot_setup_next)
    Spacer(Modifier.height(14.dp))
    S3Label(stringResource(R.string.s3_cost_eye), Modifier.fillMaxWidth().wrapContentWidth(), color = S3Ember)
    androidx.compose.animation.AnimatedContent(
        k, modifier = Modifier.weight(1f).fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = k < frames.lastIndex, onClickLabel = next) { onNext() },
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            androidx.compose.animation.ContentTransform(
                androidx.compose.animation.slideInHorizontally(tween(420)) { dir * it / 7 } + androidx.compose.animation.fadeIn(tween(360)),
                androidx.compose.animation.slideOutHorizontally(tween(260)) { -dir * it / 9 } + androidx.compose.animation.fadeOut(tween(160)))
        }, label = "cost"
    ) { n ->
        val f = frames[n]
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(.2f))
            Box(Modifier.size(168.dp).drawBehind {
                drawCircle(Brush.radialGradient(listOf(S3Ember.copy(alpha = .16f), S3Gold.copy(alpha = .06f), Color.Transparent), center, size.width * .62f), size.width * .62f)
            }, contentAlignment = Alignment.Center) {
                if (f.art != null) Image(painterResource(f.art), contentDescription = null, modifier = Modifier.size(140.dp)) else S3AdultEye(140.dp)
            }
            Row(Modifier.padding(top = 14.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                S3Label(stringResource(f.label), color = S3Ink3)
                if (f.mine) S3Label(stringResource(R.string.s3_cost_yours), color = S3Ember)
            }
            S3Title(f.head, stringResource(f.em), Modifier.padding(top = 8.dp).widthIn(max = 320.dp), center = true)
            S3Sub(stringResource(f.cause), Modifier.padding(top = 12.dp).widthIn(max = 300.dp), center = true)
            Spacer(Modifier.weight(.8f))
            Text(stringResource(f.source), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = S3Ink2, textAlign = TextAlign.Center)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
        frames.indices.forEach { i ->
            val w by animateDpAsState(if (i == k) 18.dp else 6.dp, label = "cost dot")
            Box(Modifier.size(width = w, height = 6.dp).clip(CircleShape).background(if (i <= k) S3Ember else Color(0x2EFFFFFF)))
        }
    }
}
