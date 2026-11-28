package app.hisn.android

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import app.hisn.android.nativeshell.HisnArt
import app.hisn.android.nativeshell.HisnHabitWidget
import app.hisn.android.nativeshell.HisnPrayers
import app.hisn.android.nativeshell.HisnReminderWords
import app.hisn.android.nativeshell.HisnSayings
import app.hisn.android.nativeshell.ISLAMIC_STATIONS
import app.hisn.android.nativeshell.todaysReadingRef
import app.hisn.core.PrayerTimes
import app.hisn.core.ReminderPlan
import app.hisn.core.Sayings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The Islamic edition's reminders: a word in the morning, the short reading, the reckoning before
 * sleep, prayer times for those who ask, and the stations of the road. What is sent on a day is
 * decided by [ReminderPlan]; this class reads the day from the phone, arms one alarm for the next
 * reminder, and posts it.
 *
 * Why this shape. A reminder keeps a person only while it is wanted: people switch off an app's
 * notifications when they are frequent or beside the point, and then nothing reaches them at all.
 * So each one is tied to something the person does here every day, is skipped when that thing is
 * already done, carries words worth reading on their own (a scholar's saying with its page, the
 * person's own counts), and the whole set thins out when the app is left unopened.
 *
 * Nothing here names what was blocked. A notification can be read on a lock screen by anyone.
 */
class HisnReminders : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!Edition.islamic || intent == null) return
        when (intent.action) {
            ACTION_PRAYED -> {
                val index = intent.getIntExtra(EXTRA_INDEX, -1)
                if (index in 0..4 && HisnPrayers.prayed(context) and (1 shl index) == 0) HisnPrayers.togglePrayed(context, index)
                context.getSystemService(NotificationManager::class.java)?.cancel(ID_PRAYER + index)
                runCatching { DayWidget.update(context) }
            }
            ACTION_KEEP -> {
                val index = intent.getIntExtra(EXTRA_INDEX, -1)
                HisnSayings.loadSaved(context)
                if (index >= 0 && index !in HisnSayings.saved.value) HisnSayings.toggleSaved(context, index)
                context.getSystemService(NotificationManager::class.java)?.cancel(ID_MORNING)
            }
            else -> {
                // The alarm, or the clock or time zone changed under it.
                val pending = goAsync()
                Thread {
                    try {
                        if (intent.action == ACTION_FIRE) fire(context)
                    } catch (failed: RuntimeException) {
                        android.util.Log.w(TAG, "Reminder could not be posted", failed)
                    } finally {
                        schedule(context)
                        pending.finish()
                    }
                }.start()
            }
        }
    }

    companion object {
        private const val TAG = "HisnReminders"
        private const val PREFS = "hisn_reminders"
        private const val NATIVE = "hisn-native"
        private const val ACTION_FIRE = "app.hisn.android.REMINDER_FIRE"
        private const val ACTION_PRAYED = "app.hisn.android.REMINDER_PRAYED"
        private const val ACTION_KEEP = "app.hisn.android.REMINDER_KEEP"
        private const val EXTRA_INDEX = "index"
        /** The route a tap opens; read by ShellActivity. */
        const val EXTRA_OPEN = "open"
        private const val CHANNEL_DAY = "hisn_day"
        private const val CHANNEL_PRAYER = "hisn_prayer"
        private const val ID_MORNING = 0x4801
        private const val ID_WIRD = 0x4802
        private const val ID_FAST = 0x4803
        private const val ID_EVENING = 0x4804
        private const val ID_PRAYER = 0x4810

        private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        private fun native(context: Context) = context.applicationContext.getSharedPreferences(NATIVE, Context.MODE_PRIVATE)

        private fun goals(context: Context): List<String> =
            native(context).getString("onboard.goals", "").orEmpty().split(',').filter { it.isNotEmpty() }

        /**
         * The person's choices. Two start from their own onboarding answers: prayer times for
         * someone who chose "pray on time", the fast for someone who chose Mondays and Thursdays.
         */
        fun settings(context: Context): ReminderPlan.Settings = ReminderPlan.Settings().also { s ->
            runCatching {
                val p = prefs(context)
                val chosen = goals(context)
                s.on = p.getBoolean("on", true)
                s.morning = p.getBoolean("morning", true)
                s.morningAfterFajr = p.getBoolean("morning_fajr", false)
                s.morningMinute = p.getInt("morning_minute", 7 * 60)
                s.prayers = p.getBoolean("prayers", "pray" in chosen)
                s.prayerLead = p.getInt("prayer_lead", 10)
                s.wird = p.getBoolean("wird", true)
                s.evening = p.getBoolean("evening", true)
                s.fast = p.getBoolean("fast", "fast" in chosen)
            }
        }

        fun set(context: Context, key: String, value: Boolean) {
            prefs(context).edit().putBoolean(key, value).apply()
            schedule(context)
        }

        fun set(context: Context, key: String, value: Int) {
            prefs(context).edit().putInt(key, value).apply()
            schedule(context)
        }

        fun canNotify(context: Context): Boolean = Permissions.notifications(context)

        /** The app came to the front: absence is counted from here. */
        fun opened(context: Context) {
            if (!Edition.islamic) return
            runCatching {
                val now = LocalDateTime.now()
                val today = now.toLocalDate().toEpochDay()
                val p = prefs(context)
                val edit = p.edit().putLong("last_open", today)
                // The day's first opening from 04:00 on: a look at the phone after midnight is still last night.
                val minute = now.hour * 60 + now.minute
                if (minute >= 4 * 60 && p.getLong("open_day", -1) != today) edit.putLong("open_day", today).putInt("open_minute", minute)
                edit.apply()
            }
            schedule(context)
        }

        /** The day as the plan needs it. [offset] 0 is today, 1 tomorrow. */
        private fun day(context: Context, date: LocalDate, offset: Int): ReminderPlan.Day = ReminderPlan.Day().also { d ->
            val p = prefs(context)
            val epoch = date.toEpochDay()
            d.prayers = HisnPrayers.today(context, date).five()
            d.dayOfWeek = date.dayOfWeek.value
            d.nights = (PersonalStore.dayNumber(PersonalStore(context).profile()) - 1 + offset).coerceAtLeast(0)
            d.stations = ISLAMIC_STATIONS.map { it.nights }.toIntArray()
            // A phone that never recorded an opening (an update) counts from today.
            val last = p.getLong("last_open", -1).let { if (it < 0) LocalDate.now().toEpochDay() else it }
            d.daysSinceOpen = (epoch - last).coerceAtLeast(0).toInt()
            d.openedMinute = if (p.getLong("open_day", -1) == epoch) p.getInt("open_minute", -1) else -1
            d.readDone = native(context).getBoolean("today.$epoch.hisn:read", false)
            // The reminder after ʿIshāʾ comes only while the day is still open (not sealed).
            d.reflectDone = native(context).getBoolean("sealed.$epoch", false)
            d.prayedMask = HisnPrayers.prayed(context, date)
        }

        private fun sent(context: Context, epoch: Long): Set<String> {
            val p = prefs(context)
            return if (p.getLong("sent_day", -1) == epoch) p.getString("sent", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet() else emptySet()
        }

        /** How long after its minute a reminder is still worth sending; a phone that was off skips it. */
        private fun grace(item: ReminderPlan.Item, lead: Int): Int = when (item.kind) {
            ReminderPlan.Kind.PRAYER -> lead + 20
            ReminderPlan.Kind.EVENING -> 45
            else -> 120
        }

        private fun fire(context: Context) {
            val s = settings(context)
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val minute = now.hour * 60 + now.minute
            val already = sent(context, today.toEpochDay()).toMutableSet()
            for (item in ReminderPlan.forDay(s, day(context, today, 0))) {
                if (item.minute > minute || item.key() in already) continue
                already.add(item.key())
                if (minute - item.minute <= grace(item, s.prayerLead)) post(context, item, today, minute)
            }
            prefs(context).edit().putLong("sent_day", today.toEpochDay()).putString("sent", already.joinToString(",")).apply()
        }

        /** Arms one alarm for the next reminder; with nothing due, a quiet wake early tomorrow re-plans. */
        fun schedule(context: Context) {
            if (!Edition.islamic) return
            runCatching {
                val alarms = context.getSystemService(AlarmManager::class.java) ?: return
                val fire = PendingIntent.getBroadcast(context, 0,
                    Intent(context, HisnReminders::class.java).setAction(ACTION_FIRE),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val s = settings(context)
                if (!s.on) { alarms.cancel(fire); return }
                val now = LocalDateTime.now()
                val today = now.toLocalDate()
                val minute = now.hour * 60 + now.minute
                val done = sent(context, today.toEpochDay())
                val next = ReminderPlan.forDay(s, day(context, today, 0)).firstOrNull { it.minute > minute && it.key() !in done }
                val at = if (next != null) today.atStartOfDay().plusMinutes(next.minute.toLong())
                    else {
                        val tomorrow = today.plusDays(1)
                        val first = ReminderPlan.forDay(s, day(context, tomorrow, 1)).firstOrNull()
                        tomorrow.atStartOfDay().plusMinutes((first?.minute ?: 3 * 60).toLong())
                    }
                val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                // On time where Android allows it without asking the person for the exact-alarm
                // permission (before Android 12, or when it is already held). Otherwise within five
                // minutes: a plain inexact alarm may slip an hour, which a prayer time cannot.
                if (android.os.Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, fire)
                } else {
                    alarms.setWindow(AlarmManager.RTC_WAKEUP, millis, 5 * 60_000L, fire)
                }
            }.onFailure { android.util.Log.w(TAG, "Reminder could not be armed", it) }
        }

        // ------------------------------------------------------------------ the words

        @Volatile private var library: Sayings? = null

        private fun sayings(context: Context): Sayings? = library ?: runCatching {
            context.applicationContext.assets.open("sayings/sayings.tsv").use { Sayings.parse(String(it.readBytes(), Charsets.UTF_8)) }
        }.getOrNull()?.also { library = it }

        /** A short saying for the night, every other evening; the line on reckoning the rest. */
        private fun nightSaying(context: Context, epoch: Long): Sayings.Saying? {
            if (epoch % 2L != 0L) return null
            val pool = sayings(context)?.moment(Sayings.Moment.ALONE)?.filter { it.text.length <= 200 && !it.text.contains('\n') }.orEmpty()
            return if (pool.isEmpty()) null else pool[Math.floorMod(epoch / 2, pool.size.toLong()).toInt()]
        }

        private fun note(context: Context, item: ReminderPlan.Item, date: LocalDate, minute: Int): HisnReminderWords.Note {
            val ar = HisnReminderWords.arabic(context)
            val epoch = date.toEpochDay()
            return when (item.kind) {
                ReminderPlan.Kind.MORNING -> {
                    val nights = (PersonalStore.dayNumber(PersonalStore(context).profile()) - 1).coerceAtLeast(0)
                    // A short saying, whole, so it can be read without opening anything.
                    HisnReminderWords.morning(item.morning, ar, epoch, nights, sayings(context)?.note(epoch))
                }
                ReminderPlan.Kind.WIRD -> HisnReminderWords.wird(ar, todaysReadingRef(epoch))
                ReminderPlan.Kind.FAST -> HisnReminderWords.fast(ar, monday = date.dayOfWeek.value == 7)
                ReminderPlan.Kind.EVENING ->
                    HisnHabitWidget.sealNote(ar, native(context).getBoolean("today.$epoch.hisn:reflect", false))
                ReminderPlan.Kind.PRAYER -> {
                    val at = HisnPrayers.today(context, date).five()[item.prayer]
                    val place = HisnPrayers.place(context)
                    HisnReminderWords.prayer(ar, item.prayer, PrayerTimes.hhmm(at), if (ar) place.ar else place.en, entered = minute >= at)
                }
            }
        }

        private fun id(item: ReminderPlan.Item): Int = when (item.kind) {
            ReminderPlan.Kind.MORNING -> ID_MORNING
            ReminderPlan.Kind.WIRD -> ID_WIRD
            ReminderPlan.Kind.FAST -> ID_FAST
            ReminderPlan.Kind.EVENING -> ID_EVENING
            ReminderPlan.Kind.PRAYER -> ID_PRAYER + item.prayer
        }

        private fun art(context: Context, name: String): Bitmap? = runCatching {
            val res = HisnArt.icon(context, name)
            if (res == 0) null else BitmapFactory.decodeResource(context.resources, res)?.let { Bitmap.createScaledBitmap(it, 192, 192, true) }
        }.getOrNull()

        private fun open(context: Context, code: Int, route: String): PendingIntent {
            val intent = Intent(context, ShellActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (route.startsWith("tab:")) intent.putExtra("page", route.removePrefix("tab:").toIntOrNull() ?: 0)
            else if (route.isNotEmpty()) intent.putExtra(EXTRA_OPEN, route)
            // Extras alone do not tell two PendingIntents apart; the request code does.
            return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        private fun act(context: Context, code: Int, action: String, index: Int): PendingIntent =
            PendingIntent.getBroadcast(context, code, Intent(context, HisnReminders::class.java).setAction(action).putExtra(EXTRA_INDEX, index),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        private fun channel(context: Context, manager: NotificationManager, id: String, name: String) {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT))
            }
        }

        private fun post(context: Context, item: ReminderPlan.Item, date: LocalDate, minute: Int): Boolean {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return false
            if (!Permissions.notifications(context)) return false
            val ar = HisnReminderWords.arabic(context)
            val words = note(context, item, date, minute)
            val prayer = item.kind == ReminderPlan.Kind.PRAYER
            val channel = if (prayer) CHANNEL_PRAYER else CHANNEL_DAY
            channel(context, manager, CHANNEL_DAY, if (ar) "تذكير اليوم" else "Daily reminders")
            channel(context, manager, CHANNEL_PRAYER, if (ar) "مواقيت الصلاة" else "Prayer times")
            val code = id(item)
            val b = Compat.builder(context, channel, NotificationManager.IMPORTANCE_DEFAULT)
                .setSmallIcon(R.drawable.ic_reminder_gate).setColor(context.getColor(R.color.accent))
                .setContentTitle(words.title)
                .setContentText(words.body.substringBefore('\n'))
                .setStyle(Notification.BigTextStyle().bigText(words.body))
                .setContentIntent(open(context, code, words.open)).setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
            if (words.sub.isNotEmpty()) b.setSubText(words.sub)
            art(context, words.art)?.let(b::setLargeIcon)
            fun action(label: String, intent: PendingIntent) = b.addAction(Notification.Action.Builder(null, label, intent).build())
            when (item.kind) {
                ReminderPlan.Kind.MORNING -> {
                    action(if (ar) "أذكار الصباح" else "Morning adhkār", open(context, code + 0x100, "hisn:adhkar"))
                    if (words.saying >= 0) action(if (ar) "احفظها" else "Keep it", act(context, code, ACTION_KEEP, words.saying))
                }
                ReminderPlan.Kind.WIRD -> action(if (ar) "اقرأ الآن" else "Read now", open(context, code + 0x100, "hisn:read"))
                ReminderPlan.Kind.EVENING -> action(if (ar) "ابدأ المحاسبة" else "Begin", open(context, code + 0x100, "hisn:reflect"))
                ReminderPlan.Kind.PRAYER -> {
                    action(if (ar) "صلّيتُ" else "I prayed", act(context, code, ACTION_PRAYED, item.prayer))
                    // It leaves by itself when the next prayer is near; an old prayer's reminder helps no one.
                    if (android.os.Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(3 * 60 * 60_000L)
                }
                ReminderPlan.Kind.FAST -> { }
            }
            manager.notify(code, b.build())
            return true
        }

        /** Posts one reminder now, as it will look, from the settings page. */
        fun preview(context: Context, kind: ReminderPlan.Kind): Boolean = runCatching {
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val minute = now.hour * 60 + now.minute
            val item = when (kind) {
                ReminderPlan.Kind.PRAYER -> {
                    val times = HisnPrayers.today(context, today)
                    val next = times.nextOfFive(minute)
                    ReminderPlan.forDay(ReminderPlan.Settings().also { it.prayers = true }, ReminderPlan.Day().also { it.prayers = times.five() })
                        .first { it.prayer == next }
                }
                else -> {
                    val d = day(context, today, 0).also { it.daysSinceOpen = 0; it.openedMinute = -1; it.readDone = false; it.reflectDone = false; it.nights = 2; it.dayOfWeek = 2 }
                    val s = ReminderPlan.Settings().also { it.fast = false }
                    ReminderPlan.forDay(s, d).first { it.kind == kind }
                }
            }
            post(context, item, today, if (kind == ReminderPlan.Kind.PRAYER) 0 else minute)
        }.getOrDefault(false)
    }
}
