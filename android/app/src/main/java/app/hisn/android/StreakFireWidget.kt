package app.hisn.android

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.hisn.android.nativeshell.UnrotFire
import app.hisn.android.nativeshell.UnrotFireArt
import app.hisn.android.nativeshell.unrotEdition

/**
 * Unlure's streak fire on the home screen (BUILD-v2 4): the fire, drawn with the same paths as the
 * app, and the number. Tap opens the app. Redrawn wherever [DayWidget] is (the day written, a save,
 * a slip), at the day's end (StreakFireAlarm) and hourly as a backstop.
 * Declared in the Unlure manifest only (src/general).
 */
class StreakFireWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = views(context) ?: return
        for (id in ids) manager.updateAppWidget(id, views)
    }

    companion object {
        /** Redraws every placed fire widget. */
        @JvmStatic fun update(context: Context) {
            if (!unrotEdition) return
            runCatching {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(context, StreakFireWidget::class.java))
                if (ids == null || ids.isEmpty()) return
                val views = views(context) ?: return
                for (id in ids) manager.updateAppWidget(id, views)
            }
        }

        private fun views(context: Context): RemoteViews? {
            if (!unrotEdition) return null
            val day = runCatching { PersonalStore.dayNumber(PersonalStore(context).profile()) }.getOrDefault(1)
            val fire = UnrotFire.read(context, day)
            val n = UnrotFireArt.shown(fire)
            val views = RemoteViews(context.packageName, R.layout.widget_fire)
            views.setImageViewBitmap(R.id.widget_fire_art, UnrotFireArt.widget(context, fire))
            views.setContentDescription(R.id.widget_fire_art, context.getString(R.string.uf_pill_desc, n))
            val open = Intent(context, ShellActivity::class.java).putExtra("tab", 0).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            views.setOnClickPendingIntent(R.id.widget_fire_root, PendingIntent.getActivity(context, 12, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            return views
        }
    }
}
