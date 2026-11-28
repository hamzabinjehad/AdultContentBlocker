package app.hisn.core;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * The search phrase in a browser's address bar, read from the open page's address.
 *
 * <p>After a search the bar shows the results page's address, "google.com/search?q=…", and the
 * phrase is the plainest statement of what the page holds: results for an explicit search are
 * mostly pictures, which carry no text for the word check to read. Only an address-shaped token
 * with a query part is read, and only the parameters search engines and site searches use.
 * Anything else returns null and is left to the other layers.</p>
 */
public final class AddressBarQuery {
    /** Longest phrase returned; a longer value is not a search someone typed. */
    public static final int MAX_CODEPOINTS = 200;
    private static final Set<String> NAMES = new HashSet<>(Arrays.asList(
            "q", "query", "p", "text", "search_query", "search", "k", "wd", "keyword", "keywords", "s", "term"));

    private AddressBarQuery() { }

    /** The decoded search phrase, or null when the bar shows no search. */
    public static String query(CharSequence address) {
        if (address == null) return null;
        // Samsung Internet puts an invisible direction mark before the host; format characters are not text.
        String text = address.toString().replaceAll("\\p{Cf}", "").trim();
        if (text.isEmpty() || text.length() > 4096) return null;
        for (int i = 0; i < text.length(); i++) if (Character.isWhitespace(text.charAt(i))) return null;
        int start = text.indexOf('?');
        if (start < 0 || start == text.length() - 1) return null;
        // A site, not a browser page or a file: the same reading the site check gives the bar.
        if (AddressBarHost.host(text) == null) return null;
        int end = text.indexOf('#', start);
        String[] parts = text.substring(start + 1, end < 0 ? text.length() : end).split("&");
        for (String part : parts) {
            int equals = part.indexOf('=');
            if (equals <= 0 || equals == part.length() - 1) continue;
            if (!NAMES.contains(part.substring(0, equals).toLowerCase(java.util.Locale.ROOT))) continue;
            String value = decode(part.substring(equals + 1));
            if (value == null) continue;
            value = value.replace('\n', ' ').replace('\r', ' ').trim();
            if (!value.isEmpty() && value.codePointCount(0, value.length()) <= MAX_CODEPOINTS) return value;
        }
        return null;
    }

    /** Percent-decoding as UTF-8 with "+" as a space; null when the escapes are malformed. */
    private static String decode(String value) {
        byte[] out = new byte[value.length() * 4];
        int length = 0;
        for (int at = 0; at < value.length(); at++) {
            char c = value.charAt(at);
            if (c == '+') out[length++] = ' ';
            else if (c == '%') {
                if (at + 2 >= value.length()) return null;
                int high = Character.digit(value.charAt(at + 1), 16), low = Character.digit(value.charAt(at + 2), 16);
                if (high < 0 || low < 0) return null;
                out[length++] = (byte) (high * 16 + low);
                at += 2;
            } else {
                byte[] bytes = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                if (Character.isHighSurrogate(c) && at + 1 < value.length()) {
                    bytes = value.substring(at, at + 2).getBytes(StandardCharsets.UTF_8);
                    at++;
                }
                System.arraycopy(bytes, 0, out, length, bytes.length);
                length += bytes.length;
            }
        }
        String decoded = new String(out, 0, length, StandardCharsets.UTF_8);
        return decoded.indexOf('�') >= 0 ? null : decoded;
    }
}
