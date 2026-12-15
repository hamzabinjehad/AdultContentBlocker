package app.hisn.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.hisn.core.SelfProtectionScreens.Guard;

/**
 * Direct builds only: the page that takes the screen after the accessibility guard
 * leaves a removal, disable, Safe Mode or new-app-install screen.
 *
 * The guard already pressed BACK and HOME, so the dangerous screen is gone before
 * this page appears. This page explains what happened, holds the two ways forward
 * for a few seconds and then offers Hisn or the home screen. It never opens
 * Settings, hides nothing, and the system Home button always works. Nothing on
 * screen is read or stored; the reason is one of four fixed categories.
 */
public final class ShieldActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(app.hisn.android.nativeshell.IslamicCommonKt.arabicDigitsContext(base));
    }

    public static final String EXTRA_GUARD = "guard";
    /** Long enough for the impulse to pass, short enough not to trap a person who needs the phone. */
    static final long HOLD_MILLIS = 8000;
    /** An untouched page must never hold the screen indefinitely. */
    static final long LEAVE_MILLIS = 60000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Guard guard = Guard.DISABLE;
    private long startedAt;
    private TextView countdown;
    private Button open;
    private Button home;
    private HoldRing ring;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        guard = parse(getIntent());
        startedAt = SystemClock.elapsedRealtime();
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        build();
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::leave);
        }
        tick();
    }

    private static Guard parse(Intent intent) {
        String name = intent == null ? null : intent.getStringExtra(EXTRA_GUARD);
        if (name == null) return Guard.DISABLE;
        try { return Guard.valueOf(name); }
        catch (IllegalArgumentException unknown) { return Guard.DISABLE; }
    }

    private void build() {
        int side = Ui.sidePadding(this);
        int top = Ui.dp(this, 24);
        int bottom = Ui.dp(this, 20);
        int accent = Ui.color(this, R.color.accent);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(Ui.color(this, R.color.background));
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setPadding(side, top, side, bottom);
        scroll.addView(column, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.MATCH_PARENT));

        column.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        // The brand mark inside a ring that fills while the page holds: the hold is the picture.
        android.widget.FrameLayout badge = new android.widget.FrameLayout(this);
        ring = new HoldRing(this, accent, Ui.color(this, R.color.surface_alt));
        badge.addView(ring, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        android.widget.ImageView mark = new android.widget.ImageView(this);
        mark.setImageResource(R.drawable.ic_brand_mark);
        mark.setImageTintList(ColorStateList.valueOf(accent));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        badge.addView(mark, new android.widget.FrameLayout.LayoutParams(
                Ui.dp(this, 64), Ui.dp(this, 64), Gravity.CENTER));
        column.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 164), Ui.dp(this, 164)));

        TextView title = Ui.display(this, getString(R.string.shield_title), 34);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 30), 0, 0);
        column.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView body = Ui.text(this, getString(bodyFor(guard)), 16, R.color.text_secondary);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(Ui.dp(this, 3), 1.15f);
        body.setPadding(Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8), 0);
        column.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        countdown = Ui.text(this, getString(R.string.shield_wait, (int) (HOLD_MILLIS / 1000)),
                15, R.color.text_primary);
        countdown.setTypeface(Ui.medium());
        countdown.setGravity(Gravity.CENTER);
        countdown.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setCornerRadius(Ui.dp(this, 999));
        pill.setColor(Ui.color(this, R.color.surface_alt));
        countdown.setBackground(pill);
        countdown.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), Ui.dp(this, 10));
        LinearLayout.LayoutParams countdownParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        countdownParams.topMargin = Ui.dp(this, 24);
        column.addView(countdown, countdownParams);

        column.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1.15f));

        open = Ui.button(this, R.string.shield_open, Ui.ButtonKind.PRIMARY);
        Ui.setEnabledWithAlpha(open, false);
        open.setOnClickListener(view -> openHisn());
        column.addView(open, Ui.buttonParams(this));

        home = Ui.button(this, R.string.shield_home, Ui.ButtonKind.GHOST);
        Ui.setEnabledWithAlpha(home, false);
        home.setOnClickListener(view -> goHome());
        column.addView(home, Ui.buttonParams(this));

        if (MacLockStore.paired(this)) {
            Button mac = Ui.button(this, R.string.mac_lock_unlock, Ui.ButtonKind.GHOST);
            mac.setOnClickListener(view -> startActivity(new android.content.Intent(this, MacUnlockActivity.class)));
            column.addView(mac, Ui.buttonParams(this));
        }

        TextView note = Ui.caption(this, getString(R.string.shield_note));
        note.setGravity(Gravity.CENTER);
        note.setPadding(Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8), 0);
        column.addView(note, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            int barsTop = 0, barsBottom = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                barsTop = bars.top;
                barsBottom = bars.bottom;
            }
            column.setPadding(side, top + barsTop, side, bottom + barsBottom);
            return insets;
        });
        setContentView(scroll);
        Ui.applySystemBarIcons(getWindow(), this);
    }

    /** A thin track with an arc that fills clockwise over the hold, and a soft glow behind it. */
    static final class HoldRing extends View {
        private final android.graphics.Paint track = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint arc = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint glow = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private final int accent;
        private float fraction;

        HoldRing(android.content.Context context, int accent, int trackColor) {
            super(context);
            this.accent = accent;
            float stroke = Ui.dp(context, 4);
            track.setStyle(android.graphics.Paint.Style.STROKE);
            track.setStrokeWidth(stroke);
            track.setColor(trackColor);
            arc.setStyle(android.graphics.Paint.Style.STROKE);
            arc.setStrokeWidth(stroke);
            arc.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            arc.setColor(accent);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setFraction(float value) {
            float next = Math.max(0f, Math.min(1f, value));
            if (next == fraction) return;
            fraction = next;
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            float r = Math.min(w, h) / 2f;
            glow.setShader(new android.graphics.RadialGradient(w / 2f, h / 2f, r,
                    new int[] {Ui.withAlpha(accent, 0.20f), Ui.withAlpha(accent, 0.06f), Ui.withAlpha(accent, 0f)},
                    new float[] {0f, 0.62f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float inset = track.getStrokeWidth() / 2f + Ui.dp(getContext(), 14);
            canvas.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, glow);
            box.set(inset, inset, w - inset, h - inset);
            canvas.drawOval(box, track);
            if (fraction > 0f) {
                // Clockwise from the top; mirrored for right-to-left so it fills the way the text reads.
                boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
                canvas.drawArc(box, -90f, (rtl ? -360f : 360f) * fraction, false, arc);
            }
        }
    }

    private static int bodyFor(Guard guard) {
        switch (guard) {
            case UNINSTALL: return R.string.shield_body_uninstall;
            case DISABLE: return R.string.shield_body_disable;
            case SAFE_MODE: return R.string.shield_body_safe_mode;
            case VPN: return R.string.shield_body_vpn;
            case INSTALL: return R.string.shield_body_install;
            default: return R.string.shield_body_disable;
        }
    }

    private void tick() {
        if (isFinishing() || isDestroyed()) return;
        long elapsed = SystemClock.elapsedRealtime() - startedAt;
        // Only an abandoned page still in front leaves by itself; one the person
        // already covered with Home stays where it is.
        if (elapsed >= LEAVE_MILLIS && hasWindowFocus()) {
            goHome();
            return;
        }
        long left = Math.max(0, HOLD_MILLIS - elapsed);
        if (left > 0) {
            Ui.setTextIfChanged(countdown, getString(R.string.shield_wait, (left + 999) / 1000));
        } else if (!open.isEnabled()) {
            Ui.setTextIfChanged(countdown, getString(R.string.shield_ready));
            Ui.setEnabledWithAlpha(open, true);
            Ui.setEnabledWithAlpha(home, true);
        }
        ring.setFraction(Math.min(1f, elapsed / (float) HOLD_MILLIS));
        handler.postDelayed(this::tick, 200);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        guard = parse(intent);
        startedAt = SystemClock.elapsedRealtime();
        recreate();
    }

    @Override protected void onResume() {
        super.onResume();
        Ui.applySystemBarIcons(getWindow(), this);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Ui.applySystemBarIcons(getWindow(), this);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Back is a way out only after the hold; either way it goes home, never back to Settings. */
    private void leave() {
        if (SystemClock.elapsedRealtime() - startedAt < HOLD_MILLIS) return;
        goHome();
    }

    @SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        leave();
    }

    private void openHisn() {
        startActivity(new Intent(this, ShellActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private void goHome() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
}
