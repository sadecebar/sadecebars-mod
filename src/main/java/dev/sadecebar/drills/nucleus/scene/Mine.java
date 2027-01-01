package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Tiles;
import dev.sadecebar.drills.nucleus.stage.Voxels;

import java.util.ArrayList;
import java.util.List;

/** The places and things of the Quick Claw: a long tunnel full of gems, the gem ores, the claws, the dark wall that is torn open, the hall at the end. The tunnel runs along +z, its floor is at height 0. */
final class Mine {
    private Mine() {}
    private static final int TUFF = Tiles.id("tuff"), DRIP = Tiles.id("dripstone_block"), STONE = Tiles.id("stone"), SLATE = Props.SLATE, BASALT = Props.BASALT, ANDESITE = Tiles.id("andesite"), COBBLED = Props.COBBLED;
    static final int AMBER = 0xFF9A2E, JADE = 0x1FD080, SKY = 0x38AEFF, VIOLET = 0xA060FF, RUBY = 0xFF4A5E, TOPAZ = 0xFFD23C;
    static final int[] ZONES = {AMBER, AMBER, JADE, SKY, VIOLET, RUBY, SKY, VIOLET, VIOLET};
    static final double Z0 = -10, Z1 = 48;

    static int zone(double z) { return ZONES[Math.max(0, Math.min(ZONES.length - 1, (int) Math.floor((z + 8) / 6.2)))]; }

    static boolean rock(double x, double y, double z) {
        if (y < 0) return true;
        double n = Cave.noise(x * 0.33, y * 0.33, z * 0.33, 21) * 0.6 + Cave.noise(x * 0.8, y * 0.8, z * 0.8, 22) * 0.4, end = K.soft(z, 34, 41);
        double wide = 2.75 + 1.7 * (n - 0.5) + 1.6 * end, high = 3.9 + 1.7 * (n - 0.5) + 1.8 * end;
        if (Math.abs(x) < 1.6 && y < 2.6) return false; // the way is always free
        if (y < 0.5 && Math.abs(x) > 1.6 && Cave.noise(x * 0.6, 3, z * 0.6, 23) > 0.52) return true; // rubble at the sides
        return Math.pow(Math.abs(x) / wide, 2.6) + Math.pow(y / high, 2.6) > 1;
    }

    /** x, y, z, direction x, direction z, -1 stands / 1 hangs, size, color, light: like Cave.CLUSTERS */
    static final List<double[]> CLUSTERS = new ArrayList<>();
    static {
        for (int i = 0; i < 54; i++) {
            double z = Z0 + 2 + (Z1 - Z0 - 4) * (i + 0.7 * K.rnd(i, 401)) / 54; int where = i % 5; // 0, 2 left; 1, 3 right; 4 ceiling
            double size = K.rnd(i, 402, 0.50, 0.92);
            if (where == 4) {
                double x = K.rnd(i, 403, -1.3, 1.3), y = 1.5; while (y < 7 && !rock(x, y, z)) y += 0.1;
                CLUSTERS.add(new double[]{x, y, z, -x * 0.2, 0.1, 1, size * 0.8, zone(z), 0.8});
            } else {
                int side = where % 2 == 0 ? -1 : 1; boolean low = where < 2; double y = low ? 0.05 : K.rnd(i, 404, 1.3, 2.6), x = 1.6; while (x < 6 && !rock(side * x, low ? 0.6 : y, z)) x += 0.1;
                if (low) CLUSTERS.add(new double[]{side * (x - 0.25), y, z, -side * 0.35, K.rnd(i, 405, -0.2, 0.2), -1, size * 1.15, zone(z), 1});
                else CLUSTERS.add(new double[]{side * x, y, z, -side * 1.7, K.rnd(i, 405, -0.4, 0.4), -1, size * 0.85, zone(z), 0.9});
            }
        }
    }

    /** The rock itself. gems: the crystals of one side, -1 left with the ceiling, 1 right. */
    static void tunnel(Geo g, Geo near) {
        int x1 = 13, y1 = 14, z0 = (int) (Z0 * 2), z1 = (int) (Z1 * 2);
        Voxels v = new Voxels(-x1, -1, z0, x1, y1, z1); v.inside = true;
        for (int y = -1; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = -x1; x < x1; x++) {
            double px = (x + 0.5) / 2, py = (y + 0.5) / 2, pz = (z + 0.5) / 2;
            if (!rock(px, py, pz)) continue;
            double a = Cave.noise(px * 0.30 + 40, py * 0.55, pz * 0.30, 24), b = Cave.noise(px * 0.9, py * 0.9, pz * 0.9, 25);
            int t = y < 0 ? (Math.abs(px) < 1.5 ? (b > 0.62 ? COBBLED : b < 0.34 ? STONE : TUFF) : COBBLED) : a > 0.60 ? TUFF : a > 0.52 ? DRIP : a < 0.32 ? BASALT : b > 0.70 ? COBBLED : SLATE;
            // where you run fast the rock is dark and even: light and dark blocks that rush by would flicker
            if (pz > 3.2 + 1.6 * b) t = y < 0 ? (b > 0.55 ? SLATE : COBBLED) : a > 0.56 ? COBBLED : a < 0.40 ? BASALT : SLATE;
            v.set(x, y, z, t);
        }
        // the rock on the left is a part of its own, so a camera can stand there and look in
        v.part = (x, y, z) -> y < 0 || x >= -3; v.draw(g, 0.5);
        v.part = (x, y, z) -> y >= 0 && x < -3; v.draw(near, 0.5);
        // small stones on the way
        for (int i = 0; i < 150; i++) {
            double z = K.rnd(i, 410, Z0, Z1), x = K.rnd(i, 411, 0.9, 2.3) * (i % 2 * 2 - 1), s = K.rnd(i, 412, 0.05, 0.17);
            g.paint(i % 3 == 0 ? COBBLED : i % 3 == 1 ? STONE : TUFF); g.push().at(x, 0, z).turn(0, K.rnd(i, 413, 0, 90), 0); g.box(-s, 0, -s * 0.8, s, s * K.rnd(i, 414, 0.5, 1.1), s * 0.8, 62); g.pop();
        }
    }
    /** Gems that sit in the rock like in an ore: small cubes on every face that can be seen from inside. side -1 left, 1 right. */
    private static void pockets(Geo g, int side, double from, double to, double power) {
        double e = 0.125;
        for (int z = (int) (from * 2) + 1; z < to * 2 - 1; z++) for (int y = 0; y < 13; y++) for (int x = side < 0 ? -12 : 0; x < (side < 0 ? 0 : 12); x++) {
            double px = (x + 0.5) / 2, py = (y + 0.5) / 2, pz = (z + 0.5) / 2;
            if (!rock(px, py, pz) || Cave.noise(px * 0.7, py * 0.7, pz * 0.7, 26) < 0.60) continue;
            int[][] f = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
            for (int[] n : f) {
                if (rock(px + n[0] * 0.5, py + n[1] * 0.5, pz + n[2] * 0.5)) continue;
                for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) {
                    double u = (a - 1.5) * e, v = (b - 1.5) * e, cx = px + n[0] * 0.25 + (n[0] == 0 ? u : 0), cy = py + n[1] * 0.25 + (n[1] == 0 ? (n[0] == 0 ? v : u) : 0), cz = pz + n[2] * 0.25 + (n[2] == 0 ? v : 0);
                    double q = Cave.noise(cx * 2.6, cy * 2.6, cz * 2.6, 28); if (q < 0.56) continue;
                    int k = a + b * 4 + x * 57 + y * 131 + z * 917; double high = 0.02 + 0.09 * K.cut((q - 0.56) / 0.25), calm = pz > 4 ? 0.55 : 1;
                    g.paint(Props.CRYSTAL, 0xFF000000 | K.mixColor(zone(pz), 0xFFFFFF, 0.22 * K.rnd(k, 1)), calm * power * (0.012 + 0.050 * K.rnd(k, 2) * K.rnd(k, 3)), 0.3);
                    g.cube(cx, cy, cz, n[0] == 0 ? e / 2 : high, n[1] == 0 ? e / 2 : high, n[2] == 0 ? e / 2 : high);
                }
            }
        }
    }
    static void gems(Geo g, int side, double from, double to, double power) {
        pockets(g, side, from, to, power);
        for (int i = 0; i < CLUSTERS.size(); i++) { double[] c = CLUSTERS.get(i); if (c[2] < from || c[2] > to) continue; if ((c[0] > 0 && c[5] < 0 ? 1 : -1) == side) Cave.cluster(g, c, i + 60, 1, power * 0.050 * c[8]); }
    }

    /** One block of ore, the middle at 0, 0, 0: dark stone with pockets of gem and three crystals. */
    static void ore(Geo g, int seed, int color, double size, double power) {
        int n = 10; Voxels v = new Voxels(-n / 2, -n / 2, -n / 2, n / 2, n / 2, n / 2); v.ownTile = Props.CRYSTAL;
        for (int k = 0; k < 4; k++) v.color(k, K.mixColor(color, 0xFFFFFF, 0.10 * k), power * (0.030 + 0.014 * k), 0.3);
        for (int y = -5; y < 5; y++) for (int z = -5; z < 5; z++) for (int x = -5; x < 5; x++) {
            double r = Math.pow(Math.pow(Math.abs(x + 0.5) / 5, 5) + Math.pow(Math.abs(y + 0.5) / 5, 5) + Math.pow(Math.abs(z + 0.5) / 5, 5), 0.2), q = Cave.noise(x * 0.42 + seed * 9, y * 0.42, z * 0.42, 27);
            if (r > 0.99 + 0.10 * (q - 0.4)) continue;
            v.set(x, y, z, q > 0.52 ? Voxels.OWN + (int) (4 * K.rnd(x * 31 + y * 7 + seed, z)) : q > 0.47 ? BASALT : K.rnd(x + seed, y * 13 + z) < 0.25 ? COBBLED : SLATE);
        }
        v.draw(g, size / n);
        double[][] at = {{-0.18, 0.40, -0.16, 10, 0, 14}, {0.20, 0.42, 0.10, -8, 0, -16}, {-0.42, 0.06, -0.22, 0, 0, 68}, {0.12, 0.05, -0.44, -72, 0, 8}};
        for (int i = 0; i < at.length; i++) { double[] a = at[i]; g.push().at(a[0] * size, a[1] * size, a[2] * size).turn(a[3], a[4], a[5]); Cave.crystal(g, size * K.rnd(i + seed * 5, 420, 0.09, 0.14), size * K.rnd(i + seed * 5, 421, 0.34, 0.52), color, power * 0.055, 0.25); g.pop(); }
    }

    /** One paw of three curved claws. The knuckles at 0, 0, 0, the claws point to +z and bend down. heat 0..1 = how much the edges glow. */
    static void paw(Geo g, double size, double spread, double heat) {
        g.push().scale(size);
        // white fur with pink pads below, like the prize
        g.paint(Props.QUARTZ, 0xFFD6CEC6, 0.004, 0); g.box(-0.30, -0.10, -0.26, 0.30, 0.13, 0.02); g.box(-0.24, -0.08, -0.36, 0.24, 0.10, -0.26);
        g.paint(0, 0xFFE07FB4, 0.008, 0); g.box(-0.15, -0.125, -0.22, 0.15, -0.10, -0.05);
        for (int i = -1; i < 2; i++) {
            g.push().at(i * 0.205, 0, 0.05).turn(0, i * 8 * spread, 0);
            g.paint(Props.QUARTZ, 0xFFE4DCD2, 0.004, 0); g.box(-0.092, -0.095, -0.05, 0.092, 0.105, 0.085); g.paint(0, 0xFFE07FB4, 0.008, 0); g.box(-0.05, -0.115, -0.02, 0.05, -0.095, 0.06);
            // the blade in 9 pieces along a curve
            double y = 0, z = 0.04, a = 16; int n = 9; double long_ = i == 0 ? 0.098 : 0.086;
            double[] p = null;
            for (int k = 0; k <= n; k++) {
                double u = k / (double) n, w = 0.062 * Math.pow(1 - u, 0.62) + 0.003, h = 0.088 * Math.pow(1 - u, 0.72) + 0.004, r = Math.toRadians(a), ux = -Math.sin(r), uy = Math.cos(r); // up direction: (z, y) = (-sin, cos)
                double[] q = {w, y + uy * h, z + ux * h, y - uy * h, z - ux * h};
                if (p != null) {
                    double own = 0.010 + heat * (0.05 + 0.30 * u * u);
                    int c = K.mixColor(K.mixColor(0xFFF2DC, 0x4A3A34, 0.9 * (1 - heat) * Math.pow(1 - u, 1.2)), 0xFFB050, heat * 0.7);
                    double[] a0 = {-p[0], p[1], p[2]}, b0 = {p[0], p[1], p[2]}, c0 = {0, p[3], p[4]}, a1 = {-q[0], q[1], q[2]}, b1 = {q[0], q[1], q[2]}, c1 = {0, q[3], q[4]};
                    g.paint(Props.QUARTZ, 0xFF000000 | c, own * 0.6, 0.35); g.face(b0, a0, a1, b1); // the back
                    g.paint(Props.QUARTZ, 0xFF000000 | c, own, 0.35); g.face(a0, c0, c1, a1); g.face(c0, b0, b1, c1); // two sides that meet in the edge
                }
                p = q; y += Math.sin(r) * long_; z += Math.cos(r) * long_; a -= 13.5;
            }
            g.pop();
        }
        g.pop();
    }

    // ---- the dark wall
    static final int WX = 46, WY = 26; static final double WS = 1 / 16.0;
    /** the three tears, as lines from the upper right to the lower left */
    static final double[][] TEARS = {{0.55, 1.22, -0.72, -1.12, 0.105}, {1.38, 1.10, 0.10, -1.26, 0.125}, {-0.28, 1.26, -1.56, -0.94, 0.095}};
    /** how deep inside a tear a point is: above 0 = open. grow 0..1.15 = how far it has run */
    static double tear(int i, double x, double y, double grow, double wide) {
        double[] t = TEARS[i]; double dx = t[2] - t[0], dy = t[3] - t[1], l2 = dx * dx + dy * dy, u = ((x - t[0]) * dx + (y - t[1]) * dy) / l2;
        if (u <= 0 || u >= 1 || u >= grow) return -1;
        double d = Math.abs(((x - t[0]) * dy - (y - t[1]) * dx) / Math.sqrt(l2) - 0.10 * Math.sin(Math.PI * u));
        return t[4] * wide * Math.pow(Math.sin(Math.PI * u), 0.6) * K.soft((grow - u) / 0.15) * (0.72 + 0.56 * Cave.noise(u * 13, i * 5, 0, 31)) - d;
    }

    /** The hall at the end: the floor is sand and gravel, crystals stand in a half circle behind. */
    static final double[][] HALL = {{-3.9, 0, -4.6, 0.30, 0.15, -1, 1.35, AMBER, 1.0}, {3.7, 0, -4.9, -0.25, 0.15, -1, 1.45, TOPAZ, 0.9}, {0.4, 0, -7.4, 0, 0.2, -1, 1.5, AMBER, 1.0}, {-6.4, 0, -1.8, 0.4, 0, -1, 1.1, RUBY, 0.8}, {6.2, 0, -1.6, -0.4, 0, -1, 1.15, VIOLET, 0.8}};
    static void hall(Geo g) {
        int r = 20; Voxels v = new Voxels(-r, -1, -24, r, 18, 12); v.inside = true;
        for (int y = -1; y < 18; y++) for (int z = -24; z < 12; z++) for (int x = -r; x < r; x++) {
            double px = (x + 0.5) / 2, py = (y + 0.5) / 2, pz = (z + 0.5) / 2, n = Cave.noise(px * 0.33, py * 0.33, pz * 0.33, 33) * 0.6 + Cave.noise(px * 0.8, py * 0.8, pz * 0.8, 34) * 0.4;
            double e = Math.pow(Math.hypot(px / 7.4, (pz + 2.2) / 7.8), 2.4) + Math.pow(Math.max(0, py) / 7.2, 2.4);
            if (y >= 0 && e < 1 + 0.55 * (n - 0.5)) continue;
            v.set(x, y, z, y < 0 ? (n > 0.55 ? DRIP : TUFF) : n > 0.58 ? TUFF : n < 0.40 ? BASALT : SLATE);
        }
        v.draw(g, 0.5);
        Voxels m = new Voxels(-14, 0, -14, 14, 2, 14); m.open = true; // a low heap of sand in the middle
        for (int y = 0; y < 2; y++) for (int z = -14; z < 14; z++) for (int x = -14; x < 14; x++) if (Math.hypot(x + 0.5, z + 0.5) < 12.5 - 4.6 * y + 2.4 * (Cave.noise(x * 0.3, y, z * 0.3, 35) - 0.5)) m.set(x, y, z, DRIP);
        g.push(); m.draw(g, 1 / 16.0); g.pop();
        for (int i = 0; i < HALL.length; i++) Cave.cluster(g, HALL[i], i + 130, 1, 0.017 * HALL[i][8]);
        for (int i = 0; i < 70; i++) {
            double a = K.rnd(i, 430, 0, 6.283), d = K.rnd(i, 431, 0.75, 5.5), x = Math.cos(a) * d, z = Math.sin(a) * d - 0.4, s = K.rnd(i, 432, 0.03, 0.10) * (0.6 + 0.15 * d);
            g.paint(i % 3 == 0 ? COBBLED : i % 3 == 1 ? STONE : TUFF); g.push().at(x, 0, z).turn(0, K.rnd(i, 433, 0, 90), 0); g.box(-s, 0, -s * 0.8, s, s * K.rnd(i, 434, 0.5, 1.1), s * 0.8, 62); g.pop();
        }
    }
}
