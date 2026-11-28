package app.hisn.android.nativeshell

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import app.hisn.core.HabitDay
import java.time.LocalDate

/**
 * Hisn's daily loop (design/hisn-premium-habits-2026-11-27), kept in the shell's "hisn-native"
 * preferences with the same keys as the iPhone app:
 *  - sealed.<epochDay>       all three of the day's tasks were done; set once, never unset
 *  - seal.shown.<epochDay>   the seal page was shown for that day
 *  - opened.<epochDay>       "Bismillāh, I begin my day" was tapped
 *  - intent.<epochDay>       the intention written that evening, for the next day
 *  - gifts.opened            the gift nights put on the shelf
 *  - harvest.pick.<saturday> the one thing chosen for the week after that harvest
 * A slip never removes a seal or a gift.
 */
internal object HisnHabit {
    const val PREFS = "hisn-native"
    val TASKS = listOf("hisn:adhkar", "hisn:read", "hisn:reflect")

    /** Bumped on every change, so screens that read the preferences redraw. */
    val version = mutableIntStateOf(0)

    private fun prefs(c: Context): SharedPreferences = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun bump() { version.intValue++ }

    fun today(): Long = LocalDate.now().toEpochDay()

    fun taskDone(c: Context, day: Long, route: String): Boolean = prefs(c).getBoolean("today.$day.$route", false)
    fun tasks(c: Context, day: Long): BooleanArray = BooleanArray(3) { taskDone(c, day, TASKS[it]) }
    fun taskCount(c: Context, day: Long): Int = tasks(c, day).count { it }

    fun sealed(c: Context, day: Long): Boolean = prefs(c).getBoolean("sealed.$day", false)
    fun sealShown(c: Context, day: Long): Boolean = prefs(c).getBoolean("seal.shown.$day", false)
    fun markSealShown(c: Context, day: Long) { prefs(c).edit().putBoolean("seal.shown.$day", true).apply(); bump() }

    /**
     * Called each time one of today's tasks is ticked. Seals the day the moment the third is done,
     * whichever it is, and redraws the widget. True when this call sealed it.
     */
    fun afterTask(c: Context): Boolean {
        val day = today()
        var sealedNow = false
        if (!sealed(c, day) && taskCount(c, day) == 3) {
            prefs(c).edit().putBoolean("sealed.$day", true).apply()
            sealedNow = true
        }
        bump()
        refreshWidget(c)
        return sealedNow
    }

    /** Asks the home-screen widget to redraw (DayWidget.update is package-private to the Java side). */
    fun refreshWidget(c: Context) {
        app.hisn.android.HisnWidgets.updateAll(c)
        runCatching {
            val manager = android.appwidget.AppWidgetManager.getInstance(c) ?: return
            val ids = manager.getAppWidgetIds(android.content.ComponentName(c, app.hisn.android.DayWidget::class.java))
            if (ids == null || ids.isEmpty()) return
            c.sendBroadcast(android.content.Intent(c, app.hisn.android.DayWidget::class.java)
                .setAction(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }

    fun opened(c: Context, day: Long): Boolean = prefs(c).getBoolean("opened.$day", false)
    fun markOpened(c: Context, day: Long) { prefs(c).edit().putBoolean("opened.$day", true).apply(); bump() }

    fun intent(c: Context, day: Long): String = prefs(c).getString("intent.$day", "").orEmpty().trim()
    fun setIntent(c: Context, day: Long, text: String) {
        val t = text.trim()
        prefs(c).edit().apply { if (t.isEmpty()) remove("intent.$day") else putString("intent.$day", t) }.apply()
        bump()
    }

    fun giftsOpened(c: Context): Set<Int> =
        prefs(c).getStringSet("gifts.opened", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    /** Puts the gift on the shelf and keeps its saying in the library's saved sayings. */
    fun openGift(c: Context, night: Int) {
        val now = prefs(c).getStringSet("gifts.opened", emptySet()).orEmpty() + night.toString()
        prefs(c).edit().putStringSet("gifts.opened", now).apply()
        GIFTS.firstOrNull { it.night == night }?.let { g ->
            HisnSayings.loadSaved(c)
            if (g.saying !in HisnSayings.saved.value) HisnSayings.toggleSaved(c, g.saying)
        }
        bump()
    }

    fun harvestPick(c: Context, saturday: Long): String = prefs(c).getString("harvest.pick.$saturday", "").orEmpty()
    fun setHarvestPick(c: Context, saturday: Long, text: String) {
        prefs(c).edit().putString("harvest.pick.$saturday", text).apply(); bump()
    }

    fun slipped(c: Context, day: Long): Boolean = HisnSlips.slipped(c, day)

    fun mark(c: Context, day: Long): HabitDay.Mark = HabitDay.mark(sealed(c, day), taskCount(c, day), slipped(c, day))

    /** Every sealed day, from the stored keys: a count that only grows. */
    fun sealedTotal(c: Context): Int = prefs(c).all.count { (k, v) -> k.startsWith("sealed.") && v == true }

    fun sealedIn(c: Context, from: Long, to: Long): Int = (from..to).count { sealed(c, it) }

    /** The person's own steps for tomorrow, from the evening's early warning. */
    fun planSteps(c: Context, day: Long): List<String> =
        prefs(c).getString("signplan.$day", "").orEmpty().split(',').filter { it.isNotBlank() }

    /** Victory times (millis) inside [from]..[to] epoch days. */
    fun victoriesIn(c: Context, from: Long, to: Long): List<Long> =
        HisnVictories.all(c).map { it.at }.filter {
            val d = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
            d in from..to
        }
}

/** One gift on the road: its night, its painted object, its name, and the saying (row in sayings.tsv) it carries. */
internal data class HisnGift(val night: Int, val icon: String, val nameRes: Int, val saying: Int)

/**
 * The nine objects: the eight drawn in screen 3, and night 30, which the mockup names in its text
 * (the owner asked for it on 28 Nov 2026). Sayings are fixed rows of assets/sayings/sayings.tsv
 * (index among its Q lines), chosen once so a gift always carries the same word:
 * 51 Ibn al-Qayyim (the heart's rust is heedlessness), 548 Ibn Rajab (a little patience, then long rest),
 * 546 al-Ḥasan via Ibn Rajab (every day without sin is an ʿīd), 369 Ibn al-Qayyim (doubts by certainty,
 * desires by patience), 542 al-Ḥasan (a good deed is light in the heart), 536 as-Saʿdī (who leaves desire
 * for Allah), 175 Ibn al-Qayyim (who trains the self to go against desire overcomes it), 549 (resolve
 * boils in hearts), 269 Ibn al-Qayyim (only dhikr guards against Shayṭān).
 * The iPhone app carries the same nine, found by their text (HisnGifts in HisnHabits.swift).
 */
internal val GIFTS = listOf(
    HisnGift(1, "gift_candle", app.hisn.android.R.string.hh_gift_candle, 51),
    HisnGift(3, "gift_hilal", app.hisn.android.R.string.hh_gift_hilal, 548),
    HisnGift(7, "medal", app.hisn.android.R.string.hh_gift_medal, 546),
    HisnGift(12, "gift_lamp", app.hisn.android.R.string.hh_gift_lamp, 369),
    HisnGift(14, "lantern", app.hisn.android.R.string.hh_gift_lantern, 542),
    HisnGift(21, "gift_full_moon", app.hisn.android.R.string.hh_gift_moon, 536),
    HisnGift(30, "olive", app.hisn.android.R.string.hh_gift_olive, 175),
    HisnGift(40, "gift_dome", app.hisn.android.R.string.hh_gift_dome, 549),
    HisnGift(90, "gift_fortress", app.hisn.android.R.string.hh_gift_fortress, 269)
)

/** Bukhārī 6464, the words the seal page carries; English as Muhsin Khan's translation (sunnah.com). */
internal const val SEAL_HADITH_AR = "«وَأَنَّ أَحَبَّ الأَعْمَالِ أَدْوَمُهَا إِلَى اللَّهِ وَإِنْ قَلَّ»"
internal const val SEAL_HADITH_EN = "“…and that the most beloved deed to Allah is the most regular and constant even if it were little.”"
