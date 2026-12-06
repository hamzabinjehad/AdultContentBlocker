package app.hisn.android;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.ColorStateList;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import app.hisn.core.ProtectionLock;

/**
 * Direct builds only: after a reboot, Android starts accessibility services seconds (on a busy
 * boot, minutes) after unlock, which leaves Hisn's uninstall screens unguarded. While the owner
 * keeps Hisn installed or a protection lock is running, this covers the screen from
 * the first unlock for one minute while protection starts. Needs "Display over other apps".
 *
 * Settings and the package installer hide other apps' overlays, so the shield cannot cover
 * them; it covers the launcher (icons, long-press uninstall) while the guard comes up. It starts
 * at LOCKED_BOOT_COMPLETED from a device-protected copy of the switch, waits behind the lock
 * screen, and appears on unlock, because BOOT_COMPLETED reaches apps many seconds later.
 */
public final class BootShieldService extends Service {
    private static final long DURATION_MILLIS = 60_000;
    // The locked and ordinary boot broadcasts may arrive more than a minute apart.
    private static boolean shownThisBoot;
    private static final String CHANNEL = "boot_shield";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View shield;
    private TextView countdown;
    private ProgressBar progress;
    private long startedAt;

    private BroadcastReceiver unlockWait;

    /** Copies the effective keep-installed state to storage readable before the first unlock. */
    static void mirror(Context context, boolean armed) {
        if (!BuildConfig.SELF_PROTECTION) return;
        SharedPreferences prefs = bootPrefs(context);
        if (prefs.getBoolean("armed", false) == armed) return;
        prefs.edit().putBoolean("armed", armed).apply();
    }

    private static SharedPreferences bootPrefs(Context context) {
        return Compat.deviceProtected(context).getSharedPreferences("boot_shield", MODE_PRIVATE);
    }

    /** Called from the boot receivers; a no-op unless the shield can and should run. */
    static void startIfNeeded(Context context, boolean afterUnlock) {
        if (!BuildConfig.SELF_PROTECTION || shownThisBoot || !Permissions.overlay(context)) return;
        try {
            if (afterUnlock) {
                PolicyStore store = PolicyStore.get(context);
                mirror(context, ProtectionLock.bootShieldArmed(true,
                        store.uninstallLock(), store.remainingMillis()));
            }
            if (!bootPrefs(context).getBoolean("armed", false)) return;
            // Direct Boot can run before secure accessibility settings are readable.
            // Check the grant again after unlock, before covering the screen.
            Compat.startForegroundService(context, new Intent(context, BootShieldService.class));
        } catch (RuntimeException unavailable) { /* The accessibility guard still starts on its own. */ }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Compat.createChannel(this, CHANNEL, R.string.boot_shield_title,
                NotificationManager.IMPORTANCE_LOW);
        Notification notification = Compat.builder(this, CHANNEL,
                NotificationManager.IMPORTANCE_LOW)
                .setSmallIcon(R.drawable.ic_shield).setColor(getColor(R.color.accent))
                .setContentTitle(getString(R.string.boot_shield_title))
                .setContentText(getString(R.string.boot_shield_body))
                .setShowWhen(false).setCategory(Notification.CATEGORY_SERVICE).build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(3, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(3, notification);
        }
        if (shield != null || unlockWait != null) return START_NOT_STICKY;
        if (shownThisBoot) {
            stopSelf();
            return START_NOT_STICKY;
        }
        // Register before checking keyguard so an unlock cannot slip between the two.
        unlockWait = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent unlocked) {
                showAfterUnlock();
            }
        };
        registerReceiver(unlockWait, new IntentFilter(Intent.ACTION_USER_PRESENT));
        if (!getSystemService(KeyguardManager.class).isKeyguardLocked()) showAfterUnlock();
        return START_NOT_STICKY;
    }

    private void showAfterUnlock() {
        unregisterReceiver(unlockWait);
        unlockWait = null;
        if (!Permissions.accessibility(this) || !bootPrefs(this).getBoolean("armed", false)) {
            stopSelf();
            return;
        }
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Ui.color(this, R.color.background));
        int pad = Ui.dp(this, 32);
        int under = Ui.dp(this, 200);
        // The window extends past the screen bottom by "under"; padding keeps the text centred.
        layout.setPadding(pad, pad, pad, pad + under);

        ImageView mark = Ui.iconInTile(this, R.drawable.ic_brand_mark, R.color.accent, 68, 40);
        LinearLayout.LayoutParams markParams = (LinearLayout.LayoutParams) mark.getLayoutParams();
        markParams.gravity = Gravity.CENTER_HORIZONTAL;
        layout.addView(mark);

        TextView title = Ui.text(this, getString(R.string.boot_shield_title), 24, R.color.text_primary);
        title.setTypeface(Ui.medium());
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 20), 0, 0);
        layout.addView(title);
        TextView body = Ui.text(this, getString(R.string.boot_shield_body), 16, R.color.text_secondary);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, Ui.dp(this, 10), 0, 0);
        layout.addView(body);

        countdown = Ui.text(this, "", 48, R.color.accent);
        countdown.setTypeface(Ui.medium());
        countdown.setGravity(Gravity.CENTER);
        countdown.setPadding(0, Ui.dp(this, 18), 0, 0);
        countdown.setFontFeatureSettings("tnum");
        layout.addView(countdown);

        ProgressBar progress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgress(0);
        progress.setProgressTintList(ColorStateList.valueOf(Ui.color(this, R.color.accent)));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(
                Ui.color(this, R.color.surface_alt)));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 180), Ui.dp(this, 4));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.topMargin = Ui.dp(this, 16);
        layout.addView(progress, progressParams);
        this.progress = progress;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                Compat.overlayType(),
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.OPAQUE);
        // Reach under the navigation bar too, so no launcher strip stays tappable.
        params.height = getResources().getDisplayMetrics().heightPixels + under;
        params.gravity = Gravity.TOP;
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            getSystemService(WindowManager.class).addView(layout, params);
            shield = layout;
            shownThisBoot = true;
            startedAt = SystemClock.elapsedRealtime();
            tick.run();
        } catch (RuntimeException denied) {
            stopSelf();
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long elapsed = SystemClock.elapsedRealtime() - startedAt;
            if (elapsed >= DURATION_MILLIS) {
                stopSelf();
                return;
            }
            long left = DURATION_MILLIS - elapsed;
            countdown.setText(String.valueOf((left + 999) / 1000));
            if (progress != null) {
                progress.setProgress((int) Math.min(1000, elapsed * 1000 / DURATION_MILLIS));
            }
            handler.postDelayed(this, Math.min(250, left));
        }
    };

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        if (unlockWait != null) {
            try { unregisterReceiver(unlockWait); } catch (RuntimeException gone) { /* Already removed. */ }
            unlockWait = null;
        }
        if (shield != null) {
            try { getSystemService(WindowManager.class).removeView(shield); }
            catch (RuntimeException gone) { /* Already detached. */ }
            shield = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
