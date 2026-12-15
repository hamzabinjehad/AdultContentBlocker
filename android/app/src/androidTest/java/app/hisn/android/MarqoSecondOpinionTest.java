package app.hisn.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Marqo, the second opinion on frames N017 finds borderline, loads from the APK (its digest is
 * checked), scores a frame within 0..1, and leaves ordinary screens alone. Logs how long it takes
 * on this device. No adult pictures are used. */
@RunWith(AndroidJUnit4.class)
public final class MarqoSecondOpinionTest {
    @Test public void marqoLoadsScoresAndIsTimed() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountDownLatch loaded = new CountDownLatch(1);
        AtomicReference<TfliteClassifier> holder = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                holder.set(new TfliteClassifier(context, value -> loaded.countDown())));
        assertTrue(loaded.await(60, TimeUnit.SECONDS));
        TfliteClassifier classifier = holder.get();
        try {
            assertEquals("tflite-cpu-n017", classifier.actualBackend());
            Method marqo = TfliteClassifier.class.getDeclaredMethod("marqoScore", int[].class, int.class, int.class);
            marqo.setAccessible(true);
            for (int[] size : new int[][] {{1080, 2400}, {384, 384}, {720, 405}}) {
                int[] pixels = screen(size[0], size[1]);
                long at = System.nanoTime();
                float score = (float) marqo.invoke(classifier, pixels, size[0], size[1]);
                long firstMs = (System.nanoTime() - at) / 1_000_000;
                at = System.nanoTime();
                float again = (float) marqo.invoke(classifier, pixels, size[0], size[1]);
                long ms = (System.nanoTime() - at) / 1_000_000;
                Log.i("MarqoSecondOpinionTest", size[0] + "x" + size[1] + ": marqo " + score + ", first " + firstMs
                        + " ms, then " + ms + " ms");
                assertTrue("score in 0..1: " + score, score >= 0 && score <= 1);
                assertEquals(score, again, 1e-5);
                assertTrue("an ordinary screen is not NSFW: " + score, score < TfliteClassifier.MARQO_NSFW);
            }
        } finally {
            classifier.close();
        }
    }

    /** A drawn app screen: a bar, text-like lines and a coloured card. */
    private static int[] screen(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.rgb(240, 240, 240));
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        paint.setColor(Color.rgb(30, 90, 160));
        canvas.drawRect(0, 0, width, height / 10f, paint);
        paint.setColor(Color.DKGRAY);
        for (int y = height / 5; y < height; y += height / 12) canvas.drawRect(width / 12f, y, width * 0.8f, y + 3, paint);
        paint.setColor(Color.rgb(60, 160, 90));
        canvas.drawRoundRect(width / 8f, height / 2f, width * 7 / 8f, height * 0.75f, 8, 8, paint);
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        return pixels;
    }
}
