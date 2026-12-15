package app.hisn.android.nativeshell

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.contentDescription
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
import app.hisn.android.FocusSession
import app.hisn.android.OpenWaitStore
import app.hisn.android.R

/*
 * Unrot's Rules, as the phone prototype draws it (design/unrot-phone-prototype-2026-11-24):
 * what runs now, what starts later, and ideas. Each of today's tools shows as one rule with its
 * live state, the apps it covers and a gold line for how much is used, and opens its own editor.
 * The Mac's full rule book (any number of rules, Gentle/Firm/Locked, never-closed) is not on the
 * phones yet, so nothing here pretends to be it. Unrot only.
 */

/** One rule as the list shows it. */
private class RuleLine(
    val key: String,
    val icon: Int,
    val title: String,
    /** The live state in two or three words: "8 min left", "10 s pause", "Closed". */
    val chip: String,
    val detail: String,
    val apps: List<String>,
    /** 0..1 of a limit or window used, or null for no line. */
    val used: Float?,
    /** Quiet hours read in night blue, not gold. */
    val night: Boolean = false,
    val onClick: () -> Unit
)

private val NightBlue = Color(0xFF8F93E6)

/** Bumped whenever a rule is saved elsewhere in the app, so the list reads its stores again. */
internal val RulesChanged = mutableIntStateOf(0)

/**
 * Protect's second half, "Your feeds" (design/unlure-rules-2026-12-08): today as a clock ring with
 * the feed time beside it, an amber note while app detection is off, the first rule already written
 * while there is none, the rules on now and later today (quiet hours is one of them), Focus now and
 * New rule, then what to try next. [goldTaken]: Protect's one gold button is "Fix it now" above, so
 * nothing here is gold while it shows. Returned as list items so Protect can put it under the adult
 * protection.
 */
@Composable
internal fun unrotRulesSection(state: HisnState, onOpen: (String) -> Unit, onFocus: () -> Unit, goldTaken: Boolean = false): LazyListScope.() -> Unit {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var tick by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    // A rule saved on the builder page shows here at once, not at the next half-minute.
    val changed = RulesChanged.intValue
    androidx.compose.runtime.LaunchedEffect(changed) { if (changed > 0) tick++ }
    val now = remember(tick) { System.currentTimeMillis() }

    // Usage and the feed-app scan (which reads installed apps) both run off the main thread.
    val usageFeeds by produceState<Pair<Map<String, Long>?, Set<String>>?>(null, tick) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val usage = runCatching { if (Usage.hasAccess(context)) Usage.usedTodayAll(context) else null }.getOrNull()
            val feeds = runCatching { FeedHistories.feedApps(context, state) }.getOrDefault(emptySet())
            usage to feeds
        }
    }
    val usageNow = usageFeeds?.first
    val feedApps = usageFeeds?.second ?: emptySet()
    val feedToday = usageNow?.filterKeys { it in feedApps }?.values?.sum()
    val pauses = remember(tick) { app.hisn.android.PauseCount.today(context) }

    val focusUntil = remember(tick) { FocusSession.until(context) }
    val focusApps = remember(tick) { FocusSession.apps(context) }
    val waitApps = remember(tick, state.blockedApps.size) { OpenWaitStore.apps(context) }
    val waitSeconds = remember(tick) { OpenWaitStore.seconds(context) }
    val waitGrows = remember(tick) { OpenWaitStore.grows(context) }
    val schedule = state.appSchedule
    val quietNow = remember(schedule, tick) {
        val t = java.time.LocalDateTime.now()
        schedule.enabled && runCatching { schedule.activeAt(t.hour * 60 + t.minute, t.dayOfWeek) }.getOrDefault(false)
    }
    // How long until quiet hours start, for the chip: "In 9 h 20".
    val quietIn = remember(schedule, tick) {
        var t = java.time.LocalDateTime.now(); var step = 0
        fun on(x: java.time.LocalDateTime) = runCatching { schedule.activeAt(x.hour * 60 + x.minute, x.dayOfWeek) }.getOrDefault(false)
        while (schedule.enabled && !on(t) && step < 7 * 288) { t = t.plusMinutes(5); step++ }
        if (step in 1 until 7 * 288) step * 5 * 60_000L else null
    }
    var askFeedsOff by remember { mutableStateOf(false) }
    if (askFeedsOff) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askFeedsOff = false },
        title = { Text(stringResource(R.string.ur_feeds_off_title)) },
        text = { Text(stringResource(R.string.ur_feeds_off_body)) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { askFeedsOff = false; state.shortVideos.set(false) }) {
            Text(stringResource(R.string.ur_feeds_off_yes)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { askFeedsOff = false }) {
            Text(stringResource(R.string.ur_feeds_off_keep)) } }
    )
    fun hm(minute: Int) = clockWords(context, minute)

    val nowRules = mutableListOf<RuleLine>()
    val upcoming = mutableListOf<RuleLine>()
    if (focusUntil > now) {
        nowRules += RuleLine("focus", R.drawable.unrot_3d_target, stringResource(R.string.rl_focus),
            stringResource(R.string.ur_pill_focusing),
            stringResource(R.string.fxt_focus_body, Wins.short(focusUntil - now), pluralStringResource(R.plurals.fxt_apps_closed, focusApps.size, focusApps.size)),
            focusApps.toList(), null, onClick = onFocus)
    }
    if (state.limit.on && state.appLimits.isNotEmpty()) {
        val limits = state.appLimits.toMap()
        val usedShare = usageNow?.let { used ->
            limits.maxOfOrNull { (pkg, min) -> ((used[pkg] ?: 0L).toFloat() / (min * 60_000f)).coerceIn(0f, 1f) }
        }
        // The app closest to its limit decides the chip: "8 m left".
        val left = usageNow?.let { used -> limits.minOfOrNull { (pkg, min) -> (min * 60_000L - (used[pkg] ?: 0L)).coerceAtLeast(0L) } }
        val one = limits.entries.singleOrNull()
        nowRules += RuleLine("limits", R.drawable.unrot_3d_hourglass,
            one?.let { stringResource(R.string.rl_limit_one, appLabel(context, it.key), it.value) } ?: pluralStringResource(R.plurals.rl_limit_many, limits.size, limits.size),
            if (left != null) stringResource(R.string.rn_left, Wins.short(left)) else stringResource(R.string.ur_pill_limiting),
            if (one != null && usageNow != null) stringResource(R.string.rn_used, Wins.short(usageNow[one.key] ?: 0L), Wins.short(one.value * 60_000L))
                else limitLive(limits) ?: pluralStringResource(R.plurals.ur_always_body, limits.size, limits.size),
            limits.keys.toList(), usedShare) { onOpen("limit") }
    }
    if (waitApps.isNotEmpty()) {
        nowRules += RuleLine("wait", R.drawable.unrot_3d_pause,
            waitApps.singleOrNull()?.let { stringResource(R.string.rl_wait_one, appLabel(context, it)) } ?: pluralStringResource(R.plurals.rl_wait_many, waitApps.size, waitApps.size),
            stringResource(R.string.rn_pause_chip, waitSeconds),
            stringResource(if (waitGrows) R.string.rn_grows else R.string.rn_each),
            waitApps.toList(), null) {
            context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
        }
    }
    if (state.shortVideos.on) {
        nowRules += RuleLine("feeds", R.drawable.unrot_3d_mobile, stringResource(R.string.rl_feeds),
            stringResource(R.string.ur_pill_on), stringResource(R.string.ur_feeds_body), emptyList(), null) {
            haptics.tap(); askFeedsOff = true
        }
    }
    if (state.blockedApps.isNotEmpty()) {
        nowRules += RuleLine("always", R.drawable.unrot_3d_lock,
            state.blockedApps.singleOrNull()?.let { stringResource(R.string.rl_closed_one, appLabel(context, it)) } ?: pluralStringResource(R.plurals.rl_closed_many, state.blockedApps.size, state.blockedApps.size),
            stringResource(R.string.ur_pill_closed), stringResource(R.string.rn_always),
            state.blockedApps.toList(), null) { onOpen("lists") }
    }
    // Quiet hours is a rule like the others: on now, or later today.
    if (schedule.enabled) {
        val line = RuleLine("quiet", R.drawable.unrot_3d_moon,
            stringResource(R.string.rn_quiet_rule, hm(schedule.startMinute), hm(schedule.endMinute)),
            when {
                quietNow -> stringResource(R.string.rn_on_now)
                quietIn != null -> stringResource(R.string.rn_in, Wins.short(quietIn))
                else -> stringResource(R.string.ur_pill_on)
            },
            stringResource(R.string.unr_quiet_body), emptyList(), null, night = true) { haptics.tap(); onOpen("schedule") }
        if (quietNow) nowRules += line else upcoming += line
    }
    // Today's quiet hours as runs of the day, read from the schedule itself so a night that wraps midnight is right.
    val quietRuns = remember(schedule, tick) {
        val day = java.time.LocalDate.now().dayOfWeek
        val probe = if (schedule.enabled) schedule else null
        val runs = mutableListOf<Pair<Float, Float>>(); var start = -1
        for (q in 0..96) {
            val on = q < 96 && probe != null && runCatching { probe.activeAt(q * 15, day) }.getOrDefault(false)
            if (on && start < 0) start = q
            if (!on && start >= 0) { runs += (start / 96f) to (q / 96f); start = -1 }
        }
        runs.toList()
    }
    val ruleCount = nowRules.size + upcoming.size
    val noRules = ruleCount == 0
    val setupSteps = unrotSetupSteps(state)
    var guide by remember { mutableStateOf(false) }
    if (guide) UnrotSetupSheet(key = SetupStepKey.Watch, number = setupSteps.indexOfFirst { it.key == SetupStepKey.Watch } + 1,
        total = setupSteps.size, state = state, onDismiss = { guide = false })
    return {
        item(key = "feeds-h") { EnterRise(0) { SectionTitle(stringResource(R.string.up_feeds)) } }
        // Today as a clock: quiet hours in night blue, a running Focus in gold, a white dot for now.
        item(key = "day") { EnterRise(1) {
            val clock = java.time.LocalTime.now()
            val minute = clock.hour * 60 + clock.minute
            val focusRun = if (focusUntil > now) {
                val from = minute / 1440f
                from to (from + (focusUntil - now) / 86_400_000f).coerceAtMost(1f)
            } else null
            val rules = TodayStat(ruleCount.toString(), stringResource(if (noRules) R.string.rn_rules_yet else R.string.rn_rules_on))
            val paused = TodayStat(pauses.toString(), stringResource(R.string.rn_pauses))
            val quiet = when {
                quietNow -> TodayStat(stringResource(R.string.ur_pill_on), stringResource(R.string.up_quiet))
                quietIn != null -> TodayStat(Wins.short(quietIn), stringResource(R.string.rn_until_quiet))
                else -> null
            }
            // With usage access the big number is today's feed time; without it, today's pauses.
            if (feedToday != null) TodayCard(quietRuns, focusRun, minute, Wins.short(feedToday), stringResource(R.string.rn_in_feeds),
                warm = noRules && feedToday >= 30 * 60_000L, stats = listOf(if (noRules) rules else paused, quiet ?: if (noRules) paused else rules))
            else TodayCard(quietRuns, focusRun, minute, pauses.toString(), stringResource(R.string.rn_pauses_today),
                warm = false, stats = listOf(rules, quiet ?: TodayStat(feedApps.size.toString(), stringResource(R.string.rn_feed_apps))))
        } }
        // The feed rules close apps only while Unlure can see which app is open: said here, in amber.
        if (!state.apps.on) item(key = "access") { EnterRise(1) {
            Box(Modifier.padding(top = 12.dp)) {
                UnrotRow(R.drawable.unrot_3d_eye, stringResource(R.string.bo_access), stringResource(R.string.bo_access_body), warn = true) {
                    haptics.tap()
                    if (setupSteps.any { it.key == SetupStepKey.Watch && !it.done }) guide = true else state.apps.set(true)
                }
            }
        } }
        // With no rule yet, one rule already written (design/unrot-premium-2026-11-26-core/day1.html).
        if (noRules) item(key = "rec") { EnterRise(2) {
            val top = remember(usageFeeds) {
                usageNow?.filterKeys { it in feedApps }?.maxByOrNull { it.value }?.takeIf { it.value >= 60_000L }?.key
            }
            RecRule(
                sentence = if (top != null) stringResource(R.string.ur_rec_sentence_app, appLabel(context, top), waitSeconds)
                    else stringResource(R.string.ur_rec_sentence_any, waitSeconds),
                gold = !goldTaken,
                modifier = Modifier.padding(top = 12.dp)
            ) { haptics.nav(); onOpen(if (top != null) "newrule:$top" else "newrule") }
        } }
        if (nowRules.isNotEmpty()) item(key = "now-h") { EnterRise(3) {
            RuleLabel(stringResource(R.string.rn_on_now), pluralStringResource(R.plurals.rn_rules, nowRules.size, nowRules.size))
        } }
        items(nowRules, key = { "now-" + it.key }) { RuleCard(it) }
        if (upcoming.isNotEmpty()) {
            item(key = "up-h") { EnterRise(4) { RuleLabel(stringResource(R.string.rn_later)) } }
            items(upcoming, key = { "up-" + it.key }) { RuleCard(it) }
        }
        // Focus is stone; New rule is the section's one gold button, unless the written rule or "Fix it now" holds it.
        item(key = "ideas-tiles") { EnterRise(0) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                RuleAction(stringResource(R.string.ur_focus_now), focus = true, lit = false, Modifier.weight(1f)) { haptics.nav(); onFocus() }
                RuleAction(stringResource(R.string.ur_new_rule), focus = false, lit = !noRules && !goldTaken, Modifier.weight(1f)) { haptics.nav(); onOpen("newrule") }
            }
        } }
        item(key = "ideas-h") { EnterRise(5) { RuleLabel(stringResource(if (noRules) R.string.rn_start_from else R.string.rn_try)) } }
        item(key = "ideas-grid") { EnterRise(0) {
            val ideas = buildList<IdeaSpec> {
                if (!schedule.enabled) add(IdeaSpec(R.drawable.unrot_3d_moon, R.string.up_quiet, "sleep") { onOpen("schedule") })
                if (!state.shortVideos.on) add(IdeaSpec(R.drawable.unrot_3d_mobile, R.string.ur_idea_feeds, "less") { haptics.toggle(true); state.shortVideos.set(true) })
                if (waitApps.isEmpty()) add(IdeaSpec(R.drawable.unrot_3d_pause, R.string.rn_wait_first, "focus") { onOpen("newrule") })
                if (!(state.limit.on && state.appLimits.isNotEmpty())) add(IdeaSpec(R.drawable.unrot_3d_hourglass, R.string.ur_idea_limit, "evenings") { onOpen("newrule?limit") })
                if (state.blockedApps.isEmpty()) add(IdeaSpec(R.drawable.unrot_3d_lock, R.string.unr_always, "") { onOpen("newrule?close") })
                add(IdeaSpec(R.drawable.unrot_3d_explorer, R.string.rn_web, "") { onOpen("webonly") })
            }
            // The idea that fits the goal chosen at setup comes first and is marked; the others stay.
            val goals = remember { UnrotAnswers.goals(context) }
            val pick = ideas.firstOrNull { it.goal in goals }
            val ordered = if (pick != null) listOf(pick) + ideas.filter { it !== pick } else ideas
            // Before the first rule the ideas are tiles under the written one; after it, small rows.
            val per = if (noRules) 3 else 2
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                ordered.chunked(per).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { idea ->
                            val tap = { haptics.nav(); idea.onClick() }
                            if (noRules) IdeaTile(idea.icon, stringResource(idea.title), null, idea === pick, Modifier.weight(1f).fillMaxHeight(), tap)
                            else IdeaMini(idea.icon, stringResource(idea.title), idea === pick, Modifier.weight(1f).fillMaxHeight(), tap)
                        }
                        repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        } }
    }
}

/** "11 pm" or "23:00", as the phone tells the time; minutes when there are any ("10:30 pm"). */
internal fun clockWords(context: Context, minuteOfDay: Int): String {
    val m = Math.floorMod(minuteOfDay, 24 * 60)
    val locale = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: java.util.Locale.ENGLISH
    val time = java.time.LocalTime.of(m / 60, m % 60)
    val pattern = when {
        android.text.format.DateFormat.is24HourFormat(context) -> "HH:mm"
        m % 60 == 0 -> "h a"
        else -> "h:mm a"
    }
    return time.format(java.time.format.DateTimeFormatter.ofPattern(pattern, locale)).lowercase(locale)
}

/** A small spaced label over a group, with an optional count at the far side. */
@Composable
internal fun RuleLabel(text: String, side: String? = null) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium)
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp)) {
        Text(text.uppercase(), style = style, color = muted, modifier = Modifier.weight(1f).semantics { heading() })
        if (side != null) Text(side.uppercase(), style = style, color = muted)
    }
}

private class TodayStat(val number: String, val label: String)

/**
 * Today at a glance: the day as a 24-hour ring (midnight at the top), quiet hours in night blue, a
 * running Focus in gold, a white dot for now; beside it one big number and two small ones.
 */
@Composable
private fun TodayCard(quiet: List<Pair<Float, Float>>, focus: Pair<Float, Float>?, minute: Int, big: String, line: String, warm: Boolean, stats: List<TodayStat>) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    val gold = scheme.primary
    val track = scheme.surfaceVariant
    val ground = scheme.surfaceContainer
    val fill = grow(1f, 200)
    val said = stats.joinToString(". ", prefix = "$big $line. ") { it.number + " " + it.label }
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).unrotFrame(shape).clip(shape).background(ground).padding(start = 12.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
            .semantics(mergeDescendants = true) { contentDescription = said },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(128.dp).drawBehind {
            val w = 12.dp.toPx(); val r = size.minDimension / 2f - w / 2f - 2.dp.toPx()
            val tl = androidx.compose.ui.geometry.Offset(center.x - r, center.y - r); val box = androidx.compose.ui.geometry.Size(r * 2, r * 2)
            fun arc(run: Pair<Float, Float>, brush: Brush) = drawArc(brush, -90f + run.first * 360f, (run.second - run.first) * 360f * fill, false, tl, box,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            drawCircle(track, r, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            // with no quiet hours yet, where they would sit (22:00 to 07:00) as a dashed line
            if (quiet.isEmpty()) drawArc(gold.copy(alpha = .55f), -90f + 330f, 135f, false, tl, box,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7f, 8f))))
            quiet.forEach { arc(it, Brush.sweepGradient(listOf(NightBlue, Color(0xFF6C70C8), NightBlue))) }
            focus?.let { arc(it, Brush.sweepGradient(listOf(Color(0xFFF5E1B0), Color(0xFFCFA558), Color(0xFFF5E1B0)))) }
            val a = Math.toRadians((minute / 1440.0) * 360.0 - 90.0)
            val dot = androidx.compose.ui.geometry.Offset(center.x + r * kotlin.math.cos(a).toFloat(), center.y + r * kotlin.math.sin(a).toFloat())
            drawCircle(ground, 8.dp.toPx(), dot); drawCircle(Color.White, 5.dp.toPx(), dot)
        }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.ur_now).uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 1.4.sp), color = scheme.onSurfaceVariant)
                Text(clockWords(context, minute), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, lineHeight = 23.sp), maxLines = 1)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(big, style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal),
                color = if (warm) Color(0xFFF0B08F) else scheme.onSurface, maxLines = 1)
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .09f)))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.forEach { s ->
                    Column(Modifier.weight(1f)) {
                        Text(s.number, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, lineHeight = 22.sp), color = Color(0xFFF2DBA8), maxLines = 1)
                        Text(s.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** A rule: its object whole, the rule as a sentence, a thick gold line for what is used, then a live chip, a quiet detail and the apps. */
@Composable
private fun RuleCard(rule: RuleLine) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val gold = scheme.primary
    val shape = RoundedCornerShape(24.dp)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 9.dp).touchLift(interaction, 0.98f, shape).unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = rule.onClick)
            .padding(start = 12.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(rule.icon), contentDescription = null, modifier = Modifier.size(52.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(rule.title, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 18.5.sp, lineHeight = 23.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (rule.used != null) Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(scheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(grow(rule.used, 250).coerceAtLeast(.02f)).height(6.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFCFA558), Color(0xFFF2DBA8)))))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tone = if (rule.night) Color(0xFFC9CCFF) else Color(0xFFF2DBA8)
                val edge = if (rule.night) NightBlue else gold
                Text(rule.chip, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold), color = tone, maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(edge.copy(alpha = .13f).compositeOver(scheme.surfaceContainer))
                        .border(1.dp, edge.copy(alpha = .32f), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp))
                Text(rule.detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (rule.apps.isNotEmpty()) Avatars(rule.apps.take(3).map { appLabel(context, it) })
            }
        }
    }
}

/** The first letter of each app, in small overlapping circles. */
@Composable
private fun Avatars(labels: List<String>) {
    val ring = MaterialTheme.colorScheme.surfaceContainer
    Row {
        labels.forEachIndexed { i, label ->
            Box(
                Modifier.offset(x = (-6 * i).dp).size(24.dp).clip(CircleShape).background(ring).padding(2.dp)
                    .clip(CircleShape).background(Color(0xFF4A4A4A)),
                contentAlignment = Alignment.Center
            ) {
                Text(label.take(1).uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEEEEEE))
            }
        }
    }
}

/** Focus now (stone, with its target) and New rule (gold when [lit], else stone with a gold plus). */
@Composable
private fun RuleAction(text: String, focus: Boolean, lit: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.heightIn(min = 54.dp).touchLift(interaction, 0.965f, CircleShape, glow = if (lit) 0.3f else 0f).clip(CircleShape)
            .then(if (lit) Modifier.background(Brush.verticalGradient(listOf(Color(0xFFF5E1B0), Color(0xFFCFA558))))
                else Modifier.background(Brush.verticalGradient(listOf(Color(0xFF2A2A2E), Color(0xFF1B1B1E)))).border(1.dp, Color.White.copy(alpha = .10f), CircleShape))
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (focus) Image(painterResource(R.drawable.unrot_3d_target), contentDescription = null, modifier = Modifier.size(26.dp))
        else Icon(Icons.Rounded.Add, contentDescription = null, tint = if (lit) Color(0xFF1C1404) else scheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.Bold, color = if (lit) Color(0xFF1C1404) else scheme.onSurface, maxLines = 1)
    }
}

/**
 * The first rule, already written in the person's voice: one sentence, why it works, one gold button.
 * Words inside [brackets] in the sentence are the parts that can change; they read in gold.
 */
@Composable
private fun RecRule(sentence: String, modifier: Modifier = Modifier, gold: Boolean = true, onUse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier.fillMaxWidth().unrotFrame(shape, hero = true).clip(shape).background(scheme.surfaceContainer)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = .15f), Color.Transparent), endY = size.height * .66f)) }
            .padding(horizontal = 18.dp, vertical = 17.dp)
    ) {
        Text(stringResource(R.string.ur_rec_label).uppercase(), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 1.6.sp),
            fontWeight = FontWeight.SemiBold, color = Color(0xFFF2DBA8))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp, bottom = 14.dp)) {
            Image(painterResource(R.drawable.unrot_3d_pause), contentDescription = null, modifier = Modifier.size(62.dp))
            Text(goldWords(sentence), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 25.sp, lineHeight = 30.sp),
                modifier = Modifier.semantics { heading() })
        }
        if (gold) UnrotGoldButton(stringResource(R.string.ur_rec_go), Modifier.fillMaxWidth(), onClick = onUse)
        else UnrotStoneButton(stringResource(R.string.ur_rec_go), Modifier.fillMaxWidth(), onClick = onUse)
    }
}

/** A sentence whose [bracketed] words read in gold: the parts of a rule that can change. */
internal fun goldWords(sentence: String, underline: Boolean = false): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        var inGold = false
        sentence.forEach { c ->
            when (c) {
                '[' -> { inGold = true; pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFFF8E8C0),
                    textDecoration = if (underline) androidx.compose.ui.text.style.TextDecoration.Underline else null)) }
                ']' -> if (inGold) { pop(); inGold = false }
                else -> append(c)
            }
        }
    }

private class IdeaSpec(val icon: Int, val title: Int, val goal: String, val onClick: () -> Unit)

/** A starting point as a tile: its object whole, its name, and one short line or "For your goal". */
@Composable
internal fun IdeaTile(icon: Int, title: String, line: String?, best: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier.touchLift(interaction, 0.96f, shape).unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .then(if (best) Modifier.border(1.dp, scheme.primary.copy(alpha = .7f), shape) else Modifier)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, lineHeight = 17.sp), fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val under = if (best) stringResource(R.string.ur_for_goal) else line
        if (under != null) Text(under, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp),
            fontWeight = if (best) FontWeight.SemiBold else FontWeight.Normal, color = if (best) Color(0xFFF2DBA8) else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Something to try next, as a small row: its object, its name, a gold plus. */
@Composable
private fun IdeaMini(icon: Int, title: String, best: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.clip(shape).border(1.dp, if (best) scheme.primary.copy(alpha = .6f) else Color.White.copy(alpha = .10f), shape)
            .clickable(role = Role.Button, onClick = onClick).padding(start = 10.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(34.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, lineHeight = 17.sp), fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.Add, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
    }
}

/** New rule: six starting points as tiles. Wait, limit and closed open the one rule builder; the rest open their own tool. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotNewRuleSheet(state: HisnState, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    fun go(a: () -> Unit): () -> Unit = { onDismiss(); a() }
    val goals = remember { UnrotAnswers.goals(context) }
    // (goal it answers, object, name, one line, what it opens); the first that fits the person's goal is marked.
    val tiles = listOf(
        Triple("focus", R.drawable.unrot_3d_pause, Triple(R.string.rn_wait_first, R.string.rn_wait_line, go { onOpen("newrule") })),
        Triple("evenings", R.drawable.unrot_3d_hourglass, Triple(R.string.unr_limit, R.string.rn_limit_line, go { onOpen("newrule?limit") })),
        Triple("less", R.drawable.unrot_3d_mobile, Triple(R.string.unr_feeds, R.string.unr_feeds_body, go { state.shortVideos.set(true) })),
        Triple("", R.drawable.unrot_3d_lock, Triple(R.string.unr_always, R.string.unr_always_body, go { onOpen("newrule?close") })),
        Triple("", R.drawable.unrot_3d_notebook, Triple(R.string.unr_hours, R.string.unr_hours_body, go { onOpen("schedule") })),
        Triple("sleep", R.drawable.unrot_3d_moon, Triple(R.string.unr_quiet, R.string.unr_quiet_body, go { onOpen("schedule") }))
    )
    val best = tiles.firstOrNull { it.first.isNotEmpty() && it.first in goals }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.unr_title), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 27.sp),
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp).semantics { heading() })
            tiles.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { t ->
                        IdeaTile(t.second, stringResource(t.third.first), stringResource(t.third.second), t === best, Modifier.weight(1f).fillMaxHeight(), t.third.third)
                    }
                }
            }
        }
    }
}

// Move an app to the web

private class WebApp(val pkg: String, val name: String, val site: String)

private val WebApps = listOf(
    WebApp("com.instagram.android", "Instagram", "instagram.com"),
    WebApp("com.facebook.katana", "Facebook", "facebook.com"),
    WebApp("com.zhiliaoapp.musically", "TikTok", "tiktok.com"),
    WebApp("com.ss.android.ugc.trill", "TikTok", "tiktok.com"),
    WebApp("com.twitter.android", "X", "x.com"),
    WebApp("com.reddit.frontpage", "Reddit", "reddit.com"),
    WebApp("com.snapchat.android", "Snapchat", "web.snapchat.com")
)

private fun installed(context: Context, pkg: String) =
    runCatching { context.packageManager.getApplicationInfo(pkg, 0); true }.getOrDefault(false)

/**
 * For the app you can't use a little of: Unrot closes it if it comes back, opens Android's own
 * uninstall box, and pins a shortcut to the website. Real steps, each one done by this phone.
 */
@Composable
internal fun UnrotWebOnlyPage(state: HisnState, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val snackbar = LocalHisnSnackbar.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    val apps = remember(resumes) { WebApps.filter { installed(context, it.pkg) }.distinctBy { it.name } }
    var pickedPkg by rememberSaveable { mutableStateOf<String?>(null) }
    val app = apps.firstOrNull { it.pkg == pickedPkg } ?: apps.firstOrNull()
    val name = app?.name ?: "Instagram"
    val site = app?.site ?: "instagram.com"
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    UnrotPage(
        stringResource(R.string.tab_protect), stringResource(R.string.uw_title, name), stringResource(R.string.uw_sub), onBack,
        bottom = if (app == null) null else ({
            GoldButton(stringResource(R.string.uw_go, name)) {
                haptics.confirm()
                state.setAppBlocked(app.pkg, true)
                pinSite(context, app.name, app.site)
                runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                snackbar(HisnMessage(resources.getString(R.string.uw_done, app.name)))
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.uw_keep), style = MaterialTheme.typography.bodyMedium, color = muted)
            }
        })
    ) {
        if (apps.size > 1) {
            item(key = "pick-h") { SectionTitle(stringResource(R.string.uw_pick)) }
            item(key = "pick") {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    apps.forEach { a -> UnrotChip(a.name, on = a.pkg == app?.pkg) { pickedPkg = a.pkg } }
                }
            }
        }
        if (apps.isEmpty()) item(key = "none") {
            Text(stringResource(R.string.uw_none), style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.padding(top = 14.dp))
        }
        item(key = "gap") { Spacer(Modifier.height(14.dp)) }
        item(key = "s1") { Step(1, stringResource(R.string.uw_step1), stringResource(R.string.uw_step1_body)) }
        item(key = "s2") { Step(2, stringResource(R.string.uw_step2), stringResource(R.string.uw_step2_body, name)) }
        item(key = "s3") { Step(3, stringResource(R.string.uw_step3, site), stringResource(R.string.uw_step3_body)) }
        // What still works on the website (28 Nov "webonly"): the useful parts stay, nothing else is promised.
        item(key = "web-h") { SectionTitle(stringResource(R.string.bp_web_on)) }
        item(key = "web") {
            Column(Modifier.fillMaxWidth().s3Lit(20.dp)) {
                BpObjRow(R.drawable.unlure_obj_people, stringResource(R.string.bp_web_messages), stringResource(R.string.bp_web_stay))
                BpDivider()
                BpObjRow(R.drawable.unrot_3d_explorer, stringResource(R.string.bp_web_search), stringResource(R.string.bp_web_stay))
            }
        }
    }
}

/** A numbered step: a gold disc with the number in the warm serif, a bold line and a quiet one. */
@Composable
internal fun Step(n: Int, title: String, body: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(scheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f).compositeOver(scheme.primary), scheme.primary))),
            contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MaterialTheme.typography.titleLarge.fontFamily),
                color = scheme.onPrimary, textAlign = TextAlign.Center)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp))
        }
    }
}

/** A Home-screen shortcut that opens the website in the browser. */
private fun pinSite(context: Context, name: String, site: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://$site/"))
        val shortcut = androidx.core.content.pm.ShortcutInfoCompat.Builder(context, "web-$site")
            .setShortLabel(name)
            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(context, R.drawable.unrot_3d_explorer))
            .setIntent(intent)
            .build()
        androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }
}

/**
 * Whether the person has any feed rule: a Focus running, limits, a wait, feeds hidden or apps
 * closed, the same rules "Your feeds" lists. Protect's header shows its "+" once there is one
 * (before it, the written rule leads the section).
 */
internal fun unrotHasRule(context: Context, state: HisnState): Boolean =
    FocusSession.until(context) > System.currentTimeMillis() ||
        (state.limit.on && state.appLimits.isNotEmpty()) ||
        OpenWaitStore.apps(context).isNotEmpty() ||
        state.shortVideos.on || state.blockedApps.isNotEmpty()
