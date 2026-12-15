package app.hisn.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The final answer for one screen of text: the word policy's verdict and the meaning judge's
 * reading of the same screen, combined. The Android twin of {@code judgePage} and
 * {@code decideText} in {@code extension/lib/intent.js}; keep the numbers the same.
 *
 * <ul>
 * <li>A screen the words would block stays open when the judge reads it as talk ABOUT the
 *     subject (a recovery book, a ruling, a news report) and none of it as lure.</li>
 * <li>A browser page whose text is lure text blocks with no listed word on it: an erotic story,
 *     a "come chat with me" page.</li>
 * <li>A screen the judge does not read as a discussion (a few words, an unfamiliar language)
 *     keeps the word verdict: the words were the evidence and nothing spoke against them.</li>
 * </ul>
 * Stateless. It reads the sample it is handed and keeps nothing.
 */
public final class IntentScreen {
    private IntentScreen() { }

    /** Words in one passage; a listing shows a dozen short titles in this space. */
    static final int PASSAGE_WORDS = 60;
    /** Passages judged per screen; a longer sample is read evenly, start to end. */
    static final int MAX_PASSAGES = 240;
    /** A long label is prose and ends its passage; short labels keep gathering. */
    static final int PROSE_LINE_WORDS = 25;
    /** Share of the words in passages read as discussion that marks the screen as one. */
    static final double ABOUT_SHARE = 0.3;
    /** One passage alone decides a short screen only when it is this sure. */
    static final double SURE_LURE = 0.93;
    /** A passage shorter than this is not counted as lure beside other passages. */
    static final int MIN_LURE_WORDS = 8;
    /** Lure share that, beside the words, keeps a block on a screen that also discusses the subject. */
    static final double WORDS_LURE_SHARE = 0.1;
    /** Lure share that keeps a block beside the words even from a single passage. */
    static final double WORDS_LURE_QUARTER = 0.25;
    /** Fewer words than this cannot be placed; the word verdict stands. */
    static final int PLACEABLE_WORDS = 30;

    /** What the judge read on one screen. */
    public static final class Reading {
        public final int words, passages, lurePassages, surePassages;
        public final double share, aboutShare;
        Reading(int words, int passages, int lurePassages, int surePassages, double share, double aboutShare) {
            this.words = words; this.passages = passages; this.lurePassages = lurePassages;
            this.surePassages = surePassages;
            this.share = share; this.aboutShare = aboutShare;
        }
        /** The screen's own text is lure text: a real share of it, not one line. Two lure passages
         * agree with each other; one passage alone (a short screen) must leave no doubt. */
        public boolean lure() {
            return (share >= 0.35 && (lurePassages >= 2 || (surePassages >= 1 && words <= PASSAGE_WORDS * 2)))
                    || (lurePassages >= 8 && share >= 0.2);
        }
        /** The screen discusses the subject. */
        public boolean discussed() { return words >= PLACEABLE_WORDS && aboutShare >= ABOUT_SHARE; }
    }

    /** Read a screen sample: one visible label per line. */
    public static Reading read(IntentModel model, String sample) {
        List<List<String>> passages = passages(model, sample);
        int words = 0, lureWords = 0, aboutWords = 0, lurePassages = 0, surePassages = 0;
        for (List<String> passage : passages) {
            IntentModel.Verdict verdict = model.judgeWords(passage);
            words += passage.size();
            // A leftover scrap of a few words is too little to call; it counts only when it is
            // all the screen says.
            if (verdict.lure >= IntentModel.LURE && (passage.size() >= MIN_LURE_WORDS || passages.size() == 1)) {
                lureWords += passage.size();
                lurePassages++;
                if (verdict.lure >= SURE_LURE) surePassages++;
            }
            else if (verdict.about >= 0.5) aboutWords += passage.size();
        }
        return new Reading(words, passages.size(), lurePassages, surePassages,
                words == 0 ? 0 : (double) lureWords / words, words == 0 ? 0 : (double) aboutWords / words);
    }

    static List<List<String>> passages(IntentModel model, String sample) {
        List<List<String>> out = new ArrayList<>();
        if (sample == null || sample.isEmpty()) return out;
        List<String> current = new ArrayList<>();
        int start = 0, length = sample.length();
        while (start <= length) {
            int end = sample.indexOf('\n', start);
            if (end < 0) end = length;
            if (end > start) {
                // One label at a time: IntentModel bounds how much of a single label it reads.
                String line = sample.substring(start, end);
                List<String> found = model.words(line);
                // A long label is prose. It starts its own passage, so the labels gathered before
                // it (a listing, a menu) are judged as what they are.
                boolean prose = found.size() >= PROSE_LINE_WORDS;
                if (prose && current.size() >= MIN_LURE_WORDS) { out.add(current); current = new ArrayList<>(); }
                for (String word : found) {
                    current.add(word);
                    if (current.size() >= PASSAGE_WORDS) { out.add(current); current = new ArrayList<>(); }
                }
                if (prose && !current.isEmpty()) { out.add(current); current = new ArrayList<>(); }
            }
            start = end + 1;
        }
        if (!current.isEmpty()) out.add(current);
        if (out.size() <= MAX_PASSAGES) return out;
        List<List<String>> sampled = new ArrayList<>(MAX_PASSAGES);
        for (int i = 0; i < MAX_PASSAGES; i++) sampled.add(out.get((int) ((long) i * out.size() / MAX_PASSAGES)));
        return sampled;
    }

    /**
     * @param wordsBlock the word policy's verdict for this screen
     * @param page       the screen is a web browser's page, where lure text blocks without a word
     * @return whether the screen blocks
     */
    public static boolean blocks(IntentModel model, String sample, boolean wordsBlock, boolean page) {
        if (model == null) return wordsBlock;
        if (!page && !wordsBlock) return false;
        Reading reading = read(model, sample);
        if (page && reading.lure()) return true;
        if (!wordsBlock) return false;
        // Lure text beside the words settles it: two passages, or a quarter of what the screen
        // says. Recovery wording pasted around a listing does not make it a discussion.
        if ((reading.lurePassages >= 2 && reading.share >= WORDS_LURE_SHARE) || reading.share >= WORDS_LURE_QUARTER) return true;
        // The one way out: the screen reads as a discussion of the subject.
        return !reading.discussed();
    }
}
