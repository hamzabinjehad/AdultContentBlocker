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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** The adult check loads N017 on the phone, answers ordinary frames with allow, and people blur
 * still gets NSFWJS's clothes scores. No adult pictures are used. */
@RunWith(AndroidJUnit4.class)
public final class NativeN017Test {
    @Test public void n017LoadsAndAllowsOrdinaryFrames() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        AtomicReference<String> state = new AtomicReference<>();
        CountDownLatch loaded = new CountDownLatch(1);
        AtomicReference<TfliteClassifier> holder = new AtomicReference<>();
        long start = System.nanoTime();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                holder.set(new TfliteClassifier(context, value -> { state.set(value); loaded.countDown(); })));
        assertTrue(loaded.await(60, TimeUnit.SECONDS));
        long loadMs = (System.nanoTime() - start) / 1_000_000;
        TfliteClassifier classifier = holder.get();
        try {
            assertEquals("ready", state.get());
            assertEquals("tflite-cpu-n017", classifier.actualBackend());
            for (Bitmap frame : new Bitmap[] {plain(224, 224), screen(101, 224), screen(224, 120)}) {
                long at = System.nanoTime();
                VisualResult result = inspect(classifier, frame);
                Log.i("NativeN017Test", "load " + loadMs + " ms, verdict " + result.verdict + " in "
                        + (System.nanoTime() - at) / 1_000_000 + " ms for " + frame.getWidth() + "x" + frame.getHeight());
                assertEquals("allow", result.verdict);
            }
            // People blur: clothes are judged by NSFWJS, loaded on first use; a face box comes back.
            int[] pixels = new int[224 * 224];
            screen(224, 224).getPixels(pixels, 0, 224, 0, 0, 224, 224);
            CountDownLatch done = new CountDownLatch(1);
            AtomicReference<VisualResult> people = new AtomicReference<>();
            classifier.people(pixels, 224, 224, new float[] {0.4f, 0.2f, 0.2f, 0.2f}, value -> { people.set(value); done.countDown(); });
            assertTrue(done.await(60, TimeUnit.SECONDS));
            assertNotNull(people.get());
            Log.i("NativeN017Test", "people boxes " + java.util.Arrays.toString(people.get().blurBoxes));
        } finally {
            classifier.close();
        }
    }

    private static VisualResult inspect(TfliteClassifier classifier, Bitmap frame) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<VisualResult> result = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                classifier.inspect(frame, value -> { result.set(value); done.countDown(); }));
        assertTrue(done.await(30, TimeUnit.SECONDS));
        return result.get();
    }

    private static Bitmap plain(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.rgb(240, 240, 240));
        return bitmap;
    }

    /** A drawn app screen: a bar, text-like lines and a coloured card. */
    private static Bitmap screen(int width, int height) {
        Bitmap bitmap = plain(width, height);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        paint.setColor(Color.rgb(30, 90, 160));
        canvas.drawRect(0, 0, width, height / 10f, paint);
        paint.setColor(Color.DKGRAY);
        for (int y = height / 5; y < height; y += height / 12) canvas.drawRect(width / 12f, y, width * 0.8f, y + 3, paint);
        paint.setColor(Color.rgb(60, 160, 90));
        canvas.drawRoundRect(width / 8f, height / 2f, width * 7 / 8f, height * 0.75f, 8, 8, paint);
        return bitmap;
    }
}
