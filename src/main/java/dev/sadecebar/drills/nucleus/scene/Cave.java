package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Tiles;
import dev.sadecebar.drills.nucleus.stage.Voxels;

/** A crystal cave with a still pool in the middle. The water is at height 0, everything stands above it, so it can be drawn a second time as the mirror picture. */
final class Cave {
    private Cave() {}
    private static final int TUFF = Tiles.id("tuff"), DRIP = Tiles.id("dripstone_block"), STONE = Tiles.id("stone"), SLATE = Props.SLATE, CALCITE = Tiles.id("calcite"), BASALT = Props.BASALT, ANDESITE = Tiles.id("andesite");
    /** the hole in the ceiling */
    static final double HX = -2.4, HZ = -2.2;
    /** the tip of the great crystal: here the drop hangs, straight above the water in front of the stone */
    static final double TX = 0, TY = 6.9, TZ = 1.55;
    static final double STAND = 0.25;

    static double noise(double x, double y, double z, int k) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), l = (int) Math.floor(z);
        double a = K.soft(x - i), b = K.soft(y - j), c = K.soft(z - l);
        return K.mix(K.mix(K.mix(at(i, j, l, k), at(i + 1, j, l, k), a), K.mix(at(i, j + 1, l, k), at(i + 1, j + 1, l, k), a), b), K.mix(K.mix(at(i, j, l + 1, k), at(i + 1, j, l + 1, k), a), K.mix(at(i, j + 1, l + 1, k), at(i + 1, j + 1, l + 1, k), a), b), c);
    }
    private static double at(int x, int y, int z, int k) { return K.rnd(x * 73 + z * 9176, y * 193 + k * 7919); }

    /** how far the pool reaches in this direction */
    static double shore(double x, double z) { double a = Math.atan2(z, x); return 5.3 + 0.9 * Math.sin(a * 3 + 0.8) + 0.5 * Math.sin(a * 5 + 2) + 0.35 * Math.sin(a * 9); }
    /** height of the ground */
    static double ground(double x, double z) {
        double r = Math.hypot(x, z), e = r - shore(x, z);
        if (e < 0) return -1;
        return 0.5 + 0.5 * Math.floor(Math.max(0, e * 0.42 + 1.5 * noise(x * 0.35, 0, z * 0.35, 3) - 0.9));
    }
    static boolean rock(double x, double y, double z) {
        double r = Math.hypot(x, z), g = ground(x, z);
        if (g > 0 && y < g) return true;
        double hole = Math.hypot(x - HX, z - HZ);
        if (hole < 1.25 + 0.5 * noise(x, y, z, 5) && y > 4) return false;
        double n = noise(x * 0.28, y * 0.28, z * 0.28, 1) * 0.65 + noise(x * 0.75, y * 0.75, z * 0.75, 2) * 0.35;
        double wide = 11.8 + 3.2 * (n - 0.5) * 2, high = 10.2 + 2.6 * (n - 0.5) * 2, k = r / wide;
        return k >= 1 || y > high * Math.pow(1 - Math.pow(k, 2.6), 0.62);
    }

    static void rocks(Geo g) {
        Voxels v = new Voxels(-31, 0, -31, 31, 28, 31);
        v.open = true;
        for (int y = 0; y < 28; y++) for (int z = -31; z < 31; z++) for (int x = -31; x < 31; x++) {
            double px = (x + 0.5) / 2, py = (y + 0.5) / 2, pz = (z + 0.5) / 2;
            if (!rock(px, py, pz)) continue;
            double a = noise(px * 0.30 + 40, py * 0.55, pz * 0.30, 11), b = noise(px * 0.9, py * 0.9, pz * 0.9, 12), near = 9;
            for (double[] c : CLUSTERS) near = Math.min(near, Math.hypot(Math.hypot(px - c[0], py - c[1]), pz - c[2]) / c[6]);
            int t = near < 0.62 + 0.25 * b ? CALCITE : near < 0.95 + 0.25 * b ? BASALT : py < 1.2 ? (b > 0.62 ? ANDESITE : STONE) : a > 0.60 ? TUFF : a > 0.52 ? DRIP : a < 0.30 ? STONE : SLATE;
            v.set(x, y, z, t);
        }
        v.draw(g, 0.5);
        // teeth of stone from the ceiling and the ground
        for (int i = 0; i < 74; i++) {
            double an = K.rnd(i, 20, 0, 6.283), r = Math.sqrt(K.rnd(i, 21)) * 9.6, x = Math.cos(an) * r, z = Math.sin(an) * r;
            if (Math.hypot(x - HX, z - HZ) < 2.3 || Math.hypot(x - TX, z - TZ) < 2.2) continue;
            double y = 3; while (y < 13 && !rock(x, y, z)) y += 0.25;
            if (y >= 13 || y < 4) continue;
            tooth(g, x, y + 0.3, z, -(0.8 + 2.6 * K.rnd(i, 22) * K.rnd(i, 23) + (r > 6 ? 0.8 : 0)), 0.20 + 0.34 * K.rnd(i, 24), i);
        }
        for (int i = 0; i < 26; i++) {
            double an = K.rnd(i, 30, 0, 6.283), r = K.rnd(i, 31, 6.6, 9.6), x = Math.cos(an) * r, z = Math.sin(an) * r, y = ground(x, z);
            if (y < 0) continue;
            tooth(g, x, y - 0.1, z, 0.5 + 1.5 * K.rnd(i, 32), 0.18 + 0.26 * K.rnd(i, 33), i + 100);
        }
        // small stones at the shore
        for (int i = 0; i < 90; i++) {
            double an = K.rnd(i, 40, 0, 6.283), x = Math.cos(an), z = Math.sin(an), r = shore(x, z) + K.rnd(i, 41, -0.75, 0.35), s = K.rnd(i, 42, 0.10, 0.30);
            g.paint(K.rnd(i, 43) < 0.5 ? STONE : TUFF);
            g.push().at(x * r, 0, z * r).turn(0, K.rnd(i, 44, 0, 90), 0); g.box(-s, 0, -s * 0.8, s, s * K.rnd(i, 45, 0.5, 1.2), s * 0.8, 62); g.pop();
        }
    }

    /** A cone of stone in steps. len < 0 hangs down. */
    private static void tooth(Geo g, double x, double y, double z, double len, double r, int seed) {
        g.paint(seed % 3 == 0 ? TUFF : seed % 3 == 1 ? DRIP : SLATE);
        int n = Math.max(4, (int) Math.round(Math.abs(len) / 0.22)); double ox = 0, oz = 0;
        for (int i = 0; i < n; i++) {
            double k = i / (double) n, w = Math.max(0.03, r * Math.pow(1 - k, 1.25) * (0.88 + 0.24 * K.rnd(i + seed * 31, 50))), y0 = y + len * k, y1 = y + len * (i + 1.35) / n;
            w = Math.round(w * 32) / 32.0; ox += (K.rnd(i + seed * 31, 51) - 0.5) * 0.05; oz += (K.rnd(i + seed * 31, 52) - 0.5) * 0.05;
            g.box(x + ox - w, Math.min(y0, y1), z + oz - w, x + ox + w, Math.max(y0, y1), z + oz + w);
        }
    }

    /** The flat stone you stand on, and three more on the way to the shore behind you. Cubes of an eighth of a block. */
    static void stones(Geo g) {
        double[][] at = {{0, 0, 1.25}, {0.35, -2.35, 0.62}, {-0.25, -3.95, 0.70}};
        for (int k = 0; k < at.length; k++) {
            int n = 12; Voxels v = new Voxels(-n, 0, -n, n, 2, n); v.open = true;
            for (int z = -n; z < n; z++) for (int x = -n; x < n; x++) {
                double a = Math.atan2(z + 0.5, x + 0.5), r = Math.hypot(x + 0.5, z + 0.5) / 8, e = at[k][2] * (1 + 0.09 * Math.sin(a * 3 + k) + 0.06 * Math.sin(a * 7 + 2 * k));
                if (r < e) v.set(x, 0, z, STONE);
                if (r < e - 0.10 - 0.05 * K.rnd(x + 50 * k, z)) v.set(x, 1, z, (x * 7 + z * 13 & 15) == 0 ? ANDESITE : STONE);
            }
            g.push().at(at[k][0], 0, at[k][1]).normals(); v.draw(g, 0.125); g.pop();
        }
    }

    static final int ROSE = 0xFF5AA0, VIOLET = 0x9560FF, SKY = 0x38BEFF, AMBER = 0xFFA238, CLEAR = 0xD6E6FF, JADE = 0x00A86B;
    /** x, y, z, direction: to the side x, to the side z (0, 0 = straight up), size, color, light */
    static final double[][] CLUSTERS = {
            {-6.6, 0.8, -4.6, 0.35, 0.20, -1, 1.55, VIOLET, 1.0}, {6.4, 0.8, -5.0, -0.30, 0.25, -1, 1.45, ROSE, 1.0}, {1.6, 0.8, -8.2, 0.05, 0.35, -1, 1.60, SKY, 1.0}, {-3.4, 0.7, -8.0, 0.15, 0.30, -1, 1.00, AMBER, 0.8},
            {9.4, 2.9, -1.2, -0.9, 0.0, -1, 1.15, AMBER, 0.9}, {-9.6, 3.4, -0.6, 0.9, 0.05, -1, 1.20, SKY, 0.9}, {-7.4, 0.8, 4.0, 0.25, -0.2, -1, 1.10, ROSE, 0.8}, {7.6, 0.8, 3.4, -0.25, -0.2, -1, 1.25, VIOLET, 0.9},
            {3.2, 0.8, 8.0, -0.05, -0.35, -1, 1.10, SKY, 0.8}, {-3.6, 0.8, 8.2, 0.1, -0.35, -1, 1.15, AMBER, 0.8}, {5.2, 7.4, -5.4, -0.4, 0.45, 1, 1.00, VIOLET, 0.7}, {-6.0, 6.9, 3.4, 0.5, -0.3, 1, 0.95, ROSE, 0.7}};

    /** One long crystal that grows out of 0, 0, 0 upwards: six sides, a pointed tip, brighter towards the top. */
    static void crystal(Geo g, double r, double len, int color, double own, double metal) {
        g.paint(Props.CRYSTAL, 0xFF000000 | color, own, metal);
        double tip = Math.min(len * 0.30, r * 1.55), body = len - tip;
        double[] y = {0, body * 0.45, body, len}, w = {r * 0.80, r * 0.94, r, r * 0.02}, o = {0.16, 0.55, 1.35};
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i, b = a + Math.PI / 3, s = i % 3 == 0 ? 1.75 : i % 3 == 1 ? 0.30 : 0.85, skew = i % 2 == 0 ? 0 : tip * 0.16;
            for (int k = 0; k < 3; k++) {
                double y0 = y[k] + (k == 2 ? -0 : 0), y1 = y[k + 1]; g.own = (float) (own * o[k] * s);
                g.face(new double[]{Math.cos(b) * w[k], y0, Math.sin(b) * w[k]}, new double[]{Math.cos(a) * w[k], y0, Math.sin(a) * w[k]}, new double[]{Math.cos(a) * w[k + 1], y1, Math.sin(a) * w[k + 1]}, new double[]{Math.cos(b) * w[k + 1], y1, Math.sin(b) * w[k + 1]});
            }
        }
    }

    /** A group of crystals. grow 0..1.4 = how big, own = how bright */
    static void cluster(Geo g, double[] c, int seed, double grow, double own) {
        g.push().at(c[0], c[1], c[2]);
        double tx = c[3], tz = c[4], tilt = Math.toDegrees(Math.atan(Math.hypot(tx, tz)));
        if (c[5] > 0) g.m.rotateX((float) Math.PI);
        double way = Math.atan2(tx, c[5] > 0 ? -tz : tz);
        g.m.rotateY((float) way).rotateX((float) Math.toRadians(Math.min(82, tilt * 1.25))).rotateY((float) -way);
        int n = 8;
        for (int i = 0; i < n; i++) {
            double k = i == 0 ? 1 : K.rnd(i + seed * 17, 60, 0.32, 0.78), r = c[6] * (i == 0 ? 0.30 : 0.11 + 0.17 * k), len = c[6] * (i == 0 ? 2.15 : 0.40 + 1.55 * k * k + 0.25 * k), an = i * 2.399 + seed, away = i == 0 ? 0 : c[6] * (0.20 + 0.36 * (1 - k)), g2 = K.cut(grow * 1.25 - 0.04 * i) * Math.max(1, grow);
            g.push().at(Math.cos(an) * away, -0.12, Math.sin(an) * away);
            double lean = i == 0 ? 4 : 9 + 26 * (1 - k) + 9 * K.rnd(i + seed * 17, 61);
            g.m.rotateY((float) -an).rotateZ((float) Math.toRadians(-lean)).rotateY((float) (an + i)); g.normals();
            crystal(g, r * Math.min(1, 0.5 + 0.5 * grow), len * g2, (int) c[7], own, 0.25);
            g.pop();
        }
        g.pop();
    }

    /** The great clear crystal that hangs from the ceiling, its tip is TX, TY, TZ. */
    static void heart(Geo g, double own, int color) {
        double[][] p = {{0, 0, 3.6, 0.46, 0, 0}, {0.50, -0.22, 2.4, 0.26, 9, -14}, {-0.46, -0.30, 2.6, 0.29, 10, 13}, {0.12, -0.62, 2.1, 0.24, 16, 2}, {-0.30, 0.42, 1.9, 0.20, -13, 8}, {0.42, 0.42, 1.6, 0.17, -12, -12}};
        for (double[] c : p) {
            g.push().at(TX + c[0], TY + 3.6, TZ + c[1]).turn(180 + c[4], 0, c[5]); crystal(g, c[3], c[2], color, own, 0.3); g.pop();
        }
    }

    /** The drop, like green glass: round below, a fine point above, the middle of the round part at 0, 0, 0. ex, ez = direction to the camera, for the bright rim and the small highlight. */
    static void drop(Geo g, double r, double stretch, double own, double ex, double ez) {
        int n = r < 0.05 ? 10 : 28, m = r < 0.05 ? 8 : 22; double[] y = new double[m + 1], w = new double[m + 1]; double e = Math.max(1e-6, Math.hypot(ex, ez)); ex /= e; ez /= e;
        for (int i = 0; i <= m; i++) { double a = Math.PI * i / m; y[i] = -Math.cos(a) * r; w[i] = Math.sin(a) * r; if (y[i] > 0) { double k = y[i] / r; y[i] *= 1 + 1.5 * stretch * k; w[i] *= 1 - 0.55 * stretch * k; } }
        g.paint(Props.CRYSTAL, 0xFF000000 | JADE, own, 0.2);
        for (int k = 0; k < m; k++) for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = a + Math.PI * 2 / n, x0 = Math.cos(a), z0 = Math.sin(a), x1 = Math.cos(b), z1 = Math.sin(b), mid = Math.sin(Math.PI * (k + 0.5) / m);
            double front = Math.max(0, ((x0 + x1) * ex + (z0 + z1) * ez) / 2 * mid), low = K.cut((0.45 - (k + 0.5) / m) / 0.45), high = K.cut(((k + 0.5) / m - 0.62) / 0.38);
            g.own = (float) (own * (0.16 + 1.05 * Math.pow(1 - front, 2.2) + 1.9 * low * low * front + 0.35 * high));
            g.face(new double[]{x1 * w[k], y[k], z1 * w[k]}, new double[]{x0 * w[k], y[k], z0 * w[k]}, new double[]{x0 * w[k + 1], y[k + 1], z0 * w[k + 1]}, new double[]{x1 * w[k + 1], y[k + 1], z1 * w[k + 1]});
        }
        // the highlight, up and to the left as you look at it
        g.paint(Props.CRYSTAL, 0xFFE4FFF2, own * 9, 0);
        double px = ez, pz = -ex;
        for (double[] h : new double[][]{{-0.42, 0.34, 0.105, 0.17}, {-0.30, 0.66, 0.05, 0.07}}) {
            double hx = (px * h[0] + ex * 0.93) * r, hz = (pz * h[0] + ez * 0.93) * r, hy = h[1] * r, a = h[2] * r, b = h[3] * r;
            g.face(new double[]{hx - px * a, hy - b, hz - pz * a}, new double[]{hx + px * a, hy - b, hz + pz * a}, new double[]{hx + px * a * 0.8, hy + b, hz + pz * a * 0.8}, new double[]{hx - px * a * 0.8, hy + b, hz - pz * a * 0.8});
            g.face(new double[]{hx + px * a, hy - b, hz + pz * a}, new double[]{hx - px * a, hy - b, hz - pz * a}, new double[]{hx - px * a * 0.8, hy + b, hz - pz * a * 0.8}, new double[]{hx + px * a * 0.8, hy + b, hz + pz * a * 0.8});
        }
    }
}
