package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

@Composable
internal fun UnrotRulesScreen(state: HisnState, onOpen: (String) -> Unit, onFocus: () -> Unit, onNewRule: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var tick by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val now = remember(tick) { System.currentTimeMillis() }

    val usageNow by produceState<Map<String, Long>?>(null, tick) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { if (Usage.hasAccess(context)) Usage.usedTodayAll(context) else null }.getOrNull()
        }
    }
    val feedApps = remember(tick) { runCatching { FeedHistories.feedApps(context, state) }.getOrDefault(emptySet()) }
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
    fun hm(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

    val nowRules = mutableListOf<RuleLine>()
    val upcoming = mutableListOf<RuleLine>()
    if (focusUntil > now) {
        nowRules += RuleLine("focus", R.drawable.unrot_3d_target, stringResource(R.string.ur_focus),
            stringResource(R.string.ur_focus_body, Wins.short(focusUntil - now), focusApps.size),
            stringResource(R.string.ur_pill_focusing), focusApps.toList(), null, onFocus)
    }
    if (state.limit.on && state.appLimits.isNotEmpty()) {
        val limits = state.appLimits.toMap()
        val usedShare = usageNow?.let { used ->
            limits.maxOfOrNull { (pkg, min) -> ((used[pkg] ?: 0L).toFloat() / (min * 60_000f)).coerceIn(0f, 1f) }
        }
        nowRules += RuleLine("limits", R.drawable.unrot_3d_hourglass, stringResource(R.string.ur_limits),
            limitLive(limits) ?: pluralStringResource(R.plurals.ur_always_body, limits.size, limits.size),
            stringResource(R.string.ur_pill_limiting), limits.keys.toList(), usedShare) { onOpen("limit") }
    }
    if (waitApps.isNotEmpty()) {
        nowRules += RuleLine("wait", R.drawable.unrot_3d_pause, stringResource(R.string.ur_wait),
            stringResource(if (waitGrows) R.string.ur_wait_body else R.string.ur_wait_body_fixed, waitSeconds),
            stringResource(R.string.ur_pill_pausing), waitApps.toList(), null) {
            context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
        }
    }
    if (state.shortVideos.on) {
        nowRules += RuleLine("feeds", R.drawable.unrot_3d_mobile, stringResource(R.string.ur_feeds),
            stringResource(R.string.ur_feeds_body), stringResource(R.string.ur_pill_on), emptyList(), null) {
            haptics.tap(); askFeedsOff = true
        }
    }
    if (state.blockedApps.isNotEmpty()) {
        nowRules += RuleLine("always", R.drawable.unrot_3d_lock, stringResource(R.string.ur_always),
            pluralStringResource(R.plurals.ur_always_body, state.blockedApps.size, state.blockedApps.size),
            stringResource(R.string.ur_pill_closed), state.blockedApps.toList(), null) { onOpen("lists") }
    }
    if (schedule.enabled) {
        val quiet = RuleLine("quiet", R.drawable.unrot_3d_moon, stringResource(R.string.ur_quiet),
            if (schedule.days == app.hisn.core.DailyAppSchedule.ALL_DAYS) stringResource(R.string.ur_quiet_every, hm(schedule.startMinute), hm(schedule.endMinute))
            else stringResource(R.string.ur_quiet_body, hm(schedule.startMinute), hm(schedule.endMinute)),
            if (quietNow) stringResource(R.string.ur_pill_closed) else quietIn?.let { stringResource(R.string.ur_pill_in, Wins.short(it)) },
            if (schedule.allApps) emptyList() else schedule.apps.toList(), null) { onOpen("schedule") }
        if (quietNow) nowRules += quiet else upcoming += quiet
    }

    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 0.dp, bottom = 32.dp)) {
        item(key = "sub") {
            Text(
                if (feedToday != null) stringResource(R.string.ur_sub, Wins.short(feedToday), pausesText)
                else stringResource(R.string.ur_sub_unknown, pausesText),
                style = MaterialTheme.typography.bodyMedium, color = muted
            )
        }
        if (!state.apps.on) item(key = "access") {
            Box(Modifier.padding(top = 14.dp)) {
                UnrotRow(R.drawable.unrot_3d_eye, stringResource(R.string.ur_access), stringResource(R.string.ur_access_body), warn = true) {
                    haptics.tap(); state.apps.set(true)
                }
            }
        }
        item(key = "now-h") { SectionTitle(stringResource(R.string.ur_now)) }
        if (nowRules.isEmpty()) item(key = "now-empty") {
            Text(stringResource(R.string.ur_nothing_now), style = MaterialTheme.typography.bodyMedium, color = muted,
                modifier = Modifier.padding(bottom = 6.dp))
        }
        items(nowRules, key = { "now-" + it.key }) { RuleCard(it) }
        if (upcoming.isNotEmpty()) {
            item(key = "up-h") { SectionTitle(stringResource(R.string.ur_upcoming)) }
            items(upcoming, key = { "up-" + it.key }) { RuleCard(it) }
        }
        item(key = "ideas-h") { SectionTitle(stringResource(R.string.ur_ideas)) }
        item(key = "ideas-tiles") {
            Row(Modifier.fillMaxWidth().padding(bottom = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                IdeaTile(stringResource(R.string.ur_focus_now), gold = false, Modifier.weight(1f)) { haptics.nav(); onFocus() }
                IdeaTile(stringResource(R.string.ur_new_rule), gold = true, Modifier.weight(1f)) { haptics.nav(); onNewRule() }
            }
        }
        if (!state.shortVideos.on) item(key = "idea-feeds") {
            Suggestion(R.drawable.unrot_3d_mobile, stringResource(R.string.ur_idea_feeds), stringResource(R.string.ur_idea_feeds_body),
                stringResource(R.string.ur_add)) { haptics.toggle(true); state.shortVideos.set(true) }
        }
        if (waitApps.isEmpty()) item(key = "idea-wait") {
            Suggestion(R.drawable.unrot_3d_pause, stringResource(R.string.ur_idea_wait), stringResource(R.string.ur_idea_wait_body),
                stringResource(R.string.ur_add)) {
                context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
            }
        }
        if (!(state.limit.on && state.appLimits.isNotEmpty())) item(key = "idea-limit") {
            Suggestion(R.drawable.unrot_3d_hourglass, stringResource(R.string.ur_idea_limit), stringResource(R.string.ur_idea_limit_body),
                stringResource(R.string.ur_add)) { onOpen("limit") }
        }
        if (!schedule.enabled) item(key = "idea-quiet") {
            Suggestion(R.drawable.unrot_3d_moon, stringResource(R.string.ur_idea_quiet), stringResource(R.string.ur_idea_quiet_body),
                stringResource(R.string.ur_add)) { onOpen("schedule") }
        }
        item(key = "idea-web") {
            Suggestion(R.drawable.unrot_3d_explorer, stringResource(R.string.ur_idea_web), stringResource(R.string.ur_idea_web_body),
                stringResource(R.string.ur_see_how)) { haptics.nav(); onOpen("webonly") }
        }
        item(key = "bypass") {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onOpen("info:bypass") }.padding(horizontal = 2.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.ur_bypass), style = MaterialTheme.typography.bodyMedium, color = muted)
                Chevron()
            }
        }
    }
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
                Text(rule.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun IdeaTile(text: String, gold: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).background(scheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (gold) Icons.Rounded.Add else Icons.Rounded.PlayArrow, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall)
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
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(stringResource(R.string.unr_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.unr_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp))
            UnrotRow(R.drawable.unrot_3d_hourglass, stringResource(R.string.unr_limit), stringResource(R.string.unr_limit_body), onClick = go { onOpen("limit") })
            UnrotRow(R.drawable.unrot_3d_pause, stringResource(R.string.unr_wait), stringResource(R.string.unr_wait_body), onClick = go {
                context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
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
        stringResource(R.string.uw_back), stringResource(R.string.uw_title, name), stringResource(R.string.uw_sub), onBack,
        bottom = if (app == null) null else ({
            GoldButton(stringResource(R.string.uw_go, name)) {
                haptics.confirm()
                state.setAppBlocked(app.pkg, true)
                pinSite(context, app.name, app.site)
                runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                snackbar(HisnMessage(resources.getString(R.string.uw_done, app.name)))
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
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
