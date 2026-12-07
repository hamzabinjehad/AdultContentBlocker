package app.hisn.android.plus

import android.content.Context
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration

/** Starts RevenueCat on Google Play (the Play build). The Galaxy build has its own copy in src/generalGalaxy. */
internal object RevenueCatSetup {
    fun configure(context: Context, key: String) {
        Purchases.configure(PurchasesConfiguration.Builder(context, key).build())
    }
}
