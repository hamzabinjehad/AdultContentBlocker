package app.hisn.android.nativeshell

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/**
 * A paywall drawn by a remote service (Superwall, in the Play build of Unlure), asked first at the
 * four Plus moments (design/unlure-superwall-2026-12-07). The app still decides WHEN a paywall may
 * show; the service only decides WHICH. Whenever it does not show one (no key, offline, a holdout,
 * no campaign for the moment), the native paywall shows exactly as before.
 *
 * Moment names are neutral and nothing else is sent: no params, no attributes, no identity.
 */
internal interface RemotePaywall {
    /** Starts the service once. Safe to call often. */
    fun configure(activity: Activity)

    /**
     * Asks for the paywall of [placement]. Exactly one of the two callbacks runs, once:
     * [onNative] when the service shows nothing (the caller then shows its own paywall);
     * [onClosed] after the service's paywall closes, with whether Plus was bought or restored, and
     * for a purchase the store's product id (`unrot_plus:yearly:offer`).
     */
    fun present(activity: Activity, placement: String, onNative: () -> Unit, onClosed: (bought: Boolean, productId: String?) -> Unit)
}

internal object RemotePaywalls {
    /** The four moments. Keep in step with the Superwall dashboard's placements. */
    const val SETUP_DONE = "setup_done"
    const val PLUS_PAGE = "plus_page"
    const val RULE_LIMIT = "rule_limit"
    // The gift after "Continue with Free" stays native: its no-card month and "ends today" are not purchases.

    private const val SUPERWALL = "app.hisn.android.plus.SuperwallPaywall"

    /** The service, or null in a build without its key or without its code (the Islamic edition, direct builds). */
    val instance: RemotePaywall? by lazy {
        if (app.hisn.android.BuildConfig.SUPERWALL_KEY.isBlank()) return@lazy null
        runCatching { Class.forName(SUPERWALL).getDeclaredConstructor().newInstance() as RemotePaywall }.getOrNull()
    }

    /** Starts the service early, from the shell, so its paywalls are ready before a moment comes. */
    fun warmUp(activity: Activity) {
        if (app.hisn.android.BuildConfig.DEBUG && PlusTest.demo) return
        runCatching { instance?.configure(activity) }
    }
}

internal tailrec fun Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.hostActivity()
    else -> null
}

/**
 * Asks the remote paywall for [placement] first and shows [native] if it declines. While it is
 * asked, the app's own backdrop stays on screen (the remote paywall opens above it).
 *
 * Skipped entirely, straight to [native], when there is no shop, no remote service, Plus is already
 * on, or a debug arm was forced on purpose.
 *
 * @param onClosed the remote paywall closed: true when Plus was bought or restored.
 * @param dismissToNative the hard gate's choice: a close without a purchase falls back to the
 * native paywall instead of a blank backdrop, so the gate never shows nothing.
 */
@Composable
internal fun RemoteOrNativePaywall(
    placement: String,
    store: PlusStore?,
    onClosed: (bought: Boolean) -> Unit,
    dismissToNative: Boolean = false,
    native: @Composable () -> Unit
) {
    val context = LocalContext.current
    val remote = remember { RemotePaywalls.instance }
    val forced = app.hisn.android.BuildConfig.DEBUG && PlusTest.demo
    // 0 asking, 1 native, 2 closed. Saved, so turning the phone never asks twice.
    var stage by rememberSaveable(placement) {
        mutableStateOf(if (remote == null || store == null || forced || UnrotPlus.active(context)) 1 else 0)
    }
    if (stage == 1) { native(); return }
    if (stage == 0) LaunchedEffect(placement) {
        val activity = context.hostActivity()
        if (activity == null) { stage = 1; return@LaunchedEffect }
        runCatching {
            remote!!.configure(activity)
            remote.present(activity, placement,
                onNative = { stage = 1 },
                onClosed = { bought, productId ->
                    stage = if (dismissToNative && !bought) 1 else 2
                    // Superwall bought through Play itself: ask the store so Plus turns on here too,
                    // and start the trial reminder as the native paywall does.
                    if (bought) store?.restore(context)
                    if (productId != null) UnrotPlus.trialStarted(context, trialDaysFor(productId, store?.offers?.value.orEmpty()))
                    // Closing it at the end of setup is "Continue with Free": arm the gift as the
                    // native button does. Elsewhere closing is only "back", as on the native page.
                    if (!bought && placement == RemotePaywalls.SETUP_DONE)
                        app.hisn.android.PlusMoments.freeChosen(context, PlusTest.placement(context, store?.metadata?.value.orEmpty()).gift)
                    onClosed(bought)
                })
        }.onFailure { stage = 1 }
    }
    Box(Modifier.fillMaxSize().unrotBackdrop())
}

/**
 * Free days in the plan Superwall sold, as the store offers it: `unrot_plus:yearly:<offer>` is the
 * yearly plan; `sw-none` as the offer means Superwall bought it without a trial. Gift offers never count.
 */
internal fun trialDaysFor(productId: String, offers: List<PlusOffer>): Int {
    val parts = productId.split(':')
    if (parts.getOrNull(2) == "sw-none") return 0
    val plan = when (parts.getOrNull(1)) {
        "yearly" -> PlusPlan.YEARLY
        "monthly" -> PlusPlan.MONTHLY
        "weekly" -> PlusPlan.WEEKLY
        else -> return 0
    }
    return offers.firstOrNull { it.plan == plan && !it.gift }?.trialDays ?: 0
}
