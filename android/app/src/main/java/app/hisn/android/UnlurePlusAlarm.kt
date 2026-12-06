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
 * Unlure Plus's two timed moments (design/unlure-paywall-2026-12-06/BUILD.md):
 *  - the gift, about three hours after someone picks "Continue with Free", once, if their test arm has one;
 *  - the reminder two days before a trial bought in the app ends, because the paywall promises it.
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
        const val ACTION_GIFT = "app.unlure.android.PLUS_GIFT"
        const val ACTION_TRIAL = "app.unlure.android.PLUS_TRIAL"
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
    private const val DAY = 24 * HOUR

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
        if (UnrotPlus.active(context) || UnrotPlus.trialEnds(context) > 0L) return
        val due = giftTime(LocalDateTime.now())
        p.edit().putString("gift.kind", gift.key).putLong("gift.due", due).apply()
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
        val p = prefs(context)
        val until = UnrotPlus.giftUntil(context)
        if (until in 1..now && !p.getBoolean("gift.endSeen", false) && !UnrotPlus.paid(context)) {
            // Shown on the day it ends and for a week after, then it lets go.
            return if (now - until < 7 * DAY) GiftState.ENDS_TODAY else GiftState.NONE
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
        val words = if (giftKind(context) == PlusTest.Gift.NOCARD) R.string.gift_note_nocard else R.string.gift_note_store
        post(context, ID_GIFT, context.getString(R.string.gift_note_title), context.getString(words), ROUTE_GIFT)
    }

    /**
     * The day the paywall named ("We remind you on …": day N−2 of an N-day trial, today counting as
     * day 1), at 10:00, never in the night. Too short a trial for that gets no reminder.
     */
    fun scheduleTrialReminder(context: Context, days: Int) {
        if (days <= 3) return
        val at = java.time.LocalDate.now().plusDays(days - 3L).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        arm(context, ACTION_TRIAL_REQ, UnlurePlusAlarm.ACTION_TRIAL, at)
    }

    internal fun trialDue(context: Context) {
        val ends = UnrotPlus.trialEnds(context)
        // Only while the trial is still running and Plus is still on: a cancelled trial gets no message.
        if (ends <= System.currentTimeMillis() || !UnrotPlus.paid(context)) return
        // The trial's last full day, the date the paywall said nothing is charged before.
        val date = java.time.Instant.ofEpochMilli(ends).atZone(ZoneId.systemDefault()).toLocalDate().minusDays(1)
            .format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))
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
