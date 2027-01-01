package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import org.joml.Vector3f;

import java.util.Map;

/** Heavy letters out of gold blocks that stand in the scene, my own small font: 7 wide, 9 high, strokes 2 thick. */
final class Letters {
    private Letters() {}
    private static final Map<Character, String[]> FONT = Map.ofEntries(
            Map.entry('F', new String[]{"#######", "#######", "##.....", "##.....", "######.", "######.", "##.....", "##.....", "##....."}),
            Map.entry('B', new String[]{"######.", "#######", "##...##", "##...##", "######.", "##...##", "##...##", "#######", "######."}),
            Map.entry('A', new String[]{".#####.", "#######", "##...##", "##...##", "#######", "#######", "##...##", "##...##", "##...##"}),
            Map.entry('C', new String[]{".#####.", "#######", "##...##", "##.....", "##.....", "##.....", "##...##", "#######", ".#####."}),
            Map.entry('D', new String[]{"######.", "#######", "##...##", "##...##", "##...##", "##...##", "##...##", "#######", "######."}),
            Map.entry('E', new String[]{"#######", "#######", "##.....", "#####..", "#####..", "##.....", "##.....", "#######", "#######"}),
            Map.entry('G', new String[]{".#####.", "#######", "##...##", "##.....", "##.####", "##.####", "##...##", "#######", ".#####."}),
            Map.entry('P', new String[]{"######.", "#######", "##...##", "##...##", "#######", "######.", "##.....", "##.....", "##....."}),
            Map.entry('R', new String[]{"######.", "#######", "##...##", "##...##", "#######", "######.", "##.###.", "##..###", "##...##"}),
            Map.entry('H', new String[]{"##...##", "##...##", "##...##", "#######", "#######", "##...##", "##...##", "##...##", "##...##"}),
            Map.entry('T', new String[]{"######", "######", "..##..", "..##..", "..##..", "..##..", "..##..", "..##..", "..##.."}),
            Map.entry('I', new String[]{"####", "####", ".##.", ".##.", ".##.", ".##.", ".##.", "####", "####"}),
            Map.entry('J', new String[]{"..#####", "..#####", "....##.", "....##.", "....##.", "....##.", "##..##.", "######.", ".####.."}),
            Map.entry('K', new String[]{"##...##", "##..###", "##.###.", "#####..", "####...", "#####..", "##.###.", "##..###", "##...##"}),
            Map.entry('L', new String[]{"##....", "##....", "##....", "##....", "##....", "##....", "##....", "######", "######"}),
            Map.entry('N', new String[]{"##...##", "###..##", "####.##", "#######", "##.####", "##..###", "##...##", "##...##", "##...##"}),
            Map.entry('O', new String[]{".#####.", "#######", "##...##", "##...##", "##...##", "##...##", "##...##", "#######", ".#####."}),
            Map.entry('Q', new String[]{".#####.", "#######", "##...##", "##...##", "##...##", "##.#.##", "##.####", "######.", ".###.##"}),
            Map.entry('S', new String[]{".######", "#######", "##.....", "######.", ".######", ".....##", ".....##", "#######", "######."}),
            Map.entry('U', new String[]{"##...##", "##...##", "##...##", "##...##", "##...##", "##...##", "##...##", "#######", ".#####."}),
            Map.entry('V', new String[]{"##...##", "##...##", "##...##", "##...##", "##...##", "##...##", ".##.##.", ".#####.", "..###.."}),
            Map.entry('W', new String[]{"##...##", "##...##", "##...##", "##.#.##", "##.#.##", "#######", "#######", "###.###", "##...##"}),
            Map.entry('Y', new String[]{"##...##", "##...##", "##...##", ".##.##.", ".#####.", "..###..", "...#...", "..###..", "..###.."}),
            Map.entry('\'', new String[]{"##", "##", ".#", "#.", "..", "..", "..", "..", ".."}));

    static int width(String s) { int w = 0; for (char c : s.toCharArray()) w += c == ' ' ? 5 : FONT.get(c)[0].length() + 1; return w - 1; }

    /** q = seconds since the slam. Fixed to the camera, lower third. */
    static void title(Scene s, String text, double q, int color, int light) { title(s, text, q, Props.GOLD, 0xFFFFFF, 0xFFB648, 1, 0.055, 0.75, light, 0.76, 0.335); }
    /** tile and the two colors from top to bottom, how dark the sides are, how much they shine by themselves, how metallic, how wide, how far below the middle */
    static void title(Scene s, String text, double q, int tile, int top, int low, double side, double own, double metal, int light, double full, double down) {
        s.shot.bloom *= 1 - 0.35 * K.go(q, 0.05, 0.4);
        double k = K.go(q, -0.09, 0), size = q < 0 ? K.mix(1.9, 0.95, K.in(k)) : K.mix(0.95, 1.0, K.soft(q / 0.12)), dist = s.titleDist;
        Vector3f d = new Vector3f(s.shot.look).sub(s.shot.cam).normalize(), r = new Vector3f(d).cross(0, 1, 0).normalize(), u = new Vector3f(r).cross(d);
        double high = 2 * dist * Math.tan(Math.toRadians(s.shot.lens / 2)), wide = high * 16 / 9, px = wide * full / width(text) * size;
        Vector3f mid = new Vector3f(s.shot.cam).fma((float) dist, d).fma((float) (-high * down), u);
        Geo g = s.g;
        org.joml.Matrix4f m = new org.joml.Matrix4f(r.x, r.y, r.z, 0, u.x, u.y, u.z, 0, -d.x, -d.y, -d.z, 0, mid.x, mid.y, mid.z, 1);
        g.push(); g.m.mul(m); g.normals();
        int w = width(text), x = 0, n = 0;
        for (char c : text.toCharArray()) {
            if (c == ' ') { x += 5; continue; }
            String[] f = FONT.get(c);
            double lx = x + f[0].length() / 2.0 - w / 2.0;
            for (int row = 0; row < 9; row++) for (int col = 0; col < f[row].length(); col++) {
                if (f[row].charAt(col) != '#') continue;
                double x0 = (x + col - w / 2.0) * px, y0 = (4.5 - row - 1) * px, depth = 1.7 * px;
                int sides = 8;
                if (!at(f, row, col - 1)) sides |= 16; if (!at(f, row, col + 1)) sides |= 32; if (!at(f, row - 1, col)) sides |= 2; if (!at(f, row + 1, col)) sides |= 1;
                g.paint(tile, K.mixColor(top, low, row / 9.0) | 0xFF000000, own + 0.3 * own / 0.055 * K.hit(q, 0, 0.12), metal);
                if (side >= 1) g.box(x0, y0, -depth, x0 + px, y0 + px, 0, sides);
                else {
                    g.box(x0, y0, -depth, x0 + px, y0 + px, 0, 8);
                    g.paint(tile, K.mixColor(0, K.mixColor(top, low, row / 9.0), side) | 0xFF000000, own * side, metal); g.box(x0, y0, -depth, x0 + px, y0 + px, 0, sides & ~8);
                }
                g.paint(Props.BLACK_FLAT, tile == Props.GOLD ? 0xFF0C0502 : 0xFF020806, 0, 0); // dark edge behind, so it can be read on every background
                g.box(x0 - px * 0.7, y0 - px * 0.7, -depth * 1.3, x0 + px * 1.7, y0 + px * 1.7, -depth, 63 & ~4);
            }
            x += f[0].length() + 1; n++;
        }
        g.pop();
        double near = dist / 2; Vector3f l = new Vector3f(mid).fma((float) (-0.75 * near), d).fma((float) (0.55 * near), u);
        double sweep = K.mix(-0.7, 0.7, K.soft(q, 0.15, 0.75)) * wide * 0.5;
        s.shot.light(l.x + r.x * sweep, l.y + r.y * sweep, l.z + r.z * sweep, 3.2 * near, tile == Props.GOLD ? 0xFFE6B8 : 0xFFFFFF, tile == Props.GOLD ? 2.4 + 3 * K.hit(q, 0, 0.2) : 1.2 + 0.8 * K.hit(q, 0, 0.2));
        s.shot.light(l.x - r.x * wide * 0.3, l.y - r.y * wide * 0.3, l.z - r.z * wide * 0.3, 3 * near, light, 1.2);
        s.shot.light(l.x + r.x * wide * 0.3, l.y + r.y * wide * 0.3, l.z + r.z * wide * 0.3, 3 * near, light, 0.8);
    }
    // ---- small text: one line under a title
    private static final Map<Character, String> SMALL = Map.ofEntries(
            Map.entry('A', "01110 10001 10001 11111 10001 10001 10001"),
            Map.entry('B', "11110 10001 10001 11110 10001 10001 11110"),
            Map.entry('C', "01110 10001 10000 10000 10000 10001 01110"),
            Map.entry('D', "11110 10001 10001 10001 10001 10001 11110"),
            Map.entry('E', "11111 10000 10000 11110 10000 10000 11111"),
            Map.entry('F', "11111 10000 10000 11110 10000 10000 10000"),
            Map.entry('G', "01110 10001 10000 10111 10001 10001 01110"),
            Map.entry('H', "10001 10001 10001 11111 10001 10001 10001"),
            Map.entry('I', "111 010 010 010 010 010 111"),
            Map.entry('J', "00111 00010 00010 00010 00010 10010 01100"),
            Map.entry('K', "10001 10010 10100 11000 10100 10010 10001"),
            Map.entry('L', "10000 10000 10000 10000 10000 10000 11111"),
            Map.entry('M', "10001 11011 10101 10101 10001 10001 10001"),
            Map.entry('N', "10001 11001 10101 10011 10001 10001 10001"),
            Map.entry('O', "01110 10001 10001 10001 10001 10001 01110"),
            Map.entry('P', "11110 10001 10001 11110 10000 10000 10000"),
            Map.entry('Q', "01110 10001 10001 10001 10101 10010 01101"),
            Map.entry('R', "11110 10001 10001 11110 10100 10010 10001"),
            Map.entry('S', "01111 10000 10000 01110 00001 00001 11110"),
            Map.entry('T', "11111 00100 00100 00100 00100 00100 00100"),
            Map.entry('U', "10001 10001 10001 10001 10001 10001 01110"),
            Map.entry('V', "10001 10001 10001 10001 10001 01010 00100"),
            Map.entry('W', "10001 10001 10001 10101 10101 11011 10001"),
            Map.entry('X', "10001 10001 01010 00100 01010 10001 10001"),
            Map.entry('Y', "10001 10001 01010 00100 00100 00100 00100"),
            Map.entry('Z', "11111 00001 00010 00100 01000 10000 11111"),
            Map.entry('0', "01110 10001 10011 10101 11001 10001 01110"),
            Map.entry('1', "00100 01100 00100 00100 00100 00100 01110"),
            Map.entry('2', "01110 10001 00001 00110 01000 10000 11111"),
            Map.entry('3', "11110 00001 00001 01110 00001 00001 11110"),
            Map.entry('4', "00010 00110 01010 10010 11111 00010 00010"),
            Map.entry('5', "11111 10000 11110 00001 00001 10001 01110"),
            Map.entry('6', "00110 01000 10000 11110 10001 10001 01110"),
            Map.entry('7', "11111 00001 00010 00100 01000 01000 01000"),
            Map.entry('8', "01110 10001 10001 01110 10001 10001 01110"),
            Map.entry('9', "01110 10001 10001 01111 00001 00010 01100"),
            Map.entry('+', "00000 00100 00100 11111 00100 00100 00000"),
            Map.entry('-', "0000 0000 0000 1111 0000 0000 0000"),
            Map.entry('\'', "1 1 0 0 0 0 0"),
            Map.entry('.', "0 0 0 0 0 0 1"),
            Map.entry('%', "11001 11001 00010 00100 01000 10011 10011"));
    /** only what the small font can write */
    static String plain(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toUpperCase(java.util.Locale.ROOT).toCharArray()) if (c == ' ' || SMALL.containsKey(c)) b.append(c); return b.toString().trim().replaceAll(" +", " "); }
    static int smallWidth(String s) { int w = 0; for (char c : s.toCharArray()) w += c == ' ' ? 4 : SMALL.get(c).indexOf(' ') + 1; return Math.max(1, w - 1); }
    /** One line of small letters, fixed to the camera. high = height of a letter and down = how far below the middle, both as part of the picture height. x = start in small pixels from the middle, NaN = centered. */
    static void small(Scene s, String text, double x, double down, double high, int color, double own, double show) {
        if (show <= 0.01) return;
        double dist = s.titleDist * 0.95; Vector3f d = new Vector3f(s.shot.look).sub(s.shot.cam).normalize(), r = new Vector3f(d).cross(0, 1, 0).normalize(), u = new Vector3f(r).cross(d);
        double all = 2 * dist * Math.tan(Math.toRadians(s.shot.lens / 2)), px = all * high / 7;
        Vector3f mid = new Vector3f(s.shot.cam).fma((float) dist, d).fma((float) (-all * down), u);
        Geo g = s.g;
        g.push(); g.m.mul(new org.joml.Matrix4f(r.x, r.y, r.z, 0, u.x, u.y, u.z, 0, -d.x, -d.y, -d.z, 0, mid.x, mid.y, mid.z, 1)); g.normals();
        double at = Double.isNaN(x) ? -smallWidth(text) / 2.0 : x;
        for (char c : text.toCharArray()) {
            if (c == ' ') { at += 4; continue; }
            String[] f = SMALL.get(c).split(" ");
            for (int row = 0; row < 7; row++) for (int col = 0; col < f[row].length(); col++) if (f[row].charAt(col) == '1') {
                double x0 = (at + col) * px, y0 = (3.5 - row - 1) * px * show, y1 = y0 + px * show;
                g.paint(0, 0xFF000000 | color, own, 0); g.box(x0, y0, -px * 0.6, x0 + px, y1, 0, 8);
                g.paint(0, 0xFF060302, 0, 0); g.box(x0 - px * 0.55, y0 - px * 0.55, -px * 1.1, x0 + px * 1.55, y1 + px * 0.55, -px * 0.7, 8);
            }
            at += f[0].length() + 1;
        }
        g.pop();
    }
    private static boolean at(String[] f, int row, int col) { return row >= 0 && row < 9 && col >= 0 && col < f[row].length() && f[row].charAt(col) == '#'; }
}
