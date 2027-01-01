package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;

/** The Shattered Locket: the real cube of the game with its real picture. One unit = one pixel of the cube, it is 8 wide, the middle is at 0. Also the ice around it and the coins of the big win. */
final class Locket {
    private static final int ICE = Tiles.id("blue_ice"), WHITE = Tiles.id("white");
    private static final int[] AROUND = {8, 16, 24, 0}; // where the four sides are in the picture: front, its left, back, right
    private final Head cube;

    Locket(net.minecraft.world.item.ItemStack real) { cube = new Head(real); }
    com.mojang.blaze3d.textures.GpuTextureView skin() { return cube.picture(); }
    /** One side of the cube, x to the right and y up, seen from outside. */
    private static void side(Geo t, int u, int v, double half, double z) {
        double e = 0.02; // stays inside of its part of the picture
        t.corner(-half, -half, z, 0, 0, 1, (u + e) / 64, (v + 8 - e) / 64, 1); t.corner(half, -half, z, 0, 0, 1, (u + 8 - e) / 64, (v + 8 - e) / 64, 1); t.corner(half, half, z, 0, 0, 1, (u + 8 - e) / 64, (v + e) / 64, 1); t.corner(-half, half, z, 0, 0, 1, (u + e) / 64, (v + e) / 64, 1);
    }
    /** front = the side that looks to +z (0 = the front of the head) */
    void draw(Geo t, double size, int front, int color, double own, double metal) {
        t.push(); t.scale(size); t.paint(0, color, own, metal);
        for (int l = 0; l < 2; l++) { // the second layer lies a little further out
            int u = l * 32; double h = l == 0 ? 4 : 4.25;
            for (int k = 0; k < 4; k++) { t.push(); t.turn(0, 90 * k, 0); side(t, u + AROUND[(front + k) % 4], 8, h, h); t.pop(); }
            t.push(); t.turn(-90, 0, 0); side(t, u + 8, 0, h, h); t.pop(); t.push(); t.turn(90, 0, 0); side(t, u + 16, 0, h, h); t.pop();
        }
        t.pop();
    }
    private static final double[][] CUT = {{-6.6, -3.1, 0.6, 3.4, 6.5}, {-6.4, -2.4, 0.9, 6.6}, {-6.5, -3.3, -0.2, 3.0, 6.6}};
    /** A lump of ice out of many pieces. crack = how wide the gaps are, glow = the golden light in them, left 0..1 = how many pieces still are there, away = how far they have jumped off */
    static void ice(Geo g, double size, double crack, double glow, double left, double away) {
        g.push(); g.scale(size); int i = 0;
        if (glow > 0) { g.paint(WHITE, 0xFFFFC24E, glow, 0); g.box(-6.25, -6.1, -6.2, 6.2, 6.25, 6.25); }
        for (int a = 0; a < 4; a++) for (int b = 0; b < 3; b++) for (int c = 0; c < 4; c++) {
            if (a > 0 && a < 3 && b == 1 && c > 0 && c < 3) continue; // inside
            i++; if (K.rnd(i, 90) > left) continue;
            double x = (CUT[0][a] + CUT[0][a + 1]) / 2, y = (CUT[1][b] + CUT[1][b + 1]) / 2, z = (CUT[2][c] + CUT[2][c + 1]) / 2, out = 1 + away * (0.4 + K.rnd(i, 91)), bump = 0.25 + 0.75 * K.rnd(i, 92);
            g.push(); g.at(x * out, y * out, z * out).turn((K.rnd(i, 93) - 0.5) * (7 + 90 * away), (K.rnd(i, 94) - 0.5) * (7 + 90 * away), (K.rnd(i, 95) - 0.5) * (7 + 90 * away));
            g.paint(ICE, K.mixColor(0xD6EAFF, 0xF4FAFF, K.rnd(i, 96)) | 0xFF000000, 0.006, 0.1);
            double w = (CUT[0][a + 1] - CUT[0][a]) / 2 - crack, h = (CUT[1][b + 1] - CUT[1][b]) / 2 - crack, d = (CUT[2][c + 1] - CUT[2][c]) / 2 - crack, more = crack + bump * 0.45; // only the outside is bumpy, the gaps stay open
            g.box(-w - (a == 0 ? more : 0), -h - (b == 0 ? more : 0), -d - (c == 0 ? more : 0), w + (a == 3 ? more : 0), h + (b == 2 ? more : 0), d + (c == 3 ? more : 0)); g.pop();
        }
        g.pop();
    }
    /** The same lump while a hand moves the ice away, from left to right, one group of pieces with every move. What is in it is only light. strokes = when the moves begin, sweep = how long one takes */
    static void cleared(Geo g, double size, double crack, double glow, double[] strokes, double sweep, double t) {
        g.push(); g.scale(size); int i = 0;
        if (glow > 0) { g.paint(WHITE, 0xFFFFBE62, glow, 0); g.box(-5.6, -5.5, -5.5, 5.5, 5.6, 5.6); }
        for (int a = 0; a < 4; a++) for (int b = 0; b < 3; b++) for (int c = 0; c < 4; c++) {
            if (a > 0 && a < 3 && b == 1 && c > 0 && c < 3) continue; // inside
            i++; int n = b == 2 && (c == 3 || c == 2 && a < 2) ? 0 : b == 2 && c == 2 || b == 1 && c == 3 ? 1 : c == 3 || a == 0 && b > 0 ? 2 : b == 2 || a == 3 && b == 1 ? 3 : 4;
            double q = Math.max(0, t - strokes[n] - sweep * (0.18 + 0.60 * a / 3.0) - 0.04 * K.rnd(i, 97)); if (q > 0.9) continue;
            double x = (CUT[0][a] + CUT[0][a + 1]) / 2, y = (CUT[1][b] + CUT[1][b + 1]) / 2, z = (CUT[2][c] + CUT[2][c + 1]) / 2, bump = 0.25 + 0.75 * K.rnd(i, 92), k = q * 420;
            g.push(); g.at(x + q * K.rnd(i, 91, 26, 62), y + q * K.rnd(i, 98, 8, 34) - 115 * q * q, z + q * K.rnd(i, 99, 6, 30)).turn((K.rnd(i, 93) - 0.5) * (7 + 2 * k), (K.rnd(i, 94) - 0.5) * (7 + 2 * k), (K.rnd(i, 95) - 0.5) * 7 - k * K.rnd(i, 89, 0.4, 1.0));
            g.paint(ICE, K.mixColor(0xD6EAFF, 0xF4FAFF, K.rnd(i, 96)) | 0xFF000000, 0.006, 0.1);
            double w = (CUT[0][a + 1] - CUT[0][a]) / 2 - crack, h = (CUT[1][b + 1] - CUT[1][b]) / 2 - crack, d = (CUT[2][c + 1] - CUT[2][c]) / 2 - crack, more = crack + bump * 0.45;
            g.box(-w - (a == 0 ? more : 0), -h - (b == 0 ? more : 0), -d - (c == 0 ? more : 0), w + (a == 3 ? more : 0), h + (b == 2 ? more : 0), d + (c == 3 ? more : 0)); g.pop();
        }
        g.pop();
    }
    /** A round golden coin, 1 wide, it lies with its face to z. */
    static void coin(Geo g, double own) {
        g.paint(WHITE, 0xFFFFB92E, own, 0.55); g.cube(0, 0, 0, 0.30, 0.50, 0.075); g.cube(0, 0, 0, 0.50, 0.30, 0.075); g.cube(0, 0, 0, 0.41, 0.41, 0.075);
        g.paint(WHITE, 0xFFEE9C1C, own * 0.6, 0.5); g.cube(0, 0, 0, 0.29, 0.29, 0.086); g.paint(WHITE, 0xFFFFDC78, own * 1.4, 0.5); g.cube(0, 0, 0, 0.08, 0.21, 0.105);
    }
}
