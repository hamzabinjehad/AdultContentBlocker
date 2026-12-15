package app.hisn.core;

import java.util.Locale;

/**
 * The search phrase kept in a results page's own search box.
 *
 * <p>Samsung Internet's address bar shows the host alone ("google.com", read from Samsung
 * Internet 31 on a Galaxy S21 FE, 23 November 2026), so {@link AddressBarQuery} never sees what
 * was searched there and an explicit picture search opened freely. The results page keeps the
 * phrase in its search field, so on a search site that field is read instead. Only search sites
 * are read, so a comment or a form on another site is never judged as a search.</p>
 */
public final class PageSearchBox {
    /** Search sites by registrable name; "google" also covers google.de, google.com.sa and so on. */
    private static final String[] ENGINES = {"google", "bing", "duckduckgo", "yahoo", "yandex", "baidu",
            "ecosia", "startpage", "qwant", "youtube", "naver", "seznam", "mojeek", "sogou", "so", "aol",
            "ask", "petalsearch", "dogpile", "metager", "swisscows", "presearch", "you", "perplexity"};

    private PageSearchBox() { }

    /** True when this host is a search site whose page search box is worth reading. */
    public static boolean searchSite(String host) {
        if (host == null) return false;
        String name = host.toLowerCase(Locale.ROOT);
        if (name.endsWith(".")) name = name.substring(0, name.length() - 1);
        if (name.equals("search.brave.com") || name.endsWith(".search.brave.com")) return true;
        String[] labels = name.split("\\.");
        if (labels.length < 2) return false;
        for (int i = 0; i < labels.length - 1; i++) {
            for (String engine : ENGINES) {
                if (!labels[i].equals(engine)) continue;
                // What follows the engine's name is its public suffix: com, de, com.sa, co.uk.
                int after = labels.length - 1 - i;
                if (after == 1 || (after == 2 && labels[i + 1].length() <= 3 && labels[i + 2].length() == 2)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Words in a field's view ID, hint or label that make it a search box or an address bar, in
     * the app languages read here and the common ones beside them. A chat's message box or a
     * form field names none of them, so what is typed there is never judged. */
    private static final String[] SEARCH_MARKS = {"search", "query", "omnibox", "url_bar", "location_bar",
            "address_bar", "find", "suche", "suchen", "recherche", "rechercher", "buscar", "busca", "cerca",
            "pesquisar", "pesquisa", "بحث", "ابحث"};
    /** How long a typed adult search must stay unchanged before it counts: "sex" on the way to
     * "sex education" or "porn" on the way to "porn addiction help" is a word being typed, not a
     * search. A field that loses focus with the phrase in it (the search was sent) counts at once. */
    public static final long SETTLE_MILLIS = 1200;

    /**
     * True when a focused editable field is a search box or a browser's address bar: its view ID,
     * class, hint or label says so, or it is the browser's own address bar (barId).
     */
    public static boolean searchField(CharSequence viewId, CharSequence className, CharSequence hint,
            CharSequence label, String barId) {
        if (viewId != null && barId != null && barId.contentEquals(viewId)) return true;
        if (className != null && (className.toString().contains("SearchView")
                || className.toString().contains("SearchBox"))) return true;
        for (CharSequence text : new CharSequence[] {viewId, hint, label}) {
            if (text == null || text.length() == 0 || text.length() > 200) continue;
            String value = text.toString().toLowerCase(Locale.ROOT);
            for (String mark : SEARCH_MARKS) if (value.contains(mark)) return true;
        }
        return false;
    }

    /** The field's text as a search phrase, or null when it is empty or too long to be typed. */
    public static String phrase(CharSequence text) {
        if (text == null) return null;
        String value = text.toString().replaceAll("\\p{Cf}", "").replace('\n', ' ').replace('\r', ' ').trim();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > AddressBarQuery.MAX_CODEPOINTS) return null;
        return value;
    }
}
