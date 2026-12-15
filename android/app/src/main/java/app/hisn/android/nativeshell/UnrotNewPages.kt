package app.hisn.android.nativeshell

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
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
import app.hisn.android.OpenWaitStore
import app.hisn.android.R
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Four pages Unrot took from Forest's Time Guard (design/unrot-premium-2026-11-26-core/ideas.html),
 * in Unrot's own look: the seed box, a rule written as a sentence, the three panes as one page of
 * switches with a reason under each, and the day hour by hour as the reward for usage access.
 * Unrot only; each is opened through DetailHost by its key.
 */

private val NGold = Color(0xFFE7C684)
private val NGoldHi = Color(0xFFF8E8C0)
private val NEmber = Color(0xFFF0A070)
private val NInk = Color(0xFFF5F1E9)

@Composable
private fun cardBrush(): Brush {
    val c = MaterialTheme.colorScheme
    return Brush.verticalGradient(listOf(c.surfaceContainerHigh, c.surfaceContainer))
}

// ───────────────────────── Seed box ─────────────────────────

// The seed box itself lives in UnrotTreePages.kt (TreeSeedBoxBody): kinds open with time given back.

// ───────────────────────── A rule as a sentence ─────────────────────────

private val WaitSeconds = intArrayOf(5, 10, 20, 30)
private val LimitMinutes = intArrayOf(15, 30, 45, 60, 90)

/** A gold word in the sentence: tap it and it changes. */

/** A choice in the rule builder: stone, or lit in gold when it is the chosen one. */
@Composable
private fun BuilderChip(text: String, on: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.height(48.dp).clip(shape)
            .background(if (on) NGold.copy(alpha = .11f) else Color.White.copy(alpha = .05f))
            .border(1.dp, if (on) NGold.copy(alpha = .75f) else Color.White.copy(alpha = .09f), shape)
            .selectable(selected = on, enabled = enabled, role = Role.RadioButton, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(7.dp)) }
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = if (on) Color(0xFFF2DBA8) else NInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * One rule, read aloud: "When I open Instagram, I wait 10 seconds." (design/unlure-rules-2026-12-08).
 * The sentence card shows what the person will see; under it the three things this phone really does
 * to an app (a wait, a daily limit, closed), the app and the length, all in view. Save writes the
 * same stores the older rule pages write.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleSentenceBody(state: HisnState, startApp: String?, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val apps = remember {
        runCatching { FeedHistories.feedApps(context, state) }.getOrDefault(emptySet())
            .map { it to appLabel(context, it) }.sortedBy { it.second.lowercase() }
    }
    // The route says where to start: "newrule:<package>" for an app, "newrule?limit" or "newrule?close" for a kind.
    val startKind = when (startApp) { "?limit" -> 1; "?close" -> 2; else -> 0 }
    val startPkg = startApp?.takeIf { it.startsWith(":") }?.drop(1)
    var verb by rememberSaveable { mutableIntStateOf(startKind) }
    var pkg by rememberSaveable { mutableStateOf(startPkg?.takeIf { p -> apps.any { it.first == p } } ?: apps.firstOrNull()?.first.orEmpty()) }
    var grows by rememberSaveable { mutableStateOf(OpenWaitStore.grows(context)) }
    val waitApps = remember { OpenWaitStore.apps(context) }
    var seconds by rememberSaveable { mutableIntStateOf(OpenWaitStore.seconds(context)) }
    var minutes by rememberSaveable { mutableIntStateOf(state.appLimit(pkg) ?: 30) }
    var picking by remember { mutableStateOf(false) }
    val usedToday by produceState(0L, pkg) {
        value = withContext(Dispatchers.IO) { runCatching { Usage.usedTodayMs(context, pkg) }.getOrDefault(0L) }
    }
    val usageOn = state.permissions["usage"] == true
    val serif = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal)

    if (apps.isEmpty()) {
        UnrotPage(back = stringResource(R.string.tab_protect), title = stringResource(R.string.rs_title),
            sub = stringResource(R.string.rs_no_apps), onBack = onBack,
            bottom = { UnrotGoldButton(stringResource(R.string.rs_choose_apps), Modifier.fillMaxWidth()) { onOpen("apps") } }) { }
        return
    }

    fun save() {
        // A wait or a limit on one more app than the free three is Plus; closing an app stays free.
        if (verb != 2 && !UnrotPlus.mayAddTimedRule(context, state, pkg)) { haptics.tap(); onOpen("plus_rule"); return }
        val ok = when (verb) {
            0 -> OpenWaitStore.save(context, waitApps + pkg, if (waitApps.isEmpty()) seconds else OpenWaitStore.seconds(context), if (waitApps.isEmpty()) grows else OpenWaitStore.grows(context))
            1 -> { state.setAppLimit(pkg, minutes); state.appLimit(pkg) == minutes }
            else -> { state.setAppBlocked(pkg, true); state.isAppBlocked(pkg) }
        }
        if (ok) {
            RulesChanged.intValue++
            haptics.confirm()
            Toast.makeText(context, R.string.rs_saved, Toast.LENGTH_SHORT).show()
            onBack()
        } else Toast.makeText(context, R.string.rs_refused, Toast.LENGTH_LONG).show()
    }

    val appName = apps.firstOrNull { it.first == pkg }?.second ?: pkg
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) {
    UnrotPage(back = stringResource(R.string.tab_protect), title = stringResource(R.string.rs_title), sub = null, onBack = onBack,
        bottom = {
            when {
                verb == 1 && !usageOn -> UnrotGoldButton(stringResource(R.string.yd_allow), Modifier.fillMaxWidth()) { state.openPermission("usage") }
                else -> UnrotGoldButton(stringResource(R.string.rs_save), Modifier.fillMaxWidth().coachTarget("rule-save")) { save() }
            }
            // Only what stands in the way is said under the button; what the rule does is in the card above.
            val need = when { verb == 1 && !usageOn -> R.string.rs_need_usage; !state.apps.on -> R.string.rs_need_watch; else -> null }
            if (need != null) Text(stringResource(need), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }) {
        // The rule as one sentence, and under it what the person will see.
        item(key = "sentence") {
            val shape = RoundedCornerShape(28.dp)
            val well = RoundedCornerShape(20.dp)
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().unrotFrame(shape, hero = true).clip(shape).background(scheme.surfaceContainer)
                .drawBehind { drawRect(Brush.verticalGradient(listOf(NGold.copy(alpha = .15f), Color.Transparent), endY = size.height * .6f)) }
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp).coachTarget("rule-sentence")) {
                val sentence = when (verb) {
                    0 -> stringResource(R.string.rb_wait_sentence, appName, seconds)
                    1 -> stringResource(R.string.rb_limit_sentence, appName, minutes)
                    else -> stringResource(R.string.rb_close_sentence, appName)
                }
                Text(goldWords(sentence, underline = true), style = serif.copy(fontSize = 27.sp, lineHeight = 34.sp), color = NInk,
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })
                Row(Modifier.padding(top = 14.dp).fillMaxWidth().clip(well).background(Color(0xFF0C0C0D)).border(1.dp, Color.White.copy(alpha = .08f), well)
                    .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val small = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.4.sp)
                    val strong = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    val quiet = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)
                    when (verb) {
                        0 -> {
                            // the breath itself, small: rings of gold with the seconds in the middle
                            val lift = breath()
                            Box(Modifier.size(64.dp).drawBehind {
                                val r = size.minDimension / 2f
                                drawCircle(NGold.copy(alpha = .06f), r); drawCircle(NGold.copy(alpha = .12f), r * (.72f + .04f * lift))
                                drawCircle(NGold.copy(alpha = .24f), r * (.52f + .04f * lift)); drawCircle(NGold.copy(alpha = .62f), r * .32f)
                            }, contentAlignment = Alignment.Center) {
                                Text(seconds.toString(), style = serif.copy(fontSize = 19.sp, lineHeight = 22.sp), color = Color(0xFF1C1404))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.rb_see).uppercase(), style = small, color = scheme.onSurfaceVariant)
                                Text(stringResource(R.string.rb_breath, seconds), style = strong, color = NInk, modifier = Modifier.padding(top = 2.dp))
                                Text(stringResource(R.string.rb_then_opens, appName), style = quiet, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        1 -> {
                            Image(painterResource(R.drawable.unrot_3d_hourglass), contentDescription = null, modifier = Modifier.size(58.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val limitMs = minutes * 60_000L
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.rb_today).uppercase(), style = small, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    if (usageOn) Text(stringResource(R.string.rn_used, Wins.short(usedToday), Wins.short(limitMs)), style = quiet, color = scheme.onSurfaceVariant)
                                }
                                val part = if (usageOn) grow((usedToday / limitMs.toFloat()).coerceIn(0f, 1f), 150) else 0f
                                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = .09f))) {
                                    Box(Modifier.fillMaxWidth(part.coerceAtLeast(.02f)).height(8.dp).clip(CircleShape)
                                        .background(Brush.horizontalGradient(if (part >= 1f) listOf(NEmber, Color(0xFFFFC9A0)) else listOf(Color(0xFFC59A4F), NGoldHi))))
                                }
                                Text(if (usageOn) stringResource(R.string.rb_left_then, Wins.short((limitMs - usedToday).coerceAtLeast(0L))) else stringResource(R.string.rs_note_limit),
                                    style = strong, color = NInk)
                            }
                        }
                        else -> {
                            Image(painterResource(R.drawable.unrot_3d_lock), contentDescription = null, modifier = Modifier.size(58.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.rb_see).uppercase(), style = small, color = scheme.onSurfaceVariant)
                                Text(stringResource(R.string.rb_stays_closed, appName), style = strong, color = NInk, modifier = Modifier.padding(top = 2.dp))
                                Text(stringResource(R.string.rs_note_close), style = quiet, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        // What it should do: the three things this phone really does to an app.
        item(key = "should") {
            RuleLabel(stringResource(R.string.rb_should))
            Row(Modifier.fillMaxWidth().coachTarget("rule-verb"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Triple(0, R.drawable.unrot_3d_pause, R.string.rb_wait), Triple(1, R.drawable.unrot_3d_hourglass, R.string.rb_limit),
                    Triple(2, R.drawable.unrot_3d_lock, R.string.rb_close)).forEach { (v, art, name) ->
                    BuilderChip(stringResource(name), verb == v, Modifier.weight(1f), leading = { Image(painterResource(art), contentDescription = null, modifier = Modifier.size(24.dp)) }) {
                        haptics.tap(); verb = v
                    }
                }
            }
        }
        // Which app: the chosen one, one more to switch to, and the whole list behind the plus.
        item(key = "for") {
            RuleLabel(stringResource(R.string.rb_for))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(pkg) + apps.map { it.first }.filter { it != pkg }.take(1)).forEach { p ->
                    BuilderChip(apps.firstOrNull { it.first == p }?.second ?: p, p == pkg, Modifier.weight(1f), leading = { AppIcon(p, size = 24.dp) }) {
                        haptics.tap(); pkg = p; minutes = state.appLimit(p) ?: minutes
                    }
                }
                val more = stringResource(R.string.rs_pick_app)
                BuilderChip("+", false, Modifier.width(52.dp).semantics { contentDescription = more }) { haptics.tap(); picking = true }
            }
        }
        // How long: stones, as on Focus. A wait is one setting for all the apps that wait, so it only changes with the first.
        if (verb == 0) item(key = "wait") {
            RuleLabel(stringResource(R.string.rb_wait))
            Row(Modifier.fillMaxWidth().alpha(if (waitApps.isEmpty()) 1f else .45f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WaitSeconds.forEach { s ->
                    BuilderChip(stringResource(R.string.rb_secs, s), seconds == s, Modifier.weight(1f), enabled = waitApps.isEmpty()) { haptics.tap(); seconds = s }
                }
            }
            if (waitApps.isEmpty()) {
                val shape = RoundedCornerShape(16.dp)
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(shape).background(scheme.surfaceContainer).border(1.dp, Color.White.copy(alpha = .08f), shape)
                    .toggleable(value = grows, role = Role.Switch) { haptics.toggle(it); grows = it }.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.rb_grows), style = MaterialTheme.typography.titleSmall, color = NInk, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = grows, onCheckedChange = null)
                }
            } else Text(stringResource(R.string.rb_shared), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        }
        if (verb == 1) item(key = "limit") {
            RuleLabel(stringResource(R.string.rb_a_day))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LimitMinutes.forEach { m ->
                    BuilderChip(stringResource(R.string.rb_mins, m), minutes == m, Modifier.weight(1f)) { haptics.tap(); minutes = m }
                }
            }
        }
        if (verb == 2) item(key = "hours") {
            Text(stringResource(R.string.rs_hours), style = MaterialTheme.typography.labelLarge, color = NGold,
                modifier = Modifier.padding(top = 14.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onOpen("schedule") }.padding(vertical = 8.dp, horizontal = 4.dp))
        }
    }
    }

    if (picking) GlassSheet(onDismiss = { picking = false }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 16.dp)
            .verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.rs_pick_app), style = MaterialTheme.typography.headlineSmall.storySerif(), color = NInk,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp).semantics { heading() })
            apps.forEach { (p, name) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .then(if (p == pkg) Modifier.background(NGold.copy(alpha = .10f)) else Modifier)
                    .selectable(selected = p == pkg, role = Role.RadioButton) { haptics.tap(); pkg = p; minutes = state.appLimit(p) ?: minutes; picking = false }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AppIcon(p, size = 36.dp)
                    Text(name, style = MaterialTheme.typography.titleMedium, color = if (p == pkg) NGoldHi else NInk, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ───────────────────────── Close your glass ─────────────────────────

private const val IDEAS_PREFS = "unrot-ideas"

/**
 * Setup as one page. The first time, three short questions come first, each answered by a button
 * in the person's own voice; then the three panes as switches with the reason under each, the
 * arcs above filling gold, and one gold button whose words follow how far the person is.
 */
@Composable
private fun CloseGlassBody(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val prefs = remember { context.getSharedPreferences(IDEAS_PREFS, android.content.Context.MODE_PRIVATE) }
    val panes = unrotShieldPanes(state, onOpen).filter { !it.support }
    val closed = panes.count { it.on }
    var question by rememberSaveable { mutableIntStateOf(if (prefs.getBoolean("asked", false) || closed > 0) 3 else 0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { state.refreshAll(); onPauseOrDispose { } }

    if (question < 3) {
        val yes = listOf(R.string.cg_q1_yes, R.string.cg_q2_yes, R.string.cg_q3_yes)[question]
        androidx.activity.compose.BackHandler { if (question > 0) question-- else onBack() }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        Box(Modifier.weight(1f).height(4.dp).clip(CircleShape)
                            .background(if (i <= question) NGold else Color.White.copy(alpha = .12f)))
                    }
                }
                AnimatedContent(targetState = question, modifier = Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
                    (slideInVertically(tween(420)) { it / 8 } + fadeIn(tween(420))) togetherWith fadeOut(tween(160))
                }, label = "question") { at ->
                    val (icon, title, body) = listOf(
                        Triple(R.drawable.unrot_3d_hourglass, R.string.cg_q1, R.string.cg_q1_body),
                        Triple(R.drawable.unrot_3d_mobile, R.string.cg_q2, R.string.cg_q2_body),
                        Triple(R.drawable.unrot_3d_shield, R.string.cg_q3, R.string.cg_q3_body)
                    )[at.coerceIn(0, 2)]
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        val lift = breath()
                        Box(Modifier.size(240.dp).drawBehind {
                            drawCircle(Brush.radialGradient(listOf((if (at == 2) NGold else NEmber).copy(alpha = .26f + .08f * lift), Color.Transparent)))
                        }, contentAlignment = Alignment.Center) {
                            Image(painterResource(icon), contentDescription = null,
                                modifier = Modifier.size(150.dp).graphicsLayer { translationY = -8.dp.toPx() * lift })
                        }
                        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 29.sp, lineHeight = 36.sp),
                            color = NInk, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp).semantics { heading() })
                        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 23.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                    }
                }
                UnrotGoldButton(stringResource(yes), Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
                    haptics.confirm()
                    if (question == 2) prefs.edit().putBoolean("asked", true).apply()
                    question++
                }
            }
        }
        return
    }

    val usageOn = state.permissions["usage"] == true
    val whys = mapOf("apps" to R.string.cg_why_apps, "sites" to R.string.cg_why_sites, "words" to R.string.cg_why_words)
    val nextPane = panes.firstOrNull { !it.on }
    val all = nextPane == null
    UnrotPage(
        back = stringResource(R.string.tab_today),
        title = stringResource(if (all) R.string.cg_title_done else R.string.cg_title),
        sub = stringResource(R.string.cg_sub), onBack = onBack,
        bottom = {
            UnrotGoldButton(
                stringResource(when { nextPane?.busy == true -> nextPane.issue ?: R.string.health_running; all && usageOn -> R.string.cg_done_day; all -> R.string.cg_done; closed > 0 -> R.string.cg_next; else -> R.string.cg_first }),
                Modifier.fillMaxWidth(), enabled = nextPane?.busy != true
            ) {
                haptics.confirm()
                when {
                    all && usageOn && !PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.YOUR_DAY) -> onOpen("yourday")
                    all -> onBack()
                    else -> nextPane?.fix?.invoke()
                }
            }
            Text(stringResource(R.string.cg_private), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    ) {
        item(key = "arcs") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                panes.forEach { p ->
                    val lit = grow(if (p.on) 1f else 0f)
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(NEmber.copy(alpha = .25f))) {
                        Box(Modifier.fillMaxWidth(lit).height(5.dp).background(Brush.horizontalGradient(listOf(Color(0xFFC59A4F), NGoldHi))))
                    }
                }
            }
        }
        panes.forEachIndexed { i, p ->
            item(key = "pane-${p.key}") {
                SwitchRow(i, p.icon, stringResource(p.title), stringResource(p.issue ?: whys[p.key] ?: p.offReason), p.on) { on ->
                    haptics.toggle(on); if (on) p.fix() else p.toggle?.invoke(false)
                }
            }
        }
        item(key = "also") {
            Text(stringResource(R.string.cg_also), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 2.dp))
        }
        item(key = "usage") {
            SwitchRow(3, R.drawable.unrot_3d_chart, stringResource(R.string.cg_usage), stringResource(R.string.cg_usage_why), usageOn) {
                haptics.tap(); state.openPermission("usage")
            }
        }
    }
}

/** A switch with its reason under it; the row lights gold when the switch is on. */
@Composable
private fun SwitchRow(index: Int, icon: Int, title: String, why: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val lit = grow(if (on) 1f else 0f)
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.2f) }) }
    Column(
        Modifier.padding(top = 10.dp).fillMaxWidth().riseIn(index)
            .then(if (on) Modifier.border(1.4.dp, NGold.copy(alpha = .5f * lit), shape) else Modifier.unrotFrame(shape))
            .clip(shape).background(cardBrush())
            .clickable(role = Role.Switch) { onChange(!on) }.padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(icon), contentDescription = null, colorFilter = if (on) null else grey,
                modifier = Modifier.size(36.dp).alpha(.6f + .4f * lit))
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            UnrotSwitch(on = on, onChange = onChange)
        }
        Text(why, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 48.dp, end = 6.dp))
    }
}

// ───────────────────────── This is your day ─────────────────────────

private class DayPicture(
    val feedMs: Long, val restMs: Long, val feedHours: LongArray, val restHours: LongArray,
    val top: List<AppDayUse>, val yesterdayFeedMs: Long?
)

private fun spread(sessions: List<UseSession>, pick: (UseSession) -> Boolean): LongArray {
    val hours = LongArray(24)
    sessions.filter(pick).forEach { s ->
        var minute = s.startMinute; var left = s.ms
        while (left > 0 && minute < 1440) {
            val inHour = minOf(left, (60 - minute % 60) * 60_000L)
            hours[minute / 60] += inHour; left -= inHour; minute += 60 - minute % 60
        }
    }
    return hours
}

/** Today from Android's own record: feeds against everything else, hour by hour, and what pulled most. */
@Composable
private fun YourDayBody(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; state.refreshAll(); onPauseOrDispose { } }
    val usageOn = state.permissions["usage"] == true
    var loaded by remember { mutableStateOf(false) }
    val picture by produceState<DayPicture?>(null, tick, usageOn) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val today = DayUsages.read(context, LocalDate.now()) ?: return@runCatching null
                val feeds = FeedHistories.feedApps(context, state)
                val feedMs = today.apps.filter { it.pkg in feeds }.sumOf { it.ms }
                val before = DayUsages.read(context, LocalDate.now().minusDays(1))
                DayPicture(
                    feedMs, (today.totalMs - feedMs).coerceAtLeast(0L),
                    spread(today.sessions) { it.pkg in feeds }, spread(today.sessions) { it.pkg !in feeds },
                    today.apps.filter { it.pkg in feeds && it.ms >= 60_000L }.sortedByDescending { it.ms }.take(3),
                    before?.takeIf { it.totalMs > 0L }?.apps?.filter { it.pkg in feeds }?.sumOf { it.ms }
                )
            }.getOrNull()
        }
        loaded = true
    }
    val p = picture
    val topApp = p?.top?.firstOrNull()
    UnrotPage(
        back = stringResource(R.string.tab_forest), title = stringResource(R.string.yd_title),
        sub = stringResource(if (usageOn) R.string.yd_sub else R.string.yd_no_access), onBack = onBack,
        bottom = when {
            !usageOn -> ({ UnrotGoldButton(stringResource(R.string.yd_allow), Modifier.fillMaxWidth()) { state.openPermission("usage") } })
            topApp != null -> ({
                UnrotGoldButton(stringResource(R.string.yd_rule_for, appLabel(context, topApp.pkg)), Modifier.fillMaxWidth()) { onOpen("newrule:" + topApp.pkg) }
            })
            else -> null
        }
    ) {
        if (usageOn && p == null && loaded) item(key = "none") {
            Text(stringResource(R.string.yd_empty), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 18.dp))
        }
        if (!usageOn || p == null) return@UnrotPage
        item(key = "tiles") {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DayTile(NEmber, stringResource(R.string.yd_feeds), p.feedMs)
                DayTile(Color(0xFF6A6A72), stringResource(R.string.yd_rest), p.restMs)
            }
        }
        item(key = "hours") {
            val peak = p.feedHours.indices.maxByOrNull { p.feedHours[it] }?.takeIf { p.feedHours[it] >= 60_000L }
            val shape = RoundedCornerShape(24.dp)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().unrotFrame(shape).clip(shape).background(cardBrush()).padding(16.dp)) {
                Text(stringResource(R.string.yd_hours), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp))
                Text(if (peak != null) stringResource(R.string.yd_hours_feed, setupHour(peak)) else stringResource(R.string.yd_hours_none),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val up = grow(1f, 200)
                val most = (0 until 24).maxOf { p.feedHours[it] + p.restHours[it] }.coerceAtLeast(60_000L).toFloat()
                Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(120.dp).drawBehind {
                    val slot = size.width / 24f; val w = slot * .72f; val r = CornerRadius(3.dp.toPx())
                    for (h in 0 until 24) {
                        val x = (if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) 23 - h else h) * slot + (slot - w) / 2
                        val rest = p.restHours[h] / most * size.height * up; val feed = p.feedHours[h] / most * size.height * up
                        if (rest > 0f) drawRoundRect(Color(0xFF3A3A40), Offset(x, size.height - rest), Size(w, rest), r)
                        if (feed > 0f) {
                            val y = size.height - rest - 2.dp.toPx() - feed
                            drawRoundRect(NEmber.copy(alpha = .30f), Offset(x - 2.dp.toPx(), y - 2.dp.toPx()), Size(w + 4.dp.toPx(), feed + 4.dp.toPx()), CornerRadius(5.dp.toPx()))
                            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFC9A0), NEmber), startY = y, endY = y + feed), Offset(x, y), Size(w, feed), r)
                        }
                        if (rest <= 0f && feed <= 0f) drawRoundRect(Color.White.copy(alpha = .06f), Offset(x, size.height - 2.dp.toPx()), Size(w, 2.dp.toPx()), r)
                    }
                })
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("0", "6", "12", "18", "24").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f)) }
                }
            }
        }
        if (p.top.isNotEmpty()) item(key = "pulled") {
            val shape = RoundedCornerShape(24.dp)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().unrotFrame(shape).clip(shape).background(cardBrush()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.yd_pulled), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp))
                val longest = p.top.first().ms.coerceAtLeast(1L).toFloat()
                p.top.forEachIndexed { i, a ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppIcon(a.pkg, size = 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(appLabel(context, a.pkg), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(Modifier.padding(top = 7.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .09f))) {
                                Box(Modifier.fillMaxWidth(grow(a.ms / longest, 300 + i * 120).coerceAtLeast(.03f)).height(4.dp).clip(CircleShape)
                                    .background(Brush.horizontalGradient(listOf(NEmber, Color(0xFFFFC9A0)))))
                            }
                        }
                        Text(Wins.short(a.ms), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item(key = "compare") {
            val y = p.yesterdayFeedMs
            Text(
                when {
                    p.feedMs + p.restMs <= 0L -> stringResource(R.string.yd_empty)
                    y == null -> stringResource(R.string.yd_first)
                    kotlin.math.abs(y - p.feedMs) < 60_000L -> stringResource(R.string.yd_yesterday_same)
                    y >= p.feedMs -> stringResource(R.string.yd_yesterday_less, Wins.short(y - p.feedMs))
                    else -> stringResource(R.string.yd_yesterday_more, Wins.short(p.feedMs - y))
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 14.dp)
            )
        }
    }
}

@Composable
private fun RowScope.DayTile(dot: Color, label: String, ms: Long) {
    val shape = RoundedCornerShape(22.dp)
    val minutes = countUp(ms / 60_000L)
    Column(Modifier.weight(1f).unrotFrame(shape).clip(shape).background(cardBrush()).padding(15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(9.dp).background(dot, CircleShape))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            val big = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 34.sp, fontWeight = FontWeight.Normal)
            val unit = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (minutes >= 60) { Text("${minutes / 60}", style = big); Text(lang("h", "Std."), style = unit, modifier = Modifier.padding(start = 2.dp, end = 6.dp, bottom = 5.dp)) }
            Text("${minutes % 60}", style = big); Text(lang("m", "Min."), style = unit, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
        }
    }
}

/** The row on Progress that opens today's page. */
@Composable
internal fun UnrotYourDayRow(onClick: () -> Unit) {
    val context = LocalContext.current
    val locked = remember(UnrotPlus.version.intValue) { PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.YOUR_DAY) }
    Box {
        UnrotRow(R.drawable.unrot_3d_chart, stringResource(R.string.yd_title), stringResource(R.string.yd_open), onClick = onClick)
        if (locked) PlusKeyBadge(Modifier.align(Alignment.CenterEnd).padding(end = 44.dp))
    }
}

// These pages are painted for the Onyx room (light inks, lit cards), so they keep it when the phone is in light mode.

@Composable
internal fun UnrotSeedBoxPage(state: HisnState, onBack: () -> Unit) = UnrotNight { UnrotSeedBoxPremium(state, onBack) }

@Composable
internal fun UnrotRuleSentencePage(state: HisnState, startApp: String?, onBack: () -> Unit, onOpen: (String) -> Unit) =
    UnrotNight { RuleSentenceBody(state, startApp, onBack, onOpen) }

@Composable
internal fun UnrotCloseGlassPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) =
    UnrotNight { CloseGlassBody(state, onBack, onOpen) }

@Composable
internal fun UnrotYourDayPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) =
    UnrotNight { YourDayBody(state, onBack, onOpen) }
