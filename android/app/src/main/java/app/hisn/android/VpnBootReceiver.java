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
        // Device-owner flags survive a reboot, but the commitment clock may
        // have expired while the phone was off. Reconcile before the VPN path
        // returns early so an unmanaged install is a no-op and a managed one
        // never keeps a stale uninstall block without a running commitment.
        try { UninstallProtectionController.sync(context); }
        catch (RuntimeException ignored) { /* The shell repairs on next open. */ }
        // Fallback when the direct-boot start was missed; a running shield ignores it.
        BootShieldService.startIfNeeded(context);
        // Alarms do not survive a reboot or an update; the hard-hours nudge re-arms itself.
        try { HardHoursNudge.schedule(context); } catch (RuntimeException ignored) { }
        try { WeeklyReport.Companion.schedule(context); } catch (RuntimeException ignored) { }
        try { HisnReminders.Companion.schedule(context); } catch (RuntimeException ignored) { }
        // Re-arm the periodic loss check for the keep switch and any DNS session.
        try { LayerWatchdog.syncSchedule(context); }
        catch (RuntimeException ignored) { /* The next app open retries. */ }
        if (!DnsVpnService.resumeRequested(context)) return;
        try {
            // A non-null consent intent means approval is gone; it is never launched from here.
            if (VpnService.prepare(context) != null) {
                DnsVpnService.setResumeRequested(context, false);
                DnsVpnService.notifyStopped(context, R.string.dns_not_resumed_body);
                try { LayerWatchdog.syncSchedule(context); }
                catch (RuntimeException ignored) { /* The next app open retries. */ }
                return;
            }
            Compat.startForegroundService(context, new Intent(context, DnsVpnService.class));
        } catch (RuntimeException unavailable) {
            try { DnsVpnService.notifyStopped(context, R.string.dns_not_resumed_body); }
            catch (RuntimeException ignored) { /* Hisn shows OFF when opened. */ }
        }
    }
}
