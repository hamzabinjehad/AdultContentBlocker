package app.hisn.android.nativeshell

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.semantics.Role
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
    val support: Boolean = false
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
    val dnsIssue = (runtime.dnsAttached && runtime.dnsLockdown == true) ||
        (runtime.dnsAttached && runtime.privateDnsStrict) ||
        runtime.dns == DnsVpnService.State.ERROR ||
        runtime.dns == DnsVpnService.State.DEGRADED ||
        (runtime.dns == DnsVpnService.State.OFF && runtime.dnsRequested) ||
        (runtime.dnsAttached && state.check == DnsVpnService.CheckState.FAILED)
    val usage = state.permissions["usage"] == true
    val locked = state.lockRemainingMillis > 0L
    val lockEnds = if (locked) {
        LocalDateTime.now().plusSeconds(state.lockRemainingMillis / 1000L)
            .format(DateTimeFormatter.ofPattern("EEE d MMM", appLocale()))
    } else ""
    return listOf(
        ShieldPane("apps", R.drawable.unrot_3d_eye, R.string.us_pane_apps, stringResource(R.string.us_pane_apps_body),
            guardReady, R.string.us_pane_apps_off, fix = { state.apps.set(true) }, toggle = state.apps::set),
        ShieldPane("sites", R.drawable.unrot_3d_explorer, R.string.us_pane_sites, stringResource(R.string.us_pane_sites_body),
            state.dns.on && runtime.dnsReady && !dnsIssue, R.string.us_pane_sites_off,
            fix = { if (state.dns.on) state.fixDns() else state.dns.set(true) }, toggle = state.dns::set),
        ShieldPane("words", R.drawable.unrot_3d_book, R.string.us_pane_words, stringResource(R.string.us_pane_words_body),
            state.tags.on && guardReady, R.string.us_pane_words_off, fix = { state.tags.set(true) }, toggle = state.tags::set),
        ShieldPane("usage", R.drawable.unrot_3d_battery, R.string.us_pane_usage, stringResource(R.string.us_pane_usage_body),
            usage, R.string.us_pane_usage_off, fix = { state.openPermission("usage") },
            toggle = { state.openPermission("usage") }, support = true),
        ShieldPane("lock", R.drawable.unrot_3d_lock, R.string.us_pane_lock,
            if (locked) stringResource(R.string.us_pane_lock_on, lockEnds) else stringResource(R.string.us_pane_lock_off_body),
            locked, R.string.us_pane_lock_off, fix = { onOpen("lock") }, toggle = null, support = true)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnrotShieldScreen(state: HisnState, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val everyPane = unrotShieldPanes(state, onOpen)
    // Counted: the panes that keep adult content out. Listed under them: what keeps those running.
    val panes = everyPane.filter { !it.support }
    val supporting = everyPane.filter { it.support }
    val closed = panes.count { it.on }
    // Today's gold ring: every look at the shield counts (UnrotRings).
    RecordRings(panes.isNotEmpty() && closed == panes.size)
    val firstOpen = panes.firstOrNull { !it.on }
    val sitesOn = panes.first { it.key == "sites" }.on
    val stepsLeft = setupStepsLeft(state)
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

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 32.dp)
    ) {
        // The shield in its ring of five panes, how many are closed, and one sentence.
        item(key = "big") { EnterRise(0) {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.coachTarget("shield-ring")) { PaneRing(panes.map { it.on }, panes.indexOfFirst { !it.on }) { ShieldMark(warn = firstOpen != null) } }
                Text(
                    stringResource(R.string.us_ring_count, closed, panes.size),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    color = if (firstOpen != null) Amber else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    stringResource(if (app.hisn.core.ShieldVerdict.closed(sitesOn, closed - (if (sitesOn) 1 else 0))) R.string.us_closed else R.string.us_open_sites),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 25.sp, lineHeight = 29.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp).semantics { heading() }
                )
                Text(
                    if (firstOpen == null) stringResource(R.string.us_all_working, panes.size)
                    else pluralStringResource(R.plurals.us_ring_open, panes.size - closed, panes.size - closed),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = muted, textAlign = TextAlign.Center, modifier = Modifier.widthIn290()
                )
            }
        } }

        if (vpnConflict) item(key = "vpn") { EnterRise(2) {
            Box(Modifier.padding(top = 10.dp)) {
                UnrotVpnConflict(onSettings = { state.openPhoneSetting("vpn") }, onKeep = { state.dns.set(false) })
            }
        } }







        // The five panes as the one list: the next one to close is open, with its one button.
        item(key = "panes") { EnterRise(2) {
            val shape = RoundedCornerShape(24.dp)
            Column(Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)) {
                (panes + supporting).forEachIndexed { index, pane ->
                    val toggle = pane.toggle
                    val isNext = pane === firstOpen
                    val act = {
                        val step = paneStep(pane.key)
                        if (!pane.on && step != null && steps.any { it.key == step && !it.done }) { haptics.tap(); guide = step.name }
                        // Words are on but the guard that reads them is off: setting them on again would do nothing.
                        else if (pane.key == "words" && !pane.on && state.tags.on) { haptics.tap(); guide = SetupStepKey.Watch.name }
                        else if (toggle != null && pane.on) {
                            if (locked) { haptics.reject(); snackbar(HisnMessage(refused)) } else { haptics.toggle(false); toggle(false) }
                        } else { haptics.confirm(); pane.fix() }
                    }
                    if (pane.support && index == panes.size) Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.background))
                    else if (index > 0 && !isNext) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
                    Column(
                        Modifier.fillMaxWidth()
                            .then(if (isNext) Modifier.coachTarget("shield-next")
                                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = .11f), MaterialTheme.colorScheme.primary.copy(alpha = .03f))))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .38f), if (index == 0) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp) else RoundedCornerShape(0.dp))
                                else Modifier.clickable(role = Role.Button, onClick = act))
                            .padding(horizontal = 14.dp, vertical = if (isNext) 13.dp else 11.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(pane.icon), contentDescription = null, modifier = Modifier.size(36.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(pane.title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                // The same reason under each switch as on "Close your glass" (UnrotNewPages.kt).
                                val why = when (pane.key) { "apps" -> R.string.cg_why_apps; "sites" -> R.string.cg_why_sites; "words" -> R.string.cg_why_words; else -> null }
                                Text(if (why != null) stringResource(why) else pane.body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = muted,
                                    maxLines = if (why != null) 2 else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            when {
                                isNext -> Text(stringResource(R.string.us_next),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = Amber)
                                pane.on && toggle != null -> UnrotSwitch(true) { want ->
                                    if (!want && locked) { haptics.reject(); snackbar(HisnMessage(refused)) } else { haptics.toggle(want); toggle(want) }
                                }
                                pane.on -> Box(Modifier.size(24.dp).background(Color(0x299FD07A), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF9FD07A), modifier = Modifier.size(15.dp))
                                }
                                toggle != null -> UnrotSwitch(false) { act() }
                                else -> Chevron()
                            }
                        }
                        if (isNext) {
                            Text(
                                stringResource(pane.title) + " " + stringResource(pane.offReason) + ".",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .82f), modifier = Modifier.padding(top = 9.dp, bottom = 11.dp)
                            )
                            GoldButton(stringResource(R.string.us_fix), onClick = act)
                        }
                    }
                }
            }
        } }
        // The maker's battery setting is not a pane: it keeps the panes running.
        steps.firstOrNull { it.key == SetupStepKey.Battery && !it.done }?.let {
            item(key = "battery") { EnterRise(3) {
                Box(Modifier.padding(top = 10.dp)) {
                    ListRow(R.drawable.unrot_3d_flash, stringResource(R.string.us_keep_running),
                        stringResource(R.string.us_keep_running_body), trailing = { Chevron() }) { haptics.tap(); guide = SetupStepKey.Battery.name }
                }
            } }
        }
        // Numbers that make the list real.
        item(key = "numbers") { EnterRise(3) {
            val locale = appLocale()
            val format = java.text.NumberFormat.getIntegerInstance(locale)
            val sites = BuildConfig.DOMAIN_SEED_COUNT
            val pages = remember(state.blockedLookups) {
                StepIns.range(context, LocalDate.now().minusDays(6), LocalDate.now())[StepIns.ADULT] ?: 0
            }
            val requests = remember(state.blockedLookups) { StepIns.keptOutToday(context) }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoverTile(if (sites >= 10_000) "${format.format(sites / 1000)}k" else format.format(sites),
                    // "closed" only while the website filter pane is on, the same reading the verdict above uses.
                    stringResource(if (sitesOn) R.string.us_num_sites else R.string.us_num_sites_ready)) { onOpen("lists") }
                CoverTile(format.format(pages), stringResource(R.string.us_num_pages)) { onOpen("progress") }
                CoverTile(if (state.runtime.dnsAttached) format.format(requests) else "–", stringResource(R.string.us_num_requests)) { onOpen("diagnostics") }
            }
        } }
        item(key = "lists-h") { EnterRise(4) { SectionTitle(stringResource(R.string.us_own_lists)) } }
        item(key = "lists") { EnterRise(5) {
            ListRow(R.drawable.unrot_3d_notebook, stringResource(R.string.us_always),
                stringResource(R.string.us_always_body, state.domains.size, state.words.size, state.blockedApps.size),
                trailing = { Chevron() }) { haptics.tap(); onOpen("lists") }
        } }


        item(key = "more-h") { EnterRise(0) { SectionTitle(stringResource(R.string.us_more)) } }
        item(key = "more-lock") { EnterRise(0) {
            ListRow(R.drawable.unrot_3d_lock, stringResource(R.string.us_lock_row), stringResource(R.string.us_lock_row_body),
                trailing = { Chevron() }) { haptics.tap(); onOpen("lock") }
        } }
        item(key = "more-images") { EnterRise(0) {
            val supported = android.os.Build.VERSION.SDK_INT >= 34
            ListRow(R.drawable.unrot_3d_magic_trick, stringResource(R.string.us_images),
                stringResource(if (supported) R.string.us_images_body else R.string.shield_row_images_unsupported),
                trailing = { UnrotSwitch(state.images.on, enabled = supported) { want ->
                    if (!want && locked) { haptics.reject(); snackbar(HisnMessage(refused)) } else state.images.set(want)
                } }
            ) { if (supported) { if (state.images.on && locked) snackbar(HisnMessage(refused)) else state.images.set(!state.images.on) } }
        } }
        if (android.os.Build.VERSION.SDK_INT >= 34) item(key = "more-faces") { EnterRise(0) {
            var mode by remember { mutableStateOf(PersonBlur.mode(context)) }
            val on = state.images.on && PersonBlur.on(mode)
            ListRow(R.drawable.unrot_3d_eye, stringResource(R.string.us_faces),
                if (state.images.on) stringResource(PersonBlur.label(mode)) else stringResource(R.string.us_faces_body),
                trailing = { UnrotSwitch(on, enabled = state.images.on) { want ->
                    if (!want && locked) { snackbar(HisnMessage(refused)); return@UnrotSwitch }
                    PersonBlur.set(context, if (want) PersonBlur.ALL else PersonBlur.OFF); mode = PersonBlur.mode(context)
                } }
            ) {
                if (!state.images.on) return@ListRow
                if (on && locked) { snackbar(HisnMessage(refused)); return@ListRow }
                PersonBlur.set(context, if (on) PersonBlur.OFF else PersonBlur.ALL); mode = PersonBlur.mode(context)
            }
        } }
        item(key = "more-private") { EnterRise(0) {
            var on by remember { mutableStateOf(PrivateTabsStore.on(context)) }
            ListRow(R.drawable.unrot_3d_lock, stringResource(R.string.us_private), stringResource(R.string.us_private_body),
                trailing = { UnrotSwitch(on) { want -> if (PrivateTabsStore.set(context, want)) on = want else snackbar(HisnMessage(refused)) } }
            ) { if (PrivateTabsStore.set(context, !on)) on = !on else snackbar(HisnMessage(refused)) }
        } }
        item(key = "more-guardian") { EnterRise(0) {
            ListRow(R.drawable.unrot_3d_hand, stringResource(R.string.us_guardian), stringResource(R.string.us_guardian_body),
                trailing = { Chevron() }) { haptics.tap(); state.openGuardian() }
        } }
        item(key = "more-bypass") { EnterRise(0) {
            ListRow(R.drawable.unrot_3d_bulb, stringResource(R.string.us_bypass), stringResource(R.string.us_bypass_body),
                trailing = { Chevron() }) { haptics.tap(); onOpen("info:bypass") }
        } }
    }
}

private fun Modifier.widthIn290(): Modifier = this.then(Modifier.padding(horizontal = 18.dp))

/** The shield object with its own soft glow, amber when a pane is open. */
/** The setup guide that belongs to a pane, where there is one with pictures of Android's own screens. */
private fun paneStep(key: String): SetupStepKey? = when (key) {
    "apps" -> SetupStepKey.Watch
    "sites" -> SetupStepKey.Sites
    "usage" -> SetupStepKey.Usage
    else -> null
}

/**
 * The five panes as a ring around the shield: gold when closed, the next one to close pulsing
 * in ember, the rest quiet. It fills as the panes close.
 */
@Composable
private fun PaneRing(on: List<Boolean>, next: Int, content: @Composable () -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "pane ring")
    val beat by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "beat")
    val fill = grow(1f, 200)
    Box(
        Modifier.size(196.dp).drawBehind {
            val w = 7.dp.toPx(); val inset = w / 2 + 2.dp.toPx()
            val arc = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
            val at = androidx.compose.ui.geometry.Offset(inset, inset)
            val each = 360f / on.size; val gap = 12f
            val whole = on.all { it }
            val light = if (whole) Color(0xFFE7C684) else Amber
            drawCircle(Brush.radialGradient(listOf(light.copy(alpha = .20f), Color.Transparent), radius = size.minDimension * .95f), radius = size.minDimension * .95f)
            on.forEachIndexed { i, closed ->
                val start = -90f + i * each + gap / 2
                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawArc(if (closed) Color(0xFF3D3D42) else Amber.copy(alpha = .22f), start, each - gap, false, at, arc, style = stroke)
                when {
                    closed -> {
                        drawArc(Color(0xFFE7C684).copy(alpha = .22f * fill), start, (each - gap) * fill, false, at, arc,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(w * 2.4f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        drawArc(Brush.linearGradient(listOf(Color(0xFFF7E6BB), Color(0xFFCFA558))), start, (each - gap) * fill, false, at, arc, style = stroke)
                    }
                    i == next -> drawArc(Amber.copy(alpha = if (reduce) .8f else .35f + .55f * beat), start, each - gap, false, at, arc, style = stroke)
                }
            }
        },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun ShieldMark(warn: Boolean) {
    val gold = MaterialTheme.colorScheme.primary
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "shield glow")
    val g by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2250, easing = LinearEasing), RepeatMode.Reverse), label = "glow")
    val glow = if (warn) Amber else gold
    Box(
        Modifier.size(160.dp).drawBehind {
            val a = .20f + (if (reduce) .5f else g) * .10f
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = a), Color.Transparent), radius = size.minDimension * .46f),
                radius = size.minDimension * .46f)
        },
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null,
            colorFilter = if (warn) OpenShieldFilter else null, alpha = if (warn) .62f else 1f, modifier = Modifier.size(122.dp))
    }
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
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), modifier = Modifier.weight(1f).semantics { heading() })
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

    UnrotPage(stringResource(R.string.us_title), stringResource(R.string.ul_title), stringResource(R.string.ul_sub, siteCount), onBack) {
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
    val ends = base.plusDays(days.toLong()).format(DateTimeFormatter.ofPattern("EEEE d MMMM 'at' HH:mm", locale))
    val length = resources.getQuantityString(R.plurals.days, days, days)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    UnrotPage(
        stringResource(R.string.us_title), stringResource(R.string.us_pane_lock), stringResource(R.string.ulk_sub), onBack,
        bottom = {
            GoldButton(
                if (active) stringResource(R.string.ulk_button_extend, length) else stringResource(R.string.ulk_for, length),
                enabled = state.hasRestrictions
            ) { haptics.confirm(); state.startLock(days) }
        }
    ) {
        item(key = "card") {
            Column(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(painterResource(R.drawable.unrot_3d_lock), contentDescription = null, modifier = Modifier.size(56.dp))
                Text(if (active) stringResource(R.string.ulk_active) else stringResource(R.string.ulk_for, length),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), textAlign = TextAlign.Center)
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
