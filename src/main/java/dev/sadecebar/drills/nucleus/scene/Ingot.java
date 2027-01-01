package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** The Alloy: a perfect cast bar of pure gold. Wider below than above, the same on both sides, straight edges, one even cut along all of them. Long side is x, the front looks to -z. */
final class Ingot {
    private Ingot() {}
    /** half sizes: bottom, top, height; and the width of the cut along the edges */
    static final double A = 7.0, B = 3.7, A2 = 5.9, B2 = 2.6, H = 2.6, CUT = 0.42;
    // corner number: 1 = +x, 2 = +y, 4 = +z. Faces: top, bottom, front, back, the end at -x, the end at +x; corners against the clock from outside
    private static final int[][] FACES = {{6, 7, 3, 2}, {0, 1, 5, 4}, {1, 0, 2, 3}, {4, 5, 7, 6}, {0, 4, 6, 2}, {5, 1, 3, 7}};
    private static final double[][][] FLAT = new double[6][4][];
    private static final double[][] NORMAL = new double[6][];
    private static final double[][][] RIM = new double[20][][];
    static {
        double[][][] at = new double[6][8][];
        for (int f = 0; f < 6; f++) for (int i = 0; i < 4; i++) {
            double[] p = corner(FACES[f][i]), e = to(p, corner(FACES[f][(i + 1) % 4])), q = to(p, corner(FACES[f][(i + 3) % 4]));
            double c = e[0] * q[0] + e[1] * q[1] + e[2] * q[2], s = CUT / Math.sqrt(1 - c * c);
            FLAT[f][i] = at[f][FACES[f][i]] = new double[]{p[0] + (e[0] + q[0]) * s, p[1] + (e[1] + q[1]) * s, p[2] + (e[2] + q[2]) * s};
            if (i == 3) NORMAL[f] = up(FLAT[f][0], FLAT[f][1], FLAT[f][2]);
        }
        int n = 0;
        for (int c = 0; c < 8; c++) for (int bit = 1; bit < 8; bit <<= 1) {
            if ((c & bit) != 0) continue;
            int d = c | bit, f = -1, g = -1;
            for (int i = 0; i < 6; i++) if (at[i][c] != null && at[i][d] != null) { if (f < 0) f = i; else g = i; }
            RIM[n++] = out(at[f][c], at[f][d], at[g][d], at[g][c]);
        }
        for (int c = 0; c < 8; c++) { double[][] t = new double[3][]; int k = 0; for (int i = 0; i < 6; i++) if (at[i][c] != null) t[k++] = at[i][c]; RIM[n++] = out(t); }
    }
    private static double[] corner(int c) { boolean top = (c & 2) != 0; return new double[]{((c & 1) != 0 ? 1 : -1) * (top ? A2 : A), top ? H : -H, ((c & 4) != 0 ? 1 : -1) * (top ? B2 : B)}; }
    private static double[] to(double[] p, double[] q) { double x = q[0] - p[0], y = q[1] - p[1], z = q[2] - p[2], l = Math.sqrt(x * x + y * y + z * z); return new double[]{x / l, y / l, z / l}; }
    private static double[] up(double[] p, double[] q, double[] r) {
        double ux = q[0] - p[0], uy = q[1] - p[1], uz = q[2] - p[2], vx = r[0] - p[0], vy = r[1] - p[1], vz = r[2] - p[2], x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx, l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }
    private static double[][] out(double[]... p) { // turned so that it looks away from the middle
        double[] n = up(p[0], p[1], p[2]);
        if (n[0] * p[0][0] + n[1] * p[0][1] + n[2] * p[0][2] < 0) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = p[p.length - 1 - i]; return q; }
        return p;
    }

    /** how high the underside is over the point x z, seen from the middle of the turned bar */
    static double under(Matrix3f turn, double u, double x, double z) {
        double low = -99;
        Vector3f n = new Vector3f();
        for (int f = 0; f < 6; f++) {
            double[] o = NORMAL[f], p = FLAT[f][0];
            turn.transform((float) o[0], (float) o[1], (float) o[2], n);
            if (n.y < -0.02) low = Math.max(low, ((o[0] * p[0] + o[1] * p[1] + o[2] * p[2]) * u - n.x * x - n.z * z) / n.y);
        }
        return low;
    }

    private static final int[] GOLD = {0xC87614, 0xDA8A16, 0xEA9E1C, 0xF6B428, 0xFFCB3E, 0xFFDE62};
    /** Calm gold: every face has its own tone. look moves the soft mirror picture of the light rays, shine is the middle of the light that runs over it (-14 to 14), wide its half width (0 = none). Everything fades out softly. heat: 1 = fresh from the press, orange, 0 = cold; edges and corners cool down first. */
    static void draw(Geo g, double look, double shine, double wide, boolean strong, double heat) {
        for (int f = 0; f < 6; f++) {
            double[][] c = FLAT[f];
            double v = length(c[1], c[2]);
            int nx = (int) Math.max(1, Math.round(length(c[0], c[1]) / 0.25)), ny = (int) Math.max(1, Math.round(v / 0.25));
            for (int j = 0; j < ny; j++) {
                double r = Math.floor((j + 0.5) / ny * 5) / 4; // five calm rows
                double level = switch (f) { case 0 -> 3.7 + 0.8 * r; case 1 -> 0.4; case 2 -> 1.0 + 1.7 * r; case 3 -> 1.0 + r; default -> 0.4 + 1.5 * r; };
                for (int i = 0; i < nx; i++) cell(g, NORMAL[f], on(c, i, j, nx, ny), on(c, i + 1, j, nx, ny), on(c, i + 1, j + 1, nx, ny), on(c, i, j + 1, nx, ny), ramp(level), 0.010 + 0.0045 * level, look, shine, wide, strong, 0.55, heat);
            }
        }
        for (double[][] q : RIM) {
            double[] n = up(q[0], q[1], q[2]);
            if (q.length == 3) { cell(g, n, q[0], q[1], q[2], q[2], 0xFFE88C, 0.048, look, shine, wide, strong, 0.35, heat); continue; }
            int nx = (int) Math.max(1, Math.round(length(q[0], q[1]) / 0.25)), ny = (int) Math.max(1, Math.round(length(q[1], q[2]) / 0.25));
            for (int i = 0; i < nx; i++) for (int j = 0; j < ny; j++) cell(g, n, on(q, i, j, nx, ny), on(q, i + 1, j, nx, ny), on(q, i + 1, j + 1, nx, ny), on(q, i, j + 1, nx, ny), 0xFFE88C, 0.048, look, shine, wide, strong, 0.35, heat);
        }
    }
    private static int ramp(double level) { int k = (int) Math.max(0, Math.min(4, level)); return K.mixColor(GOLD[k], GOLD[k + 1], Math.max(0, Math.min(1, level - k))); }
    private static double bell(double x, double w) { double q = Math.abs(x) / w; return q >= 1 ? 0 : 0.5 + 0.5 * Math.cos(Math.PI * q); }
    private static void cell(Geo g, double[] n, double[] a, double[] b, double[] c, double[] d, int color, double own, double look, double shine, double wide, boolean strong, double metal, double heat) {
        double mid = (slant(a) + slant(b) + slant(c) + slant(d)) / 4, k = wide > 0 ? bell(mid - shine, wide) : 0, soft = calm(mid, look);
        double warm = heat <= 0 ? 0 : (hot(a, heat) + hot(b, heat) + hot(c, heat) + hot(d, heat)) / 4;
        g.paint(0, 0, own * (1 - 0.7 * warm) + 0.010 * soft + (strong ? 0.30 * k * k : 0.085 * k * k) + 0.085 * warm * warm + 0.02 * warm, metal * (1 - 0.6 * warm));
        for (double[] p : new double[][]{a, b, c, d}) {
            double s = slant(p);
            int tone = K.mixColor(color, 0xFFE88C, 0.42 * calm(s, look));
            if (heat > 0) { double h = hot(p, heat); tone = K.mixColor(tone, h < 0.5 ? K.mixColor(0xC04A0C, 0xFF7A18, h * 2) : K.mixColor(0xFF7A18, 0xFFC25A, h * 2 - 1), Math.min(1, h * 1.9)); }
            g.color = 0xFF000000 | K.mixColor(tone, strong ? 0xFFFFF0 : 0xFFF2B4, (strong ? 1 : 0.75) * (wide > 0 ? bell(s - shine, wide) : 0));
            g.corner(p[0], p[1], p[2], n[0], n[1], n[2], 0, 0, 1);
        }
    }
    private static double hot(double[] p, double heat) {
        double x = Math.abs(p[0]) / A, y = Math.abs(p[1]) / H, z = Math.abs(p[2]) / B, near = Math.max(Math.max(Math.min(x, y), Math.min(y, z)), Math.min(x, z)); // 1 = on an edge
        return K.cut(heat * 1.75 - 0.75 * near * near + 0.06 * Math.sin(p[0] * 1.9 + p[2]) * Math.sin(p[2] * 2.3 - p[0] * 0.6));
    }
    private static double calm(double s, double look) { return bell(s - 6 * look + 2.4, 4.6) + 0.5 * bell(s - 6 * look - 4.6, 2.4); }
    /** planes that lie at an angle, from the left end to the right */
    private static double slant(double[] p) { return -p[0] - 0.75 * p[1] - 0.60 * p[2]; }
    private static double length(double[] p, double[] q) { return Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2])); }
    private static double[] on(double[][] c, int i, int j, int nx, int ny) {
        double s = (double) i / nx, r = (double) j / ny, p = (1 - s) * (1 - r), q = s * (1 - r), t = s * r, u = (1 - s) * r;
        return new double[]{c[0][0] * p + c[1][0] * q + c[2][0] * t + c[3][0] * u, c[0][1] * p + c[1][1] * q + c[2][1] * t + c[3][1] * u, c[0][2] * p + c[1][2] * q + c[2][2] * t + c[3][2] * u};
    }
}
