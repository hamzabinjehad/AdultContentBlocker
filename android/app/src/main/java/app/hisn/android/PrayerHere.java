package app.hisn.android;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/**
 * One approximate reading of where the phone is, for prayer times. It is taken only when the person
 * taps "Use my location" and has granted approximate location; the position is rounded and kept in
 * the app's settings. Nothing is sent anywhere and the place is not looked up online.
 */
public final class PrayerHere {
    public interface Result {
        /** Called on the main thread with the position, or null when none came within the time limit. */
        void done(Location location);
    }

    private static final long TIMEOUT_MS = 20_000L;
    private static final long FRESH_MS = 30L * 60_000L;

    private PrayerHere() {}

    public static boolean allowed(Context context) {
        return Build.VERSION.SDK_INT < 23
                || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public static void locate(Context context, Result result) {
        Handler main = new Handler(Looper.getMainLooper());
        LocationManager manager = (LocationManager) context.getApplicationContext().getSystemService(Context.LOCATION_SERVICE);
        if (manager == null || !allowed(context)) { main.post(() -> result.done(null)); return; }
        List<String> providers = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) providers.add(LocationManager.FUSED_PROVIDER);
        providers.add(LocationManager.NETWORK_PROVIDER);
        providers.add(LocationManager.GPS_PROVIDER);
        providers.add(LocationManager.PASSIVE_PROVIDER);

        // A recent reading the phone already has is enough for prayer times.
        Location best = null;
        for (String provider : providers) {
            try {
                Location last = manager.getLastKnownLocation(provider);
                if (last != null && (best == null || last.getTime() > best.getTime())) best = last;
            } catch (RuntimeException unavailable) {
                // That provider is not on this phone.
            }
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < FRESH_MS) {
            Location found = best;
            main.post(() -> result.done(found));
            return;
        }

        final Location stale = best;
        final boolean[] finished = {false};
        final List<LocationListener> listeners = new ArrayList<>();
        Runnable timeout = () -> {
            if (finished[0]) return;
            finished[0] = true;
            for (LocationListener l : listeners) manager.removeUpdates(l);
            result.done(stale);
        };
        for (String provider : providers) {
            if (LocationManager.PASSIVE_PROVIDER.equals(provider)) continue;
            try {
                if (!manager.isProviderEnabled(provider)) continue;
                LocationListener listener = new LocationListener() {
                    @Override public void onLocationChanged(Location location) {
                        if (finished[0]) return;
                        finished[0] = true;
                        main.removeCallbacks(timeout);
                        for (LocationListener l : listeners) manager.removeUpdates(l);
                        result.done(location);
                    }
                    @Override public void onStatusChanged(String p, int status, Bundle extras) {}
                    @Override public void onProviderEnabled(String p) {}
                    @Override public void onProviderDisabled(String p) {}
                };
                listeners.add(listener);
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper());
            } catch (RuntimeException unavailable) {
                // Try the next provider.
            }
        }
        main.postDelayed(timeout, listeners.isEmpty() ? 0L : TIMEOUT_MS);
    }
}
