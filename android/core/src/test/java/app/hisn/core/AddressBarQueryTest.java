package app.hisn.core;

/** The address bar's search phrase is read from a results page's address, or not at all. */
public final class AddressBarQueryTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static void query(String bar, String expected) {
        String actual = AddressBarQuery.query(bar);
        check(expected == null ? actual == null : expected.equals(actual),
                "bar \"" + bar + "\" read as " + actual + ", expected " + expected);
    }

    public static void main(String[] args) {
        query("google.com/search?q=weather+today&sca_esv=1", "weather today");
        query("https://www.google.com/search?client=ms-android&q=hello%20world#ip=1", "hello world");
        query("bing.com/search?form=X&Q=cats", "cats");
        query("duckduckgo.com/?q=%D8%B3%D9%83%D8%B3+%D8%B9%D8%B1%D8%A8%D9%8A&ia=web", "سكس عربي");
        query("m.youtube.com/results?search_query=nasheed", "nasheed");
        query("search.yahoo.com/search?p=news", "news");
        query("yandex.com/search/?text=maps", "maps");
        query("‎google.com/search?q=ok", "ok");
        // No search: a plain page, a typed phrase, a browser page, an address that names no site,
        // an empty or malformed value, another parameter, a value too long to be typed.
        for (String none : new String[] {null, "", "example.com", "example.com/path?id=7", "weather today",
                "what is q=5", "chrome://settings?q=x", "localhost/?q=x", "192.168.1.1/?q=x", "example.com/?q=",
                "example.com/?q=%", "example.com/?q=%zz", "example.com/?q=%C3", "example.com/?", "example.com/?page=2&sort=q",
                "example.com/?q=" + "a".repeat(201)}) {
            query(none, null);
        }
        System.out.println("AddressBarQuery tests passed (engines, escapes, Arabic, marks, non-searches)");
    }
}
