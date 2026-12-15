package app.hisn.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Times the native face stages (BlazeFace, FaceRes) on photos copied (run-as) into the app's private
 * files folder under faces/, at the 384 px people frame the guard uses. Skipped without photos.
 * Logs under the tag FaceSpeed; the photos never leave the device and nothing is kept. */
@RunWith(AndroidJUnit4.class)
public final class FaceSpeedTest {
    private static final String TAG = "FaceSpeed";
    private static final int EDGE = 384, ROUNDS = 3;

    @Test public void timeFaceStages() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File folder = new File(context.getFilesDir(), "faces");
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".jpg") || name.endsWith(".png"));
        Assume.assumeTrue("no photos in " + folder, files != null && files.length > 0);
        Arrays.sort(files);
        List<int[]> frames = new ArrayList<>();
        List<int[]> sizes = new ArrayList<>();
        for (File file : files) {
            Bitmap decoded = BitmapFactory.decodeFile(file.getPath());
            if (decoded == null) continue;
            float k = Math.min(1f, EDGE / (float) Math.max(decoded.getWidth(), decoded.getHeight()));
            Bitmap scaled = Bitmap.createScaledBitmap(decoded, Math.max(1, Math.round(decoded.getWidth() * k)),
                    Math.max(1, Math.round(decoded.getHeight() * k)), true);
            int[] pixels = new int[scaled.getWidth() * scaled.getHeight()];
            scaled.getPixels(pixels, 0, scaled.getWidth(), 0, 0, scaled.getWidth(), scaled.getHeight());
            frames.add(pixels);
            sizes.add(new int[] {scaled.getWidth(), scaled.getHeight()});
        }
        Bundle args = InstrumentationRegistry.getArguments();
        boolean closer = "true".equals(args.getString("closer"));
        long loadStart = System.nanoTime();
        try (NativeFaceDetector detector = new NativeFaceDetector(context);
             FaceresClassifier faceres = new FaceresClassifier(context)) {
            Log.i(TAG, "load ms " + (System.nanoTime() - loadStart) / 1_000_000);
            // One warm-up pass, then timed rounds.
            for (int i = 0; i < Math.min(5, frames.size()); i++) detector.detect(frames.get(i), sizes.get(i)[0], sizes.get(i)[1], closer);
            long detectNs = 0, faceresNs = 0;
            int detectRuns = 0, faceRuns = 0, faceCount = 0;
            StringBuilder scores = new StringBuilder();
            for (int round = 0; round < ROUNDS; round++) {
                for (int i = 0; i < frames.size(); i++) {
                    int w = sizes.get(i)[0], h = sizes.get(i)[1];
                    long t = System.nanoTime();
                    float[] boxes = detector.detect(frames.get(i), w, h, closer);
                    detectNs += System.nanoTime() - t;
                    detectRuns++;
                    for (int b = 0; b + 3 < boxes.length; b += 4) {
                        long f = System.nanoTime();
                        float male = faceres.maleProbability(frames.get(i), w, h, boxes[b], boxes[b + 1], boxes[b + 2], boxes[b + 3]);
                        faceresNs += System.nanoTime() - f;
                        faceRuns++;
                        if (round == 0) {
                            faceCount++;
                            scores.append(files[i].getName()).append('=').append(Math.round(male * 1000) / 1000f).append(' ');
                        }
                    }
                }
            }
            Log.i(TAG, "closer " + closer + " photos " + frames.size() + " faces " + faceCount);
            Log.i(TAG, "detect ms/frame " + String.format(java.util.Locale.ROOT, "%.2f", detectNs / 1e6 / detectRuns));
            Log.i(TAG, "faceres ms/face " + String.format(java.util.Locale.ROOT, "%.2f", faceRuns == 0 ? 0 : faceresNs / 1e6 / faceRuns));
            // Scores in chunks, for checking that a speed change leaves verdicts alone.
            String all = scores.toString();
            for (int at = 0; at < all.length(); at += 3000) Log.i(TAG, "scores " + all.substring(at, Math.min(all.length(), at + 3000)));
        }
    }
}
