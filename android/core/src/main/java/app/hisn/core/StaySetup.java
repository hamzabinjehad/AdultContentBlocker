package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure decisions for the on-phone "make it stay" setup: handing Android's device-owner role to
 * the app over the phone's own wireless debugging, without a computer and without a reset.
 *
 * Android only appoints a device owner on a user with no accounts signed in and no second user.
 * The setup therefore reads what is in the way ({@code dumpsys account}, {@code pm list users}),
 * shows it by name, and runs {@code dpm set-device-owner} once the list is clear. Everything
 * here is text in, facts out, so it is tested without Android.
 */
public final class StaySetup {
    private StaySetup() { }

    /** The five steps, in the order the screen shows them. */
    public enum Step { DEVELOPER, WIRELESS, PAIR, ACCOUNTS, HANDOVER }

    /** One signed-in account as Android reports it. */
    public static final class Account {
        public final String name;
        public final String type;

        Account(String name, String type) {
            this.name = name;
            this.type = type;
        }

        @Override public boolean equals(Object other) {
            return other instanceof Account && ((Account) other).name.equals(name)
                    && ((Account) other).type.equals(type);
        }

        @Override public int hashCode() { return name.hashCode() * 31 + type.hashCode(); }
        @Override public String toString() { return name + " (" + type + ")"; }
    }

    private static final Pattern ACCOUNT = Pattern.compile("Account \\{name=([^,}]+), type=([^}]+)\\}");
    private static final Pattern USER = Pattern.compile("UserInfo\\{(\\d+):([^:}]*):");
    private static final Pattern USER_HEADER = Pattern.compile("^\\s*User UserInfo\\{(\\d+):", Pattern.MULTILINE);

    /**
     * The accounts of user 0 from {@code dumpsys account}, or null when the text is not an
     * account dump at all (so "could not read" is never mistaken for "none left").
     * An account is listed once however many times the dump repeats it.
     */
    public static List<Account> accounts(String dump) {
        if (dump == null || !dump.contains("Accounts:")) return null;
        String section = dump;
        Matcher header = USER_HEADER.matcher(dump);
        int start = -1, end = dump.length();
        while (header.find()) {
            if (start >= 0) { end = header.start(); break; }
            if ("0".equals(header.group(1))) start = header.start();
        }
        if (start >= 0) section = dump.substring(start, end);
        List<Account> found = new ArrayList<>();
        Matcher matcher = ACCOUNT.matcher(section);
        while (matcher.find()) {
            Account account = new Account(matcher.group(1).trim(), matcher.group(2).trim());
            if (!found.contains(account)) found.add(account);
        }
        return Collections.unmodifiableList(found);
    }

    /** User ids other than 0 from {@code pm list users}, or null when none could be read. */
    public static List<Integer> extraUsers(String listing) {
        if (listing == null) return null;
        List<Integer> extra = new ArrayList<>();
        boolean any = false;
        Matcher matcher = USER.matcher(listing);
        while (matcher.find()) {
            any = true;
            int id = Integer.parseInt(matcher.group(1));
            if (id != 0 && !extra.contains(id)) extra.add(id);
        }
        return any ? Collections.unmodifiableList(extra) : null;
    }

    /**
     * A name people recognise for an account type. Android's types are package-like ids; the
     * common ones are named here and the rest fall back to the app's own label on the phone.
     * Returns null for a type this table does not know.
     */
    public static String familiarName(String type) {
        if (type == null) return null;
        String t = type.toLowerCase(Locale.ROOT);
        if (t.equals("com.google") || t.startsWith("com.google.")) return "Google";
        if (t.contains("whatsapp")) return t.contains("w4b") ? "WhatsApp Business" : "WhatsApp";
        if (t.equals("com.osp.app.signin") || t.startsWith("com.samsung")) return "Samsung account";
        if (t.contains("xiaomi")) return "Xiaomi account";
        if (t.contains("huawei") || t.contains("hwid")) return "Huawei ID";
        if (t.contains("telegram")) return "Telegram";
        if (t.contains("facebook.messenger") || t.contains("facebook.orca")) return "Messenger";
        if (t.contains("facebook")) return "Facebook";
        if (t.contains("instagram")) return "Instagram";
        if (t.contains("twitter")) return "X";
        if (t.contains("tiktok") || t.contains("musically")) return "TikTok";
        if (t.contains("snapchat")) return "Snapchat";
        if (t.contains("microsoft") || t.contains("office.outlook")) return "Microsoft";
        if (t.contains("viber")) return "Viber";
        if (t.contains("signal")) return "Signal";
        if (t.contains("oppo") || t.contains("heytap") || t.contains("oplus")) return "OPPO account";
        if (t.contains("vivo") || t.contains("bbk")) return "vivo account";
        return null;
    }

    /**
     * How to show an account without printing a whole address on a screen someone may be
     * watching: the first two characters, then the domain. "ali.h@gmail.com" reads "al…@gmail.com".
     * A name that is not an address (WhatsApp's is just "WhatsApp") is left out when it only
     * repeats the service name.
     */
    public static String shortName(String name, String service) {
        if (name == null) return "";
        String trimmed = name.trim();
        if (service != null && trimmed.equalsIgnoreCase(service)) return "";
        int at = trimmed.indexOf('@');
        if (at > 0) {
            String local = trimmed.substring(0, at);
            String lead = local.length() <= 2 ? local : local.substring(0, 2) + "…";
            return lead + trimmed.substring(at);
        }
        if (trimmed.length() > 4 && trimmed.matches("\\+?[0-9 ()-]+")) {
            return "…" + trimmed.substring(trimmed.length() - 3);
        }
        return trimmed;
    }

    /** What Android answered to {@code dpm set-device-owner}. */
    public enum Handover {
        /** Android appointed the app. */
        DONE,
        /** The app already holds the role. */
        ALREADY,
        /** An account is still signed in. */
        ACCOUNTS,
        /** A second user, work profile or secure folder exists. */
        USERS,
        /** Another app holds the role. */
        OTHER_OWNER,
        /** The maker's extra debugging switch is off (Xiaomi's "USB debugging (Security settings)"). */
        MAKER_SWITCH,
        /** Anything else; the raw line is kept for the screen. */
        FAILED
    }

    public static Handover handover(String output, String adminComponent) {
        if (output == null) return Handover.FAILED;
        String text = output.toLowerCase(Locale.ROOT);
        String ours = adminComponent == null ? "" : adminComponent.toLowerCase(Locale.ROOT);
        int slash = ours.indexOf('/');
        String ourPackage = slash > 0 ? ours.substring(0, slash) : ours;
        if (text.contains("success") && text.contains("device owner")) return Handover.DONE;
        if (text.contains("already some accounts") || text.contains("there are already some accounts")) {
            return Handover.ACCOUNTS;
        }
        if (text.contains("already several users") || text.contains("already some users")) return Handover.USERS;
        if (text.contains("already set") || text.contains("already has a device owner")
                || text.contains("already owned")) {
            return !ourPackage.isEmpty() && text.contains(ourPackage) ? Handover.ALREADY : Handover.OTHER_OWNER;
        }
        if (text.contains("manage_device_admins") || text.contains("neither user") && text.contains("securityexception")) {
            return Handover.MAKER_SWITCH;
        }
        return Handover.FAILED;
    }

    /** The one line of an error worth showing: the last non-empty line, without a stack trace. */
    public static String lastLine(String output) {
        if (output == null) return "";
        String[] lines = output.split("\n");
        String fallback = "";
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("at ")) continue;
            if (fallback.isEmpty()) fallback = line;
            if (line.contains("Exception") || line.startsWith("Error")) {
                int colon = line.indexOf(": ");
                return colon >= 0 ? line.substring(colon + 2).trim() : line;
            }
        }
        return fallback;
    }

    /** A pairing code is six digits; spaces a keyboard adds are forgiven. Null when it is not one. */
    public static String pairingCode(CharSequence typed) {
        if (typed == null) return null;
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i);
            if (Character.isDigit(c)) {
                int value = Character.digit(c, 10);
                if (value < 0) return null;
                digits.append((char) ('0' + value));
            } else if (!Character.isWhitespace(c) && c != '-') {
                return null;
            }
        }
        return digits.length() == 6 ? digits.toString() : null;
    }

    /** What Android's "Pair device with pairing code" box shows: the six digits and the port. */
    public static final class PairingBox {
        public final String code;
        public final int port;

        PairingBox(String code, int port) {
            this.code = code;
            this.port = port;
        }
    }

    private static final Pattern ADDRESS = Pattern.compile("^\\s*(?:\\d{1,3}\\.){3}\\d{1,3}:(\\d{2,5})\\s*$");

    /**
     * Recognises the pairing box from the texts of one window, in any language: it is the only
     * window that shows exactly one six-digit number together with exactly one "address:port"
     * line. Anything less certain returns null, so a phone number or a one-time code elsewhere
     * in Settings is never taken for it.
     */
    public static PairingBox pairingBox(List<? extends CharSequence> texts) {
        if (texts == null) return null;
        String code = null;
        int port = 0;
        for (CharSequence raw : texts) {
            if (raw == null) continue;
            String text = raw.toString().trim();
            Matcher address = ADDRESS.matcher(text);
            if (address.matches()) {
                if (port != 0) return null;
                port = Integer.parseInt(address.group(1));
                continue;
            }
            if (text.length() <= 8) {
                String digits = pairingCode(text);
                if (digits != null) {
                    if (code != null) return null;
                    code = digits;
                }
            }
        }
        if (code == null || port <= 0 || port > 65535) return null;
        return new PairingBox(code, port);
    }

    /**
     * The step to open next. Each earlier step is a fact read from the phone, never a memory of
     * a tap, so coming back to the screen always shows the truth.
     *
     * @param accountsLeft the count of signed-in accounts, or -1 when it has not been read yet
     */
    public static Step next(boolean developer, boolean wireless, boolean paired, int accountsLeft) {
        if (!developer) return Step.DEVELOPER;
        if (!wireless) return Step.WIRELESS;
        if (!paired) return Step.PAIR;
        if (accountsLeft != 0) return Step.ACCOUNTS;
        return Step.HANDOVER;
    }

    /** Wireless debugging exists from Android 11 (API 30). Older phones use the computer page. */
    public static boolean onPhonePossible(int sdk) {
        return sdk >= 30;
    }
}
