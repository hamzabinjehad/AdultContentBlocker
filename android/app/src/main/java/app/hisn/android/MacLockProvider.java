package app.hisn.android;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import app.hisn.core.ManagedRestrictions;

/**
 * The USB door Unlure for Mac uses to lock this phone. Only the adb shell may call it:
 *
 * <pre>
 * adb shell content call --uri content://PACKAGE.maclock --method status
 * adb shell content call --uri content://PACKAGE.maclock --method lock \
 *     --extra secret:s:HEX --extra name:s:NAME --extra wait:i:HOURS
 * adb shell content call --uri content://PACKAGE.maclock --method strict
 * </pre>
 *
 * <p>Every other app is refused by uid, and {@code strict} turns USB debugging off, so after
 * the last step nothing can reach this door again until the Mac's answer unlocks the phone.
 * Nothing here can loosen protection.</p>
 */
public final class MacLockProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        int uid = Binder.getCallingUid();
        Bundle out = new Bundle();
        if (uid != Process.SHELL_UID && uid != 0) {
            out.putString("result", "refused");
            return out;
        }
        long token = Binder.clearCallingIdentity();
        try {
            String result;
            switch (method == null ? "" : method) {
                case "status": result = "ok"; break;
                case "lock": result = lock(extras); break;
                case "strict": result = strict(); break;
                default: result = "unknown-method";
            }
            out.putString("result", result);
            out.putString("json", status().toString());
        } catch (RuntimeException | JSONException failed) {
            out.putString("result", "error: " + failed.getClass().getSimpleName());
        } finally {
            Binder.restoreCallingIdentity(token);
        }
        return out;
    }

    private String lock(Bundle extras) {
        if (extras == null) return "bad-secret";
        String error = MacLockStore.pair(getContext(), extras.getString("secret"), extras.getString("name"),
                extras.getInt("wait", 24));
        if (error != null) return error;
        GuardPause.set(getContext(), false);
        PolicyStore store = PolicyStore.get(getContext());
        if (!store.uninstallLock()) store.updateUninstallLock(true);
        if (!store.managedLockdown()) store.updateManagedLockdown(true);
        UninstallProtectionController.Result result = UninstallProtectionController.sync(getContext());
        requireNetworkTime();
        return result.ok ? "locked" : "locked-partly: " + result.reason;
    }

    /**
     * The lost-Mac recovery wait is counted by the phone's clock. The date and time settings are
     * already locked; this also keeps the clock set by the network, so it cannot be moved.
     */
    private void requireNetworkTime() {
        try {
            android.app.admin.DevicePolicyManager dpm = getContext().getSystemService(
                    android.app.admin.DevicePolicyManager.class);
            android.content.ComponentName admin = new android.content.ComponentName(
                    getContext(), CommitmentAdminReceiver.class);
            if (dpm == null || !dpm.isDeviceOwnerApp(getContext().getPackageName())) return;
            if (android.os.Build.VERSION.SDK_INT >= 30) dpm.setAutoTimeEnabled(admin, true);
            else dpm.setAutoTimeRequired(admin, true);
        } catch (RuntimeException ignored) {
            // Best effort: the locked date setting still holds.
        }
    }

    private String strict() {
        if (!MacLockStore.paired(getContext())) return "not-locked";
        PolicyStore store = PolicyStore.get(getContext());
        if (!store.managedStrict()) store.updateManagedStrict(true);
        UninstallProtectionController.Result result = UninstallProtectionController.sync(getContext());
        return result.ok ? "strict" : "strict-partly: " + result.reason;
    }

    private JSONObject status() throws JSONException {
        UninstallProtectionController.Status status = UninstallProtectionController.read(getContext());
        JSONArray held = new JSONArray();
        for (ManagedRestrictions.Restriction restriction : status.restrictions) held.put(restriction.key);
        return new JSONObject()
                .put("package", getContext().getPackageName())
                .put("version", BuildConfig.VERSION_NAME)
                .put("macLocked", MacLockStore.paired(getContext()))
                .put("fingerprint", MacLockStore.fingerprint(getContext()))
                .put("deviceOwner", status.deviceOwner)
                .put("uninstallBlocked", status.uninstallBlocked)
                .put("strict", status.managedStrict)
                .put("alwaysOnVpn", status.alwaysOnActive)
                .put("protectionPaused", GuardPause.paused(getContext()))
                .put("restrictions", held);
    }

    @Override public Cursor query(Uri uri, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
