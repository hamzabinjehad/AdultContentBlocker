package app.hisn.android.plus

import android.app.Activity
import android.os.Handler
import android.os.Looper
import app.hisn.android.BuildConfig
import app.hisn.android.nativeshell.RemotePaywall
import com.superwall.sdk.Superwall
import com.superwall.sdk.config.options.AdConsent
import com.superwall.sdk.config.options.AdConsentStatus
import com.superwall.sdk.config.options.EventTrackingBehavior
import com.superwall.sdk.config.options.SuperwallOptions
import com.superwall.sdk.paywall.presentation.PaywallPresentationHandler
import com.superwall.sdk.paywall.presentation.dismissSync
import com.superwall.sdk.paywall.presentation.internal.state.PaywallResult
import com.superwall.sdk.paywall.presentation.register

/**
 * Unlure Plus paywalls from Superwall (design/unlure-superwall-2026-12-07), only in a build with
 * -PunlureSuperwallKey. Superwall chooses the paywall and runs the tests; Google Play takes the
 * money (Superwall buys through Play itself), and afterwards the app's own store is asked again so
 * [app.hisn.android.nativeshell.UnrotPlus] turns on as with any purchase.
 *
 * Privacy, set here and never relaxed:
 *  - Superwall's own anonymous id only: identify() is never called and no user attributes are set;
 *  - Superwall-only events (its paywall and purchase events), no custom events, no trigger params;
 *  - ad consent denied for both signals; no advertising id or App Set id is handed over;
 *  - install attribution and Superwall push stay off in the dashboard, and AD_ID is removed in the manifest.
 * Nothing about blocking, setup answers or usage ever reaches it.
 */
internal class SuperwallPaywall : RemotePaywall {
    companion object {
        /** A paywall that has neither shown nor been skipped by then gives way to the native one. */
        private const val WAIT_MS = 5_000L
        @Volatile private var configured = false
    }

    override fun configure(activity: Activity) {
        if (configured) return
        synchronized(SuperwallPaywall::class.java) {
            if (configured) return
            val options = SuperwallOptions().apply {
                eventTrackingBehavior = EventTrackingBehavior.SUPERWALL_ONLY
                adConsent = AdConsent.Custom(AdConsentStatus.Denied, AdConsentStatus.Denied)
            }
            Superwall.configure(activity.application, BuildConfig.SUPERWALL_KEY, options = options)
            configured = true
        }
    }

    override fun present(activity: Activity, placement: String, onNative: () -> Unit, onClosed: (bought: Boolean, productId: String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        var settled = false
        var shown = false
        // Callbacks can come from Superwall's threads; each answer runs once, on the main thread.
        fun settle(block: () -> Unit) = main.post { if (!settled) { settled = true; block() } }

        val handler = PaywallPresentationHandler().apply {
            // Shown after the wait already gave way to the native paywall: close it, so only one is on screen.
            onPresent { main.post { shown = true; if (settled) runCatching { Superwall.instance.dismissSync() } } }
            onSkip { settle(onNative) }          // holdout, no audience, no campaign for this moment
            onError { settle(onNative) }         // offline, no config yet, nothing to show
            onDismiss { _, result ->
                val bought = result is PaywallResult.Purchased || result is PaywallResult.Restored
                val product = (result as? PaywallResult.Purchased)?.productId
                settle { onClosed(bought, product) }
            }
        }
        main.postDelayed({ if (!shown) settle(onNative) }, WAIT_MS)
        Superwall.instance.register(placement = placement, handler = handler)
    }
}
