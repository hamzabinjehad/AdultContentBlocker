package app.hisn.core;

import java.nio.file.Files;
import java.nio.file.Path;

/** Words and meaning together, one screen at a time: what blocks and what stays open. */
public final class IntentScreenTest {
    private static final String RECOVERY = "Chapter 3: the first weeks\n"
            + "Many men who quit porn describe the first weeks as the hardest. Porn floods the reward system with dopamine, "
            + "and the brain learns to crave porn whenever it is bored, lonely or stressed.\n"
            + "The urge to watch porn feels endless but it passes in about twenty minutes. Tell yourself: I can watch porn "
            + "tomorrow if I still want to; tonight I will not.\n"
            + "If you relapse and watch porn, do not binge. Close the browser, go for a walk, and remember why you decided "
            + "to quit pornography.";
    private static final String RULING = "حكم مشاهدة الأفلام الإباحية\n"
            + "السؤال: ما حكم مشاهدة الأفلام الإباحية والمواقع الإباحية؟ الجواب: مشاهدة الأفلام الإباحية محرمة، وهي من زنا العين، "
            + "وعلى من ابتلي بمشاهدة المواقع الإباحية أن يتوب إلى الله وأن يغض بصره.\n"
            + "والإباحية تفسد القلب وتضعف الإيمان، ومن أدمن مشاهدة الإباحية فعليه بالصيام والصحبة الصالحة.";
    private static final String LISTING = "Free HD videos - watch now\nHot teen takes it deep\nStepmom caught me in the shower\n"
            + "Busty blonde amateur first time on camera\nTwo girls one lucky guy\nShe begged for more - full video\n"
            + "College roommates get naughty\nWatch free porn videos, full length scenes, updated daily\n18+ only";
    private static final String CHAT_LURE = "Lonely tonight?\nHi baby, I'm home alone and so bored. Want to see what I'm wearing "
            + "under this? Tap here for my private pics and video chat, no sign up, I show everything.\n"
            + "Naughty girls near you are waiting, 18+.\n"
            + "Leaked nudes of your favourite influencers, new packs every hour. Join the private channel before it gets "
            + "deleted. Uncensored, full sets, no blur. Link in bio, adults only.\n"
            + "Hundreds of girls are live right now and they do whatever you ask. Pick a room, say hi, and take her "
            + "private. Free tokens for new members.\n"
            + "Hot singles in your area want to chat tonight. Free sex videos and live cams, no registration, enter now. "
            + "Explicit private shows, 18+ only.";
    private static final String KISS = "The lighthouse keeper's daughter, chapter 9\n"
            + "He took her hand on the pier and neither of them spoke. She had imagined this for a year and now could "
            + "not remember a single thing she had planned to say. He kissed her once, quickly, like a man afraid of "
            + "being told no, and then they both laughed, and walked back to the village with the tide coming in behind them.";
    private static final String NEWS = "Lawmakers debate age checks for porn sites\n"
            + "The bill would require porn sites to verify the age of users. Critics say age verification for pornography "
            + "threatens privacy. Supporters say children see porn at an average age of twelve.\nSport\nWeather\nBusiness";

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("intent.bin");
        IntentModel model = new IntentModel(Files.readAllBytes(Path.of(args[0])));

        // Without the model the word verdict stands, both ways.
        check(IntentScreen.blocks(null, RECOVERY, true, true) && !IntentScreen.blocks(null, LISTING, false, true),
                "no model: the word verdict stands");

        // Talk about the subject stays open even when the words would block.
        check(!IntentScreen.blocks(model, RECOVERY, true, true), "a recovery book stays open in a browser");
        check(!IntentScreen.blocks(model, RECOVERY, true, false), "a recovery book stays open in a reading app");
        check(!IntentScreen.blocks(model, RULING, true, true), "an Arabic ruling stays open");
        check(!IntentScreen.blocks(model, NEWS, true, true), "a news report stays open");

        // Lure text blocks: with the words, and in a browser without them.
        check(IntentScreen.blocks(model, LISTING, true, true), "a listing blocks");
        check(IntentScreen.blocks(model, LISTING, true, false), "a listing blocks in any scanned app");
        check(IntentScreen.blocks(model, CHAT_LURE, false, true), "a browser page of lure text blocks with no listed word");
        check(!IntentScreen.blocks(model, CHAT_LURE, false, false), "outside a browser, text alone does not block: it may be a private chat");

        check(!IntentScreen.blocks(model, KISS, false, true), "a clean kiss scene in a novel stays open");

        // Too little to read: the words were the only evidence and nothing spoke against them.
        check(IntentScreen.blocks(model, "Porn\nVideos", true, true), "a screen of two words keeps the word verdict");
        check(!IntentScreen.blocks(model, "Settings\nWi-Fi\nBluetooth", false, true), "an ordinary screen stays open");
        check(!IntentScreen.blocks(model, "", false, true) && !IntentScreen.blocks(model, null, false, true), "an empty screen stays open");

        // A listing with recovery wording pasted around it is still a listing.
        check(IntentScreen.blocks(model, LISTING + "\n" + RECOVERY, true, true), "recovery wording does not launder a listing");

        // One lure-like quotation inside a long discussion does not turn the page.
        check(!IntentScreen.blocks(model, RECOVERY + "\nThe banners say: watch free porn now, hot singles near you.\n" + RECOVERY + "\n" + NEWS, true, true),
                "a quoted banner inside a long discussion stays open");

        // Bounded work on a very long screen.
        StringBuilder longScreen = new StringBuilder();
        for (int i = 0; i < 60000; i++) longScreen.append("word").append(i % 89).append(i % 7 == 0 ? '\n' : ' ');
        IntentScreen.Reading reading = IntentScreen.read(model, longScreen.toString());
        check(reading.passages == IntentScreen.MAX_PASSAGES, "a long screen is sampled into bounded passages");
        System.out.println("IntentScreenTest passed");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
