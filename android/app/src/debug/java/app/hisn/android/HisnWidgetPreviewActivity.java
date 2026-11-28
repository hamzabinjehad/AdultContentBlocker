package app.hisn.android;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;

import app.hisn.android.nativeshell.HisnMoreWidgets;

/**
 * Debug-only: draws Hisn's home-screen widgets on one page at their launcher sizes, so they can be
 * checked without placing them by hand. Extra "day" sets the day number shown. Absent from release.
 */
public final class HisnWidgetPreviewActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        float dp = getResources().getDisplayMetrics().density;
        int day = getIntent().getIntExtra("day", PersonalStore.dayNumber(new PersonalStore(this).profile()));
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding((int) (16 * dp), (int) (48 * dp), (int) (16 * dp), (int) (16 * dp));
        if (getIntent().getBooleanExtra("saying", false)) {
            // The saying share picture instead of the widgets.
            android.graphics.Bitmap picture = app.hisn.android.nativeshell.HisnShareDebug.sayingPicture(this);
            android.widget.ImageView view = new android.widget.ImageView(this);
            view.setImageBitmap(picture);
            view.setAdjustViewBounds(true);
            column.addView(view, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        } else {
            add(column, DayWidget.views(this), 180, 180, dp);
        add(column, HisnMoreWidgets.views(this, HisnMoreWidgets.ROAD, day), 180, 180, dp);
        add(column, HisnMoreWidgets.views(this, HisnMoreWidgets.PRAYERS, day), 360, 150, dp);
        add(column, HisnMoreWidgets.views(this, HisnMoreWidgets.SAYING, day), 360, 170, dp);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF2B3A55);
        scroll.addView(column);
        setContentView(scroll);
    }

    private void add(LinearLayout column, RemoteViews views, int width, int height, float dp) {
        if (views == null) return;
        FrameLayout slot = new FrameLayout(this);
        View drawn = views.apply(getApplicationContext(), slot);
        slot.addView(drawn, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams((int) (width * dp), (int) (height * dp));
        at.bottomMargin = (int) (14 * dp);
        column.addView(slot, at);
    }
}
