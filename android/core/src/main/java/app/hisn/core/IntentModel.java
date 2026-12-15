package app.hisn.core;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Meaning, not words: does a passage invite the reader into adult content, or only talk
 * about it?
 *
 * {@link AdultTextPolicy} counts words, so "I can watch porn tomorrow if I still want to;
 * tonight I will not" (a recovery book) and "Watch porn free tonight" look alike to it, and
 * an erotic story with no listed word is invisible. This is the judge that can tell: it
 * reads a passage as a whole and answers lure (the text is adult content or invites to it),
 * about (it discusses the subject: recovery, rulings, health, news) or neutral. Only a lure
 * may block.
 *
 * The Android port of {@code extension/lib/intent.js}. Both read the same model file and
 * must give the same numbers; {@code intent_cases.json} is the fixture both suites assert.
 * Plain Java: a table lookup per word and one small matrix product, no ML runtime.
 * Immutable after construction; it never stores, logs or sends the text it reads.
 */
public final class IntentModel {
    /** The three answers of one passage; they sum to 1. */
    public static final class Verdict {
        public final double neutral, about, lure;
        public final int words;
        Verdict(double neutral, double about, double lure, int words) {
            this.neutral = neutral; this.about = about; this.lure = lure; this.words = words;
        }
    }

    /** A passage this sure is a lure; the same line the browser extension draws. */
    public static final double LURE = 0.8;

    private final int dim, vocabCount, grams, pairs, hidden, maxWords, maxWordLength, gramMin, gramMax;
    private final double unitScale, pairScale;
    private final Map<String, Integer> vocab;
    private final byte[] units, pairTable;
    private final float[] hiddenWeight, hiddenBias, outWeight, outBias;
    public final String version;

    /** Read the HINT1 model file. Any layout other than the expected one is refused. */
    public IntentModel(byte[] file) {
        if (file == null || file.length < 9 || file[0] != 'H' || file[1] != 'I' || file[2] != 'N'
                || file[3] != 'T' || file[4] != '1') throw new IllegalArgumentException("Not an intent model");
        ByteBuffer in = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        in.position(5);
        int headerLength = in.getInt();
        if (headerLength <= 0 || headerLength > 4096 || headerLength > in.remaining()) {
            throw new IllegalArgumentException("Bad intent model header");
        }
        String header = new String(file, in.position(), headerLength, StandardCharsets.UTF_8);
        in.position(in.position() + headerLength);
        dim = (int) number(header, "dim");
        vocabCount = (int) number(header, "vocab");
        grams = (int) number(header, "grams");
        pairs = (int) number(header, "pairs");
        hidden = (int) number(header, "hidden");
        maxWords = (int) number(header, "maxWords");
        maxWordLength = (int) number(header, "maxWordLength");
        gramMin = (int) number(header, "gramMin");
        gramMax = (int) number(header, "gramMax");
        unitScale = number(header, "unitScale");
        pairScale = number(header, "pairScale");
        version = text(header, "version");
        int vocabBytes = (int) number(header, "vocabBytes");
        if ((int) number(header, "classes") != 3 || dim <= 0 || dim > 512 || hidden <= 0 || hidden > 1024
                || vocabCount <= 0 || grams <= 0 || pairs <= 0 || gramMin < 1 || gramMax < gramMin
                || vocabBytes <= 0 || vocabBytes > in.remaining()) {
            throw new IllegalArgumentException("Bad intent model header");
        }
        long expected = (long) vocabBytes + ((long) vocabCount + grams) * dim + (long) pairs * dim
                + 4L * ((long) hidden * 2 * dim + hidden + 3L * hidden + 3);
        if (expected != in.remaining()) throw new IllegalArgumentException("Intent model size mismatch");
        String[] words = new String(file, in.position(), vocabBytes, StandardCharsets.UTF_8).split("\n", -1);
        if (words.length != vocabCount) throw new IllegalArgumentException("Bad intent vocabulary");
        in.position(in.position() + vocabBytes);
        vocab = new HashMap<>(vocabCount * 2);
        for (int i = 0; i < words.length; i++) vocab.put(words[i], i);
        units = new byte[(vocabCount + grams) * dim];
        in.get(units);
        pairTable = new byte[pairs * dim];
        in.get(pairTable);
        hiddenWeight = floats(in, hidden * 2 * dim);
        hiddenBias = floats(in, hidden);
        outWeight = floats(in, 3 * hidden);
        outBias = floats(in, 3);
    }

    private static float[] floats(ByteBuffer in, int count) {
        float[] out = new float[count];
        for (int i = 0; i < count; i++) out[i] = in.getFloat();
        return out;
    }

    /** One number of the flat JSON header; the header has no nesting and no escapes in keys. */
    private static double number(String header, String key) {
        String value = raw(header, key);
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad intent model header: " + key);
        }
    }

    private static String text(String header, String key) {
        String value = raw(header, key);
        return value.length() >= 2 && value.charAt(0) == '"' ? value.substring(1, value.length() - 1) : value;
    }

    private static String raw(String header, String key) {
        String mark = "\"" + key + "\":";
        int at = header.indexOf(mark);
        if (at < 0) throw new IllegalArgumentException("Bad intent model header: " + key);
        int from = at + mark.length();
        while (from < header.length() && header.charAt(from) == ' ') from++;
        int to = from;
        if (to < header.length() && header.charAt(to) == '"') {
            to = header.indexOf('"', from + 1) + 1;
            if (to <= 0) throw new IllegalArgumentException("Bad intent model header: " + key);
        } else {
            while (to < header.length() && header.charAt(to) != ',' && header.charAt(to) != '}') to++;
        }
        return header.substring(from, to).trim();
    }

    /** FNV-1a over UTF-16 code units; the same hash as intent.js. */
    static int hash(CharSequence text) {
        int h = 0x811c9dc5;
        for (int i = 0; i < text.length(); i++) h = (h ^ text.charAt(i)) * 16777619;
        return h;
    }

    /** Words as the model reads them: canonical, split on non-letters, long words cut. */
    List<String> words(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String canonical = TextFolding.quickCanonical(text);
        if (canonical == null) canonical = AdultTextPolicy.canonicalSlow(text);
        int start = 0, length = canonical.length();
        while (start < length && out.size() < maxWords) {
            int end = canonical.indexOf(' ', start);
            if (end < 0) end = length;
            if (end > start) {
                String word = canonical.substring(start, end);
                if (word.codePointCount(0, word.length()) > maxWordLength) {
                    word = word.substring(0, word.offsetByCodePoints(0, maxWordLength));
                }
                out.add(word);
            }
            start = end + 1;
        }
        return out;
    }

    /** Judge one passage. */
    public Verdict judge(String text) { return judgeWords(words(text)); }

    Verdict judgeWords(List<String> words) {
        double[] input = new double[2 * dim];
        int count = 0;
        StringBuilder marked = new StringBuilder(40);
        for (String word : words) {
            Integer own = vocab.get(word);
            if (own != null) { addRow(units, own, input, 0); count++; }
            marked.setLength(0);
            marked.append('<').append(word).append('>');
            int points = marked.codePointCount(0, marked.length());
            for (int n = gramMin; n <= gramMax; n++) {
                for (int a = 0; a + n <= points; a++) {
                    int from = marked.offsetByCodePoints(0, a);
                    int to = marked.offsetByCodePoints(from, n);
                    int row = vocabCount + (int) ((hash(marked.subSequence(from, to)) & 0xffffffffL) % grams);
                    addRow(units, row, input, 0);
                    count++;
                }
            }
        }
        // An empty passage reads the padding row, as in training.
        if (count == 0) { addRow(units, vocabCount, input, 0); count = 1; }
        double unit = unitScale / count;
        for (int d = 0; d < dim; d++) input[d] *= unit;
        int pairCount = 0;
        for (int i = 0; i + 1 < words.size(); i++) {
            int row = (int) ((hash(words.get(i) + " " + words.get(i + 1)) & 0xffffffffL) % pairs);
            addRow(pairTable, row, input, dim);
            pairCount++;
        }
        if (pairCount == 0) { addRow(pairTable, 0, input, dim); pairCount = 1; }
        double pair = pairScale / pairCount;
        for (int d = 0; d < dim; d++) input[dim + d] *= pair;

        int width = 2 * dim;
        double l0 = outBias[0], l1 = outBias[1], l2 = outBias[2];
        for (int h = 0; h < hidden; h++) {
            double sum = hiddenBias[h];
            int base = h * width;
            for (int d = 0; d < width; d++) sum += hiddenWeight[base + d] * input[d];
            if (sum <= 0) continue;
            l0 += outWeight[h] * sum;
            l1 += outWeight[hidden + h] * sum;
            l2 += outWeight[2 * hidden + h] * sum;
        }
        double top = Math.max(l0, Math.max(l1, l2));
        double e0 = Math.exp(l0 - top), e1 = Math.exp(l1 - top), e2 = Math.exp(l2 - top), total = e0 + e1 + e2;
        return new Verdict(e0 / total, e1 / total, e2 / total, words.size());
    }

    private void addRow(byte[] table, int row, double[] input, int offset) {
        int base = row * dim;
        for (int d = 0; d < dim; d++) input[offset + d] += table[base + d];
    }
}
