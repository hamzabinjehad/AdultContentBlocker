package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Where each tree of the Forest hill stands (design/unlure-forest-ux-2026-12-13), in the hill
 * picture's own 360 × 300 units. The same rule draws the hill on Android and iPhone.
 *
 * Up to four rows with depth: fewer trees in the back rows, the oldest at the back and the newest
 * in front (today's tree last, front right). The path down the middle stays clear: trees stand on
 * the two banks either side of it. Each bank has fixed columns; the front row stands centred in
 * them and the row behind half a column toward the bank's outer edge, so no tree ever stands
 * straight in front of one in the row behind, and no two trees of a row share a place.
 */
public final class ForestHill {
    private ForestHill() {}

    /** The banks either side of the path, in the picture's x units. */
    static final float LEFT_FROM = 40f, LEFT_TO = 152f, RIGHT_FROM = 228f, RIGHT_TO = 326f;

    /** A tree's place: x and y as shares of the picture's width and height, and its size (1 is full). */
    public static final class Spot {
        public final float fx, fy, scale;
        /** Its row, 0 at the back. */
        public final int row;

        Spot(float fx, float fy, float scale, int row) { this.fx = fx; this.fy = fy; this.scale = scale; this.row = row; }
    }

    /** The crest of the painted hill at x. */
    static float crest(float x) {
        float t = (x - 180f) / 180f;
        return 104f + 34f * t * t;
    }

    /** Trees of a row on the left and right bank, by each bank's width. */
    private static int leftOf(int m) {
        return (int) Math.floor(m * (LEFT_TO - LEFT_FROM) / ((LEFT_TO - LEFT_FROM) + (RIGHT_TO - RIGHT_FROM)) + .5);
    }

    /** The places of n trees, oldest first (back row first, each row left to right). */
    public static List<Spot> spots(int n) {
        List<Spot> out = new ArrayList<>();
        if (n <= 0) return out;
        if (n == 1) {
            // one tree alone (day one's) stands on the open grass right of the path
            out.add(new Spot(292f / 360f, (crest(292f) + 62f) / 300f, 1.5f, 0));
            return out;
        }
        int rows = n <= 4 ? 1 : n <= 10 ? 2 : n <= 18 ? 3 : 4;
        float[] offs = rows == 1 ? new float[] {62f} : rows == 2 ? new float[] {22f, 78f} : rows == 3 ? new float[] {16f, 48f, 86f} : new float[] {10f, 34f, 60f, 88f};
        float front = rows == 1 ? 1.5f : rows == 2 ? 1.38f : rows == 3 ? 1.1f : .92f;
        int[] per = new int[rows];
        int left = n;
        for (int r = 0; r < rows; r++) { int c = (int) Math.floor(left / (float) (rows - r) + .5f); per[r] = c; left -= c; }
        java.util.Arrays.sort(per);
        int kLeft = 1, kRight = 1;
        for (int m : per) { kLeft = Math.max(kLeft, leftOf(m)); kRight = Math.max(kRight, m - leftOf(m)); }
        for (int r = 0; r < rows; r++) {
            boolean stagger = (rows - 1 - r) % 2 == 1;
            int onLeft = leftOf(per[r]);
            int onRight = per[r] - onLeft;
            float t = rows == 1 ? 1f : r / (rows - 1f);
            float scale = front * (.66f + .34f * t);
            for (int i = 0; i < onLeft; i++) {
                int slot = (int) Math.floor((i + .5f) * kLeft / onLeft);
                float x = LEFT_FROM + (LEFT_TO - LEFT_FROM) * (slot + (stagger ? 0f : .5f)) / kLeft;
                out.add(new Spot(x / 360f, (crest(x) + offs[r]) / 300f, scale, r));
            }
            for (int i = 0; i < onRight; i++) {
                // mirrored, so a short row on the right sits mid-bank, as on the left
                int slot = kRight - 1 - (int) Math.floor((onRight - 1 - i + .5f) * kRight / onRight);
                float x = RIGHT_FROM + (RIGHT_TO - RIGHT_FROM) * (slot + (stagger ? 1f : .5f)) / kRight;
                out.add(new Spot(x / 360f, (crest(x) + offs[r]) / 300f, scale, r));
            }
        }
        return Collections.unmodifiableList(out);
    }
}
