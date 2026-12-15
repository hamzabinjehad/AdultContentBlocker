package app.hisn.android.nativeshell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.BuildConfig
import app.hisn.android.DnsVpnService
import app.hisn.android.R

/*
 * The "best version" pass (7 Dec): Unlure pages rebuilt from their best earlier pictures, so the
 * Android app and the iPhone app look the same. Unlure only.
 */

/** A small rounded pill: the state of one switch ("On", "Off", "Fix"). */
@Composable
internal fun BpPill(text: String, tone: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Text(
        text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp), color = tone,
        modifier = modifier.clip(CircleShape).background(tone.copy(alpha = .14f))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    )
}

/** The small gold action pill used inside cards ("Check again", "Fix"). */
@Composable
internal fun BpGoldPill(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFF3DFA8), Color(0xFFD9B46A))))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF2A2112)) }
}

/** One row on a lit card: a whole brass object, a line and a quiet line, then whatever trails. */
@Composable
internal fun BpObjRow(art: Int?, title: String, body: String, objSize: Dp = 38.dp, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        S3Obj(art, objSize)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold), color = S3Ink,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Ink3)
        }
        trailing()
    }
}

/** A thin line between rows inside one lit card. */
@Composable
internal fun BpDivider(start: Dp = 64.dp) {
    Box(Modifier.fillMaxWidth().padding(start = start).height(1.dp).background(Color.White.copy(alpha = .06f)))
}

private class EveryCheck(val art: Int, val title: String, val line: String, val ok: Boolean?, val fix: (() -> Unit)?)

/**
 * Every check (protection details, 4 Dec mockup): the brass dial whole with a gold ring that fills
 * as switches are on, "N of M on", the DNS result and Check again; what needs you, each
 * with one Fix; every switch with what Android reports; then the report to copy for support.
 */
@Composable
internal fun UnrotEveryCheckScreen(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) = UnrotNight {
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = LocalHisnSnackbar.current
    val haptics = rememberHisnHaptics()
    val runtime = state.runtime
    val format = java.text.NumberFormat.getIntegerInstance()
    val blockedText = format.format(remember(state.blockedLookups) { app.hisn.android.StepIns.keptOutToday(context) })
    val siteProblem = runtime.siteProblem
    val repairGuard: () -> Unit = {
        if (state.apps.on) state.openPermission("accessibility") else state.apps.set(true)
    }
    val checks = buildList {
        add(EveryCheck(
            R.drawable.unlure_obj_globe, stringResource(R.string.health_filter),
            when {
                siteProblem != null -> stringResource(siteProblem)
                !state.dns.on -> stringResource(R.string.health_off)
                runtime.dnsReady && state.check == DnsVpnService.CheckState.PASSED -> stringResource(R.string.health_filter_passed, blockedText)
                runtime.dnsReady -> stringResource(R.string.health_filter_running, blockedText)
                else -> stringResource(R.string.health_filter_stopped)
            },
            ok = if (!state.dns.on && runtime.dnsIssue == null) null else runtime.sitesActive,
            fix = if (runtime.dnsIssue != null && !runtime.siteRepairBusy) state::fixDns else null
        ))
        add(EveryCheck(
            R.drawable.unlure_obj_phone, stringResource(R.string.health_apps),
            stringResource(when {
                state.guardReady -> R.string.health_connected
                state.guardPaused -> R.string.health_off
                state.apps.on -> R.string.attention_guard_disconnected
                runtime.guardExpected -> R.string.attention_guard_permission
                else -> R.string.health_off
            }),
            ok = if (!state.apps.on && (!runtime.guardExpected || state.guardPaused)) null else state.guardReady,
            fix = if (!state.guardReady && !state.guardPaused && (state.apps.on || runtime.guardExpected)) repairGuard else null
        ))
        add(EveryCheck(
            R.drawable.unrot_3d_book, stringResource(R.string.us_pane_words),
            stringResource(when {
                !state.tags.on -> R.string.health_off
                !state.guardReady -> R.string.health_feeds_wait
                else -> R.string.us_pane_words_body
            }),
            ok = if (state.tags.on) state.guardReady else null,
            fix = if (state.tags.on && !state.guardReady) repairGuard else null
        ))
        if (state.images.on) {
            val label = state.imageStatus
            add(EveryCheck(
                R.drawable.unrot_3d_magic_trick, stringResource(R.string.us_images), stringResource(label),
                ok = label == R.string.visual_sampled,
                fix = when (label) {
                    R.string.visual_disconnected -> repairGuard
                    R.string.visual_no_apps -> ({ onOpen("rules") })
                    else -> null
                }
            ))
        }
        if (state.shortVideos.on) add(EveryCheck(
            R.drawable.unlure_obj_appplay, stringResource(R.string.health_feeds),
            stringResource(if (state.guardReady) R.string.health_feeds_ok else R.string.health_feeds_wait),
            ok = state.guardReady, fix = if (!state.guardReady) repairGuard else null
        ))
        val batteryOk = state.phone.batteryUnrestricted && state.phone.backgroundRestricted != true
        add(EveryCheck(
            R.drawable.unlure_obj_bolt, stringResource(R.string.health_battery),
            stringResource(when {
                state.phone.backgroundRestricted == true -> R.string.phone_background_off
                batteryOk -> R.string.phone_battery_on
                state.phone.family == app.hisn.core.DeviceFamily.SAMSUNG -> R.string.phone_samsung_body
                else -> R.string.bp_battery_bad
            }),
            ok = batteryOk, fix = if (batteryOk) null else ({ onOpen("phone") })
        ))
        val notify = state.permissions["notifications"] == true
        add(EveryCheck(
            R.drawable.unlure_obj_bell, stringResource(R.string.health_notify),
            stringResource(if (notify) R.string.health_notify_ok else R.string.health_notify_bad),
            ok = notify, fix = if (notify) null else ({ state.openPermission("notifications") })
        ))
    }
    val on = checks.count { it.ok == true }
    val needs = checks.filter { it.ok == false && it.fix != null }
    val checking = state.check == DnsVpnService.CheckState.CHECKING
    val canRoute = (state.dnsState == DnsVpnService.State.RUNNING || state.dnsState == DnsVpnService.State.DEGRADED) && !checking
    val report = remember(checks, resources) {
        buildString {
            append(resources.getString(R.string.health_title)).append('\n')
            append("${app.hisn.android.Edition.NAME} ${BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE}\n")
            checks.forEach { append("- ").append(it.title).append(": ").append(it.line).append('\n') }
        }
    }
    val checkAgain = {
        haptics.tick()
        state.refreshAll()
        if (canRoute) state.confirmNetworkCheck()
    }

    UnrotPage(stringResource(R.string.tab_protect), stringResource(R.string.bp_every_title), stringResource(R.string.bp_every_sub), onBack) {
        item(key = "hero") {
            val part = if (checks.isEmpty()) 0f else on.toFloat() / checks.size
            val shape = RoundedCornerShape(24.dp)
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp).s3Lit(24.dp).padding(16.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val ring = grow(part, 400)
                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(96.dp)) {
                        val w = 5.dp.toPx(); val at = Offset(w / 2, w / 2); val sz = Size(size.width - w, size.height - w)
                        drawArc(Color.White.copy(alpha = .08f), 0f, 360f, false, at, sz, style = Stroke(w))
                        if (ring > 0f) drawArc(Brush.sweepGradient(listOf(Color(0xFFC59A4F), S3Gold2, Color(0xFFC59A4F))), -90f, 360f * ring, false, at, sz,
                            style = Stroke(w, cap = StrokeCap.Round))
                    }
                    S3Obj(R.drawable.unlure_obj_dial, 66.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (on == checks.size) stringResource(R.string.bp_every_all_on)
                        else stringResource(R.string.bp_every_of, on, checks.size),
                        style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 25.sp, lineHeight = 29.sp), color = S3Ink,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(when {
                        needs.isNotEmpty() -> stringResource(R.string.bp_every_start, needs.first().title)
                        on == checks.size -> stringResource(R.string.health_all_ok)
                        else -> stringResource(R.string.bp_every_sub)
                    },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = S3Ink2)
                    if (runtime.sitesActive) Text(stringResource(runtime.routeLabel),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3)
                    BpGoldPill(stringResource(if (checking) R.string.health_running else R.string.bp_check_again), Modifier.padding(top = 6.dp),
                        enabled = !checking, onClick = checkAgain)
                }
            }
        }
        item(key = "bars") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                checks.forEach { c ->
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(
                        when (c.ok) { true -> S3Gold; false -> S3Ember.copy(alpha = .8f); null -> Color.White.copy(alpha = .10f) }))
                }
            }
        }
        if (needs.isNotEmpty()) {
            item(key = "needs-h") { SectionTitle(stringResource(R.string.bp_needs_you)) }
            item(key = "needs") {
                Column(Modifier.fillMaxWidth().s3Lit(20.dp, selected = true)) {
                    needs.forEachIndexed { i, c ->
                        if (i > 0) BpDivider()
                        BpObjRow(c.art, c.title, c.line) {
                            if (c.fix != null) BpGoldPill(stringResource(R.string.health_fix)) { haptics.tap(); c.fix.invoke() }
                        }
                    }
                }
            }
        }
        item(key = "sw-h") { SectionTitle(stringResource(R.string.bp_switches)) }
        item(key = "sw") {
            Column(Modifier.fillMaxWidth().s3Lit(20.dp)) {
                checks.forEachIndexed { i, c ->
                    if (i > 0) BpDivider()
                    BpObjRow(c.art, c.title, c.line, onClick = c.fix) {
                        when (c.ok) {
                            true -> BpPill(stringResource(R.string.bp_on), S3Gold)
                            false -> if (c.fix != null) BpPill(stringResource(R.string.health_fix), S3Ember) else Unit
                            null -> BpPill(stringResource(R.string.health_off), S3Ink3)
                        }
                    }
                }
            }
        }
        item(key = "copy") {
            UnrotStoneButton(stringResource(R.string.health_copy), Modifier.padding(top = 18.dp)) {
                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(app.hisn.android.Edition.NAME, report))
                haptics.confirm()
                snackbar(HisnMessage(resources.getString(R.string.diagnostics_copied)))
            }
        }
        item(key = "note") {
            Text(stringResource(R.string.health_copy_note), style = MaterialTheme.typography.bodySmall, color = S3Ink3,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        item(key = "support") {
            Text(stringResource(R.string.health_support), style = MaterialTheme.typography.labelLarge, color = S3Gold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp).clip(CircleShape)
                    .clickable(role = Role.Button) { onOpen("diagnostics:full") }.padding(vertical = 14.dp))
        }
    }
}

/**
 * The brushed-brass painting (unlure_obj_*, the set the iPhone app uses) for an older black-and-gold
 * object (unrot_3d_*), when one was painted; otherwise the same object.
 */
internal fun brass(res: Int): Int = when (res) {
    R.drawable.unrot_3d_lock -> R.drawable.unlure_obj_lock
    R.drawable.unrot_3d_moon -> R.drawable.unlure_obj_moon
    R.drawable.unrot_3d_bell -> R.drawable.unlure_obj_bell
    R.drawable.unrot_3d_bulb -> R.drawable.unlure_obj_bulb
    R.drawable.unrot_3d_dial -> R.drawable.unlure_obj_dial
    R.drawable.unrot_3d_eye -> R.drawable.unlure_obj_eye
    R.drawable.unrot_3d_heart -> R.drawable.unlure_obj_heart
    R.drawable.unrot_3d_key -> R.drawable.unlure_obj_key
    R.drawable.unrot_3d_leaf -> R.drawable.unlure_obj_leaf
    R.drawable.unrot_3d_lifebuoy -> R.drawable.unlure_obj_lifebuoy
    R.drawable.unrot_3d_notebook -> R.drawable.unlure_obj_notebook
    R.drawable.unrot_3d_pause -> R.drawable.unlure_obj_pause
    R.drawable.unrot_3d_pencil -> R.drawable.unlure_obj_pencil
    R.drawable.unrot_3d_people -> R.drawable.unlure_obj_people
    R.drawable.unrot_3d_point -> R.drawable.unlure_obj_point
    R.drawable.unrot_3d_shield -> R.drawable.unlure_obj_shield
    R.drawable.unrot_3d_star -> R.drawable.unlure_obj_star
    R.drawable.unrot_3d_sun -> R.drawable.unlure_obj_sun
    R.drawable.unrot_3d_target -> R.drawable.unlure_obj_target
    R.drawable.unrot_3d_tick -> R.drawable.unlure_obj_tick
    R.drawable.unrot_3d_wave -> R.drawable.unlure_obj_wave
    R.drawable.unrot_3d_handset -> R.drawable.unlure_obj_handset
    R.drawable.unrot_3d_appcam -> R.drawable.unlure_obj_appcam
    R.drawable.unrot_3d_appplay -> R.drawable.unlure_obj_appplay
    R.drawable.unrot_3d_hourglass, R.drawable.unrot_3d_battery -> R.drawable.unlure_obj_hourglass
    R.drawable.unrot_3d_book -> R.drawable.unlure_obj_book
    R.drawable.unrot_3d_globe, R.drawable.unrot_3d_explorer -> R.drawable.unlure_obj_globe
    R.drawable.unrot_3d_mobile -> R.drawable.unlure_obj_phone
    R.drawable.unrot_3d_flash -> R.drawable.unlure_obj_bolt
    else -> res
}

/** Shots only: a week of feed time to draw when the phone has no usage access (UnlureMockShots). */
internal var weekDemo: WinsSummary? = null

/**
 * Your week (28 Nov Sunday review, as the iPhone's recap): the week as seven trees, three numbers
 * (clean trees, time given back, notes), what helped (the lightest day and four small tiles), and
 * one small plan for next week with a single gold "Keep this plan", which opens that rule's page.
 * Private: never on a share card.
 */
@Composable
internal fun UnrotWeekPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) = UnrotNight {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val locale = appLocale()
    val wins by androidx.compose.runtime.produceState(weekDemo, state.personal.day) {
        if (weekDemo == null && !Wins.disabled && Usage.hasAccess(context))
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { Wins.read(context, state) }.getOrNull() }
    }
    val forest = remember(state.personal.day) { UnrotTrees.read(context, state.personal.day) }
    val stage = remember { UnrotTrees.stage(context) }
    val today = java.time.LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val trees = days.map { d ->
        val epoch = d.toEpochDay()
        when {
            epoch == forest.today -> currentTreeView(forest, stage)
            else -> forest.trees.firstOrNull { it.day == epoch }?.let { treeViewOf(it) }
        }
    }
    val clean = trees.count { it != null && !it.dry && !it.today }
    val notes = remember { days.sumOf { Notes.day(context, it).size } }
    val steps = remember { app.hisn.android.StepIns.range(context, days.first(), today) }
    val walked = (steps[app.hisn.android.StepIns.WALKED] ?: 0) + (steps[app.hisn.android.StepIns.BREATHED] ?: 0)
    val w = wins
    // The last seven whole days of feed time, newest last, from the day before today back.
    val week = w?.daily?.takeLast(7).orEmpty()
    val base = w?.base?.feedMs ?: 0L
    val given = if (base > 0) week.sumOf { (base - it).coerceAtLeast(0L) } else 0L
    val lightIndex = week.indices.minByOrNull { week[it] }
    val range = "${days.first().format(java.time.format.DateTimeFormatter.ofPattern(datePattern("d MMM"), locale))} – ${today.format(java.time.format.DateTimeFormatter.ofPattern(datePattern("d MMM"), locale))}"
    var plan by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("schedule") }

    UnrotPage(stringResource(R.string.tab_today), stringResource(R.string.bp_week_title), range, onBack, bottom = {
        UnrotGoldButton(stringResource(R.string.bp_week_keep)) { haptics.confirm(); onOpen(plan) }
    }) {
        item(key = "trees") {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                days.forEachIndexed { i, d ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(52.dp), contentAlignment = Alignment.BottomCenter) {
                            val t = trees[i]
                            if (t != null) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(t.art), contentDescription = null,
                                modifier = Modifier.size(if (t.today) 36.dp else 48.dp))
                            else Box(Modifier.size(width = 26.dp, height = 7.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f)))
                        }
                        Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, locale), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = S3Ink3, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        item(key = "numbers") {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeekNumber("$clean", stringResource(R.string.bp_week_trees), Modifier.weight(1f))
                WeekNumber(if (w != null) Wins.short(given) else "—", stringResource(R.string.bp_week_given), Modifier.weight(1f))
                WeekNumber("$notes", stringResource(R.string.bp_week_notes), Modifier.weight(1f))
            }
        }
        item(key = "helped") {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp).s3Lit(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.bp_week_helped), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp),
                    color = S3Ink, modifier = Modifier.semantics { heading() })
                if (lightIndex != null) {
                    val day = w!!.dailyFrom.plusDays((w.daily.size - week.size + lightIndex).toLong())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        S3Obj(R.drawable.unlure_obj_leaf, 26.dp)
                        Text(stringResource(R.string.bp_week_lightest, day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale), Wins.short(week[lightIndex])),
                            style = MaterialTheme.typography.bodyMedium, color = S3Ink2)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val avg = w?.nowFeedMs
                    val change = if (avg != null && base > 0) ((avg - base) * 100 / base).toInt() else 0
                    WeekTile(avg?.let { Wins.short(it) } ?: "—", stringResource(R.string.bp_week_average),
                        if (change < 0) stringResource(R.string.bp_week_down, -change) else null, Modifier.weight(1f))
                    WeekTile(if (w != null && base > 0) "${week.count { it < base }}/${week.size}" else "—", stringResource(R.string.bp_week_under), null, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeekTile("$walked", stringResource(R.string.bp_week_walked), null, Modifier.weight(1f))
                    WeekTile("${forest.inARow}", stringResource(R.string.bp_week_row), null, Modifier.weight(1f))
                }
            }
        }
        item(key = "plan") {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp).s3Lit(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.bp_week_plan), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp),
                    color = S3Ink, modifier = Modifier.semantics { heading() })
                val plans: List<Triple<String, Int, Int>> = listOf(
                    Triple("schedule", R.drawable.unlure_obj_moon, R.string.bp_week_plan_quiet),
                    Triple("lock", R.drawable.unlure_obj_lock, R.string.bp_week_plan_lock))
                for (p in plans) {
                        val route = p.first
                        val on = plan == route
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = .25f))
                                .then(if (on) Modifier.border(1.5.dp, S3Gold, RoundedCornerShape(16.dp)) else Modifier.border(1.dp, S3Edge, RoundedCornerShape(16.dp)))
                                .clickable(role = Role.RadioButton) { haptics.tick(); plan = route }
                                .semantics { selected = on }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            S3Obj(p.second, 34.dp)
                            Text(stringResource(p.third), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = S3Ink)
                        }
                    }
            }
        }
        item(key = "private") {
            Text(stringResource(R.string.bp_week_private), style = MaterialTheme.typography.bodySmall, color = S3Ink3, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun WeekNumber(value: String, label: String, modifier: Modifier) {
    Column(modifier.s3Lit(16.dp).padding(12.dp).semantics(mergeDescendants = true) {}) {
        Text(value, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp), color = S3Ink, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = S3Ink3)
    }
}

@Composable
private fun WeekTile(value: String, label: String, detail: String?, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .25f)).padding(10.dp).semantics(mergeDescendants = true) {}) {
        Text(value, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp), color = S3Ink, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = S3Ink3)
        if (detail != null) Text(detail, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF8FD18A))
    }
}
