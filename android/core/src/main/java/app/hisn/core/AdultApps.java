package app.hisn.core;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Apps Hisn blocks on its own while the built-in adult layer is on, with no setup.
 *
 * <p>Only apps whose purpose is adult content are listed, never a general tool that someone may
 * also misuse: MX Player, VLC and the original XPlayer stay usable. Each entry needs evidence,
 * recorded in docs/ADULT_APPS_RESEARCH.md: the iPlayer family names MDisk and TeraBox, the hosts
 * of the adult link pipeline, in its own package ids; com.hdvideo.player.offline ("XPlayer")
 * shows a short-video feed of adult clips (reported by an owner on a Galaxy S21 FE,
 * 17 November 2026); com.vibecast.vistata ("Lplayer-VistaWave") is the same lPlayer kind of app,
 * used to watch adult videos on an owner's Galaxy S21 FE (12 December 2026). The app is blocked like one chosen under Apps to block; the owner's own
 * list is unchanged.</p>
 *
 * <p>New finds travel with the signed list update as {@code adult_apps.txt}
 * (blocklist/adult_apps.txt), so a newly seen app reaches phones within a day without a new
 * release. That list only ever adds to {@link #PACKAGES}; it can never unblock a built-in entry,
 * and it can never name a phone's core apps ({@link #NEVER}).</p>
 */
public final class AdultApps {
    public static final Set<String> PACKAGES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "com.lite.tera.iplayerbox", "iplayer.link.mdisk.terabox.com", "iplayer.video.mdisk.terabox.com",
            "iplayer.and.new.com", "com.hdvideo.player.offline", "com.vibecast.vistata")));

    /** Most entries a published list may hold; a bigger file is a broken build. */
    public static final int MAX_PUBLISHED = 5_000;
    private static final Pattern PACKAGE = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+");
    /**
     * Apps a published list may never block, whatever it says: the phone's own core apps and
     * the big general apps, so one bad line can never close the phone, the browser or Unlure.
     */
    public static final Set<String> NEVER = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "android", "com.android.settings", "com.android.systemui", "com.android.vending",
            "com.android.chrome", "com.google.android.youtube", "com.google.android.gms",
            "com.google.android.apps.photos", "com.whatsapp", "org.telegram.messenger",
            "com.sec.android.app.launcher", "com.sec.android.app.sbrowser",
            "com.samsung.android.video", "com.mxtech.videoplayer.ad", "org.videolan.vlc",
            "com.android.phone", "com.google.android.dialer", "com.samsung.android.dialer",
            "app.unlureAddiction.android", "app.unlure.android", "app.hisn.android")));

    private static volatile Set<String> published = Collections.emptySet();

    private AdultApps() { }

    /** True when the built-in adult layer is on and this app is on the list. */
    public static boolean blocks(boolean adultLayerOn, String packageName) {
        return adultLayerOn && packageName != null
                && (PACKAGES.contains(packageName) || published.contains(packageName));
    }

    /**
     * Reads a published {@code adult_apps.txt}: one package per line, '#' starts a note.
     * Malformed lines and protected apps are skipped, never fatal, so one bad line cannot
     * stop the rest of the list. Returns null only for a file that is not a list at all.
     */
    public static Set<String> parse(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > 512 * 1024) return null;
        Set<String> found = new LinkedHashSet<>();
        for (String raw : new String(bytes, StandardCharsets.UTF_8).split("\\R")) {
            int note = raw.indexOf('#');
            String line = (note >= 0 ? raw.substring(0, note) : raw).trim();
            if (line.isEmpty()) continue;
            if (!PACKAGE.matcher(line).matches() || line.length() > 200) continue;
            if (NEVER.contains(line) || NEVER.contains(line.toLowerCase(Locale.ROOT))) continue;
            found.add(line);
            if (found.size() > MAX_PUBLISHED) return null;
        }
        return Collections.unmodifiableSet(found);
    }

    /** Makes a verified published list the one {@link #blocks} reads; null clears it. */
    public static void publish(Set<String> packages) {
        published = packages == null ? Collections.<String>emptySet() : packages;
    }

    /** Count of apps added by the published list, for the settings line. */
    public static int publishedCount() { return published.size(); }
}
