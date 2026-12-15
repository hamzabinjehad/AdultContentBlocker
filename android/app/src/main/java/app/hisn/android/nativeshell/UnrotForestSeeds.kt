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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.GlassMoments
import app.hisn.android.R
import app.hisn.core.TreeRuns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

private val SbGold = Color(0xFFE7C684)
private val SbGoldHi = Color(0xFFF1D79C)
private val SbInk = Color(0xFFF8EEDC)
private val SbMuted = Color(0xFFB9AE9A)
private val SbDim = Color(0xFF8D877D)

/**
 * The seed box (design/unlure-forest-ux-2026-12-13, Growth board): every kind as its seed, closed
 * kinds grey with a small key until time given back opens them (the willow is never chosen: it
 * grows the day after a hard day); the kind picked here large at a stage, swaying; a strip of its
 * five stages to tap; "Watch it grow" from seed to tree; and the choice, "Your seed" or "Choose
 * seed". Choosing makes it the seed every new day starts with, and today's too while today's
 * tree is still a seed (the old seed box's "plant it today"). The old box is TreeSeedBoxBody.
 */
@Composable
internal fun UnrotSeedBoxPremium(state: HisnState, onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val wins by produceState<WinsSummary?>(null, state.personal.day) {
        value = if (Wins.disabled) null else withContext(Dispatchers.IO) { runCatching { Wins.read(context, state) }.getOrNull() }
    }
    // Until Wins is read, the total Today last saw (the same number, kept for the widget).
    val given = ((wins?.givenBackMs ?: GlassMoments.lastGiven(context)) / 60_000L).coerceAtLeast(0L)
    val seedsVersion = UnrotSeeds.version.intValue
    val forest = remember(seedsVersion, GlassUi.version.intValue, state.personal.day) { UnrotTrees.read(context, state.personal.day) }
    val mine = remember(seedsVersion) { UnrotSeeds.mine(context) }
    val nowStage = remember(forest) { UnrotTrees.stage(context) }
    val kinds = remember { TreeRuns.seedKinds().toList() + TreeRuns.WILLOW }
    var kind by rememberSaveable { mutableStateOf(forest.todayKind) }
    var stage by rememberSaveable { mutableIntStateOf(nowStage) }
    var playing by remember { mutableStateOf<Job?>(null) }
    fun show(s: Int) { playing?.cancel(); playing = null; stage = s.coerceIn(0, TreeRuns.LAST_STAGE) }
    val willow = kind == TreeRuns.WILLOW
    val need = if (willow) 0L else TreeRuns.seedMinutes(kind)
    val open = willow || TreeRuns.seedOpen(kind, given)
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val air = rememberInfiniteTransition(label = "seed-box")
    val sway by air.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(10_000, easing = LinearEasing)), label = "sway")
    val pop = remember(kind, stage) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(kind, stage) { if (!reduce) pop.animateTo(1f, tween(380)) }

    Box(
        Modifier.fillMaxSize().background(Color(0xFF0B0A09)).drawBehind {
            drawRect(Brush.radialGradient(0f to Color(0xFF231A0D), .4f to Color(0xFF120D07), .72f to Color(0xFF0B0A09),
                center = Offset(size.width * .5f, size.height * .4f), radius = size.height * .7f))
        }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 20.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.tab_forest), onClick = onBack)
                        .semantics { contentDescription = context.getString(R.string.tab_forest) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = SbInk) }
                Text(stringResource(R.string.sb_title), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                    color = SbInk, modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 1)
                Text(givenShort(given) + " " + stringResource(R.string.bp_week_given), style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = SbGold)
            }
            // Every kind as its seed.
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                kinds.forEach { k ->
                    val on = k == kind
                    val closed = k != TreeRuns.WILLOW && !TreeRuns.seedOpen(k, given)
                    val name = stringResource(treeKindName(k))
                    Box(
                        Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp))
                            .then(if (on) Modifier.background(SbGold.copy(alpha = .14f)).border(1.5.dp, SbGold, RoundedCornerShape(16.dp)) else Modifier)
                            .selectable(selected = on, role = Role.Tab) { haptics.tick(); playing?.cancel(); playing = null; kind = k }
                            .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(painterResource(treeStageArt(0, k, false)), contentDescription = null, colorFilter = if (closed) grey else null,
                            modifier = Modifier.size(40.dp).alpha(if (closed) .45f else if (on) 1f else .85f))
                        if (closed) Image(painterResource(R.drawable.unrot_3d_key), contentDescription = null,
                            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(15.dp))
                        if (k == mine) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(5.dp).clip(CircleShape).background(SbGold))
                    }
                }
            }
            // The kind large, at the stage shown.
            Box(Modifier.fillMaxWidth().height(330.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(340.dp)) {
                    val k = if (reduce) .8f else .6f + .4f * (.5f + .5f * sin(sway * 2f))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD68C).copy(alpha = .22f * k), Color.Transparent)), size.minDimension / 2f)
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(230.dp, 40.dp).drawBehind {
                    scaleOval { drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = .6f), Color.Transparent), center = center, radius = size.height / 2f), size.height / 2f, center) }
                })
                Image(
                    painterResource(treeStageArt(stage, kind, false)), contentDescription = treePlaqueWords(stage, kind, false),
                    colorFilter = if (open) null else grey,
                    modifier = Modifier.size(300.dp).alpha(if (open) 1f else .6f).graphicsLayer {
                        transformOrigin = TransformOrigin(.5f, .9f)
                        val p = pop.value
                        scaleX = .9f + .1f * p; scaleY = .9f + .1f * p
                        if (!reduce) rotationZ = sin(sway) * 1.4f
                    }
                )
            }
            Text(treePlaqueWords(stage, kind, false), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                color = SbInk, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            val whenWords = when {
                willow -> stringResource(R.string.fr4_willow_rule)
                !open -> stringResource(R.string.tr_sb_progress, givenShort(given), givenShort(need))
                stage == 0 -> stringResource(R.string.fr4_from_hour, treeHourWords(context, UnrotTrees.dayEndHour(context)))
                stage >= TreeRuns.LAST_STAGE -> stringResource(R.string.tr_next_full, treeHourWords(context, TreeRuns.stageHour(TreeRuns.LAST_STAGE)))
                else -> stringResource(R.string.fr4_from_hour, treeHourWords(context, TreeRuns.stageHour(stage)))
            }
            Text(whenWords, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = if (open) SbGold else SbMuted,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, start = 24.dp, end = 24.dp))
            // A closed kind: how far the time given back has come.
            if (!open && need > 0) {
                val part = grow((given.toFloat() / need).coerceIn(0f, 1f), 200)
                Box(Modifier.padding(top = 8.dp).size(160.dp, 4.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
                    if (part > 0f) Box(Modifier.fillMaxWidth(part).height(4.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFA57F3E), SbGoldHi))))
                }
            }
            if (forest.todayDry) Text(stringResource(R.string.tr_tomorrow_willow), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = SbMuted,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp))
            // The five stages, to tap; then watch it grow, and the choice.
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp).fillMaxWidth().clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xF21F1E22), Color(0xF2141416)))).border(1.dp, Color.White.copy(alpha = .07f), shape)
                    .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.fillMaxWidth()) {
                    val reached = grow(stage / TreeRuns.LAST_STAGE.toFloat(), 0)
                    Canvas(Modifier.matchParentSize()) {
                        val y = size.height - 9.dp.toPx()
                        val x0 = size.width * .1f; val x1 = size.width * .9f
                        drawLine(Color.White.copy(alpha = .08f), Offset(x0, y), Offset(x1, y), 2.dp.toPx(), StrokeCap.Round)
                        if (reached > 0f) drawLine(Brush.horizontalGradient(listOf(Color(0xFFB98A2E), SbGoldHi), x0, x1), Offset(x0, y), Offset(x0 + (x1 - x0) * reached, y), 2.dp.toPx(), StrokeCap.Round)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        for (i in 0..TreeRuns.LAST_STAGE) {
                            val on = i == stage
                            val words = treePlaqueWords(i, kind, false)
                            Column(
                                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                                    .selectable(selected = on, role = Role.Tab) { haptics.tick(); show(i) }.semantics { contentDescription = words },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(painterResource(treeStageArt(i, kind, false)), contentDescription = null, colorFilter = if (i > stage || !open) grey else null,
                                    modifier = Modifier.size(if (on) 60.dp else 48.dp).alpha(if (i > stage) .32f else 1f))
                                Box(Modifier.padding(bottom = 4.dp).size(10.dp).clip(CircleShape).background(if (open && i <= stage) SbGold else Color(0xFF3A3733)))
                            }
                        }
                    }
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(SbGold.copy(alpha = .12f))
                            .clickable(role = Role.Button) {
                                haptics.tap()
                                playing?.cancel()
                                stage = 0
                                playing = scope.launch { for (i in 1..TreeRuns.LAST_STAGE) { delay(1100); stage = i; haptics.tick() }; playing = null }
                            }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = SbGold, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.fr4_watch_grow), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = SbGold)
                    }
                    if (!willow && open) {
                        val chosen = kind == mine
                        Box(
                            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
                                .then(if (chosen) Modifier.border(1.5.dp, SbGold, RoundedCornerShape(22.dp))
                                    else Modifier.background(Brush.verticalGradient(listOf(SbGoldHi, Color(0xFFD9B565)))))
                                .clickable(enabled = !chosen, role = Role.Button) {
                                    haptics.confirm()
                                    UnrotSeeds.setMine(context, kind)
                                    // today's tree takes it too while it is still a seed
                                    if (UnrotSeeds.canChangeToday(context, forest) && kind != forest.todayKind) UnrotSeeds.setToday(context, forest.today, kind)
                                }.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(stringResource(if (chosen) R.string.tr_sb_next_tag else R.string.fr4_choose_seed),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = if (chosen) SbGold else Color(0xFF1A1408))
                        }
                    }
                }
            }
        }
    }
}

/** Draws [block] squeezed into the box's own oval: a round glow made as wide as the box. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.scaleOval(block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    val k = if (size.height > 0f) size.width / size.height else 1f
    scale(k, 1f, pivot = center) { block() }
}
