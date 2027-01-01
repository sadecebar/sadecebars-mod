package dev.sadecebar.drills.popup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Big letters without stairs. The shapes come from the letter sheet of the font in use (16 x 16 letters): the edge of every letter
 * is followed, steps become slanted lines and curves, real corners stay. The result is a picture in the exact size it is shown in.
 * Only math, no game classes.
 */
final class SmoothText {
    /** left, top = where the first letter begins inside the picture. argb is empty where nothing is drawn. */
    record Picture(int width, int height, int left, int top, int[] argb) {}

    private final int[] sheet;
    private final int size, cell;
    private final Map<Character, List<double[]>> shapes = new HashMap<>();

    SmoothText(int[] argb, int width, int height) {
        if (width != height || width % 16 != 0 || width < 128) throw new IllegalArgumentException("letter sheet " + width + "x" + height);
        sheet = argb;
        size = width;
        cell = width / 16;
    }

    private int alpha(char c, int x, int y) { return sheet[(c / 16 * cell + y) * size + c % 16 * cell + x] >>> 24; }

    /** Width with the gap behind it, counted like the game does it: 8 = a full letter. 0 = the sheet has no such letter. */
    int advance(char c) {
        if (c <= ' ' || c > '~') return 0;
        for (int x = cell - 1; x >= 0; x--) for (int y = 0; y < cell; y++) if (alpha(c, x, y) != 0) return (int) (0.5 + (x + 1) * 8.0 / cell) + 1;
        return 0;
    }

    /** dots = screen pixels per letter pixel, space = width of a space in letter pixels. */
    Picture draw(String text, double dots, int space, int rgb) {
        int border = Math.max(1, (int) Math.round(dots * 0.6)), down = (int) Math.round(dots * 0.4), tall = (int) Math.ceil(8 * dots);
        double soft = Math.max(1, dots * 0.8), reach = border + soft + 1;
        int m = (int) Math.ceil(reach) + down, wide = 0;
        for (char c : text.toCharArray()) wide += c == ' ' ? space : advance(c);
        int w = (int) Math.ceil(wide * dots) + 2 * m, h = tall + 2 * m;
        float[] ink = new float[w * h], far = new float[w * h]; // how much of a pixel is letter; distance to the letter
        Arrays.fill(far, 1e6f);
        double at = m;
        for (char c : text.toCharArray()) {
            if (c != ' ') for (double[] line : shapes.computeIfAbsent(c, this::shape)) add(line, at, m, dots, reach, ink, far, w, h);
            at += (c == ' ' ? space : advance(c)) * dots;
        }
        close(far, border - 0.5, dots * dots / 2, w, h);
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            double sum = 0;
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                sum += ink[i];
                double in = clamp(sum), edge = Math.max(in, clamp(border + 0.5 - far[i]));
                double fade = y < down ? 0 : clamp((border + soft - far[i - down * w]) / soft), shadow = 0.45 * fade * fade;
                double a = edge + shadow * (1 - edge);
                if (a < 0.004) continue;
                double tone = (in + 0.12 * (1 - in)) * edge / a; // the outline is a very dark version of the color, the shadow is black
                out[i] = (int) Math.round(a * 255) << 24 | (int) ((rgb >> 16 & 255) * tone + 0.5) << 16 | (int) ((rgb >> 8 & 255) * tone + 0.5) << 8 | (int) ((rgb & 255) * tone + 0.5);
            }
        }
        return new Picture(w, h, m, m, out);
    }

    /** Closes the gaps of a few pixels between two outlines, they would look like dirt. */
    private static void close(float[] far, double solid, double most, int w, int h) {
        boolean[] seen = new boolean[w * h];
        int[] gap = new int[w * h];
        for (int i = 0; i < w * h; i++) {
            if (seen[i] || far[i] <= solid) continue;
            int n = 1;
            gap[0] = i;
            seen[i] = true;
            for (int k = 0; k < n; k++) for (int d : new int[]{1, -1, w, -w}) {
                int j = gap[k] + d;
                if (j < 0 || j >= w * h || seen[j] || far[j] <= solid) continue;
                seen[j] = true;
                gap[n++] = j;
            }
            if (n < most) for (int k = 0; k < n; k++) far[gap[k]] = 0;
        }
    }

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    /** Adds one closed line. ink holds the change from pixel to pixel along a row, so its running sum is the filled letter. */
    private static void add(double[] p, double left, double top, double dots, double reach, float[] ink, float[] far, int w, int h) {
        final int fine = 16; // rows per pixel, for smooth edges
        for (int i = 0, n = p.length; i < n; i += 2) {
            double ax = left + p[i] * dots, ay = top + p[i + 1] * dots, bx = left + p[(i + 2) % n] * dots, by = top + p[(i + 3) % n] * dots;
            double low = Math.min(ay, by), high = Math.max(ay, by), sign = by < ay ? 1.0 / fine : -1.0 / fine;
            for (int k = (int) Math.ceil(low * fine - 0.5), e = (int) Math.ceil(high * fine - 0.5); k < e; k++) {
                double x = ax + ((k + 0.5) / fine - ay) * (bx - ax) / (by - ay);
                int px = (int) Math.floor(x), j = k / fine * w + px;
                ink[j] += (float) (sign * (1 - x + px));
                ink[j + 1] += (float) (sign * (x - px));
            }
            double dx = bx - ax, dy = by - ay, len = dx * dx + dy * dy;
            int x0 = Math.max(0, (int) (Math.min(ax, bx) - reach)), x1 = Math.min(w - 1, (int) (Math.max(ax, bx) + reach));
            int y0 = Math.max(0, (int) (low - reach)), y1 = Math.min(h - 1, (int) (high + reach));
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                double t = clamp(((x + 0.5 - ax) * dx + (y + 0.5 - ay) * dy) / len), qx = ax + t * dx - x - 0.5, qy = ay + t * dy - y - 0.5;
                float d = (float) Math.sqrt(qx * qx + qy * qy);
                if (d < far[y * w + x]) far[y * w + x] = d;
            }
        }
    }

    // ---- shape of one letter

    private static final int[] DX = {1, 0, -1, 0}, DY = {0, 1, 0, -1}; // right, down, left, up

    /** Closed lines around the letter, in letter pixels (0 to 8), with the letter on the right hand side. */
    private List<double[]> shape(char c) {
        boolean[][] on = new boolean[cell + 2][cell + 2]; // one empty pixel around it
        for (int y = 0; y < cell; y++) for (int x = 0; x < cell; x++) on[y + 1][x + 1] = alpha(c, x, y) > 127;
        List<double[]> lines = new ArrayList<>();
        boolean[][] seen = new boolean[cell + 2][cell + 2];
        for (int sy = 1; sy <= cell + 1; sy++) for (int sx = 1; sx <= cell; sx++) {
            if (seen[sy][sx] || !edge(on, sx, sy, 0)) continue;
            List<int[]> corners = new ArrayList<>(); // x, y, 1 = sticks out, 1 = only touches the next pixel with its corner
            int x = sx, y = sy, d = 0;
            do {
                if (d == 0) seen[y][x] = true;
                x += DX[d];
                y += DY[d];
                int next = edge(on, x, y, (d + 3) % 4) ? (d + 3) % 4 : edge(on, x, y, d) ? d : (d + 1) % 4;
                boolean touch = on[y - 1][x - 1] == on[y][x] && on[y - 1][x] == on[y][x - 1] && on[y][x] != on[y][x - 1];
                if (next != d) corners.add(new int[]{x - 1, y - 1, next == (d + 1) % 4 ? 1 : 0, touch ? 1 : 0});
                d = next;
            } while (x != sx || y != sy || d != 0);
            lines.add(smooth(corners.toArray(new int[0][]), cell / 8.0));
        }
        return lines;
    }

    /** Is there an edge of the letter from this grid point in direction d? */
    private static boolean edge(boolean[][] on, int x, int y, int d) {
        return switch (d) {
            case 0 -> on[y][x] && !on[y - 1][x];
            case 1 -> on[y][x - 1] && !on[y][x];
            case 2 -> on[y - 1][x - 1] && !on[y][x - 1];
            default -> on[y - 1][x] && !on[y - 1][x - 1];
        };
    }

    /** unit = sheet pixels per letter pixel. */
    private static double[] smooth(int[][] c, double unit) {
        int n = c.length;
        double[] len = new double[n], cut = new double[2 * n]; // cut: how much of edge i goes away at its start (2i) and its end (2i + 1)
        boolean[] step = new boolean[n], thin = new boolean[n]; // step: edge i is a small stair step; thin: of a line that is only joined at corners
        for (int i = 0; i < n; i++) {
            int[] a = c[i], b = c[(i + 1) % n];
            len[i] = Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]);
            boolean turns = a[2] != b[2];
            thin[i] = turns && (a[2] == 0 ? a : b)[3] == 1 && len[i] < 1.01 * unit;
            step[i] = turns && len[i] < 0.75 * unit || thin[i];
        }
        boolean[] small = step.clone();
        for (int i = 0; i < n; i++) { // steep stairs like in V and /: every second edge is twice as long
            int j = (i + n - 1) % n, k = (i + 1) % n;
            if (small[i] || !small[j] || !small[k] || c[i][2] == c[k][2] || len[i] > 2.2 * Math.min(len[j], len[k])) continue;
            step[i] = true;
            thin[i] = thin[j] && thin[k];
        }
        for (int i = 0; i < n; i++) { // corner i lies between edge j and edge i
            int j = (i + n - 1) % n;
            if (!step[i] && !step[j]) continue; // a real corner
            double in = part(c[i], len[j], thin[j]), out = part(c[i], len[i], thin[i]);
            boolean joint = c[i][2] == 0 && c[i][3] == 1;
            cut[2 * j + 1] = step[j] ? in : joint ? 0.707 * unit : out;
            cut[2 * i] = step[i] ? out : joint ? 0.707 * unit : in;
        }
        List<double[]> p = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int[] a = c[i], b = c[(i + 1) % n];
            double dx = (b[0] - a[0]) / len[i], dy = (b[1] - a[1]) / len[i], s = cut[2 * i], e = cut[2 * i + 1], over = s + e - len[i];
            if (over > 1e-6) {
                double mid = len[i] * s / (s + e), up = a[2] == 0 && b[2] == 0 ? over / 2 : 0; // two slants meet: in a notch they do so above the edge
                put(p, a[0] + dx * mid + dy * up, a[1] + dy * mid - dx * up);
            } else {
                put(p, a[0] + dx * s, a[1] + dy * s);
                put(p, b[0] - dx * e, b[1] - dy * e);
            }
        }
        if (p.size() > 1 && near(p.get(0), p.get(p.size() - 1))) p.remove(p.size() - 1);
        for (int i = 0; i < p.size() && p.size() > 3; ) { // points on a straight line are not needed
            double[] a = p.get((i + p.size() - 1) % p.size()), b = p.get(i), d = p.get((i + 1) % p.size());
            if (Math.abs((b[0] - a[0]) * (d[1] - b[1]) - (b[1] - a[1]) * (d[0] - b[0])) < 1e-6) p.remove(i); else i++;
        }
        List<double[]> r = new ArrayList<>();
        for (int i = 0; i < p.size(); i++) { // slants flow into the straight parts, real corners are only rounded a little
            double[] a = p.get((i + p.size() - 1) % p.size()), b = p.get(i), d = p.get((i + 1) % p.size());
            double l1 = Math.hypot(b[0] - a[0], b[1] - a[1]), l2 = Math.hypot(d[0] - b[0], d[1] - b[1]);
            double cos = ((b[0] - a[0]) * (d[0] - b[0]) + (b[1] - a[1]) * (d[1] - b[1])) / (l1 * l2), round = unit * (cos > 0.26 ? 0.6 : 0.2);
            double t1 = Math.min(round, l1 / 2) / l1, t2 = Math.min(round, l2 / 2) / l2;
            int parts = Math.min(t1 * l1, t2 * l2) < 0.15 * unit ? 2 : 8;
            for (int k = 0; k <= parts; k++) {
                double s = (double) k / parts, u = (1 - s) * (1 - s) * t1, v = s * s * t2;
                put(r, b[0] + (a[0] - b[0]) * u + (d[0] - b[0]) * v, b[1] + (a[1] - b[1]) * u + (d[1] - b[1]) * v);
            }
        }
        if (near(r.get(0), r.get(r.size() - 1))) r.remove(r.size() - 1);
        double[] out = new double[2 * r.size()];
        for (int i = 0; i < out.length; i++) out[i] = r.get(i / 2)[i % 2] / unit;
        return out;
    }

    /** Where a slant crosses a step: in the middle, or further out so that thin slants keep their width. */
    private static double part(int[] corner, double len, boolean thin) { return len * (!thin ? 0.5 : corner[2] == 1 ? 0.293 : 0.707); }

    private static boolean near(double[] a, double[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) < 1e-6; }

    private static void put(List<double[]> p, double x, double y) {
        double[] q = {x, y};
        if (p.isEmpty() || !near(p.get(p.size() - 1), q)) p.add(q);
    }
}
