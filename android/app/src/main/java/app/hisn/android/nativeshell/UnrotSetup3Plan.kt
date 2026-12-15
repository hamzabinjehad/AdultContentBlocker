package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.BuildConfig
import app.hisn.android.R
import app.hisn.core.SetupPlan
import kotlinx.coroutines.delay

/*
 * Setup, third pass: the name, the switches, who gets what, how firm, the first day (prototype v120).
 * Nothing here offers a rule the engine does not have: an app can wait for a breath, have a daily
 * limit, or be closed (its feed when the engine can close only the feed, the whole app otherwise).
 */

// ───────────────────────────── What the name means ─────────────────────────────

/** A hook drawn in one stroke. [gold] 0 = ember (it holds you), 1 = brass (it is cut). */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.s3Hook(w: Float, color: Color, line: Boolean) {
    val k = w / 60f
    if (line) drawLine(Color(0x80F3EAD8), Offset(30f * k, -30f * k), Offset(30f * k, 10f * k), 1.2f * k)
    drawCircle(color, 5f * k, Offset(30f * k, 14f * k), style = Stroke(3f * k))
    val p = Path().apply { moveTo(30f * k, 19f * k); lineTo(30f * k, 88f * k); cubicTo(30f * k, 112f * k, 4f * k, 112f * k, 4f * k, 90f * k); lineTo(4f * k, 80f * k) }
    drawPath(p, color, style = Stroke(5f * k, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(4f * k, 78f * k); lineTo(-4f * k, 92f * k); lineTo(8f * k, 88f * k); close() }, color)
}

/**
 * "lure" hangs in ember with a hook swinging under it. After a moment "Un" slides in, the word turns
 * gold and the hook drops away. The button works from the first moment; a tap anywhere skips the wait.
 */
@Composable
internal fun ColumnScope.S3Unlure(onCut: () -> Unit = {}) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var cut by rememberSaveable { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { if (!cut) { delay(1500); cut = true } }
    LaunchedEffect(cut) { if (cut) onCut(); if (cut && !reduce) { haptics.tick(); delay(500); haptics.confirm() } }
    val un by animateFloatAsState(if (cut) 1f else 0f, tween(if (reduce) 0 else 900, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)), label = "un")
    val fall by animateFloatAsState(if (cut) 1f else 0f, tween(if (reduce) 0 else 1100, delayMillis = if (reduce) 0 else 500, easing = CubicBezierEasing(.5f, 0f, .8f, .5f)), label = "fall")
    val second by animateFloatAsState(if (cut) 1f else 0f, tween(if (reduce) 0 else 700, delayMillis = if (reduce) 0 else 900), label = "line")
    val loop = rememberInfiniteTransition(label = "swing")
    val swing by loop.animateFloat(-7f, 7f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "deg")
    val spoken = stringResource(R.string.s3_unlure_spoken)
    Column(
        Modifier.weight(1f).fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { cut = true },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.fillMaxWidth().height(250.dp).semantics { contentDescription = spoken; heading() }, contentAlignment = Alignment.TopCenter) {
            Row(Modifier.padding(top = 36.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.Bottom) {
                val big = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 72.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.4).sp)
                Text("Un", style = big, color = S3Gold2, maxLines = 1, softWrap = false,
                    modifier = Modifier.graphicsLayer { alpha = un }.layoutWidthFraction(un))
                Text("lure", style = big, color = lerp(S3Ember, S3Gold2, un), maxLines = 1, softWrap = false)
            }
            Canvas(Modifier.padding(top = 112.dp).size(width = 64.dp, height = 138.dp).offset(x = 34.dp)) {
                if (fall >= 1f) return@Canvas
                val deg = if (cut) lerp0(0f, 40f, fall) else if (reduce) 0f else swing
                translate(top = 260.dp.toPx() * fall * fall) {
                    rotate(deg, Offset(size.width * .47f, 0f)) { s3Hook(size.width, lerp(Color(0xFFD9B36A), S3Gold, .5f).copy(alpha = 1f - fall), true) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 300.dp).graphicsLayer { alpha = 1f - second }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.s3_unlure_a1), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal), color = S3Ink, textAlign = TextAlign.Center)
                Text(stringResource(R.string.s3_unlure_a2), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal), color = S3Ink2, textAlign = TextAlign.Center)
            }
            Column(Modifier.widthIn(max = 300.dp).graphicsLayer { alpha = second }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.s3_unlure_b1), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal), color = S3Gold2, textAlign = TextAlign.Center)
                Text(stringResource(R.string.s3_unlure_b2), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 22.sp), color = S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private fun lerp0(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Lays a text out at a fraction of its own width, so "Un" can slide in without the word jumping. */
private fun Modifier.layoutWidthFraction(f: Float): Modifier = this.clip(androidx.compose.ui.graphics.RectangleShape).layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val w = (p.width * f.coerceIn(0f, 1f)).toInt()
    layout(w, p.height) { p.place(w - p.width, 0) }
}

// ───────────────────────────── Close the door to adult content ─────────────────────────────

/** A gold switch, drawn: stone when off, gold with a dark knob when on. */
@Composable
internal fun S3Toggle(on: Boolean, modifier: Modifier = Modifier) {
    val t by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = .7f, stiffness = 500f), label = "toggle")
    Canvas(modifier.size(width = 50.dp, height = 30.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(lerp(Color(0xFF2A2A2E), S3Gold, t.coerceIn(0f, 1f)), cornerRadius = r)
        drawCircle(lerp(Color(0xFF8E8E93), Color(0xFF1C1404), t.coerceIn(0f, 1f)), size.height * .38f, Offset(size.height / 2 + (size.width - size.height) * t, size.height / 2))
    }
}

/**
 * The three adult switches around one ring: each switch that is on closes a third of it, and when all
 * three are on the ring seals and the page says so plainly, with the real size of the list on this phone.
 */
internal fun activeSetupLayers(dns: OnboardingProtectionState, guard: Boolean, words: Boolean): List<Boolean> =
    listOf(dns == OnboardingProtectionState.ON, guard, guard && words)

@Composable
internal fun ColumnScope.S3Switches(actions: UnrotSetupActions, refresh: Int) {
    val haptics = rememberHisnHaptics()
    val dns = remember(refresh) { actions.protectionState("dns") }
    val access = remember(refresh) { actions.protectionState("accessibility") }
    var words by remember(refresh) { mutableStateOf(actions.checkOn("tags")) }
    val on = activeSetupLayers(dns, access == OnboardingProtectionState.ON, words)
    val reduceMotion = LocalReduceMotion.current
    val count = on.count { it }
    val all = count == 3
    // A firm tap each time a switch turns on; the coin in the middle pops on every change.
    var before by remember { mutableIntStateOf(count) }
    val coin = remember { Animatable(1f) }
    LaunchedEffect(count) {
        if (count == before) return@LaunchedEffect
        if (count > before) haptics.confirm() else haptics.tick()
        before = count
        if (!reduceMotion) {
            coin.snapTo(1.12f)
            coin.animateTo(1f, spring(dampingRatio = .45f, stiffness = 380f))
        }
    }
    val sealed by animateFloatAsState(if (all) 1f else 0f, tween(if (reduceMotion) 0 else 700), label = "sealed")
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_sw_title), stringResource(R.string.s3_sw_title_em))
    val spoken = pluralStringResource(R.plurals.s3_sw_ring, count, count)
    Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(150.dp).semantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        val arcs = on.map { animateFloatAsState(if (it) 1f else 0f, tween(if (reduceMotion) 0 else 600), label = "arc").value }
        Canvas(Modifier.size(150.dp)) {
            drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .10f + .16f * sealed), Color.Transparent)), size.minDimension * .5f)
            val pad = 11.dp.toPx(); val box = Size(size.width - pad * 2, size.height - pad * 2)
            repeat(3) { i ->
                val start = -90f + i * 120f + 5f
                drawArc(Color(0x24FFFFFF), start, 110f, false, Offset(pad, pad), box, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                if (arcs[i] > 0f) drawArc(Brush.sweepGradient(listOf(S3Gold, S3Gold2, S3Gold)), start, 110f * arcs[i], false, Offset(pad, pad), box, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        S3AdultEye(78.dp, Modifier.graphicsLayer { scaleX = coin.value; scaleY = coin.value })
    }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (all) stringResource(R.string.s3_sw_closed) else stringResource(R.string.s3_sw_count, count),
            style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Normal), color = if (all) S3Gold2 else S3Ink, textAlign = TextAlign.Center)

        Text(stringResource(if (all) R.string.s3_sw_protected else R.string.s3_sw_so_far).uppercase(appLocale()),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold), color = S3Gold2,
            modifier = Modifier.padding(top = 4.dp).heightIn(min = 16.dp))
    }
    // Before Android's own screen opens, a picture of it (round 4): the VPN consent dialog, or the Accessibility list.
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var onNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(dns, access) {
        val came = when (pending) { "dns" -> dns == OnboardingProtectionState.ON; "accessibility" -> access == OnboardingProtectionState.ON; else -> false }
        if (came) { pending = null; onNonce++ }
    }
    asking?.let { key ->
        S3SwitchSheet(key, onOpen = { asking = null; pending = key; haptics.tick(); actions.request(key) }, onDismiss = { asking = null })
    }
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        fun requestLayer(key: String, status: OnboardingProtectionState) {
            haptics.tick()
            if (status == OnboardingProtectionState.NEEDS_ATTENTION) actions.request(key) else asking = key
        }
        SwitchRow(R.drawable.unlure_obj_globe, R.string.unrot_setup_switch_sites,
            actions.protectionIssue("dns") ?: R.string.s3_sw_sites, dns, 0) { requestLayer("dns", dns) }
        SwitchRow(R.drawable.unlure_obj_phone, R.string.unrot_setup_switch_apps,
            actions.protectionIssue("accessibility") ?: R.string.s3_sw_apps, access, 1) { requestLayer("accessibility", access) }
        val waitingForAccess = words && access != OnboardingProtectionState.ON
        SwitchRow(R.drawable.unlure_obj_notebook, R.string.unrot_setup_switch_words,
            if (waitingForAccess) R.string.health_feeds_wait else R.string.s3_sw_words,
            when {
                waitingForAccess -> OnboardingProtectionState.NEEDS_ATTENTION
                words -> OnboardingProtectionState.ON
                else -> OnboardingProtectionState.OFF
            }, 2) {
            if (waitingForAccess) requestLayer("accessibility", access)
            else { haptics.tick(); actions.setCheck("tags", true); words = actions.checkOn("tags") }
        }
    }
    val listSize = java.text.NumberFormat.getIntegerInstance(appLocale()).format(BuildConfig.DOMAIN_SEED_COUNT)
    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
        Text(when (count) { 3 -> stringResource(R.string.s3_sw_fine_all, listSize); 0 -> stringResource(R.string.s3_sw_fine_none, listSize); else -> stringResource(R.string.s3_sw_fine_some) },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = S3Ink3, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
        // Back from Android's screen with the switch on: one short line over the fine print.
        S3ReactPill(stringResource(R.string.s3_sw_on_react), onNonce)
    }
}

@Composable
private fun SwitchRow(art: Int, title: Int, body: Int, state: OnboardingProtectionState, index: Int, onTurnOn: () -> Unit) {
    val on = state == OnboardingProtectionState.ON
    val stateWord = stringResource(when (state) { OnboardingProtectionState.ON -> R.string.unrot_setup_on; OnboardingProtectionState.STARTING -> R.string.unrot_setup_starting; OnboardingProtectionState.NEEDS_ATTENTION -> R.string.state_attention; else -> R.string.s3_off })
    Row(
        Modifier.fillMaxWidth().riseIn(index).s3Lit(18.dp, on)
            .clickable(enabled = !on && state != OnboardingProtectionState.STARTING, role = Role.Switch,
                onClickLabel = stringResource(if (state == OnboardingProtectionState.NEEDS_ATTENTION) R.string.health_fix else R.string.unrot_setup_turn_on),
                onClick = onTurnOn)
            .semantics(mergeDescendants = true) { stateDescription = stateWord }
            .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StoneWell(art, 46.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), color = if (on) S3Gold2 else S3Ink)
            Text(stringResource(body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp), color = S3Ink2)
            if (state == OnboardingProtectionState.NEEDS_ATTENTION || state == OnboardingProtectionState.STARTING) {
                Text(stateWord, style = MaterialTheme.typography.labelMedium, color = if (state == OnboardingProtectionState.STARTING) S3Gold2 else S3Ember)
            }
        }
        if (state == OnboardingProtectionState.STARTING) {
            if (LocalReduceMotion.current) S3Seal(false)
            else androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(24.dp), color = S3Gold, strokeWidth = 2.dp)
        } else S3Toggle(on)
    }
}

// ───────────────────────────── Who gets what ─────────────────────────────

@Composable
internal fun s3RuleLine(pkg: String, strength: SetupPlan.Strength): String = when (strength) {
    SetupPlan.Strength.WAIT -> stringResource(R.string.s3_rule_wait, SetupPlan.WAIT_SECONDS)
    SetupPlan.Strength.LIMIT -> stringResource(R.string.s3_rule_limit, SetupPlan.LIMIT_MINUTES)
    SetupPlan.Strength.CLOSE -> stringResource(if (SetupPlan.closesFeedOnly(pkg)) R.string.s3_rule_feed else R.string.s3_rule_closed)
}

/**
 * Only the apps the person picked are listed, each with three plain choices; everything else is one
 * line: "N other apps stay free". An app set free here simply gets no rule.
 */
@Composable
internal fun ColumnScope.S3Sort(
    listed: List<String>, labels: Map<String, String>, strengths: Map<String, SetupPlan.Strength>, others: Int,
    onStrength: (String, SetupPlan.Strength) -> Unit, onFree: (String) -> Unit, rest: List<String> = emptyList()
) {
    val haptics = rememberHisnHaptics()
    var more by rememberSaveable { mutableStateOf(false) }
    val breathe = strengths.values.count { it == SetupPlan.Strength.WAIT || it == SetupPlan.Strength.LIMIT }
    val closed = strengths.values.count { it == SetupPlan.Strength.CLOSE }
    val free = others + listed.count { it !in strengths }
    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_sort_title), stringResource(R.string.s3_sort_title_em))
    // The counters sit right under the title and the rows follow (prototype), with no band of air between.
    Column(Modifier.weight(1f).padding(top = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        listOf(Triple(R.drawable.unlure_obj_pause, breathe, R.string.s3_sort_slow), Triple(R.drawable.unlure_obj_lock, closed, R.string.s3_sort_closed), Triple(R.drawable.unlure_obj_tick, free, R.string.s3_sort_free)).forEach { (art, n, label) ->
            val pop = remember { Animatable(1f) }
            LaunchedEffect(n) { pop.snapTo(1.25f); pop.animateTo(1f, tween(300)) }
            Column(Modifier.weight(1f).s3Lit(18.dp).padding(vertical = 12.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(art), contentDescription = null, modifier = Modifier.size(40.dp))
                Text(n.toString(), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal),
                    color = if (art == R.drawable.unlure_obj_lock && n > 0) S3Ember else S3Gold2,
                    modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                Text(stringResource(label), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp), color = S3Ink2)
            }
        }
    }
        listed.forEachIndexed { i, pkg -> SortRow(pkg, i, labels, strengths, onStrength, onFree) }
        if (others > 0 && !more) Row(Modifier.fillMaxWidth().s3Lit(18.dp).clickable(role = Role.Button) { haptics.tick(); more = true }
            .padding(horizontal = 14.dp, vertical = 14.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.unlure_obj_tick), contentDescription = null, modifier = Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(pluralStringResource(R.plurals.s3_sort_others, others, others), style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.5.sp), color = S3Ink)
                Text(stringResource(R.string.s3_sort_more), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Ink3)
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = S3Gold2, modifier = Modifier.clearAndSetSemantics {})
        }
        // Opened: every other app, each with the same three choices. One given a rule joins the plan.
        if (more) rest.forEachIndexed { i, pkg -> SortRow(pkg, i, labels, strengths, onStrength, onFree) }
    }
}

@Composable
private fun SortRow(pkg: String, i: Int, labels: Map<String, String>, strengths: Map<String, SetupPlan.Strength>, onStrength: (String, SetupPlan.Strength) -> Unit, onFree: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    run {
            val strength = strengths[pkg]
            Row(Modifier.fillMaxWidth().riseIn(i).heightIn(min = 72.dp).s3Lit(18.dp).padding(start = 14.dp, end = 9.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(pkg, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(labels[pkg] ?: pkg, style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.5.sp), color = S3Ink, maxLines = 1)
                    Text(if (strength == null) stringResource(R.string.s3_sort_untouched) else if (strength == SetupPlan.Strength.CLOSE && SetupPlan.closesFeedOnly(pkg)) stringResource(R.string.s3_rule_feed_short) else s3RuleLine(pkg, strength), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = S3Ink3, maxLines = 1)
                }
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF151517)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val closeLabel = if (SetupPlan.closesFeedOnly(pkg)) R.string.s3_sort_feed else R.string.s3_sort_close
                    SortChoice(R.drawable.unlure_obj_pause, stringResource(R.string.s3_sort_breathe), strength == SetupPlan.Strength.WAIT || strength == SetupPlan.Strength.LIMIT) { haptics.tick(); onStrength(pkg, SetupPlan.Strength.WAIT) }
                    SortChoice(R.drawable.unlure_obj_lock, stringResource(closeLabel), strength == SetupPlan.Strength.CLOSE) { haptics.confirm(); onStrength(pkg, SetupPlan.Strength.CLOSE) }
                    SortChoice(R.drawable.unlure_obj_tick, stringResource(R.string.s3_sort_free), strength == null) { haptics.tick(); onFree(pkg) }
                }
            }
    }
}

@Composable
private fun SortChoice(art: Int, label: String, on: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(52.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(9.dp)).background(if (on) Color(0x33E7C684) else Color.Transparent)
            .drawWithContent { drawContent(); if (on) drawRoundRect(S3Gold, cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()), style = Stroke(1.5.dp.toPx())) }
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.graphicsLayer { alpha = if (on) 1f else .55f }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(26.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = if (on) S3Gold2 else S3Ink3, maxLines = 1)
    }
}

// ───────────────────────────── How firm ─────────────────────────────

/**
 * One app at a time. It opens with the app, one suggestion and the rule written out in a single gold
 * line; most people only need to say yes. Every control is still there behind "Change it myself".
 */
@Composable
internal fun ColumnScope.S3Firm(
    apps: List<String>, index: Int, labels: Map<String, String>, strengths: Map<String, SetupPlan.Strength>,
    suggested: (String) -> SetupPlan.Strength, usage: Map<String, Long>, onStrength: (String, SetupPlan.Strength) -> Unit,
    onGo: (Int) -> Unit = {}, onSet: () -> Unit = {}
) {
    val haptics = rememberHisnHaptics()
    val at = index.coerceIn(0, (apps.size - 1).coerceAtLeast(0))
    // With usage access: each app's real week (time a day, opens, seven bars). Nothing is shown without it.
    val weeks = s3Weeks(apps.toSet())
    val pkg = apps.getOrNull(at) ?: return
    val open = rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf<String>() }
    S3Label(if (apps.size > 1) stringResource(R.string.s3_firm_count, at + 1, apps.size) else stringResource(R.string.s3_firm_one), Modifier.padding(top = 14.dp))
    androidx.compose.animation.AnimatedContent(pkg, modifier = Modifier.weight(1f).padding(top = 8.dp).s3Swipe(at, apps.size, onGo), label = "firm app",
        transitionSpec = { (androidx.compose.animation.slideInHorizontally(tween(360)) { it / 6 } + androidx.compose.animation.fadeIn(tween(300))) togetherWithS3 androidx.compose.animation.fadeOut(tween(120)) }) { app ->
        val strength = strengths[app] ?: suggested(app)
        val advice = suggested(app)
        val using = strength == advice
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = S3TitleThenMid(10.dp, .26f)) {
            val week = weeks[app]?.takeIf { it.dailyMs >= 60_000L }
            Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AppIcon(app, size = 58.dp)
                Column(Modifier.weight(1f)) {
                    Text(labels[app] ?: app, style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 30.sp, fontWeight = FontWeight.Normal), color = S3Ink, maxLines = 1, modifier = Modifier.semantics { heading() })
                    val ms = usage[app] ?: 0L
                    if (week != null) S3FirmUseLine(week)
                    else Text(if (ms >= 60_000L) stringResource(R.string.s3_firm_usage, s3Duration(ms)) else stringResource(R.string.s3_firm_pick), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2)
                }
                if (week != null && week.days.any { it > 0 }) WeekBars(week.days, Modifier.height(34.dp), gap = 3.dp, barWidth = 5.dp)
            }
            if (week != null && week.opensPerDay > 0) Text(pluralStringResource(R.plurals.s3_firm_opens_line, week.opensPerDay, week.opensPerDay),
                style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Normal), color = S3Ink, modifier = Modifier.padding(top = 14.dp))
            }
            Row(Modifier.fillMaxWidth().s3Lit(18.dp).padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    S3Label(stringResource(R.string.s3_firm_suggested))
                    Text(stringResource(when (advice) {
                        SetupPlan.Strength.WAIT -> R.string.s3_firm_why_wait; SetupPlan.Strength.LIMIT -> R.string.s3_firm_why_limit
                        else -> if (SetupPlan.closesFeedOnly(app)) R.string.s3_firm_why_feed else R.string.s3_firm_why_close
                    }), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp), color = S3Ink)
                }
                S3Chip(stringResource(if (using) R.string.s3_firm_using else R.string.s3_firm_use), using) { if (!using) { haptics.confirm(); onStrength(app, advice); onSet() } }
            }
            Column(Modifier.fillMaxWidth().s3Lit(18.dp).padding(horizontal = 14.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                S3Label(stringResource(R.string.s3_firm_rule, labels[app] ?: app))
                androidx.compose.animation.Crossfade(s3RuleLine(app, strength), label = "rule", modifier = Modifier.padding(top = 8.dp)) {
                    Text(it, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal), color = S3Gold2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                if (app !in open) Box(Modifier.padding(top = 14.dp)) { S3Chip(stringResource(R.string.s3_firm_change), false) { haptics.tick(); open.add(app) } }
                else Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(SetupPlan.Strength.WAIT, R.drawable.unlure_obj_pause, stringResource(R.string.s3_firm_o_wait)),
                        Triple(SetupPlan.Strength.LIMIT, R.drawable.unlure_obj_hourglass, stringResource(R.string.s3_firm_o_limit)),
                        Triple(SetupPlan.Strength.CLOSE, R.drawable.unlure_obj_lock, stringResource(if (SetupPlan.closesFeedOnly(app)) R.string.s3_firm_o_feed else R.string.s3_firm_o_close))
                    ).forEachIndexed { i, (option, art, text) -> S3Row(text, strength == option, art, minHeight = 50.dp, index = i) { haptics.tick(); onStrength(app, option) } }
                }
            }
        }
    }
    if (apps.size > 1) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
        // The swipe is never the only way: a small arrow on each side does the same.
        S3ArrowButton(back = true, enabled = at > 0) { onGo(at - 1) }
        Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            apps.forEachIndexed { i, _ ->
                val w by animateDpAsState(if (i == at) 18.dp else 6.dp, label = "dot")
                Box(Modifier.size(width = w, height = 6.dp).clip(CircleShape).background(if (i <= at) S3Gold else Color(0x2EFFFFFF)))
            }
        }
        S3ArrowButton(back = false, enabled = at < apps.size - 1) { onGo(at + 1) }
    }
}

private infix fun androidx.compose.animation.EnterTransition.togetherWithS3(exit: androidx.compose.animation.ExitTransition) = androidx.compose.animation.ContentTransform(this, exit)

/** "1 h 12 m" or "38 m". */
internal fun s3Duration(ms: Long): String {
    val m = (ms / 60_000L).toInt()
    if (isGermanUi()) return if (m >= 60) "${m / 60} Std. ${m % 60} Min." else "$m Min."
    return if (m >= 60) "${m / 60} h ${m % 60} m" else "$m m"
}

// ───────────────────────────── Your first day ─────────────────────────────

/**
 * After the first tree: four small things for day one, and the ones already done in setup arrive
 * ticked. Each line is read from the real state, so nothing is called done that is not.
 */
@Composable
internal fun ColumnScope.S3FirstDay(switchesOn: Int, firstApp: String?, eveningOn: Boolean, firstAppWaits: Boolean = true) {
    val items = listOf(
        Triple(R.drawable.unlure_obj_sprout as Int?, stringResource(R.string.s3_fd_seed) to stringResource(R.string.s3_fd_done), true),
        Triple(null as Int?, stringResource(R.string.s3_fd_adult) to (if (switchesOn >= 3) stringResource(R.string.s3_fd_adult_all) else pluralStringResource(R.plurals.s3_fd_adult_left, 3 - switchesOn, 3 - switchesOn)), switchesOn >= 3),
        Triple(R.drawable.unlure_obj_hourglass as Int?, stringResource(R.string.s3_fd_app) to (if (firstApp != null) stringResource(if (firstAppWaits) R.string.s3_fd_app_set else R.string.s3_fd_app_rule, firstApp) else stringResource(R.string.s3_fd_app_none)), firstApp != null),
        Triple(R.drawable.unlure_obj_moon as Int?, stringResource(R.string.s3_fd_evening) to stringResource(if (eveningOn) R.string.s3_fd_evening_on else R.string.s3_fd_evening_off), false)
    )
    val done = items.count { it.third }
    val reduce = LocalReduceMotion.current
    var go by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { delay(120); go = true }
    val bar by animateFloatAsState(if (go) done / 4f else 0f, tween(1000, 300), label = "first day")
    Text(stringResource(R.string.s3_fd_eyebrow).uppercase(appLocale()), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 3.8.sp), color = S3Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 34.dp))
    S3Title(stringResource(R.string.s3_fd_title), stringResource(R.string.s3_fd_title_em), Modifier.padding(top = 10.dp), center = true, size = 34.sp)
    Box(Modifier.fillMaxWidth().padding(top = 22.dp).height(3.dp).clip(CircleShape).background(Color(0x1AFFFFFF))) { Box(Modifier.fillMaxWidth(bar).fillMaxHeight().background(S3Gold)) }
    Text(stringResource(R.string.s3_fd_count, done), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).s3Lit(20.dp)) {
        items.forEachIndexed { i, (art, text, on) ->
            Row(Modifier.fillMaxWidth().riseIn(i).drawBehind { if (i > 0) drawLine(S3Edge, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                .padding(horizontal = 12.dp, vertical = 12.dp).semantics(mergeDescendants = true) { stateDescription = if (on) "done" else "" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                // Whole brass objects, free-standing (no tile); adult content is the struck eye.
                S3Obj(art, 60.dp)
                Column(Modifier.weight(1f)) {
                    Text(text.first, style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp), color = if (on) S3Gold2 else S3Ink)
                    Text(text.second, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2)
                }
                S3Seal(on)
            }
        }
    }
    Spacer(Modifier.weight(1f))
}

// ───────────────────────────── Your plan ─────────────────────────────

/**
 * First the plan's real steps appear one at a time, each ticked when done (about ten seconds, owner 12 Dec;
 * a tap skips it): no invented work, only what the app does or readies (the flow's `steps`). Then the plan itself:
 * the night as a band, and one row for each thing that will be on. A tap on a row goes back to change it.
 */
@Composable
internal fun ColumnScope.S3Plan(
    name: String, plan: SetupPlan, labels: Map<String, String>, switchesOn: Int, instead: String?, note: String,
    steps: List<String>, live: Int = 0, lit: Int = 0, asleepBy: String? = null, onGo: (String) -> Unit
) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var built by rememberSaveable { mutableStateOf(reduce || steps.isEmpty()) }
    // "Make it live" pressed while the answers were still arriving: show the plan at once.
    LaunchedEffect(live) { if (live > 0) built = true }
    var shown by rememberSaveable { mutableIntStateOf(if (built) steps.size else 0) }
    LaunchedEffect(Unit) {
        if (built) return@LaunchedEffect
        // About ten seconds in all, whatever the number of lines.
        val each = (10_000L / steps.size).coerceIn(1_500L, 2_600L)
        delay(500); while (shown < steps.size && !built) { delay(each); shown++; haptics.tick() }
        delay(900); built = true
    }
    if (!built) {
        Column(Modifier.weight(1f).fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.s3_plan_skip)) { built = true },
            verticalArrangement = Arrangement.Center) {
            S3Title(if (name.isBlank()) stringResource(R.string.s3_plan_building) else stringResource(R.string.s3_plan_building_name, name.trim()), null, Modifier.padding(top = 6.dp), center = true, size = 28.sp)
            Column(Modifier.padding(top = 28.dp, start = 6.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                steps.forEachIndexed { i, line ->
                    val done = shown > i
                    val now = !done && shown == i
                    val tick by animateFloatAsState(if (done) 1f else 0f, spring(dampingRatio = .6f, stiffness = 400f), label = "tick")
                    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (done || now) 1f else .45f }.semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2
                                if (done) drawCircle(S3Gold.copy(alpha = .18f * tick), r)
                                drawCircle(if (done) S3Gold else Color.White.copy(alpha = .18f), r - .75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                                if (done) {
                                    val p = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(size.width * .30f, size.height * .52f); lineTo(size.width * .44f, size.height * .66f); lineTo(size.width * .71f, size.height * .37f)
                                    }
                                    drawPath(p, Color(0xFFF6DFA6).copy(alpha = tick), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                                }
                            }
                            if (now && !reduce) androidx.compose.material3.CircularProgressIndicator(Modifier.size(16.dp), color = S3Gold2, strokeWidth = 2.dp)
                        }
                        Text(line, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = if (done || now) FontWeight.Medium else FontWeight.Normal),
                            color = if (done) S3Ink else if (now) S3Gold2 else S3Ink3, modifier = Modifier.weight(1f))
                    }
                }
            }
            Text(stringResource(R.string.s3_plan_skip), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 28.dp))
        }
        return
    }
    val wiped = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { delay(300); wiped.animateTo(1f, tween(1400, easing = CubicBezierEasing(.4f, 0f, .2f, 1f))) }
    Spacer(Modifier.height(10.dp))
    S3Title(if (name.isBlank()) stringResource(R.string.s3_plan_title) else stringResource(R.string.s3_plan_title_name, name.trim()), stringResource(R.string.s3_plan_title_em))
    // Only with real usage: the hours a week the rules are sure to give back (see s3HoursBack).
    s3HoursBack(plan, s3Weeks(plan.apps.keys))?.let { S3HoursBack(it) }
    val great = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 29) }.timeInMillis
    // The first great tree's day as the hero (onboarding detail pass, 12 Dec): the goal you can see, then the plan.
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.unrot_tree_pine), contentDescription = null, modifier = Modifier.size(84.dp))
        S3Title(stringResource(R.string.s3_plan_great, s3DayLong(great)), s3DayLong(great), Modifier.padding(top = 4.dp), center = true, size = 21.sp)
    }
    Column(Modifier.weight(1f).padding(top = 10.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(0.dp, androidx.compose.ui.BiasAlignment.Vertical(-.5f))) {
        Column(Modifier.fillMaxWidth().s3Lit(20.dp)) {
            if (plan.quietHours()) Column(Modifier.clickable(enabled = live == 0, onClickLabel = stringResource(R.string.s3_plan_change)) { onGo("quiet") }.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("12", "18", "00", "06", "12").forEach { Text(it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = S3Ink3) }
                }
                val len = ((plan.quietEnd - plan.quietStart) % 1440 + 1440) % 1440
                Canvas(Modifier.fillMaxWidth().padding(top = 7.dp, start = 9.dp, end = 9.dp).height(18.dp)) {
                    val h = 12.dp.toPx(); val top = (size.height - h) / 2; val r = CornerRadius(h / 2, h / 2)
                    drawRoundRect(Color(0xFF1F1F24), Offset(0f, top), Size(size.width, h), r)
                    val l = size.width * ((((plan.quietStart - 720) % 1440 + 1440) % 1440) / 1440f)
                    val w = (size.width * len / 1440f).coerceAtMost(size.width - l) * wiped.value
                    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF2B3A6B), Color(0xFF4B4A80), Color(0xFF6D5A8A), S3Gold), startX = l, endX = l + size.width * len / 1440f), Offset(l, top), Size(w, h), r)
                    // the moon where the quiet starts, the sun where it ends
                    drawCircle(Color(0xFF141A33), 9.dp.toPx(), Offset(l, size.height / 2)); drawCircle(Color(0xFF9FB2FF), 9.dp.toPx(), Offset(l, size.height / 2), style = Stroke(1.5.dp.toPx())); drawCircle(Color(0xFFDFE6FF), 3.dp.toPx(), Offset(l, size.height / 2))
                    if (wiped.value > .97f) { val e = Offset(l + w, size.height / 2); drawCircle(Color(0xFF2A2010), 9.dp.toPx(), e); drawCircle(Color(0xFFF0D498), 9.dp.toPx(), e, style = Stroke(1.5.dp.toPx())); drawCircle(Color(0xFFF6D77F), 3.5.dp.toPx(), e) }
                    // the time now: a thin white tick across the strip
                    val now = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }
                    val nx = size.width * ((((now - 720) % 1440 + 1440) % 1440) / 1440f)
                    drawLine(Color.White, Offset(nx, top - 3.dp.toPx()), Offset(nx, top + h + 3.dp.toPx()), 2.dp.toPx(), cap = StrokeCap.Round)
                }
                Text(stringResource(R.string.s3_plan_quiet, s3Clock(plan.quietStart), s3Clock(plan.quietEnd)) + (asleepBy?.let { " · " + stringResource(R.string.s3_plan_asleep, it) } ?: ""), style = MaterialTheme.typography.titleSmall.storySerif().copy(fontSize = 15.sp, fontWeight = FontWeight.Normal), color = S3Gold2, modifier = Modifier.padding(top = 8.dp))
            }
            var n = 0
            val onWord = stringResource(R.string.s3_plan_row_on)
            @Composable fun row(go: String, title: String, sub: String, warn: Boolean = false, icon: @Composable () -> Unit) {
                val i = n++
                val on = i < lit
                val g by animateFloatAsState(if (on) 1f else 0f, if (reduce) snap() else tween(300), label = "row on")
                Row(Modifier.fillMaxWidth().s3RowRise(i).drawBehind {
                        if (g > 0f) drawRect(S3Gold.copy(alpha = .07f * g))
                        drawLine(S3Edge, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                    }
                    .clickable(enabled = live == 0, onClickLabel = stringResource(R.string.s3_plan_change)) { haptics.tick(); onGo(go) }
                    .semantics { if (on) stateDescription = onWord }.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { icon() }
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp), color = S3Ink, maxLines = 1)
                        Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = if (warn) S3Ember else S3Ink2, maxLines = 2)
                    }
                    // Empty until the plan goes live, then gold with a dark tick and a soft glow.
                    Box(Modifier.size(22.dp).drawBehind {
                        val r = size.minDimension / 2
                        if (g > 0f) drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .55f * g), Color.Transparent), center, r * 1.9f), r * 1.9f)
                        drawCircle(Color(0x24FFFFFF), r - .75.dp.toPx(), style = Stroke(1.5.dp.toPx()), alpha = 1f - g)
                        if (g > 0f) drawCircle(S3Gold, r * g)
                    }.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        if (on) S3Tick(Modifier.size(12.dp).graphicsLayer { alpha = g }, Color(0xFF1C1404))
                    }
                }
            }
            if (plan.adult) row("switches", stringResource(R.string.s3_goal_adult),
                when (switchesOn) { 3 -> stringResource(R.string.s3_plan_adult_all); 0 -> stringResource(R.string.s3_plan_adult_none); else -> stringResource(R.string.s3_plan_adult_some, switchesOn) }, warn = switchesOn == 0) { S3AdultEye(40.dp) }
            plan.apps.forEach { (pkg, strength) -> row("firm", labels[pkg] ?: pkg, s3RuleLine(pkg, strength)) { AppIcon(pkg, size = 36.dp) } }
            if (!instead.isNullOrBlank()) row("instead", stringResource(R.string.s3_plan_instead), instead) { Image(painterResource(R.drawable.unlure_obj_star), null, Modifier.size(40.dp)) }
            if (note.isNotBlank()) row("note", stringResource(R.string.s3_plan_note), "“$note”") { Image(painterResource(R.drawable.unlure_obj_notebook), null, Modifier.size(40.dp)) }
        }
        Text(stringResource(R.string.s3_plan_tap), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
    }
}
