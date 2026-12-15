package app.hisn.android.nativeshell

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.BuildConfig
import app.hisn.android.DnsVpnService
import app.hisn.android.PersonBlur
import app.hisn.android.PrivateTabsStore
import app.hisn.android.R
import app.hisn.android.StepIns
import app.hisn.core.VisualHealth
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/*
 * Unrot's Shield, Block lists and Lock, as the phone prototype draws them
 * (design/unrot-phone-prototype-2026-11-24): one shield, one sentence saying whether adult content
 * is closed, one button when something needs you, numbers that make the list real, your own
 * lists, the five panes with their switches, and More. Unrot only.
 */

private val Amber = Color(0xFFF2A65A)

/** A pane of the Shield: one of the layers that keep adult content out, or a setting that keeps them running. */
internal class ShieldPane(
    val key: String,
    val icon: Int,
    val title: Int,
    val body: String,
    val on: Boolean,
    val offReason: Int,
    /** Turns the pane on, or takes the person where it is turned on. */
    val fix: () -> Unit,
    /** The switch: null when the row only opens a page. */
    val toggle: ((Boolean) -> Unit)?,
    /**
     * True for what keeps the Shield working but closes nothing itself (usage access, the lock).
     * These are listed, never counted: the ring and "N of M closed" speak only for real protection.
     */
    val support: Boolean = false,
    val issue: Int? = null,
    val busy: Boolean = false
)

/**
 * The panes, the same on Today and Shield. Three keep adult content out and are counted: seeing
 * which app is open, the website filter and adult words in apps. Usage access and the lock keep
 * those running and are listed as support. An unset pane is an open pane.
 */
@Composable
internal fun unrotShieldPanes(state: HisnState, onOpen: (String) -> Unit): List<ShieldPane> {
    val runtime = state.runtime
    val guardReady = state.guardReady
    val disconnected = state.apps.on && !guardReady
    fun restoreGuard() {
        if (disconnected) state.openPermission("accessibility") else state.apps.set(true)
    }
    val usage = state.permissions["usage"] == true
    val locked = state.lockRemainingMillis > 0L
    val lockEnds = if (locked) {
        LocalDateTime.now().plusSeconds(state.lockRemainingMillis / 1000L)
            .format(DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), appLocale()))
    } else ""
    return listOf(
        ShieldPane("apps", R.drawable.unrot_3d_eye, R.string.us_pane_apps, stringResource(R.string.us_pane_apps_body),
            guardReady, R.string.us_pane_apps_off, fix = ::restoreGuard, toggle = state.apps::set,
            issue = if (disconnected) R.string.attention_guard_disconnected else null),
        ShieldPane("sites", R.drawable.unrot_3d_explorer, R.string.us_pane_sites, stringResource(R.string.us_pane_sites_body),
            runtime.sitesActive, R.string.us_pane_sites_off,
            fix = state::fixDns, toggle = state.dns::set,
            issue = runtime.siteProblem, busy = runtime.siteRepairBusy),
        ShieldPane("words", R.drawable.unrot_3d_book, R.string.us_pane_words, stringResource(R.string.us_pane_words_body),
            state.tags.on && guardReady, R.string.us_pane_words_off, fix = { if (state.tags.on && !guardReady) restoreGuard() else state.tags.set(true) }, toggle = state.tags::set),
        ShieldPane("usage", R.drawable.unrot_3d_battery, R.string.us_pane_usage, stringResource(R.string.us_pane_usage_body),
            usage, R.string.us_pane_usage_off, fix = { state.openPermission("usage") },
            toggle = { state.openPermission("usage") }, support = true),
        ShieldPane("lock", R.drawable.unrot_3d_lock, R.string.us_pane_lock,
            if (locked) stringResource(R.string.us_pane_lock_on, lockEnds) else stringResource(R.string.us_pane_lock_off_body),
            locked, R.string.us_pane_lock_off, fix = { onOpen("lock") }, toggle = null, support = true)
    )
}

/**
 * Protect's first half (design/unrot-app-v2-2026-11-29, BEST-OF-BOTH 1 to 4): the big ring of the
 * three switches around the glowing shield, "N of 3 switches closed", the verdict in the serif and
 * one sentence naming the next step; then "Adult content": the three counted switches, the next one
 * opened with its reason and the page's one gold "Fix it now"; the numbers; what is not counted;
 * your own lists and more ways to keep it out. Returned as list items so Protect can switch
 * between the two real areas. [onShowFeeds] opens Feeds instead of merely scrolling to it.
 */
@Composable
internal fun unrotShieldSection(state: HisnState, onOpen: (String) -> Unit, onShowFeeds: () -> Unit): LazyListScope.() -> Unit {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val everyPane = unrotShieldPanes(state, onOpen)
    // Counted: the switches that keep adult content out. Usage access keeps the time rules running;
    // the lock has its own section. Neither is counted, so the ring's /3 matches what is listed.
    val panes = everyPane.filter { !it.support }
    val supporting = everyPane.filter { it.support && it.key != "lock" }
    val closed = panes.count { it.on }
    // A day the shield stayed closed all day: every look at Protect counts (UnrotRings).
    RecordRings(panes.isNotEmpty() && closed == panes.size)
    val firstOpen = panes.firstOrNull { !it.on }
    val sitesOn = panes.first { it.key == "sites" }.on
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val locked = state.lockRemainingMillis > 0L
    val snackbar = LocalHisnSnackbar.current
    val refused = stringResource(R.string.us_locked_refused)
    // The most common setup error: another VPN holds Android's one VPN slot.
    val vpnConflict = state.dns.on && !state.runtime.dnsAttached && otherVpnActive()
    val steps = unrotSetupSteps(state)
    var guide by rememberSaveable { mutableStateOf<String?>(null) }
    guide?.let { name ->
        val key = SetupStepKey.valueOf(name)
        UnrotSetupSheet(key = key, number = steps.indexOfFirst { it.key == key } + 1, total = steps.size, state = state, onDismiss = { guide = null })
    }
    fun act(pane: ShieldPane) {
        val toggle = pane.toggle
        val step = paneStep(pane.key)
        if (pane.busy) return
        if (pane.issue != null) { haptics.tap(); pane.fix() }
        else if (!pane.on && step != null && steps.any { it.key == step && !it.done }) { haptics.tap(); guide = step.name }
        // Words are on but the guard that reads them is off: setting them on again would do nothing.
        else if (pane.key == "words" && !pane.on && state.tags.on) { haptics.tap(); guide = SetupStepKey.Watch.name }
        else if (toggle != null && pane.on) {
            if (locked) { haptics.reject(); snackbar(HisnMessage(refused)) } else { haptics.toggle(false); toggle(false) }
        } else { haptics.confirm(); pane.fix() }
    }
    val headTitle = stringResource(when {
        closed == panes.size -> R.string.up_head_closed
        !app.hisn.core.ShieldVerdict.closed(sitesOn, closed - (if (sitesOn) 1 else 0)) -> R.string.us_open_sites
        else -> R.string.up_head_almost
    })
    val headBody = if (firstOpen == null) stringResource(R.string.up_head_closed_body)
        else stringResource(R.string.bo_next_step, stringResource(firstOpen.title))
    val onWords = everyPane.associate { pane ->
        val why = when (pane.key) { "apps" -> R.string.cg_why_apps; "sites" -> R.string.cg_why_sites; "words" -> R.string.cg_why_words; else -> null }
        pane.key to Pair(
            if (pane.on) stringResource(R.string.up_line_on, pane.body) else stringResource(R.string.up_line_off, pane.body),
            why?.let { stringResource(it) }
        )
    }
    val adultWord = stringResource(R.string.up_adult)

    /** One switch row: its object, name, On/Off with what it is, and the switch; the next one opened. */
    @Composable
    fun PaneRow(pane: ShieldPane, isNext: Boolean, top: Boolean) {
        val toggle = pane.toggle
        val (state1, why) = onWords.getValue(pane.key)
        val gold = MaterialTheme.colorScheme.primary
        Column(
            Modifier.fillMaxWidth()
                .then(if (isNext) Modifier.coachTarget("shield-next")
                    .background(Brush.verticalGradient(listOf(gold.copy(alpha = .13f), gold.copy(alpha = .04f))))
                    .border(1.dp, gold.copy(alpha = .40f), if (top) RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) else RoundedCornerShape(0.dp))
                    else Modifier.clickable(role = Role.Button) { act(pane) })
                .padding(horizontal = 14.dp, vertical = if (isNext) 13.dp else 11.dp)
        ) {
            Row(Modifier.heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(pane.icon), contentDescription = null, modifier = Modifier.size(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(pane.title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(state1, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = if (pane.on) muted else Amber, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    // What the switch reads, in plain words, while it is on.
                    if (why != null && pane.on) Text(why, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = muted.copy(alpha = .8f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                when {
                    pane.busy -> Unit
                    isNext -> Text(stringResource(R.string.bo_next),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = Amber)
                    pane.on && toggle != null -> UnrotSwitch(true) { want ->
                        if (!want && locked) { haptics.reject(); snackbar(HisnMessage(refused)) } else { haptics.toggle(want); toggle(want) }
                    }
                    pane.on -> Text(stringResource(R.string.up_on), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF9FD07A))
                    toggle != null -> UnrotSwitch(false) { act(pane) }
                    else -> Chevron()
                }
            }
            pane.issue?.let {
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 8.dp))
            }
            if (isNext && !pane.busy) {
                // The page's one gold button; the row above already says it is off (fixes, 14 Dec).
                Spacer(Modifier.height(11.dp))
                GoldButton(stringResource(R.string.bo_fix_now)) { act(pane) }
            }
        }
    }

    return {
        // The big ring: the three switches around the glowing shield, the count, the verdict and the
        // next step. Fully protected, once (premium pass, 05): when the last switch turns on, the
        // arcs close one after another, gold light rises behind the shield and the verdict turns
        // gold. It plays again only after a switch was off and is fixed.
        item(key = "protect-head") { EnterRise(0) {
            val whole = panes.isNotEmpty() && closed == panes.size
            val reduce = LocalReduceMotion.current
            val arcs = remember { Animatable(if (whole) 3f else closed.toFloat()) }
            val light = remember { Animatable(if (whole) .55f else 0f) }
            LaunchedEffect(whole, closed, reduce) {
                if (whole) {
                    if (!UnrotProtectMoment.shown(context)) {
                        UnrotProtectMoment.set(context, true)
                        if (reduce) { arcs.snapTo(3f); light.snapTo(.55f); haptics.confirm(); return@LaunchedEffect }
                        arcs.snapTo(0f); light.snapTo(0f)
                        for (i in 1..3) arcs.animateTo(i.toFloat(), tween(420, easing = FastOutSlowInEasing))
                        haptics.confirm()
                        light.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
                        light.animateTo(.55f, tween(1400, easing = FastOutSlowInEasing))
                    } else { arcs.snapTo(3f); light.snapTo(.55f) }
                } else {
                    light.snapTo(0f)
                    arcs.animateTo(closed.toFloat(), tween(if (reduce) 0 else 250))
                    // A switch stayed off for a few seconds while Protect was open: the moment may play again once it is fixed.
                    kotlinx.coroutines.delay(4_000)
                    UnrotProtectMoment.set(context, false)
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.coachTarget("shield-ring")) {
                    BigProtectRing(panes.map { it.on }, panes.indexOfFirst { !it.on }, arcs.value, light.value) {
                        ShieldMark(warn = !whole)
                    }
                }
                Text(
                    stringResource(R.string.bo_ring_count, closed, panes.size),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    color = if (whole) MaterialTheme.colorScheme.primary else Amber,
                    modifier = Modifier.padding(top = 4.dp)
                )
                androidx.compose.animation.Crossfade(headTitle, animationSpec = tween(if (reduce) 0 else 600), label = "head") { title ->
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, lineHeight = 31.sp),
                        color = if (whole) Color(0xFFF7E6BB) else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp).semantics { heading() }
                    )
                }
                Text(headBody, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = muted,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 18.dp))
                // Lock everything (owner, 12 Dec): one big button that turns every adult switch on and locks it.
                Column(Modifier.padding(top = 14.dp)) { UnrotLockAllButton(state, panes, onOpen) }
                UnrotProtectAreaPicker(
                    adult = true,
                    onAdult = {},
                    onFeeds = { haptics.tick(); onShowFeeds() },
                    modifier = Modifier.padding(top = 14.dp)
                )
            }
        } }
        if (vpnConflict) item(key = "vpn") { EnterRise(1) {
            Box(Modifier.padding(top = 10.dp)) {
                UnrotVpnConflict(onSettings = { state.openPhoneSetting("vpn") }, onKeep = { state.dns.set(false) })
            }
        } }
        item(key = "adult-h") { EnterRise(1) { SectionTitle(adultWord) } }
        // Only the three counted switches sit under "Adult content".
        item(key = "panes") { EnterRise(2) {
            val shape = RoundedCornerShape(22.dp)
            Column(Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)) {
                panes.forEachIndexed { index, pane ->
                    val isNext = pane === firstOpen
                    if (index > 0 && !isNext) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
                    PaneRow(pane, isNext, top = index == 0)
                }
            }
        } }
        if (sitesOn) item(key = "route-proof") {
            val running = state.check == DnsVpnService.CheckState.CHECKING
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).s3Lit(22.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.section_route_check), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(state.runtime.routeLabel), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                androidx.compose.material3.OutlinedButton(onClick = state::confirmNetworkCheck,
                    enabled = !running, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(if (running) R.string.health_running else R.string.network_check_button))
                }
            }
        }
        // Numbers that make the list real, right under the switches.
        item(key = "numbers") { EnterRise(3) {
            val locale = appLocale()
            val format = java.text.NumberFormat.getIntegerInstance(locale)
            val sites = BuildConfig.DOMAIN_SEED_COUNT
            val pages = remember(state.blockedLookups) {
                StepIns.range(context, LocalDate.now().minusDays(6), LocalDate.now())[StepIns.ADULT] ?: 0
            }
            val requests = remember(state.blockedLookups) { StepIns.keptOutToday(context) }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoverTile(if (sites >= 10_000) "${format.format(sites / 1000)}${lang("k", " Tsd.")}" else format.format(sites),
                    // "closed" only while the website filter is on, the same reading the verdict above uses.
                    stringResource(if (sitesOn) R.string.us_num_sites else R.string.us_num_sites_ready)) { onOpen("lists") }
                CoverTile(format.format(pages), stringResource(R.string.us_num_pages)) { onOpen("progress") }
                CoverTile(if (state.runtime.dnsAttached) format.format(requests) else "–", stringResource(R.string.us_num_requests)) { onOpen("diagnostics") }
            }
        } }
        // Not counted: usage access keeps the time rules counting. The lock has its own section below.
        if (supporting.isNotEmpty()) item(key = "support") { EnterRise(3) {
            Column(Modifier.padding(top = 14.dp)) {
                Text(stringResource(R.string.bo_not_counted), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = muted, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                val shape = RoundedCornerShape(20.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .7f))) {
                    supporting.forEachIndexed { index, pane ->
                        if (index > 0) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
                        PaneRow(pane, isNext = false, top = false)
                    }
                }
            }
        } }
        // The maker's battery setting keeps the switches running.
        steps.firstOrNull { it.key == SetupStepKey.Battery && !it.done }?.let {
            item(key = "battery") { EnterRise(3) {
                Box(Modifier.padding(top = 10.dp)) {
                    ListRow(R.drawable.unrot_3d_flash, stringResource(R.string.us_keep_running),
                        stringResource(R.string.us_keep_running_body), trailing = { Chevron() }) { haptics.tap(); guide = SetupStepKey.Battery.name }
                }
            } }
        }
        item(key = "lists-h") { EnterRise(3) { SectionTitle(stringResource(R.string.bo_own_lists)) } }
        item(key = "lists") { EnterRise(3) {
            ListRow(R.drawable.unrot_3d_notebook, stringResource(R.string.us_always),
                stringResource(R.string.us_always_body, state.domains.size, state.words.size, state.blockedApps.size),
                trailing = { Chevron() }) { haptics.tap(); onOpen("lists") }
        } }
        // Report an app (design/unlure-report-app-2026-12-12): blocked here at once, sent to us by email.
        item(key = "report") { EnterRise(3) {
            var reporting by rememberSaveable { mutableStateOf(false) }
            ListRow(R.drawable.unrot_3d_bell, stringResource(R.string.rp_row), stringResource(R.string.rp_row_body),
                trailing = { Chevron() }) { haptics.tap(); reporting = true }
            if (reporting) UnrotReportAppSheet(state) { reporting = false }
        } }
        item(key = "more-h") { EnterRise(3) { SectionTitle(stringResource(R.string.bo_more_ways)) } }
        item(key = "more-images") { EnterRise(3) {
            val supported = android.os.Build.VERSION.SDK_INT >= 34
            ListRow(R.drawable.unrot_3d_magic_trick, stringResource(R.string.us_images),
                stringResource(when {
                    !supported -> R.string.shield_row_images_unsupported
                    state.images.on -> state.imageStatus
                    else -> R.string.us_images_body
                }),
                trailing = { UnrotSwitch(state.images.on, enabled = supported) { want ->
                    if (!want && locked) { haptics.reject(); snackbar(HisnMessage(refused)) } else state.images.set(want)
                } }
            ) { if (supported) { if (state.images.on && locked) snackbar(HisnMessage(refused)) else state.images.set(!state.images.on) } }
        } }
        if (android.os.Build.VERSION.SDK_INT >= 34) item(key = "more-faces") { EnterRise(3) {
            var mode by remember { mutableStateOf(PersonBlur.mode(context)) }
            // Earlier builds stored the face-only blur; move those to the full cover once.
            LaunchedEffect(Unit) {
                if (PersonBlur.on(mode) && PersonBlur.response(context) != PersonBlur.COVER)
                    PersonBlur.setResponse(context, PersonBlur.COVER)
            }
            // Turning faces on asks whose: women, men or every face. It used to switch straight to
            // every face, so a man's face sent the owner out of YouTube with no choice made (8 Dec).
            var choosing by remember { mutableStateOf(false) }
            val on = state.images.on && PersonBlur.on(mode)
            ListRow(R.drawable.unrot_3d_eye, stringResource(R.string.us_faces),
                if (state.images.on) stringResource(PersonBlur.label(mode)) else stringResource(R.string.us_faces_body),
                trailing = { UnrotSwitch(on, enabled = state.images.on) { want ->
                    if (!want && locked) { snackbar(HisnMessage(refused)); return@UnrotSwitch }
                    if (want) choosing = true else { PersonBlur.set(context, PersonBlur.OFF); mode = PersonBlur.mode(context) }
                } }
            ) {
                if (!state.images.on) return@ListRow
                if (on && locked) { snackbar(HisnMessage(refused)); return@ListRow }
                choosing = true
            }
            if (choosing) UnrotFacesSheet(mode, onDismiss = { choosing = false }) { chosen ->
                choosing = false
                // A lock keeps a chosen cover from being turned off or narrowed; setting one from off adds.
                if (locked && on) { snackbar(HisnMessage(refused)); return@UnrotFacesSheet }
                haptics.confirm()
                PersonBlur.set(context, chosen); mode = PersonBlur.mode(context)
                // A matched face covers the whole screen (owner, 14 Dec): the face-only blur missed
                // faces and still showed the rest. "Back" closed the app, which looked broken.
                if (PersonBlur.on(chosen)) PersonBlur.setResponse(context, PersonBlur.COVER)
            }
        } }
        item(key = "more-private") { EnterRise(3) {
            var on by remember { mutableStateOf(PrivateTabsStore.on(context)) }
            ListRow(R.drawable.unrot_3d_lock, stringResource(R.string.us_private), stringResource(R.string.us_private_body),
                trailing = { UnrotSwitch(on) { want -> if (PrivateTabsStore.set(context, want)) on = want else snackbar(HisnMessage(refused)) } }
            ) { if (PrivateTabsStore.set(context, !on)) on = !on else snackbar(HisnMessage(refused)) }
        } }
        // "Only browsers Unlure controls": every other browser closes, Chrome stays. Lost when Protect
        // replaced the old rules list; a second browser (or one in a Secure Folder) is the easy way round.
        item(key = "more-browsers") { EnterRise(3) {
            var on by remember { mutableStateOf(app.hisn.android.BrowserOnlyStore.on(context)) }
            ListRow(R.drawable.unrot_3d_globe, stringResource(R.string.rules_browser_only),
                stringResource(if (on) R.string.rules_browser_only_on else R.string.shield_row_off),
                trailing = { UnrotSwitch(on) { want -> if (app.hisn.android.BrowserOnlyStore.set(context, want)) on = want else snackbar(HisnMessage(refused)) } }
            ) { if (app.hisn.android.BrowserOnlyStore.set(context, !on)) on = !on else snackbar(HisnMessage(refused)) }
        } }
    }
}

/** True while one of the three adult-content switches is off: Protect's one gold button is then "Fix it now". */
@Composable
internal fun unrotProtectNeedsFix(state: HisnState, onOpen: (String) -> Unit): Boolean =
    unrotShieldPanes(state, onOpen).any { !it.support && !it.on }

/** Under the feeds on Protect: "The lock", for weak nights, the guardian, and what can get past Unlure. */
internal fun LazyListScope.unrotLockItems(state: HisnState, onOpen: (String) -> Unit) {
    item(key = "lock-h") { EnterRise(0) { SectionTitle(stringResource(R.string.up_lock)) } }
    item(key = "lock") { EnterRise(0) {
        val haptics = rememberHisnHaptics()
        val locked = state.lockRemainingMillis > 0L
        val ends = if (locked) LocalDateTime.now().plusSeconds(state.lockRemainingMillis / 1000L)
            .format(DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), appLocale())) else ""
        ListRow(R.drawable.unrot_3d_lock, stringResource(R.string.us_pane_lock),
            if (locked) stringResource(R.string.us_pane_lock_on, ends) else stringResource(R.string.up_lock_off),
            trailing = { Chevron() }) { haptics.tap(); onOpen("lock") }
    } }
    item(key = "guardian") { EnterRise(0) {
        val haptics = rememberHisnHaptics()
        ListRow(R.drawable.unrot_3d_hand, stringResource(R.string.us_guardian), stringResource(R.string.us_guardian_body),
            trailing = { Chevron() }) { haptics.tap(); state.openGuardian() }
    } }
    item(key = "more-bypass") { EnterRise(0) {
        val haptics = rememberHisnHaptics()
        ListRow(R.drawable.unrot_3d_bulb, stringResource(R.string.us_bypass), stringResource(R.string.us_bypass_body),
            trailing = { Chevron() }) { haptics.tap(); onOpen("info:bypass") }
    } }
}

/** A real, two-choice area selector. Both targets wrap and stay at least 48 dp high. */
@Composable
internal fun UnrotProtectAreaPicker(
    adult: Boolean,
    onAdult: () -> Unit,
    onFeeds: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(25.dp))
            .padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            Triple(stringResource(R.string.up_adult), adult, onAdult),
            Triple(stringResource(R.string.up_feeds), !adult, onFeeds)
        ).forEach { (label, selected, onClick) ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(21.dp))
                    .background(if (selected) Color.White.copy(alpha = .11f) else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// The animation advances by active layers, even if an earlier switch is off.
internal fun shieldArcFill(on: List<Boolean>, index: Int, progress: Float): Float {
    if (!on[index]) return 0f
    val previous = (0 until index).count { on[it] }
    return (progress - previous).coerceIn(0f, 1f)
}

/**
 * The three switches as a big ring around the shield (the old Shield's PaneRing): gold arcs as they
 * close ([arcs] runs 0 to 3, so they close one after another), the next one pulsing in ember, and
 * the gold light of the fully protected moment ([light]) rising behind it.
 */
@Composable
private fun BigProtectRing(on: List<Boolean>, next: Int, arcs: Float, light: Float, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val beat = if (reduce || next < 0) null else rememberInfiniteTransition(label = "pane ring")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "beat")
    val desc = stringResource(R.string.up_ring_desc, on.count { it }, on.size)
    Box(
        Modifier.size(176.dp).clearAndSetSemantics { contentDescription = desc }.drawBehind {
            val w = 7.dp.toPx(); val inset = w / 2 + 2.dp.toPx()
            val arc = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
            val at = androidx.compose.ui.geometry.Offset(inset, inset)
            val each = 360f / on.size.coerceAtLeast(1); val gap = 12f
            val whole = on.all { it }
            val glow = if (whole) Color(0xFFE7C684) else Amber
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = .18f), Color.Transparent), radius = size.minDimension * .95f), radius = size.minDimension * .95f)
            // the fully protected moment: warm gold light rising behind the shield
            if (light > 0f) {
                val r = size.minDimension * (.75f + .3f * light)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFE7C684).copy(alpha = .40f * light), Color.Transparent), radius = r), radius = r)
            }
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            on.forEachIndexed { i, closed ->
                val start = -90f + i * each + gap / 2
                drawArc(if (closed) Color(0xFF3D3D42) else Amber.copy(alpha = .22f), start, each - gap, false, at, arc, style = stroke)
                val f = shieldArcFill(on, i, arcs)
                if (closed && f > 0f) {
                    drawArc(Color(0xFFE7C684).copy(alpha = .22f * f), start, (each - gap) * f, false, at, arc,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(w * 2.4f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    drawArc(Brush.linearGradient(listOf(Color(0xFFF7E6BB), Color(0xFFCFA558))), start, (each - gap) * f, false, at, arc, style = stroke)
                } else if (i == next) drawArc(Amber.copy(alpha = if (beat == null) .8f else .35f + .55f * beat.value), start, each - gap, false, at, arc, style = stroke)
            }
        },
        contentAlignment = Alignment.Center
    ) { content() }
}

/** The painted shield with its own soft glow, dimmed amber while a switch is off. */
@Composable
private fun ShieldMark(warn: Boolean) {
    val gold = MaterialTheme.colorScheme.primary
    val reduce = LocalReduceMotion.current
    val g = if (reduce) null else rememberInfiniteTransition(label = "shield glow")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2250, easing = LinearEasing), RepeatMode.Reverse), label = "glow")
    val glow = if (warn) Amber else gold
    Box(
        Modifier.size(142.dp).drawBehind {
            val a = .20f + (g?.value ?: .5f) * .10f
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = a), Color.Transparent), radius = size.minDimension * .46f),
                radius = size.minDimension * .46f)
        },
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null,
            colorFilter = if (warn) OpenShieldFilter else null, alpha = if (warn) .62f else 1f, modifier = Modifier.size(108.dp))
    }
}

/** The setup guide that belongs to a pane, where there is one with pictures of Android's own screens. */
private fun paneStep(key: String): SetupStepKey? = when (key) {
    "apps" -> SetupStepKey.Watch
    "sites" -> SetupStepKey.Sites
    "usage" -> SetupStepKey.Usage
    else -> null
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.CoverTile(value: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 22.sp), maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** A section head as on the Mac: a plain word in the warm serif. */
@Composable
internal fun SectionTitle(text: String, small: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        // The display serif again, as the old Shield and Rules drew their sections.
        Text(text, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 26.sp), modifier = Modifier.weight(1f).semantics { heading() })
        if (small != null) Text(small, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Android's list row: no card behind it, an object in a lit well, a bold line and a quiet one. */
@Composable
internal fun ListRow(icon: Int, title: String, body: String, trailing: @Composable () -> Unit, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ObjectWell(icon, 34.dp, 26.dp, RoundedCornerShape(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
internal fun Chevron() {
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Material's switch in gold: a dark thumb on gold when on, an outlined grey track when off. */
@Composable
internal fun UnrotSwitch(on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Switch(
        checked = on, onCheckedChange = onChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = scheme.primary, checkedThumbColor = scheme.onPrimary, checkedBorderColor = scheme.primary,
            uncheckedTrackColor = Color(0xFF2B2B2B).compositeOver(scheme.background), uncheckedThumbColor = Color(0xFF8E8E8E),
            uncheckedBorderColor = Color(0xFF8E8E8E)
        )
    )
}

/** The one gold action: a pill with the gold of the moment. */
@Composable
internal fun GoldButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f).compositeOver(scheme.primary), scheme.primary)))
            .graphicsLayer { alpha = if (enabled) 1f else .45f }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.titleMedium, color = scheme.onPrimary) }
}

/** The quiet second action: a raised pill. */
@Composable
internal fun RaisedButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

/**
 * A pushed page as Android draws it in the prototype: the back arrow with where it goes back to,
 * the title in the warm serif, one quiet line, then the page.
 */
@Composable
internal fun UnrotPage(
    back: String,
    title: String,
    sub: String?,
    onBack: () -> Unit,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    // Pages under Shield, Rules and You sit in the lamp-lit room while the plant grows, as their tabs do.
    val mood = rememberUnrotMood()
    val scheme = if (mood == app.hisn.core.GlassMood.GROWING) UnrotMood.restScheme(MaterialTheme.colorScheme) else MaterialTheme.colorScheme
    MaterialTheme(colorScheme = scheme) {
    androidx.compose.material3.Surface(color = scheme.background, contentColor = scheme.onBackground, modifier = Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.padding(start = 6.dp, top = 4.dp).heightIn(min = 48.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack).padding(end = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The Row is the one button; the arrow sits in the same 48 dp the IconButton took.
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.padding(12.dp))
            Text(back, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Medium,
                fontFamily = MaterialTheme.typography.bodyLarge.fontFamily))
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp)) {
            item(key = "page-title") {
                Column(Modifier.padding(top = 6.dp, bottom = 4.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, lineHeight = 34.sp),
                        modifier = Modifier.semantics { heading() })
                    if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
        if (bottom != null) Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
    }
    }
    }
}

/** Android's chip: outlined, with a tick and a gold wash when chosen. */
@Composable
internal fun UnrotChip(text: String, on: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.heightIn(min = 40.dp).clip(shape)
            .then(if (on) Modifier.background(scheme.primary.copy(alpha = .28f).compositeOver(scheme.background))
                else Modifier.border(1.dp, Color(0xFF777777), shape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text((if (on) "✓ " else "") + text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = if (on) Color.White.copy(alpha = .55f).compositeOver(scheme.primary) else scheme.onSurface)
    }
}

// Block lists

private val OneTapSites = listOf("tiktok.com", "x.com", "twitch.tv", "facebook.com", "snapchat.com", "instagram.com", "reddit.com", "9gag.com")

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotBlockListsPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var input by rememberSaveable { mutableStateOf("") }
    var summary by remember { mutableStateOf(state.listUpdateSummary()) }
    var checking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<String?>(null) }
    val siteCount = java.text.NumberFormat.getIntegerInstance(appLocale()).format(BuildConfig.DOMAIN_SEED_COUNT)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun add() {
        val text = input.trim()
        if (text.isEmpty()) return
        val ok = if (tab == 0) state.addDomain(text) else state.addWord(text)
        if (ok) { haptics.confirm(); input = "" } else haptics.reject()
    }

    UnrotPage(stringResource(R.string.tab_protect), stringResource(R.string.ul_title), stringResource(R.string.ul_sub, siteCount), onBack) {
        item(key = "seg") {
            val labels = listOf(R.string.ul_sites, R.string.ul_words, R.string.ul_apps)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp)) {
                labels.forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tab == i,
                        onClick = { tab = i; input = "" },
                        shape = SegmentedButtonDefaults.itemShape(i, labels.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = .28f).compositeOver(MaterialTheme.colorScheme.background),
                            activeContentColor = Color.White.copy(alpha = .55f).compositeOver(MaterialTheme.colorScheme.primary),
                            inactiveContainerColor = Color.Transparent
                        )
                    ) { Text(stringResource(label)) }
                }
            }
        }
        when (tab) {
            0, 1 -> {
                val entries = if (tab == 0) state.domains.toList() else state.words.toList()
                if (entries.isEmpty()) item(key = "empty$tab") {
                    Text(stringResource(if (tab == 0) R.string.ul_empty_sites else R.string.ul_empty_words),
                        style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.padding(vertical = 10.dp))
                }
                items(entries, key = { "e$tab-$it" }) { entry ->
                    val removeLabel = stringResource(R.string.ul_remove, entry)
                    ListRow(if (tab == 0) R.drawable.unrot_3d_explorer else R.drawable.unrot_3d_book, entry, "",
                        trailing = {
                            IconButton(onClick = {
                                val ok = if (tab == 0) state.removeDomain(entry) else state.removeWord(entry)
                                if (ok) haptics.tap() else haptics.reject()
                            }, modifier = Modifier.semantics { contentDescription = removeLabel }) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = muted)
                            }
                        })
                }
                item(key = "add$tab") {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it },
                        placeholder = { Text(stringResource(if (tab == 0) R.string.ul_add_site else R.string.ul_add_word)) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (tab == 0) KeyboardType.Uri else KeyboardType.Text, imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { add() }),
                        trailingIcon = {
                            if (input.isNotBlank()) androidx.compose.material3.TextButton(onClick = { add() }) { Text(stringResource(R.string.ul_add)) }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
                if (tab == 0) {
                    val left = OneTapSites.filter { it !in state.domains }.take(5)
                    if (left.isNotEmpty()) {
                        item(key = "onetap-h") { SectionTitle(stringResource(R.string.ul_one_tap)) }
                        item(key = "onetap") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                left.forEach { site ->
                                    UnrotChip("+ $site", on = false) { if (state.addDomain(site)) haptics.confirm() else haptics.reject() }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val apps = state.blockedApps.toList()
                if (apps.isEmpty()) item(key = "emptyapps") {
                    Text(stringResource(R.string.ul_empty_apps), style = MaterialTheme.typography.bodyMedium, color = muted,
                        modifier = Modifier.padding(vertical = 10.dp))
                }
                items(apps, key = { "app-$it" }) { pkg ->
                    val label = appLabel(context, pkg)
                    val removeLabel = stringResource(R.string.ul_remove, label)
                    ListRow(R.drawable.unrot_3d_mobile, label, "", trailing = {
                        IconButton(onClick = { haptics.tap(); state.setAppBlocked(pkg, false) },
                            modifier = Modifier.semantics { contentDescription = removeLabel }) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = muted)
                        }
                    })
                }
                item(key = "chooseapps") {
                    Box(Modifier.padding(top = 10.dp)) { RaisedButton(stringResource(R.string.ul_choose_apps)) { onOpen("apps") } }
                }
            }
        }
        // The published list: its version, an update check, and moving your lists to another phone.
        item(key = "pub-h") { SectionTitle(stringResource(R.string.ul_published)) }
        item(key = "pub") {
            ListRow(R.drawable.unrot_3d_shield, stringResource(R.string.lists_adult),
                listOf(stringResource(R.string.lists_adult_meta, siteCount), summary).filter { it.isNotBlank() }.joinToString(" · "),
                trailing = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            haptics.tick(); checking = true; outcome = null
                            state.checkListUpdate { checking = false; outcome = it; summary = state.listUpdateSummary() }
                        },
                        enabled = !checking
                    ) { Text(stringResource(if (checking) R.string.lists_updating else R.string.lists_update)) }
                })
        }
        outcome?.let { o -> item(key = "pub-outcome") { Text(o, style = MaterialTheme.typography.bodySmall, color = muted) } }
        item(key = "move") {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RaisedButton(stringResource(R.string.lists_export), Modifier.weight(1f)) { state.exportRules() }
                RaisedButton(stringResource(R.string.lists_import), Modifier.weight(1f)) { state.importRules() }
            }
        }
        item(key = "move-note") {
            Text(stringResource(R.string.lists_file_note), style = MaterialTheme.typography.bodySmall, color = muted,
                modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// Lock

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnrotLockPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit = {}) {
    val haptics = rememberHisnHaptics()
    val resources = androidx.compose.ui.platform.LocalResources.current
    var days by rememberSaveable { mutableIntStateOf(7) }
    val active = state.lockRemainingMillis > 0L
    val locale = appLocale()
    val base = remember(state.lockRemainingMillis) { LocalDateTime.now().plusSeconds(state.lockRemainingMillis.coerceAtLeast(0L) / 1000L) }
    val ends = base.plusDays(days.toLong()).format(DateTimeFormatter.ofPattern(lang("EEEE d MMMM 'at' HH:mm", "EEEE, d. MMMM 'um' HH:mm"), locale))
    val length = resources.getQuantityString(R.plurals.days, days, days)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    UnrotPage(
        stringResource(R.string.tab_protect), stringResource(R.string.us_pane_lock), stringResource(R.string.ulk_sub), onBack,
        bottom = {
            GoldButton(
                if (active) stringResource(R.string.ulk_button_extend, length) else stringResource(R.string.ulk_for, length),
                enabled = state.hasRestrictions
            ) { haptics.confirm(); state.startLock(days) }
        }
    ) {
        item(key = "card") {
            Column(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp).s3Lit(22.dp).padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // The brass padlock, whole, on its own floor light (28 Nov lock page).
                S3Obj(R.drawable.unlure_obj_lock, 92.dp)
                Text(if (active) stringResource(R.string.ulk_active) else stringResource(R.string.ulk_for, length),
                    style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp))
                Text(if (active) stringResource(R.string.ulk_active_body, state.lockLabel) else stringResource(R.string.ulk_until, ends),
                    style = MaterialTheme.typography.bodyMedium, color = muted, textAlign = TextAlign.Center)
            }
        }
        item(key = "days") {
            FlowRow(Modifier.padding(top = 6.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 7, 30, 90).forEach { d ->
                    UnrotChip(resources.getQuantityString(R.plurals.days, d, d), on = d == days) { haptics.tick(); days = d }
                }
            }
        }
        if (active) item(key = "ends") {
            Text(stringResource(R.string.ulk_until, ends), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        item(key = "uninstall") {
            // The direct build offers "Make Unrot stay": Android itself holds the app while a lock runs.
            // A phone that already has it, and the Play build, keep the plain row.
            val stayContext = androidx.compose.ui.platform.LocalContext.current
            val held = remember(state.uninstallSummary) { app.hisn.android.Stay.isOwner(stayContext) }
            if (BuildConfig.SELF_PROTECTION) ListRow(R.drawable.unrot_3d_key,
                stringResource(R.string.stay_row, if (appLocale().language == "ar") app.hisn.android.Edition.NAME_AR else app.hisn.android.Edition.NAME),
                stringResource(if (held) R.string.stay_row_held else R.string.stay_row_body),
                trailing = { Chevron() }) { haptics.tap(); onOpen("stay") }
            ListRow(R.drawable.unrot_3d_shield, stringResource(R.string.ulk_uninstall),
                if (BuildConfig.SELF_PROTECTION) state.uninstallSummary.ifEmpty { stringResource(R.string.ulk_uninstall_body) }
                else stringResource(R.string.ulk_uninstall_play),
                trailing = { Chevron() }) { haptics.tap(); state.openUninstall() }
        }
        if (!state.hasRestrictions) item(key = "needs") {
            Box(Modifier.padding(top = 8.dp)) { AttentionCard(stringResource(R.string.commitment_needs_rules)) }
        }
        item(key = "g-h") { SectionTitle(stringResource(R.string.ulk_guardian), stringResource(R.string.ulk_guardian_small)) }
        item(key = "g") {
            val scheme = MaterialTheme.colorScheme
            val shape = RoundedCornerShape(22.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(scheme.surfaceContainer).border(1.dp, scheme.primary.copy(alpha = .3f), shape)
                    .clickable(role = Role.Button) { haptics.tap(); state.openGuardian() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f).compositeOver(scheme.primary), scheme.primary))),
                    contentAlignment = Alignment.Center) { Text("+", style = MaterialTheme.typography.titleLarge, color = scheme.onPrimary) }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ulk_guardian_add), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
                    Text(stringResource(R.string.ulk_guardian_add_body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = muted)
                }
                Chevron()
            }
        }
        item(key = "foot") {
            Text(stringResource(if (BuildConfig.SELF_PROTECTION) R.string.lock_footnote else R.string.lock_footnote_play),
                style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(top = 14.dp))
        }
    }
}


/** Whose faces the picture check covers. Women and men are the model's estimate from the face. */
@Composable
private fun UnrotFacesSheet(selected: String, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    val choices = listOf(PersonBlur.WOMEN, PersonBlur.MEN, PersonBlur.ALL, PersonBlur.OFF)
    GlassSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.us_faces), style = MaterialTheme.typography.headlineSmall.storySerif(),
                modifier = Modifier.semantics { heading() })
            choices.forEach { key ->
                val picked = key == selected || (key == PersonBlur.OFF && !PersonBlur.on(selected))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .background(Color(0xFF1A1915), RoundedCornerShape(18.dp))
                        .clickable(role = Role.RadioButton) { onChoose(key) }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(PersonBlur.label(key)), style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f))
                    if (picked) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
