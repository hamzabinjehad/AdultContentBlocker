package app.hisn.android;

import app.hisn.core.PeopleRegions;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Native adult-picture check: Wingman Jr.'s N017 (MobileNetV4, Apache-2.0), the same model and
 * the same 0.834 bar as the browser extension (extension/visual/decisions.js n017Decision),
 * converted to TFLite in half precision by android/visual-eval/convert-n017.py (scores match the
 * extension's copy within 0.001). The picture is fitted, shape kept, on mid grey with ImageNet
 * colour scaling, the way Wingman prepares it, so the stretched-screen false alarms of the older
 * model do not arise.
 *
 * <p>The older NSFWJS MobileNetV2 below stays for two jobs only: judging clothes under a face for
 * people blur ({@link #people}), loaded the first time that is asked for, and the adult check
 * itself on a phone where N017 cannot load.</p>
 *
 * <p>NSFWJS notes:
 * <p>The model is derived from the same pinned weights as the WebView engine and uses the same
 * 0.70/0.85 Porn/Hentai thresholds and the same centred near-miss second look. Preprocessing is NSFWJS's own bilinear 224×224 with
 * alignCorners and 0..1 normalization. A tall or wide screen is stretched by that resize, so a block
 * must also be supported by a second view of the same region that keeps its shape. The interpreter and preprocessing run on one worker; the
 * callback returns to the main thread. No pixels are retained after the frame is processed.</p>
 */
final class TfliteClassifier implements VisualRuntime {
    static final int SIZE = 224;
    /** Scores this far over the block threshold act without a second capture. */
    static final float STRONG = 0.90f, STRONG_SUM = 0.95f;
    /** region.js NEAR_PORN/NEAR_HENTAI, NEAR_SUM and CROP_FRACTION. */
    static final float NEAR = 0.45f, NEAR_SUM = 0.60f, CROP_FRACTION = 0.68f;
    /** region.js AGREE_SUM: Porn + Hentai the shape-keeping view needs before a block stands. */
    static final float AGREE_SUM = 0.30f;
    static final String MODEL_SHA256 = "01215075f6e759bac8931310ed95665295bd662eff547f27a33982bcf2cb4d46";
    static final String N017_ASSET = "n017_f16.tflite";
    static final String N017_SHA256 = "c970e3bf33d4332f28185ba980ac697f48c64476766ce7c5717c6ef73b072731";
    /** decisions.js N017_THRESHOLDS: normal is Wingman's neutral point; NEAR (the strict point)
     * earns a second, centred look; STRONG acts without a second capture. */
    static final float N017_BLOCK = 0.834f, N017_NEAR = 0.5341f, N017_STRONG = 0.95f;
    private static final float[] N017_MEAN = {0.485f, 0.456f, 0.406f}, N017_STD = {0.229f, 0.224f, 0.225f};
    /** Marqo's NSFW model, the second opinion on borderline frames (decisions.js MARQO_SECOND_OPINION):
     * asked only when N017 scores at least MARQO_FLOOR without blocking, and it blocks at MARQO_NSFW.
     * Made by android/visual-eval/convert-marqo.py; input 384x384 RGB 0..255, centre square. */
    static final String MARQO_ASSET = "marqo_f16.tflite";
    static final String MARQO_SHA256 = "811fe48148c87899902bbdfd8d0f1140f7856bc72dfae8d6fd582a0bd7675440";
    static final float MARQO_FLOOR = 0.3f, MARQO_NSFW = 0.5f;
    static final int MARQO_SIZE = 384;
    private static final String BACKEND = "tflite-cpu";
    /** Tiles: a tall (or wide) screen is also judged as squares along its long side, each one the
     * full width, so a photo inside a feed reaches the model at a third of the input instead of a
     * sliver. Neighbouring tiles overlap by at least {@link #TILE_OVERLAP} of a side. */
    static final float TILE_OVERLAP = 0.4f;
    /** A screen closer to square than this is seen well enough whole. */
    static final float TILE_MIN_ASPECT = 1.15f;
    /** The last frame's scores, for the debug status page; numbers only, never pixels. */
    static volatile String lastScores = "";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "hisn-tflite");
        thread.setDaemon(true);
        return thread;
    });
    private final Context context;
    private final Consumer<String> loaded;
    /** One 224×224 float input buffer, reused on the single worker and zeroed after each frame. */
    private final ByteBuffer input = ByteBuffer.allocateDirect(SIZE * SIZE * 3 * 4).order(ByteOrder.nativeOrder());
    private final FloatBuffer inputFloats = input.asFloatBuffer();
    private final int[] sourceX = new int[SIZE];
    private final float[] fractionX = new float[SIZE];
    private static final float[] ZEROS = new float[SIZE * SIZE * 3];
    private final float[][] output = new float[1][5];
    private final float[][] n017Output = new float[1][1];
    private final float[][] marqoOutput = new float[1][1];
    /** Made the first time a frame needs Marqo; zeroed after each use. */
    private ByteBuffer marqoInput;
    private Interpreter marqo;
    private boolean marqoTried;
    /** N017 when it loaded; NSFWJS ({@link #interpreter}) is loaded only when needed. */
    private volatile Interpreter n017, interpreter;
    private volatile boolean ready, closed, nsfwTried;

    TfliteClassifier(Context context, Consumer<String> loaded) {
        this.context = context.getApplicationContext() == null ? context : context.getApplicationContext();
        this.loaded = loaded;
        worker.execute(this::load);
    }

    private void load() {
        try {
            n017 = open(N017_ASSET, N017_SHA256);
            if (closed) { n017.close(); n017 = null; return; }
        } catch (Throwable unavailable) {
            n017 = null;
        }
        // Without N017 the adult check falls back to NSFWJS, which must then load now.
        if (n017 == null) loadNsfw();
        ready = n017 != null || interpreter != null;
        final String state = ready ? "ready" : "unknown";
        main.post(() -> { if (!closed) loaded.accept(state); });
    }

    /** On the worker. Loads NSFWJS once; later calls do nothing. */
    private void loadNsfw() {
        if (nsfwTried || closed) return;
        nsfwTried = true;
        try {
            Interpreter created = open("nsfw_mobilenet_v2.tflite", MODEL_SHA256);
            if (closed) created.close(); else interpreter = created;
        } catch (Throwable unavailable) {
            interpreter = null;
        }
    }

    private Interpreter open(String asset, String digest) throws IOException {
        // Models are stored uncompressed, so mapping avoids a copy and lets the interpreter read
        // the weights from the APK page cache.
        ByteBuffer weights = map(asset);
        if (!digest.equals(sha256(weights))) throw new IOException("TFLite model digest mismatch: " + asset);
        weights.rewind();
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4);
        return new Interpreter(weights, options);
    }

    private ByteBuffer map(String asset) throws IOException {
        try (AssetFileDescriptor descriptor = context.getAssets().openFd(asset);
             FileInputStream stream = descriptor.createInputStream();
             FileChannel channel = stream.getChannel()) {
            MappedByteBuffer mapped = channel.map(FileChannel.MapMode.READ_ONLY,
                    descriptor.getStartOffset(), descriptor.getDeclaredLength());
            mapped.load();
            return mapped;
        } catch (IOException | RuntimeException unmappable) {
            // A compressed asset or an unusual storage backend cannot be mapped; read it instead.
            byte[] model = read(context.getAssets().open(asset));
            ByteBuffer copy = ByteBuffer.allocateDirect(model.length).order(ByteOrder.nativeOrder());
            copy.put(model);
            copy.rewind();
            return copy;
        }
    }

    @Override public void inspect(Bitmap frame, Consumer<VisualResult> result) {
        inspect(frame, null, result);
    }

    /** screen is the uncropped input when frame is a picture isolated by the guard. */
    void inspect(Bitmap frame, Bitmap screen, Consumer<VisualResult> result) {
        inspect(frame, screen, null, result);
    }

    /** tiled, when present, is the whole screen with its short edge at {@link #SIZE}: the source of
     * the square tiles a feed's pictures are judged in. */
    void inspect(Bitmap frame, Bitmap screen, Bitmap tiled, Consumer<VisualResult> result) {
        if (!ready || closed) { result.accept(new VisualResult("unknown", false)); return; }
        int width = frame.getWidth(), height = frame.getHeight();
        int[] source = pixels(frame);
        int[] context = screen == null ? null : pixels(screen);
        int screenWidth = screen == null ? 0 : screen.getWidth();
        int screenHeight = screen == null ? 0 : screen.getHeight();
        int[] tiles = tiled == null ? null : pixels(tiled);
        int tilesWidth = tiled == null ? 0 : tiled.getWidth(), tilesHeight = tiled == null ? 0 : tiled.getHeight();
        worker.execute(() -> {
            VisualResult value;
            try {
                value = n017 != null ? classifyN017(source, width, height, tiles, tilesWidth, tilesHeight)
                        : classify(source, width, height);
                if (n017 == null && context != null && "block".equals(value.verdict)) {
                    float[] surrounding = scores(context, screenWidth, screenHeight,
                            0, 0, screenWidth, screenHeight, false);
                    if (surrounding == null) value = new VisualResult("unknown", false);
                    else value = new VisualResult(surrounding[3] + surrounding[1] >= AGREE_SUM
                            ? "block" : "allow", false);
                }
            }
            catch (Throwable unavailable) { value = new VisualResult("unknown", false); }
            finally {
                Arrays.fill(source, 0);
                if (context != null) Arrays.fill(context, 0);
                if (tiles != null) Arrays.fill(tiles, 0);
                inputFloats.clear();
                inputFloats.put(ZEROS);
            }
            final VisualResult answer = value;
            main.post(() -> { if (!closed) result.accept(answer); });
        });
    }

    private static int[] pixels(Bitmap bitmap) {
        int width = bitmap.getWidth(), height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        return pixels;
    }

    /** The extension's rule (decisions.js n017Decision) on the whole frame, shape kept. A frame
     * between the strict and the normal bar gets one centred look; a block found that way is never
     * strong, so the guard waits for a second explicit capture before acting on it. */
    private VisualResult classifyN017(int[] source, int width, int height, int[] tiles, int tilesWidth,
            int tilesHeight) {
        StringBuilder scores = new StringBuilder();
        try {
            float full = n017Score(source, width, height, 0, 0, width, height);
            scores.append("full=").append(score(full));
            if (Float.isNaN(full)) return new VisualResult("unknown", false);
            if (full >= N017_BLOCK) return new VisualResult("block", false, full >= N017_STRONG);
            if (full >= N017_NEAR) {
                int cropWidth = Math.max(1, Math.round(width * CROP_FRACTION));
                int cropHeight = Math.max(1, Math.round(height * CROP_FRACTION));
                float crop = n017Score(source, width, height, (width - cropWidth) / 2, (height - cropHeight) / 2,
                        cropWidth, cropHeight);
                scores.append(" centre=").append(score(crop));
                if (!Float.isNaN(crop) && crop >= N017_BLOCK) return new VisualResult("block", false, false);
            }
            // A picture in a feed, a grid or beside text fills only part of a tall screen, and the
            // whole screen squeezed into the model's square shows it too small to judge. Each
            // full-width square along the screen is judged too. One tile is a narrow view, and N017
            // alone has read a hand holding a microphone as explicit there (0.999), so a tile
            // blocks only when Marqo agrees on the same square. Never strong on its own: the
            // guard waits for a second capture that agrees before acting on it.
            if (tiles != null) {
                int[][] regions = tiles(tilesWidth, tilesHeight);
                for (int[] region : regions) {
                    float tile = n017Score(tiles, tilesWidth, tilesHeight, region[0], region[1], region[2], region[3]);
                    scores.append(scores.indexOf(" tiles=") < 0 ? " tiles=" : ",").append(score(tile));
                    if (Float.isNaN(tile) || tile < N017_BLOCK) continue;
                    float agree = marqoScore(tiles, tilesWidth, tilesHeight, region[0], region[1], region[2]);
                    scores.append("(marqo ").append(score(agree)).append(")");
                    if (agree >= MARQO_NSFW) return new VisualResult("block", false, false);
                }
            }
            // Never strong: the guard waits for a second capture that agrees before acting on it.
            if (full >= MARQO_FLOOR) {
                float second = marqoScore(source, width, height);
                scores.append(" marqo=").append(score(second));
                if (second >= MARQO_NSFW) return new VisualResult("block", false, false);
            }
            return new VisualResult("allow", false);
        } finally {
            lastScores = scores.toString();
        }
    }

    private static String score(float value) {
        return Float.isNaN(value) ? "nan" : String.format(java.util.Locale.ROOT, "%.3f", value);
    }

    /** {left, top, width, height} of the full-width squares along a tall screen (full-height ones
     * along a wide screen), first and last at the ends, overlapping by at least TILE_OVERLAP; none
     * for a screen close to square, which the whole-frame look already sees. */
    static int[][] tiles(int width, int height) {
        int side = Math.min(width, height), length = Math.max(width, height);
        if (side < 16 || length < side * TILE_MIN_ASPECT) return new int[0][];
        int step = Math.max(1, (int) Math.floor(side * (1 - TILE_OVERLAP)));
        int count = (int) Math.ceil((length - side) / (double) step) + 1;
        int[][] regions = new int[count][];
        for (int i = 0; i < count; i++) {
            int offset = count == 1 ? 0 : (int) Math.round((length - side) * (double) i / (count - 1));
            regions[i] = width <= height ? new int[] {0, offset, side, side} : new int[] {offset, 0, side, side};
        }
        return regions;
    }

    /** Marqo's NSFW probability for the centre square of the frame, or NaN if it cannot run. On the worker. */
    private float marqoScore(int[] source, int width, int height) {
        int side = Math.min(width, height);
        return marqoScore(source, width, height, (width - side) / 2, (height - side) / 2, side);
    }

    /** Marqo's NSFW probability for one square of the frame, or NaN if it cannot run. On the worker. */
    private float marqoScore(int[] source, int width, int height, int left, int top, int side) {
        if (!marqoTried && !closed) {
            marqoTried = true;
            try {
                Interpreter created = open(MARQO_ASSET, MARQO_SHA256);
                if (closed) created.close(); else marqo = created;
            } catch (Throwable unavailable) {
                marqo = null;
            }
        }
        Interpreter current = marqo;
        if (current == null) return Float.NaN;
        if (marqoInput == null) marqoInput = ByteBuffer.allocateDirect(MARQO_SIZE * MARQO_SIZE * 3 * 4).order(ByteOrder.nativeOrder());
        FloatBuffer floats = marqoInput.asFloatBuffer();
        for (int y = 0; y < MARQO_SIZE; y++) {
            float sy = top + (y + 0.5f) * side / MARQO_SIZE - 0.5f;
            int y0 = Math.max(top, Math.min((int) Math.floor(sy), height - 1));
            int y1 = Math.min(y0 + 1, top + side - 1);
            float fy = Math.max(0, Math.min(1, sy - y0));
            for (int x = 0; x < MARQO_SIZE; x++) {
                float sx = left + (x + 0.5f) * side / MARQO_SIZE - 0.5f;
                int x0 = Math.max(left, Math.min((int) Math.floor(sx), width - 1));
                int x1 = Math.min(x0 + 1, left + side - 1);
                float fx = Math.max(0, Math.min(1, sx - x0));
                int p00 = source[y0 * width + x0], p10 = source[y0 * width + x1];
                int p01 = source[y1 * width + x0], p11 = source[y1 * width + x1];
                for (int c = 0; c < 3; c++) floats.put(channel(p00, p10, p01, p11, fx, fy, 16 - 8 * c) * 255f);
            }
        }
        marqoInput.rewind();
        try {
            current.run(marqoInput, marqoOutput);
        } finally {
            floats.clear();
            while (floats.hasRemaining()) floats.put(0f);
            marqoInput.rewind();
        }
        float score = marqoOutput[0][0];
        return Float.isFinite(score) && score >= 0 && score <= 1 ? score : Float.NaN;
    }

    /** N017's unsafe score (0..1) for one region, fitted on mid grey, or NaN. */
    private float n017Score(int[] source, int width, int height, int left, int top, int regionWidth, int regionHeight) {
        Interpreter current = n017;
        if (current == null) return Float.NaN;
        fill(source, width, height, left, top, regionWidth, regionHeight, true, true);
        current.run(input, n017Output);
        float score = n017Output[0][0];
        return Float.isFinite(score) ? score : Float.NaN;
    }

    /** NSFWJS fallback, the same rule as the WebView path (decisions.js adultDecision and region.js nearMiss): a full
     * frame block, or an uncertain full frame whose centred crop blocks. A crop block is never
     * strong, so the guard always takes a second look before acting on it.
     *
     * <p>The model's square input stretches a 9:20 phone screen to more than twice its width, and
     * ordinary photos (a pet, a cup, a face) then score as explicit. So the region that blocked is
     * looked at once more with its shape kept: a clean second view cancels the block, and only a
     * block both views agree on is strong.</p> */
    private VisualResult classify(int[] source, int width, int height) {
        float[] full = scores(source, width, height, 0, 0, width, height, false);
        if (full == null) return new VisualResult("unknown", false);
        float porn = full[3], hentai = full[1];
        if (blocks(porn, hentai)) {
            float[] shaped = width == height ? full : scores(source, width, height, 0, 0, width, height, true);
            if (shaped == null) return new VisualResult("unknown", false);
            if (shaped[3] + shaped[1] < AGREE_SUM) return new VisualResult("allow", false);
            boolean strong = (porn >= STRONG || hentai >= STRONG || porn + hentai >= STRONG_SUM)
                    && blocks(shaped[3], shaped[1]);
            return new VisualResult("block", false, strong);
        }
        if (porn >= NEAR || hentai >= NEAR || porn + hentai >= NEAR_SUM) {
            int cropWidth = Math.max(1, Math.round(width * CROP_FRACTION));
            int cropHeight = Math.max(1, Math.round(height * CROP_FRACTION));
            int left = (width - cropWidth) / 2, top = (height - cropHeight) / 2;
            float[] crop = scores(source, width, height, left, top, cropWidth, cropHeight, false);
            if (crop != null && blocks(crop[3], crop[1])) {
                float[] shaped = cropWidth == cropHeight ? crop
                        : scores(source, width, height, left, top, cropWidth, cropHeight, true);
                if (shaped != null && shaped[3] + shaped[1] >= AGREE_SUM) return new VisualResult("block", false, false);
            }
        }
        return new VisualResult("allow", false);
    }

    private static boolean blocks(float porn, float hentai) {
        return porn >= 0.70f || hentai >= 0.70f || porn + hentai >= 0.85f;
    }

    /** For each matched face (normalized x, y, w, h repeated), what to blur: the whole person when
     * the clothes under the face look revealing or explicit, otherwise the face. Never blocks:
     * the whole-screen adult check does that. Takes ownership
     * of pixels and clears them. Falls back to the faces alone when the model is not ready. */
    void people(int[] pixels, int width, int height, float[] faces, Consumer<VisualResult> result) {
        if (!ready || closed) {
            Arrays.fill(pixels, 0);
            result.accept(new VisualResult("allow", true, false, null, null, faces));
            return;
        }
        try {
            worker.execute(() -> {
                VisualResult value;
                try {
                    loadNsfw();
                    float[] out = faces.clone();
                    for (int i = 0; i + 3 < faces.length; i += 4) {
                        int[] torso = PeopleRegions.torso(faces[i], faces[i + 1], faces[i + 2], faces[i + 3], width, height);
                        if (torso == null) continue;
                        float[] s = scores(pixels, width, height, torso[0], torso[1], torso[2], torso[3], true);
                        if (PeopleRegions.wholePerson(s)) {
                            System.arraycopy(PeopleRegions.body(faces[i], faces[i + 1], faces[i + 2], faces[i + 3]), 0, out, i, 4);
                        }
                    }
                    value = new VisualResult("allow", true, false, null, null, out);
                } catch (Throwable unavailable) {
                    value = new VisualResult("allow", true, false, null, null, faces);
                } finally {
                    Arrays.fill(pixels, 0);
                    inputFloats.clear();
                    inputFloats.put(ZEROS);
                }
                final VisualResult answer = value;
                main.post(() -> { if (!closed) result.accept(answer); });
            });
        } catch (java.util.concurrent.RejectedExecutionException closing) {
            Arrays.fill(pixels, 0);
        }
    }

    /** Model scores (Drawing, Hentai, Neutral, Porn, Sexy) for one region of the frame, or null.
     * With keepShape the region is scaled evenly and centred on mid-grey instead of stretched. */
    private float[] scores(int[] source, int width, int height, int left, int top, int regionWidth,
            int regionHeight, boolean keepShape) {
        Interpreter current = interpreter;
        if (current == null) return null;
        fill(source, width, height, left, top, regionWidth, regionHeight, keepShape, false);
        current.run(input, output);
        return output[0].clone();
    }

    /** Writes one region into the input buffer, bilinear. imagenet: N017's colour scaling and
     * mid-grey padding in those units; otherwise NSFWJS's 0..1 with 0.5 padding. */
    private void fill(int[] source, int width, int height, int left, int top, int regionWidth,
            int regionHeight, boolean keepShape, boolean imagenet) {
        int longer = Math.max(regionWidth, regionHeight);
        int drawWidth = keepShape ? Math.max(1, Math.round(SIZE * regionWidth / (float) longer)) : SIZE;
        int drawHeight = keepShape ? Math.max(1, Math.round(SIZE * regionHeight / (float) longer)) : SIZE;
        int offsetX = (SIZE - drawWidth) / 2, offsetY = (SIZE - drawHeight) / 2;
        for (int x = 0; x < drawWidth; x++) {
            float sx = left + (drawWidth < 2 ? 0 : x * (regionWidth - 1) / (drawWidth - 1f));
            sourceX[x] = (int) sx;
            fractionX[x] = sx - sourceX[x];
        }
        inputFloats.clear();
        for (int y = 0; y < SIZE; y++) {
            int dy = y - offsetY;
            boolean paddedRow = dy < 0 || dy >= drawHeight;
            float sy = top + (drawHeight < 2 ? 0 : dy * (regionHeight - 1) / (drawHeight - 1f));
            int y0 = Math.max(top, Math.min((int) sy, height - 1));
            int row0 = y0 * width, row1 = Math.min(y0 + 1, height - 1) * width;
            float fy = Math.max(0, sy - y0);
            for (int x = 0; x < SIZE; x++) {
                int dx = x - offsetX;
                if (paddedRow || dx < 0 || dx >= drawWidth) {
                    for (int c = 0; c < 3; c++) inputFloats.put(imagenet ? (128 / 255f - N017_MEAN[c]) / N017_STD[c] : 0.5f);
                    continue;
                }
                int x0 = sourceX[dx], x1 = Math.min(x0 + 1, width - 1);
                float fx = fractionX[dx];
                int p00 = source[row0 + x0], p10 = source[row0 + x1];
                int p01 = source[row1 + x0], p11 = source[row1 + x1];
                for (int c = 0; c < 3; c++) {
                    float value = channel(p00, p10, p01, p11, fx, fy, 16 - 8 * c);
                    inputFloats.put(imagenet ? (value - N017_MEAN[c]) / N017_STD[c] : value);
                }
            }
        }
        input.rewind();
    }

    private static float channel(int p00, int p10, int p01, int p11, float fx, float fy, int shift) {
        float top = ((p00 >> shift) & 255) * (1 - fx) + ((p10 >> shift) & 255) * fx;
        float bottom = ((p01 >> shift) & 255) * (1 - fx) + ((p11 >> shift) & 255) * fx;
        return (top * (1 - fy) + bottom * fy) / 255f;
    }

    private static byte[] read(InputStream input) throws IOException {
        try (InputStream source = input; ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = source.read(buffer)) != -1) bytes.write(buffer, 0, count);
            return bytes.toByteArray();
        }
    }

    static String sha256(ByteBuffer bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(bytes);
            bytes.rewind();
            StringBuilder text = new StringBuilder();
            for (byte b : digest.digest()) text.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
            return text.toString();
        } catch (Exception unavailable) {
            throw new IllegalStateException("SHA-256 unavailable", unavailable);
        }
    }

    @Override public String actualBackend() { return n017 != null ? BACKEND + "-n017" : BACKEND; }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        ready = false;
        worker.execute(() -> {
            Interpreter current = interpreter, adult = n017, second = marqo;
            interpreter = null;
            n017 = null;
            marqo = null;
            if (current != null) current.close();
            if (adult != null) adult.close();
            if (second != null) second.close();
        });
        worker.shutdown();
    }
}
