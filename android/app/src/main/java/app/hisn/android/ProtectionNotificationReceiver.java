package app.hisn.android;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.widget.Toast;

import app.hisn.core.ProtectionLock;

/** Notification controls for the VPN and the accessibility guard. */
public final class ProtectionNotificationReceiver extends BroadcastReceiver {
    private static final String STOP = "app.hisn.android.action.STOP_PROTECTION";
    private static final String CHANNEL = "app_protection";
    private static final int GUARD_STATUS_ID = 4;
    private static final int FLAGS = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;

    static Notification.Builder addControls(Context context, Notification.Builder builder) {
        PendingIntent stop = PendingIntent.getBroadcast(context, 0,
                new Intent(context, ProtectionNotificationReceiver.class).setAction(STOP), FLAGS);
        PendingIntent uninstall = PendingIntent.getActivity(context, 0,
                new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", context.getPackageName(), null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS);
        return builder
                .addAction(new Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_shield),
                        context.getString(R.string.protection_notification_stop), stop).build())
                .addAction(new Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_shield),
                        context.getString(R.string.protection_notification_uninstall), uninstall).build());
    }

    /** The VPN's foreground notification carries the controls whenever it is running. */
    static void syncGuardStatus(Context context) {
        try {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (!TextGuardService.ready || Permissions.dnsRunning()) {
                manager.cancel(GUARD_STATUS_ID);
                return;
            }
            Compat.createChannel(context, CHANNEL, R.string.protection_notification_title,
                    NotificationManager.IMPORTANCE_LOW);
            PendingIntent open = PendingIntent.getActivity(context, 0,
                    new Intent(context, ShellActivity.class), FLAGS);
            Notification.Builder builder = Compat.builder(context, CHANNEL, NotificationManager.IMPORTANCE_LOW)
                    .setSmallIcon(R.drawable.ic_shield).setColor(context.getColor(R.color.accent))
                    .setContentTitle(context.getString(R.string.protection_notification_title))
                    .setContentText(context.getString(R.string.protection_notification_guard))
                    .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
                    .setShowWhen(false).setCategory(Notification.CATEGORY_SERVICE);
            manager.notify(GUARD_STATUS_ID, addControls(context, builder).build());
        } catch (RuntimeException unavailable) {
            // Notification settings or a system failure must not stop protection.
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !STOP.equals(intent.getAction())) return;
        try {
            PolicyStore policy = PolicyStore.get(context);
            if (ProtectionLock.locked(policy.remainingMillis())
                    || (BuildConfig.SELF_PROTECTION && policy.uninstallLock())) {
                Toast.makeText(context, R.string.protection_notification_locked, Toast.LENGTH_LONG).show();
                return;
            }
            DnsVpnService.stopFiltering(context);
            TextGuardService.disableFromNotification();
            context.stopService(new Intent(context, BootShieldService.class));
            UninstallProtectionController.sync(context);
            LayerWatchdog.syncSchedule(context);
        } catch (RuntimeException unavailable) {
            Toast.makeText(context, R.string.policy_unavailable, Toast.LENGTH_LONG).show();
        }
    }
}
