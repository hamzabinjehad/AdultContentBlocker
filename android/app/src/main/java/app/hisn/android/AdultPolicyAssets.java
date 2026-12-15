package app.hisn.android;

import android.content.Context;

import app.hisn.core.AdultTextPolicy;
import app.hisn.core.HostTermPolicy;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Immutable on-device policy from the build-verified and APK-pinned terms seed. */
public final class AdultPolicyAssets {
    public enum State { IDLE, LOADING, READY, ERROR }
    public static volatile State state = State.IDLE;
    private static volatile AdultTextPolicy policy;
    /** A newer installed generation invalidates an in-flight asset load. */
    private static volatile int loadToken;

    public static AdultTextPolicy policy() { return policy; }

    /** The meaning judge beside the word policy; null until read, and null for good when the
     * bundled file is missing or damaged. The word policy then decides alone, as before. */
    private static volatile app.hisn.core.IntentModel intent;
    private static volatile boolean intentTried;
    static final String INTENT_ASSET = "intent.bin";
    static final int INTENT_MAX_BYTES = 64 * 1024 * 1024;

    public static app.hisn.core.IntentModel intent() { return intent; }

    /** Read and verify the bundled model once per process, off the caller's thread. */
    private static void loadIntent(Context application) {
        synchronized (AdultPolicyAssets.class) {
            if (intentTried) return;
            intentTried = true;
        }
        try (InputStream input = application.getAssets().open(INTENT_ASSET)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(16 * 1024 * 1024);
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (bytes.size() + count > INTENT_MAX_BYTES) throw new IOException("Intent model too large");
                bytes.write(buffer, 0, count);
            }
            byte[] raw = bytes.toByteArray();
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw);
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest) hex.append(Character.forDigit((value >>> 4) & 15, 16))
                    .append(Character.forDigit(value & 15, 16));
            if (!BuildConfig.INTENT_SHA256.contentEquals(hex)) throw new IOException("Intent model digest mismatch");
            intent = new app.hisn.core.IntentModel(raw);
        } catch (Exception | OutOfMemoryError unavailable) {
            intent = null;
        }
    }

    public static synchronized void ensureLoaded(Context context) {
        if (state != State.IDLE) return;
        state = State.LOADING;
        final int token = ++loadToken;
        Context application = context.getApplicationContext() == null ? context : context.getApplicationContext();
        new Thread(() -> {
            loadIntent(application);
            // A verified list generation carries terms; prefer the installed copy
            // so the text and DNS layers read the same vocabulary.
            try {
                HostListStore.Active installed = HostListStore.active(application);
                if (installed.textPolicy != null) {
                    synchronized (AdultPolicyAssets.class) {
                        if (token != loadToken) return;
                        policy = installed.textPolicy;
                        state = State.READY;
                    }
                    return;
                }
            } catch (RuntimeException ignored) { /* Fall back to the APK terms. */ }
            try (InputStream input = application.getAssets().open("terms.json")) {
                AdultTextPolicy loaded = load(input, BuildConfig.TERMS_SEED_SHA256);
                synchronized (AdultPolicyAssets.class) {
                    if (token != loadToken) return;
                    policy = loaded;
                    state = State.READY;
                }
            } catch (Exception unavailable) {
                synchronized (AdultPolicyAssets.class) {
                    if (token != loadToken) return;
                    policy = null;
                    state = State.ERROR;
                }
            }
        }, "hisn-adult-terms").start();
    }

    /** Publish terms that arrived with a verified list generation. */
    static synchronized void adopt(AdultTextPolicy next) {
        loadToken++;
        policy = next;
        state = next == null ? State.ERROR : State.READY;
    }

    /** Explicit retry only; invalid assets are never replaced by unverified data. */
    public static synchronized void retryLoading(Context context) {
        if (state == State.ERROR) state = State.IDLE;
        ensureLoaded(context);
    }

    /**
     * Read and verify the signed terms asset, then compile only the hostname
     * layer. The DNS service calls this synchronously before it starts
     * enforcing: a null return means the domain list is the only layer, never
     * an unverified keyword list. It reads the same pinned bytes as {@link #load}.
     */
    public static HostTermPolicy loadHostPolicy(Context context) throws Exception {
        Context application = context.getApplicationContext() == null ? context : context.getApplicationContext();
        try (InputStream input = application.getAssets().open("terms.json")) {
            return loadHostPolicy(input, BuildConfig.TERMS_SEED_SHA256);
        }
    }

    static AdultTextPolicy load(InputStream input, String expectedDigest) throws Exception {
        return load(input, expectedDigest, BuildConfig.DOMAIN_SEED_VERSION);
    }

    static AdultTextPolicy load(InputStream input, String expectedDigest, int expectedVersion) throws Exception {
        return textPolicy(readVerified(input, expectedDigest, expectedVersion));
    }

    /**
     * Read, hash and parse the terms once for both layers that use them. Either policy may
     * still fail to compile on its own, as with separate loads; it is then null.
     */
    static Both loadBoth(InputStream input, String expectedDigest, int expectedVersion) throws Exception {
        JSONObject data = readVerified(input, expectedDigest, expectedVersion);
        HostTermPolicy host = null;
        AdultTextPolicy text = null;
        try { host = hostPolicy(data); } catch (Exception unavailable) { /* The domain list still enforces. */ }
        try { text = textPolicy(data); } catch (Exception unavailable) { /* The text layer reports its own state. */ }
        return new Both(host, text);
    }

    static final class Both {
        final HostTermPolicy host;
        final AdultTextPolicy text;
        Both(HostTermPolicy host, AdultTextPolicy text) { this.host = host; this.text = text; }
    }

    /** Seed languages the on-device text policy reads; Arabizi is "ar-latn". */
    static final java.util.Set<String> TERM_LANGUAGES = java.util.Collections.unmodifiableSet(new java.util.HashSet<>(
            java.util.Arrays.asList("en", "ar", "ar-latn", "de", "es", "fr", "it", "pt")));

    private static AdultTextPolicy textPolicy(JSONObject data) throws Exception {
        JSONArray terms = data.getJSONArray("terms");
        JSONArray negatives = data.getJSONArray("negatives");
        if (terms.length() < 1 || terms.length() > 8192 || negatives.length() > 1000)
            throw new IOException("Invalid terms count");
        List<AdultTextPolicy.Rule> rules = new ArrayList<>();
        for (int i = 0; i < terms.length(); i++) {
            JSONObject term = terms.getJSONObject(i);
            String language = term.getString("l");
            // Franco-Arabic (Arabizi) is tagged so the policy applies its reviewed context rules.
            boolean arabizi = "ar-latn".equals(language);
            // Every language the browser extension reads (extension/lib/language.js). German is
            // Unlure's second language; before 9 Dec 2026 its terms were dropped here, so "titten"
            // or "sexfilme" typed on a German phone passed every text check.
            if (TERM_LANGUAGES.contains(language))
                rules.add(new AdultTextPolicy.Rule(term.getString("t"), weight(term, false), arabizi));
        }
        for (int i = 0; i < negatives.length(); i++) {
            JSONObject term = negatives.getJSONObject(i);
            rules.add(new AdultTextPolicy.Rule(term.getString("t"), weight(term, true)));
        }
        // Reviewed local context additions, not extra signed-seed entries.
        rules.addAll(AdultTextPolicy.reviewedContextRules());
        return new AdultTextPolicy(rules);
    }

    static HostTermPolicy loadHostPolicy(InputStream input, String expectedDigest) throws Exception {
        return loadHostPolicy(input, expectedDigest, BuildConfig.DOMAIN_SEED_VERSION);
    }

    static HostTermPolicy loadHostPolicy(InputStream input, String expectedDigest, int expectedVersion) throws Exception {
        return hostPolicy(readVerified(input, expectedDigest, expectedVersion));
    }

    private static HostTermPolicy hostPolicy(JSONObject data) throws Exception {
        JSONArray hostTerms = data.getJSONArray("host_terms");
        if (hostTerms.length() < 1 || hostTerms.length() > HostTermPolicy.MAX_TERMS)
            throw new IOException("Invalid host term count");
        List<String> tokens = new ArrayList<>();
        List<String> substrings = new ArrayList<>();
        for (int i = 0; i < hostTerms.length(); i++) {
            JSONObject entry = hostTerms.getJSONObject(i);
            String term = entry.getString("t");
            String kind = entry.getString("kind");
            if (term.isEmpty() || term.length() > 253 || term.indexOf('\n') >= 0 || term.indexOf('\t') >= 0)
                throw new IOException("Invalid host term");
            if ("token".equals(kind)) tokens.add(term);
            else if ("substring".equals(kind)) substrings.add(term);
            else throw new IOException("Unknown host term kind");
        }
        List<String> never = strings(data.getJSONArray("never_keyword"), 5000);
        JSONArray exempt = data.optJSONArray("keyword_exempt_hosts");
        List<String> exemptHosts = exempt == null ? new ArrayList<>() : strings(exempt, 200);
        // Reviewed local additions, not extra signed-seed entries (as with the text policy below).
        exemptHosts = new ArrayList<>(exemptHosts);
        exemptHosts.addAll(HostTermPolicy.reviewedExemptHosts());
        try {
            return new HostTermPolicy(tokens, substrings, never, exemptHosts);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid host term policy", invalid);
        }
    }

    private static List<String> strings(JSONArray array, int limit) throws Exception {
        if (array == null || array.length() > limit) throw new IOException("Invalid term list");
        List<String> out = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            String value = array.getString(i);
            if (value.isEmpty() || value.length() > 253 || value.indexOf('\n') >= 0 || value.indexOf('\t') >= 0)
                throw new IOException("Invalid term");
            out.add(value);
        }
        return out;
    }

    /** The one digest/encoding/schema check every reader of this asset shares. */
    private static JSONObject readVerified(InputStream input, String expectedDigest,
                                           int expectedVersion) throws Exception {
        if (input == null || expectedDigest == null || !expectedDigest.matches("[0-9a-f]{64}"))
            throw new IOException("Invalid terms metadata");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (bytes.size() + count > 2 * 1024 * 1024) throw new IOException("Terms seed too large");
            bytes.write(buffer, 0, count);
        }
        byte[] raw = bytes.toByteArray();
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw);
        StringBuilder hex = new StringBuilder(64);
        for (byte value : digest) hex.append(Character.forDigit((value >>> 4) & 15, 16))
                .append(Character.forDigit(value & 15, 16));
        if (!expectedDigest.contentEquals(hex)) throw new IOException("Terms digest mismatch");
        String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString();
        JSONObject data = new JSONObject(text);
        if (data.getInt("schema") != 1 || data.getInt("version") != expectedVersion)
            throw new IOException("Unsupported terms version");
        return data;
    }

    private static int weight(JSONObject term, boolean negative) throws Exception {
        double value = term.getDouble("w");
        if (!Double.isFinite(value) || value != Math.rint(value) || value == 0 || Math.abs(value) > 100
                || (negative ? value > 0 : value < 0)) throw new IOException("Invalid terms weight");
        return (int) value;
    }
    private AdultPolicyAssets() { }
}
