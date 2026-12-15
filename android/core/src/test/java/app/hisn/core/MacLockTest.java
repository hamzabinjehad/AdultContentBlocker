package app.hisn.core;

import java.security.SecureRandom;

/** "Locked by your Mac": the shared answer arithmetic. Same vector as the Mac's PhoneLockTests. */
public final class MacLockTest {
    public static void main(String[] args) {
        byte[] secret = new byte[32];
        for (int i = 0; i < 32; i++) secret[i] = (byte) i;

        // Shared vector, also checked with Python's hmac and in macos/HisnTests/PhoneLockTests.swift.
        check("TM07FZK0X5".equals(MacLock.answer(secret, "K7M2Q9XA")), "answer vector");
        check("CC6W".equals(MacLock.fingerprint(secret)), "fingerprint vector");
        check("KSC4JQ26SPN65E6T".equals(MacLock.recoveryCode(secret)), "recovery vector");
        check(MacLock.verifyRecovery(secret, "ksc4-jq26-spn6-5e6t"), "recovery dashes and case ignored");
        check(!MacLock.verifyRecovery(secret, "KSC4JQ26SPN65E6V"), "wrong recovery accepted");
        check(!MacLock.verifyRecovery(secret, "TM07FZK0X5"), "an answer accepted as recovery");
        check(!MacLock.verifyRecovery(secret, ""), "empty recovery accepted");
        check("KSC4-JQ26-SPN6-5E6T".equals(MacLock.groupFours("KSC4JQ26SPN65E6T")), "recovery grouping");

        check(MacLock.verify(secret, "K7M2-Q9XA", "tm07f-zk0x5"), "dashes and case ignored");
        check(MacLock.verify(secret, "K7M2Q9XA", "TMO7FZKOX5"), "O read as zero");
        check(!MacLock.verify(secret, "K7M2Q9XA", "TM07FZK0X6"), "wrong answer accepted");
        check(!MacLock.verify(secret, "K7M2Q9XB", "TM07FZK0X5"), "answer for another request accepted");
        check(!MacLock.verify(secret, "K7M2Q9XA", ""), "empty answer accepted");
        check(!MacLock.verify(secret, null, "TM07FZK0X5"), "missing request accepted");

        String request = MacLock.newRequest(new SecureRandom());
        check(request.length() == MacLock.REQUEST_LENGTH, "request length");
        check(request.equals(MacLock.normalize(request)), "request outside the alphabet");
        check("K7M2-Q9XA".equals(MacLock.group("k7m2q9xa")), "grouping");

        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < 32; i++) hex.append(String.format("%02x", i));
        byte[] parsed = MacLock.parseSecret(hex.toString());
        check(parsed != null && "CC6W".equals(MacLock.fingerprint(parsed)), "hex secret");
        check(MacLock.parseSecret("abcd") == null, "short secret accepted");
        check(MacLock.parseSecret(hex.toString().replace('0', 'z')) == null, "bad hex accepted");

        check(MacLock.backoffSeconds(4) == 0, "early backoff");
        check(MacLock.backoffSeconds(5) == 60, "first backoff");
        check(MacLock.backoffSeconds(6) == 120, "second backoff");
        check(MacLock.backoffSeconds(40) == 24 * 3600, "backoff cap");
        System.out.println("MacLockTest passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
