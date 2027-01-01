package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.Glow;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Voxels;
import org.joml.Vector3f;

/** Everything about the metal: a dark crucible on chains, the stream of gold, the stone mold on the anvil and what the hammer makes out of it. All of it comes from the time alone. */
final class Casting {
    static final double CX = Props.CX, CZ = Props.CZ, TOP = Props.ANVIL_TOP;
    /** size of the finished bar, the same here and in your hands */
    static final double U = 0.205;
    static final double FLOOR = 0.10, RIM = 1.10, IN_X = 1.5, IN_Z = 0.8; // of the mold, seen from the anvil
    static final double BAR_Y = TOP + FLOOR + Ingot.H * U, BAR_TOP = TOP + FLOOR + 2 * Ingot.H * U;
    /** how high the metal stands after the first and the second hit */
    static final double[] HIGH = {1.33, 1.23};

    private static final int STEEL = Voxels.OWN;

    // ---- crucible: a round bucket with twelve sides, 0 0 0 is the middle between the two ears
    private static final double LIP_X = 3.55, LIP_Y = 1.42, FULL = 1.15, PIVOT_Y = 11.0, PIVOT_X = -3.45, TOP_Y = 2.0;
    private static final int SIDES = 12;

    static double tilt(double t) {
        double k = K.soft(t, When.TIP, When.POUR), m = K.go(t, When.POUR, When.STOP);
        return Math.toRadians(7 * k + 51 * (0.25 * K.soft(m) + 0.75 * (1 - (1 - m) * (1 - m))) - 44 * K.soft(t, When.STOP, When.STOP + 1.1));
    }
    private static double away(double t) { return -3.4 * K.inOut(K.go(t, When.STOP + 0.15, When.STOP + 1.3)); }
    static Vector3f lip(double t) { double a = tilt(t); return new Vector3f((float) (CX + PIVOT_X + away(t) + LIP_X * Math.cos(a) + LIP_Y * Math.sin(a)), (float) (PIVOT_Y - LIP_X * Math.sin(a) + LIP_Y * Math.cos(a)), (float) CZ); }
    static Vector3f middle(double t) { return new Vector3f((float) (CX + PIVOT_X + away(t)), (float) PIVOT_Y, (float) CZ); }
    /** height of the inner edge under the lip, where the gold runs over */
    private static double spill(double a) { return -2.12 * Math.sin(a) + LIP_Y * Math.cos(a); }
    /** inner radius at height y */
    private static double inner(double y) { return y < -2.1 ? 0 : K.mix(1.45, 2.12, K.cut((y + 2.1) / 4.1)); }

    /** a ring of flat faces between two circles; skip = leave the side with the lip open */
    private static void ring(Geo g, double r0, double y0, double r1, double y1, boolean out, boolean skip) {
        for (int i = 0; i < SIDES; i++) {
            if (skip && i == 0) continue;
            double a = Math.toRadians(i * 30 - 15), b = Math.toRadians(i * 30 + 15);
            double[] p = {Math.cos(a) * r0, y0, Math.sin(a) * r0}, q = {Math.cos(b) * r0, y0, Math.sin(b) * r0}, r = {Math.cos(b) * r1, y1, Math.sin(b) * r1}, s = {Math.cos(a) * r1, y1, Math.sin(a) * r1};
            if (out) g.face(q, p, s, r); else g.face(p, q, r, s);
        }
    }
    void crucible(Geo g, double t) {
        double a = tilt(t), px = CX + PIVOT_X + away(t), sin = Math.sin(a), cos = Math.cos(a);
        g.push().at(px, PIVOT_Y, CZ).turn(0, 0, -Math.toDegrees(a));
        g.paint(Props.NETHERITE, 0xFFB8B0B4, 0, 0.35);
        ring(g, 0, -2.75, 1.30, -2.75, false, false); ring(g, 1.30, -2.75, 1.85, -2.25, true, false); ring(g, 1.85, -2.25, 2.35, 1.3, true, false); // the body gets wider to the top
        g.paint(Props.BLACK_FLAT, 0xFFD08850, 0.022, 0.2); // the inside glows
        ring(g, 2.12, TOP_Y - 0.62, 2.12, TOP_Y, false, true); ring(g, inner(-2.1), -2.1, 2.12, TOP_Y - 0.62, false, false);
        g.paint(0, 0xFF8A8088, 0, 0.75); // thick rim
        ring(g, 2.35, 1.3, 2.72, 1.3, true, true); ring(g, 2.72, 1.3, 2.72, TOP_Y, true, true); ring(g, 2.72, TOP_Y, 2.12, TOP_Y, true, true);
        g.paint(0, 0xFF5C545C, 0, 0.75);
        ring(g, 2.13, -0.75, 2.24, -0.75, true, false); ring(g, 2.24, -0.75, 2.30, -0.30, true, false); ring(g, 2.30, -0.30, 2.13, -0.30, true, false);
        g.paint(Props.GOLD, 0xFFFFFFFF, 0.012, 1);
        for (int i = 0; i < SIDES; i++) { double b = Math.toRadians(i * 30); g.push().turn(0, -i * 30, 0); if (i != 0) g.cube(2.70, 1.65, 0, 0.09, 0.10, 0.10); g.cube(2.20, -0.52, 0, 0.09, 0.10, 0.10); g.pop(); } // rivets
        // the lip
        g.paint(0, 0xFF7A7078, 0, 0.75);
        g.box(2.05, 1.18, -0.66, LIP_X, LIP_Y, 0.66); g.box(2.05, 1.18, -0.86, LIP_X - 0.15, TOP_Y - 0.05, -0.60); g.box(2.05, 1.18, 0.60, LIP_X - 0.15, TOP_Y - 0.05, 0.86); g.box(2.05, 0.85, -0.5, LIP_X - 0.7, 1.18, 0.5);
        // gold that runs over the lip
        double deep = width(t) / 0.40;
        if (deep > 0) for (int i = 0; i < 13; i++) for (int j = -4; j < 4; j++) {
            double z0 = j * 0.125, wide = K.mix(0.55, 0.40, i / 12.0) * (0.35 + 0.65 * deep);
            if (Math.abs(z0 + 0.0625) > wide) continue;
            heat(g, 0.84 + 0.16 * (hash((int) Math.floor(i - t * 14), 9, j) - 0.4)); g.box(2.02 + i * 0.125, LIP_Y, z0, 2.02 + (i + 1) * 0.125, LIP_Y + 0.05 + 0.20 * deep * (1 - 0.3 * Math.pow(Math.abs(z0 + 0.0625) / wide, 2)), z0 + 0.125, 62);
        }
        // ears with pins
        for (int s = -1; s <= 1; s += 2) { g.paint(0, 0xFF6A626A, 0, 0.7); g.cube(0, 0, s * 2.45, 0.55, 0.55, 0.35); g.paint(Props.GOLD, 0xFFFFFFFF, 0.012, 1); g.cube(0, 0, s * 2.90, 0.24, 0.24, 0.16); }
        g.pop();
        // the gold inside stays level while the bucket tips
        double level = t > When.STOP ? spill(tilt(When.STOP)) - 0.1 - 0.5 * K.soft(t, When.STOP, When.STOP + 0.5) : Math.min(FULL, spill(a) + 0.03 + 0.35 * width(t)), c = 0.125;
        for (int i = -26; i < 30; i++) for (int j = -18; j < 18; j++) {
            double wx = (i + 0.5) * c, z = (j + 0.5) * c, lx = wx * cos - level * sin, ly = wx * sin + level * cos;
            boolean in = ly < TOP_Y && ly > -2.1 && Math.hypot(lx, z) < inner(ly) + 0.03 || lx > 1.9 && lx < 2.4 && Math.abs(z) < 0.60 && ly > LIP_Y - 0.05 && ly < TOP_Y;
            if (!in) continue;
            heat(g, 0.80 + 0.22 * (flow(wx * 1.7 - t * 1.2, z * 2.0, t) - 0.5) + 0.10 * (hash(i, 5, j) - 0.5));
            g.box(px + i * c, PIVOT_Y + level, CZ + j * c, px + (i + 1) * c, PIVOT_Y + level, CZ + (j + 1) * c, 2);
        }
        for (int s = -1; s <= 1; s += 2) chain(g, px, PIVOT_Y + 0.15, CZ + s * 2.9, px, 31, 1.7);
        chain(g, px + (-2.5 * cos + -1.6 * sin), PIVOT_Y + (2.5 * sin - 1.6 * cos), CZ, px - 4.5, 31, 1.2); // this one pulls its back up
    }
    static void chain(Geo g, double x, double y, double z, double topX, double topY, double big) {
        double len = Math.hypot(topX - x, topY - y), step = 0.46 * big;
        g.push().at(x, y, z).turn(0, 0, -Math.toDegrees(Math.atan2(topX - x, topY - y)));
        g.paint(Props.NETHERITE, 0xFFD8D0C8, 0, 0.7);
        for (int i = 0; i * step < len; i++) {
            double h = i * step, w = 0.15 * big, d = 0.05 * big;
            boolean e = (i & 1) == 0;
            for (int s = -1; s <= 1; s += 2) { if (e) g.box(s * w - d, h, -d, s * w + d, h + step + 0.1, d); else g.box(-d, h, s * w - d, d, h + step + 0.1, s * w + d); }
            if (e) { g.box(-w, h, -d, w, h + 0.08, d); g.box(-w, h + step + 0.02, -d, w, h + step + 0.1, d); } else { g.box(-d, h, -w, d, h + 0.08, w); g.box(-d, h + step + 0.02, -w, d, h + step + 0.1, w); }
        }
        g.pop();
    }

    // ---- the mold: a heavy stone tray, and a frame of the same stone on top of it that breaks at the last press
    static void frame(Geo g) {
        Voxels v = new Voxels(-19, 5, -12, 19, 12, 12);
        v.color(0, 0x85828A, 0, 0.55);
        for (int y = 6; y < 11; y++) for (int z = -11; z < 11; z++) for (int x = -18; x < 18; x++) {
            int ax = x < 0 ? -1 - x : x, az = z < 0 ? -1 - z : z;
            if (ax < 15 && az < 8 || y == 10 && (ax == 17 || az == 10)) continue;
            v.set(x, y, z, y == 10 ? Props.POLISHED : Props.SLATE);
        }
        for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) for (int y = 6; y < 9; y++) for (int k = 0; k < 4; k++) {
            v.set(s > 0 ? 18 : -19, y, e > 0 ? 10 - k : -11 + k, STEEL); v.set(s > 0 ? 17 - k : -18 + k, y, e > 0 ? 11 : -12, STEEL);
        }
        g.push().at(CX, TOP, CZ).normals(); v.draw(g, 0.1); g.pop();
    }
    /** light in the cracks of the frame: a few after the first hit, many after the second. side 0 front, 1 back, 2 left, 3 right */
    private static final java.util.List<double[]> CRACKS = new java.util.ArrayList<>();
    static {
        java.util.Random r = new java.util.Random(5);
        for (int c = 0; c < 26; c++) {
            int side = c % 4, half = side < 2 ? 28 : 17;
            double u = (r.nextDouble() * 2 - 1) * half * 0.9, v = c % 3 == 0 ? 17.4 : 9.7, a = v > 12 ? 270 : 90 + (r.nextDouble() - 0.5) * 60;
            for (int k = 0; k < 11; k++) { if (r.nextInt(3) == 0) a += (r.nextDouble() - 0.5) * 90; if (Math.abs(u) < half && v < 17.6 && v > 2) CRACKS.add(new double[]{side, Math.floor(u), Math.floor(v), c < 9 ? 0 : 1, k}); u += Math.cos(Math.toRadians(a)); v += Math.sin(Math.toRadians(a)); }
        }
    }
    void cracks(Geo g, double t) {
        double p = 1 / 16.0;
        for (double[] c : CRACKS) {
            double t0 = c[3] == 0 ? When.HIT1 : When.HIT2, k = K.go(t, t0 + 0.01 + c[4] * 0.008, t0 + 0.05 + c[4] * 0.008);
            if (k <= 0) continue;
            g.paint(0, 0xFFFFA030, (0.05 + 0.16 * K.hit(t, When.HIT1, 0.3) + 0.2 * K.hit(t, When.HIT2, 0.35) + 0.08 * K.go(t, When.HIGH, When.BLACK)) * k, 0);
            double u = c[1] * p, v = TOP + c[2] * p, o = c[2] > 15 ? 0.1 : 0;
            switch ((int) c[0]) {
                case 0 -> g.box(CX + u, v, CZ - 1.106 + o, CX + u + p, v + p, CZ - 1.08 + o, 4);
                case 1 -> g.box(CX + u, v, CZ + 1.08 - o, CX + u + p, v + p, CZ + 1.106 - o, 8);
                case 2 -> g.box(CX - 1.806 + o, v, CZ + u, CX - 1.78 + o, v + p, CZ + u + p, 16);
                default -> g.box(CX + 1.78 - o, v, CZ + u, CX + 1.806 - o, v + p, CZ + u + p, 32);
            }
        }
    }
    /** what is left of the frame: pieces that fly away with the last press, then lie on the anvil */
    static void rubble(Geo g, double t) {
        double q = t - When.BOOM;
        for (int i = 0; i < 44; i++) {
            double a = K.rnd(i, 430, 0, 6.283), v = K.rnd(i, 431, 2.5, 9), up = K.rnd(i, 432, 1, 5.5), s = K.rnd(i, 433, 0.05, 0.17), x = Math.cos(a) * (1.5 + v * q), z = Math.sin(a) * (0.9 + v * q), y = 0.9 + up * q - 8 * q * q;
            boolean stays = i % 3 == 0;
            if (stays) { x = (i % 2 == 0 ? 1 : -1) * K.rnd(i, 434, 1.95, 2.45); z = K.rnd(i, 435, -1.25, 1.2); y = s * 0.8; } else if (y < -4 || q > 1.1) continue;
            g.push().at(CX + x, TOP + y, CZ + z).turn(stays ? 0 : q * K.rnd(i, 436, -500, 500), i * 47, stays ? 0 : q * K.rnd(i, 437, -500, 500));
            g.paint(i % 2 == 0 ? Props.SLATE : Props.POLISHED, 0xFFFFFFFF, 0, 0); g.cube(0, 0, 0, s * 1.3, s * 0.8, s); g.pop();
        }
    }
    static void mold(Geo g) {
        Voxels v = new Voxels(-19, 0, -12, 19, 7, 12);
        v.color(0, 0x85828A, 0, 0.55);
        v.fill(-18, 0, -11, 18, 1, 11, Props.POLISHED);
        for (int y = 1; y < 6; y++) for (int z = -11; z < 11; z++) for (int x = -18; x < 18; x++) {
            int ax = x < 0 ? -1 - x : x, az = z < 0 ? -1 - z : z;
            if (ax < 15 && az < 8) continue;
            if (y == 5 && (ax == 17 || az == 10)) continue; // the upper edge is a little smaller
            v.set(x, y, z, y == 5 ? Props.POLISHED : y == 3 && (ax == 17 || az == 10) ? Props.BLACK_FLAT : Props.SLATE);
        }
        for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) for (int y = 0; y < 5; y++) for (int k = 0; k < 4; k++) { // iron on the corners
            int x = s > 0 ? 18 : -19, z = e > 0 ? 10 - k : -11 + k; v.set(x, y, z, STEEL);
            int x2 = s > 0 ? 17 - k : -18 + k, z2 = e > 0 ? 11 : -12; v.set(x2, y, z2, STEEL);
        }
        v.fill(-2, 2, -12, 2, 5, -11, Props.GOLD); v.fill(-2, 2, 11, 2, 5, 12, Props.GOLD); // Divan's sign
        g.push().at(CX, TOP, CZ).normals(); v.draw(g, 0.1); g.pop();
    }

    // ---- gold as pixels: seven tones from dark crust to white heat
    private static final int[] TONE = {0x5A1E08, 0x9C3608, 0xD25A0C, 0xF28416, 0xFFAA28, 0xFFCC50, 0xFFEDA0};
    private static final double[] SHINE = {0.004, 0.016, 0.036, 0.056, 0.076, 0.100, 0.150};
    private static void heat(Geo g, double h) { int i = (int) Math.max(0, Math.min(6, h * 7)); g.paint(0, 0xFF000000 | TONE[i], SHINE[i], 0.35); }
    private static double hash(int x, int y, int z) { return K.rnd(x * 73 + z * 911 + y * 7, 71); }
    /** soft noise 0..1 that flows */
    private static double flow(double x, double y, double t) { return 0.5 + 0.25 * Math.sin(x * 2.1 + 1.3 * Math.sin(y * 1.7 + t * 1.1) + t * 0.9) + 0.25 * Math.sin(y * 3.1 + 1.6 * Math.sin(x * 1.3 - t * 0.8) - t * 1.3); }

    // ---- the stream
    private static final double G = 7;
    static double width(double te) { return te < When.POUR || te > When.STOP ? 0 : 0.40 * K.mix(0.26, 1, K.soft(te, When.POUR, When.POUR + 0.45)) * K.mix(0.22, 1, K.soft(When.STOP - te, 0, 0.40)); }
    /** how long gold falls that leaves the lip at te */
    static double fall(double te) { double h = lip(te).y - (TOP + 0.8); return (-0.6 + Math.sqrt(0.36 + 4 * G * h)) / (2 * G); }
    static Vector3f parcel(double te, double s) { Vector3f p = lip(te); double vx = (CX - p.x) / fall(te); return p.add((float) (vx * s), (float) (-0.6 * s - G * s * s), 0); }
    /** 0..1: how much gold is arriving in the mold */
    static double arriving(double t) { double te = t - fall(Math.min(t - 0.6, When.STOP)); return Math.min(1, width(te) / 0.40); }

    void stream(Geo g, double t, double ground) {
        double px = 0.075;
        for (double s = 0; s < 1.1; ) {
            double ds = 0.105 / (0.9 + 2 * G * s), te = t - s, w = width(te);
            if (w > 0) {
                Vector3f a = parcel(te, s), b = parcel(te - ds, s + ds);
                if (a.y < ground) break;
                double r = w / Math.sqrt(1 + 1.9 * s) * (1 + 0.10 * Math.sin(te * 31) + 0.07 * Math.sin(te * 53 + 1)), low = Math.max(ground - 0.05, b.y - 0.01);
                int n = (int) Math.max(1, Math.ceil(r / px)), id = (int) Math.floor(te * 44);
                for (int i = -n; i < n; i++) for (int k = -n; k < n; k++) {
                    if (!round(i, k, r / px)) continue;
                    int sides = (round(i, k - 1, r / px) ? 0 : 4) | (round(i, k + 1, r / px) ? 0 : 8) | (round(i - 1, k, r / px) ? 0 : 16) | (round(i + 1, k, r / px) ? 0 : 32);
                    if (sides == 0) continue;
                    heat(g, 0.76 + 0.17 * (hash(i, id, k) - 0.4) + 0.08 * Math.sin(te * 17 + i));
                    g.box(a.x + i * px, low, a.z + k * px, a.x + (i + 1) * px, a.y + 0.012, a.z + (k + 1) * px, sides);
                }
            }
            s += ds;
        }
        // torn off drops: the last ones
        for (int i = 0; i < 4; i++) {
            double te = When.DROP - fall(When.STOP) - i * 0.055, s = t - te, size = i == 0 ? 0.085 : 0.045;
            if (s < 0) continue;
            Vector3f p = parcel(Math.min(te, When.STOP), s);
            if (p.y < ground) continue;
            heat(g, 0.86); g.cube(p.x + (i == 0 ? 0 : K.rnd(i, 400, -0.1, 0.1)), p.y, p.z, size * 0.9, size * (1.2 + s), size * 0.9);
        }
        // a glowing drop hangs on the lip
        if (t > When.STOP) { Vector3f p = lip(t); double q = t - When.STOP; heat(g, 0.75 - 0.25 * q); g.box(p.x - 0.12, p.y - 0.10 - 0.12 * Math.sin(Math.min(1.5, q * 2)), p.z - 0.10, p.x + 0.02, p.y + 0.02, p.z + 0.10); }
    }
    private static boolean round(int i, int k, double r) { double x = i + 0.5, z = k + 0.5; return x * x + z * z < r * r + 0.3; }

    // ---- what is in the mold. Heights are seen from the anvil.
    static double land() { return When.POUR + fall(When.POUR); }
    private static final int NX = 31, NZ = 20; // half size in pixels of 1/16
    private final double[][] high = new double[2 * NX + 2][2 * NZ + 2];

    private static double poured(double x, double z, double t) {
        double q = t - land(), end = When.STOP + fall(When.STOP) - land();
        if (q <= 0 || Math.abs(x) > IN_X || Math.abs(z) > IN_Z) return 0;
        double d = Math.hypot(x, z), k = K.cut(q / end), reach = 0.25 + 2.4 * K.out(q / 0.65) + 0.10 * Math.sin(Math.atan2(z, x) * 5 + 1);
        if (d > reach) return 0;
        double fill = K.mix(0.05, RIM - FLOOR - 0.01, K.cut(k / 0.86)), e = Math.pow(Math.abs(x) / IN_X, 4) + Math.pow(Math.abs(z) / IN_Z, 4), swell = 0.17 * K.soft(k, 0.78, 1) * Math.pow(Math.max(0, 1 - e), 0.5);
        double wave = (0.045 * Math.sin(d * 11 - t * 19) * Math.exp(-d * 1.3) + 0.022 * Math.sin(x * 4 + t * 5) * Math.sin(z * 5 - t * 4)) * (0.15 + 0.85 * arriving(t)) * (1 - 0.85 * K.soft(t, When.PRESS + 0.2, When.HIT1 - 0.3));
        double foot = 0.12 * arriving(t) * Math.exp(-d * d / 0.10);
        return FLOOR + fill * Math.min(1, (reach - d) / 0.12 + 0.35) + swell + wave + foot;
    }
    /** pressed flat: a little runs out between hammer and stone, less the second time */
    private static double pressed(int i, double x, double z) {
        double over = 0.15 - 0.08 * i + (0.08 - 0.05 * i) * Math.sin(x * 4.3 + i * 2) * Math.sin(z * 5.1 + 1 + i), dx = Math.abs(x) - IN_X, dz = Math.abs(z) - IN_Z, out = Math.max(dx, dz);
        if (out > over) return 0;
        return out > 0 ? RIM + 0.075 - 0.03 * i : HIGH[i] - 0.05 + 0.03 * Math.sin(x * 3 + i) * Math.sin(z * 4);
    }
    /** thick drops that ran over the edge: side (0 front, 1 back, 2 left, 3 right), place, half width, start, length */
    private static final double[][] DROPS = {{0, -1.12, 0.10, 11.45, 0.58}, {0, -0.94, 0.06, 11.55, 0.30}, {0, 0.44, 0.13, 11.62, 0.36}, {0, 0.84, 0.06, 13.02, 0.66}, {2, -0.30, 0.10, 11.55, 0.55}, {2, -0.12, 0.06, 13.02, 0.28}, {3, 0.15, 0.10, 11.6, 0.60}, {3, -0.40, 0.06, 13.03, 0.45}, {1, 0.5, 0.12, 11.6, 0.5}};
    private static double tongue(double x, double z, double t) {
        for (double[] d : DROPS) {
            double u = d[0] < 2 ? x : z, v = d[0] == 0 ? -z - IN_Z : d[0] == 1 ? z - IN_Z : d[0] == 2 ? -x - IN_X : x - IN_X, k = K.go(t, d[3], d[3] + 0.35);
            if (k > 0 && v > 0 && v < 0.31 * K.out(k) && Math.abs(u - d[1]) < d[2] * (v > 0.1 ? 1 : 1.5)) return RIM + 0.07;
        }
        return 0;
    }
    private static void drops(Geo g, double t) {
        double p = 1 / 16.0;
        for (double[] d : DROPS) {
            double q = t - d[3] - 0.22;
            if (q <= 0) continue;
            double len = d[4] * (1 - Math.exp(-1.6 * q)), cold = K.cut(q / 1.6);
            int n = (int) Math.max(1, Math.round(d[2] / p));
            for (int i = -n; i < n; i++) for (double y = 0; y < len; y += p) {
                double round = n == 1 ? 0 : Math.abs(i + 0.5) / n, end = len - 0.14 * round * round;
                if (n > 1 && y < len - 0.20 && y > 0.08 && round > 0.72) continue; // thin in the middle, heavy at the end
                if (y > end) continue;
                boolean head = y > len - 0.17;
                double thick = (head ? 0.125 : 0.07) * (1 - 0.45 * round * round), y1 = RIM + 0.04 - y, w0 = d[1] + i * p;
                heat(g, 0.86 - 0.42 * cold + (head ? 0.12 : 0) + 0.10 * (hash(i, (int) (y * 16), n) - 0.5) - 0.12 * round);
                double y0 = y1 - p, o = 1.1, ox = 1.8;
                switch ((int) d[0]) {
                    case 0 -> g.box(w0, y0, -o - thick, w0 + p, y1, -o);
                    case 1 -> g.box(w0, y0, o, w0 + p, y1, o + thick);
                    case 2 -> g.box(-ox - thick, y0, w0, -ox, y1, w0 + p);
                    default -> g.box(ox, y0, w0, ox + thick, y1, w0 + p);
                }
            }
        }
    }

    /** how hot the metal is as a whole */
    static double hot(double t) { return 0.71 + 0.05 * K.go(t, When.PRESS, When.HIT1) - 0.08 * K.go(t, When.HIT1, When.HIT2) - 0.10 * K.go(t, When.HIT2, When.BLACK) + 0.35 * K.hit(t, When.HIT1, 0.22) + 0.35 * K.hit(t, When.HIT2, 0.25); }

    /** how high the gold stands under the stream */
    static double level(double t) { return t < land() ? FLOOR + 0.02 : Math.max(FLOOR + 0.02, poured(0, 0, t) - 0.12); }

    void metal(Geo g, double t, double hammer) {
        if (t < land()) return;
        double px = 1 / 16.0, cap = hammer - TOP - 0.004, base = hot(t);
        boolean one = t >= When.HIT1, two = t >= When.HIT2;
        double k = K.go(t, two ? When.HIT2 : When.HIT1, (two ? When.HIT2 : When.HIT1) + 0.05);
        for (int i = 0; i < 2 * NX; i++) for (int j = 0; j < 2 * NZ; j++) {
            double x = (i - NX + 0.5) * px, z = (j - NZ + 0.5) * px, over = tongue(x, z, t), h = !one ? poured(x, z, t) : !two ? K.mix(poured(x, z, t), pressed(0, x, z), k) : K.mix(pressed(0, x, z), pressed(1, x, z), k);
            double ground = Math.abs(x) < IN_X && Math.abs(z) < IN_Z ? FLOOR : RIM;
            h = Math.min(Math.max(h, over), cap);
            high[i + 1][j + 1] = h <= ground + 0.004 ? 0 : Math.round(h * 40) / 40.0;
        }
        g.push().at(CX, TOP, CZ).normals();
        double still = K.soft(t, When.PRESS, When.PRESS + 0.8);
        drops(g, t);
        for (int i = 1; i <= 2 * NX; i++) for (int j = 1; j <= 2 * NZ; j++) {
            double h = high[i][j];
            if (h == 0) continue;
            double x0 = (i - 1 - NX) * px, z0 = (j - 1 - NZ) * px, x = x0 + px / 2, z = z0 + px / 2, d = Math.hypot(x, z);
            double edge = Math.max(Math.pow(Math.abs(x) / 1.55, 6), Math.pow(Math.abs(z) / 0.85, 6)), slow = t < When.PRESS ? t : When.PRESS + 0.35 * (t - When.PRESS), f = flow(x * 1.3 + 0.25 * slow, z * 1.6, slow);
            double vein = Math.abs(f - 0.5) * 2, skin = K.soft(t, land() + 0.5, When.PRESS + 0.6), top = base - 0.12 * edge - 0.30 * skin * K.soft((vein - 0.30) / 0.22) + 0.10 * (1 - skin) * (f - 0.5) + 0.07 * (hash(i, 3, j) - 0.5) - 0.17 * (1 - skin) + 0.46 * arriving(t) * Math.exp(-d * d * 7.0); // only where the stream lands it is almost white
            heat(g, top); g.box(x0, h, z0, x0 + px, h, z0 + px, 2);
            for (int s = 0; s < 4; s++) {
                double n = s == 0 ? high[i][j - 1] : s == 1 ? high[i][j + 1] : s == 2 ? high[i - 1][j] : high[i + 1][j];
                if (n == 0) n = Math.abs(x) < IN_X && Math.abs(z) < IN_Z ? FLOOR : RIM;
                for (double y = n; y < h - 0.001; y += 2 * px) { // the sides cool down first, light sits in the folds
                    double y1 = Math.min(h, y + 2 * px), c = h - n < 0.13 ? top - 0.05 : base - 0.06 - 0.22 * still * K.rnd(i * 57 + (int) (y * 16), 77) + 0.16 * K.cut(1 - (y - RIM) / 0.25);
                    heat(g, c); g.box(x0, y, z0, x0 + px, y1, z0 + px, 4 << s);
                }
            }
        }
        g.pop();
    }

    /** splashes and sparks where the stream lands */
    void splash(Geo g, Glow glow, double t, boolean low) {
        for (int i = 0; i < (low ? 40 : 130); i++) {
            double t0 = land() + i * (When.STOP + 0.7 - land()) / (low ? 40 : 130), q = t - t0;
            if (q < 0 || q > 0.75 || arriving(t0) < 0.1) continue;
            double a = K.rnd(i, 410, 0, 6.283), v = K.rnd(i, 411, 0.5, 2.6), up = K.rnd(i, 412, 1.5, 4.6), y = TOP + 0.95 + up * q - 7 * q * q, x = CX + Math.cos(a) * (0.2 + v * q), z = CZ + Math.sin(a) * (0.2 + v * q);
            if (y < TOP + 0.05) continue;
            if (i % 4 == 0) { double s = K.rnd(i, 413, 0.018, 0.042); heat(g, 0.95 - 0.7 * q); g.cube(x, y, z, s, s * 1.2, s); }
            else glow.line(0, x, y, z, x - Math.cos(a) * v * 0.03, y - (up - 14 * q) * 0.03, z - Math.sin(a) * v * 0.03, 0.013, K.mixColor(0xFFF0C0, 0xFF8A20, q / 0.75), 1 - q / 0.75, 11, 0);
        }
    }

    /** white steam that rises from the mold */
    static void steam(Glow glow, double t, double from, double until, double power, int color) {
        for (int i = 0; i < 60; i++) {
            double life = K.rnd(i, 420, 0.7, 1.5), q = (K.rnd(i, 421) * 1.5 + (t - from)) % 1.5, born = t - q;
            if (q > life || born < from || born > until) continue;
            double a = K.rnd(i, 422, 0, 6.283), r = K.rnd(i, 423, 0.7, 1.0) + 1.1 * q * K.rnd(i, 424, 0.3, 1);
            glow.dot(4, CX + Math.cos(a) * r * 1.7, TOP + 0.75 + 1.5 * q + 0.4 * q * q, CZ + Math.sin(a) * r, 0.30 + 0.9 * q, color, power * K.cut(q / 0.12) * (1 - q / life), 0.8, K.rnd(i, 425));
        }
    }
}
