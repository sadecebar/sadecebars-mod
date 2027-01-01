package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Pose;
import dev.sadecebar.drills.nucleus.stage.Stage;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import static dev.sadecebar.drills.nucleus.scene.WhenClaw.*;

/** QUICK CLAW: something wakes up in the dark and tears it open. Then your own pet runs ahead of you through a tunnel of gems and gets faster with every slash. All times are in WhenClaw. */
public final class ClawScene extends Scene {
    private static final int HOT = 0xFFA02C, GOLD = 0xFFC46A, EMBER = 0xFF7A1E, WARM = 0xFFE2B8;
    private Stage.Draw tunnel, near, ground, left, right, dimLeft, dimRight, hall;
    private final Pose pose = new Pose();
    private final Head claw, pet;
    private final int level;
    private final double[] oreX = {0.05, -0.55, 0.50, -0.45, -1.30, -1.10, -1.35}, oreY = {0.98, 1.18, 1.02, 1.18, 1.02, 1.36, 1.10}, oreSize = {1.16, 0.92, 0.92, 0.92, 0.92, 0.98, 1.12}, oreZ = new double[7];
    private final int[] oreColor = {Mine.AMBER, Mine.AMBER, Mine.JADE, Mine.JADE, Mine.SKY, Mine.VIOLET, Mine.RUBY};
    private final Vector3f v = new Vector3f();
    private final double[] wallNoise = new double[Mine.WX * 2 * Mine.WY * 2], hole = new double[Mine.WX * 2 * Mine.WY * 2];

    /** claw = the real item. pet = the head of the pet you have out (or of a Mole), level = the level of that pet, 0 = not known. Only the bonus is worked out from it, it is not written anywhere */
    public ClawScene(Stage stage, Actor actor, ItemStack claw, ItemStack pet, int level) {
        super(stage, actor);
        titleDist = 1.3;
        this.claw = new Head(claw); this.pet = new Head(pet); this.level = level;
    }
    @Override public void build() {
        Geo b = new Geo(400000);
        Geo n = new Geo(100000); n.clear();
        b.clear(); Mine.tunnel(b, n); tunnel = still(b, true); near = still(n, true);
        n.clear(); n.paint(Props.COBBLED); for (int i = -10; i < 48; i += 2) n.box(-9, -0.5, i, -1.5, 0, i + 2, 2); ground = still(n, true); n.close(); // where the rock on the left is taken away
        b.clear(); Mine.gems(b, -1, Mine.Z0, Mine.Z1, 1); left = still(b, true);
        b.clear(); Mine.gems(b, 1, Mine.Z0, Mine.Z1, 1); right = still(b, true);
        b.clear(); Mine.gems(b, -1, 8, 40, 0.30); dimLeft = still(b, true);
        b.clear(); Mine.gems(b, 1, 8, 40, 0.30); dimRight = still(b, true);
        b.clear(); Mine.hall(b); hall = still(b, true);
        b.close();
        for (int i = 0; i < 7; i++) oreZ[i] = petZ(SLASH[i]) + (i == 0 ? 1.02 : i < 4 ? 1.12 : 0.42);
        for (int y = 0; y < Mine.WY * 2; y++) for (int x = 0; x < Mine.WX * 2; x++) wallNoise[y * Mine.WX * 2 + x] = 0.6 * Cave.noise(x * 0.13, y * 0.16, 0, 41) + 0.4 * Cave.noise(x * 0.4, y * 0.4, 0, 42);
    }

    @Override protected double fast(double t) { return part(t, 4.0, 11.8, 0.6); }
    @Override public double from() { return 0; }
    @Override public double until() { return END; }

    @Override protected void frame(double t) {
        if (t < RUN) dark(t); else if (t < LEAP) run(t); else if (t < LAST + 0.06) leap(t); else hall(t);
        if (t < 0.3) shot.fadeAmount = 1 - K.soft(t / 0.3);
        double w = t < LAST ? K.go(t, LAST - 0.05, LAST) : 1 - K.soft(t, LAST + 0.08, LAST + 0.42);
        if (w > 0 && t < LAST + 0.42) { shot.fade = calm ? HOT : 0xFFC878; shot.fadeAmount = w * (calm ? 0.28 : 0.90); }
        if (t >= RUN && t < RUN + 0.35) { shot.fade = GOLD; shot.fadeAmount = 0.55 * (1 - K.soft(t, RUN, RUN + 0.35)); }
        // the run through the tunnel: bright things pass quickly, so the light changes softer here and the strong red is a deeper ruby (at most 3 flashes in a second)
        shot.ease = part(t, 7.4, 10.4, 0.35); shot.ruby = part(t, 7.4, 10.4, 0.30); shot.rubyDim = 0.35;
        if (t > OUT) shot.alpha = 1 - K.soft(t, OUT, END);
    }

    // ---- 1: the dark
    private static final int[][] EYE = {{4, 12}, {2, 15}, {1, 17}, {0, 18}, {1, 18}, {3, 17}, {6, 14}}; // from top to bottom: where a row of the eye starts and ends
    private void dark(double t) {
        double open = K.soft(t, EYES, EYES + 0.75) * (1 - K.soft(t, BLINK, BLINK + 0.07) * (1 - K.soft(t, BLINK + 0.13, BLINK + 0.26))) * (1 - 0.62 * K.soft(t, NARROW, NARROW + 0.15)) * (1 - K.soft(t, RIP - 0.05, RIP + 0.02));
        double g1 = K.go(t, RIP, RIP + 0.15) * 1.15, g2 = K.go(t, RIP2, RIP2 + 0.14) * 1.15, g3 = K.go(t, RIP3, RIP3 + 0.13) * 1.15, burst = K.go(t, BURST, RUN), light = 0.34 * K.soft(t, RIP + 0.03, RIP + 0.30) + 0.30 * K.soft(t, RIP2 + 0.03, RIP2 + 0.30) + 0.36 * K.soft(t, RIP3 + 0.03, RIP3 + 0.30);
        double push = K.in(K.go(t, BURST - 0.1, RUN));
        camera(0.05 * Math.sin(t * 0.6), 0.02, K.mix(2.95, 2.55, K.soft(t / BURST)) - 2.3 * push, 0, 0, -1, K.mix(50, 74, push));
        double hit = Math.max(K.hit(t, RIP, 0.16), Math.max(1.1 * K.hit(t, RIP2, 0.16), 1.25 * K.hit(t, RIP3, 0.20)));
        shake(t, 0.52 * hit + 0.4 * burst, 17);
        lens();
        shot.sky.set(0.006f, 0.007f, 0.011f); shot.ground.set(0.003f, 0.003f, 0.004f); shot.fog.set(0.002f, 0.002f, 0.003f);
        shot.fogThick = 0.004; shot.fogFall = 0; shot.air = 0.060 - 0.022 * light; shot.vignette = 0.55; shot.contrast = 0.30; shot.bloom = 0.045 + 0.02 * light; shot.exposure = 1.0;
        wall(t, g1, g2, g3, burst);
        if (open > 0.01) eyes(t, open);
        // the light on the other side
        if (light > 0) {
            shot.key(0.9, 1.5, -7.5, 16, HOT, 300 * light); shot.shadowTo(-0.1, -0.1, 0.4, 34); shot.keySoft = 2; shot.keyOutside = 0;
            glow.dot(1, 0.1, 0.0, -2.6, 3.9, EMBER, 0.34 * light, 1.4, 0); glow.dot(1, 0.2, 0.15, -2.4, 1.9, HOT, 0.30 * light, 1.9, 0); glow.dot(1, 0.3, 0.25, -2.3, 0.8, GOLD, 0.30 * light, 2.6, 0);
            for (int i = 0; i < (low ? 30 : 90); i++) { // dust in the light
                double q = K.rnd(i, 500) + t * K.rnd(i, 501, 0.03, 0.10), z = -0.2 + 2.2 * (q - Math.floor(q)), x = K.rnd(i, 502, -1.8, 1.8) - 0.25 * z, y = K.rnd(i, 503, -1.0, 1.0) - 0.35 * z + 0.05 * K.wave(t * 0.7 + i, 9);
                glow.dot(0, x, y, z, K.rnd(i, 504, 0.004, 0.010), GOLD, 0.55 * light * K.soft(z / 0.4), 4, 0);
            }
        }
        if (burst > 0) { shot.fade = GOLD; shot.fadeAmount = 0.55 * K.in(burst); }
    }
    private void eyes(double t, double open) {
        double breath = Math.sin(t * 2.4), look = 0.030 * (K.soft(t, 1.35, 1.5) - 2 * K.soft(t, 1.98, 2.12) + K.soft(t, NARROW, NARROW + 0.1)), px = 0.0215, y0 = 0.10 + 0.012 * breath, z = 0.62 + 0.10 * K.soft(t, NARROW, RIP);
        for (int side = -1; side < 2; side += 2) {
            double cx = side * 0.40;
            g.push().at(cx, y0, z).turn(0, 0, side * 13);
            for (int row = 0; row < 7; row++) {
                double mid = 3.1, y1 = (mid - row + 0.5) * open, y2 = (mid - row - 0.5) * open; // the lids close to the middle row
                for (int c = EYE[row][0]; c < EYE[row][1]; c++) {
                    double x = c - 8.5; if (side > 0) x = -x;
                    double off = x * px - look, pupil = Math.abs(off) / px; if (pupil < 1.15 - 0.28 * Math.abs(mid - row)) continue; // the slit
                    double heat = K.cut(1 - Math.abs(off) / (9.5 * px)), own = (0.05 + 0.26 * heat) * (0.4 + 0.6 * open);
                    g.paint(0, 0xFF000000 | K.mixColor(0xFF5A10, 0xFFC850, heat * (0.55 + 0.09 * (3 - row))), own, 0);
                    g.box((x - 0.5) * px, y2 * px, -0.02, (x + 0.5) * px, y1 * px, 0, 8);
                }
            }
            g.pop();
            glow.dot(1, cx, y0, z + 0.02, 0.46, EMBER, 0.13 * open, 1.0, 0);
            shot.light(cx, y0 - 0.05, z + 0.12, 1.7, EMBER, 0.42 * open);
        }
        for (int i = 0; i < 2; i++) { // warm breath under the eyes
            double q = t - 0.15 - 1.15 * i; if (q < 0 || q > 1.3) continue;
            for (int k = 0; k < 9; k++) { double u = q / 1.3, a = K.rnd(k + 9 * i, 510, -1, 1); glow.dot(4, a * (0.16 + 0.62 * K.out(u)), -0.36 - 0.18 * K.out(u) + 0.16 * K.rnd(k, 511), z + 0.1 + 0.5 * K.out(u), 0.12 + 0.30 * K.out(u), 0xA0603A, 0.045 * Math.sin(Math.PI * Math.pow(u, 0.6)) * (0.35 + 0.65 * open), 0.8, K.rnd(k + 9 * i, 512)); }
        }
    }
    /** A wall of small cubes. Where a claw has gone through there is nothing left, the edges are hot for a moment. */
    private void wall(double t, double g1, double g2, double g3, double burst) {
        double[] grow = {g1, g2, g3}, at = {RIP, RIP2, RIP3}; double ws = Mine.WS, wide = 1 + 0.25 * K.out(K.go(t, RIP3, BURST)) + 5.5 * K.in(burst);
        int nx = Mine.WX, ny = Mine.WY;
        for (int y = -ny; y < ny; y++) for (int x = -nx; x < nx; x++) {
            double h = -1, px = (x + 0.5) * ws, py = (y + 0.5) * ws;
            for (int i = 0; i < 3; i++) if (grow[i] > 0) h = Math.max(h, Mine.tear(i, px, py, grow[i], wide * (1 + 0.10 * K.out((t - at[i]) / 0.6))));
            hole[(y + ny) * nx * 2 + x + nx] = h;
        }
        double cool = Math.max(K.hit(t, RIP, 0.5), Math.max(K.hit(t, RIP2, 0.5), K.hit(t, RIP3, 0.6)));
        for (int y = -ny; y < ny; y++) for (int x = -nx; x < nx; x++) {
            int o = (y + ny) * nx * 2 + x + nx; double h = hole[o];
            if (h > 0) continue;
            double n = wallNoise[o], z = -0.10 + 0.16 * Math.floor(n * 7) / 7, edge = K.cut(1 + h / 0.075);
            int sides = 8, steps = 0;
            if (x > -nx) { if (hole[o - 1] > 0) sides |= 16; else if (wallNoise[o - 1] < n) steps |= 16; } if (x < nx - 1) { if (hole[o + 1] > 0) sides |= 32; else if (wallNoise[o + 1] < n) steps |= 32; }
            if (y > -ny) { if (hole[o - nx * 2] > 0) sides |= 1; else if (wallNoise[o - nx * 2] < n) steps |= 1; } if (y < ny - 1) { if (hole[o + nx * 2] > 0) sides |= 2; else if (wallNoise[o + nx * 2] < n) steps |= 2; }
            g.paint(n > 0.56 ? Props.COBBLED : Props.SLATE, 0xFF000000 | K.mixColor(0xB8B4B0, 0xFFB468, edge), 0.05 * edge * edge * (0.25 + 0.75 * cool), 0);
            g.box(x * ws, y * ws, -0.30, (x + 1) * ws, (y + 1) * ws, z, 12);
            if (sides != 8) { g.paint(Props.SLATE, 0xFFFFA040, 0.035 + 0.05 * cool, 0); g.box(x * ws, y * ws, -0.30, (x + 1) * ws, (y + 1) * ws, z, sides & ~8); g.paint(Props.SLATE, 0xFFB8B4B0, 0, 0); }
            if (steps != 0) { g.shade = 0.12f; g.box(x * ws, y * ws, -0.12, (x + 1) * ws, (y + 1) * ws, z, steps); g.shade = 1; }
        }
        // pieces fly out of every tear
        for (int i = 0; i < 3; i++) {
            double q = t - at[i]; if (q < 0 || q > 1.4) continue;
            double[] a = Mine.TEARS[i];
            for (int k = 0; k < (low ? 20 : 46); k++) {
                double u = K.rnd(k + 60 * i, 520, 0.08, 0.92), t0 = 0.15 * u, tt = q - t0; if (tt < 0) continue;
                double s = K.rnd(k + 60 * i, 521, 0.010, 0.036), x = K.mix(a[0], a[2], u) + K.rnd(k + 60 * i, 522, -0.9, 0.5) * tt, y = K.mix(a[1], a[3], u) + K.rnd(k + 60 * i, 523, -0.5, 1.1) * tt - 1.9 * tt * tt, z = 0.05 + K.rnd(k + 60 * i, 524, 0.8, 2.3) * tt;
                g.paint(Props.SLATE, 0xFFC8B8A8, 0.05 * Math.exp(-tt * 4), 0); g.push().at(x, y, z).turn(tt * 300 * K.rnd(k, 525), tt * 400 * K.rnd(k, 526), 0); g.cube(0, 0, 0, s); g.pop();
            }
            for (int k = 0; k < (low ? 14 : 34); k++) { // sparks along the tear
                double u = K.rnd(k + 40 * i, 530), tt = q - 0.14 * u; if (tt < 0 || tt > 0.55) continue;
                double x = K.mix(a[0], a[2], u) + K.rnd(k + 40 * i, 531, -1.6, 0.4) * tt, y = K.mix(a[1], a[3], u) + K.rnd(k + 40 * i, 532, -1.2, 1.2) * tt - 1.4 * tt * tt, z = 0.08 + K.rnd(k + 40 * i, 533, 0.3, 1.8) * tt;
                glow.dot(0, x, y, z, 0.008, GOLD, 1 - tt / 0.55, 9, 0);
            }
        }
    }

    // ---- 2: the run
    private static final double[] AT = {4.50, 4.95, 5.15, 5.32, 5.75, 6.10, 6.35, 7.00, 7.60, 8.20, 9.00, 9.50, 11.2}, SPEED = {3.6, 2.2, 0.6, 0.15, 0.15, 1.6, 4.8, 7.2, 8.6, 10, 11.8, 12.4, 12.4};
    private static double speed(double t) { for (int i = 1; i < AT.length; i++) if (t < AT[i]) return K.mix(SPEED[i - 1], SPEED[i], K.go(t, AT[i - 1], AT[i])); return SPEED[SPEED.length - 1]; }
    /** way of the hero */
    private static double way(double t) { double s = 0; for (int i = 1; i < AT.length; i++) { double b = Math.min(t, AT[i]); if (b <= AT[i - 1]) break; s += (SPEED[i - 1] + K.mix(SPEED[i - 1], SPEED[i], K.go(b, AT[i - 1], AT[i]))) / 2 * (b - AT[i - 1]); } return s; }
    /** steps so far: short ones at first, long ones in the run */
    private static double steps(double t) { double s = 0; for (double a = 4.5; a < t; a += 1 / 120.0) { double d = Math.min(1 / 120.0, t - a), sp = speed(a); s += sp / (0.62 + 0.105 * sp) * d; } return s; }
    private static double petZ(double t) { return way(t) + 1.35 + 0.02 * speed(t); }

    /** which slash is near */
    private static int near(double t) { for (int i = 0; i < 6; i++) if (t < SLASH[i] + 0.12) return i; return 6; }
    /** which paw: 1 = left */
    private int paw(int s) { return s == 0 || s == 2 || s == 5 ? -1 : 1; }
    /** the first slash is heavy: it lifts the paw, waits, hits and stays in the rock until it breaks */
    private static double first(double t) { double s = SLASH[0]; return t < s - 0.05 ? -K.soft(t, s - 0.62, s - 0.26) - 0.12 * K.soft(t, s - 0.26, s - 0.06) : t < s + 0.03 ? K.mix(-1.12, 1, K.in(K.go(t, s - 0.05, s + 0.03))) : 1 - K.soft(t, BREAK[0] + 0.10, BREAK[0] + 0.45); }
    /** 0 = rest, -1 = lifted to strike, 1 = gone through */
    private static double strike(double t, double s, double before) { return t < s - 0.05 ? -K.soft(t, s - before, s - 0.10) : t < s + 0.04 ? K.mix(-1, 1, K.inOut(K.go(t, s - 0.05, s + 0.04))) : 1 - K.soft(t, s + 0.10, s + 0.34); }

    private double petX, petY, petZ, petTurn, petDown, petTilt, paws = 0.62; private static final double PETS = 0.62;
    /** The pet with a paw on each side. l and r: strike() of the left and of the right paw. wide opens the arms. */
    private void pet(double l, double r, double wide, double heat) {
        if (!pet.draw(actor, petX, petY, petZ, petTurn, petDown, petTilt, PETS)) { // a small dark animal with glowing eyes
            g.push().at(petX, petY, petZ).turn(petDown, petTurn, petTilt); double h = PETS / 2;
            g.paint(Props.SLATE, 0xFFB08A6A, 0, 0); g.cube(0, 0, 0, h); g.paint(Props.SLATE, 0xFFD8B08C, 0, 0); g.box(-h * 0.45, -h * 0.75, h, h * 0.45, -h * 0.05, h * 1.22); g.paint(0, 0xFFE88A8A, 0, 0); g.box(-h * 0.16, -h * 0.22, h * 1.22, h * 0.16, -h * 0.02, h * 1.32);
            g.paint(0, 0xFFFFC050, 0.12, 0); g.box(-h * 0.72, h * 0.12, h, -h * 0.40, h * 0.42, h * 1.02); g.box(h * 0.40, h * 0.12, h, h * 0.72, h * 0.42, h * 1.02); g.pop();
        }
        for (int side = -1; side < 2; side += 2) { double[] p = paw(side, side < 0 ? r : l, wide); g.push().at(petX, petY, petZ).turn(petDown * 0.5, petTurn, petTilt); g.at(p[0], p[1], p[2]).turn(p[3], p[4], p[5]); Mine.paw(g, paws, 1 + 0.6 * Math.max(0, -(side < 0 ? r : l)) + wide, heat); g.pop(); }
    }
    /** Place and turn of a paw beside the pet: x, y, z, down, turn, tilt */
    private static double[] paw(int side, double k, double wide) {
        double[] rest = {0.53, -0.16, 0.16, 6, -6, -8}, up = {0.80, 0.52, -0.08, -62, -10, -34}, end = {-0.22, -0.42, 0.62, 52, 24, 30}, out = {0.74, -0.10, 0.30, -58, 8, -16};
        double[] p = new double[6];
        for (int i = 0; i < 6; i++) { double a = k < 0 ? K.mix(rest[i], up[i], -k) : K.mix(rest[i], end[i], k); p[i] = K.mix(a, out[i], wide); }
        p[0] *= side; p[4] *= side; p[5] *= side;
        return p;
    }
    /** Three bright lines where the claws went through the air. */
    private void trail(double t, double s, int side, double size) {
        double q = t - s; if (q < -0.05 || q > 0.26) return;
        double head = K.go(q, -0.05, 0.04), tail = K.go(q, 0.02, 0.22), a = q < 0.04 ? 1 : 1 - K.soft(q, 0.04, 0.26);
        for (int c = -1; c < 2; c++) {
            double px = 0, py = 0, pz = 0; int n = 14;
            for (int i = 0; i <= n; i++) {
                double u = K.mix(tail, head, i / (double) n), an = Math.toRadians(K.mix(72, -58, u)), r = 0.92 * size + 0.02 * c, x = side * (K.mix(0.66, -0.42, u) + 0.14 * c) * size, y = Math.sin(an) * r * 0.78 - 0.05, z = 0.10 + Math.cos(an) * r;
                double wx = petX + x, wy = petY + y, wz = petZ + z;
                if (i > 0) { glow.line(2, px, py, pz, wx, wy, wz, 0.050 * size, HOT, 0.55 * a * i / n, 2.2, 0); glow.line(2, px, py, pz, wx, wy, wz, 0.017 * size, 0xFFF2D8, 0.95 * a * i / n, 5, 0); }
                px = wx; py = wy; pz = wz;
            }
        }
    }
    private void ores(double t, double hz, Vector3f to) {
        for (int i = 0; i < 7; i++) {
            double z = oreZ[i], x = oreX[i], y = oreY[i], size = oreSize[i]; int color = oreColor[i];
            if (z < hz - 6 || z > hz + 13) continue;
            double q = t - BREAK[i], cut = t - SLASH[i];
            if (q < 0) {
                double shiver = cut > 0 ? 0.012 * Math.sin(t * 170) * K.cut(q * 4 + 1.2) : 0;
                g.push().at(x + shiver, y, z).turn(0, i == 0 ? 0 : 28 * (K.rnd(i, 540) - 0.5), 0); Mine.ore(g, i + 3, color, size, i == 0 ? 1 : i < 4 ? 0.55 : 0.28); g.pop();
                g.paint(Props.COBBLED, 0xFFB0B0B0, 0, 0); g.box(x - size * 0.42, 0, z - size * 0.42, x + size * 0.42, y - size * 0.46, z + size * 0.42, 62);
                if (cut > -0.02) for (int c = -1; c < 2; c++) { // three cuts across the front
                    double k = K.go(cut, -0.02, 0.06), side = i % 2 == 0 ? 1 : -1, a = 0.55 + 0.45 * K.soft(cut, 0.1, 0.4), xx = x - size * 0.54, zz = z - size * 0.54, y0 = y + (0.30 + 0.22 * c) * size, y1 = y + (K.mix(0.30, -0.28, k) + 0.22 * c) * size;
                    if (i < 4) { glow.line(2, xx, y0, z - 0.40 * size, xx, y1, z + K.mix(-0.40, 0.36, k) * size, 0.055 * size, HOT, 0.8 * a, 2.2, 0); glow.line(2, xx, y0, z - 0.40 * size, xx, y1, z + K.mix(-0.40, 0.36, k) * size, 0.020 * size, 0xFFF4DC, a, 7, 0); }
                    double x0 = x + side * 0.40 * size, x1 = x + side * K.mix(0.40, -0.44, k) * size;
                    glow.line(2, x0, y0, zz, x1, y1, zz, 0.050 * size, HOT, 0.75 * a, 2.0, 0); glow.line(2, x0, y0, zz, x1, y1, zz, 0.018 * size, 0xFFF4DC, a, 6, 0);
                }
                shot.light(x, y + 0.1, z - 0.9, 2.6, color, i == 0 ? 0.35 : 0.5);
                glow.dot(1, x, y, z, 1.0, color, 0.05, 0.9, 0);
                continue;
            }
            // it breaks
            double sp = speed(BREAK[i]) * (i < 4 ? 1.75 : 0.95), go = 0.32 * (1 - Math.exp(-q / 0.32));
            if (t >= FRONT && BREAK[i] < FRONT) continue;
            if (q < 1.1) for (int k = 0; k < (low ? 27 : 64); k++) {
                double cx = (k % 4 - 1.5) * 0.7 + K.rnd(k + 70 * i, 536, -0.3, 0.3), cy = (k / 4 % 4 - 1.5) * 0.7 + K.rnd(k + 70 * i, 537, -0.3, 0.3), cz = (k / 16 - 1.5) * 0.7 + K.rnd(k + 70 * i, 538, -0.3, 0.3); double s = size / 8 * K.rnd(k + 70 * i, 541, 0.35, 1.05) * (1 - K.soft(q, 0.45, 0.95));
                double px = x + cx * size / 3 + (cx * 1.9 + K.rnd(k + 70 * i, 542, -0.8, 0.8)) * q, py = y + cy * size / 3 + (1.5 + cy * 1.5 + K.rnd(k + 70 * i, 543, -0.4, 1.3)) * q - 5.2 * q * q, pz = z + cz * size / 3 + (cz * 1.2 + K.rnd(k + 70 * i, 544, 0.2, 2.2)) * q + sp * go;
                if (i > 3) px += Math.signum(x) * 1.6 * q; // to the side, so nothing flies in front of the pet
                if (s < 0.004) continue; py = Math.max(s, py);
                boolean gem = K.rnd(k + 70 * i, 545) < (i == 0 ? 0.12 : 0.42);
                if (gem) g.paint(Props.CRYSTAL, 0xFF000000 | color, i == 0 ? 0.05 : i < 4 ? 0.030 : 0.018, 0.3); else g.paint(k % 2 == 0 ? Props.SLATE : Props.COBBLED, 0xFFFFFFFF, 0, 0);
                g.push().at(px, py, pz).turn(q * K.rnd(k, 546, -500, 500), q * K.rnd(k, 547, -500, 500), 0); g.cube(0, 0, 0, s, s * K.rnd(k, 548, 0.6, 1.2), s * K.rnd(k, 549, 0.6, 1.3)); g.pop();
            }
            double fl = K.hit(q, 0, 0.13) * K.cut(q / 0.02 + 0.3); shot.light(x, y + 0.2, z - 0.3, 4.5, K.mixColor(color, 0xFFFFFF, 0.35), (i == 0 ? 3.0 : 1.3) * fl);
            glow.dot(1, x, y, z + sp * go, 0.9 + 1.4 * K.out(q / 0.3), color, (i == 0 ? 0.22 : 0.10) * K.hit(q, 0, 0.16), 1.6, 0);
            for (int k = 0; k < (low ? 8 : 20); k++) { // splinters
                double life = 0.45 + 0.3 * K.rnd(k + 30 * i, 550); if (q > life) continue;
                double a = K.rnd(k + 30 * i, 551, 0, 6.283), p = K.rnd(k + 30 * i, 552, 1.2, 3.8), px = x + Math.cos(a) * p * q, py = y + Math.sin(a) * p * q - 2.5 * q * q, pz = z + sp * go + K.rnd(k + 30 * i, 553, 0, 3) * q;
                double half = Math.max(0.012, 0.024 * speed(t)); // a thin line along the way it flies: a tiny dot would become a row of dots when it is smeared
                glow.line(0, px, py, pz - half, px, py, pz + half, 0.008, K.mixColor(color, 0xFFFFFF, 0.4), 0.75 * (1 - q / life), 5, 0);
            }
            gems(q, i, x, y, z + sp * go, to);
        }
    }
    /** The gems jump out and then fly to you, more every time. */
    private void gems(double q, int i, double x, double y, double z, Vector3f to) {
        int n = GEMS[i]; double wait = i == 0 ? 0.12 : 0.16, fly = i == 0 ? 0.42 : 0.46;
        for (int k = 0; k < n; k++) {
            double t0 = wait + (n > 1 ? 0.22 * k / n : 0), p = K.go(q, t0, t0 + fly); if (p >= 1) continue;
            double a = K.rnd(k + 40 * i, 560, 0, 6.283), out = n == 1 ? 0 : K.rnd(k + 40 * i, 561, 0.8, 2.2), up = n == 1 ? 2.3 : K.rnd(k + 40 * i, 562, 0.8, 2.6);
            double bx = x + Math.cos(a) * out * q, by = y + 0.1 + up * q - 2.6 * q * q, bz = z + Math.sin(a) * out * q, e = p * p * (1.4 - 0.4 * p);
            double px = K.mix(bx, to.x, e), py = K.mix(by, to.y, e) + 0.35 * Math.sin(Math.PI * p), pz = K.mix(bz, to.z, e), s = (n == 1 ? 0.21 : K.rnd(k + 40 * i, 563, 0.060, 0.095)) * K.cut(q / 0.05) * (1 - 0.55 * K.soft(p, 0.7, 1));
            if (n == 1) { bx -= 0.75 * K.out(q / 0.4); px = K.mix(bx, to.x, e); }
            int c = n == 1 ? Mine.TOPAZ : K.rnd(k + 40 * i, 564) < 0.7 ? oreColor[i] : Mine.ZONES[1 + k % 6];
            g.push().at(px, py, pz).turn(20, q * 320 + k * 40, 12); Props.gem(g, s, s * 2.5, c, 0.085); g.pop();
            glow.dot(1, px, py, pz, s * 3.2, c, n == 1 ? 0.30 : 0.16, 1.1, 0);
            if (n == 1) shot.light(px, py, pz, 2.2, c, 1.6);
        }
        if (q > wait + fly - 0.05) { double b = K.hit(q, wait + fly - 0.05, 0.14); glow.dot(1, to.x, to.y, to.z, 0.35, GOLD, 0.20 * b, 1.4, 0); }
    }

    private void runner(double t, double sp, double hz) {
        double st = steps(t), run = K.soft((sp - 1.2) / 5);
        pose.set(new Pose()); pose.walk(st, K.mix(0.75, 1.55, run), K.cut(sp / 2.2) * K.mix(0.8, 1.15, run));
        pose.x = 0.42 * K.soft(t, 4.5, 5.1) + 0.05 * Math.sin(st * 1.6) - 0.10; pose.z = hz; pose.y = 0.10 * run * Math.abs(Math.sin(st * Math.PI));
        pose.lean = K.mix(2, 15, run); pose.headX = K.mix(4, -8, run); pose.rElbow = pose.lElbow = K.mix(16, 62, run); pose.rOut = pose.lOut = K.mix(6, 12, run);
        double wait = K.soft(t, 5.05, 5.2) * (1 - K.soft(t, 6.0, 6.25)), take = K.soft(t, 5.70, 6.00) * (1 - K.soft(t, 6.2, 6.42)); // you stand still, then you reach for the first gem
        pose.lArm = K.mix(pose.lArm, 5, wait); pose.rArm = K.mix(pose.rArm, 4 + 84 * take, wait); pose.rElbow = K.mix(pose.rElbow, 12 + 12 * take, wait); pose.rLeg *= 1 - 0.7 * wait; pose.lLeg *= 1 - 0.7 * wait; pose.rKnee *= 1 - 0.8 * wait; pose.lKnee *= 1 - 0.8 * wait; pose.headX -= 8 * take; pose.lean += 3 * take;
    }
    private void run(double t) {
        double hz = way(t), sp = speed(t), q = t - RUN; int s = near(t);
        things.add(tunnel); things.add(right); if (t >= FRONT) { things.add(near); things.add(left); } else things.add(ground);
        runner(t, sp, hz); paws = 0.62; if (t >= FRONT) pose.x += 0.44;
        // the pet: it swings to the side of the next ore and throws itself into every slash
        double from = s == 0 ? 0 : oreX[s - 1], x = K.mix(from, oreX[s], s == 0 ? 0 : K.soft(t, SLASH[s - 1] + 0.12, SLASH[s] - 0.10)) * 0.62, st = s == 0 ? first(t) : strike(t, SLASH[s], Math.min(0.26, (SLASH[s] - SLASH[s - 1]) * 0.55));
        double dash = Math.max(0, st) * (s == 0 ? 0.34 : 0.26) - Math.max(0, -st) * (s == 0 ? 0.30 : 0.20), wait = s == 0 ? K.soft(t, SLASH[0] - 0.34, SLASH[0] - 0.10) * (t < SLASH[0] - 0.05 ? 1 : 0) : 0; int side = paw(s); // the paw that swings: from outside to inside
        petX = x - (t < FRONT ? 0.06 : 0) + 0.006 * wait * Math.sin(t * 95); petY = 1.22 + (s > 3 ? 0.5 * (oreY[s] - 1.02) : 0) + 0.07 * Math.sin(t * 5.2) + 0.10 * Math.max(0, -st); petZ = petZ(t) + dash; petTurn = (oreX[s] - x) * 16 * (s == 0 ? 0 : 1); petDown = 10 * Math.max(0, st) - 12 * Math.max(0, -st) + K.mix(0, 6, K.cut(sp / 10)); petTilt = side * 11 * st;
        actor.begin(); actor.put(pose, 0);
        double run = K.cut((sp - 3) / 8);
        pet(side > 0 ? st : 0.04 * Math.sin(t * 9), side < 0 ? st : -0.04 * Math.sin(t * 9), 0, K.cut(0.25 + 0.75 * Math.abs(st)) * K.mix(0.10, 0.8, run));
        actor.end(encoder, stage, things, Double.NaN);
        if (t < SIDE) { // from behind and beside, so it is clear who does what
            double e = K.soft(q / 1.2), z0 = oreZ[0], back = K.soft(t, 5.9, SIDE);
            camera(K.mix(-3.7, -3.15, e) - 0.5 * back, K.mix(1.95, 1.62, e), z0 - K.mix(3.4, 2.75, e) + 0.5 * back, 0.12, K.mix(1.05, 1.08, e), z0 - K.mix(1.6, 1.12, e) - 0.35 * back, 50 - 3.5 * K.soft(t, SLASH[0] - 0.45, SLASH[0]) + 3.5 * K.soft(t, BREAK[0], BREAK[0] + 0.45));
            shake(t, 0.55 * K.hit(t, SLASH[0], 0.10) + 0.62 * K.hit(t, BREAK[0], 0.20), 17);
        } else if (t < FRONT) { // beside you, the rock on this side is left out
            double e = (t - SIDE) / (FRONT - SIDE);
            camera(-5.3, 1.55, hz + K.mix(0.55, 1.15, e), 0.3, 1.12, hz + K.mix(0.85, 1.25, e), 38);
            shake(t, 0.30 * K.hit(t, SLASH[1], 0.12) + 0.32 * K.hit(t, SLASH[2], 0.12) + 0.34 * K.hit(t, SLASH[3], 0.12), 17);
        } else { // in front of you
            double e = K.go(t, FRONT, LEAP);
            camera(K.mix(0.62, -0.05, K.soft(e)), K.mix(1.02, 0.90, e), hz + K.mix(4.90, 4.45, e), K.mix(0.05, -0.10, e), 1.16, hz + 0.9, K.mix(53, 58, e));
            shake(t, 0.12 + 0.36 * (K.hit(t, SLASH[4], 0.10) + K.hit(t, SLASH[5], 0.10) + K.hit(t, SLASH[6], 0.10)), 17);
        }
        lens();
        air(t, hz, 1);
        trail(t, SLASH[s], side, s == 0 ? 1.15 : 1.0);
        if (s > 0) { int before = paw(s - 1); trail(t, SLASH[s - 1], before, 1.0); }
        Vector3f to = t < SIDE ? new Vector3f(actor.hand(0)) : new Vector3f((float) pose.x, 1.15f, (float) (hz + 0.15));
        ores(t, hz, to);
        // light that runs with you
        if (t < SIDE) { shot.light(-1.7, 2.4, hz + 0.6, 5.5, 0xF4F2FF, 1.7); shot.light(petX - 1.0, petY + 0.9, petZ - 0.7, 2.8, 0xFFF4E8, 1.0); }
        else if (t < FRONT) { shot.light(-1.5, 2.0, hz + 1.0, 3.3, WARM, 2.6); shot.light(petX - 1.2, petY + 0.5, petZ + 0.4, 2.8, 0xFFF0DC, 1.9); }
        else { shot.light(0.7, 1.9, hz + 2.3, 3.6, WARM, 2.6); shot.light(petX - 0.3, petY + 0.5, petZ + 1.3, 2.8, 0xFFF0DC, 1.7); }
        gemLight(hz + 0.8, 8, t < SIDE ? 0.40 : 0.55);
        if (t >= SIDE) {
            shot.keyColor.mul(0.45f);
            shot.move.set(0, 0, (float) (-0.055 * sp)); shot.stillX = pose.x; shot.stillZ = hz; shot.stillWide = 0.85; shot.stillAt.set((float) petX, (float) (petY - 0.05), (float) (petZ + 0.25)); shot.stillRadius = 1.20;
        }
        if (t < SIDE) shot.rim(0.5, 0.9, 0.3, GOLD, 1.0); else if (t < FRONT) shot.rim(0.5, 0.9, 0.1, GOLD, 1.9); else shot.rim(0.2, 0.9, -0.7, GOLD, 1.9);
        shot.focus = shot.cam.distance(v.set((float) petX, (float) petY, (float) petZ)); shot.blur = 0.45;
        // dust from the feet and lines of speed
        double st0 = steps(t);
        for (int i = 0; i < 5; i++) { double k = Math.floor(st0) - i, age = (st0 - k) / Math.max(1.5, sp / (0.62 + 0.105 * sp)); if (k < 0 || age > 0.5) continue; double z = hz - sp * age; for (int j = 0; j < 4; j++) glow.dot(4, pose.x + K.rnd((int) k * 4 + j, 570, -0.25, 0.25), 0.08 + 0.35 * age, z + K.rnd((int) k * 4 + j, 571, -0.2, 0.2), 0.12 + 0.55 * age, 0xB89878, 0.10 * (1 - age / 0.5) * K.cut(sp / 5), 0.7, K.rnd((int) k * 4 + j, 572)); }
        double lines = calm ? 0 : K.soft(t, 6.6, 9.0);
        if (lines > 0) for (int i = 0; i < (low ? 14 : 36); i++) {
            double len = 0.035 * sp, zz = K.rnd(i, 580) * 9, z = hz - 3 + ((zz - way(t) * (0.35 + 0.3 * K.rnd(i, 581))) % 9 + 9) % 9, an = K.rnd(i, 582, 0, 6.283), r = K.rnd(i, 583, 1.5, 2.4);
            glow.line(0, Math.cos(an) * r, 1.6 + Math.sin(an) * r * 0.7, z, Math.cos(an) * r, 1.6 + Math.sin(an) * r * 0.7, z + len, 0.006, WARM, 0.30 * lines, 3, 0);
        }
    }
    private void air(double t, double z, double power) {
        int c = Mine.zone(z + 1.5);
        shot.sky.set(0.026f, 0.025f, 0.036f); shot.ground.set(0.014f, 0.010f, 0.009f); shot.fog.set((c >> 16 & 255) / 255f * 0.016f + 0.004f, (c >> 8 & 255) / 255f * 0.014f + 0.004f, (c & 255) / 255f * 0.018f + 0.005f);
        shot.fogThick = 0.012; shot.fogFall = 0.05; shot.fogStart = 6; shot.air = 0.0022; shot.vignette = 0.44; shot.contrast = 0.40; shot.bloom = 0.022; shot.grain = 0.02; shot.color = 1.08; shot.exposure = 1.06;
        shot.key(-1.4, 3.3, z - 3.6, 15, WARM, 26 * power); shot.shadowTo(0.1, 0.9, z + 1.4, 62); shot.keySoft = 3; shot.keyOutside = 0;
    }
    /** the crystals nearest to z give their color to everything around them. They fade in and out with the distance, so nothing jumps. */
    private void gemLight(double z, int most, double power) {
        for (int i = 0, n = 0; i < Mine.CLUSTERS.size() && n < most; i++) {
            double[] c = Mine.CLUSTERS.get(i); double d = Math.abs(c[2] - z), k = K.soft((4.6 - d) / 1.8);
            if (k <= 0) continue;
            double side = c[0] > 0 ? -1 : 1; shot.light(c[0] + side * 0.55, c[1] + (c[5] > 0 ? -0.6 : 0.7), c[2], 3.6, (int) c[7], power * 1.3 * k * c[6] * c[8]); n++;
        }
        for (double[] c : Mine.CLUSTERS) if (Math.abs(c[2] - z) < 14 && (c[0] > 0 || shot.cam.x > -2.4)) glow.dot(1, c[0], c[1] + (c[5] > 0 ? -0.4 : 0.4) * c[6], c[2], 1.5 * c[6], (int) c[7], 0.035 * K.soft((14 - Math.abs(c[2] - z)) / 4), 0.8, 0);
    }

    // ---- 3: slow motion
    private void leap(double t) {
        double k = K.go(t, LEAP, LAST), z = way(LEAP), e = K.out(k * 0.9), arc = Math.sin(Math.PI * K.mix(0.14, 0.66, e)), last = K.go(t, LAST - 0.19, LAST - 0.02);
        things.add(tunnel); things.add(near); things.add(dimLeft); things.add(dimRight);
        double hz = z + 0.9 * e;
        pose.set(new Pose()); pose.x = 1.12; pose.z = hz - 0.65; pose.y = 0.62 * arc; pose.turn = 4;
        pose.lean = 16 - 8 * e; pose.headX = -16; pose.rArm = -34 - 10 * e; pose.lArm = 70 + 16 * e; pose.rOut = 26; pose.lOut = 18; pose.rElbow = 28; pose.lElbow = 34; pose.rLeg = 52 - 8 * e; pose.rKnee = 66; pose.lLeg = -34 - 8 * e; pose.lKnee = 38;
        petX = -0.30 - 0.04 * e; petY = 0.78 + 0.70 * Math.sin(Math.PI * K.mix(0.06, 0.52, e)); petZ = z + 0.55 + 1.55 * K.soft(k * 1.05); petTurn = -4 + 6 * e; petDown = -22 + 20 * e + 16 * last; petTilt = 9 - 13 * e;
        double open = K.soft(k / 0.55) * (1 - K.in(last)), hit = K.in(last);
        actor.begin(); actor.put(pose, 0); paws = K.mix(0.62, 0.80, K.soft(k / 0.55)); pet(hit, hit, open, 0.06 + 0.10 * K.soft(k)); actor.end(encoder, stage, things, Double.NaN);
        camera(K.mix(0.85, 0.35, K.soft(k)), K.mix(0.58, 0.72, k), z + K.mix(4.55, 4.25, k), K.mix(0.14, 0.08, k), K.mix(1.22, 1.44, k), z + 1.0, K.mix(50, 45, K.soft(k)));
        shake(t, 0.35 * last, 15);
        lens(); air(t, z, 0.8); shot.fog.set(0.006f, 0.005f, 0.012f);
        shot.light(-0.6, 1.9, z + 3.4, 4.2, 0xFFE6C4, 1.5); shot.light(1.4, 1.6, z + 1.8, 2.6, 0xFFE6C4, 1.8);
        gemLight(z - 2.6, 4, 1);
        shot.rim(-0.2, 0.9, -0.7, GOLD, 1.2); shot.focus = shot.cam.distance(v.set((float) petX, (float) petY, (float) petZ)); shot.blur = 0.9; shot.fogThick = 0.045; shot.exposure = 0.86; shot.vignette = 0.62; shot.bloom = 0.020; shot.contrast = 0.50; shot.keyColor.mul(0.35f);
        double slow = 0.30 * (t - LEAP);
        for (int i = 0; i < (low ? 26 : 58); i++) { // gems hang in the air
            double a = K.rnd(i, 600, 0, 6.283), r = K.rnd(i, 601, 0.95, 2.1), zz = z + K.rnd(i, 602, -2.6, 3.3), x = Math.cos(a) * r * 1.1, y = 1.5 + Math.sin(a) * r * 0.75 + 0.5 * slow - 0.9 * slow * slow + 0.25 * K.rnd(i, 603) * slow, s = K.rnd(i, 604, 0.030, 0.085);
            if (y < 0.1 || shot.cam.distance(v.set((float) x, (float) y, (float) zz)) < 0.9) continue;
            int c = Mine.ZONES[1 + i % 6]; g.push().at(x, y, zz).turn(30 * K.rnd(i, 605), i * 50 + slow * 260, 20); Props.gem(g, s, s * 2.5, c, 0.07); g.pop();
            if (i % 2 == 0) glow.dot(1, x, y, zz, s * 3, c, 0.07, 1.0, 0);
        }
        for (int i = 0; i < 40; i++) { double a = K.rnd(i, 610, 0, 6.283), r = K.rnd(i, 611, 0.5, 2.4), zz = z + K.rnd(i, 612, -1, 3.6); glow.dot(0, Math.cos(a) * r, 1.4 + Math.sin(a) * r * 0.7 + 0.3 * slow, zz, 0.007, WARM, 0.5, 4, 0); }
        if (last > 0) for (int c = -1; c < 2; c++) { // the slash goes across the whole picture
            Vector3f d = new Vector3f(shot.look).sub(shot.cam).normalize(), r = new Vector3f(d).cross(0, 1, 0).normalize(), u = new Vector3f(r).cross(d), m = new Vector3f(shot.cam).fma(0.9f, d);
            double p = K.inOut(last), x0 = 0.55 + 0.16 * c, y0 = 0.42 - 0.10 * c, x1 = K.mix(x0, x0 - 1.05, p), y1 = K.mix(y0, y0 - 0.78, p);
            Vector3f a = new Vector3f(m).fma((float) x0, r).fma((float) y0, u), b = new Vector3f(m).fma((float) x1, r).fma((float) y1, u);
            glow.line(2, a.x, a.y, a.z, b.x, b.y, b.z, 0.026, 0xFF9A30, 0.26, 1.5, 0); glow.line(2, a.x, a.y, a.z, b.x, b.y, b.z, 0.010, 0xFFF0D0, 1, 3.2, 0);
        }
    }

    // ---- 4: the prize
    private void hall(double t) {
        double q = t - LAND, k = K.go(t, LAST, END), e = K.soft(k);
        things.add(hall);
        pose.set(new Pose()); double b = Math.sin(t * 1.9);
        pose.x = 1.20; pose.z = -1.95; pose.turn = 14; pose.rArm = 4 + b; pose.lArm = 3 - b; pose.rOut = 8; pose.lOut = 9; pose.rElbow = 14; pose.lElbow = 16; pose.rLeg = 3; pose.lLeg = -4; pose.rLegOut = pose.lLegOut = 4;
        double nod = K.soft(t, LAND + 0.15, LAND + 0.6); pose.headX = -6 + 26 * nod - 12 * K.soft(t, PET, PET + 0.5); pose.headY = 6 + 14 * nod * (1 - K.soft(t, PET, PET + 0.6)); pose.lean = 3 * nod;
        petX = -1.22; petY = 1.16 + 0.05 * Math.sin(t * 2.6); petZ = -1.55; petTurn = -14; petDown = 12 * nod - 8 * K.soft(t, PET, PET + 0.4); petTilt = 4 * Math.sin(t * 1.3);
        actor.begin(); actor.put(pose, 0); paws = 0.62; pet(0.05 * b, -0.05 * b, 0, 0.2);
        // the claw falls, lands and then does not move any more
        double size = 0.78, y = 0.11 + (q < 0 ? size / 2 + 2.1 * (1 - Math.pow(K.go(t, LAST + 0.08, LAND), 2)) : size / 2 - 0.02 + 0.10 * Math.sin(Math.PI * K.go(q, 0.02, 0.22)) * (1 - K.go(q, 0.02, 0.22))), spin = -20 + 210 * (1 - K.go(t, LAST, LAND + 0.05)), lean = q < 0 ? 40 * (1 - K.go(t, LAST, LAND)) : 0;
        if (!claw.draw(actor, 0, y, 0, spin, lean, lean * 0.6, size)) { g.push().at(0, y - size * 0.22, -0.1).turn(-24, spin, 0); Mine.paw(g, 1.5, 1, 0.5); g.pop(); }
        actor.end(encoder, stage, things, Double.NaN);
        camera(K.mix(-0.34, 0.05, e), K.mix(0.86, 0.96, e), K.mix(3.10, 2.85, e), 0, K.mix(0.52, 0.36, e), -0.2, K.mix(46, 47.5, e));
        shake(t, 0.50 * K.hit(t, LAND, 0.16), 15);
        lens();
        shot.sky.set(0.022f, 0.020f, 0.026f); shot.ground.set(0.012f, 0.009f, 0.008f); shot.fog.set(0.008f, 0.005f, 0.004f); shot.fogThick = 0.010; shot.fogFall = 0.05; shot.fogStart = 5; shot.air = 0.0045; shot.vignette = 0.46; shot.contrast = 0.38; shot.bloom = 0.013; shot.color = 1.05; shot.exposure = 1.04;
        shot.key(-1.5, 6.2, 0.6, 16, WARM, 52); shot.shadowTo(0, 0.3, -0.4, 34); shot.keySoft = 3; shot.keyOutside = 0.05;
        double soft = K.mix(1, 0.85, K.soft(t, TITLE - 0.1, TITLE + 0.2));
        shot.light(-0.5, 1.0, 2.5, 3.6, 0xFFF4E4, 2.0 * soft); shot.light(0.9, 2.1, -0.4, 3.0, 0xFFF0DC, 1.5 * soft); shot.light(-1.2, 1.7, -0.2, 2.6, 0xFFF0DC, 1.4 * soft);
        for (double[] c : Mine.HALL) { shot.light(c[0] * 0.85, 1.2, c[2] * 0.85, 5, (int) c[7], 0.9 * c[8]); glow.dot(1, c[0], 0.9, c[2], 1.6 * c[6], (int) c[7], 0.012, 0.8, 0); }
        shot.rim(-0.2, 0.9, -0.7, GOLD, 1.3); shot.focus = 3.4; shot.blur = 0.28;
        // dust: a ring runs out, a cloud stands and sinks
        if (q > 0) {
            for (int i = 0; i < (low ? 26 : 64); i++) { double a = i * 2.399, sp = K.rnd(i, 620, 0.5, 2.6), life = K.rnd(i, 621, 0.8, 2.0), u = q / life; if (u > 1) continue; double r = 0.30 + sp * K.out(u) * 0.8; glow.dot(4, Math.cos(a) * r, 0.07 + 0.42 * K.rnd(i, 622) * K.out(u), Math.sin(a) * r, 0.16 + 0.62 * K.out(u), 0xD8B690, 0.20 * Math.pow(1 - u, 1.4), 0.8, K.rnd(i, 623)); }
            for (int i = 0; i < 24; i++) { double a = K.rnd(i, 630, 0, 6.283), v0 = K.rnd(i, 631, 0.5, 1.5), up = K.rnd(i, 632, 0.8, 2.0), py = 0.03 + up * q - 2.6 * q * q, s = K.rnd(i, 633, 0.012, 0.030); if (q > 0.9) break; g.paint(Props.COBBLED); g.push().at(Math.cos(a) * (0.3 + v0 * q), Math.max(s, py), Math.sin(a) * (0.3 + v0 * q)).turn(q * 400, q * 300, 0); g.cube(0, 0, 0, s); g.pop(); }
        }
        for (int i = 0; i < 30; i++) { double u = K.rnd(i, 640) + t * K.rnd(i, 641, 0.05, 0.12), y0 = 3.2 * (1 - (u - Math.floor(u))), x = K.rnd(i, 642, -2.2, 2.2), z = K.rnd(i, 643, -3.2, 0.6); glow.dot(0, x, y0, z, K.rnd(i, 644, 0.005, 0.011), GOLD, 0.6 * Math.sin(Math.PI * (u - Math.floor(u))), 5, 0); }
        // words
        if (t >= TITLE - 0.09) Letters.title(this, "QUICK CLAW", t - TITLE, Props.CRYSTAL, 0xFFE0A0, 0xFF8E20, 0.34, 0.058, 0.25, GOLD, 0.60, 0.250);
        shot.foot = 0.94 * K.soft(t, TITLE - 0.35, TITLE + 0.15); shot.footNear = 1.46; shot.footHigh = 0.54;
        double c = K.out(K.go(t, COUNT, COUNTED)); int bonus = level / 2, now = (int) Math.round(bonus * c);
        String line = level > 0 ? "+" + now + " MINING SPEED   +" + now + " MINING FORTUNE" : "+1 MINING SPEED AND FORTUNE PER 2 PET LEVELS";
        Letters.small(this, line, Double.NaN, 0.402, level > 0 ? 0.054 : 0.045, 0xFFE9BC, 0.19, K.back(K.go(t, COUNT - 0.05, COUNT + 0.12), 1.5));
    }
}
