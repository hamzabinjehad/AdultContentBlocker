package app.hisn.android.nativeshell

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import app.hisn.android.R
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Hisn's home-screen widget (screen 6): nights of light, the next prayer and its time, three bars
 * for today's tasks, what is left, and a red Help that opens the help flow. RemoteViews cannot run a
 * countdown on Android 6 (Chronometer counts down from Android 7), so it shows the prayer's clock
 * time and redraws itself once that prayer has come.
 *
 * Its words follow the app's own language the way the reminders do (HisnReminderWords.arabic),
 * since a widget is drawn from a context that may carry the phone's language instead.
 */
object HisnHabitWidget {
    @JvmStatic
    fun views(context: Context, dayNumber: Int): RemoteViews? = runCatching {
        val ar = HisnReminderWords.arabic(context)
        val v = RemoteViews(context.packageName, R.layout.widget_hisn_day)
        // The launcher lays widgets out in the phone's direction; Hisn's own language decides here.
        v.setInt(R.id.hisn_widget_root, "setLayoutDirection", if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
        val nights = (dayNumber - 1).coerceAtLeast(0)
        v.setTextViewText(R.id.hisn_widget_label, if (ar) "ليالٍ من النور" else "nights of light")
        v.setTextViewText(R.id.hisn_widget_nights, nights.toString())

        val now = LocalDateTime.now()
        val minute = now.hour * 60 + now.minute
        val times = HisnPrayers.today(context, now.toLocalDate())
        val next = times.nextOfFive(minute)
        v.setTextViewText(R.id.hisn_widget_prayer, if (ar) HisnPrayers.namesAr[next] else HisnPrayers.namesEn[next])
        v.setTextViewText(R.id.hisn_widget_time, app.hisn.core.PrayerTimes.hhmm(times.five()[next]))

        val day = HisnHabit.today()
        val done = HisnHabit.tasks(context, day)
        listOf(R.id.hisn_widget_bar1, R.id.hisn_widget_bar2, R.id.hisn_widget_bar3).forEachIndexed { i, id ->
            v.setImageViewResource(id, if (done[i]) R.drawable.hisn_widget_bar_on else R.drawable.hisn_widget_bar_off)
        }
        v.setTextViewText(R.id.hisn_widget_left, leftLine(ar, done, HisnHabit.sealed(context, day)))
        v.setTextViewText(R.id.hisn_widget_help, if (ar) "ساعدني" else "Help")
        v.setContentDescription(R.id.hisn_widget_help, if (ar) "ساعدني الآن" else "Help now")

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val home = Intent(context, app.hisn.android.ShellActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        v.setOnClickPendingIntent(R.id.hisn_widget_root, PendingIntent.getActivity(context, 10, home, flags))
        val help = Intent(context, app.hisn.android.ShellActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(app.hisn.android.HisnReminders.EXTRA_OPEN, "hisn:help")
        v.setOnClickPendingIntent(R.id.hisn_widget_help, PendingIntent.getActivity(context, 12, help, flags))
        v.setViewVisibility(R.id.hisn_widget_help, View.VISIBLE)
        armRedraw(context, times.five(), minute)
        v
    }.onFailure { android.util.Log.w("HisnHabitWidget", "Widget not drawn", it) }.getOrNull()

    /** "Reckoning left", or a done line once the day is sealed. */
    internal fun leftLine(ar: Boolean, done: BooleanArray, sealed: Boolean): String {
        val names = if (ar) listOf("الأذكار", "الوِرد", "المحاسبة") else listOf("Adhkār", "Wird", "Reckoning")
        val left = (0..2).filter { !done[it] }
        return when {
            sealed || left.isEmpty() -> if (ar) "خُتم يومك، الحمد لله" else "Day sealed, alḥamdulillāh"
            left.size == 3 -> if (ar) "ثلاث مهام اليوم" else "Three tasks today"
            left.size == 1 -> when (left[0]) {
                0 -> if (ar) "بقيت الأذكار" else "Adhkār left"
                1 -> if (ar) "بقي الوِرد" else "Wird left"
                else -> if (ar) "بقيت المحاسبة" else "Reckoning left"
            }
            else -> if (ar) "بقي: ${names[left[0]]} و${names[left[1]]}" else "Left: ${names[left[0]]} and ${names[left[1]]}"
        }
    }

    /** Redraws the widget just after the next prayer comes in, or at midnight, whichever is first. */
    private fun armRedraw(context: Context, five: IntArray, minute: Int) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, app.hisn.android.DayWidget::class.java))
            if (ids == null || ids.isEmpty()) return
            val nextMinute = five.firstOrNull { it > minute } ?: (24 * 60)
            val at = java.time.LocalDate.now().atStartOfDay().plusMinutes(nextMinute.toLong()).plusSeconds(30)
            val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val update = Intent(context, app.hisn.android.DayWidget::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            val pi = PendingIntent.getBroadcast(context, 0x4857, update, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            // Not a wake-up alarm: the widget only needs to be right when the screen is on.
            context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, millis, pi)
        }
    }

    /** The reminder after ʿIshāʾ, sent only while the day is still open. */
    internal fun sealNote(ar: Boolean, reflected: Boolean): HisnReminderWords.Note = HisnReminderWords.Note(
        if (ar) "بقي ختم يومك" else "Your day is still open to seal",
        if (ar) "دقيقة واحدة، ثم نم على نيّة." else "One minute, then sleep on an intention.",
        "lantern", if (reflected) "hisn:seal" else "hisn:reflect"
    )
}
