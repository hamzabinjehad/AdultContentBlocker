package app.hisn.android;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.util.HashSet;
import java.util.Set;

/**
 * Focus "all but the basics": every launchable app closes except the ones a day still needs:
 * calls, messages, maps, camera, clock, contacts and the calculator. Launchers, Settings and the
 * dialer are never closed by the guard anyway (ChosenApps.excluded). Read when a session starts,
 * so an app installed during it stays open until the next one.
 */
public final class FocusApps {
    private FocusApps() {}

    public static Set<String> basics(Context context) {
        Set<String> out = new HashSet<>(ChosenApps.excluded(context));
        PackageManager pm = context.getPackageManager();
        Intent[] asks = {
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR),
                new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
                new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),
                new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS),
        };
        for (Intent ask : asks) {
            try {
                for (ResolveInfo info : pm.queryIntentActivities(ask, 0)) {
                    if (info.activityInfo != null) out.add(info.activityInfo.packageName);
                }
            } catch (RuntimeException unavailable) { /* a missing kind keeps nothing open */ }
        }
        try {
            String sms = android.provider.Telephony.Sms.getDefaultSmsPackage(context);
            if (sms != null) out.add(sms);
        } catch (RuntimeException unavailable) { }
        return out;
    }

    /** Every launchable app except the basics. */
    public static Set<String> allButBasics(Context context) {
        Set<String> keep = basics(context);
        Set<String> out = new HashSet<>();
        for (ChosenApps.Entry entry : ChosenApps.list(context)) {
            if (!keep.contains(entry.packageName)) out.add(entry.packageName);
        }
        return out;
    }
}
