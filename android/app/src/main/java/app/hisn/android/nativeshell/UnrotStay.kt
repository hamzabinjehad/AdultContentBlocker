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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.BuildConfig
import app.hisn.android.Edition
import app.hisn.android.R
import app.hisn.android.Stay
import app.hisn.android.StayAdb
import app.hisn.core.StaySetup
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Make Unrot stay" (design/unrot-premium-2026-11-25/stay-v1): the offer, the five steps with
 * the next one open, and the "held by Android" page. Every tick on the steps is a fact read from
 * the phone, so leaving for Settings and coming back always shows where things really stand.
 */

private val Ember = Color(0xFFF1A67C)
private val Ok = Color(0xFF9FD07A)

@Composable
private fun appName(): String = if (appLocale().language == "ar") Edition.NAME_AR else Edition.NAME

@Composable
internal fun UnrotStayScreen(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var owner by remember { mutableStateOf(Stay.isOwner(context)) }
    var started by rememberSaveable { mutableStateOf(false) }
    when {
        owner -> StayDone(state, onBack, onOpen)
        started && Stay.onPhone -> StaySteps(state, onBack = { started = false }, onOwner = { owner = true; state.refreshAll() })
        else -> StayOffer(state, onBack, onStart = { started = true })
    }
}

@Composable
private fun StayFrame(onBack: () -> Unit, corner: String?, bottom: @Composable () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.background, contentColor = scheme.onBackground, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 20.dp, top = 4.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.stay_back)) }
                if (corner != null) Text(corner, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold),
                    color = scheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, content = content)
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { bottom() }
        }
    }
}

/** The steps as a ring around the object: gold when done, the next one pulsing in ember. */
@Composable
private fun StayRing(done: List<Boolean>, next: Int, icon: Int) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "stay ring")
    val beat by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "beat")
    val fill = grow(1f, 200)
    Box(
        Modifier.padding(top = 6.dp).size(156.dp).drawBehind {
            if (done.isEmpty()) return@drawBehind
            val w = 6.5.dp.toPx(); val inset = w / 2 + 2.dp.toPx()
            val arc = Size(size.width - inset * 2, size.height - inset * 2); val at = Offset(inset, inset)
            val each = 360f / done.size; val gap = if (done.size == 1) 0f else 12f
            val stroke = Stroke(w, cap = StrokeCap.Round)
            done.forEachIndexed { i, ok ->
                val start = -90f + i * each + gap / 2
                drawArc(Color(0xFF3D3D42), start, each - gap, false, at, arc, style = stroke)
                when {
                    ok -> drawArc(Brush.linearGradient(listOf(Color(0xFFF7E6BB), Color(0xFFCFA558))), start, (each - gap) * fill, false, at, arc, style = stroke)
                    i == next -> drawArc(Ember.copy(alpha = if (reduce) .8f else .35f + .55f * beat), start, each - gap, false, at, arc, style = stroke)
                }
            }
        },
        contentAlignment = Alignment.Center
    ) { Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(if (done.isEmpty()) 132.dp else 100.dp)) }
}

@Composable
private fun StayHead(tag: String?, tagColor: Color, head: String, line: String?) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (tag != null) Text(tag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold), color = tagColor)
        Text(head, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 25.sp, lineHeight = 30.sp), textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp).semantics { heading() })
        if (line != null) Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 10.dp, end = 10.dp))
    }
}

@Composable
private fun StayCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .07f), shape)) { content() }
}

@Composable
private fun StayRow(icon: Int, title: String, body: String, divider: Boolean, trailing: @Composable () -> Unit = {}) {
    Column {
        if (divider) Box(Modifier.padding(start = 60.dp).fillMaxWidth().heightIn(min = 1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .07f)))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold))
                if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing()
        }
    }
}

@Composable
private fun Tick() {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Ok.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.stay_on), tint = Ok, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun Number(n: Int) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        Text("$n", style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The open step: its reason, anything in the way, and its one gold button. */
@Composable
private fun StayOpenStep(icon: Int, title: String, sub: String, why: String, warn: String?, button: String?, busy: Boolean,
                         extra: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(gold.copy(alpha = .10f), gold.copy(alpha = .03f))))
        .border(1.dp, gold.copy(alpha = .38f), RoundedCornerShape(2.dp)).padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold))
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(R.string.stay_next).uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold), color = Ember)
        }
        Text(why, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .82f),
            modifier = Modifier.padding(top = 9.dp, bottom = 11.dp))
        extra()
        if (warn != null) Text(warn, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = Ember,
            modifier = Modifier.padding(bottom = 11.dp))
        if (button != null) GoldButton(if (busy) stringResource(R.string.stay_working) else button, enabled = !busy, onClick = onClick)
    }
}

// 1 · The offer

@Composable
private fun StayOffer(state: HisnState, onBack: () -> Unit, onStart: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val name = appName()
    val locale = appLocale()
    val remaining = state.lockRemainingMillis
    val ends = remember(remaining) { LocalDateTime.now().plusSeconds(remaining.coerceAtLeast(0L) / 1000L).format(DateTimeFormatter.ofPattern(datePattern("EEE d MMM, HH:mm"), locale)) }
    StayFrame(onBack, corner = null, bottom = {
        when {
            Stay.onPhone -> {
                GoldButton(stringResource(R.string.stay_go_phone)) { haptics.confirm(); onStart() }
                RaisedButton(stringResource(R.string.stay_go_computer)) { haptics.tap(); state.openUninstall() }
            }
            else -> {
                Text(stringResource(if (BuildConfig.SELF_PROTECTION) R.string.stay_old_android else R.string.stay_play),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                GoldButton(stringResource(R.string.stay_go_computer)) { haptics.tap(); state.openUninstall() }
            }
        }
    }) {
        item(key = "hero") { StayRing(emptyList(), -1, R.drawable.unrot_3d_key) }
        item(key = "head") { StayHead(null, Ember, stringResource(R.string.stay_title, name), stringResource(R.string.stay_offer_line, name)) }
        item(key = "facts") {
            StayCard {
                if (remaining > 0L) StayRow(R.drawable.unrot_3d_lock, stringResource(R.string.stay_offer_held, ends), stringResource(R.string.stay_offer_held_body), false)
                else StayRow(R.drawable.unrot_3d_lock, stringResource(R.string.stay_offer_held_none), stringResource(R.string.stay_offer_held_none_body), false)
                StayRow(R.drawable.unrot_3d_people, stringResource(R.string.stay_offer_accounts), stringResource(R.string.stay_offer_accounts_body), true)
                StayRow(R.drawable.unrot_3d_lifebuoy, stringResource(R.string.stay_offer_back), stringResource(R.string.stay_offer_back_body), true)
            }
        }
    }
}

// 2 and 3 · The steps

@Composable
private fun StaySteps(state: HisnState, onBack: () -> Unit, onOwner: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = rememberHisnHaptics()
    val scope = rememberCoroutineScope()
    val name = appName()
    var developer by remember { mutableStateOf(Stay.developerOn(context)) }
    var wireless by remember { mutableStateOf(Stay.wirelessOn(context)) }
    var paired by remember { mutableStateOf(Stay.paired(context)) }
    var pairResult by remember { mutableIntStateOf(Stay.pairResult(context)) }
    var blockers by remember { mutableStateOf<Stay.Blockers?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }

    // The phone is asked again every two seconds while this page is open; nothing is assumed.
    // Everything slow happens while the person is still reading: the key, the libraries, the port.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val warm = Thread { StayAdb.warm(context.applicationContext) }.apply { start() }
        onDispose { StayAdb.cool() }
    }
    val readsCode = remember { Stay.canReadCode(context) }
    LaunchedEffect(Unit) {
        var round = 0
        while (true) {
            developer = Stay.developerOn(context)
            wireless = Stay.wirelessOn(context)
            paired = Stay.paired(context)
            pairResult = Stay.pairResult(context)
            if (Stay.isOwner(context)) { onOwner(); return@LaunchedEffect }
            // Accounts are asked for while they are the open question; once the list is clear the
            // check slows down, and the handover itself is the final word.
            round++
            if (developer && wireless && paired && !busy && (blockers?.clear != true || round % 8 == 0)) {
                val read = withContext(Dispatchers.IO) { Stay.blockers(context) }
                if (!busy) blockers = read
                if (read.needsPairing) paired = false
            }
            delay(1000)
        }
    }

    var autoTried by remember { mutableStateOf(false) }
    val accounts = blockers?.accounts
    val users = blockers?.extraUsers.orEmpty()
    val left = if (!paired || accounts == null) -1 else accounts.size + users.size
    val next = StaySetup.next(developer, wireless, paired, left)
    val done = listOf(developer, developer && wireless, developer && wireless && paired, next == StaySetup.Step.HANDOVER, false)
    val accountsOpen = next == StaySetup.Step.ACCOUNTS
    // The last step needs no tap: as soon as nothing is in the way, the key is handed over. The
    // button stays for a second try after a refusal.
    LaunchedEffect(next) {
        if (next == StaySetup.Step.HANDOVER && !busy && !autoTried) {
            autoTried = true; busy = true; failure = null
            val outcome = withContext(Dispatchers.IO) { Stay.handOver(context) }
            busy = false
            when (outcome.result) {
                StaySetup.Handover.DONE, StaySetup.Handover.ALREADY -> onOwner()
                StaySetup.Handover.ACCOUNTS -> failure = resources.getString(R.string.stay_fail_accounts)
                StaySetup.Handover.USERS -> failure = resources.getString(R.string.stay_fail_users)
                StaySetup.Handover.OTHER_OWNER -> failure = resources.getString(R.string.stay_fail_owner, name)
                StaySetup.Handover.MAKER_SWITCH -> failure = resources.getString(R.string.stay_fail_maker)
                StaySetup.Handover.FAILED -> failure = resources.getString(R.string.stay_fail_other, outcome.detail)
                null -> failure = resources.getString(R.string.stay_fail_reach)
            }
        }
    }

    StayFrame(onBack, corner = stringResource(R.string.stay_step_of, next.ordinal + 1, 5), bottom = {
        Text(stringResource(R.string.stay_stuck), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { haptics.tap(); state.openUninstall() }.padding(8.dp))
    }) {
        item(key = "hero") { StayRing(done, next.ordinal, if (accountsOpen) R.drawable.unrot_3d_people else R.drawable.unrot_3d_key) }
        item(key = "head") {
            if (accountsOpen && accounts != null) StayHead(
                when (left) { 0 -> stringResource(R.string.stay_acc_count_none); 1 -> stringResource(R.string.stay_acc_count_one); else -> stringResource(R.string.stay_acc_count, left) },
                Ember, stringResource(R.string.stay_acc_head), null)
            else StayHead(stringResource(R.string.stay_done_of, done.count { it }, 5), Ember, stringResource(R.string.stay_steps_head, name), null)
        }
        item(key = "steps") {
            StayCard {
                // 1 · developer options
                if (next == StaySetup.Step.DEVELOPER) StayOpenStep(R.drawable.unrot_3d_toggle, stringResource(R.string.stay_s_dev), stringResource(R.string.stay_off),
                    stringResource(R.string.stay_s_dev_why), null, stringResource(R.string.stay_s_dev_go), false) { haptics.confirm(); Stay.openAboutPhone(context) }
                else StayRow(R.drawable.unrot_3d_toggle, stringResource(R.string.stay_s_dev), stringResource(R.string.stay_on), false) { Tick() }

                // 2 · wireless debugging
                when {
                    next == StaySetup.Step.WIRELESS -> StayOpenStep(R.drawable.unrot_3d_wave, stringResource(R.string.stay_s_wifi), stringResource(R.string.stay_s_wifi_sub),
                        stringResource(R.string.stay_s_wifi_why), null, stringResource(R.string.stay_s_wifi_go), false) { haptics.confirm(); Stay.openWireless(context) }
                    done[1] -> StayRow(R.drawable.unrot_3d_wave, stringResource(R.string.stay_s_wifi), stringResource(R.string.stay_on), true) { Tick() }
                    else -> StayRow(R.drawable.unrot_3d_wave, stringResource(R.string.stay_s_wifi), stringResource(R.string.stay_s_wifi_sub), true) { Number(2) }
                }

                // 3 · pairing
                when {
                    next == StaySetup.Step.PAIR -> StayOpenStep(R.drawable.unrot_3d_handset, stringResource(R.string.stay_s_pair), stringResource(R.string.stay_s_pair_sub),
                        stringResource(if (readsCode) R.string.stay_s_pair_why_auto else R.string.stay_s_pair_why, name),
                        when (pairResult) { StayAdb.NO_DIALOG -> stringResource(R.string.stay_s_pair_nodialog); StayAdb.WRONG_CODE, StayAdb.PAIR_ERROR -> stringResource(R.string.stay_s_pair_wrong); else -> null },
                        stringResource(R.string.stay_s_pair_go), false) {
                        haptics.confirm()
                        // The code is typed into a notification, so that permission comes first.
                        val allowed = android.os.Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (allowed) Stay.startPairing(context) else state.openPermission("notifications")
                    }
                    done[2] -> StayRow(R.drawable.unrot_3d_handset, stringResource(R.string.stay_s_pair), stringResource(R.string.stay_s_pair_done), true) { Tick() }
                    else -> StayRow(R.drawable.unrot_3d_handset, stringResource(R.string.stay_s_pair), stringResource(R.string.stay_s_pair_sub), true) { Number(3) }
                }

                // 4 · accounts
                when {
                    accountsOpen -> StayOpenStep(R.drawable.unrot_3d_people, stringResource(R.string.stay_s_acc),
                        if (left > 0) stringResource(R.string.stay_s_acc_left, left) else "",
                        stringResource(R.string.stay_acc_why),
                        when {
                            blockers?.reachable == false -> stringResource(R.string.stay_acc_unreachable)
                            users.isNotEmpty() -> stringResource(R.string.stay_acc_users)
                            else -> null
                        },
                        stringResource(R.string.stay_acc_go), false,
                        extra = {
                            accounts.orEmpty().forEach { line ->
                                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                                        Text(line.service.take(1).uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(if (line.detail.isEmpty()) line.service else line.service + " · " + line.detail,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text(stringResource(R.string.stay_acc_in), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Ember)
                                }
                            }
                        }) { haptics.confirm(); Stay.openAccounts(context) }
                    done[3] -> StayRow(R.drawable.unrot_3d_people, stringResource(R.string.stay_s_acc), stringResource(R.string.stay_s_acc_none), true) { Tick() }
                    else -> StayRow(R.drawable.unrot_3d_people, stringResource(R.string.stay_s_acc), stringResource(R.string.stay_s_acc_unknown), true) { Number(4) }
                }

                // 5 · the key
                if (next == StaySetup.Step.HANDOVER) StayOpenStep(R.drawable.unrot_3d_key, stringResource(R.string.stay_s_key), stringResource(R.string.stay_s_key_sub, name),
                    stringResource(R.string.stay_s_key_why, name), failure, stringResource(R.string.stay_s_key_go), busy) {
                    haptics.confirm(); busy = true; failure = null; autoTried = true
                    scope.launch {
                        val outcome = withContext(Dispatchers.IO) { Stay.handOver(context) }
                        busy = false
                        when (outcome.result) {
                            StaySetup.Handover.DONE, StaySetup.Handover.ALREADY -> onOwner()
                            StaySetup.Handover.ACCOUNTS -> failure = resources.getString(R.string.stay_fail_accounts)
                            StaySetup.Handover.USERS -> failure = resources.getString(R.string.stay_fail_users)
                            StaySetup.Handover.OTHER_OWNER -> failure = resources.getString(R.string.stay_fail_owner, name)
                            StaySetup.Handover.MAKER_SWITCH -> failure = resources.getString(R.string.stay_fail_maker)
                            StaySetup.Handover.FAILED -> failure = resources.getString(R.string.stay_fail_other, outcome.detail)
                            null -> failure = resources.getString(R.string.stay_fail_reach)
                        }
                    }
                }
                else StayRow(R.drawable.unrot_3d_key, stringResource(R.string.stay_s_key), stringResource(R.string.stay_s_key_sub, name), true) { Number(5) }
            }
        }
        if (accountsOpen) {
            item(key = "pw") {
                Box(Modifier.padding(top = 12.dp)) {
                    StayCard { StayRow(R.drawable.unrot_3d_notebook, stringResource(R.string.stay_acc_pw), stringResource(R.string.stay_acc_pw_body), false) }
                }
            }
            item(key = "fine") {
                Text(stringResource(R.string.stay_acc_fine, name), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
    }
}

// 4 · Done

@Composable
private fun StayDone(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val name = appName()
    val locale = appLocale()
    // A handover done from the computer page reaches the app here, the first time this page opens.
    var ensured by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Stay.ensureGuards(context) }; ensured = true; state.refreshAll() }
    val held = remember(state.lockRemainingMillis, state.uninstallSummary, ensured) { Stay.held(context) }
    val running = held.remainingMillis > 0L
    val ends = remember(held.remainingMillis) { LocalDateTime.now().plusSeconds(held.remainingMillis.coerceAtLeast(0L) / 1000L).format(DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), locale)) }
    StayFrame(onBack, corner = null, bottom = {
        if (running) GoldButton(stringResource(R.string.stay_done_signin)) { haptics.confirm(); Stay.openAccounts(context) }
        else {
            GoldButton(stringResource(R.string.stay_done_lock)) { haptics.confirm(); onBack() }
            RaisedButton(stringResource(R.string.stay_done_signin)) { haptics.tap(); Stay.openAccounts(context) }
        }
        Text(stringResource(R.string.stay_done_fine), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }) {
        item(key = "hero") { StayRing(listOf(true), -1, R.drawable.unrot_3d_shield) }
        item(key = "head") {
            StayHead(stringResource(R.string.stay_done_tag), MaterialTheme.colorScheme.primary,
                if (running) stringResource(R.string.stay_done_head, name, ends) else stringResource(R.string.stay_done_head_idle, name),
                if (running) stringResource(R.string.stay_done_line, state.lockLabel) else stringResource(R.string.stay_done_line_idle, name))
        }
        item(key = "held") {
            StayCard {
                val yes = stringResource(R.string.stay_done_refuses); val later = stringResource(R.string.stay_done_waits)
                StayRow(R.drawable.unrot_3d_trash, stringResource(R.string.stay_done_delete), if (held.uninstall) yes else later, false) { if (held.uninstall) Tick() }
                StayRow(R.drawable.unrot_3d_globe, stringResource(R.string.stay_done_net), if (held.network) yes else later, true) { if (held.network) Tick() }
                StayRow(R.drawable.unrot_3d_battery, stringResource(R.string.stay_done_clock), if (held.clock) yes else later, true) { if (held.clock) Tick() }
                StayRow(R.drawable.unrot_3d_mobile, stringResource(R.string.stay_done_safe), if (held.safeMode) yes else later, true) { if (held.safeMode) Tick() }
            }
        }
    }
}
