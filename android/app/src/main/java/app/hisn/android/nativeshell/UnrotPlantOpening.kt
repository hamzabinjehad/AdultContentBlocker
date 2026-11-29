package app.hisn.android.nativeshell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.launch

/*
 * The first screen a new person sees (design/unrot-premium-2026-11-26-core/first.html, after
 * Forest's "Swipe down to plant"): a glowing seed above the empty jar. They pull it down with
 * their own hand, it lands in the soil, a sprout comes up, and one line says what the whole app
 * is. Then the existing setup starts. Unrot only.
 */

private val OGold = Color(0xFFE7C684)
private val OGoldHi = Color(0xFFF8E8C0)
private val OInk = Color(0xFFF5F1E9)
private val OMut = Color(0xFFA9A399)

@Composable
internal fun UnrotPlantOpening(onDone: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var planted by rememberSaveable { mutableStateOf(false) }
    // 0 = the seed waits above the jar, 1 = it is in the soil.
    val drop = remember { Animatable(0f) }
    // The page opens with only the earth and the seed. 1 = the glass is away, out of sight above; 0 = it has come down and closed.
    val lid = remember { Animatable(if (planted) 0f else 1f) }
    var grown by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (planted) { grown = true; return@LaunchedEffect }
    }
    val lift = breath()
    val plantLabel = stringResource(R.string.op_plant)

    fun plant() {
        if (planted || lid.value < .9f) return
        planted = true; haptics.tap()
        scope.launch {
            if (reduce) { drop.snapTo(1f); lid.snapTo(0f) } else {
                drop.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
                // the glass comes back down and settles over the seed
                kotlinx.coroutines.delay(250); lid.animateTo(0f, tween(1150, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 1.45f, .5f, 1f)))
            }
            haptics.confirm(); grown = true
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF060607)).drawBehind {
        val c = Offset(size.width / 2f, size.height * .50f)
        drawCircle(Brush.radialGradient(listOf(OGold.copy(alpha = if (planted) .20f else .10f), Color.Transparent), center = c, radius = size.width * .85f), size.width * .85f, c)
    }) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(top = 40.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedContent(targetState = grown, transitionSpec = { fadeIn(tween(600, delayMillis = 150)) togetherWith fadeOut(tween(200)) }, label = "words") { done ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(if (done) R.string.op_grown_title else R.string.op_title),
                        style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight.Normal),
                        color = OInk, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                    Text(stringResource(if (done) R.string.op_grown_body else R.string.op_sub),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 23.sp), color = OMut,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                }
            }
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .semantics { onClick(plantLabel) { plant(); true } }
                    .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 6f) plant() } }
                    .pointerInput(Unit) { detectTapGestures { plant() } },
                contentAlignment = Alignment.Center
            ) {
                // The jar in two pieces: the base with bare soil, and the glass that lifts off and closes again.
                // Once it has closed over the seed, the sprout painting fades in over both.
                val sprout by androidx.compose.animation.core.animateFloatAsState(if (grown) 1f else 0f, tween(if (reduce) 0 else 1200), label = "sprout")
                Box(Modifier.requiredSize(404.dp).offset(y = 34.dp).graphicsLayer { translationY = -4.dp.toPx() * lift }) {
                    // Only the earth and its stand: everything above the soil is cut away, so no shadow of the glass shows before it arrives.
                    Image(painterResource(R.drawable.unrot_glass_base), contentDescription = null, modifier = Modifier.fillMaxSize().jarFade()
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.verticalGradient(0f to Color.Transparent, .53f to Color.Transparent, .62f to Color.Black, 1f to Color.Black), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                        })
                    // The seed: a small light waiting in the gap under the lifted glass. It falls a short way into the soil.
                    if (drop.value < 1f && lid.value > .5f) Box(
                        Modifier.align(Alignment.TopCenter).offset(y = 136.dp).size(64.dp).graphicsLayer {
                            translationY = 86.dp.toPx() * drop.value + (if (planted) 0f else 6.dp.toPx() * lift)
                            val s = 1f - .55f * drop.value; scaleX = s; scaleY = s
                            alpha = (1f - drop.value * drop.value) * ((lid.value - .5f) * 2f).coerceIn(0f, 1f)
                        }.drawBehind {
                            drawCircle(Brush.radialGradient(listOf(OGoldHi.copy(alpha = .55f), Color.Transparent)), size.minDimension * .9f)
                            drawOval(Brush.verticalGradient(listOf(OGoldHi, Color(0xFFC59A4F))), Offset(size.width * .34f, size.height * .26f),
                                androidx.compose.ui.geometry.Size(size.width * .32f, size.height * .48f))
                        }
                    )
                    Image(painterResource(R.drawable.unrot_glass_dome), contentDescription = null,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            val o = lid.value
                            // it arrives from above, appearing as it comes, and settles on the base
                            translationY = -size.height * .5f * o
                            alpha = ((1f - o) * 2.4f).coerceIn(0f, 1f) * (1f - sprout)
                        })
                    // Today's seed under the glass (setup v2): the tree a day starts as a seed, not the old sprout.
                    if (sprout > 0f) Image(painterResource(R.drawable.unrot_glass_seed), contentDescription = null,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = sprout }.jarFade())
                    // One hint only, for the one movement that is not a button: the finger pulls the seed down.
                    if (!planted && lid.value > .9f) CoachHand(CoachMove.Down, Modifier.align(Alignment.TopCenter).offset(x = 17.dp, y = 166.dp), travel = 82f)
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 58.dp), contentAlignment = Alignment.BottomCenter) {
                // Before the seed is in, the foot of the page says what is ahead, so it is never empty.
                androidx.compose.animation.AnimatedVisibility(visible = !planted, enter = fadeIn(tween(600, delayMillis = 1500)), exit = fadeOut(tween(200)),
                    modifier = Modifier.align(Alignment.Center)) {
                    Text(stringResource(R.string.op_foot), style = MaterialTheme.typography.bodyMedium, color = OMut, textAlign = TextAlign.Center)
                }
                androidx.compose.animation.AnimatedVisibility(visible = grown, enter = fadeIn(tween(700, delayMillis = 700))) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        // Today's seed grows with the clock and is planted tonight; the mark sits at the start.
                        SeedDayLine(Modifier.padding(horizontal = 8.dp).padding(bottom = 22.dp))
                        UnrotGoldButton(stringResource(R.string.op_go), Modifier.fillMaxWidth()) { haptics.nav(); onDone() }
                        Text(stringResource(R.string.op_foot), style = MaterialTheme.typography.bodySmall, color = OMut, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }
    }
}

/**
 * The day line under today's seed: 9 am, 1 pm, 6 pm and tonight on one thin track, with the now-mark
 * at the start (the seed was just planted). The stage hours come from the tree rule ([app.hisn.core.TreeRuns]).
 */
@Composable
private fun SeedDayLine(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val young = treeHourWords(context, app.hisn.core.TreeRuns.stageHour(3))
    val full = treeHourWords(context, app.hisn.core.TreeRuns.stageHour(4))
    val marks = listOf(
        .30f to treeHourWords(context, app.hisn.core.TreeRuns.stageHour(1)),
        .52f to young,
        .78f to full,
        .96f to stringResource(R.string.op_day_tonight)
    )
    val spoken = stringResource(R.string.op_day_line, young, full)
    val now = .06f
    Box(modifier.fillMaxWidth().height(36.dp)
        .semantics(mergeDescendants = true) { contentDescription = spoken }) {
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val y = 11.dp.toPx()
            val x = { f: Float -> if (rtl) size.width * (1f - f) else size.width * f }
            drawLine(Color(0xFF2A2722), Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(OGold, Offset(x(0f), y), Offset(x(now), y), 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            drawCircle(OGold.copy(alpha = .35f), 9.dp.toPx(), Offset(x(now), y))
            drawLine(OGoldHi, Offset(x(now), y - 9.dp.toPx()), Offset(x(now), y + 9.dp.toPx()), 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        androidx.compose.ui.layout.Layout(
            content = { marks.forEach { (_, label) -> Text(label, style = MaterialTheme.typography.labelSmall, color = OMut, maxLines = 1, softWrap = false) } },
            modifier = Modifier.fillMaxWidth().offset(y = 22.dp)
        ) { measurables, constraints ->
            val placed = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
            val width = constraints.maxWidth
            layout(width, placed.maxOfOrNull { it.height } ?: 0) {
                placed.forEachIndexed { i, p ->
                    val left = ((width * marks[i].first).toInt() - p.width / 2).coerceIn(0, (width - p.width).coerceAtLeast(0))
                    p.place(if (rtl) width - left - p.width else left, 0)
                }
            }
        }
    }
}
