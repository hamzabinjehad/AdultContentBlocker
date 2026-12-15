package app.hisn.android

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import app.hisn.android.nativeshell.UnrotLines
import app.hisn.android.nativeshell.unrotEdition

/**
 * Unlure's line from a book on the home screen: one a day, and who wrote it. Tap opens that line.
 * Other people see a home screen, so only public lines show here (time, focus, habits,
 * self-mastery; never urges or a slip: [app.hisn.core.BookLines.publicLine]), and never one the
 * person marked "Not for me". Narrow (2x2) it takes a shorter line and the author alone.
 * Declared in the Unlure manifest only (src/general).
 */
class LinesWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) draw(context, manager, id)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        draw(context, manager, id)
    }

    companion object {
        const val EXTRA_LINE = "line"

        /** Redraws every placed widget: after a line is hidden, and whenever the day's widgets are. */
        @JvmStatic fun update(context: Context) {
            if (!unrotEdition) return
            runCatching {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(context, LinesWidget::class.java)) ?: return
                for (id in ids) draw(context, manager, id)
            }
        }

        private fun draw(context: Context, manager: AppWidgetManager, id: Int) {
            if (!unrotEdition) return
            val lib = UnrotLines.load(context) ?: return
            val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val narrow = width < 200
            val day = java.time.LocalDate.now().toEpochDay()
            val line = lib.forWidget(day, if (narrow) 70 else 150, UnrotLines.hidden(context)) ?: return
            val views = RemoteViews(context.packageName, R.layout.widget_lines)
            views.setTextViewText(R.id.widget_lines_label, context.getString(R.string.ln_today))
            views.setTextViewText(R.id.widget_lines_text, "\u201C" + line.text + "\u201D")
            views.setTextViewTextSize(R.id.widget_lines_text, TypedValue.COMPLEX_UNIT_SP, if (narrow) 15f else 17f)
            views.setTextViewText(R.id.widget_lines_by, if (narrow) line.book.author else UnrotLines.byline(context, line))
            val open = Intent(context, ShellActivity::class.java)
                .putExtra(HisnReminders.EXTRA_OPEN, "lines").putExtra(EXTRA_LINE, line.id)
                .setAction("app.hisn.android.LINE." + line.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(R.id.widget_lines_root, PendingIntent.getActivity(context, 13, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            manager.updateAppWidget(id, views)
        }
    }
}
