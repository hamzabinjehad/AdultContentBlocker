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
        // Typed search fields: by view ID, class, hint or label; never a chat box or a form.
        check(PageSearchBox.searchField("com.android.chrome:id/url_bar", "android.widget.EditText", null, null,
                "com.android.chrome:id/url_bar"), "the browser's own bar");
        check(PageSearchBox.searchField("com.google.android.youtube:id/search_edit_text", null, null, null, null), "YouTube");
        check(PageSearchBox.searchField(null, "androidx.appcompat.widget.SearchView$SearchAutoComplete", null, null, null), "SearchView");
        check(PageSearchBox.searchField(null, "android.widget.EditText", "Search X", null, null), "hint");
        check(PageSearchBox.searchField(null, "android.widget.EditText", null, "Suche", null), "German label");
        check(PageSearchBox.searchField(null, "android.widget.EditText", "ابحث", null, null), "Arabic hint");
        check(!PageSearchBox.searchField("org.telegram.messenger:id/chat_input", "android.widget.EditText",
                "Message", null, null), "a chat box is not a search");
        check(!PageSearchBox.searchField(null, "android.widget.EditText", "Email", "Email address", null), "a form");
        check(!PageSearchBox.searchField(null, null, null, null, null), "nothing known");
        check(PageSearchBox.SETTLE_MILLIS >= 1000, "a word on the way to another is not judged");
        System.out.println("PageSearchBox tests passed (engines, look-alikes, phrases, typed fields)");
    }
}
