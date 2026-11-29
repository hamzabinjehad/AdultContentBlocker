package app.hisn.android

import android.content.Context
import app.hisn.core.GlassState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The few moments the glass on Unrot's Today reacts to (rules in [GlassState]): the last adult
 * page Unrot closed, the last crack sealed with a breath, the count of gold seams, and the last
 * time the person said adult content got through. Only times are kept, never what was closed.
 */
object GlassMoments {
    private const val PREFS = "glass_moments"
    private const val CRACKED = "cracked_at"
    private const val SEALED = "sealed_at"
    private const val SEAMS = "gold_seams"
    private const val BROKEN = "broken_at"
    /** Every day (epoch day) the glass broke, as strings: each one dried that day's tree. */
    private const val BROKEN_DAYS = "broken_days"
    /** Every day (epoch day) a crack was sealed with gold: that day's tree wears a gold band. */
    private const val SEALED_DAYS = "sealed_days"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * The person's own day (epoch day): in Unrot, before the day end they chose (up to 4 am) it is
     * still yesterday, so a slip or a seal after midnight belongs to the tree it happened under.
     */
    @JvmStatic
    fun personDay(context: Context): Long =
        if (Edition.islamic) LocalDate.now(ZoneId.systemDefault()).toEpochDay()
        else runCatching { app.hisn.android.nativeshell.UnrotTrees.today(context) }.getOrDefault(LocalDate.now(ZoneId.systemDefault()).toEpochDay())

    /**
     * An adult page was closed: the glass cracks. [notify] is false when the person told Unrot
     * themselves ("I went looking, and it was stopped"): they are already looking at the app.
     */
    @JvmStatic
    @JvmOverloads
    fun cracked(context: Context, notify: Boolean = true) {
        runCatching { prefs(context).edit().putLong(CRACKED, System.currentTimeMillis()).apply() }
        DayWidget.update(context)
        if (!Edition.islamic && notify) crackNotice(context)
    }

    /** A quiet channel: no sound, and private on the lock screen. The old "glass" channel made a sound. */
    private const val CHANNEL = "glass_quiet"
    private const val OLD_CHANNEL = "glass"
    private const val NOTICE_ID = 7301

    /**
     * "Your glass cracked": six minutes to seal it with a breath, with Breathe one tap away.
     * It never says what was closed, so it is safe on a lock screen; it goes away on its own
     * when the window closes, and as soon as a breath seals it.
     */
    private fun crackNotice(context: Context) {
        runCatching {
            val manager = context.getSystemService(android.app.NotificationManager::class.java) ?: return
            if (!Permissions.notifications(context)) return
            Compat.createChannel(context, CHANNEL, R.string.glass_channel, android.app.NotificationManager.IMPORTANCE_LOW)
            if (android.os.Build.VERSION.SDK_INT >= 26) runCatching { manager.deleteNotificationChannel(OLD_CHANNEL) }
            val flags = android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            val open = android.app.PendingIntent.getActivity(context, 30,
                android.content.Intent(context, ShellActivity::class.java), flags)
            val breathe = android.app.PendingIntent.getActivity(context, 31,
                android.content.Intent(context, BreatheActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK), flags)
            val body = context.getString(R.string.glass_notice_body, app.hisn.android.nativeshell.glassShort(GlassState.SEAL_WINDOW_MS))
            val b = Compat.builder(context, CHANNEL, android.app.NotificationManager.IMPORTANCE_LOW)
                .setSmallIcon(R.drawable.ic_pause).setColor(0xFFE7C684.toInt())
                .setContentTitle(context.getString(R.string.glass_notice_title))
                .setContentText(body)
                .setStyle(android.app.Notification.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
                .addAction(android.app.Notification.Action.Builder(null, context.getString(R.string.nudge_breathe), breathe).build())
                .setCategory(android.app.Notification.CATEGORY_REMINDER)
                // On the lock screen only "Unlure" shows, never the words.
                .setVisibility(android.app.Notification.VISIBILITY_PRIVATE)
            if (android.os.Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(GlassState.SEAL_WINDOW_MS)
            manager.notify(NOTICE_ID, b.build())
        }
    }

    private fun clearNotice(context: Context) {
        runCatching { context.getSystemService(android.app.NotificationManager::class.java)?.cancel(NOTICE_ID) }
    }

    /** A breathing pause: inside the window it seals the crack with gold. */
    @JvmStatic
    fun breathed(context: Context) {
        runCatching {
            val p = prefs(context)
            val now = System.currentTimeMillis()
            if (GlassState.breathSeals(now, p.getLong(CRACKED, 0L), p.getLong(SEALED, 0L))) {
                val days = HashSet(p.getStringSet(SEALED_DAYS, emptySet()) ?: emptySet())
                days.add(personDay(context).toString())
                p.edit().putLong(SEALED, now).putInt(SEAMS, p.getInt(SEAMS, 0) + 1).putStringSet(SEALED_DAYS, days).apply()
                clearNotice(context)
                DayWidget.update(context)
            }
        }
    }

    /** The person's own report that adult content got through: the glass breaks and [day]'s tree dries. */
    @JvmStatic
    @JvmOverloads
    fun broke(context: Context, day: Long = personDay(context)) {
        runCatching {
            val p = prefs(context)
            val days = HashSet(p.getStringSet(BROKEN_DAYS, emptySet()) ?: emptySet())
            // A phone from before the list kept only the last day: carry it over before it is overwritten.
            if (!p.contains(BROKEN_DAYS)) brokenDay(context).takeIf { it >= 0L }?.let { days.add(it.toString()) }
            days.add(day.toString())
            p.edit().putLong(BROKEN, System.currentTimeMillis()).putStringSet(BROKEN_DAYS, days).apply()
        }
        clearNotice(context)
        DayWidget.update(context)
    }

    /** True when a crack was sealed in the last [ms] milliseconds: the breath just did it. */
    fun sealedWithin(context: Context, ms: Long): Boolean = runCatching {
        val at = prefs(context).getLong(SEALED, 0L)
        at > 0 && System.currentTimeMillis() - at in 0..ms
    }.getOrDefault(false)

    /** The day (epoch day) the glass last broke, or -1: that day's tree in the wood stays dry. */
    fun brokenDay(context: Context): Long = runCatching {
        val at = prefs(context).getLong(BROKEN, 0L)
        if (at <= 0L) -1L else Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }.getOrDefault(-1L)

    /**
     * Every day the glass broke (epoch days, the person's own days). A phone from before the list
     * kept only the legacy single [brokenDay]; [broke] carries it into the list.
     */
    fun brokenDays(context: Context): LongArray = runCatching {
        val p = prefs(context)
        if (!p.contains(BROKEN_DAYS)) return@runCatching brokenDay(context).takeIf { it >= 0L }?.let { longArrayOf(it) } ?: LongArray(0)
        (p.getStringSet(BROKEN_DAYS, emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSortedSet().toLongArray()
    }.getOrDefault(LongArray(0))

    /** Every day a crack was sealed with gold (epoch days). */
    fun sealedDays(context: Context): LongArray = runCatching {
        (prefs(context).getStringSet(SEALED_DAYS, emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.sorted().toLongArray()
    }.getOrDefault(LongArray(0))

    /** Marks a day sealed with gold without a crack: riding out an urge in Help now. */
    @JvmStatic
    fun sealToday(context: Context) {
        runCatching {
            val p = prefs(context)
            val days = HashSet(p.getStringSet(SEALED_DAYS, emptySet()) ?: emptySet())
            days.add(personDay(context).toString())
            p.edit().putStringSet(SEALED_DAYS, days).apply()
        }
    }

    fun seams(context: Context): Int = runCatching { prefs(context).getInt(SEAMS, 0) }.getOrDefault(0)

    /** When Unrot last closed an adult page (the crack), or 0. Today says "Cracked at 14:02". */
    fun crackedAt(context: Context): Long = runCatching { prefs(context).getLong(CRACKED, 0L) }.getOrDefault(0L)

    /** When the person last said adult content got through, or 0. Clean time counts from here. */
    fun brokenAt(context: Context): Long = runCatching { prefs(context).getLong(BROKEN, 0L) }.getOrDefault(0L)

    private const val GIVEN = "given_back_ms"

    /** The time given back as Today last read it, kept so the home-screen widget can show it. */
    fun rememberGiven(context: Context, ms: Long) {
        runCatching {
            val p = prefs(context)
            if (p.getLong(GIVEN, -1L) != ms) { p.edit().putLong(GIVEN, ms).apply(); DayWidget.update(context) }
        }
    }

    fun lastGiven(context: Context): Long = runCatching { prefs(context).getLong(GIVEN, 0L) }.getOrDefault(0L)

    /**
     * The widget's picture, as Today draws it: the glass's own painting while cracked or sealed,
     * else today's tree at its stage inside the empty jar (a plain dry tree after a slip).
     */
    @JvmStatic
    fun widgetArt(context: Context, day: Int): android.graphics.Bitmap? = runCatching {
        val look = now(context).look
        val whole = when (look) {
            GlassState.Look.CRACKED -> R.drawable.unrot_glass_cracked
            GlassState.Look.GOLD -> R.drawable.unrot_glass_gold
            else -> 0
        }
        val size = 360
        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        fun draw(res: Int, left: Int, top: Int, side: Int) {
            androidx.core.content.ContextCompat.getDrawable(context, res)?.let { it.setBounds(left, top, left + side, top + side); it.draw(canvas) }
        }
        if (whole != 0) draw(whole, 0, 0, size) else {
            val forest = app.hisn.android.nativeshell.UnrotTrees.read(context, day)
            val stage = app.hisn.android.nativeshell.UnrotTrees.stage(context)
            draw(R.drawable.unrot_glass_empty, 0, 0, size)
            val side = (size * app.hisn.android.nativeshell.treeStageSize(stage, forest.todayDry)).toInt()
            draw(app.hisn.android.nativeshell.treeStageArt(stage, forest.todayKind, forest.todayDry),
                (size - side) / 2, (size * .715f - side * .93f).toInt(), side)
        }
        bitmap
    }.getOrNull()

    /** "Young lemon tree" and "19 trees in your forest" for the widget: the tree only, never what was closed. */
    @JvmStatic
    fun widgetWords(context: Context, day: Int): Array<String>? = runCatching {
        val forest = app.hisn.android.nativeshell.UnrotTrees.read(context, day)
        val stage = app.hisn.android.nativeshell.UnrotTrees.stage(context)
        val res = context.resources
        val name = res.getString(app.hisn.android.nativeshell.treeKindName(forest.todayKind)).lowercase()
        val words = when {
            forest.todayDry -> res.getString(R.string.tr_plaque_dry, name)
            stage <= 0 -> res.getString(R.string.tr_plaque_seed, name)
            stage == 1 -> res.getString(R.string.tr_plaque_sprout, name)
            stage == 2 -> res.getString(R.string.tr_plaque_sapling, name)
            stage == 3 -> res.getString(R.string.tr_plaque_young, name)
            else -> res.getString(R.string.tr_plaque_full, name)
        }.replaceFirstChar { it.uppercase() }
        arrayOf(words, res.getQuantityString(R.plurals.tr_forest_safe, forest.planted, forest.planted))
    }.getOrNull()

    /** "Given back 2h 35m" for the widget, or null before anything is given back. */
    @JvmStatic
    fun widgetGiven(context: Context): String? {
        val ms = lastGiven(context)
        return if (ms < 60_000L) null else context.getString(R.string.widget_given_label, app.hisn.android.nativeshell.glassShort(ms))
    }

    fun now(context: Context): GlassState = runCatching {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val sealed = p.getLong(SEALED, 0L)
        // The sealed day and today are the person's own days in Unrot, the same days the tree uses.
        val sealedDay = when {
            sealed <= 0 -> -1L
            Edition.islamic -> Instant.ofEpochMilli(sealed).atZone(zone).toLocalDate().toEpochDay()
            else -> runCatching { app.hisn.android.nativeshell.UnrotTrees.dayOf(context, sealed) }
                .getOrDefault(Instant.ofEpochMilli(sealed).atZone(zone).toLocalDate().toEpochDay())
        }
        GlassState.at(now, p.getLong(CRACKED, 0L), sealed, p.getLong(BROKEN, 0L), sealedDay, personDay(context))
    }.getOrDefault(GlassState.at(0, 0, 0, 0, 0, 0))
}
