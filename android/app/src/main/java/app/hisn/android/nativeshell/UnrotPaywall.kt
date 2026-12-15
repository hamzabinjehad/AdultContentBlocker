package app.hisn.android.nativeshell

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.PlusMoments
import app.hisn.android.R
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

/*
 * Unlure Plus paywalls (design/unlure-paywall-2026-12-06: index.html for the look, BUILD.md for the rules).
 *
 * One screen, four designs and four plan pairs, picked by [PlusTest]. Every design keeps the same
 * promises: prices and trial lengths are the store's own; the billed price is the largest price;
 * the terms sit under the button; "Continue with Free" is always there; Restore, Terms and Privacy
 * are on the page. Only what Plus really holds today is listed; unfinished features are not
 * advertised. Never shown on an urge, block, Breathe or Help screen.
 * Unlure only; English and German.
 */

private val PwPage = Color(0xFF09090A)
private const val TERMS_URL = "https://unlure.app/terms"
private const val PRIVACY_URL = "https://unlure.app/privacy"
private val Day: DateTimeFormatter
    get() = if (isGermanUi()) DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN) else DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** Feed minutes a day as days a year, the person's own number from setup; 0 when unknown. */
internal fun daysAYear(minutesADay: Int): Int = if (minutesADay <= 0) 0 else Math.round(minutesADay * 365f / 1440f)

/**
 * The paywall.
 *
 * @param minutesADay the person's daily feed minutes from setup, or 0.
 * @param onFree "Continue with Free", "Keep Free" or "Stay on Free": arms the gift for this arm, then leaves.
 * @param onDone leaves after Plus turned on ("Plus is on" → "Go to Today").
 * @param onAddRule "Add a rule" on "Plus is on"; null shows only "Go to Today".
 * @param hard the gate's paywall: no free exit anywhere, no "Basic keeps …" claims, and a 24-hour
 * offline pass only when the store itself cannot be reached ([UnlureGate]).
 */
@Composable
internal fun UnrotPaywall(
    store: PlusStore?, minutesADay: Int,
    onFree: () -> Unit, onDone: () -> Unit, onAddRule: (() -> Unit)? = null,
    hard: Boolean = false
) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val metadata = store?.metadata?.value.orEmpty()
    // With RevenueCat, its test arm arrives a moment after the store connects. Wait for it (at most
    // 2.5 s) before drawing, so the design never changes on screen; then the arm is kept for good.
    val mustWait = remember {
        store != null && app.hisn.android.BuildConfig.REVENUECAT_KEY.isNotBlank() && PlusTest.saved(context) == null
    }
    var waited by remember { mutableStateOf(!mustWait) }
    LaunchedEffect(Unit) { if (!waited) { kotlinx.coroutines.delay(2_500L); waited = true } }
    val settled = waited || metadata.isNotEmpty() || store?.reachable?.value == false
    val placement = remember(metadata, settled) { PlusTest.placement(context, metadata, keep = settled) }
    val all = store?.offers?.value.orEmpty().filter { !it.gift }
    val pair = remember(all, placement) { pairOffers(all, placement.plans) }
    var pickedPlan by rememberSaveable { mutableStateOf<String?>(null) }
    val picked = pair.offers.firstOrNull { it.plan.name == pickedPlan } ?: pair.offers.firstOrNull { it.plan == pair.first } ?: pair.offers.firstOrNull()
    var retry by remember { mutableStateOf(0) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(store, all.isEmpty(), retry) {
        slow = false
        if (all.isEmpty()) {
            kotlinx.coroutines.delay(12_000)
            slow = true
        }
    }
    var page by rememberSaveable { mutableStateOf(0) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<PlusOffer?>(null) }
    var bought by rememberSaveable { mutableStateOf(false) }
    val owned = remember(UnrotPlus.version.intValue) { UnrotPlus.active(context) }
    val ownedAtStart = remember { UnrotPlus.active(context) }
    LaunchedEffect(owned) {
        if (owned && !ownedAtStart && !bought) {
            pending?.let { UnrotPlus.trialStarted(context, it.trialDays); if (it.gift) PlusMoments.giftUsed(context) }
            bought = true
        }
    }
    // The offline pass ends a hard paywall as a purchase would; the gate itself lifts on the bump.
    val passed = remember(UnrotPlus.version.intValue) { hard && UnlureGate.passValid(context) }
    LaunchedEffect(passed) { if (passed) onDone() }
    val free = { haptics.tap(); PlusMoments.freeChosen(context, placement.gift); onFree() }
    val buy: (PlusOffer?) -> Unit = { offer ->
        haptics.confirm()
        val activity = context.pwActivity()
        if (activity != null && offer != null && store != null) { pending = offer; store.buy(activity, offer) }
    }
    BackHandler {
        when {
            bought -> onDone()
            sheet != null -> sheet = null
            page > 0 -> page--
            else -> sheet = "exit"
        }
    }

    PwFrame {
        if (bought) { PlusIsOn(pending, onDone, onAddRule); return@PwFrame }
        if (!settled) {
            Spacer(Modifier.weight(1f))
            StatusLine(stringResource(R.string.pw_loading))
            Spacer(Modifier.weight(1f))
            return@PwFrame
        }
        // An empty catalogue is not proof of being offline. Keep the existing pass policy.
        if (all.isEmpty() && (slow || store == null || !store.reachable.value)) {
            Spacer(Modifier.weight(1f))
            Glow(R.drawable.unlure_obj_key, 72.dp)
            S3Title(stringResource(R.string.pw_b_title), center = true, size = 27.sp)
            StatusLine(stringResource(R.string.pw_unreachable_hard))
            if (store != null) {
                SetupCta(stringResource(R.string.try_live_again), {
                    haptics.tap()
                    slow = false
                    retry++
                    store.retryOffers(context)
                })
                TextLink(stringResource(R.string.plus_restore), Modifier.fillMaxWidth()) {
                    pending = null
                    store.restore(context)
                }
            }
            if (!hard) TextLink(stringResource(R.string.pw_free), Modifier.fillMaxWidth(), free)
            else if (store == null || !store.reachable.value) {
                TextLink(stringResource(R.string.pw_pass), Modifier.fillMaxWidth()) { UnlureGate.grantPass(context) }
            }
            Spacer(Modifier.weight(1f))
            return@PwFrame
        }
        val status = when {
            store == null || !store.reachable.value -> stringResource(if (hard) R.string.pw_unreachable_hard else R.string.pw_unreachable)
            all.isEmpty() -> stringResource(R.string.pw_loading)
            else -> null
        }
        val ctx = PwContext(placement, pair, picked, status, minutesADay,
            hard = hard, unreachable = store == null || store.reachable.value == false,
            onPick = { haptics.tick(); pickedPlan = it.plan.name },
            onBuy = { buy(picked) }, onFree = free, onClose = { haptics.tap(); sheet = "exit" },
            onAll = { haptics.tap(); sheet = "all" }, onRestore = { haptics.tap(); pending = null; store?.restore(context) },
            onPass = { haptics.tap(); UnlureGate.grantPass(context) })
        when (placement.design) {
            PlusTest.Design.A -> DesignA(ctx)
            PlusTest.Design.B -> DesignB(ctx)
            PlusTest.Design.C -> if (page == 0) DesignC1(ctx) { haptics.nav(); page = 1 } else DesignB(ctx, journey = true)
            PlusTest.Design.D -> DesignD(ctx)
            PlusTest.Design.E -> DesignE(ctx)
            PlusTest.Design.F -> DesignF(ctx) { haptics.tap(); sheet = "cantpay" }
        }
    }
    PwSheet(sheet == "exit", onDismiss = { sheet = null }) {
        ExitSheet(placement.plans, all, hard = hard, onBuy = { buy(it) }, onFree = free, onBack = { haptics.tap(); sheet = null })
    }
    PwSheet(sheet == "all", onDismiss = { sheet = null }) {
        AllPlansSheet(all, picked) { buy(it) }
    }
    PwSheet(sheet == "cantpay", onDismiss = { sheet = null }) {
        CantPaySheet { sheet = null }
    }
}

/** What every design needs to draw itself. */
private class PwContext(
    val placement: PlusTest.Placement, val pair: Pair2, val picked: PlusOffer?, val status: String?, val minutes: Int,
    val hard: Boolean = false, val unreachable: Boolean = false,
    val onPick: (PlusOffer) -> Unit, val onBuy: () -> Unit, val onFree: () -> Unit, val onClose: () -> Unit,
    val onAll: () -> Unit, val onRestore: () -> Unit, val onPass: () -> Unit = {}
)

internal val PlusOffer.isTrialWeek: Boolean get() = plan == PlusPlan.WEEKLY && trialDays == 7
internal val PlusOffer.isMonthGift: Boolean get() = gift && trialDays == 30

@Composable
private fun purchaseLabel(offer: PlusOffer?): String = when {
    offer == null || offer.trialDays <= 0 -> stringResource(R.string.pw_continue)
    offer.isMonthGift -> stringResource(R.string.gift_h_go)
    offer.isTrialWeek -> stringResource(R.string.pw_e_go)
    else -> stringResource(R.string.pw_try, offer.trialDays)
}

internal fun savingAgainst(year: PlusOffer, other: PlusOffer?): Int? {
    if (year.plan != PlusPlan.YEARLY || year.currency.isBlank() || other == null || other.currency != year.currency) return null
    return when (other.plan) {
        PlusPlan.WEEKLY -> save(year.micros / 52, other.micros)
        PlusPlan.MONTHLY -> save(year.micros / 12, other.micros)
        else -> null
    }
}

@Composable
private fun TrialTimeline(offer: PlusOffer) {
    val today = LocalDate.now()
    val days = offer.trialDays
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).s3Lit(18.dp).padding(horizontal = 15.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TimeDot(R.drawable.unlure_obj_key, stringResource(R.string.pw_c_today), stringResource(R.string.pw_d_today))
        trialReminderDate(today, days)?.let { reminder ->
            TimeDot(R.drawable.unlure_obj_bell, reminder.format(Day), stringResource(R.string.pw_d_remind))
        }
        TimeDot(R.drawable.unlure_obj_star, today.plusDays(days.toLong()).format(Day),
            stringResource(R.string.pw_d_charge, pricePer(offer)))
    }
}

/** The two plans a test arm offers, in order, and the one picked first. */
internal class Pair2(val offers: List<PlusOffer>, val first: PlusPlan, val plans: PlusTest.Plans)

internal fun pairOffers(all: List<PlusOffer>, plans: PlusTest.Plans): Pair2 {
    val order = when (plans) {
        PlusTest.Plans.YM -> listOf(PlusPlan.YEARLY, PlusPlan.MONTHLY)
        PlusTest.Plans.WY -> listOf(PlusPlan.WEEKLY, PlusPlan.YEARLY)
        PlusTest.Plans.MY -> listOf(PlusPlan.MONTHLY, PlusPlan.YEARLY)
        PlusTest.Plans.YW -> listOf(PlusPlan.YEARLY, PlusPlan.WEEKLY)
    }
    var shown = order.mapNotNull { p -> all.firstOrNull { it.plan == p } }
    // A plan the store does not sell is left out; with neither, show what it does sell.
    if (shown.isEmpty()) shown = all.filter { it.plan != PlusPlan.LIFETIME }.take(2)
    if (shown.isEmpty()) shown = all.take(1)
    return Pair2(shown, shown.firstOrNull()?.plan ?: order.first(), plans)
}

// ─────────────────────────────── the four designs ───────────────────────────────

@Composable
private fun ColumnScope.DesignA(c: PwContext) {
    // The brass key, whole, over the title (best version, 7 Dec: as the iPhone's Plus page).
    Glow(R.drawable.unlure_obj_key, 76.dp)
    val days = daysAYear(c.minutes)
    // Hard mode never claims a free tier: the table's "Basic ✓" column would be a lie behind the gate.
    if (c.hard) S3Title(stringResource(R.string.pw_b_title), stringResource(R.string.pw_b_title_em), center = true, size = 25.sp, modifier = Modifier.padding(top = 8.dp))
    else if (days > 0) S3Title(stringResource(R.string.pw_a_title, days), stringResource(R.string.pw_a_title_em, days), center = true, size = 25.sp, modifier = Modifier.padding(top = 8.dp))
    else S3Title(stringResource(R.string.pw_a_title_plain), stringResource(R.string.pw_a_title_plain_em), center = true, size = 25.sp, modifier = Modifier.padding(top = 8.dp))
    if (c.hard) Features(hard = true)
    else Column(Modifier.fillMaxWidth().padding(top = 14.dp).s3Lit(18.dp).padding(horizontal = 14.dp, vertical = 6.dp)) {
        CompareRow("", stringResource(R.string.plo_col_free), stringResource(R.string.plo_col_plus), head = true)
        CompareRow(stringResource(R.string.pw_a_row_adult), "✓", "✓")
        CompareRow(stringResource(R.string.pw_a_row_help), "✓", "✓")
        CompareRow(stringResource(R.string.pw_a_row_rules), app.hisn.core.PlusGate.FREE_RULES.toString(), stringResource(R.string.pw_a_row_all), strong = true)
    }
    Spacer(Modifier.height(14.dp))
    PlanCards(c)
    Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
    BuyBlock(c, purchaseLabel(c.picked))
}

@Composable
private fun ColumnScope.DesignB(c: PwContext, journey: Boolean = false) {
    CloseRow(c.onClose)
    Glow(R.drawable.unlure_obj_key, 64.dp)
    when {
        journey -> S3Title(stringResource(R.string.pw_c_title2), stringResource(R.string.pw_c_title2_em), center = true, size = 27.sp)
        c.pair.plans == PlusTest.Plans.WY && c.picked?.isTrialWeek == true -> { S3Title(stringResource(R.string.pw_e_title), stringResource(R.string.pw_e_title_em), center = true, size = 27.sp); S3Sub(stringResource(R.string.pw_e_sub), center = true) }
        c.pair.plans == PlusTest.Plans.MY && c.picked?.plan == PlusPlan.MONTHLY -> { S3Title(stringResource(R.string.pw_f_title), stringResource(R.string.pw_f_title_em), center = true, size = 27.sp)
            c.picked?.trialDays?.takeIf { it > 0 }?.let { S3Sub(stringResource(R.string.pw_f_sub, it), center = true) } }
        else -> S3Title(stringResource(R.string.pw_b_title), stringResource(R.string.pw_b_title_em), center = true, size = 27.sp)
    }
    Features(hard = c.hard)
    // "Adult blocking is always included" reassures someone who keeps a free tier; the gate has none.
    if (!c.hard) Text(stringResource(R.string.pw_adult_free), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Ink2,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
    PlanCards(c)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        S3Tick(Modifier.size(13.dp)); Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.pw_no_commitment), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Gold2)
    }
    BuyBlock(c, purchaseLabel(c.picked) + " ›", allPlans = true)
}

@Composable
private fun ColumnScope.DesignC1(c: PwContext, onNext: () -> Unit) {
    CloseRow(c.onClose)
    S3Label(stringResource(R.string.pw_c_eyebrow), Modifier.align(Alignment.CenterHorizontally))
    val days = daysAYear(c.minutes)
    S3Title(if (days > 0) stringResource(R.string.pw_c_title, days) else stringResource(R.string.pw_c_title_plain),
        if (days > 0) stringResource(R.string.pw_a_title_em, days) else null, center = true, size = 27.sp, modifier = Modifier.padding(top = 6.dp))
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Stop(R.drawable.unrot_tree_sapling, stringResource(R.string.pw_c_today), stringResource(R.string.pw_c_s1), stringResource(R.string.pw_c_s1_plus), 0)
        Stop(R.drawable.unrot_tree_olive, stringResource(R.string.pw_c_day, today.plusDays(6).format(Day), 7), stringResource(R.string.pw_c_s2), null, 1)
        Stop(R.drawable.unrot_tree_oak, stringResource(R.string.pw_c_day, today.plusDays(13).format(Day), 14), stringResource(R.string.pw_c_s3), null, 2)
        Stop(R.drawable.unrot_tree_gold, stringResource(R.string.pw_c_day, today.plusDays(29).format(Day), 30), stringResource(R.string.pw_c_s4), null, 3)
    }
    Spacer(Modifier.weight(1f).heightIn(min = 20.dp))
    SetupCta(stringResource(R.string.pw_continue) + " ›", onNext)
    if (!c.hard) TextLink(stringResource(R.string.pw_free), Modifier.fillMaxWidth(), c.onFree)
    else if (c.unreachable) TextLink(stringResource(R.string.pw_pass), Modifier.fillMaxWidth(), c.onPass)
}

@Composable
private fun ColumnScope.DesignD(c: PwContext) {
    CloseRow(c.onClose)
    Glow(R.drawable.unlure_obj_bell, 84.dp)
    val offer = c.picked
    if (offer?.trialDays == 7) S3Title(stringResource(R.string.pw_d_title), stringResource(R.string.pw_d_title_em), center = true, size = 27.sp)
    else S3Title(stringResource(R.string.pw_b_title), stringResource(R.string.pw_b_title_em), center = true, size = 27.sp)
    if ((offer?.trialDays ?: 0) > 0) S3Sub(stringResource(R.string.pw_d_sub), center = true)
    if (offer != null && offer.trialDays > 0) TrialTimeline(offer)
    Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
    if (offer != null && offer.trialDays > 0) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        S3Tick(Modifier.size(14.dp)); Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.pw_d_no_payment), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = S3Ink)
    }
    // One plan in view; the others one tap away.
    if (c.pair.offers.size > 1) PlanCards(c) else if (c.status != null) StatusLine(c.status)
    BuyBlock(c, purchaseLabel(offer), allPlans = true, showStatus = false)
}

/**
 * E · the hybrid (owner, 10 Dec 2026, from design/unlure-paywall-2026-12-06/RESEARCH.md): A's own
 * number in the headline, D's trial timeline with its "no payment due now", B's three-row list and
 * commitment line. Everything on it is a piece the other arms already draw.
 */
@Composable
private fun ColumnScope.DesignE(c: PwContext) {
    CloseRow(c.onClose)
    Glow(R.drawable.unlure_obj_key, 64.dp)
    val days = daysAYear(c.minutes)
    if (days > 0) S3Title(stringResource(R.string.pw_a_title, days), stringResource(R.string.pw_a_title_em, days), center = true, size = 27.sp)
    else S3Title(stringResource(R.string.pw_b_title), stringResource(R.string.pw_b_title_em), center = true, size = 27.sp)
    val offer = c.picked
    if (offer != null && offer.trialDays > 0) TrialTimeline(offer)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        FeatureRow(R.drawable.unlure_obj_hourglass, stringResource(R.string.pw_feat_rules), if (c.hard) null else stringResource(R.string.pw_feat_rules_sub, app.hisn.core.PlusGate.FREE_RULES))
        FeatureRow(R.drawable.unrot_3d_target, stringResource(R.string.pw_feat_focus), if (c.hard) null else stringResource(R.string.pw_feat_focus_sub))
        FeatureRow(R.drawable.unrot_3d_bell, stringResource(R.string.pw_feat_report), null)
    }
    Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
    PlanCards(c)
    if (offer != null && offer.trialDays > 0) Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        S3Tick(Modifier.size(14.dp)); Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.pw_d_no_payment), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = S3Ink)
    }
    BuyBlock(c, purchaseLabel(offer), allPlans = true, showStatus = false)
}

/**
 * F · Hero (owner, 11 Dec, after the competitor's green paywall, in Unlure's dark and gold): the
 * tree under glass as the picture, one title, what Unlimited really gives as cards to swipe (no
 * invented ratings or reviews), two plans side by side, one big button, and a quiet "Can't pay
 * right now?" for anyone money would keep out.
 */
@Composable
private fun ColumnScope.DesignF(c: PwContext, onCantPay: () -> Unit) {
    CloseRow(c.onClose)
    Box(Modifier.fillMaxWidth().height(186.dp).drawBehind {
        drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .32f), Color.Transparent), center = center, radius = size.height * .75f), radius = size.height * .75f, center = center)
    }, contentAlignment = Alignment.Center) {
        // The painting's dark ground melts into the page: no square edge.
        Image(painterResource(R.drawable.unlure_jar3_tree), contentDescription = null, modifier = Modifier.height(176.dp)
            .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(Brush.radialGradient(0f to Color.Black, .62f to Color.Black, 1f to Color.Transparent, center = center, radius = size.minDimension / 2),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            })
    }
    S3Title(stringResource(R.string.pw_hero_title), stringResource(R.string.pw_hero_title_em), center = true, size = 29.sp)
    val days = daysAYear(c.minutes)
    if (days > 0) Text(stringResource(R.string.pw_hero_back, maxOf(1, days / 2)), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = S3Ink2,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    // What the person pays for, all of it, each with why it matters (owner, 11 Dec: "show what we
    // give and why the user should pay"). Every row is a working part of the app.
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).s3Lit(20.dp).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.pw_hero_included).uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
            color = S3Gold2, modifier = Modifier.padding(bottom = 4.dp))
        listOf(
            Triple(R.drawable.unlure_obj_eye, R.string.pw_hero_inc_adult, R.string.pw_hero_inc_adult_line),
            Triple(R.drawable.unlure_obj_hourglass, R.string.pw_hero_inc_rules, R.string.pw_hero_inc_rules_line),
            Triple(R.drawable.unlure_obj_infinity, R.string.pw_hero_inc_focus, R.string.pw_hero_inc_focus_line),
            Triple(R.drawable.unlure_obj_lifebuoy, R.string.pw_hero_inc_help, R.string.pw_hero_inc_help_line),
            Triple(R.drawable.unlure_obj_sprout, R.string.pw_hero_inc_tree, R.string.pw_hero_inc_tree_line),
            Triple(R.drawable.unlure_obj_bell, R.string.pw_hero_inc_report, R.string.pw_hero_inc_report_line)
        ).forEachIndexed { i, (art, title, line) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .06f)))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(art), contentDescription = null, modifier = Modifier.size(34.dp))
                Column {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold), color = S3Ink)
                    Text(stringResource(line), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = S3Ink3)
                }
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    PlanTiles(c)
    Spacer(Modifier.weight(1f).heightIn(min = 14.dp))
    c.picked?.let { Fine(paywallTerms(it)) }
    Spacer(Modifier.height(8.dp))
    SetupCta(stringResource(R.string.pw_continue), c.onBuy, enabled = c.picked != null)
    TextLink(stringResource(R.string.pw_cant_pay), Modifier.fillMaxWidth().padding(top = 2.dp), onCantPay)
    if (!c.hard) TextLink(stringResource(R.string.pw_free), Modifier.fillMaxWidth(), c.onFree)
    else if (c.unreachable) TextLink(stringResource(R.string.pw_pass), Modifier.fillMaxWidth(), c.onPass)
    Links(null, c.onRestore)
}

/** The two plans side by side, the first picked; greyed shapes while the store answers, never an empty gap. */
@Composable
private fun PlanTiles(c: PwContext) {
    if (c.pair.offers.isEmpty()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) { Box(Modifier.weight(1f).height(104.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF151413))) }
        }
        c.status?.let { StatusLine(it) }
        return
    }
    val week = c.pair.offers.firstOrNull { it.plan == PlusPlan.WEEKLY }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        c.pair.offers.forEach { o ->
            val selected = o === c.picked
            val saving = if (o.plan == PlusPlan.YEARLY) savingAgainst(o, week) else null
            val sub = when (o.plan) {
                PlusPlan.YEARLY -> money(o, o.micros / 52)?.let { stringResource(R.string.pw_a_week, it) }
                PlusPlan.WEEKLY -> stringResource(R.string.pw_hero_billed_weekly)
                PlusPlan.MONTHLY, PlusPlan.LIFETIME -> trialSub(o)
            }
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxWidth().heightIn(min = 104.dp).s3Lit(20.dp, selected = selected)
                    .clickable(role = Role.RadioButton) { c.onPick(o) }.semantics { this.selected = selected }
                    .padding(start = 14.dp, end = 14.dp, top = if (saving != null) 20.dp else 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(planName(o.plan).uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp),
                        color = if (selected) S3Gold2 else S3Ink3)
                    Text(o.price, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.SemiBold), color = S3Ink, maxLines = 1)
                    if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = S3Ink3, maxLines = 2)
                }
                if (saving != null) Text(stringResource(R.string.pw_hero_save, saving), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp),
                    color = Color(0xFF1C1404), modifier = Modifier.padding(start = 12.dp).offset(y = (-9).dp).clip(RoundedCornerShape(50)).background(S3Gold).padding(horizontal = 9.dp, vertical = 3.dp))
            }
        }
    }
}

/**
 * "Can't pay right now?": nobody is kept from protection by money. One honest way in: ask us, by
 * email, for a pass; we answer with a Play promo code. Nothing is sent by the app itself.
 */
@Composable
private fun ColumnScope.CantPaySheet(onClose: () -> Unit) {
    val context = LocalContext.current
    val subject = stringResource(R.string.pw_cant_pay_subject)
    Image(painterResource(R.drawable.unlure_obj_heart), null, Modifier.size(52.dp).align(Alignment.CenterHorizontally))
    S3Title(stringResource(R.string.pw_cant_pay_title), stringResource(R.string.pw_cant_pay_title_em), center = true, size = 24.sp)
    Text(stringResource(R.string.pw_cant_pay_body), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp), color = S3Ink2, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Spacer(Modifier.height(16.dp))
    SetupCta(stringResource(R.string.pw_cant_pay_ask), {
        runCatching {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:info@unlure.app"))
                .putExtra(android.content.Intent.EXTRA_SUBJECT, subject).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        onClose()
    })
    Fine(stringResource(R.string.pw_cant_pay_fine))
    TextLink(stringResource(R.string.pw_close), Modifier.fillMaxWidth(), onClose)
}

// ─────────────────────────────── pieces ───────────────────────────────

@Composable
private fun PwFrame(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .drawBehind {
                drawRect(PwPage)
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .13f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width / 2, -size.height * .05f), radius = size.width * 1.1f),
                    radius = size.width * 1.1f, center = androidx.compose.ui.geometry.Offset(size.width / 2, -size.height * .05f))
            }
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .heightIn(min = 640.dp),
        content = content
    )
}

@Composable
private fun CloseRow(onClose: () -> Unit) {
    val said = stringResource(R.string.pw_close)
    Box(Modifier.fillMaxWidth().height(40.dp)) {
        Box(Modifier.align(Alignment.CenterEnd).size(44.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = said }, contentAlignment = Alignment.Center) {
            Text("✕", color = S3Ink3, fontSize = 18.sp)
        }
    }
}

@Composable
private fun Glow(art: Int, size: Dp) {
    val float = s3Breath(4200)
    Box(Modifier.fillMaxWidth().height(size + 26.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 2.1f).drawBehind { drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .22f), Color.Transparent))) })
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(size)
            .graphicsLayer { translationY = -3.dp.toPx() * (float - .5f) * 2f })
    }
}


/** What Plus holds today; every row is a working benefit. */
@Composable
private fun Features(hard: Boolean = false) {
    // Every row is something PlusGate really opens in this version. The "Basic keeps …" note only
    // exists where a free tier does; the hard gate never shows one.
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).s3Lit(18.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
        FeatureRow(R.drawable.unlure_obj_hourglass, stringResource(R.string.pw_feat_rules), if (hard) null else stringResource(R.string.pw_feat_rules_sub, app.hisn.core.PlusGate.FREE_RULES))
        FeatureRow(R.drawable.unrot_3d_target, stringResource(R.string.pw_feat_focus), if (hard) null else stringResource(R.string.pw_feat_focus_sub))
        FeatureRow(R.drawable.unrot_3d_sun, stringResource(R.string.pw_feat_day), null)
        FeatureRow(R.drawable.unrot_3d_chart, stringResource(R.string.pw_feat_history), if (hard) null else stringResource(R.string.pw_feat_history_sub))
        FeatureRow(R.drawable.unrot_3d_book, stringResource(R.string.pw_feat_library), null)
        FeatureRow(R.drawable.unrot_3d_bell, stringResource(R.string.pw_feat_report), null)
    }
}

@Composable
private fun FeatureRow(art: Int, title: String, free: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = S3Ink, modifier = Modifier.weight(1f))
        if (free != null) Text(free, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = S3Ink3)
    }
}

@Composable
private fun CompareRow(label: String, free: String, plus: String, head: Boolean = false, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = if (head) 4.dp else 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = if (strong) S3Ink else S3Ink2, modifier = Modifier.weight(1f))
        Text(free, style = MaterialTheme.typography.bodySmall.copy(fontSize = if (head) 11.sp else 13.sp), color = if (head) S3Ink3 else S3Gold2.copy(alpha = if (free == "✓") 1f else .75f),
            textAlign = TextAlign.Center, modifier = Modifier.width(46.dp))
        Text(plus, style = MaterialTheme.typography.bodySmall.copy(fontSize = if (head) 11.sp else 13.sp, fontWeight = if (head) FontWeight.Normal else FontWeight.SemiBold),
            color = if (head) S3Ink3 else S3Gold2, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
    }
}

@Composable
private fun Stop(art: Int, day: String, line: String, plus: String?, index: Int) {
    Row(Modifier.fillMaxWidth().riseIn(index).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(60.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(day, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = S3Ink)
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3)
            if (plus != null) Text(plus, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Gold2)
        }
    }
}

@Composable
private fun TimeDot(art: Int, day: String, line: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Color(0xFF241F15)).drawBehind { drawCircle(S3Gold.copy(alpha = .75f), style = Stroke(1.5.dp.toPx())) },
            contentAlignment = Alignment.Center) { Image(painterResource(art), contentDescription = null, modifier = Modifier.size(18.dp)) }
        Column {
            Text(day, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = S3Ink)
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = S3Ink2)
        }
    }
}

@Composable
private fun PlanCards(c: PwContext) {
    if (c.pair.offers.isEmpty()) { c.status?.let { StatusLine(it) }; return }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        c.pair.offers.forEach { o -> PlanCard(o, selected = o === c.picked, sub = planSub(o, c.pair), badge = planBadge(o, c.pair)) { c.onPick(o) } }
    }
}

@Composable
internal fun PlanCard(offer: PlusOffer, selected: Boolean, sub: String?, badge: String?, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().s3Lit(15.dp, selected = selected)
            .clickable(role = Role.RadioButton, onClick = onPick).semantics { this.selected = selected }
            .heightIn(min = 56.dp).padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(18.dp).drawBehind {
            if (selected) { drawCircle(S3Gold); drawCircle(Color(0xFF1E1A11), radius = size.minDimension * .22f) }
            else drawCircle(S3Ink3, style = Stroke(1.5.dp.toPx()))
        })
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(planName(offer.plan), style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = S3Ink)
                if (!badge.isNullOrEmpty()) Text(badge, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp),
                    color = Color(0xFF1C1404), modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(S3Gold).padding(horizontal = 6.dp, vertical = 2.dp))
            }
            if (!sub.isNullOrEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = S3Ink3)
        }
        // The billed price is the largest price on the card.
        Column(horizontalAlignment = Alignment.End) {
            Text(offer.price, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold), color = S3Ink)
            Text(stringResource(perWord(offer.plan)), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = S3Ink3)
        }
    }
}

@Composable
private fun BuyBlock(c: PwContext, label: String, allPlans: Boolean = false, showStatus: Boolean = true) {
    if (showStatus && c.status != null && c.pair.offers.isNotEmpty()) StatusLine(c.status)
    Spacer(Modifier.height(10.dp))
    SetupCta(label, c.onBuy, enabled = c.picked != null)
    c.picked?.let { Fine(paywallTerms(it)) }
    // The gate shows no free exit; only a phone that truly cannot reach the store gets the day pass.
    if (!c.hard) TextLink(stringResource(R.string.pw_free), Modifier.fillMaxWidth().padding(top = 2.dp), c.onFree)
    else if (c.unreachable) TextLink(stringResource(R.string.pw_pass), Modifier.fillMaxWidth().padding(top = 2.dp), c.onPass)
    Links(if (allPlans) c.onAll else null, c.onRestore)
}

@Composable
internal fun Links(onAll: (() -> Unit)?, onRestore: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center) {
        if (onAll != null) SmallLink(stringResource(R.string.pw_all_plans), onAll)
        SmallLink(stringResource(R.string.pw_restore), onRestore)
        SmallLink(stringResource(R.string.pw_terms)) { context.openUrl(TERMS_URL) }
        SmallLink(stringResource(R.string.pw_privacy)) { context.openUrl(PRIVACY_URL) }
    }
}

@Composable
private fun SmallLink(text: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = S3Ink3,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 9.dp, vertical = 11.dp))
}

@Composable
internal fun TextLink(text: String, modifier: Modifier, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = S3Ink2, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp).padding(vertical = 12.dp))
}

@Composable
internal fun Fine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp), color = S3Ink3, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, start = 8.dp, end = 8.dp))
}

@Composable
private fun StatusLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
}

// ─────────────────────────────── sheets ───────────────────────────────

/** A sheet over the paywall, in its own dark look, with a scrim that closes it. */
@Composable
private fun PwSheet(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(Color(0x8C000000)).clickable(MutableInteractionSource(), null, onClick = onDismiss))
    }
    AnimatedVisibility(open, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(Color(0xFF151516))
                    .clickable(MutableInteractionSource(), null) {}.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.padding(bottom = 12.dp).size(38.dp, 4.dp).clip(CircleShape).background(Color(0x33FFFFFF)))
                content()
            }
        }
    }
}

@Composable
private fun ColumnScope.ExitSheet(plans: PlusTest.Plans, all: List<PlusOffer>, hard: Boolean = false, onBuy: (PlusOffer) -> Unit, onFree: () -> Unit, onBack: () -> Unit) {
    // Yearly first offers a month; month first offers a week; week first and yearly + weekly have nothing smaller.
    val smaller = when (plans) {
        PlusTest.Plans.YM -> all.firstOrNull { it.plan == PlusPlan.MONTHLY }
        PlusTest.Plans.MY -> all.firstOrNull { it.plan == PlusPlan.WEEKLY }
        else -> null
    }
    if (smaller == null) {
        Glow(R.drawable.unlure_obj_shield, 64.dp)
        // Hard: closing the sheet is the only way "back" — there is no free tier to keep.
        if (hard) {
            S3Title(stringResource(R.string.pw_exit_hard_title), stringResource(R.string.pw_exit_hard_title_em), center = true, size = 25.sp)
            S3Sub(stringResource(R.string.pw_exit_hard_sub), center = true)
            Spacer(Modifier.height(16.dp))
            SetupCta(stringResource(R.string.pw_back_to_plus), onBack)
            return
        }
        S3Title(stringResource(R.string.pw_exit_free), stringResource(R.string.pw_exit_free_em), center = true, size = 25.sp)
        S3Sub(stringResource(R.string.pw_exit_free_sub), center = true)
        Spacer(Modifier.height(16.dp))
        SetupCta(stringResource(R.string.pw_keep_free), onFree)
        TextLink(stringResource(R.string.pw_back_to_plus), Modifier.fillMaxWidth(), onBack)
        return
    }
    val month = smaller.plan == PlusPlan.MONTHLY
    S3Title(stringResource(if (month) R.string.pw_exit_year else R.string.pw_exit_month), stringResource(if (month) R.string.pw_exit_year_em else R.string.pw_exit_month_em), center = true, size = 25.sp)
    // The "or keep Basic" half of the sub only exists where Basic does.
    S3Sub(stringResource(if (hard) R.string.pw_exit_hard_sub else if (month) R.string.pw_exit_year_sub else R.string.pw_exit_month_sub), center = true)
    Spacer(Modifier.height(14.dp))
    PlanCard(smaller, selected = true, sub = trialSub(smaller), badge = null) {}
    Spacer(Modifier.height(12.dp))
    SetupCta(purchaseLabel(smaller), { onBuy(smaller) })
    Fine(paywallTerms(smaller))
    if (hard) TextLink(stringResource(R.string.pw_back_to_plus), Modifier.fillMaxWidth(), onBack)
    else TextLink(stringResource(R.string.pw_exit_stay), Modifier.fillMaxWidth(), onFree)
}

@Composable
private fun ColumnScope.AllPlansSheet(all: List<PlusOffer>, picked: PlusOffer?, onBuy: (PlusOffer) -> Unit) {
    var chosen by remember { mutableStateOf(picked ?: all.firstOrNull()) }
    S3Title(stringResource(R.string.pw_all_plans), center = true, size = 25.sp)
    Spacer(Modifier.height(14.dp))
    val order = listOf(PlusPlan.YEARLY, PlusPlan.MONTHLY, PlusPlan.WEEKLY, PlusPlan.LIFETIME)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        all.sortedBy { order.indexOf(it.plan) }.forEach { o ->
            PlanCard(o, selected = o === chosen, sub = if (o.plan == PlusPlan.LIFETIME) stringResource(R.string.pw_once_sub) else trialSub(o), badge = null) { chosen = o }
        }
    }
    Spacer(Modifier.height(12.dp))
    SetupCta(stringResource(R.string.pw_continue) + " ›", { chosen?.let(onBuy) }, enabled = chosen != null)
    chosen?.let { Fine(paywallTerms(it)) }
}

// ─────────────────────────────── after buying ───────────────────────────────

@Composable
private fun ColumnScope.PlusIsOn(offer: PlusOffer?, onDone: () -> Unit, onAddRule: (() -> Unit)?) {
    Spacer(Modifier.weight(1f))
    Glow(R.drawable.unlure_obj_key, 110.dp)
    S3Title(stringResource(R.string.pw_on_title), center = true, size = 30.sp)
    val n = offer?.trialDays ?: 0
    val today = LocalDate.now()
    // A trial of 3 days or more is promised its reminder (see UnlurePlusAlarm); shorter ones get the plain paid line.
    val reminder = trialReminderDate(today, n)
    S3Sub(if (reminder != null) stringResource(R.string.pw_on_trial, reminder.format(Day), today.plusDays(n.toLong()).format(Day)) else stringResource(R.string.pw_on_paid), center = true)
    Spacer(Modifier.weight(1f))
    if (onAddRule != null) { SetupCta(stringResource(R.string.pw_on_rule) + " ›", onAddRule); TextLink(stringResource(R.string.pw_on_today), Modifier.fillMaxWidth(), onDone) }
    else SetupCta(stringResource(R.string.pw_on_today), onDone)
}

// ─────────────────────────────── words ───────────────────────────────

@Composable
internal fun planName(plan: PlusPlan): String = stringResource(when (plan) {
    PlusPlan.YEARLY -> R.string.pw_yearly; PlusPlan.MONTHLY -> R.string.pw_monthly
    PlusPlan.WEEKLY -> R.string.pw_weekly; PlusPlan.LIFETIME -> R.string.pw_once
})

private fun perWord(plan: PlusPlan): Int = when (plan) {
    PlusPlan.YEARLY -> R.string.pw_per_year; PlusPlan.MONTHLY -> R.string.pw_per_month
    PlusPlan.WEEKLY -> R.string.pw_per_week; PlusPlan.LIFETIME -> R.string.pw_per_once
}

/** "€29.99 a year". */
@Composable
internal fun pricePer(offer: PlusOffer): String = stringResource(when (offer.plan) {
    PlusPlan.YEARLY -> R.string.pw_price_year; PlusPlan.MONTHLY -> R.string.pw_price_month
    PlusPlan.WEEKLY -> R.string.pw_price_week; PlusPlan.LIFETIME -> R.string.pw_terms_once
}, offer.price)

/** "7 days free, then €29.99 a year. Renews until cancelled in your Google Play account." */
@Composable
internal fun paywallTerms(offer: PlusOffer): String = when {
    offer.plan == PlusPlan.LIFETIME -> stringResource(R.string.pw_terms_once, offer.price)
    offer.trialDays > 0 -> stringResource(R.string.pw_terms_trial, trialWords(offer), pricePer(offer))
    else -> stringResource(R.string.pw_terms_now, pricePer(offer))
}

@Composable
private fun trialWords(offer: PlusOffer): String =
    if (offer.plan == PlusPlan.WEEKLY && offer.trialDays == 7) stringResource(R.string.pw_first_week) else stringResource(R.string.pw_n_days, offer.trialDays)

@Composable
private fun trialSub(offer: PlusOffer): String? = when {
    offer.trialDays <= 0 -> null
    offer.isMonthGift -> stringResource(R.string.pw_month_free)
    offer.plan == PlusPlan.WEEKLY && offer.trialDays == 7 -> stringResource(R.string.pw_week_free)
    else -> stringResource(R.string.pw_days_free, offer.trialDays)
}

/** The small line under a plan's name, as the test arm words it (the mockup's E, F and G). */
@Composable
private fun planSub(offer: PlusOffer, pair: Pair2): String? {
    if (offer.plan != PlusPlan.YEARLY) return trialSub(offer)
    val week = pair.offers.firstOrNull { it.plan == PlusPlan.WEEKLY }
    val month = pair.offers.firstOrNull { it.plan == PlusPlan.MONTHLY }
    val perWeek = money(offer, offer.micros / 52)
    val perMonth = money(offer, offer.micros / 12)
    return when (pair.plans) {
        PlusTest.Plans.WY -> perWeek?.let { w -> savingAgainst(offer, week)?.let { stringResource(R.string.pw_a_week_save, w, it) } ?: stringResource(R.string.pw_a_week, w) }
        PlusTest.Plans.YW -> perWeek?.let { stringResource(R.string.pw_a_week, it) }
        PlusTest.Plans.MY -> perMonth?.let { m -> savingAgainst(offer, month)?.let { stringResource(R.string.pw_save_month, it, m) } ?: stringResource(R.string.pw_a_month, m) }
        PlusTest.Plans.YM -> perMonth?.let { stringResource(R.string.pw_a_month, it) }
    }
}

@Composable
private fun planBadge(offer: PlusOffer, pair: Pair2): String? {
    if (offer.trialDays <= 0) return null
    if (offer.isMonthGift) return if (offer.plan == pair.first) stringResource(R.string.pw_month_free_badge) else null
    if (offer.plan == PlusPlan.WEEKLY && offer.trialDays == 7) return stringResource(R.string.pw_week_free_badge)
    // The badge sits on the plan picked first, and on yearly when it leads.
    return if (offer.plan == pair.first) stringResource(R.string.pw_days_free_badge, offer.trialDays) else null
}

/** "Save N%" of a per-period price against a shorter plan's price, or null if either is unknown or nothing is saved. */
internal fun save(per: Long, against: Long?): Int? {
    if (per <= 0L || against == null || against <= 0L) return null
    val pct = Math.round((1.0 - per.toDouble() / against) * 100).toInt()
    return pct.takeIf { it in 1..95 }
}

/** A part of a store price, in the store's own currency, for "€2.50 a month". */
private fun money(offer: PlusOffer, micros: Long): String? {
    if (micros <= 0L || offer.currency.isBlank()) return null
    return runCatching {
        NumberFormat.getCurrencyInstance(if (isGermanUi()) Locale.GERMANY else Locale.ENGLISH).apply {
            currency = Currency.getInstance(offer.currency)
            maximumFractionDigits = 2; minimumFractionDigits = 2
        }.format(micros / 1_000_000.0)
    }.getOrNull()
}

internal fun Context.pwActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

private fun Context.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

// ─────────────────────────────── the gift (after "Continue with Free") ───────────────────────────────

/**
 * The gift, opened from its notification, its card in Today or the Plus page in You (BUILD.md):
 *  - `store` (H): a free month through the store, then the plan they pick, with a reminder on day 28;
 *  - `nocard` (I): Plus on this phone for 30 days, nothing bought, nothing to cancel;
 *  - and, when a no-card month has ended, the one page that says so.
 */
@Composable
internal fun UnrotGiftScreen(store: PlusStore?, onLeave: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val state = remember { PlusMoments.giftState(context) }
    val kind = remember { PlusMoments.giftKind(context) }
    val all = store?.offers?.value.orEmpty()
    val gifts = all.filter { it.gift }
    // No gift offer in the store yet: the normal trial plans, so the page still works.
    val shown = if (gifts.isNotEmpty()) gifts else all.filter { !it.gift && it.plan != PlusPlan.LIFETIME }
    val pair = remember(shown) { pairOffers(shown, PlusTest.Plans.YM) }
    var pickedPlan by rememberSaveable { mutableStateOf<String?>(null) }
    val picked = pair.offers.firstOrNull { it.plan.name == pickedPlan } ?: pair.offers.firstOrNull()
    var pending by remember { mutableStateOf<PlusOffer?>(null) }
    var done by rememberSaveable { mutableStateOf(false) }
    val owned = remember(UnrotPlus.version.intValue) { UnrotPlus.active(context) }
    val ownedAtStart = remember { UnrotPlus.active(context) }
    LaunchedEffect(owned) {
        if (owned && !ownedAtStart && !done) {
            pending?.let { UnrotPlus.trialStarted(context, it.trialDays) }
            PlusMoments.giftUsed(context); PlusMoments.giftEndSeen(context)
            done = true
        }
    }
    val leave = {
        haptics.tap()
        if (state == PlusMoments.GiftState.ENDS_TODAY) PlusMoments.giftEndSeen(context) else PlusMoments.giftDismissed(context)
        onLeave()
    }
    BackHandler { if (done) onLeave() else leave() }
    val buy = { haptics.confirm(); val a = context.pwActivity(); if (a != null && picked != null && store != null) { pending = picked; store.buy(a, picked) } }
    val status = when {
        store == null || !store.reachable.value -> stringResource(R.string.pw_unreachable)
        all.isEmpty() -> stringResource(R.string.pw_loading)
        else -> null
    }
    val ctx = PwContext(PlusTest.Placement(PlusTest.Design.B, PlusTest.Plans.YM, kind), pair, picked, status, 0,
        onPick = { haptics.tick(); pickedPlan = it.plan.name }, onBuy = buy, onFree = leave, onClose = leave,
        onAll = {}, onRestore = { haptics.tap(); pending = null; store?.restore(context) })

    PwFrame {
        if (done) { PlusIsOn(pending, onLeave, null); return@PwFrame }
        when {
            state == PlusMoments.GiftState.ENDS_TODAY -> {
                CloseRow(leave)
                Glow(R.drawable.unrot_tree_oak, 92.dp)
                S3Title(stringResource(R.string.gift_end_title), stringResource(R.string.gift_end_title_em), center = true, size = 27.sp)
                S3Sub(stringResource(R.string.gift_end_sub), center = true)
                Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
                val normal = pairOffers(all.filter { !it.gift }, PlusTest.Plans.YM)
                val endPick = normal.offers.firstOrNull { it.plan.name == pickedPlan } ?: normal.offers.firstOrNull()
                val endCtx = PwContext(ctx.placement, normal, endPick, status, 0, onPick = ctx.onPick,
                    onBuy = { haptics.confirm(); val a = context.pwActivity(); if (a != null && endPick != null && store != null) { pending = endPick; store.buy(a, endPick) } },
                    onFree = leave, onClose = leave, onAll = {}, onRestore = ctx.onRestore)
                PlanCards(endCtx)
                BuyBlock(endCtx, stringResource(R.string.gift_end_keep) + " ›")
            }
            kind == PlusTest.Gift.NOCARD -> {
                var until by remember { mutableStateOf(0L) }
                CloseRow(leave)
                Glow(R.drawable.unlure_obj_gift, 76.dp)
                S3Title(stringResource(R.string.gift_i_title), stringResource(R.string.gift_i_title_em), center = true, size = 27.sp)
                S3Sub(stringResource(R.string.gift_i_sub), center = true)
                Features()
                Spacer(Modifier.weight(1f).heightIn(min = 20.dp))
                val ends = LocalDate.now().plusDays(30).format(Day)
                if (until == 0L) {
                    SetupCta(stringResource(R.string.gift_i_go) + " ›", {
                        haptics.confirm(); until = UnrotPlus.startGiftMonth(context); PlusMoments.giftUsed(context)
                    })
                    Fine(stringResource(R.string.gift_i_ends, ends))
                    TextLink(stringResource(R.string.gift_not_now), Modifier.fillMaxWidth(), leave)
                } else {
                    Text(stringResource(R.string.gift_i_on, ends), style = MaterialTheme.typography.titleMedium.storySerif(), color = S3Gold2,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
                    SetupCta(stringResource(R.string.pw_on_today), onLeave)
                }
            }
            else -> {
                CloseRow(leave)
                Glow(R.drawable.unlure_obj_gift, 64.dp)
                if (picked?.isMonthGift == true) {
                    S3Title(stringResource(R.string.gift_h_title), stringResource(R.string.gift_h_title_em), center = true, size = 27.sp)
                } else {
                    S3Title(stringResource(R.string.pw_b_title), center = true, size = 27.sp)
                }
                if (picked != null && picked.trialDays > 0) TrialTimeline(picked)
                Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
                PlanCards(ctx)
                if (status != null && pair.offers.isNotEmpty()) StatusLine(status)
                Spacer(Modifier.height(10.dp))
                SetupCta(purchaseLabel(picked) + " ›", buy, enabled = picked != null)
                picked?.let { Fine(paywallTerms(it)) }
                TextLink(stringResource(R.string.gift_not_now), Modifier.fillMaxWidth(), leave)
                Links(null, ctx.onRestore)
            }
        }
    }
}

/** The gift's card at the top of Today, until it is opened or put off with "Not now". */
@Composable
internal fun PlusGiftCard(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val state = remember(UnrotPlus.version.intValue) { PlusMoments.giftState(context) }
    val line = when {
        state == PlusMoments.GiftState.ENDS_TODAY -> stringResource(R.string.gift_card_end)
        PlusMoments.giftKind(context) == PlusTest.Gift.NOCARD -> stringResource(R.string.gift_card_nocard)
        else -> stringResource(R.string.gift_card_store)
    }
    Row(
        modifier.fillMaxWidth().s3Lit(20.dp, selected = true).clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(if (state == PlusMoments.GiftState.ENDS_TODAY) R.drawable.unrot_tree_oak else R.drawable.unlure_obj_gift), contentDescription = null, modifier = Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            if (state != PlusMoments.GiftState.ENDS_TODAY) Text(stringResource(R.string.gift_card_title), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = S3Ink)
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = if (state == PlusMoments.GiftState.ENDS_TODAY) S3Ink else S3Ink2)
        }
        Text("›", color = S3Gold2, fontSize = 22.sp)
    }
}

/** The gift as a page of its own (route [PlusMoments.ROUTE_GIFT]): from its notification or its card in Today. */
@Composable
internal fun UnrotGiftPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { PlusStores.create() }
    androidx.compose.runtime.DisposableEffect(store) {
        store?.connect(context)
        onDispose { store?.close() }
    }
    UnrotGiftScreen(store, onBack)
}
