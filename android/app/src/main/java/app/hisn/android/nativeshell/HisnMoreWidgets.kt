package app.hisn.android.nativeshell

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews
import app.hisn.android.R
import app.hisn.core.HabitDay
import app.hisn.core.PrayerTimes
import app.hisn.core.Sayings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Three more Hisn widgets, the same ones the iPhone app has: today's five prayers with the next one
 * marked, the library's saying for the day, and a ring that fills night by night toward the next gift.
 * Words follow Hisn's own language, like the day widget (HisnHabitWidget).
 */
object HisnMoreWidgets {
    const val PRAYERS = 1
    const val SAYING = 2
    const val ROAD = 3

    private const val GOLD = 0xFFD9A441.toInt()
    @Volatile private var library: Sayings? = null

    @JvmStatic
    fun views(context: Context, kind: Int, dayNumber: Int): RemoteViews? = runCatching {
        val ar = HisnReminderWords.arabic(context)
        when (kind) {
            PRAYERS -> prayers(context, ar)
            SAYING -> saying(context, ar)
            else -> road(context, ar, (dayNumber - 1).coerceAtLeast(0))
        }
    }.onFailure { android.util.Log.w("HisnMoreWidgets", "Widget not drawn", it) }.getOrNull()

    /** [tab]: the tab a tap lands on, as the iPhone widgets do (the saying opens the Library, the road Progress). */
    private fun open(context: Context, code: Int, tab: Int = IslamicTab.HOME): PendingIntent {
        val intent = Intent(context, app.hisn.android.ShellActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("page", tab)
        return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun direction(v: RemoteViews, root: Int, ar: Boolean) =
        v.setInt(root, "setLayoutDirection", if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)

    private fun prayers(context: Context, ar: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_hisn_prayers)
        direction(v, R.id.hisn_wp_root, ar)
        val now = LocalDateTime.now()
        val minute = now.hour * 60 + now.minute
        val times = HisnPrayers.today(context, now.toLocalDate())
        val five = times.five()
        val next = times.nextOfFive(minute)
        // After Isha the next prayer is tomorrow's Fajr: nothing in today's row is marked then.
        val marked = if (five[next] > minute) next else -1
        v.setTextViewText(R.id.hisn_wp_label, if (ar) "الصلاة القادمة" else "Next prayer")
        v.setTextViewText(R.id.hisn_wp_next, (if (ar) HisnPrayers.namesAr[next] else HisnPrayers.namesEn[next]) + "  " + PrayerTimes.hhmm(five[next]))
        val cells = listOf(R.id.hisn_wp_c0, R.id.hisn_wp_c1, R.id.hisn_wp_c2, R.id.hisn_wp_c3, R.id.hisn_wp_c4)
        val names = listOf(R.id.hisn_wp_n0, R.id.hisn_wp_n1, R.id.hisn_wp_n2, R.id.hisn_wp_n3, R.id.hisn_wp_n4)
        val clocks = listOf(R.id.hisn_wp_t0, R.id.hisn_wp_t1, R.id.hisn_wp_t2, R.id.hisn_wp_t3, R.id.hisn_wp_t4)
        val ink = context.getColor(R.color.text_primary)
        val dark = 0xFF14132C.toInt()
        for (i in 0..4) {
            val on = i == marked
            v.setInt(cells[i], "setBackgroundResource", if (on) R.drawable.bg_hisn_widget_cell_on else R.drawable.bg_hisn_widget_cell)
            v.setTextViewText(names[i], if (ar) HisnPrayers.namesAr[i] else HisnPrayers.namesEn[i])
            v.setTextViewText(clocks[i], PrayerTimes.hhmm(five[i]))
            v.setTextColor(names[i], if (on) dark else ink)
            v.setTextColor(clocks[i], if (on) dark else ink)
        }
        v.setOnClickPendingIntent(R.id.hisn_wp_root, open(context, 20))
        armRedraw(context, five, minute)
        return v
    }

    private fun saying(context: Context, ar: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_hisn_saying)
        val lib = library ?: context.applicationContext.assets.open("sayings/sayings.tsv").use {
            Sayings.parse(String(it.readBytes(), Charsets.UTF_8))
        }.also { library = it }
        val pick = lib.daily(LocalDate.now().toEpochDay(), 0)
        if (pick != null) {
            // One flowing paragraph: the books' own line breaks waste the little room a widget has.
            v.setTextViewText(R.id.hisn_ws_text, rtlLine(pick.text.replace(Regex("\\s+"), " ").trim()))
            v.setTextViewText(R.id.hisn_ws_source, HisnReminderWords.source(pick, ar))
        }
        v.setOnClickPendingIntent(R.id.hisn_ws_root, open(context, 21, IslamicTab.LIBRARY))
        return v
    }

    private fun road(context: Context, ar: Boolean, nights: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_hisn_road)
        val to = HabitDay.GIFT_NIGHTS.firstOrNull { it > nights }
        if (to == null) {
            v.setImageViewBitmap(R.id.hisn_wr_ring, ring(context, 1f))
            v.setTextViewText(R.id.hisn_wr_count, nights.toString())
            v.setTextViewText(R.id.hisn_wr_unit, if (ar) "ليلة" else "nights")
            v.setTextViewText(R.id.hisn_wr_line, if (ar) "كل الهدايا في خزانتك" else "Every gift is on your shelf")
        } else {
            val from = HabitDay.GIFT_NIGHTS.lastOrNull { it <= nights } ?: 0
            val left = to - nights
            v.setImageViewBitmap(R.id.hisn_wr_ring, ring(context, (nights - from).toFloat() / (to - from).coerceAtLeast(1)))
            v.setTextViewText(R.id.hisn_wr_count, left.toString())
            v.setTextViewText(R.id.hisn_wr_unit, if (!ar) (if (left == 1) "night" else "nights") else when {
                left == 1 -> "ليلة"; left == 2 -> "ليلتان"; left <= 10 -> "ليالٍ"; else -> "ليلة"
            })
            v.setTextViewText(R.id.hisn_wr_line, if (ar) "إلى هدية الليلة $to" else "to the gift of night $to")
        }
        v.setOnClickPendingIntent(R.id.hisn_wr_root, open(context, 22, IslamicTab.PROGRESS))
        return v
    }

    /** The ring as a picture: RemoteViews has no round progress on Android 6. */
    private fun ring(context: Context, part: Float): Bitmap {
        val size = (96 * context.resources.displayMetrics.density).toInt().coerceIn(120, 420)
        val stroke = size * 0.085f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val box = RectF(stroke, stroke, size - stroke, size - stroke)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        paint.color = (context.getColor(R.color.text_secondary) and 0x00FFFFFF) or 0x33000000
        canvas.drawArc(box, 0f, 360f, false, paint)
        paint.color = GOLD
        if (part > 0f) canvas.drawArc(box, -90f, 360f * part.coerceIn(0f, 1f), false, paint)
        return bitmap
    }

    /** Redraws the prayers widget just after the next prayer comes in, or at midnight. */
    private fun armRedraw(context: Context, five: IntArray, minute: Int) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val target = app.hisn.android.HisnWidgets.Prayers::class.java
            val ids = manager.getAppWidgetIds(ComponentName(context, target))
            if (ids == null || ids.isEmpty()) return
            val nextMinute = five.firstOrNull { it > minute } ?: (24 * 60)
            val at = LocalDate.now().atStartOfDay().plusMinutes(nextMinute.toLong()).plusSeconds(30)
            val update = Intent(context, target).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            val pi = PendingIntent.getBroadcast(context, 0x4858, update, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
        }
    }
}
