package app.hisn.android.nativeshell

import android.content.Context

/**
 * Which Plus paywall this person sees: the A/B test (design/unlure-paywall-2026-12-06/BUILD.md).
 *
 * Three choices: the paywall's [Design], the [Plans] pair it offers, and the [Gift] after
 * "Continue with Free". With RevenueCat set up, its current offering names them in its metadata, so
 * the test runs from RevenueCat's dashboard and RevenueCat keeps each person in one arm. Without it
 * (no key in the build, or the store not answering), the phone splits by itself from an anonymous
 * random number made once and never sent anywhere.
 *
 * Nothing about blocking is ever part of this.
 */
internal object PlusTest {
    /** A table, B list, C journey, D try it first — E the hybrid (owner, 10 Dec 2026): A's own number, D's trial timeline, B's short list.
     *  F the hero (owner, 11 Dec): the tree as the picture, cards to swipe, two plans side by side. */
    enum class Design { A, B, C, D, E, F }
    enum class Plans(val key: String) { YM("ym"), WY("wy"), MY("my"), YW("yw") }
    enum class Gift(val key: String) { NONE("none"), STORE("store"), NOCARD("nocard") }
    data class Placement(val design: Design, val plans: Plans, val gift: Gift)

    private const val PREFS = "unrot_plus"
    private const val SEED = "test.seed"
    private const val FORCE = "test.force"
    // ".f": a new key, so test phones that kept an old arm see design F too (11 Dec).
    private const val PLACED = "test.placed.f"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * The arm for this person: RevenueCat's word for each key it names, the phone's own split for the
     * rest. With [keep], the answer is saved and every later visit shows the same arm (as on iPhone),
     * so nobody sees two designs or is counted in two arms.
     */
    fun placement(context: Context, metadata: Map<String, String>, keep: Boolean = true): Placement {
        val forced = if (app.hisn.android.BuildConfig.DEBUG) parse(prefs(context).getString(FORCE, null)) else emptyMap()
        if (forced.isEmpty()) saved(context)?.let { return it }
        val local = local(context)
        val given = metadata + forced
        val placed = Placement(
            design = Design.entries.firstOrNull { it.name.equals(given["design"], ignoreCase = true) } ?: local.design,
            plans = Plans.entries.firstOrNull { it.key.equals(given["plans"], ignoreCase = true) } ?: local.plans,
            gift = Gift.entries.firstOrNull { it.key.equals(given["gift"], ignoreCase = true) } ?: local.gift
        )
        if (keep && forced.isEmpty()) prefs(context).edit().putString(PLACED, "${placed.design.name},${placed.plans.key},${placed.gift.key}").apply()
        return placed
    }

    /** The arm saved the first time a paywall was shown, or null before that. */
    fun saved(context: Context): Placement? {
        val parts = prefs(context).getString(PLACED, null)?.split(',') ?: return null
        if (parts.size != 3) return null
        return Placement(
            Design.entries.firstOrNull { it.name == parts[0] } ?: return null,
            Plans.entries.firstOrNull { it.key == parts[1] } ?: return null,
            Gift.entries.firstOrNull { it.key == parts[2] } ?: return null
        )
    }

    /**
     * Round 1 on the phone itself: four designs, yearly + monthly, three gifts, evenly. The number is
     * random, made once per install and kept only here.
     */
    fun local(context: Context): Placement {
        val p = prefs(context)
        var seed = p.getLong(SEED, 0L)
        if (seed <= 0L) {
            seed = (java.security.SecureRandom().nextLong() ushr 1).coerceAtLeast(1L)
            p.edit().putLong(SEED, seed).apply()
        }
        // 11 Dec: everyone sees F with yearly + weekly (the old designs were "real bad"); only the
        // gift is split. RevenueCat metadata can still pick any design for an A/B test.
        return Placement(Design.F, Plans.YW, Gift.entries[(seed % Gift.entries.size).toInt()])
    }

    /** Debug builds only: `adb shell am start … --es paywall "B,wy,store"` shows one arm on purpose. */
    fun force(context: Context, value: String?) {
        if (!app.hisn.android.BuildConfig.DEBUG) return
        demo = value?.split(',')?.any { it.trim() == "demo" } == true
        prefs(context).edit().apply { if (value.isNullOrBlank()) remove(FORCE) else putString(FORCE, value) }.apply()
    }

    /** Debug only: "demo" in the forced arm swaps the store for [DemoPlusStore], for screenshots without Play. */
    @Volatile var demo = false
        private set

    private fun parse(value: String?): Map<String, String> {
        if (value.isNullOrBlank()) return emptyMap()
        val out = mutableMapOf<String, String>()
        value.split(',').map { it.trim() }.forEach { part ->
            when {
                Design.entries.any { it.name.equals(part, true) } -> out["design"] = part
                Plans.entries.any { it.key.equals(part, true) } -> out["plans"] = part
                Gift.entries.any { it.key.equals(part, true) } -> out["gift"] = part
            }
        }
        return out
    }
}

/**
 * Debug builds only: the mockup's sample prices, so every paywall arm can be seen on an emulator
 * with no Play account. "Buying" turns Plus on for a week on this phone. Never in a release build.
 */
internal class DemoPlusStore : PlusStore {
    private fun o(plan: PlusPlan, price: String, micros: Long, trial: Int, gift: Boolean = false) =
        PlusOffer(plan, price, trial, plan.name, micros, "EUR", gift)
    override val offers = androidx.compose.runtime.mutableStateOf(listOf(
        // The real products (docs/UNLURE_STORE.md): 3-day trials on yearly and monthly, weekly without.
        o(PlusPlan.YEARLY, "€29.99", 29_990_000, 3), o(PlusPlan.MONTHLY, "€4.99", 4_990_000, 3),
        o(PlusPlan.WEEKLY, "€1.25", 1_250_000, 0), o(PlusPlan.LIFETIME, "€59.99", 59_990_000, 0),
        o(PlusPlan.YEARLY, "€29.99", 29_990_000, 30, gift = true), o(PlusPlan.MONTHLY, "€4.99", 4_990_000, 30, gift = true)
    ))
    override val reachable = androidx.compose.runtime.mutableStateOf(true)
    private var held: Context? = null
    override fun connect(context: Context) { held = context.applicationContext }
    override fun buy(activity: android.app.Activity, offer: PlusOffer) {
        if (app.hisn.android.BuildConfig.DEBUG) UnrotPlus.record(activity, subscribed = true, lifetime = false)
    }
    override fun refresh(context: Context) {}
    override fun close() { held = null }
}
