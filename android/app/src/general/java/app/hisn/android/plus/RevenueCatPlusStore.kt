package app.hisn.android.plus

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import app.hisn.android.BuildConfig
import app.hisn.android.nativeshell.PlusOffer
import app.hisn.android.nativeshell.PlusPlan
import app.hisn.android.nativeshell.PlusStore
import app.hisn.android.nativeshell.UnrotPlus
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import com.revenuecat.purchases.models.Period

/**
 * Unlure Plus through RevenueCat, used when the build carries a RevenueCat key
 * (-PunlureRevenueCatKey, or -PunlureRevenueCatGalaxyKey in the Galaxy build). The purchase is still the
 * store's (Google Play, or Samsung in the Galaxy build); RevenueCat sits in between so that
 *  - the paywall test runs from its dashboard: Experiments hands each person an offering, and that
 *    offering's metadata (`design`, `plans`, `gift`) picks the paywall (BUILD.md);
 *  - revenue per test arm is counted for us, with no analytics of our own.
 *
 * Privacy: RevenueCat's anonymous ID only. No attributes, no email, no integrations, and nothing
 * about blocking ever reaches it. Offering and placement names stay neutral.
 *
 * Dashboard setup: entitlement [ENTITLEMENT]; packages $rc_annual, $rc_monthly, $rc_weekly and
 * $rc_lifetime on the Play products named in [PlayPlusStore]; gift offers tagged [PlayPlusStore.GIFT_TAG].
 */
internal class RevenueCatPlusStore : PlusStore {
    companion object {
        const val ENTITLEMENT = "plus"
    }

    private val offerState = mutableStateOf<List<PlusOffer>>(emptyList())
    private val reachableState = mutableStateOf(true)
    private val metadataState = mutableStateOf<Map<String, String>>(emptyMap())
    override val offers: State<List<PlusOffer>> get() = offerState
    override val reachable: State<Boolean> get() = reachableState
    override val metadata: State<Map<String, String>> get() = metadataState

    private var app: Context? = null

    override fun connect(context: Context) {
        val appContext = context.applicationContext
        app = appContext
        if (!Purchases.isConfigured) {
            RevenueCatSetup.configure(appContext, BuildConfig.REVENUECAT_KEY)
        }
        Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { record(appContext, it) }
        retryOffers(appContext)
        refresh(appContext)
    }

    override fun retryOffers(context: Context) {
        if (!Purchases.isConfigured) return
        reachableState.value = true
        Purchases.sharedInstance.getOfferingsWith(onError = { reachableState.value = false }) { offerings ->
            if (app == null) return@getOfferingsWith
            reachableState.value = true
            val current = offerings.current ?: return@getOfferingsWith
            metadataState.value = current.metadata.mapValues { it.value.toString() }
            offerState.value = current.availablePackages.flatMap { pkg ->
                val plan = when (pkg.packageType) {
                    PackageType.ANNUAL -> PlusPlan.YEARLY
                    PackageType.MONTHLY -> PlusPlan.MONTHLY
                    PackageType.WEEKLY -> PlusPlan.WEEKLY
                    PackageType.LIFETIME -> PlusPlan.LIFETIME
                    else -> return@flatMap emptyList()
                }
                offersFor(plan, pkg.product)
            }
        }
    }

    private fun offersFor(plan: PlusPlan, product: StoreProduct): List<PlusOffer> {
        if (plan == PlusPlan.LIFETIME) {
            return listOf(PlusOffer(plan, product.price.formatted, 0, product, product.price.amountMicros, product.price.currencyCode))
        }
        // Samsung's subscriptions come without Play's options (base plan, offers, tags): one price each.
        val options = product.subscriptionOptions
            ?.filter { it.fullPricePhase != null || it.pricingPhases.isNotEmpty() }
            ?: return listOf(PlusOffer(plan, product.price.formatted, 0, product, product.price.amountMicros, product.price.currencyCode))
        val gift = options.firstOrNull { PlayPlusStore.GIFT_TAG in it.tags && !it.isBasePlan }
        // RevenueCat's own default prefers the longest free trial, which would be the gift month; leave it out.
        val normal = options.filter { !it.isBasePlan && PlayPlusStore.GIFT_TAG !in it.tags }
            .maxByOrNull { days(it.freePhase?.billingPeriod) } ?: options.firstOrNull { it.isBasePlan }
        return listOfNotNull(normal?.let { offer(plan, it, false) }, gift?.let { offer(plan, it, true) })
    }

    private fun offer(plan: PlusPlan, option: SubscriptionOption, gift: Boolean): PlusOffer {
        val paid = option.fullPricePhase ?: option.pricingPhases.last()
        val trial = days(option.freePhase?.billingPeriod)
        return PlusOffer(plan, paid.price.formatted, trial, option, paid.price.amountMicros, paid.price.currencyCode, gift)
    }

    /** Days in a free phase (a month counts as 30), from its public value and unit. */
    private fun days(period: Period?): Int = when (period?.unit) {
        null -> 0
        Period.Unit.DAY -> period.value
        Period.Unit.WEEK -> period.value * 7
        Period.Unit.MONTH -> period.value * 30
        Period.Unit.YEAR -> period.value * 365
        else -> 0
    }

    override fun buy(activity: Activity, offer: PlusOffer) {
        val params = when (val handle = offer.handle) {
            is SubscriptionOption -> PurchaseParams.Builder(activity, handle).build()
            is StoreProduct -> PurchaseParams.Builder(activity, handle).build()
            else -> return
        }
        Purchases.sharedInstance.purchaseWith(params, onError = { _, _ -> }) { _, info -> record(activity, info) }
    }

    override fun refresh(context: Context) {
        val appContext = context.applicationContext
        if (!Purchases.isConfigured) return
        Purchases.sharedInstance.getCustomerInfoWith(onError = { reachableState.value = false }) { record(appContext, it) }
    }

    /** "Restore": asks Play again for this account's purchases and posts them to RevenueCat. */
    override fun restore(context: Context) {
        val appContext = context.applicationContext
        Purchases.sharedInstance.restorePurchasesWith { record(appContext, it) }
    }

    private fun record(context: Context, info: CustomerInfo) {
        val plus = info.entitlements[ENTITLEMENT]
        val active = plus?.isActive == true
        UnrotPlus.record(context, subscribed = active && plus?.expirationDate != null, lifetime = active && plus?.expirationDate == null)
    }

    override fun close() {
        if (Purchases.isConfigured) Purchases.sharedInstance.updatedCustomerInfoListener = null
        app = null
    }
}
