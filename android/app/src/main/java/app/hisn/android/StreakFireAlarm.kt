package app.hisn.android

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import app.hisn.android.nativeshell.FireLook
import app.hisn.android.nativeshell.FireOrange
import app.hisn.android.nativeshell.UnrotFire
import app.hisn.android.nativeshell.UnrotFireArt
import app.hisn.android.nativeshell.UnrotFireSettings
import app.hisn.android.nativeshell.UnrotTrees
import app.hisn.android.nativeshell.unrotEdition
import app.hisn.core.StreakFire
import app.hisn.core.StreakNight
import java.time.LocalTime
import java.time.ZoneId

/**
 * Unlure's streak fire in the evening (design/unlure-streak-2026-12-07/BUILD-v2.md, 5), both off
 * until the person turns them on from the streak page:
 *  - the evening line at 21:30: "23 days! Keep your fire burning tonight.", once a day, and not
 *    when the app was opened from 21:00 on (checked here, when it fires);
 *  - the fire at night: a quiet ongoing notification from 21:30 until the day ends, with the
 *    countdown to the next day counting.
 *
 * One inexact alarm at 21:30 does both; a second at the day's end takes the fire at night away
 * and redraws the fire widget. Only the number and the fire, never what is blocked.
 * Declared in the Unlure manifest only (src/general); the Islamic edition never arms it.
 */
class StreakFireAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!unrotEdition || intent == null) return
        runCatching {
            when (intent.action) {
                ACTION_EVENING -> evening(context, force = false)
                ACTION_DAY_END -> dayEnd(context)
            }
        }.onFailure { android.util.Log.w(TAG, "Streak fire alarm failed", it) }
        runCatching { schedule(context) }
    }

    companion object {
        private const val TAG = "StreakFireAlarm"
        const val ACTION_EVENING = "app.unlureAddiction.android.FIRE_EVENING"
        const val ACTION_DAY_END = "app.unlureAddiction.android.FIRE_DAY_END"
        private const val CHANNEL = "streak_fire"
        private const val CHANNEL_NIGHT = "streak_night"
        private const val ID_EVENING = 0x4649
        private const val ID_NIGHT = 0x464A
        private const val REQ_EVENING = 51
        private const val REQ_DAY_END = 52

        /** Whether Android lets these notifications show. */
        @JvmStatic fun canNotify(context: Context): Boolean = Permissions.notifications(context)

        /** The fire as the receivers see it: the same read as Today. */
        private fun fire(context: Context): StreakFire.Read {
            val day = runCatching { PersonalStore.dayNumber(PersonalStore(context).profile()) }.getOrDefault(1)
            return UnrotFire.read(context, day)
        }

        /** The app came to the front: remember when, re-arm, and bring the fire at night up to date. */
        @JvmStatic fun opened(context: Context) {
            if (!unrotEdition) return
            UnrotFireSettings.setOpenedAt(context, System.currentTimeMillis())
            changed(context)
        }

        /** A switch moved, or the app opened: arm what is on, and show or take away the fire at night. */
        @JvmStatic fun changed(context: Context) {
            if (!unrotEdition) return
            runCatching { schedule(context) }
            runCatching {
                val minute = UnrotTrees.minuteNow(context)
                if (UnrotFireSettings.night(context) && StreakNight.nightNow(minute, UnrotTrees.dayEndHour(context))) postNight(context, fire(context))
                else cancel(context, ID_NIGHT)
            }.onFailure { android.util.Log.w(TAG, "Fire at night could not be updated", it) }
        }

        /** Arms 21:30 while either reminder is on, and the day's end always (it also redraws the widget). */
        @JvmStatic fun schedule(context: Context) {
            if (!unrotEdition) return
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val zone = ZoneId.systemDefault()
            val now = java.time.LocalDateTime.now()
            val evening = pending(context, REQ_EVENING, ACTION_EVENING)
            if (UnrotFireSettings.evening(context) || UnrotFireSettings.night(context)) {
                var at = now.toLocalDate().atTime(LocalTime.of(StreakNight.EVENING_MINUTE / 60, StreakNight.EVENING_MINUTE % 60))
                if (!at.isAfter(now)) at = at.plusDays(1)
                runCatching { alarms.setWindow(AlarmManager.RTC_WAKEUP, at.atZone(zone).toInstant().toEpochMilli(), 10 * 60_000L, evening) }
            } else alarms.cancel(evening)
            // The day's end: not worth waking the phone for; it runs at the next wake after it.
            val end = now.plusMinutes(StreakNight.minutesLeft(now.hour * 60 + now.minute, UnrotTrees.dayEndHour(context)).toLong())
                .withSecond(5).withNano(0)
            runCatching { alarms.setWindow(AlarmManager.RTC, end.atZone(zone).toInstant().toEpochMilli(), 5 * 60_000L, pending(context, REQ_DAY_END, ACTION_DAY_END)) }
        }

        private fun pending(context: Context, request: Int, action: String) = PendingIntent.getBroadcast(context, request,
            Intent(context, StreakFireAlarm::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** 21:30: the evening line if it is due, and the fire at night if it is on. [force] (debug) skips the once-a-day and late-open checks. */
        @JvmStatic fun evening(context: Context, force: Boolean) {
            val fire = fire(context)
            val now = java.time.LocalDateTime.now()
            val today = now.toLocalDate().toEpochDay()
            val opened = UnrotFireSettings.openedAt(context)
            val openedMinute = if (opened <= 0L) -1 else java.time.Instant.ofEpochMilli(opened).atZone(ZoneId.systemDefault()).toLocalDateTime()
                .let { if (it.toLocalDate().toEpochDay() == today) it.hour * 60 + it.minute else -1 }
            // A slip today puts the fire out at midnight whatever happens tonight: no line, no countdown.
            val burning = fire.todayState != StreakFire.TODAY_OUT
            if (burning && (force || StreakNight.eveningDue(UnrotFireSettings.evening(context), UnrotFireSettings.eveningSent(context) == today, openedMinute))) {
                if (postEvening(context, fire)) UnrotFireSettings.setEveningSent(context, today)
            }
            if (burning && (force || (UnrotFireSettings.night(context) && StreakNight.nightNow(now.hour * 60 + now.minute, UnrotTrees.dayEndHour(context))))) postNight(context, fire)
        }

        private fun dayEnd(context: Context) {
            cancel(context, ID_NIGHT)
            StreakFireWidget.update(context)
        }

        private fun cancel(context: Context, id: Int) {
            context.getSystemService(NotificationManager::class.java)?.cancel(id)
        }

        private fun openApp(context: Context, request: Int) = PendingIntent.getActivity(context, request,
            Intent(context, ShellActivity::class.java).putExtra("tab", 0)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        private fun picture(context: Context, fire: StreakFire.Read) = UnrotFireArt.fire(FireLook.of(fire), fire.tier() == StreakFire.CROWN,
            (64 * context.resources.displayMetrics.density).toInt().coerceIn(96, 256))

        /** "Unlure" / "23 days! Keep your fire burning tonight." */
        private fun postEvening(context: Context, fire: StreakFire.Read): Boolean {
            val notifications = context.getSystemService(NotificationManager::class.java) ?: return false
            if (!canNotify(context)) return false
            Compat.createChannel(context, CHANNEL, R.string.uf_channel, NotificationManager.IMPORTANCE_DEFAULT)
            val n = UnrotFireArt.shown(fire)
            val body = if (n <= 0) context.getString(R.string.uf_evening_unlit)
                else context.resources.getQuantityString(R.plurals.uf_evening_body, n, n)
            notifications.notify(ID_EVENING, Compat.builder(context, CHANNEL, NotificationManager.IMPORTANCE_DEFAULT)
                .setSmallIcon(R.drawable.ic_streak_fire).setColor(FireOrange.toArgb())
                .setLargeIcon(picture(context, fire))
                .setContentTitle(context.getString(R.string.app_name)).setContentText(body)
                .setContentIntent(openApp(context, REQ_EVENING)).setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER).build())
            return true
        }

        /** The fire at night: "23 days", "Day 24 counts at midnight", the countdown ticking until the day ends. */
        private fun postNight(context: Context, fire: StreakFire.Read) {
            val notifications = context.getSystemService(NotificationManager::class.java) ?: return
            if (!canNotify(context)) return
            Compat.createChannel(context, CHANNEL_NIGHT, R.string.uf_night_channel, NotificationManager.IMPORTANCE_LOW)
            val n = UnrotFireArt.shown(fire)
            val minute = UnrotTrees.minuteNow(context)
            val dayEndHour = UnrotTrees.dayEndHour(context)
            val left = StreakNight.minutesLeft(minute, dayEndHour)
            val now = System.currentTimeMillis()
            val end = java.time.LocalDateTime.now().plusMinutes(left.toLong()).withSecond(0).withNano(0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli().coerceAtLeast(now + 60_000L)
            val next = n + 1
            val ticking = Build.VERSION.SDK_INT >= 24
            val body = when {
                // Android 7+: the countdown ticks in the header, so the line says when.
                ticking && dayEndHour == 0 -> context.getString(R.string.uf_night_counts, next)
                ticking -> context.getString(R.string.uf_night_counts_at, next, "%02d:00".format(dayEndHour))
                else -> context.getString(R.string.uf_night_in, next, app.hisn.android.nativeshell.streakLeftWords(left, true))
            }
            val builder = Compat.builder(context, CHANNEL_NIGHT, NotificationManager.IMPORTANCE_LOW)
                .setSmallIcon(R.drawable.ic_streak_fire).setColor(FireOrange.toArgb())
                .setLargeIcon(picture(context, fire))
                .setContentTitle(context.resources.getQuantityString(R.plurals.uf_n_days, n, n))
                .setContentText(body)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(true).setWhen(end)
                .setContentIntent(openApp(context, REQ_DAY_END))
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
            if (ticking) builder.setUsesChronometer(true).setChronometerCountDown(true)
            if (Build.VERSION.SDK_INT >= 26) builder.setTimeoutAfter(end - now)
            notifications.notify(ID_NIGHT, builder.build())
        }

        /** Debug builds only: `--es fire evening|night` on ShellActivity shows the notification now. */
        @JvmStatic fun debug(context: Context, which: String?) {
            if (!BuildConfig.DEBUG || !unrotEdition) return
            runCatching {
                when (which) {
                    "evening" -> postEvening(context, fire(context))
                    "night" -> postNight(context, fire(context))
                    "dayend" -> dayEnd(context)
                }
            }.onFailure { android.util.Log.w(TAG, "Debug fire note failed", it) }
        }

    }
}
