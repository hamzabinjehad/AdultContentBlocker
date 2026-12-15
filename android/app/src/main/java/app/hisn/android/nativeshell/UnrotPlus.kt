package app.hisn.android.nativeshell

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hisn.android.PlusMoments
import app.hisn.android.R
import app.hisn.core.PlusGate

/**
 * Unrot Plus on this phone: whether it is on, and the one question every screen asks before it
 * shows a paid thing ([open]). What is free and what is paid is decided in [PlusGate], never here.
 *
 * The purchase itself is the store's job ([PlusStore]); this object only remembers the result,
 * so the app keeps working offline and a direct (non-Play) build simply has no store.
 */
internal object UnrotPlus {
    /**
     * Hard paywall (owner, 10 Dec 2026): Unlimited is on sale and the app locks behind it
     * (see UnlureGate). Set true and the sale is off: every paid thing answers "open", no gate,
     * key sheet, reminder or paywall ever shows, and the store is never asked.
     */
    internal const val UNLIMITED = false

    private const val PREFS = "unrot_plus"
    private const val PAID_UNTIL = "paid_until"
    private const val LIFETIME = "lifetime"
    /** The no-card gift month (BUILD.md, gift `nocard`): Plus on this phone until then, no store involved. */
    private const val GIFT_UNTIL = "gift_until"
    /** When a store trial was bought here and how long it runs, for the one reminder the paywall promises. */
    private const val TRIAL_ENDS = "trial_ends"
    /** A subscription seen by the store is trusted this long without the store (offline, no Play). */
    private const val GRACE_MS = 3 * 24 * 3_600_000L
    /** The store's last answer, kept apart from the grace window: was a subscription live then? */
    private const val STORE_SUBSCRIBED = "store_subscribed"
    /** Set once Plus was ever bought or tried here; the gift is only for people who never had it. */
    private const val EVER = "ever_had_plus"

    @Volatile private var lastCheck = 0L

    /** Bumped whenever Plus turns on or off, so open screens redraw. */
    val version = mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun active(context: Context): Boolean {
        if (UNLIMITED) return true
        return runCatching {
            val p = prefs(context)
            val now = System.currentTimeMillis()
            PlusGate.active(now, p.getLong(PAID_UNTIL, 0L), p.getBoolean(LIFETIME, false)) || p.getLong(GIFT_UNTIL, 0L) > now
        }.getOrDefault(false)
    }

    /** True while the store says Plus is paid for (not counting a gift month). */
    fun paid(context: Context): Boolean = runCatching {
        val p = prefs(context)
        PlusGate.active(System.currentTimeMillis(), p.getLong(PAID_UNTIL, 0L), p.getBoolean(LIFETIME, false))
    }.getOrDefault(false)

    /** End of the no-card gift month, or 0 if none was opened. */
    fun giftUntil(context: Context): Long = prefs(context).getLong(GIFT_UNTIL, 0L)

    /** Opens the no-card gift: Plus on this phone for 30 days. Nothing is bought and nothing renews. */
    fun startGiftMonth(context: Context): Long {
        val until = System.currentTimeMillis() + 30L * 24 * 3_600_000L
        prefs(context).edit().putLong(GIFT_UNTIL, until).apply()
        version.intValue++
        return until
    }

    /** A trial was just bought: remember when it ends, so the reminder two days before can be sent. */
    fun trialStarted(context: Context, days: Int) {
        if (days <= 0) return
        val ends = System.currentTimeMillis() + days * 24L * 3_600_000L
        prefs(context).edit().putLong(TRIAL_ENDS, ends).putBoolean(EVER, true).apply()
        PlusMoments.scheduleTrialReminder(context, days)
    }

    fun trialEnds(context: Context): Long = prefs(context).getLong(TRIAL_ENDS, 0L)

    /** True if Plus was ever bought, tried or owned on this phone. */
    fun everHad(context: Context): Boolean = prefs(context).getBoolean(EVER, false)

    /**
     * What the store said last time it answered, without the offline grace window: a trial that was
     * cancelled reads false here as soon as the store has seen it, a running one stays true.
     */
    fun storeSaysSubscribed(context: Context): Boolean =
        prefs(context).getBoolean(STORE_SUBSCRIBED, false) || prefs(context).getBoolean(LIFETIME, false)

    /**
     * Asks the store once what this account owns, so a paid subscription keeps Plus on past the
     * three-day grace window without the person opening the Plus page. Called when the app opens;
     * the client is closed again after a short while. Nothing happens in a build with no shop.
     */
    fun checkStore(context: Context) {
        if (UNLIMITED || !PlusStores.available) return
        val now = System.currentTimeMillis()
        // At most every few hours: each check opens a store connection.
        if (now - lastCheck < 4 * 3_600_000L) return
        lastCheck = now
        val appContext = context.applicationContext
        val store = PlusStores.create() ?: return
        runCatching { store.connect(appContext) }.onFailure { return }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { store.close() } }, 30_000L)
    }

    /**
     * Whether a paid thing is open. A build with no shop (a direct download) cannot sell Plus, so
     * it never stops anyone at a gate it cannot open.
     */
    fun open(context: Context, feature: PlusGate.Feature, have: Int = 0): Boolean =
        !PlusStores.available || PlusGate.open(feature, active(context), have)

    /**
     * Whether one more timed rule (a wait or a daily limit) may be added, for an app that has none
     * yet. The free three are counted across both kinds; blocking an app stays free. Every page that
     * saves a wait or a limit asks this first, and sends the person to the Plus page when it says no.
     */
    fun mayAddTimedRule(context: Context, state: HisnState, pkg: String? = null): Boolean {
        val timed = state.appLimits.keys + app.hisn.android.OpenWaitStore.apps(context)
        if (pkg != null && pkg in timed) return true
        return open(context, PlusGate.Feature.MORE_RULES, timed.size)
    }

    /** The store's verdict, written after every check and every purchase. */
    fun record(context: Context, subscribed: Boolean, lifetime: Boolean) {
        val p = prefs(context)
        val before = active(context)
        val edit = p.edit()
            .putLong(PAID_UNTIL, if (subscribed) System.currentTimeMillis() + GRACE_MS else 0L)
            .putBoolean(LIFETIME, lifetime)
            .putBoolean(STORE_SUBSCRIBED, subscribed)
        if (subscribed || lifetime) edit.putBoolean(EVER, true)
        edit.apply()
        if (before != active(context)) version.intValue++
        // A lapse arms the win-back gift (as on the iPhone): someone who had Unlimited and let it
        // end gets one month on us, once per install.
        if (before && !active(context) && everHad(context) && giftUntil(context) == 0L) {
            PlusMoments.armWinBack(context, PlusTest.placement(context, emptyMap(), keep = false).gift)
        }
    }
}

/** The paywall and local alarm use the same calendar day. */
internal fun trialReminderDate(today: java.time.LocalDate, days: Int): java.time.LocalDate? = when {
    days <= 2 -> null
    days == 3 -> today.plusDays(1)
    else -> today.plusDays(days - 3L)
}

internal enum class PlusPlan { YEARLY, MONTHLY, WEEKLY, LIFETIME }

/**
 * One thing the store can sell, with the price exactly as the store words it. [micros] is the price
 * as a number (millionths of the currency), only for working out "save N%". [gift] marks the
 * one-month gift offer, which is never shown on the normal paywall.
 */
internal class PlusOffer(
    val plan: PlusPlan, val price: String, val trialDays: Int, val handle: Any,
    val micros: Long = 0L, val currency: String = "", val gift: Boolean = false
)

/**
 * The shop behind Plus. The Play build provides one (Google Play Billing, in the general
 * edition's own source set); a direct build and the Islamic edition have none.
 */
internal interface PlusStore {
    /** Offers once the store has answered; empty while loading or when nothing is for sale. */
    val offers: androidx.compose.runtime.State<List<PlusOffer>>
    /** False once the store has said it cannot be reached (no Play, no network, not signed in). */
    val reachable: androidx.compose.runtime.State<Boolean>
    /**
     * The paywall test this person is in, as RevenueCat's current offering names it
     * (`design`, `plans`, `gift`). Empty where the store is Play directly: [PlusTest] then splits on the phone.
     */
    val metadata: androidx.compose.runtime.State<Map<String, String>> get() = NO_METADATA
    fun connect(context: Context)
    /** Reload the catalogue independently of restoring an account. */
    fun retryOffers(context: Context) = refresh(context)
    fun buy(activity: Activity, offer: PlusOffer)
    /** Ask the store again what this account owns. */
    fun refresh(context: Context)
    /** "Restore purchases": like [refresh], and where the store keeps its own record, rebuilds it from Play. */
    fun restore(context: Context) = refresh(context)
    fun close()
}

private val NO_METADATA: androidx.compose.runtime.State<Map<String, String>> = mutableStateOf(emptyMap())

internal object PlusStores {
    private const val PLAY = "app.hisn.android.plus.PlayPlusStore"
    private const val REVENUECAT = "app.hisn.android.plus.RevenueCatPlusStore"

    /** Samsung's shop is reached only through RevenueCat; a Galaxy build without its key sells nothing. */
    private val galaxy get() = app.hisn.android.BuildConfig.STORE == "galaxy"

    /** True when this build has a shop (the Play build, or a Galaxy build with its key); a direct build has none. */
    val available: Boolean by lazy {
        runCatching { Class.forName(PLAY); true }.getOrDefault(false) &&
            (!galaxy || app.hisn.android.BuildConfig.REVENUECAT_KEY.isNotBlank())
    }

    /**
     * A new store client, or null where this build has no shop. RevenueCat when the build carries
     * its key (it runs the paywall tests from its dashboard); otherwise Play Billing directly.
     */
    fun create(): PlusStore? = runCatching {
        // Unlimited for everyone: no store is ever connected, so no purchase SDK phones home.
        if (UnrotPlus.UNLIMITED) return@runCatching null
        if (app.hisn.android.BuildConfig.DEBUG && PlusTest.demo) return@runCatching DemoPlusStore()
        val name = if (app.hisn.android.BuildConfig.REVENUECAT_KEY.isNotBlank()) REVENUECAT
            else if (galaxy) return@runCatching null else PLAY
        Class.forName(name).getDeclaredConstructor().newInstance() as PlusStore
    }.getOrNull()
}

/**
 * The Plus page. It says what stays free before it asks for anything, because a person fighting
 * adult content must never feel the help is behind a wall.
 */
@Composable
internal fun UnrotPlusScreen(onBack: () -> Unit, placement: String = RemotePaywalls.PLUS_PAGE) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val store = remember { PlusStores.create() }
    DisposableEffect(store) {
        store?.connect(context)
        onDispose { store?.close() }
    }
    val owned = remember(UnrotPlus.version.intValue) { UnrotPlus.active(context) }
    val paid = remember(UnrotPlus.version.intValue) { UnrotPlus.paid(context) }
    val offers = store?.offers?.value.orEmpty()
    val reachable = store?.reachable?.value ?: false
    var picked by rememberSaveable { mutableStateOf(PlusPlan.YEARLY.name) }
    val offer = offers.firstOrNull { it.plan.name == picked } ?: offers.firstOrNull()
    // Not on Plus and a shop to buy from: the paywall of this person's test arm, or the gift waiting for them.
    val gift = remember { app.hisn.android.PlusMoments.giftState(context) }
    // Decided once on opening, so a purchase made here still ends on the paywall's "Plus is on" (and its reminder).
    val selling = remember { !UnrotPlus.active(context) }
    if (selling && store != null) {
        if (gift != app.hisn.android.PlusMoments.GiftState.NONE) UnrotGiftScreen(store, onBack)
        // Superwall's paywall for this moment when the build has it ([placement]: You → Plus, or a rule past the free three).
        else RemoteOrNativePaywall(placement, store, onClosed = { onBack() }) {
            UnrotPaywall(store, minutesADay = UnrotAnswers.minutesADay(context), onFree = onBack, onDone = onBack)
        }
        return
    }

    DetailScaffold(stringResource(R.string.plus_title), onBack) { innerPadding ->
        LazyColumn(
            Modifier.padding(innerPadding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                // One quiet mark, not a second sales pitch below the app bar's Unlimited title.
                Box(Modifier.fillMaxWidth().height(116.dp).drawBehind {
                    drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .22f), Color.Transparent)), radius = size.height * .62f)
                }, contentAlignment = Alignment.Center) { S3Obj(R.drawable.unlure_obj_key, 88.dp) }
            }
            item {
                if (owned) {
                    Text(stringResource(R.string.plus_owned), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else {
                    S3Title(stringResource(R.string.bp_plus_title), stringResource(R.string.bp_plus_title_em),
                        center = true, size = 28.sp)
                    Text(stringResource(R.string.plus_lede), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
            // Membership tasks come before the feature reminder. A member should never need to
            // scroll through marketing rows to manage or restore a purchase.
            if (owned && store != null) item {
                if (paid && app.hisn.android.BuildConfig.STORE != "galaxy") {
                    Button(
                        onClick = { haptics.tap(); openPlaySubscriptions(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text(stringResource(R.string.plus_manage), style = MaterialTheme.typography.titleMedium) }
                }
                TextButton(
                    onClick = { haptics.tap(); store.restore(context) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.plus_restore)) }
                Text(stringResource(if (paid) R.string.plus_note else R.string.plus_gift_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            item { PlusHeading(R.string.plus_with) }
            item {
                // One concise card. Protection is part of Unlimited too; the old second card and
                // no-ads sales row repeated what this member already knows.
                PlusRows(listOf(
                    Triple(R.drawable.unrot_3d_shield, R.string.plus_free_block, 0),
                    Triple(R.drawable.unrot_3d_mobile, R.string.plus_rules, R.string.plus_rules_sub),
                    Triple(R.drawable.unrot_3d_target, R.string.pw_feat_focus, 0),
                    Triple(R.drawable.unrot_3d_chart, R.string.pw_feat_history, 0),
                    Triple(R.drawable.unrot_3d_sun, R.string.pw_feat_day, 0),
                    Triple(R.drawable.unrot_3d_book, R.string.pw_feat_library, 0),
                    Triple(R.drawable.unrot_3d_bell, R.string.pw_feat_report, 0)
                ))
            }
            // A build with no shop: nothing to buy, and nothing here is closed to the person.
            if (!owned && store == null) item {
                Text(stringResource(R.string.plus_no_store), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
            if (!owned && store != null) {
                item {
                    if (offers.isEmpty()) {
                        Text(stringResource(if (!reachable) R.string.plus_offline else R.string.plus_loading),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                            offers.forEach { o ->
                                PlanCard(o, selected = o === offer, modifier = Modifier.weight(1f)) { haptics.tap(); picked = o.plan.name }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            haptics.confirm()
                            val activity = context.findActivity()
                            if (activity != null && offer != null) store?.buy(activity, offer)
                        },
                        enabled = offer != null,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) {
                        Text(
                            if (offer != null && offer.trialDays > 0) stringResource(R.string.plus_start_trial, offer.trialDays)
                            else stringResource(R.string.plus_start),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    // What is being bought, before the button is pressed: the period, the trial and the renewal.
                    if (offer != null) Text(planTerms(offer), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    TextButton(onClick = { haptics.tap(); store.restore(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.plus_restore)) }
                    Text(stringResource(R.string.plus_note), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is android.content.ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** Google Play owns cancellation and payment changes; the app only opens its subscriptions page. */
private fun openPlaySubscriptions(context: Context) {
    val url = "https://play.google.com/store/account/subscriptions"
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun PlusHeading(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleLarge.storySerif(),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).semantics { heading() })
}

@Composable
private fun PlusRows(rows: List<Triple<Int, Int, Int>>) {
    Column(Modifier.fillMaxWidth().s3Lit(20.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { (art, title, sub) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                S3Obj(brass(art), 38.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, color = S3Ink)
                    if (sub != 0) Text(stringResource(sub), style = MaterialTheme.typography.bodySmall,
                        color = S3Ink2)
                }
            }
        }
    }
}

@Composable
private fun PlanCard(offer: PlusOffer, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.RadioButton, onClick = onPick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            stringResource(when (offer.plan) {
                PlusPlan.YEARLY -> R.string.plus_yearly
                PlusPlan.MONTHLY -> R.string.plus_monthly
                PlusPlan.WEEKLY -> R.string.pw_weekly
                PlusPlan.LIFETIME -> R.string.plus_lifetime
            }),
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold
        )
        Text(
            stringResource(when (offer.plan) {
                PlusPlan.YEARLY -> R.string.plus_price_year
                PlusPlan.MONTHLY -> R.string.plus_price_month
                PlusPlan.WEEKLY -> R.string.pw_price_week
                PlusPlan.LIFETIME -> R.string.plus_price_once
            }, offer.price),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (offer.trialDays > 0) {
            Spacer(Modifier.height(2.dp))
            Text(stringResource(R.string.plus_trial_days, offer.trialDays), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp))
        }
    }
}

/** "7 days free, then €29.99 a year. Renews until cancelled in Google Play.", or "€59.99 once. Yours for good." */
@Composable
private fun planTerms(offer: PlusOffer): String = when (offer.plan) {
    PlusPlan.LIFETIME -> stringResource(R.string.plus_terms_once, offer.price)
    PlusPlan.YEARLY -> if (offer.trialDays > 0) stringResource(R.string.plus_terms_year_trial, offer.trialDays, offer.price)
        else stringResource(R.string.plus_terms_year, offer.price)
    PlusPlan.MONTHLY -> if (offer.trialDays > 0) stringResource(R.string.plus_terms_month_trial, offer.trialDays, offer.price)
        else stringResource(R.string.plus_terms_month, offer.price)
    PlusPlan.WEEKLY -> paywallTerms(offer)
}
