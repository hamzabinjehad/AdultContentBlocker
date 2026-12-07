package app.hisn.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;

/** Resumes DNS filtering after a reboot or an app update only if the owner left it on and Android still holds
 * Hisn's VPN approval. It never asks for approval or changes a system setting. */
public final class VpnBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        // An app update stops the VPN service like a reboot does; the same resume rules apply.
        if (intent == null || !(Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))) return;
        // Post the foreground start before the other boot work, while the broadcast
        // still gives this app permission to start it from the background.
        try { resumeDns(context); }
        catch (RuntimeException unavailable) {
            try { DnsVpnService.notifyStopped(context, R.string.dns_not_resumed_body); }
            catch (RuntimeException ignored) { /* The dashboard shows the gap. */ }
        }
        // Alarm and device-policy I/O must not delay the service's main-thread
        // startForeground call. Keep the broadcast alive until the work finishes.
        PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                restoreScheduledWork(context);
            } finally {
                pending.finish();
            }
        }, "hisn-boot-upkeep").start();
    }

    private void restoreScheduledWork(Context context) {
        try { HardHoursNudge.schedule(context); } catch (RuntimeException ignored) { }
        try { WeeklyReport.Companion.schedule(context); } catch (RuntimeException ignored) { }
        try { HisnReminders.Companion.schedule(context); } catch (RuntimeException ignored) { }
        try { LayerWatchdog.syncSchedule(context); } catch (RuntimeException ignored) { }
        try { PlusMoments.INSTANCE.rearm(context); } catch (RuntimeException ignored) { }
        try { StreakFireAlarm.schedule(context); } catch (RuntimeException ignored) { }
        try { UninstallProtectionController.sync(context); }
        catch (RuntimeException ignored) { /* The shell repairs on next open. */ }
    }

    private void resumeDns(Context context) {
        if (!DnsVpnService.resumeRequested(context)) return;
        // A non-null consent intent means approval is gone.
        if (VpnService.prepare(context) != null) {
            DnsVpnService.setResumeRequested(context, false);
            DnsVpnService.notifyStopped(context, R.string.dns_not_resumed_body);
            return;
        }
        Compat.startForegroundService(context, new Intent(context, DnsVpnService.class)
                .setAction(DnsVpnService.ACTION_RESUME));
    }
}
