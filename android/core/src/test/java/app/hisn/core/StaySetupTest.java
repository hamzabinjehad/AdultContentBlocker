package app.hisn.core;

import java.util.Arrays;
import java.util.List;

/** The on-phone device-owner setup: what is read from the phone and what it means. */
public final class StaySetupTest {
    public static void main(String[] args) {
        String dump = "User UserInfo{0:Owner:c13}:\n"
                + "  Accounts: 2\n"
                + "    Account {name=ali.hassan@gmail.com, type=com.google}\n"
                + "    Account {name=WhatsApp, type=com.whatsapp}\n"
                + "  AccountId, Action_Type, timestamp\n"
                + "  Active Sessions: 0\n"
                + "  RegisteredServicesCache: 3 services\n"
                + "    Account {name=ali.hassan@gmail.com, type=com.google}\n"
                + "User UserInfo{10:Work:1030}:\n"
                + "  Accounts: 1\n"
                + "    Account {name=work@corp.example, type=com.google}\n";
        List<StaySetup.Account> accounts = StaySetup.accounts(dump);
        check(accounts != null && accounts.size() == 2, "user 0 accounts, once each: " + accounts);
        check(accounts.get(0).name.equals("ali.hassan@gmail.com") && accounts.get(0).type.equals("com.google"), "first account");
        check(accounts.get(1).type.equals("com.whatsapp"), "second account");

        List<StaySetup.Account> none = StaySetup.accounts("User UserInfo{0:Owner:c13}:\n  Accounts: 0\n");
        check(none != null && none.isEmpty(), "an empty phone reads as none");
        check(StaySetup.accounts("") == null, "no dump is not 'none'");
        check(StaySetup.accounts(null) == null, "null dump");
        check(StaySetup.accounts("Permission Denial: can't dump") == null, "a refusal is not 'none'");
        // A dump with no user header still lists what it has.
        List<StaySetup.Account> bare = StaySetup.accounts("Accounts: 1\n Account {name=a@b.c, type=x.y}\n");
        check(bare != null && bare.size() == 1, "headerless dump");

        check(StaySetup.extraUsers("Users:\n\tUserInfo{0:Owner:c13} running\n").isEmpty(), "single user");
        check(StaySetup.extraUsers("Users:\n\tUserInfo{0:Owner:c13} running\n\tUserInfo{150:Secure Folder:10061030} running\n")
                .equals(Arrays.asList(150)), "secure folder is an extra user");
        check(StaySetup.extraUsers("error") == null, "unreadable users");

        check("Google".equals(StaySetup.familiarName("com.google")), "google");
        check("WhatsApp".equals(StaySetup.familiarName("com.whatsapp")), "whatsapp");
        check("WhatsApp Business".equals(StaySetup.familiarName("com.whatsapp.w4b")), "whatsapp business");
        check("Samsung account".equals(StaySetup.familiarName("com.osp.app.signin")), "samsung");
        check("Messenger".equals(StaySetup.familiarName("com.facebook.messenger")), "messenger before facebook");
        check("Facebook".equals(StaySetup.familiarName("com.facebook.auth.login")), "facebook");
        check(StaySetup.familiarName("org.example.unknown") == null, "unknown type");
        check(StaySetup.familiarName(null) == null, "null type");

        check("al…@gmail.com".equals(StaySetup.shortName("ali.hassan@gmail.com", "Google")), "address is shortened");
        check("ab@x.io".equals(StaySetup.shortName("ab@x.io", "Google")), "short local part kept");
        check("".equals(StaySetup.shortName("WhatsApp", "WhatsApp")), "a name that repeats the service is dropped");
        check("…567".equals(StaySetup.shortName("+49 151 234567", "Telegram")), "phone number is shortened");
        check("Family".equals(StaySetup.shortName("Family", "Xiaomi account")), "plain name kept");

        String admin = "app.unlureAddiction.android/app.hisn.android.CommitmentAdminReceiver";
        check(StaySetup.handover("Success: Device owner set to package ComponentInfo{" + admin + "}\nActive admin set to component {" + admin + "}", admin)
                == StaySetup.Handover.DONE, "success");
        check(StaySetup.handover("java.lang.IllegalStateException: Not allowed to set the device owner because there are already some accounts on the device\n\tat android.os.Parcel.createException", admin)
                == StaySetup.Handover.ACCOUNTS, "accounts in the way");
        check(StaySetup.handover("java.lang.IllegalStateException: Not allowed to set the device owner because there are already several users on the device", admin)
                == StaySetup.Handover.USERS, "users in the way");
        check(StaySetup.handover("java.lang.IllegalStateException: Trying to set the device owner, but device owner is already set.", admin)
                == StaySetup.Handover.OTHER_OWNER, "owner set, not named");
        check(StaySetup.handover("Error: device owner is already set to app.unlureAddiction.android", admin)
                == StaySetup.Handover.ALREADY, "we already hold it");
        check(StaySetup.handover("java.lang.SecurityException: Neither user 2000 nor current process has android.permission.MANAGE_DEVICE_ADMINS.", admin)
                == StaySetup.Handover.MAKER_SWITCH, "maker's extra switch");
        check(StaySetup.handover("Error: Unknown admin: ComponentInfo{x/y}", admin) == StaySetup.Handover.FAILED, "unknown admin");
        check(StaySetup.handover(null, admin) == StaySetup.Handover.FAILED, "no answer");
        // A failure that happens to mention the word must not read as success.
        check(StaySetup.handover("Error: could not set device owner", admin) == StaySetup.Handover.FAILED, "failure with the words");

        check("Unknown admin: ComponentInfo{x/y}".equals(StaySetup.lastLine("Error: Unknown admin: ComponentInfo{x/y}\n")), "error line");
        check("Not allowed".equals(StaySetup.lastLine("java.lang.IllegalStateException: Not allowed\n\tat a.b(C.java:1)\n\tat d.e(F.java:2)\n")), "trace is dropped");
        check("".equals(StaySetup.lastLine(null)), "null output");

        check("123456".equals(StaySetup.pairingCode("123456")), "plain code");
        check("123456".equals(StaySetup.pairingCode(" 123 456 ")), "spaced code");
        check("123456".equals(StaySetup.pairingCode("١٢٣٤٥٦")), "Arabic-Indic digits");
        check(StaySetup.pairingCode("12345") == null, "short code");
        check(StaySetup.pairingCode("1234567") == null, "long code");
        check(StaySetup.pairingCode("12a456") == null, "letters");
        check(StaySetup.pairingCode(null) == null, "null code");

        check(StaySetup.next(false, false, false, -1) == StaySetup.Step.DEVELOPER, "developer first");
        check(StaySetup.next(true, false, false, -1) == StaySetup.Step.WIRELESS, "then wireless");
        check(StaySetup.next(true, true, false, -1) == StaySetup.Step.PAIR, "then pair");
        check(StaySetup.next(true, true, true, -1) == StaySetup.Step.ACCOUNTS, "unread accounts are not 'none'");
        check(StaySetup.next(true, true, true, 2) == StaySetup.Step.ACCOUNTS, "accounts left");
        check(StaySetup.next(true, true, true, 0) == StaySetup.Step.HANDOVER, "then the key");
        // Wireless debugging switched off again sends the screen back, whatever was paired before.
        check(StaySetup.next(true, false, true, 0) == StaySetup.Step.WIRELESS, "wireless off again");

        StaySetup.PairingBox box = StaySetup.pairingBox(Arrays.asList("Pair with device", "Wi‑Fi pairing code", "133708", "IP address & Port", "10.0.2.16:42819", "Cancel"));
        check(box != null && box.code.equals("133708") && box.port == 42819, "the pairing box is read");
        StaySetup.PairingBox arabic = StaySetup.pairingBox(Arrays.asList("إقران مع الجهاز", "رمز إقران Wi‑Fi", "٤٥١٢٠٧", "عنوان IP والمنفذ", "192.168.1.20:37001", "إلغاء"));
        check(arabic != null && arabic.code.equals("451207") && arabic.port == 37001, "any language, any digits");
        check(StaySetup.pairingBox(Arrays.asList("Wireless debugging", "Device name", "Pixel", "IP address & Port", "10.0.2.16:38000")) == null, "the page behind the box has no code");
        check(StaySetup.pairingBox(Arrays.asList("Your code", "133708", "Cancel")) == null, "six digits alone are not the box");
        check(StaySetup.pairingBox(Arrays.asList("133708", "224466", "10.0.2.16:42819")) == null, "two codes are not trusted");
        check(StaySetup.pairingBox(Arrays.asList("133708", "10.0.2.16:42819", "10.0.2.16:42820")) == null, "two ports are not trusted");
        check(StaySetup.pairingBox(Arrays.asList("133708", "10.0.2.16:99999")) == null, "an impossible port");
        check(StaySetup.pairingBox(Arrays.asList("Call 133708 now", "10.0.2.16:42819")) == null, "digits inside a sentence");
        check(StaySetup.pairingBox(null) == null, "no texts");

        check(!StaySetup.onPhonePossible(29), "Android 10 needs a computer");
        check(StaySetup.onPhonePossible(30), "Android 11 can do it alone");
        System.out.println("StaySetupTest OK");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
