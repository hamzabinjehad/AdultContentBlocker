package app.hisn.core;

/** A results page's search box is read only on search sites, and only as a typed-length phrase. */
public final class PageSearchBoxTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) {
        for (String site : new String[] {"google.com", "www.google.com", "google.de", "google.com.sa",
                "google.co.uk", "bing.com", "www.bing.com", "duckduckgo.com", "search.yahoo.com",
                "yandex.ru", "m.youtube.com", "search.brave.com", "www.ecosia.org", "m.baidu.com"}) {
            check(PageSearchBox.searchSite(site), site + " should be a search site");
        }
        for (String other : new String[] {null, "", "example.com", "googleusercontent.com",
                "google.example.com", "mygoogle.com", "bing.example.org", "news.bbc.co.uk", "com", "google"}) {
            check(!PageSearchBox.searchSite(other), other + " should not be a search site");
        }
        check("sexy girls".equals(PageSearchBox.phrase("  sexy girls\n")), "trimmed phrase");
        check("ok".equals(PageSearchBox.phrase("‎ok")), "format marks dropped");
        check(PageSearchBox.phrase(null) == null, "null");
        check(PageSearchBox.phrase("   ") == null, "blank");
        check(PageSearchBox.phrase("a".repeat(201)) == null, "too long");
        System.out.println("PageSearchBox tests passed (engines, look-alikes, phrases)");
    }
}
