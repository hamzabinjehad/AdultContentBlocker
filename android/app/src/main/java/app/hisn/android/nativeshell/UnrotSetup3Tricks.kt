package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay
import kotlin.random.Random

/*
 * Setup, third pass: "Feeds use four tricks" (prototype v109 to v120). Four small playgrounds, all at
 * the same level. Each one ends in a fact about what the person just did, in gold, in their own count
 * and never as a claim from us; the tab of a trick that has been felt gets a small gold mark.
 */

private fun hue(h: Int, s: Float, l: Float): Color = Color.hsl(((h % 360) + 360) % 360f, s, l)

@Composable
internal fun ColumnScope.S3Tricks(at: Int, onPick: (Int) -> Unit) {
    val haptics = rememberHisnHaptics()
    val learned = remember { mutableStateMapOf<Int, String>() }
    val tabs = listOf(R.string.s3_tr_t0, R.string.s3_tr_t1, R.string.s3_tr_t2, R.string.s3_tr_t3)
    val prompts = listOf(R.string.s3_tr_p0, R.string.s3_tr_p1, R.string.s3_tr_p2, R.string.s3_tr_p3)
    val bodies = listOf(R.string.s3_tr_b0, R.string.s3_tr_b1, R.string.s3_tr_b2, R.string.s3_tr_b3)
    val lesson: (Int, String) -> Unit = { i, text -> if (i !in learned) { learned[i] = text; haptics.confirm() } }
    val feltWord = stringResource(R.string.s3_tr_felt)
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_tr_title), stringResource(R.string.s3_tr_title_em))
    Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x66000000)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        tabs.forEachIndexed { i, label ->
            val on = at == i
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp)).background(if (on) Color(0x33E7C684) else Color.Transparent)
                    .clickable(role = Role.Tab) { haptics.tick(); onPick(i) }.semantics { stateDescription = if (i in learned) feltWord else "" },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = if (on) S3Gold2 else S3Ink2, maxLines = 1)
                if (i in learned) Box(Modifier.padding(start = 5.dp).size(6.dp).background(S3Gold, CircleShape))
            }
        }
    }
    // Round 4: swipe sideways (> 50dp) between the tricks, or use the ‹ › buttons on its sides.
    Box(Modifier.fillMaxWidth().padding(top = 12.dp).weight(1f, fill = false).heightIn(min = 210.dp, max = 270.dp).fillMaxHeight()) {
        Box(Modifier.fillMaxSize().s3Lit(22.dp).s3TrickSwipe(at, 4) { haptics.tick(); onPick(it) }) {
            key(at) {
                when (at) {
                    0 -> TrickScroll { lesson(0, it) }
                    1 -> TrickRewards { lesson(1, it) }
                    2 -> TrickAutoplay { lesson(2, it) }
                    else -> TrickAlerts { lesson(3, it) }
                }
            }
        }
        S3TrickArrows(at, 4, onPick)
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(4) { i ->
            val w by animateDpAsState(if (i == at) 18.dp else 6.dp, label = "dot")
            Box(Modifier.size(width = w, height = 6.dp).clip(CircleShape).background(if (i == at) S3Gold else Color(0x2EFFFFFF)))
        }
    }
    Text(stringResource(prompts[at]), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Gold2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    androidx.compose.animation.Crossfade(learned[at] ?: stringResource(bodies[at]), label = "lesson", modifier = Modifier.padding(top = 8.dp).heightIn(min = 46.dp)) { text ->
        Text(text, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 17.sp, lineHeight = 23.sp), color = if (at in learned) S3Gold2 else S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    Spacer(Modifier.weight(1f))
    Text(stringResource(R.string.s3_tr_fine), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
}

/** A feed that never ends: it makes more posts as you near the bottom, and counts how many you passed. */
@Composable
private fun TrickScroll(onLesson: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val state = rememberLazyListState()
    var count by remember { mutableIntStateOf(6) }
    var passed by remember { mutableIntStateOf(0) }
    val who = listOf("cityrunner", "deepsea.daily", "late.night.cook", "trailcam", "fit.in.60", "quick.facts", "van.life", "tiny.kitchen")
    val caps = listOf(R.string.s3_tr_cap0, R.string.s3_tr_cap1, R.string.s3_tr_cap2, R.string.s3_tr_cap3, R.string.s3_tr_cap4, R.string.s3_tr_cap5)
    val now by remember { derivedStateOf { state.firstVisibleItemIndex } }
    val told = stringResource(R.string.s3_tr_l0, 8)
    LaunchedEffect(now) {
        if (now + 5 > count) count += 4
        if (now > passed) { passed = now; if (passed % 3 == 0) haptics.tick() }
        if (passed >= 8) onLesson(told)
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(bottom = 34.dp), state = state, contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(count) { n ->
                val h = n * 47
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B1B1E)).padding(9.dp).clearAndSetSemantics {}) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(22.dp).background(hue(h, .30f, .40f), CircleShape))
                        Text("@" + who[n % who.size], style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = S3Ink)
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(74.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(hue(h, .26f, .26f), hue(h + 60, .22f, .14f)))).padding(8.dp), contentAlignment = Alignment.BottomStart) {
                        Text(stringResource(caps[n % caps.size]), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = Color(0xD9FFFFFF))
                    }
                    Text(if (isGermanUi()) "♥ ${"%.1f".format(java.util.Locale.GERMAN, ((n * 7919) % 900 + 12) / 10f)} Tsd.     Antworten     Teilen"
                        else "♥ ${"%.1f".format(java.util.Locale.ROOT, ((n * 7919) % 900 + 12) / 10f)}K     Reply     Share", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = S3Ink3, modifier = Modifier.padding(top = 7.dp))
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF161617)))).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(pluralStringResource(R.plurals.s3_tr_passed, passed, passed) + "  ·  ", style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = S3Ink2)
            Text(stringResource(if (passed >= 8) R.string.s3_tr_noend2 else R.string.s3_tr_noend), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = if (passed >= 8) S3Gold2 else S3Ink3)
        }
    }
}

/** Refresh: mostly "Nothing new", sometimes a prize. The row of dots shows the misses and the prizes. */
@Composable
private fun TrickRewards(onLesson: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val pulls = remember { mutableStateListOf<Boolean>() }
    var busy by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(0) }
    val spin = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val wins = listOf(R.string.s3_tr_win0, R.string.s3_tr_win1, R.string.s3_tr_win2)
    val hit = pulls.lastOrNull() == true
    val hits = pulls.count { it }
    val lessonText = pluralStringResource(R.plurals.s3_tr_l1, hits, pulls.size, hits)
    LaunchedEffect(busy) {
        if (!busy) return@LaunchedEffect
        spin.snapTo(0f); spin.animateTo(360f, tween(650, easing = FastOutSlowInEasing)); delay(50)
        val c = pulls.size + 1
        val win = c == 3 || (c > 3 && Random.nextFloat() < .2f)
        pulls.add(win); text = if (win) wins[(pulls.count { it } - 1) % wins.size] else if (c % 4 == 2) R.string.s3_tr_lose2 else R.string.s3_tr_lose
        if (win) { haptics.confirm(); pop.snapTo(.96f); pop.animateTo(1f, spring(dampingRatio = .4f, stiffness = 400f)) } else haptics.tick()
        busy = false
    }
    LaunchedEffect(pulls.size) { if (pulls.size >= 5) onLesson(lessonText) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 74.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.s3Lit(16.dp, hit && !busy).padding(12.dp), contentAlignment = Alignment.Center) {
            Text(if (busy) "…" else if (text == 0) stringResource(R.string.s3_tr_nothing) else stringResource(text),
                style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp, fontWeight = FontWeight.Normal), color = if (hit && !busy) S3Gold2 else S3Ink2, textAlign = TextAlign.Center)
        }
        Row(Modifier.heightIn(min = 46.dp).clip(CircleShape).background(Color(0xFF26262A)).clickable(role = Role.Button, enabled = !busy) { busy = true }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("↻", style = MaterialTheme.typography.titleMedium, color = S3Gold2, modifier = Modifier.graphicsLayer { rotationZ = spin.value }.clearAndSetSemantics {})
            Text(stringResource(R.string.s3_tr_refresh), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = S3Ink)
        }
        Row(Modifier.height(14.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            pulls.takeLast(14).forEach { w -> Box(Modifier.size(if (w) 12.dp else 7.dp).background(if (w) S3Gold else Color(0x33FFFFFF), CircleShape)) }
        }
        Text(stringResource(R.string.s3_tr_pulls, pulls.size, hits), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = S3Ink3)
    }
}

/** Autoplay: the next video starts by itself; the count shows how many started and how many were chosen (none). */
@Composable
private fun TrickAutoplay(onLesson: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val len = 4.2f; val cd = 3f
    var t by remember { mutableFloatStateOf(0f) }
    var v by remember { mutableIntStateOf(1) }
    var autos by remember { mutableIntStateOf(0) }
    var waited by remember { mutableStateOf(false) }
    val told = stringResource(R.string.s3_tr_l2, 3)
    LaunchedEffect(Unit) {
        var last = withInfiniteAnimationFrameNanos { it }
        while (true) {
            val now = withInfiniteAnimationFrameNanos { it }; t += (now - last) / 1_000_000_000f; last = now
            if (t >= len) { t = 0f; v++; autos++; haptics.tick(); if (autos >= 3) onLesson(told) }
        }
    }
    val left = len - t
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 40.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(hue(v * 67, .24f, .24f), Color(0xFF131112))))) {
            Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text(stringResource(R.string.s3_tr_video, v), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 19.sp, fontWeight = FontWeight.Normal), color = S3Ink)
                Box(Modifier.fillMaxWidth().padding(top = 7.dp).height(3.dp).clip(CircleShape).background(Color(0x2EFFFFFF))) { Box(Modifier.fillMaxWidth((t / len).coerceIn(0f, 1f)).fillMaxHeight().background(Color.White)) }
            }
            if (left <= cd) Row(Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(Color(0x99000000)).padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.s3_tr_next_in, kotlin.math.ceil(left).toInt().coerceAtLeast(1)), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = S3Ink)
                Canvas(Modifier.size(22.dp)) {
                    drawCircle(Color(0x33FFFFFF), size.minDimension / 2 - 2.dp.toPx(), style = Stroke(2.5.dp.toPx()))
                    drawArc(Color.White, -90f, 360f * (1f - left / cd), false, Offset(2.dp.toPx(), 2.dp.toPx()), Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                }
                // The way out is the smallest, palest thing on the screen, as it is in the real ones.
                Text(stringResource(R.string.s3_tr_cancel), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = Color(0x73FFFFFF),
                    modifier = Modifier.heightIn(min = 34.dp).clickable { t = (len - cd - .6f).coerceAtLeast(0f); waited = true }.padding(horizontal = 6.dp, vertical = 9.dp))
            }
        }
        Text(if (waited) stringResource(R.string.s3_tr_waits) else stringResource(R.string.s3_tr_started, autos), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = if (autos > 0 && !waited) Color(0xFFFF8F84) else S3Ink3,
            textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 12.dp))
    }
}

/** Alerts: a banner with bait, a red badge. Clear it and a clock shows how long the quiet lasts before it calls again. */
@Composable
private fun TrickAlerts(onLesson: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val bait = listOf(R.string.s3_tr_bait0, R.string.s3_tr_bait1, R.string.s3_tr_bait2, R.string.s3_tr_bait3, R.string.s3_tr_bait4)
    var badge by remember { mutableIntStateOf(0) }
    var clears by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    var quietFor by remember { mutableFloatStateOf(0f) }
    val told = stringResource(R.string.s3_tr_l3, 3)
    LaunchedEffect(round) {
        // quiet for a little while, shorter each time, then it calls; left alone, it nags and the number climbs
        val wait = (1800 - round * 250).coerceAtLeast(900)
        val t0 = withInfiniteAnimationFrameNanos { it }
        while (true) { val q = (withInfiniteAnimationFrameNanos { it } - t0) / 1_000_000f; quietFor = q / 1000f; if (q >= wait) break }
        badge = 1; haptics.tick()
        var mark = withInfiniteAnimationFrameNanos { it }
        while (true) { val now = withInfiniteAnimationFrameNanos { it }; if (now - mark > 2_600_000_000L) { mark = now; badge++; haptics.tick() } }
    }
    val drop by animateFloatAsState(if (badge > 0) 1f else 0f, spring(dampingRatio = .6f, stiffness = 300f), label = "banner")
    val pop by animateFloatAsState(if (badge > 0) 1f else 0f, spring(dampingRatio = .4f, stiffness = 500f), label = "badge")
    val shake = rememberInfiniteTransition(label = "shake").animateFloat(-1f, 1f, infiniteRepeatable(tween(120, easing = LinearEasing), RepeatMode.Reverse), label = "s")
    val clear = stringResource(R.string.s3_tr_clear)
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        Row(Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = 10.dp).graphicsLayer { translationY = (drop - 1f) * 80.dp.toPx() }.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xF52E2C2A)).padding(horizontal = 11.dp, vertical = 9.dp).clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFE5484D)), contentAlignment = Alignment.Center) { Text("f", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White) }
            Column {
                Text(stringResource(R.string.s3_tr_feed_now), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold), color = S3Ink)
                Text(stringResource(bait[(round + badge) % bait.size]), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.align(Alignment.Center).padding(top = 22.dp).size(104.dp).graphicsLayer { if (badge > 0) rotationZ = 3f * shake.value }
            .clickable(role = Role.Button, onClickLabel = clear, enabled = badge > 0) {
                badge = 0; clears++; round++; haptics.confirm(); if (clears >= 3) onLesson(told)
            }.semantics { contentDescription = clear }, contentAlignment = Alignment.Center) {
            if (badge > 0) Canvas(Modifier.fillMaxSize()) { drawCircle(Color(0xB3E5484D), size.minDimension / 2 + 6.dp.toPx(), style = Stroke(2.dp.toPx())) }
            StoneWell(R.drawable.unlure_obj_chat, 92.dp)
            Box(Modifier.align(Alignment.TopEnd).graphicsLayer { scaleX = pop; scaleY = pop }.defaultMinSize(minWidth = 26.dp, minHeight = 26.dp).background(Color(0xFFE5484D), CircleShape).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
                Text(badge.coerceAtLeast(1).toString(), style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = Color.White)
            }
        }
        Text(if (badge > 0 && clears == 0) "" else if (badge > 0) pluralStringResource(R.plurals.s3_tr_cleared, clears, clears) else stringResource(R.string.s3_tr_quiet, "%.1f".format(java.util.Locale.ROOT, quietFor)),
            style = MaterialTheme.typography.bodyMedium.storySerif().copy(fontSize = 15.sp), color = S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 12.dp))
    }
}
