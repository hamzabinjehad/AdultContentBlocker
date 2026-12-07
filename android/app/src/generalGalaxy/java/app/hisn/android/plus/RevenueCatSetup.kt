package app.hisn.android.plus

import android.content.Context
import app.hisn.android.BuildConfig
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.galaxy.GalaxyBillingMode
import com.revenuecat.purchases.galaxy.GalaxyConfiguration

/**
 * Starts RevenueCat on Samsung In-App Purchase (the Galaxy build, -PhisnDistribution=galaxy).
 * Debug builds buy in Samsung's test mode, so nothing is charged; release builds charge for real.
 * Samsung IAP needs a real Galaxy phone signed in to a Samsung account: emulators cannot buy.
 */
internal object RevenueCatSetup {
    fun configure(context: Context, key: String) {
        val mode = if (BuildConfig.DEBUG) GalaxyBillingMode.TEST else GalaxyBillingMode.PRODUCTION
        Purchases.configure(GalaxyConfiguration.Builder(context, key, mode).build())
    }
}
