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
    val body: String,
    val pill: String?,
    val apps: List<String>,
    /** 0..1 of a limit or window used, or null for no line. */
    val used: Float?,
    val onClick: () -> Unit
)

/**
 * Protect's second half, "Your feeds", laid out as the old Rules tab (BEST-OF-BOTH 5): your day as
 * one bar, an amber note while app detection is off, the first rule already written while there is
 * none, the rules now and coming, Focus now and New rule, then the dashed ideas, then quiet hours
 * as its own section. [goldTaken]: Protect's one gold button is "Fix it now" above, so nothing here
 * is gold while it shows. Returned as list items so Protect can put it under the adult protection.
 */
@Composable
internal fun unrotRulesSection(state: HisnState, onOpen: (String) -> Unit, onFocus: () -> Unit, goldTaken: Boolean = false): LazyListScope.() -> Unit {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var tick by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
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
    val pausesText = pluralStringResource(R.plurals.ur_pauses, pauses, pauses)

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
    // How long until quiet hours start, for the pill: "in 9 h 20".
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
            stringResource(R.string.fxt_focus_body, Wins.short(focusUntil - now), pluralStringResource(R.plurals.fxt_apps_closed, focusApps.size, focusApps.size)),
            stringResource(R.string.ur_pill_focusing), focusApps.toList(), null, onFocus)
    }
    if (state.limit.on && state.appLimits.isNotEmpty()) {
        val limits = state.appLimits.toMap()
        val usedShare = usageNow?.let { used ->
            limits.maxOfOrNull { (pkg, min) -> ((used[pkg] ?: 0L).toFloat() / (min * 60_000f)).coerceIn(0f, 1f) }
        }
        nowRules += RuleLine("limits", R.drawable.unrot_3d_hourglass,
            limits.entries.singleOrNull()?.let { stringResource(R.string.rl_limit_one, appLabel(context, it.key), it.value) } ?: pluralStringResource(R.plurals.rl_limit_many, limits.size, limits.size),
            limitLive(limits) ?: pluralStringResource(R.plurals.ur_always_body, limits.size, limits.size),
            stringResource(R.string.ur_pill_limiting), limits.keys.toList(), usedShare) { onOpen("limit") }
    }
    if (waitApps.isNotEmpty()) {
        nowRules += RuleLine("wait", R.drawable.unrot_3d_pause,
            waitApps.singleOrNull()?.let { stringResource(R.string.rl_wait_one, appLabel(context, it)) } ?: pluralStringResource(R.plurals.rl_wait_many, waitApps.size, waitApps.size),
            stringResource(if (waitGrows) R.string.ur_wait_body else R.string.ur_wait_body_fixed, waitSeconds),
            stringResource(R.string.ur_pill_pausing), waitApps.toList(), null) {
            context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
        }
    }
    if (state.shortVideos.on) {
        nowRules += RuleLine("feeds", R.drawable.unrot_3d_mobile, stringResource(R.string.rl_feeds),
            stringResource(R.string.ur_feeds_body), stringResource(R.string.ur_pill_on), emptyList(), null) {
            haptics.tap(); askFeedsOff = true
        }
    }
    if (state.blockedApps.isNotEmpty()) {
        nowRules += RuleLine("always", R.drawable.unrot_3d_lock,
            state.blockedApps.singleOrNull()?.let { stringResource(R.string.rl_closed_one, appLabel(context, it)) } ?: pluralStringResource(R.plurals.rl_closed_many, state.blockedApps.size, state.blockedApps.size),
            pluralStringResource(R.plurals.ur_always_body, state.blockedApps.size, state.blockedApps.size),
            stringResource(R.string.ur_pill_closed), state.blockedApps.toList(), null) { onOpen("lists") }
    }
    // Quiet hours have a row of their own under the rules: the times, or Off.
    val quietBody = when {
        !schedule.enabled -> stringResource(R.string.up_quiet_off)
        quietNow -> stringResource(R.string.up_quiet_now)
        else -> stringResource(R.string.up_quiet_on, clockWords(context, schedule.startMinute), clockWords(context, schedule.endMinute))
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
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
    val noRules = nowRules.isEmpty() && upcoming.isEmpty()
    val setupSteps = unrotSetupSteps(state)
    var guide by remember { mutableStateOf(false) }
    if (guide) UnrotSetupSheet(key = SetupStepKey.Watch, number = setupSteps.indexOfFirst { it.key == SetupStepKey.Watch } + 1,
        total = setupSteps.size, state = state, onDismiss = { guide = false })
    return {
        item(key = "feeds-h") { EnterRise(0) { SectionTitle(stringResource(R.string.up_feeds)) } }
        item(key = "sub") { EnterRise(0) {
            Text(
                if (feedToday != null) stringResource(R.string.ur_sub, Wins.short(feedToday), pausesText)
                else stringResource(R.string.ur_sub_unknown, pausesText),
                style = MaterialTheme.typography.bodyMedium, color = muted
            )
        } }
        // Your day as one bar, at the top of the section, with or without a rule.
        item(key = "day") { EnterRise(1) {
            val clock = java.time.LocalTime.now()
            val focusRun = if (focusUntil > now) {
                val from = (clock.hour * 60 + clock.minute) / 1440f
                from to (from + (focusUntil - now) / 86_400_000f).coerceAtMost(1f)
            } else null
            val side = when {
                focusUntil > now -> stringResource(R.string.ur_day_focus,
                    hm(java.time.Instant.ofEpochMilli(focusUntil).atZone(java.time.ZoneId.systemDefault()).toLocalTime().let { it.hour * 60 + it.minute }))
                quietNow -> stringResource(R.string.ur_day_quiet_now)
                quietIn != null -> stringResource(R.string.ur_day_quiet_in, Wins.short(quietIn))
                else -> stringResource(R.string.ur_day_none)
            }
            DayBar(quietRuns, focusRun, (clock.hour * 60 + clock.minute) / 1440f, side,
                hint = if (!schedule.enabled) stringResource(R.string.ur_day_hint) else null,
                modifier = Modifier.padding(top = 14.dp))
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
                modifier = Modifier.padding(top = 14.dp)
            ) { haptics.nav(); onOpen(if (top != null) "newrule:$top" else "newrule") }
        } }
        if (nowRules.isNotEmpty()) item(key = "now-h") { EnterRise(3) { SectionTitle(stringResource(R.string.ur_now)) } }
        items(nowRules, key = { "now-" + it.key }) { RuleCard(it) }
        if (upcoming.isNotEmpty()) {
            item(key = "up-h") { EnterRise(4) { SectionTitle(stringResource(R.string.ur_upcoming)) } }
            items(upcoming, key = { "up-" + it.key }) { RuleCard(it) }
        }
        item(key = "ideas-tiles") { EnterRise(0) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                IdeaTile(stringResource(R.string.ur_focus_now), gold = false, Modifier.weight(1f), plain = noRules || goldTaken) { haptics.nav(); onFocus() }
                IdeaTile(stringResource(R.string.ur_new_rule), gold = true, Modifier.weight(1f)) { haptics.nav(); onOpen("newrule") }
            }
        } }
        item(key = "ideas-h") { EnterRise(5) { SectionTitle(stringResource(R.string.ur_ideas)) } }
        item(key = "ideas-grid") { EnterRise(0) {
            val add = stringResource(R.string.ur_add)
            val ideas = buildList<IdeaSpec> {
                if (!schedule.enabled) add(IdeaSpec(R.drawable.unrot_3d_moon, R.string.up_quiet, R.string.bo_idea_quiet_body, "sleep") { onOpen("schedule") })
                if (!state.shortVideos.on) add(IdeaSpec(R.drawable.unrot_3d_mobile, R.string.ur_idea_feeds, R.string.ur_idea_feeds_body, "less") { haptics.toggle(true); state.shortVideos.set(true) })
                if (waitApps.isEmpty()) add(IdeaSpec(R.drawable.unrot_3d_pause, R.string.ur_idea_wait, R.string.ur_idea_wait_body, "focus") {
                    context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java)) })
                if (!(state.limit.on && state.appLimits.isNotEmpty())) add(IdeaSpec(R.drawable.unrot_3d_hourglass, R.string.ur_idea_limit, R.string.ur_idea_limit_body, "evenings") { onOpen("limit") })
            }
            // The idea that fits the goal chosen at setup comes first and is marked; the others stay.
            val goals = remember { UnrotAnswers.goals(context) }
            val pick = ideas.firstOrNull { it.goal in goals }
            val ordered = if (pick != null) listOf(pick) + ideas.filter { it !== pick } else ideas
            // Before the first rule the ideas are small rows under the written one; after it, the grid.
            if (noRules) Column(Modifier.padding(bottom = 1.dp)) {
                ordered.forEach { Suggestion(it.icon, stringResource(it.title), stringResource(it.body), add, it.onClick) }
            } else Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                ordered.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        pair.forEach { IdeaCard(it, add, Modifier.weight(1f).fillMaxHeight(), recommended = it === pick) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } }
        item(key = "idea-web") { EnterRise(0) {
            Suggestion(R.drawable.unrot_3d_explorer, stringResource(R.string.ur_idea_web), stringResource(R.string.ur_idea_web_body),
                stringResource(R.string.ur_see_how)) { haptics.nav(); onOpen("webonly") }
        } }
        item(key = "quiet-h") { EnterRise(0) { SectionTitle(stringResource(R.string.up_quiet)) } }
        item(key = "quiet") { EnterRise(0) {
            ListRow(R.drawable.unrot_3d_moon, stringResource(R.string.up_quiet), quietBody, trailing = { Chevron() }) { haptics.tap(); onOpen("schedule") }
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

/** A rule: object, name, live state, a state pill, the apps it covers, and a thin gold line for what is used. */
@Composable
private fun RuleCard(rule: RuleLine) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val gold = scheme.primary
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(shape).background(scheme.surfaceContainer)
        .clickable(role = Role.Button, onClick = rule.onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ObjectWell(rule.icon, 36.dp, 28.dp, RoundedCornerShape(10.dp))
            Column(Modifier.weight(1f)) {
                Text(rule.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 21.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(rule.body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = scheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (rule.pill != null) Text(
                rule.pill, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = gold, maxLines = 1,
                modifier = Modifier.clip(CircleShape).background(gold.copy(alpha = .12f).compositeOver(scheme.surfaceContainer))
                    .border(1.dp, gold.copy(alpha = .26f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)
            )
            if (rule.apps.isNotEmpty()) Avatars(rule.apps.take(3).map { appLabel(context, it) })
            Chevron()
        }
        if (rule.used != null) Box(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp).fillMaxWidth().height(2.dp)
                .background(scheme.surfaceVariant)
        ) {
            Box(Modifier.fillMaxWidth(rule.used).height(2.dp)
                .background(Brush.horizontalGradient(listOf(gold, Color.White.copy(alpha = .45f).compositeOver(gold)))))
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
                Modifier.offset(x = (-6 * i).dp).size(22.dp).clip(CircleShape).background(ring).padding(2.dp)
                    .clip(CircleShape).background(Color(0xFF4A4A4A)),
                contentAlignment = Alignment.Center
            ) {
                Text(label.take(1).uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEEEEEE))
            }
        }
    }
}

@Composable
private fun IdeaTile(text: String, gold: Boolean, modifier: Modifier, plain: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val focus = !gold
    // plain: while the written rule above holds the page's one gold button, Focus is stone too
    val lit = focus && !plain
    Row(
        modifier.heightIn(min = 50.dp).clip(CircleShape)
            .then(if (lit) Modifier.background(Brush.verticalGradient(listOf(Color(0xFFF5E1B0), Color(0xFFCFA558))))
                else Modifier.background(scheme.surfaceContainer).border(1.dp, Color.White.copy(alpha = .10f), CircleShape))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (focus) Image(painterResource(R.drawable.unrot_3d_target), contentDescription = null, modifier = Modifier.size(24.dp))
        else Icon(Icons.Rounded.Add, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (lit) Color(0xFF1C1404) else scheme.onSurface)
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
    val shape = RoundedCornerShape(26.dp)
    val styled = androidx.compose.ui.text.buildAnnotatedString {
        var inGold = false
        sentence.forEach { c ->
            when (c) {
                '[' -> { inGold = true; pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFFF8E8C0))) }
                ']' -> if (inGold) { pop(); inGold = false }
                else -> append(c)
            }
        }
    }
    Column(
        modifier.fillMaxWidth().unrotFrame(shape, hero = true).clip(shape).background(scheme.surfaceContainer)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = .13f), Color.Transparent), endY = size.height * .62f)) }
            .padding(horizontal = 18.dp, vertical = 17.dp)
    ) {
        Text(stringResource(R.string.ur_rec_label), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = .4.sp),
            fontWeight = FontWeight.SemiBold, color = accent)
        Text(styled, style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 27.sp, lineHeight = 32.sp),
            modifier = Modifier.padding(top = 9.dp, bottom = 13.dp).semantics { heading() })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 14.dp)) {
            Image(painterResource(R.drawable.unrot_3d_pause), contentDescription = null, modifier = Modifier.size(38.dp))
            Text(stringResource(R.string.ur_rec_why), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = scheme.onSurfaceVariant)
        }
        if (gold) UnrotGoldButton(stringResource(R.string.ur_rec_go), Modifier.fillMaxWidth(), onClick = onUse)
        else UnrotStoneButton(stringResource(R.string.ur_rec_go), Modifier.fillMaxWidth(), onClick = onUse)
    }
}

private class IdeaSpec(val icon: Int, val title: Int, val body: Int, val goal: String, val onClick: () -> Unit)

/** An idea as a tile: its object, what it does in two lines, one gold Add. Dashed, because it is not a rule yet. */
@Composable
private fun IdeaCard(idea: IdeaSpec, add: String, modifier: Modifier, recommended: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val dash = if (recommended) scheme.primary.copy(alpha = .34f) else Color.White.copy(alpha = .16f)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier.touchLift(interaction, 0.96f, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .025f))
            .drawBehind {
                if (recommended) drawRect(Brush.verticalGradient(listOf(dash.copy(alpha = .16f), Color.Transparent)))
                drawRoundRect(if (recommended) dash.copy(alpha = .75f) else dash, cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke((if (recommended) 1.8f else 1.4f).dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(9f, 8f))))
            }
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = idea.onClick).padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Image(painterResource(idea.icon), contentDescription = null, modifier = Modifier.size(46.dp))
            Spacer(Modifier.weight(1f))
            if (recommended) Text(stringResource(R.string.ur_for_goal),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), fontWeight = FontWeight.SemiBold, color = scheme.primary)
        }
        Text(stringResource(idea.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(stringResource(idea.body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp), color = scheme.onSurfaceVariant,
            maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp).weight(1f, fill = true))
        // Stone, not gold: the page's one gold action is New rule. The idea for the person's own goal reads in gold.
        Text(add, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (recommended) scheme.primary else scheme.onSurface,
            modifier = Modifier.padding(top = 9.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .13f), Color.White.copy(alpha = .07f)))).padding(horizontal = 13.dp, vertical = 5.dp))
    }
}

/**
 * Your day as one bar, midnight to midnight: quiet hours in night blue, a running Focus in gold,
 * a white line for now. With no quiet hours yet it shows where they would sit, in outline.
 */
@Composable
private fun DayBar(quiet: List<Pair<Float, Float>>, focus: Pair<Float, Float>?, now: Float, side: String, hint: String?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val gold = scheme.primary
    val track = scheme.surfaceVariant
    val said = stringResource(R.string.ur_day_said) + ". " + side
    val fill = grow(1f, 200)
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    Column(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(scheme.surfaceContainer).padding(horizontal = 14.dp, vertical = 13.dp)
            .semantics(mergeDescendants = true) { contentDescription = said }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ur_day), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(side, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
        }
        Box(
            Modifier.padding(top = 10.dp).fillMaxWidth().height(26.dp).drawBehind {
                val r = androidx.compose.ui.geometry.CornerRadius(7.dp.toPx())
                fun x(f: Float) = (if (rtl) 1f - f else f) * size.width
                fun band(run: Pair<Float, Float>, brush: Brush) {
                    val a = minOf(x(run.first), x(run.second)); val b = maxOf(x(run.first), x(run.second))
                    drawRoundRect(brush, topLeft = androidx.compose.ui.geometry.Offset(a, 0f),
                        size = androidx.compose.ui.geometry.Size((b - a) * fill, size.height), cornerRadius = r)
                }
                drawRoundRect(track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()))
                if (quiet.isEmpty()) {
                    // where quiet hours would sit, 22:00 to 07:00, as an outline
                    for (run in listOf(0f to 7f / 24f, 22f / 24f to 1f)) {
                        val a = minOf(x(run.first), x(run.second)); val b = maxOf(x(run.first), x(run.second))
                        drawRoundRect(gold.copy(alpha = .5f), topLeft = androidx.compose.ui.geometry.Offset(a + 1.dp.toPx(), 1.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(b - a - 2.dp.toPx(), size.height - 2.dp.toPx()), cornerRadius = r,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7f, 6f))))
                    }
                }
                quiet.forEach { band(it, Brush.verticalGradient(listOf(Color(0xFF8F93E6), Color(0xFF5C60B8)))) }
                focus?.let { band(it, Brush.verticalGradient(listOf(Color(0xFFF5E1B0), Color(0xFFCFA558)))) }
                val nx = x(now)
                drawLine(Color.White, androidx.compose.ui.geometry.Offset(nx, -3.dp.toPx()), androidx.compose.ui.geometry.Offset(nx, size.height + 3.dp.toPx()),
                    strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0", "6", "12", "18", "24").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant.copy(alpha = .7f)) }
        }
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

/** An idea is dashed, never filled: it is not a rule yet. */
@Composable
private fun Suggestion(icon: Int, title: String, body: String, action: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dash = scheme.onSurfaceVariant.copy(alpha = .45f)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(18.dp))
            .drawBehind {
                drawRoundRect(dash, cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 7f))))
            }
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = scheme.onSurfaceVariant)
        }
        Text(action, style = MaterialTheme.typography.labelLarge, color = scheme.primary)
    }
}

/** New rule: six starting points, the same as the Mac, each opening the tool that does it on this phone. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotNewRuleSheet(state: HisnState, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    fun go(a: () -> Unit): () -> Unit = { onDismiss(); a() }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(stringResource(R.string.unr_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.unr_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp))
            // A new wait or limit past the free three is Plus: the Plus page instead of the tool.
            UnrotRow(R.drawable.unrot_3d_hourglass, stringResource(R.string.unr_limit), stringResource(R.string.unr_limit_body), onClick = go {
                if (UnrotPlus.mayAddTimedRule(context, state)) onOpen("limit") else onOpen("plus_rule")
            })
            UnrotRow(R.drawable.unrot_3d_pause, stringResource(R.string.unr_wait), stringResource(R.string.unr_wait_body), onClick = go {
                if (UnrotPlus.mayAddTimedRule(context, state)) context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
                else onOpen("plus_rule")
            })
            UnrotRow(R.drawable.unrot_3d_notebook, stringResource(R.string.unr_hours), stringResource(R.string.unr_hours_body), onClick = go { onOpen("schedule") })
            UnrotRow(R.drawable.unrot_3d_mobile, stringResource(R.string.unr_feeds), stringResource(R.string.unr_feeds_body), onClick = go { state.shortVideos.set(true) })
            UnrotRow(R.drawable.unrot_3d_moon, stringResource(R.string.unr_quiet), stringResource(R.string.unr_quiet_body), onClick = go { onOpen("schedule") })
            UnrotRow(R.drawable.unrot_3d_lock, stringResource(R.string.unr_always), stringResource(R.string.unr_always_body), onClick = go { onOpen("apps") })
            Text(stringResource(R.string.unr_one_schedule), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
