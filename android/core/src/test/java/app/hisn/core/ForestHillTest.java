package app.hisn.core;

import java.util.ArrayList;
import java.util.List;

public final class ForestHillTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Forest hill: " + label); }

    public static void main(String[] args) {
        check(ForestHill.spots(0).isEmpty(), "no trees, no places");
        List<ForestHill.Spot> one = ForestHill.spots(1);
        check(one.size() == 1 && Math.abs(one.get(0).fx * 360f - 292f) < .01f, "one tree alone stands right of the path");

        for (int n = 2; n <= ForestRange.HILL_MAX + 1; n++) {
            List<ForestHill.Spot> s = ForestHill.spots(n);
            check(s.size() == n, n + " trees, " + n + " places");
            int rows = s.get(s.size() - 1).row + 1;
            for (int i = 1; i < n; i++) check(s.get(i).row >= s.get(i - 1).row, n + ": back rows first, the newest in front");
            for (ForestHill.Spot p : s) {
                float x = p.fx * 360f;
                check(x <= ForestHill.LEFT_TO + .01f || x >= ForestHill.RIGHT_FROM - .01f, n + ": nobody on the path (" + x + ")");
                check(x >= ForestHill.LEFT_FROM - .01f && x <= ForestHill.RIGHT_TO + .01f, n + ": on the hill (" + x + ")");
            }
            for (int r = 0; r < rows; r++) {
                List<Float> row = xs(s, r);
                for (int i = 0; i < row.size(); i++) for (int j = i + 1; j < row.size(); j++)
                    check(Math.abs(row.get(i) - row.get(j)) >= 24f, n + ": two trees of row " + r + " too close");
                if (r > 0) for (float x : row) for (float b : xs(s, r - 1))
                    check(Math.abs(x - b) >= 12f, n + ": a tree straight in front of one in the row behind (row " + r + ", x " + x + ")");
            }
            check(s.get(n - 1).row == rows - 1 && s.get(n - 1).fx * 360f > ForestHill.RIGHT_FROM, n + ": today's tree stands front right");
        }
        System.out.println("ForestHillTest passed");
    }

    private static List<Float> xs(List<ForestHill.Spot> s, int row) {
        List<Float> out = new ArrayList<>();
        for (ForestHill.Spot p : s) if (p.row == row) out.add(p.fx * 360f);
        return out;
    }
}
