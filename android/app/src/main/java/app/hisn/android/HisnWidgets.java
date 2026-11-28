package app.hisn.android;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.widget.RemoteViews;

import app.hisn.android.nativeshell.HisnMoreWidgets;

/**
 * Hisn's other home-screen widgets: today's prayers, the saying of the day and the road to the next
 * gift. They are registered only in the hisn flavor's manifest, so Unrot never lists them. Each one
 * shows public things only (prayer times, a saying from the books, a count of nights).
 */
public final class HisnWidgets {
    private HisnWidgets() { }

    abstract static class Base extends AppWidgetProvider {
        abstract int kind();

        @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
            RemoteViews views = views(context, kind());
            if (views == null) return;
            for (int id : ids) manager.updateAppWidget(id, views);
        }
    }

    public static final class Prayers extends Base { @Override int kind() { return HisnMoreWidgets.PRAYERS; } }
    public static final class Saying extends Base { @Override int kind() { return HisnMoreWidgets.SAYING; } }
    public static final class Road extends Base { @Override int kind() { return HisnMoreWidgets.ROAD; } }

    private static RemoteViews views(Context context, int kind) {
        int day = PersonalStore.dayNumber(new PersonalStore(context).profile());
        return HisnMoreWidgets.views(context, kind, day);
    }

    /** Redraws every placed one; called with the day widget when the count or today's tasks change. */
    public static void updateAll(Context context) {
        if (!Edition.islamic) return;
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            if (manager == null) return;
            Class<?>[] all = {Prayers.class, Saying.class, Road.class};
            int[] kinds = {HisnMoreWidgets.PRAYERS, HisnMoreWidgets.SAYING, HisnMoreWidgets.ROAD};
            for (int i = 0; i < all.length; i++) {
                int[] ids = manager.getAppWidgetIds(new ComponentName(context, all[i]));
                if (ids == null || ids.length == 0) continue;
                RemoteViews views = views(context, kinds[i]);
                if (views == null) continue;
                for (int id : ids) manager.updateAppWidget(id, views);
            }
        } catch (RuntimeException unavailable) {
            // No widget host (some launchers, tests): nothing to redraw.
        }
    }
}
