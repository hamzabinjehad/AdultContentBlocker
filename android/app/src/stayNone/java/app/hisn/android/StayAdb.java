package app.hisn.android;

import android.content.Context;

/**
 * The Play build's stand-in for the on-phone device-owner setup. It carries no ADB client: every
 * call answers "not available", and the screens that would use it are not offered. The direct
 * build compiles src/stayDirect instead.
 */
public final class StayAdb {
    private StayAdb() { }

    public static final boolean AVAILABLE = false;
    public static final int PAIRED = 0, NO_DIALOG = 1, WRONG_CODE = 2, PAIR_ERROR = 3;
    public static final int CONNECTED = 0, NOT_PAIRED = 1, NO_SERVICE = 2, CONNECT_ERROR = 3;
    public static volatile String lastError = "";

    public static int pair(Context context, String code) { return PAIR_ERROR; }
    public static int pair(Context context, String code, int knownPort) { return PAIR_ERROR; }
    public static void warm(Context context) { }
    public static void cool() { }
    public static int connect(Context context) { return CONNECT_ERROR; }
    public static String shell(Context context, String command) { return null; }
    public static void drop() { }
}
