package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The worm of the Scatha scene, built out of boxes, own work: a head with a big mouth and no eyes, because a Scatha is blind, and ten pieces of armor that float behind each other. One unit = its width. It looks to +z. */
final class Worm {
    static final int DARK = 0x12131E, SKIN = 0x272B42, PLATE = 0x474A72, EDGE = 0x6A6FA6, BELLY = 0x2A2536, HOOD = 0x3B374F, SOFT = 0x4C4562, RED = 0x5A0A0C, DEEP = 0x240305, TOOTH = 0xE9E9EE;
    static final int[] FIVE = {0x1FD080, 0xFF9A2E, 0xFFD23C, 0x38AEFF, 0xA060FF}; // Jade, Amber, Topaz, Sapphire, Amethyst
    static final int PIECES = 10;
    private static final int STONE = Tiles.id("stone"), WHITE = Tiles.id("white"), QUARTZ = Props.QUARTZ;
    /** how far the mouth is open (0..1), how much of the crack is healed, how much light is in the head, how far the five gems have grown out of the crack (0..1 each) */
    double jaw = 0.15, heal, headLight; final double[] gems = new double[5];
    /** how clearly the crack is seen, how red it beats */
    double crack = 1, beat;
    /** the light in every piece, and its color */
    final double[] lit = new double[PIECES];
    /** pieces that are there: from .. to; -1 = the head */
    boolean head = true; int first = 0, last = PIECES;
    /** where the head and the pieces were drawn last */
    final Vector3f[] at = new Vector3f[PIECES + 1];
    { for (int i = 0; i <= PIECES; i++) at[i] = new Vector3f(); }

    /** The line it lies on: a few points, the head first. */
    static final class Path {
        final double[] p; private static final int N = 80; private final Vector3f[] q = new Vector3f[N + 1]; private final double[] far = new double[N + 1];
        Path(double... p) {
            this.p = p; int n = p.length / 3;
            for (int i = 0; i <= N; i++) {
                double u = i / (double) N * (n - 1); int k = Math.min(n - 2, (int) u); double f = u - k; q[i] = new Vector3f();
                for (int c = 0; c < 3; c++) { double a = v(k - 1, c), b = v(k, c), d = v(k + 1, c), e = v(k + 2, c); q[i].setComponent(c, (float) (0.5 * (2 * b + (d - a) * f + (2 * a - 5 * b + 4 * d - e) * f * f + (3 * b - a - 3 * d + e) * f * f * f))); }
                far[i] = i == 0 ? 0 : far[i - 1] + q[i].distance(q[i - 1]);
            }
        }
        private double v(int k, int c) { int n = p.length / 3; return k < 0 ? 2 * p[c] - p[3 + c] : k >= n ? 2 * p[(n - 1) * 3 + c] - p[(n - 2) * 3 + c] : p[k * 3 + c]; }
        /** d behind the head; before 0 and after the end it goes straight on */
        Vector3f at(double d) {
            if (d <= 0) return new Vector3f(q[0]).sub(new Vector3f(q[1]).sub(q[0]).normalize((float) -d));
            if (d >= far[N]) return new Vector3f(q[N]).add(new Vector3f(q[N]).sub(q[N - 1]).normalize((float) (d - far[N])));
            int a = 0, b = N; while (b - a > 1) { int m = (a + b) / 2; if (far[m] <= d) a = m; else b = m; }
            return new Vector3f(q[a]).lerp(q[b], (float) ((d - far[a]) / Math.max(1e-6, far[b] - far[a])));
        }
        static Path mix(Path a, Path b, double k) { double[] r = new double[a.p.length]; for (int i = 0; i < r.length; i++) r[i] = K.mix(a.p[i], b.p[i], k); return new Path(r); }
    }
    static double part(int i) { return i < 7 ? 1 : 1 - 0.13 * (i - 6); }
    /** how far piece i is behind the head, in widths */
    static double behind(int i, double gap) { double d = 0.5; for (int k = 0; k < i; k++) d += part(k) * (0.86 + gap); return d + 0.44 * part(i) + gap; }
    /** how far all of it has gone back along the line */
    double slip;
    /** where the head is and how it is turned, after aim or draw */
    final Matrix4f headAt = new Matrix4f();
    /** a point of the head, in widths */
    Vector3f point(double x, double y, double z) { return headAt.transformPosition(new Vector3f((float) x, (float) y, (float) z)); }
    void aim(Path way, double size, double turn, double down, double tilt) {
        Vector3f m = way.at(slip), f = way.at(slip - 0.12 * size).sub(way.at(slip + 0.12 * size)).normalize();
        headAt.identity().translate(m).rotateYXZ((float) Math.toRadians(Math.toDegrees(Math.atan2(f.x, f.z)) + turn), (float) Math.toRadians(-Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, f.y)))) + down), (float) Math.toRadians(tilt)).scale((float) size);
    }
    /** turn, down and tilt of the head are added to the way the line goes */
    void draw(Geo g, Path way, double size, double gap, double turn, double down, double tilt, double wiggle, double t) {
        aim(way, size, turn, down, tilt);
        for (int i = -1; i < PIECES; i++) {
            if (i < 0 ? !head : i < first || i >= last) continue;
            double d = slip + (i < 0 ? 0 : behind(i, gap) * size); Vector3f m = way.at(d), f = way.at(d - 0.12 * size).sub(way.at(d + 0.12 * size)).normalize();
            if (wiggle > 0) m.add((float) (wiggle * Math.sin(t * 5 - i * 0.9) * size), (float) (0.4 * wiggle * Math.sin(t * 4 - i * 0.7 + 1) * size), 0);
            double y = Math.toDegrees(Math.atan2(f.x, f.z)), x = -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, f.y))));
            at[i + 1].set(m);
            g.push().at(m.x, m.y, m.z);
            if (i < 0) { g.turn(x + down, y + turn, tilt).scale(size); head(g); } else { g.turn(x, y, 2.5 * Math.sin(i * 2.1)).scale(size * part(i)); piece(g, i, lit[i]); }
            g.pop();
        }
    }
    // ---- its look
    private static int two(int c) { int r = 0; for (int s = 0; s < 24; s += 8) r |= Math.min(255, (c >> s & 255) * 2) << s; return 0xFF000000 | r; }
    private static void armor(Geo g, int c, double own) { g.paint(STONE, two(c), own, 0.16); }
    private static void flat(Geo g, int c, double own) { g.paint(WHITE, 0xFF000000 | c, own, 0); }
    private static void both(Geo g, double x0, double y0, double z0, double x1, double y1, double z1) { g.box(x0, y0, z0, x1, y1, z1); g.box(-x1, y0, z0, -x0, y1, z1); }
    static int five(double k) { k = ((k % 1) + 1) % 1 * 5; int i = (int) k; return K.mixColor(FIVE[i % 5], FIVE[(i + 1) % 5], K.soft((k - i) * 1.4 - 0.2)); }
    /** a light that sits in the joints: dark and cold as long as there is none */
    private static void seam(Geo g, int c, double lit) { flat(g, K.mixColor(0x090A10, K.mixColor(c, 0xFFFFFF, 0.25), lit), 0.22 * lit); }

    void piece(Geo g, int i, double l) {
        int c = FIVE[i % 5];
        armor(g, SKIN, 0); g.box(-0.36, -0.36, -0.40, 0.36, 0.34, 0.40);
        // the plates lie over each other like tiles on a roof
        armor(g, PLATE, 0.004 * l); g.box(-0.40, 0.32, -0.44, 0.40, 0.45, 0.24); both(g, 0.34, -0.14, -0.44, 0.46, 0.30, 0.24);
        armor(g, K.mixColor(PLATE, DARK, 0.4), 0); both(g, 0.32, -0.38, -0.40, 0.43, -0.16, 0.20);
        armor(g, EDGE, 0.006 * l); g.box(-0.42, 0.34, 0.24, 0.42, 0.48, 0.34); both(g, 0.36, -0.14, 0.24, 0.49, 0.32, 0.34);
        g.box(-0.13, 0.45, -0.40, 0.13, 0.53, 0.18); armor(g, K.mixColor(EDGE, 0xFFFFFF, 0.12), 0); g.box(-0.06, 0.53, -0.34, 0.06, 0.62, 0.02);
        armor(g, BELLY, 0); g.box(-0.30, -0.44, -0.40, 0.30, -0.36, 0.36); flat(g, DARK, 0); for (int k = 0; k < 3; k++) g.box(-0.31, -0.445, -0.28 + 0.24 * k, 0.31, -0.43, -0.22 + 0.24 * k);
        seam(g, c, l); // between the plates, around the front, on the back
        both(g, 0.385, 0.295, -0.42, 0.445, 0.345, 0.30); g.box(-0.375, -0.375, 0.40, 0.375, 0.355, 0.455); both(g, 0.42, -0.165, -0.42, 0.455, -0.135, 0.26); both(g, 0.17, 0.445, -0.36, 0.21, 0.462, 0.14);
        both(g, 0.455, 0.04, -0.30, 0.468, 0.12, 0.10);
    }
    void head(Geo g) {
        double up = 20 * jaw, low = 34 * jaw; int c = five(0.1);
        g.push().at(0, 0, -0.30).turn(-up, 0, 0).at(0, 0, 0.30); skull(g, c); g.pop();
        g.push().at(0, -0.08, -0.34).turn(low, 0, 0).at(0, 0.08, 0.34); chin(g, c); g.pop();
        flat(g, DEEP, 0); g.box(-0.36, -0.34, -0.44, 0.36, 0.20, -0.30); flat(g, K.mixColor(DEEP, 0, 0.6), 0); g.box(-0.26, -0.24, -0.31, 0.26, 0.10, -0.29); // the throat
        seam(g, c, headLight); g.box(-0.38, -0.34, -0.50, 0.38, 0.34, -0.44);
    }
    private void skull(Geo g, int c) {
        armor(g, SKIN, 0); g.box(-0.44, 0.05, -0.44, 0.44, 0.40, 0.40);
        flat(g, RED, 0); g.box(-0.36, 0.01, -0.40, 0.36, 0.05, 0.38); flat(g, DEEP, 0); for (int k = 0; k < 4; k++) g.box(-0.24, 0.0, -0.26 + 0.15 * k, 0.24, 0.02, -0.20 + 0.15 * k);
        armor(g, PLATE, 0.004 * headLight); g.box(-0.40, 0.38, -0.46, 0.40, 0.47, -0.06); g.box(-0.36, 0.38, -0.10, 0.36, 0.45, 0.30); both(g, 0.42, 0.06, -0.44, 0.50, 0.38, 0.16);
        armor(g, EDGE, 0.006 * headLight); g.box(-0.42, 0.40, -0.08, 0.42, 0.50, 0.00); g.box(-0.30, 0.42, 0.24, 0.30, 0.48, 0.36); both(g, 0.44, 0.08, 0.14, 0.52, 0.40, 0.22);
        g.box(-0.12, 0.47, -0.42, 0.12, 0.55, -0.10); armor(g, K.mixColor(EDGE, 0xFFFFFF, 0.12), 0); g.box(-0.055, 0.55, -0.38, 0.055, 0.65, -0.18);
        // the face: four plates that lie over each other like on the real one, no eyes. The lowest one is the snout
        for (int i = 0; i < 4; i++) { armor(g, i % 2 == 0 ? HOOD : PLATE, 0); double y = 0.05 + 0.103 * i, x = 0.45 - 0.022 * i; g.box(-x, y, 0.34, x, y + 0.118, FRONT[i]); armor(g, i % 2 == 0 ? SOFT : EDGE, 0); g.box(-x * 0.98, y, FRONT[i] - 0.02, x * 0.98, y + 0.024, FRONT[i] + 0.014); }
        armor(g, SOFT, 0); for (int i = 0; i < 4; i++) both(g, 0.135, 0.07 + 0.103 * i, FRONT[i] - 0.03, 0.225, 0.155 + 0.103 * i, FRONT[i] + 0.022); // two ribs over the long teeth
        armor(g, EDGE, 0.006 * headLight); for (int i = 0; i < 3; i++) both(g, 0.40 + 0.02 * i, 0.20 + 0.075 * i, 0.30 - 0.13 * i, 0.52 - 0.01 * i, 0.275 + 0.075 * i, 0.43 - 0.12 * i); // cheeks: plates that go up and back
        flat(g, 0x07070C, 0); both(g, 0.045, 0.085, FRONT[0] + 0.008, 0.105, 0.128, FRONT[0] + 0.016); // it finds everything with its nose
        seam(g, c, headLight); both(g, 0.41, 0.375, -0.40, 0.455, 0.41, 0.28); both(g, 0.495, 0.18, -0.34, 0.508, 0.26, 0.06);
        teeth(g, 0.05, -1, 0.385, 0.15, 0.18, 0.27);
        if (crack > 0) crack(g); crest(g);
    }
    private void chin(Geo g, int c) {
        armor(g, SKIN, 0); g.box(-0.42, -0.46, -0.44, 0.42, -0.26, 0.38);
        flat(g, RED, 0); g.box(-0.34, -0.27, -0.38, 0.34, -0.24, 0.36); flat(g, 0x7A1418, 0); g.box(-0.16, -0.25, -0.34, 0.16, -0.205, 0.20); // the tongue
        armor(g, PLATE, 0); g.box(-0.43, -0.44, 0.34, 0.43, -0.24, 0.45); both(g, 0.40, -0.44, -0.44, 0.48, -0.22, 0.14); armor(g, EDGE, 0); g.box(-0.24, -0.47, 0.30, 0.24, -0.34, 0.48); both(g, 0.42, -0.42, 0.12, 0.50, -0.20, 0.20);
        armor(g, BELLY, 0); g.box(-0.28, -0.50, -0.42, 0.28, -0.45, 0.28);
        seam(g, c, headLight); both(g, 0.475, -0.36, -0.36, 0.488, -0.29, 0.06);
        teeth(g, -0.24, 1, 0.285, 0.13, 0.07, 0.15);
    }
    /** two short ones outside, two long ones inside, in three steps */
    private static void teeth(Geo g, double y, int way, double a, double shortOne, double b, double longOne) {
        g.paint(QUARTZ, 0xFF000000 | TOOTH, 0.002, 0.10);
        for (int s = -1; s < 2; s += 2) for (int k = 0; k < 2; k++) {
            double x = s * (k == 0 ? a : b), l = k == 0 ? shortOne : longOne, w = k == 0 ? 0.045 : 0.058, z = k == 0 ? 0.385 : 0.40;
            for (int i = 0; i < 3; i++) { double r = w * (1 - 0.30 * i), y0 = y + way * l * i / 3, y1 = y + way * l * (i + 1) / 3; g.box(x - r, Math.min(y0, y1), z - r, x + r, Math.max(y0, y1), z + r); }
        }
    }
    private static final double[] FRONT = {0.485, 0.455, 0.420, 0.375};
    /** five gems along the healed crack, from the forehead to the back of the head: x, y, z, forward, aside, size */
    private static final double[][] CREST = {{0.02, 0.33, 0.38, 48, 8, 0.62}, {0.07, 0.45, 0.27, 24, -15, 0.95}, {0.08, 0.45, 0.10, 6, 11, 1.20}, {0.07, 0.48, -0.08, -14, -11, 1.05}, {0.18, 0.46, -0.28, -32, -16, 0.80}};
    private static final int[] ORDER = {1, 0, 2, 3, 4};
    /** where gem i stands, on the head */
    Vector3f gem(int i) { double[] q = CREST[i]; return point(q[0], q[1] + 0.10 * q[5], q[2] + 0.10 * Math.sin(Math.toRadians(q[3]))); }
    static int color(int i) { return FIVE[ORDER[i]]; }
    private void crest(Geo g) {
        for (int i = 0; i < 5; i++) { double k = gems[i], z = CREST[i][5]; if (k <= 0.01) continue; g.push().at(CREST[i][0], CREST[i][1] - 0.03, CREST[i][2]); g.m.rotateX((float) Math.toRadians(CREST[i][3])).rotateZ((float) Math.toRadians(CREST[i][4])); g.normals();
            Cave.crystal(g, 0.058 * z * Math.min(1, 0.4 + 0.6 * k), 0.30 * z * k, color(i), 0.075, 0.3); g.push().at(0.055 * z, 0, 0.02); g.m.rotateZ((float) Math.toRadians(-24)); g.normals(); Cave.crystal(g, 0.034 * z, 0.15 * z * k, color(i), 0.075, 0.3); g.pop(); g.pop(); }
    }
    /** Down the middle of the forehead: where you have hit it. x, y on the forehead, seen from the front. */
    private static final double[][] CRACK = {{0.085, 0.448}, {0.02, 0.395}, {0.062, 0.33}, {-0.03, 0.27}, {0.035, 0.205}, {-0.02, 0.14}};
    private static final double[][] TOP = {{0.085, 0.36}, {0.03, 0.25}, {0.12, 0.13}, {0.06, 0.02}, {0.17, -0.10}, {0.20, -0.30}};
    private void crack(Geo g) {
        for (int part = 0; part < 2; part++) {
            double[][] p = part == 0 ? CRACK : TOP; int n = 9;
            for (int i = 0; i + 1 < p.length; i++) for (int k = 0; k < n; k++) {
                double u = k / (double) n, v = (k + 1.0) / n, x0 = K.mix(p[i][0], p[i + 1][0], u), y0 = K.mix(p[i][1], p[i + 1][1], u), x1 = K.mix(p[i][0], p[i + 1][0], v), y1 = K.mix(p[i][1], p[i + 1][1], v);
                double go = (i + u) / (p.length - 1), wide = (part == 0 ? 0.022 : 0.030) * (1 - 0.45 * go) * (0.75 + 0.6 * K.rnd(i * 9 + k, part + 3)), done = K.cut(heal * 1.6 - 0.6 * go), x = (x0 + x1) / 2, y = (y0 + y1) / 2, l = 0.5 * Math.hypot(x1 - x0, y1 - y0) + 0.012;
                int c = five(go * 0.9 + part * 0.4);
                double z = part == 0 ? FRONT[Math.max(0, Math.min(3, (int) ((y - 0.05) / 0.103)))] + 0.014 : 0, high = 0.012 + 0.022 * done;
                if (done < 1) { flat(g, K.mixColor(0x050305, 0xFF3A2A, 0.55 * beat), 0.05 * beat); spot(g, part, x, y, z, wide, l, 0.007); }
                if (done > 0) { g.paint(Props.CRYSTAL, 0xFF000000 | K.mixColor(c, 0xFFFFFF, 0.15), 0.10 + 0.10 * headLight, 0.3); spot(g, part, x, y, z, wide * (0.4 + 0.75 * done), l, high); }
            }
        }
    }
    private static void spot(Geo g, int part, double x, double y, double z, double wide, double l, double high) {
        if (part == 0) g.box(x - wide, y - l, z - 0.03, x + wide, y + l, z + high);
        else { double top = y > 0.24 ? 0.482 : y > 0.0 ? 0.452 : y > -0.08 ? 0.502 : 0.472; g.box(x - wide, top - 0.03, y - l, x + wide, top + high, y + l); }
    }
}
