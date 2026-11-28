package app.hisn.android.nativeshell

import android.content.Context
import app.hisn.android.GlassMoments
import app.hisn.android.StepIns
import app.hisn.core.GlassGrowth
import java.time.LocalDate

/**
 * The water the plant has had, and where it came from (see [GlassGrowth]): time given back from
 * feeds weighed against the person's own usual day, finished days on which the glass did not
 * break, and acts (walking away, a breath). The last two are banked day by day, because the
 * counts behind them are only kept for sixty days.
 */
internal class Water(
    val total: Long,
    /** Water from time given back, after weighing. */
    val time: Long,
    val clean: Long,
    val cleanDays: Int,
    val acts: Long,
    /** Acts today that gave water, 0 to [GlassGrowth.ACTS_A_DAY]. */
    val actsToday: Int
) {
    val stage: Int get() = GlassGrowth.stage(total)
    val part: Float get() = GlassGrowth.part(total)
    val toNext: Long get() = GlassGrowth.toNext(total)
    val inJar: Long get() = GlassGrowth.inJar(total)
    /** Trees that grew under the glass and were planted in the wood. */
    val jarTrees: Int get() = GlassGrowth.jarTrees(total)

    companion object { val None = Water(0L, 0L, 0L, 0, 0L, 0) }
}

internal object GlassWater {
    private const val PREFS = "unrot-water"
    private const val SETTLED = "settled"
    private const val CLEAN = "cleanMs"
    private const val CLEAN_DAYS = "cleanDays"
    private const val ACTS = "actsMs"
    private const val MAX = "max"
    /** StepIns keeps sixty days; one less, so a day is never read after it was dropped. */
    private const val REACH_DAYS = 59L

    private fun actsOn(context: Context, day: LocalDate): Int {
        val counts = StepIns.day(context, day)
        // Planning the hard hours ahead is an act too (UnrotAhead.kt).
        return (counts[StepIns.WALKED] ?: 0) + (counts[StepIns.BREATHED] ?: 0) + (if (Ahead.planned(context, day)) 1 else 0)
    }

    /**
     * Reads the water and banks every finished day that was not banked yet. [day] is the person's
     * day with Unrot (1 on the first day; 0 or less is read as 1). Safe to call often: a day is
     * banked once.
     */
    fun read(context: Context, day: Int, wins: WinsSummary?): Water = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now()
        val start = today.minusDays((day.coerceAtLeast(1) - 1).toLong())
        var clean = prefs.getLong(CLEAN, 0L)
        var cleanDays = prefs.getInt(CLEAN_DAYS, 0)
        var acts = prefs.getLong(ACTS, 0L)
        val settled = prefs.getLong(SETTLED, Long.MIN_VALUE)
        val yesterday = today.minusDays(1)
        var from = start
        if (settled != Long.MIN_VALUE && !LocalDate.ofEpochDay(settled).isBefore(from)) from = LocalDate.ofEpochDay(settled).plusDays(1)
        if (from.isBefore(today.minusDays(REACH_DAYS))) from = today.minusDays(REACH_DAYS)
        if (!from.isAfter(yesterday)) {
            val broken = GlassMoments.brokenDay(context)
            var d = from
            while (!d.isAfter(yesterday)) {
                acts += GlassGrowth.actsWater(actsOn(context, d))
                if (d.toEpochDay() != broken) { clean += GlassGrowth.CLEAN_DAY_MS; cleanDays++ }
                d = d.plusDays(1)
            }
            prefs.edit().putLong(SETTLED, yesterday.toEpochDay()).putLong(CLEAN, clean).putInt(CLEAN_DAYS, cleanDays).putLong(ACTS, acts).apply()
        }
        val actsToday = actsOn(context, today).coerceIn(0, GlassGrowth.ACTS_A_DAY)
        val time = GlassGrowth.timeWater(wins?.givenBackMs ?: 0L, wins?.base?.feedMs ?: 0L)
        val reached = prefs.getLong(MAX, 0L)
        val total = GlassGrowth.total(time, clean, acts + GlassGrowth.actsWater(actsToday), reached)
        if (total > reached) prefs.edit().putLong(MAX, total).apply()
        Water(total, time, clean, cleanDays, acts + GlassGrowth.actsWater(actsToday), actsToday)
    }.getOrDefault(Water.None)
}
