package app.hisn.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts before first unlock where supported, with BOOT_COMPLETED as the fallback. */
public final class BootShieldReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)) {
            BootShieldService.startIfNeeded(context, false);
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            BootShieldService.startIfNeeded(context, true);
        }
    }
}
