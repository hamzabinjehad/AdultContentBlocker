package app.hisn.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * "Locked by your Mac": the arithmetic both sides share, kept free of Android.
 *
 * <p>When Unlure for Mac locks a phone over USB, it hands the phone a random 32-byte
 * secret and keeps the same secret itself. To unlock, the phone shows a short request
 * code; the Mac answers it, after the wait the person chose, with
 * {@code HMAC-SHA256(secret, "unlure-release-v1|" + request)} cut to ten letters. Only
 * a holder of the secret can answer, and an answer fits one request only.
 *
 * <p>The same constants are in {@code macos/Hisn/PhoneLock.swift}; the test vector in
 * {@code MacLockTest} pins both.
 */
public final class MacLock {
    /** Crockford-style alphabet: no I, L, O or U, so a typed code cannot be misread. */
    static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    public static final int SECRET_BYTES = 32;
    public static final int REQUEST_LENGTH = 8;
    public static final int ANSWER_LENGTH = 10;
    public static final int RECOVERY_LENGTH = 16;
    private static final String CONTEXT = "unlure-release-v1|";
    private static final String RECOVERY_CONTEXT = "unlure-recovery-v1";

    private MacLock() { }

    /** A new random request code (40 bits). */
    public static String newRequest(SecureRandom random) {
        StringBuilder out = new StringBuilder(REQUEST_LENGTH);
        for (int i = 0; i < REQUEST_LENGTH; i++) out.append(ALPHABET.charAt(random.nextInt(32)));
        return out.toString();
    }

    /** The answer the Mac shows for {@code request}. */
    public static String answer(byte[] secret, String request) {
        if (secret == null || secret.length != SECRET_BYTES) throw new IllegalArgumentException("secret");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] tag = mac.doFinal((CONTEXT + normalize(request)).getBytes(StandardCharsets.US_ASCII));
            return base32(tag).substring(0, ANSWER_LENGTH);
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /**
     * The recovery code for a lost Mac. It comes from the secret one way only, so it cannot make
     * Mac answers: typed on the phone it only starts the wait, which the phone itself counts.
     */
    public static String recoveryCode(byte[] secret) {
        if (secret == null || secret.length != SECRET_BYTES) throw new IllegalArgumentException("secret");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] tag = mac.doFinal(RECOVERY_CONTEXT.getBytes(StandardCharsets.US_ASCII));
            return base32(tag).substring(0, RECOVERY_LENGTH);
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /** True when {@code typed} is this secret's recovery code; spaces, dashes and case are ignored. */
    public static boolean verifyRecovery(byte[] secret, String typed) {
        if (typed == null) return false;
        return MessageDigest.isEqual(recoveryCode(secret).getBytes(StandardCharsets.US_ASCII),
                normalize(typed).getBytes(StandardCharsets.US_ASCII));
    }

    /** "ABCD-EFGH-JKMN-PQRS": groups of four, for a recovery code. */
    public static String groupFours(String code) {
        String plain = normalize(code);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < plain.length(); i += 4) {
            if (i > 0) out.append('-');
            out.append(plain, i, Math.min(plain.length(), i + 4));
        }
        return out.toString();
    }

    /** True when {@code typed} answers {@code request}; spaces, dashes and case are ignored. */
    public static boolean verify(byte[] secret, String request, String typed) {
        if (request == null || typed == null) return false;
        String expected = answer(secret, request);
        String given = normalize(typed);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                given.getBytes(StandardCharsets.US_ASCII));
    }

    /** Upper case, dashes and spaces dropped, and the look-alike letters folded. */
    public static String normalize(String code) {
        if (code == null) return "";
        StringBuilder out = new StringBuilder();
        for (char c : code.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            if (c == 'O') c = '0';
            else if (c == 'I' || c == 'L') c = '1';
            if (ALPHABET.indexOf(c) >= 0) out.append(c);
        }
        return out.toString();
    }

    /** "ABCD-EFGH" style grouping for display. */
    public static String group(String code) {
        String plain = normalize(code);
        int half = (plain.length() + 1) / 2;
        return plain.length() <= 4 ? plain : plain.substring(0, half) + "-" + plain.substring(half);
    }

    /** Four letters that name a secret, shown on both screens to show they match. */
    public static String fingerprint(byte[] secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret);
            return base32(digest).substring(0, 4);
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /** Lower-case hex to bytes; null when the text is not exactly one secret. */
    public static byte[] parseSecret(String hex) {
        if (hex == null || hex.length() != SECRET_BYTES * 2) return null;
        byte[] out = new byte[SECRET_BYTES];
        for (int i = 0; i < SECRET_BYTES; i++) {
            int hi = Character.digit(hex.charAt(2 * i), 16);
            int lo = Character.digit(hex.charAt(2 * i + 1), 16);
            if (hi < 0 || lo < 0) return null;
            out[i] = (byte) (hi << 4 | lo);
        }
        return out;
    }

    /** Seconds a person must wait after {@code failures} wrong answers in a row. */
    public static long backoffSeconds(int failures) {
        if (failures < 5) return 0;
        return Math.min(24L * 3600, 60L << Math.min(failures - 5, 12));
    }

    static String base32(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                out.append(ALPHABET.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) out.append(ALPHABET.charAt((buffer << (5 - bits)) & 31));
        return out.toString();
    }
}
