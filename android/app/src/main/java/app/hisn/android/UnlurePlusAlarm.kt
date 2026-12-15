package app.hisn.android

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.hisn.android.nativeshell.PlusTest
import app.hisn.android.nativeshell.UnrotPlus
import app.hisn.android.nativeshell.unrotEdition
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Unlure Plus's timed moments (design/unlure-paywall-2026-12-06/BUILD.md):
 *  - the gift, about three hours after someone picks "Continue with Free", once, if their test arm has one;
 *  - the same gift as the win-back, armed once when a paid Unlimited lapses (as on the iPhone);
 *  - the reminder shortly before a trial bought in the app ends, because the paywall promises it.
 *
 * Each arms one inexact alarm. A notification goes out only if the person already allows them;
 * the gift also waits as a card in Today, so nobody misses it for having notifications off.
 * Nothing here names what Unlure blocks: a notification can be read on a lock screen by anyone.
 */
class UnlurePlusAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!unrotEdition || intent == null) return
        runCatching {
            when (intent.action) {
                ACTION_GIFT -> PlusMoments.giftDue(context)
                ACTION_TRIAL -> PlusMoments.trialDue(context)
            }
        }.onFailure { android.util.Log.w("UnlurePlusAlarm", "Plus moment could not be posted", it) }
    }

    internal companion object {
        const val ACTION_GIFT = "app.unlureAddiction.android.PLUS_GIFT"
        const val ACTION_TRIAL = "app.unlureAddiction.android.PLUS_TRIAL"
    }
}

internal object PlusMoments {
    private const val PREFS = "unrot_plus"
    private const val CHANNEL = "unlure_plus"
    private const val ID_GIFT = 0x504C
    private const val ID_TRIAL = 0x504D
    /** The route a gift notification opens (read by ShellActivity). */
    const val ROUTE_GIFT = "plusgift"
    private const val HOUR = 3_600_000L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** What the Today card and the Plus page should show about the gift. */
    enum class GiftState { NONE, WAITING, ENDS_TODAY }

    /**
     * "Continue with Free" was chosen. Arms the gift once, if this person's arm has one, they never
     * had Plus or a trial here, and no gift was ever armed before.
     */
    fun freeChosen(context: Context, gift: PlusTest.Gift) {
        val p = prefs(context)
        if (gift == PlusTest.Gift.NONE || p.contains("gift.kind")) return
        if (UnrotPlus.active(context) || UnrotPlus.everHad(context) || UnrotPlus.trialEnds(context) > 0L) return
        val due = giftTime(LocalDateTime.now())
        p.edit().putString("gift.kind", gift.key).putLong("gift.due", due).apply()
        arm(context, ACTION_GIFT_REQ, UnlurePlusAlarm.ACTION_GIFT, due)
    }

    /**
     * A lapsed Unlimited (owner, 10 Dec, as on the iPhone's UnlureGift.armWinBack): the same gift,
     * armed once per install for someone who HAD Plus and let it end — the win-back. It waits as
     * the lock screen's banner, since Today is closed to them (UnlureGate).
     */
    fun armWinBack(context: Context, gift: PlusTest.Gift) {
        val p = prefs(context)
        if (gift == PlusTest.Gift.NONE || p.contains("gift.kind")) return
        if (UnrotPlus.active(context) || !UnrotPlus.everHad(context) || UnrotPlus.giftUntil(context) > 0L) return
        val due = giftTime(LocalDateTime.now())
        p.edit().putString("gift.kind", gift.key).putLong("gift.due", due).putBoolean("gift.winback", true).apply()
        arm(context, ACTION_GIFT_REQ, UnlurePlusAlarm.ACTION_GIFT, due)
    }

    /** Three hours on; inside 22:00–06:00 it moves to 09:00, never into the night lock. */
    internal fun giftTime(now: LocalDateTime): Long {
        var at = now.plusHours(3)
        if (at.hour >= 22) at = at.toLocalDate().plusDays(1).atTime(9, 0)
        else if (at.hour < 6) at = at.toLocalDate().atTime(9, 0)
        return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** Debug builds only: a gift of [gift] waiting now, to look at its page. */
    fun debugGift(context: Context, gift: PlusTest.Gift) {
        if (!BuildConfig.DEBUG) return
        prefs(context).edit().putString("gift.kind", gift.key).putLong("gift.due", 0L).remove("gift.used").remove("gift.dismissed").apply()
    }

    fun giftKind(context: Context): PlusTest.Gift =
        PlusTest.Gift.entries.firstOrNull { it.key == prefs(context).getString("gift.kind", null) } ?: PlusTest.Gift.NONE

    fun giftState(context: Context, now: Long = System.currentTimeMillis()): GiftState {
        // Unlimited for everyone: no gift month ever ends or waits — Plus never lapses.
        if (app.hisn.android.nativeshell.UnrotPlus.UNLIMITED) return GiftState.NONE
        val p = prefs(context)
        val until = UnrotPlus.giftUntil(context)
        if (until > 0L) {
            // "Your Plus month ends today": only on that calendar day (as on iPhone), until seen.
            val zone = ZoneId.systemDefault()
            val endDay = java.time.Instant.ofEpochMilli(until).atZone(zone).toLocalDate()
            val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            if (endDay == today && !p.getBoolean("gift.endSeen", false) && !UnrotPlus.paid(context)) return GiftState.ENDS_TODAY
        }
        val kind = giftKind(context)
        if (kind == PlusTest.Gift.NONE || p.getBoolean("gift.used", false) || UnrotPlus.active(context)) return GiftState.NONE
        return if (p.getLong("gift.due", Long.MAX_VALUE) <= now) GiftState.WAITING else GiftState.NONE
    }

    /** "Not now": the Today card goes; the gift still waits on the Plus page in You. */
    fun giftDismissed(context: Context) { prefs(context).edit().putBoolean("gift.dismissed", true).apply() }
    fun giftCardShown(context: Context): Boolean = when (giftState(context)) {
        GiftState.WAITING -> !prefs(context).getBoolean("gift.dismissed", false)
        GiftState.ENDS_TODAY -> true
        GiftState.NONE -> false
    }

    /** The gift was taken: a trial bought, or the no-card month opened. */
    fun giftUsed(context: Context) {
        prefs(context).edit().putBoolean("gift.used", true).apply()
        context.getSystemService(NotificationManager::class.java)?.cancel(ID_GIFT)
    }

    fun giftEndSeen(context: Context) { prefs(context).edit().putBoolean("gift.endSeen", true).apply() }

    internal fun giftDue(context: Context) {
        if (giftState(context) != GiftState.WAITING) return
        // The win-back gets its own words: this gift is for someone whose Unlimited has ended.
        if (prefs(context).getBoolean("gift.winback", false)) {
            post(context, ID_GIFT, context.getString(R.string.win_back_note_title), context.getString(R.string.win_back_note_body), ROUTE_GIFT)
            return
        }
        val words = if (giftKind(context) == PlusTest.Gift.NOCARD) R.string.gift_note_nocard else R.string.gift_note_store
        post(context, ID_GIFT, context.getString(R.string.gift_note_title), context.getString(words), ROUTE_GIFT)
    }

    /**
     * The day the paywall named ("We remind you on …"), at 10:00, never in the night. A longer
     * trial is reminded two days before it ends, a short one (the 3-day trial) one day before —
     * today counts as day 1, as on the iPhone (PlusGiftClock.remindBeforeFor). A trial of one
     * or two days gets no reminder.
     */
    fun scheduleTrialReminder(context: Context, days: Int) {
        val date = app.hisn.android.nativeshell.trialReminderDate(java.time.LocalDate.now(), days) ?: return
        val at = date.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        prefs(context).edit().putLong("trial.remindAt", at).apply()
        arm(context, ACTION_TRIAL_REQ, UnlurePlusAlarm.ACTION_TRIAL, at)
    }

    /**
     * Alarms do not survive a restart: arms again the gift still waiting to be offered and the
     * trial reminder still to come. Called after the phone starts.
     */
    fun rearm(context: Context) {
        if (!unrotEdition) return
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val due = p.getLong("gift.due", 0L)
        if (giftKind(context) != PlusTest.Gift.NONE && due > now && !p.getBoolean("gift.used", false) && !UnrotPlus.active(context)) {
            arm(context, ACTION_GIFT_REQ, UnlurePlusAlarm.ACTION_GIFT, due)
        }
        val remind = p.getLong("trial.remindAt", 0L)
        if (remind > now && UnrotPlus.trialEnds(context) > now) arm(context, ACTION_TRIAL_REQ, UnlurePlusAlarm.ACTION_TRIAL, remind)
    }

    internal fun trialDue(context: Context) {
        val ends = UnrotPlus.trialEnds(context)
        // Only while the trial is still running and Plus is still on: a cancelled trial gets no message.
        // The store's last answer, not the offline grace window: a running trial is not dropped because
        // the app was not opened for a few days, and a trial the store saw cancelled gets no message.
        if (ends <= System.currentTimeMillis() || !UnrotPlus.storeSaysSubscribed(context)) return
        // The day the trial ends, as the paywall named it ("Nothing is charged before …").
        val date = java.time.Instant.ofEpochMilli(ends).atZone(ZoneId.systemDefault()).toLocalDate()
            .format(context.resources.configuration.let { androidx.core.os.ConfigurationCompat.getLocales(it)[0] }.let { l ->
                if (l?.language == "de" && !Edition.islamic) DateTimeFormatter.ofPattern("d. MMMM", l) else DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH) })
        post(context, ID_TRIAL, context.getString(R.string.trial_note_title, date), context.getString(R.string.trial_note_body), null)
    }

    private const val ACTION_GIFT_REQ = 41
    private const val ACTION_TRIAL_REQ = 42

    private fun arm(context: Context, request: Int, action: String, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val fire = PendingIntent.getBroadcast(context, request,
            Intent(context, UnlurePlusAlarm::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        runCatching { alarms.setWindow(AlarmManager.RTC_WAKEUP, at.coerceAtLeast(System.currentTimeMillis() + 60_000L), 20 * 60_000L, fire) }
            .onFailure { android.util.Log.w("UnlurePlusAlarm", "Plus moment could not be armed", it) }
    }

    private fun post(context: Context, id: Int, title: String, body: String, route: String?) {
        val notifications = context.getSystemService(NotificationManager::class.java) ?: return
        if (!Permissions.notifications(context)) return
        Compat.createChannel(context, CHANNEL, R.string.gift_channel, NotificationManager.IMPORTANCE_DEFAULT)
        val open = PendingIntent.getActivity(context, id,
            Intent(context, ShellActivity::class.java).apply { if (route != null) putExtra(HisnReminders.EXTRA_OPEN, route) }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notifications.notify(id, Compat.builder(context, CHANNEL, NotificationManager.IMPORTANCE_DEFAULT)
            .setSmallIcon(R.drawable.ic_pause).setColor(context.getColor(R.color.accent))
            .setContentTitle(title).setContentText(body)
            .setContentIntent(open).setAutoCancel(true)
            .setCategory(android.app.Notification.CATEGORY_RECOMMENDATION).build())
    }
}
