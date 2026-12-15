package app.hisn.core;

public final class AdultAppsTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Adult apps: " + label); }
    public static void main(String[] args) {
        check(AdultApps.blocks(true, "com.hdvideo.player.offline"), "the XPlayer clone with an adult feed is blocked");
        check(AdultApps.blocks(true, "iplayer.link.mdisk.terabox.com"), "the MDisk/TeraBox player family is blocked");
        check(AdultApps.blocks(true, "com.vibecast.vistata"), "Lplayer-VistaWave is blocked");
        check(!AdultApps.blocks(false, "com.hdvideo.player.offline"), "nothing is blocked while the adult layer is off");
        for (String general : new String[] {"video.player.videoplayer", "com.mxtech.videoplayer.ad", "org.videolan.vlc",
                "com.google.android.youtube", "com.android.chrome"}) {
            check(!AdultApps.blocks(true, general), "general-purpose app stays usable: " + general);
        }
        check(!AdultApps.blocks(true, null) && !AdultApps.blocks(true, ""), "no package is not an app");
        try { AdultApps.PACKAGES.add("x.y"); throw new AssertionError("The list is fixed"); }
        catch (UnsupportedOperationException expected) { }
        byte[] list = ("# found after release\ncom.new.adult.player  # owner report\n\nnot a package\n"
                + "com.android.chrome\napp.unlureAddiction.android\ncom.second.one\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.util.Set<String> parsed = AdultApps.parse(list);
        check(parsed != null && parsed.size() == 2 && parsed.contains("com.new.adult.player")
                && parsed.contains("com.second.one"), "published list keeps packages, drops notes and junk: " + parsed);
        check(!parsed.contains("com.android.chrome") && !parsed.contains("app.unlureAddiction.android"),
                "a published list can never block core apps or Unlure");
        check(!AdultApps.blocks(true, "com.new.adult.player"), "nothing published yet");
        AdultApps.publish(parsed);
        check(AdultApps.blocks(true, "com.new.adult.player") && AdultApps.publishedCount() == 2, "published app is blocked");
        check(!AdultApps.blocks(false, "com.new.adult.player"), "published apps also follow the adult switch");
        check(AdultApps.blocks(true, "com.vibecast.vistata"), "built-in entries stay blocked beside the published list");
        AdultApps.publish(null);
        check(!AdultApps.blocks(true, "com.new.adult.player") && AdultApps.blocks(true, "com.vibecast.vistata"),
                "clearing the published list keeps the built-in one");
        check(AdultApps.parse(new byte[0]) == null && AdultApps.parse(null) == null, "an empty file is not a list");
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i <= AdultApps.MAX_PUBLISHED; i++) huge.append("com.a.p").append(i).append('\n');
        check(AdultApps.parse(huge.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)) == null,
                "an oversized list is refused whole");
        System.out.println("AdultApps tests passed (listed apps, layer switch, general players untouched, published list)");
    }
}
