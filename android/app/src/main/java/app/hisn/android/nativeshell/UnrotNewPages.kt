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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
@Composable
private fun GoldWord(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    AnimatedContent(targetState = text, transitionSpec = {
        (slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(260))) togetherWith fadeOut(tween(120))
    }, label = "word") { t ->
        Text(
            t, style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal),
            color = if (enabled) NGoldHi else NInk, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = (if (enabled) Modifier.clip(shape).background(NGold.copy(alpha = .11f)).border(1.dp, NGold.copy(alpha = .38f), shape)
                .clickable(role = Role.Button, onClick = onClick) else Modifier).padding(horizontal = 10.dp, vertical = 2.dp)
        )
    }
}

/**
 * One rule, read aloud: "I want to pause before Instagram for 10 seconds." The verb is one of the
 * three things this phone really does to an app (a wait, a daily limit, closed), and Save writes
 * the same stores the older rule pages write.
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
    var verb by rememberSaveable { mutableIntStateOf(0) }
    var pkg by rememberSaveable { mutableStateOf(startApp?.takeIf { p -> apps.any { it.first == p } } ?: apps.firstOrNull()?.first.orEmpty()) }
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
            0 -> OpenWaitStore.save(context, waitApps + pkg, if (waitApps.isEmpty()) seconds else OpenWaitStore.seconds(context), OpenWaitStore.grows(context))
            1 -> { state.setAppLimit(pkg, minutes); state.appLimit(pkg) == minutes }
            else -> { state.setAppBlocked(pkg, true); state.isAppBlocked(pkg) }
        }
        if (ok) {
            haptics.confirm()
            Toast.makeText(context, R.string.rs_saved, Toast.LENGTH_SHORT).show()
            onBack()
        } else Toast.makeText(context, R.string.rs_refused, Toast.LENGTH_LONG).show()
    }

    Box(Modifier.fillMaxSize()) {
    UnrotPage(back = stringResource(R.string.tab_protect), title = stringResource(R.string.rs_title),
        sub = stringResource(R.string.rs_sub), onBack = onBack,
        bottom = {
            when {
                verb == 1 && !usageOn -> UnrotGoldButton(stringResource(R.string.yd_allow), Modifier.fillMaxWidth()) { state.openPermission("usage") }
                else -> UnrotGoldButton(stringResource(R.string.rs_save), Modifier.fillMaxWidth().coachTarget("rule-save")) { save() }
            }
            Text(
                stringResource(when { verb == 1 && !usageOn -> R.string.rs_need_usage; !state.apps.on -> R.string.rs_need_watch
                    verb == 0 -> R.string.rs_note_pause; verb == 1 -> R.string.rs_note_limit; else -> R.string.rs_note_close }),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }) {
        item(key = "sentence") {
            FlowRow(Modifier.fillMaxWidth().padding(top = 22.dp).coachTarget("rule-sentence"), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.rs_start), style = serif, color = NInk, modifier = Modifier.padding(vertical = 2.dp))
                Box(Modifier.coachTarget("rule-verb")) {
                    GoldWord(stringResource(when (verb) { 0 -> R.string.rs_pause; 1 -> R.string.rs_limit; else -> R.string.rs_close })) {
                        haptics.tap(); verb = (verb + 1) % 3
                    }
                }
                GoldWord(apps.firstOrNull { it.first == pkg }?.second ?: pkg) { haptics.tap(); picking = true }
                when (verb) {
                    0 -> GoldWord(stringResource(R.string.rs_for_seconds, seconds), enabled = waitApps.isEmpty()) {
                        haptics.tap(); seconds = WaitSeconds[(WaitSeconds.indexOf(seconds).coerceAtLeast(0) + 1) % WaitSeconds.size]
                    }
                    1 -> GoldWord(stringResource(R.string.rs_to_minutes, minutes)) {
                        haptics.tap(); minutes = LimitMinutes[(LimitMinutes.indexOf(minutes).coerceAtLeast(0) + 1) % LimitMinutes.size]
                    }
                    else -> GoldWord(stringResource(R.string.rs_all_day), enabled = false) { }
                }
                Text(".", style = serif, color = NInk)
            }
        }
        // What the rule does to today, from this phone's own count.
        if (verb == 1 && usageOn) item(key = "preview") {
            val part = grow((usedToday / (minutes * 60_000f)).coerceIn(0f, 1f), 150)
            Column(Modifier.padding(top = 26.dp)) {
                Text(stringResource(R.string.rs_used_today, Wins.short(usedToday), Wins.short(minutes * 60_000L)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f))) {
                    Box(Modifier.fillMaxWidth(part.coerceAtLeast(.02f)).height(10.dp).clip(CircleShape)
                        .background(Brush.horizontalGradient(if (part >= 1f) listOf(NEmber, Color(0xFFFFC9A0)) else listOf(Color(0xFFC59A4F), NGoldHi))))
                }
            }
        }
        if (verb == 2) item(key = "hours") {
            Text(stringResource(R.string.rs_hours), style = MaterialTheme.typography.labelLarge, color = NGold,
                modifier = Modifier.padding(top = 20.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onOpen("schedule") }.padding(vertical = 8.dp))
        }
    }

    if (!picking) UnrotCoach("new-rule", listOf(CoachHint("rule-verb", R.string.co_word_t, R.string.co_word_b)))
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
    val all = closed == panes.size
    UnrotPage(
        back = stringResource(R.string.tab_today),
        title = stringResource(if (all) R.string.cg_title_done else R.string.cg_title),
        sub = stringResource(R.string.cg_sub), onBack = onBack,
        bottom = {
            UnrotGoldButton(
                stringResource(when { all && usageOn -> R.string.cg_done_day; all -> R.string.cg_done; closed > 0 -> R.string.cg_next; else -> R.string.cg_first }),
                Modifier.fillMaxWidth()
            ) {
                haptics.confirm()
                when {
                    all && usageOn -> onOpen("yourday")
                    all -> onBack()
                    else -> panes.first { !it.on }.fix()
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
                SwitchRow(i, p.icon, stringResource(p.title), stringResource(whys[p.key] ?: p.offReason), p.on) { on ->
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
            if (minutes >= 60) { Text("${minutes / 60}", style = big); Text("h", style = unit, modifier = Modifier.padding(start = 2.dp, end = 6.dp, bottom = 5.dp)) }
            Text("${minutes % 60}", style = big); Text("m", style = unit, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
        }
    }
}

/** The row on Progress that opens today's page. */
@Composable
internal fun UnrotYourDayRow(onClick: () -> Unit) {
    UnrotRow(R.drawable.unrot_3d_chart, stringResource(R.string.yd_title), stringResource(R.string.yd_open), onClick = onClick)
}

// These pages are painted for the Onyx room (light inks, lit cards), so they keep it when the phone is in light mode.

@Composable
internal fun UnrotSeedBoxPage(state: HisnState, onBack: () -> Unit) = UnrotNight { TreeSeedBoxBody(state, onBack) }

@Composable
internal fun UnrotRuleSentencePage(state: HisnState, startApp: String?, onBack: () -> Unit, onOpen: (String) -> Unit) =
    UnrotNight { RuleSentenceBody(state, startApp, onBack, onOpen) }

@Composable
internal fun UnrotCloseGlassPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) =
    UnrotNight { CloseGlassBody(state, onBack, onOpen) }

@Composable
internal fun UnrotYourDayPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) =
    UnrotNight { YourDayBody(state, onBack, onOpen) }
