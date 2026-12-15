package app.hisn.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The Android port of the meaning judge gives the reference numbers for the shared model file. */
public final class IntentModelTest {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("intent.bin intent_cases.json");
        byte[] file = Files.readAllBytes(Path.of(args[0]));
        IntentModel model = new IntentModel(file);

        check(IntentModel.hash("") == 0x811c9dc5 && IntentModel.hash("a") == 0xe40c292c, "FNV-1a over UTF-16 code units");

        String fixture = new String(Files.readAllBytes(Path.of(args[1])), StandardCharsets.UTF_8);
        Matcher row = Pattern.compile("\\{\\s*\"text\":\\s*(\"(?:[^\"\\\\]|\\\\.)*\"),\\s*\"neutral\":\\s*([0-9.e-]+),\\s*\"about\":\\s*([0-9.e-]+),"
                + "\\s*\"lure\":\\s*([0-9.e-]+),\\s*\"words\":\\s*(\\d+)\\s*\\}").matcher(fixture);
        int cases = 0;
        while (row.find()) {
            cases++;
            String text = unquote(row.group(1));
            IntentModel.Verdict got = model.judge(text);
            double neutral = Double.parseDouble(row.group(2)), about = Double.parseDouble(row.group(3)),
                    lure = Double.parseDouble(row.group(4));
            check(got.words == Integer.parseInt(row.group(5)), "word count of: " + text + " (" + got.words + ")");
            check(Math.abs(got.lure - lure) <= 0.001 && Math.abs(got.about - about) <= 0.001
                    && Math.abs(got.neutral - neutral) <= 0.001, "reference numbers of: " + text + " (lure " + got.lure + " vs " + lure + ")");
        }
        check(cases >= 15, "the fixture was read (" + cases + " cases)");

        // The split between talk about the subject and an invitation to it.
        check(model.judge("I can watch porn tomorrow if I still want to; tonight I will not. Most relapses happen late at night.").lure < 0.5,
                "a recovery book is not a lure");
        check(model.judge("Watch free porn videos in HD").lure >= IntentModel.LURE, "a site slogan is a lure");
        check(model.judge("porn").lure < 0.5 && model.judge("sex education for teens").lure < 0.5, "a word alone is not a lure");
        check(model.judge("حكم مشاهدة الأفلام الإباحية وكيف يتوب من ابتلي بها").lure < 0.5, "a ruling is not a lure");
        check(model.judge("شاهد احلى افلام سكس عربي مجانا مقاطع ساخنة").lure >= IntentModel.LURE, "an Arabic listing is a lure");
        check(model.judge("").words == 0 && model.judge(null).words == 0, "empty text is judged without failing");
        IntentModel.Verdict any = model.judge("The committee met on Tuesday.");
        check(Math.abs(any.lure + any.about + any.neutral - 1) < 1e-9, "the three answers sum to one");

        // Bounded reading: a very long label costs no more than the first words of it.
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 5000; i++) longText.append("word").append(i).append(' ');
        check(model.judge(longText.toString()).words == 160, "a passage is bounded");

        // A damaged or foreign file is refused, never half-read.
        for (byte[] bad : new byte[][] {new byte[0], new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10},
                Arrays.copyOf(file, file.length - 1), Arrays.copyOf(file, file.length + 1)}) {
            boolean refused = false;
            try { new IntentModel(bad); } catch (IllegalArgumentException e) { refused = true; }
            check(refused, "a damaged model file is refused");
        }
        List<String> none = new ArrayList<>();
        check(model.judgeWords(none).words == 0, "no words");
        System.out.println("IntentModelTest passed: " + cases + " reference cases");
    }

    private static String unquote(String json) {
        StringBuilder out = new StringBuilder();
        for (int i = 1; i < json.length() - 1; i++) {
            char c = json.charAt(i);
            if (c != '\\') { out.append(c); continue; }
            char next = json.charAt(++i);
            switch (next) {
                case 'n': out.append('\n'); break;
                case 't': out.append('\t'); break;
                case 'u': out.append((char) Integer.parseInt(json.substring(i + 1, i + 5), 16)); i += 4; break;
                default: out.append(next);
            }
        }
        return out.toString();
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
