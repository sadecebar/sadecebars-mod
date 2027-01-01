package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Pose;
import dev.sadecebar.drills.nucleus.stage.Stage;
import dev.sadecebar.drills.nucleus.stage.Voxels;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static dev.sadecebar.drills.nucleus.scene.When.*;

/** DIVAN'S ALLOY: alone in the dark, a wall opens, gold is poured into a mold, three presses, and you hold the perfect bar. All times are in When. */
public final class AlloyScene extends Scene {
    private static final int WARM = 0xFFA850, GOLD = 0xFFAE48, HOT = 0xFFDFA8, COLD = 0x6F9CFF;
    private static final double CX = Props.CX, CZ = Props.CZ, TOP = Props.ANVIL_TOP, U = Casting.U;
    private static final double[] HITS = {HIT1, HIT2, BOOM}, FREEZE = {0.07, 0.09, 0.0}, FORCE = {0.5, 0.75, 1.4};
    private static final double SPEED = 1.50; // of the walk, blocks per second

    private Stage.Draw hall, dusty, wall, forge, anvil, dwarfs, king, lines, mold, frame;
    private final Casting cast = new Casting();
    private final Voxels hammer = Props.hammer();
    private final Pose pose = new Pose();
    private final List<double[]> cracks = new ArrayList<>(); // x, y, way from the hand
    private final Vector3f lamp = new Vector3f(), corner = new Vector3f();

    public AlloyScene(Stage stage, Actor actor) { super(stage, actor); }
    @Override public void build() {
        Geo b = new Geo(400000);
        b.clear(); Props.hall(b); hall = still(b, true);
        b.clear(); Props.oldDust(b); dusty = still(b, true);
        b.clear(); Props.wall(b); wall = still(b, true);
        b.clear(); Props.forge(b); forge = still(b, true);
        b.clear(); Props.lines(b); lines = still(b, true);
        b.clear(); Props.king(b); king = still(b, true);
        b.clear(); Props.anvil(b); anvil = still(b, true);
        b.clear(); Casting.mold(b); mold = still(b, true);
        b.clear(); Casting.frame(b); frame = still(b, true);
        b.clear();
        Voxels d = Props.dwarf();
        for (double z : new double[]{-0.6, -11.6}) { b.push().at(9.4, 0, z).turn(0, -90, 0); d.draw(b, 0.235); b.pop(); }
        dwarfs = still(b, true);
        b.close();
        crack();
    }

    @Override protected double fast(double t) { return Math.max(part(t, 6.2, 9.0, 0.6), part(t, 12.2, 18.6, 0.6)); }
    @Override public double from() { return 0; }
    @Override public double until() { return END; }

    // ---- the cracks in the wall, drawn once by random walks that branch
    private static final double HX = -0.36, HY = 1.38;
    private final java.util.Set<Long> seen = new java.util.HashSet<>();
    private boolean mark(int px, int py, double way) {
        if (py < 0 || !Props.gate(Math.floorDiv(px, 32), Math.floorDiv(py, 32))) return false;
        if (seen.add((long) px << 32 ^ py & 0xffffffffL)) cracks.add(new double[]{px, py, way});
        return true;
    }
    /** The stone under the hand breaks into a star. Where the star meets a joint between two stones, the light runs along the joints, always outwards. */
    private void crack() {
        java.util.Random r = new java.util.Random(11);
        java.util.PriorityQueue<double[]> todo = new java.util.PriorityQueue<>(java.util.Comparator.comparingDouble(w -> w[4])); // upright?, line, place, direction, way
        for (int i = 0; i < 9; i++) {
            double x = HX * 32, y = HY * 32, a = i * 40 + r.nextDouble() * 24;
            for (int way = 0; way < 90; way++) {
                if (r.nextInt(5) == 0) a += (r.nextDouble() - 0.5) * 60;
                double ox = x, oy = y;
                x += Math.cos(Math.toRadians(a)); y += Math.sin(Math.toRadians(a));
                boolean side = Math.floorDiv((int) Math.floor(x), 64) != Math.floorDiv((int) Math.floor(ox), 64), level = Math.floorDiv((int) Math.floor(y), 64) != Math.floorDiv((int) Math.floor(oy), 64);
                if (!mark((int) Math.floor(x), (int) Math.floor(y), way)) break;
                if (side || level) { for (int d = -1; d <= 1; d += 2) todo.add(side ? new double[]{1, Math.round(x / 64) * 64, y, d, way} : new double[]{0, Math.round(y / 64) * 64, x, d, way}); break; }
            }
        }
        java.util.Set<String> done = new java.util.HashSet<>();
        while (!todo.isEmpty()) {
            double[] w = todo.poll();
            boolean upright = w[0] > 0;
            int line = (int) w[1], at = (int) Math.floor(w[2]), d = (int) w[3], bend = 0;
            if (!done.add(upright + "/" + line + "/" + Math.floorDiv(d > 0 ? at : at - 1, 64) + "/" + d)) continue;
            double way = w[4];
            for (int i = 0; i < 64; i++) {
                at += d; way++;
                if (r.nextInt(5) == 0) bend = Math.max(-2, Math.min(1, bend + (r.nextBoolean() ? 1 : -1)));
                int x = upright ? line + bend : at, y = upright ? at : line + bend;
                boolean ok = mark(x, y, way) | mark(upright ? x - 1 : x, upright ? y : y - 1, way + 2);
                if (!ok) break;
                if (r.nextInt(19) == 0) { double a = (upright ? (r.nextBoolean() ? 0 : 180) : (r.nextBoolean() ? 90 : 270)) + (r.nextDouble() - 0.5) * 70, tx = x, ty = y; int n = 4 + r.nextInt(13); for (int j = 0; j < n; j++) { tx += Math.cos(Math.toRadians(a)); ty += Math.sin(Math.toRadians(a)); if (r.nextInt(4) == 0) a += (r.nextDouble() - 0.5) * 60; if (!mark((int) Math.floor(tx), (int) Math.floor(ty), way + j * 1.5)) break; } }
                if (Math.floorMod(at, 64) == 0) { todo.add(new double[]{w[0], line, at, d, way}); for (int e = -1; e <= 1; e += 2) todo.add(new double[]{1 - w[0], at, line, e, way + r.nextInt(8)}); break; }
            }
        }
        seen.clear();
    }

    // ---- the picture for one moment
    @Override protected void frame(double t) {
        if (t < LIGHT || t >= BLACK && t < BOOM) { shot.fade = 0; shot.fadeAmount = 1; camera(0, 2, 0, 0, 2, 5, 50); lens(); return; }
        if (t < HALL) alone(t); else if (t < WALL) wide(t); else if (t < OPEN) touch(t); else if (t < FORGE) opens(t);
        else if (t < CLOSE) pour(t); else if (t < PRESS) fill(t); else if (t < HIGH) press(t); else if (t < BLACK) high(t); else if (t < SHOW) boom(t); else if (t < HERO) show(t); else hero(t);
    }

    private void lampAt(double power) {
        Vector3f h = actor.hand(1);
        double swing = K.wave(shot.time * 1.1, 5) * 7;
        g.push().at(h.x, h.y - 0.02, h.z).turn(swing, 20, swing * 0.6).scale(1.15); Props.lamp(g, power); g.pop();
        lamp.set(h.x, h.y - 0.36f, h.z);
    }
    /** Slow dust that only shows where light falls on it. */
    private void dust(int n, double x, double y, double z, double sx, double sy, double sz, Vector3f from, double reach, int color, double power) {
        if (low) n /= 3;
        double t = shot.time;
        for (int i = 0; i < n; i++) {
            double px = x + (frac(K.rnd(i, 1) + t * 0.012 * K.rnd(i, 4, -1, 1)) - 0.5) * sx + K.wave(t * 0.4 + i, 2) * 0.15, py = y + (frac(K.rnd(i, 2) - t * 0.01 * K.rnd(i, 5, 0.2, 1)) - 0.5) * sy, pz = z + (frac(K.rnd(i, 3) + t * 0.02 * K.rnd(i, 6, -1, 1)) - 0.5) * sz;
            double d = from.distance((float) px, (float) py, (float) pz), a = Math.pow(K.cut(1 - d / reach), 2);
            glow.dot(0, px, py, pz, K.rnd(i, 7, 0.004, 0.011), color, a * K.rnd(i, 8, 0.2, 1), power * 0.5, 0);
        }
    }
    private static double step(double k) { return STEP + k * PACE; }
    /** Footprints in the old dust, only behind you. z is where you are now. */
    private void prints(double t, double z) {
        for (int i = 0; i < 9; i++) {
            double step = Math.floor((t - STEP) / PACE) - i, q = t - step(step), at = z - SPEED * q, x = Math.floorMod((int) step, 2) == 0 ? -0.15 : 0.15;
            g.paint(0, 0xFF1C1916, 0, 0); g.box(x - 0.12, 0, at - 0.16, x + 0.12, 0.026, at + 0.02, 2); g.box(x - 0.13, 0, at + 0.06, x + 0.13, 0.026, at + 0.34, 2);
            g.paint(0, 0xFFB5A995, 0, 0); // pushed up at the rim
            g.box(x - 0.17, 0, at - 0.18, x - 0.13, 0.05, at + 0.36); g.box(x + 0.13, 0, at - 0.18, x + 0.17, 0.05, at + 0.36); g.box(x - 0.15, 0, at + 0.34, x + 0.15, 0.045, at + 0.39);
            if (q < 1.0) for (int j = 0; j < 9; j++) { double a = K.rnd(j + (int) step * 31, 150, 0, 6.283), r = 0.12 + 0.42 * K.out(q) * K.rnd(j, 151, 0.4, 1); glow.dot(4, x + Math.cos(a) * r, 0.07 + 0.18 * q, at + 0.1 + Math.sin(a) * r, 0.14 + 0.24 * q, 0xFFC890, 0.10 * K.cut(q / 0.06) * K.cut(1 - q), 0.7, K.rnd(j, 152)); }
        }
    }
    private static double frac(double x) { return x - Math.floor(x); }
    private void walker(double t, double z) {
        pose.set(new Pose());
        pose.walk((t - STEP) / PACE, 0.88, 1);
        pose.z = z;
        pose.lArm = 48 + 3 * Math.sin(t * 5); pose.lElbow = 38; pose.lOut = 10; // holds the lamp in front
        pose.rArm *= 0.7;
        pose.headX = 3; pose.headY = 10 * K.wave(t * 0.6, 3);
    }
    private void coldRoom() {
        shot.sky.set(0.010f, 0.016f, 0.030f); shot.ground.set(0.006f, 0.006f, 0.008f); shot.fog.set(0.0030f, 0.0048f, 0.0092f);
        shot.fogThick = 0.026; shot.fogFall = 0.03; shot.fogStart = 2; shot.air = 0.0065;
        shot.grain = 0.035; shot.vignette = 0.55; shot.color = 1.02;
    }

    /** From behind, one small light in a tunnel without an end. */
    private void alone(double t) {
        double z = -21.5 + SPEED * t, k = t / HALL, on = K.soft(t, LIGHT, LIGHT + 0.9) * (1 - 0.35 * K.hit(t, LIGHT + 0.28, 0.07));
        things.add(hall);
        walker(t, z);
        double look = K.soft(t, 1.7, 2.1) * (1 - K.soft(t, 2.7, 3.1)); // a noise somewhere? the lamp goes up, the head turns
        pose.lArm += 26 * look; pose.headY += 34 * look; pose.headX -= 8 * look;
        actor.items = true;
        actor.draw(encoder, stage, pose, things);
        double hand = 0.022, back = K.mix(2.35, 3.15, K.soft(k)); // you walk away from the camera, slowly
        camera(1.05 + K.wave(t * 1.1, 1) * hand, K.mix(1.05, 1.35, K.soft(k)) + K.wave(t * 1.2, 2) * hand, z - back, 0.12 + K.wave(t * 0.9, 3) * hand, 1.45 + K.wave(t, 4) * hand, z + 1.6, 46);
        lens();
        coldRoom();
        lampAt(0.15 + 0.85 * on);
        shot.key(lamp.x, lamp.y, lamp.z, 13, WARM, 9 * on * (1 + 0.05 * K.wave(t * 6, 9)));
        shot.shadowTo(pose.x - 0.2, 0.9, z - 0.6, 118); shot.keySoft = 5;
        shot.light(lamp.x + 0.1, lamp.y + 0.05, lamp.z + 0.15, 2.2, WARM, 0.5 * on);
        shot.light(shot.cam.x - 1.2, shot.cam.y + 0.9, shot.cam.z + 0.2, 4.5, 0xB8C4E8, 0.9 * on); // a little light from the camera, for dark skins
        double far = K.soft(t, 0.9, 2.2);
        shot.light(0, 10, z + 15, 20, COLD, 6 * far); shot.light(-3.5, 3.6, z - 3.5, 8, COLD, 1.6 * far);
        shot.rim(-0.6, 0.5, 0.6, COLD, 0.55 * far);
        shot.focus = 3; shot.blur = 0.5; shot.exposure = 1.3;
        glow.dot(1, lamp.x, lamp.y, lamp.z, 0.55, WARM, 0.5 * on, 1.2, 0);
        things.add(dusty); prints(t, z);
        dust(260, 0, 1.4, z + 0.8, 5, 3, 6, lamp, 3.4, 0xFFD7A0, 5 * on);
        shot.fadeAmount = 1 - K.soft(t, LIGHT, LIGHT + 0.25);
    }

    /** How small you are. */
    private void wide(double t) {
        double k = (t - HALL) / (WALL - HALL), e = K.soft(k), z = -9.2 + SPEED * (t - HALL);
        things.add(hall); things.add(wall); things.add(dwarfs);
        gate(-1);
        walker(t, z);
        pose.headX = -10 * K.soft(t, HALL + 0.6, HALL + 1.2); pose.headY = -32 * K.soft(t, HALL + 0.6, HALL + 1.2); // you look up at them
        actor.items = true;
        actor.draw(encoder, stage, pose, things);
        camera(-11.6 + 0.35 * k, 1.25 + 0.5 * e, -8.6 + 2.2 * k, 3.4, 4.5 + 0.9 * e, -7.0 + 1.2 * k, 62);
        lens();
        coldRoom();
        lampAt(1);
        shot.key(lamp.x, lamp.y, lamp.z, 17, WARM, 30 * (1 + 0.05 * K.wave(t * 6, 9)));
        shot.shadowTo(lamp.x + 5, 2.2, lamp.z, 120); shot.keySoft = 4;
        for (double dz : new double[]{-0.6, -11.6}) shot.light(3.2, 15.5, dz + (dz < -5 ? 3.0 : -3.0), 13, COLD, 26);
        shot.light(-1, 8.5, -6.1, 14, COLD, 9);
        shot.rim(1, 0.2, 0, WARM, 0.8);
        shot.exposure = 1.5; shot.air = 0.0075;
        // their eyes follow the light
        for (double dz : new double[]{-0.6, -11.6}) for (int s = -1; s <= 1; s += 2) {
            double look = K.cut((lamp.z - dz) * 0.12 + 0.5) - 0.5;
            g.paint(0, 0xFFFFC060, 0.35 * K.soft(t, HALL + 0.7, HALL + 1.5), 0);
            g.cube(9.4 - 6 * 0.235, 45 * 0.235, dz + s * 0.94 + look * 0.4, 0.05, 0.13, 0.17);
        }
        glow.dot(1, lamp.x, lamp.y, lamp.z, 1.3, WARM, 0.45, 1.4, 0);
        things.add(dusty); prints(t, z);
        dust(420, 0, 3, z, 14, 7, 14, lamp, 7, 0xFFD7A0, 4);
        // thin cold light that falls from a crack in the ceiling
        for (int i = 0; i < 4; i++) glow.line(1, 2.5 + i * 0.5, 17, -9 + i * 1.4, 6.5 + i * 0.4, 0, -4 + i * 1.8, 0.9, COLD, 0.10, 0.5, 0);
        shot.fadeAmount = 0;
    }

    // ---- the round stone door: -1 = closed
    private void gate(double open) {
        for (int y = 0; y < 8; y++) for (int x = -5; x < 5; x++) {
            if (!Props.gate(x, y)) continue;
            double[] s = stone(x, y, open);
            double ox = s[0], oy = s[1], back = s[2];
            boolean ring = Math.abs(Math.hypot(x + 0.5, Math.max(0, y - 2.0)) - 3.3) < 0.6;
            g.paint(ring ? Props.CHISELED : (x + y & 1) == 0 ? Props.BRICKS : Props.POLISHED, 0xFFFFFFFF, 0, 0);
            g.box(x + ox, y + oy, 5 + back, x + 1 + ox, y + 1 + oy, 6.8 + back);
        }
    }
    /** open = seconds since it began. Every block first comes loose with a jerk, then slides away. */
    private double[] stone(int x, int y, double open) {
        int gx = Math.floorDiv(x, 2), gy = Math.floorDiv(y, 2);
        double cx = gx * 2 + 1, cy = gy * 2 + 1 - 2.8, far = Math.hypot(cx, cy), k = open < 0 ? 0 : open - loose(gx, gy);
        double back = K.out(K.cut(k / 0.16)) * 0.36, away = K.inOut(K.cut((k - 0.20) / 0.72)) * 6.5, l = Math.max(0.6, far);
        return new double[]{cx / l * away, cy / l * away, back};
    }
    private static double loose(int gx, int gy) { return 0.08 + Math.hypot(gx * 2 + 1, gy * 2 + 1 - 2.8) * 0.16 + K.rnd(gx + 9, gy) * 0.12; }
    private void showCracks(double reach, double power, double open) {
        for (double[] c : cracks) {
            double k = K.cut((reach * 2 - c[2]) / 10);
            if (k <= 0) continue;
            double w = (c[2] < 50 ? 0.55 : 0.5) * (0.6 + 0.4 * k);
            g.paint(0, 0xFFFFB040, power * k * (c[2] < 40 ? 1 : 0.75), 0);
            double[] s = stone((int) Math.floor(c[0] / 32), (int) Math.floor(c[1] / 32), open);
            g.cube((c[0] + 0.5) / 32 + s[0], (c[1] + 0.5) / 32 + s[1], 4.992 + s[2], w / 32, w / 32, 0.012);
        }
    }

    /** The hand on the wall: the gold line starts slowly, looks for its way, then runs. */
    private void touch(double t) {
        things.add(hall); things.add(wall);
        gate(-1);
        pose.set(new Pose());
        double k = K.inOut(K.go(t, WALL + 0.05, HAND)), push = K.hit(t, HAND, 0.12), go = K.go(t, CRACK1, OPEN), move = (t - WALL) / (OPEN - WALL);
        pose.z = 4.36 + 0.06 * k; pose.rArm = K.mix(34, 87, k); pose.rTurn = -4 * k; pose.rElbow = K.mix(46, 10, k) + 5 * push; pose.lean = 6 * k; pose.lArm = 20; pose.lElbow = 30; pose.lOut = 10;
        pose.rLeg = 12; pose.lLeg = -14; pose.lKnee = 14; pose.headX = 4 - 12 * K.soft(t, CRACK2, OPEN); pose.headY = -14;
        actor.items = false;
        actor.draw(encoder, stage, pose, things);
        double run = t < CRACK1 ? 0 : 2.5 + 7 * go + 5 * K.soft(t, CRACK2, CRACK2 + 0.25) + 17 * go * go * go * go, kick = 0.10 * K.hit(t, CRACK1, 0.06) + 0.15 * K.hit(t, CRACK2, 0.06) + 0.22 * K.hit(t, CRACK3, 0.06);
        double shine = 0.22 * K.soft(t, CRACK1, CRACK1 + 0.3) + 0.4 * K.soft(t, CRACK2 - 0.1, CRACK2 + 0.3) + 0.45 * K.soft(t, CRACK3 - 0.1, OPEN);
        camera(-1.80 + 0.12 * move, 1.52, 3.56 + 0.06 * move, -0.12, 1.42 + 0.03 * move, 4.74, 42 - 5 * K.soft(move));
        shake(t, kick, 30);
        lens();
        coldRoom();
        lampAt(1);
        showCracks(run, 0.20, -1);
        shot.key(-0.55 , 1.45, 4.62, 7, 0xFFC890, 1.02 * shine); shot.shadowTo(-0.3, 1.4, 3.6, 120); shot.keySoft = 5; shot.keyOutside = 1;
        shot.light(lamp.x, lamp.y, lamp.z, 6, WARM, 1.1 * (1 + 0.05 * K.wave(t * 6, 9)));
        shot.light(HX, HY + 0.7, 4.7, 5, GOLD, 0.33 * shine); shot.light(HX + 0.8, HY - 0.5, 4.7, 5, GOLD, 0.24 * shine);
        shot.rim(-0.5, 0.4, 0.8, GOLD, 0.7 * shine);
        shot.light(shot.cam.x - 0.7, shot.cam.y + 0.5, shot.cam.z - 0.3, 3.2, 0xD8C8B8, 1.5 - 0.6 * K.soft(t, CRACK1, CRACK2 + 0.2)); // a little light from the camera, for dark skins
        shot.focus = 1.7; shot.blur = 0.8; shot.exposure = 1.1; shot.air = 0.010; shot.bloom = 0.09;
        for (int c = 0; c < 3; c++) { double t0 = new double[]{CRACK1, CRACK2, CRACK3}[c], q = t - t0; if (q < 0) continue; // stone dust that jumps out of the cracks
            for (int i = 0; i < 34; i++) { double a = K.rnd(i, 20 + c, 0, 6.28), r = K.rnd(i, 23 + c, 0.05, 0.2 + c * 0.35), v = K.rnd(i, 26 + c, 0.4, 1.8); glow.dot(0, HX + Math.cos(a) * r, HY + Math.sin(a) * r - 2.5 * q * q, 4.95 - v * q, K.rnd(i, 29, 0.004, 0.012), GOLD, K.cut(1 - q / 0.5), 9, 0); } }
        dust(160, -0.5, 1.5, 4.2, 2.4, 1.8, 1.8, new Vector3f(-0.4f, 1.4f, 4.7f), 1.7, 0xFFD79A, 5 * shine + 0.6);
    }

    // ---- inside
    private void warmRoom(double power) {
        shot.sky.set(0.046f, 0.034f, 0.030f).mul((float) power); shot.ground.set(0.060f, 0.026f, 0.008f).mul((float) power); shot.fog.set(0.040f, 0.017f, 0.0075f).mul((float) power);
        shot.fogThick = 0.013; shot.fogFall = 0.04; shot.fogStart = 8; shot.air = 0.0045; shot.bloom = 0.08; shot.vignette = 0.5; shot.contrast = 0.2;
    }
    private void lavaLight(double p) {
        for (int i = 0; i < 4; i++) { double a = Math.toRadians(new double[]{0, 60, 120, 180}[i]); shot.light(CX + Math.cos(a) * 13.6, 2.6, CZ + Math.sin(a) * 13.6, 13, 0xFF7A22, 11 * p * (1 + 0.08 * K.wave(shot.time * 3 + i * 7, i))); }
        shot.light(CX - 7.5, 0.6, CZ - 7.5, 9, 0xFF7A22, 3.2 * p); shot.light(CX + 7.5, 0.6, CZ - 7.5, 9, 0xFF7A22, 3.2 * p);
    }
    private void embers(int n, double power) {
        if (low) n /= 3;
        double t = shot.time;
        for (int i = 0; i < n; i++) {
            double a = K.rnd(i, 41, 0, 6.283), r = K.rnd(i, 42, 5, 14.5), sp = K.rnd(i, 43, 0.6, 2.2), h = frac(K.rnd(i, 44) + t * sp / 16) * 16;
            glow.dot(0, CX + Math.cos(a) * r + K.wave(t * 0.7 + i, 1) * 0.6, h - 1, CZ + Math.sin(a) * r + K.wave(t * 0.6 + i, 2) * 0.6, K.rnd(i, 45, 0.015, 0.045), 0xFF8A2A, K.cut(h / 2) * K.cut((16 - h) / 6), power * K.rnd(i, 46, 0.4, 1.4), 0);
        }
    }
    private void inside(boolean lines) { things.add(forge); if (lines) things.add(this.lines); things.add(anvil); things.add(mold); if (shot.time < BOOM) things.add(frame); things.add(wall); things.add(king); }

    /** The wall opens in heavy blocks, warm light falls on you. */
    private void opens(double t) {
        double s = t - OPEN, k = s / (FORGE - OPEN), flood = K.soft(k * 1.05);
        things.add(hall); inside(true);
        gate(s);
        pose.set(new Pose());
        pose.z = 4.15 - 0.45 * K.soft(s / 0.8); pose.lArm = 14; pose.lElbow = 16; pose.lOut = 9;
        double shade = K.soft(s, 0.45, 0.85) * (1 - K.soft(s, 1.25, 1.75)); // so bright after all the dark
        pose.rArm = K.mix(84, 16, K.soft(s, 0.05, 0.5)) + 95 * shade; pose.rElbow = K.mix(15, 24, k) + 55 * shade; pose.rOut = 7; pose.rTurn = 20 * shade; pose.rLeg = 9 - 14 * K.soft(s, 0.1, 0.5); pose.lLeg = -7 + 14 * K.soft(s, 0.1, 0.5); pose.headX = -5 * flood + 9 * shade; pose.lean = -4 * flood;
        actor.items = false;
        actor.draw(encoder, stage, pose, things);
        double e = K.inOut(k) * 0.8 + 0.2 * k;
        camera(-0.25 - 0.5 * e, 1.35 + 0.25 * e, K.mix(1.2, -0.6, e), 0, K.mix(1.85, 3.3, e), 6, K.mix(52, 72, e));
        double jerk = 0; for (int gx = -3; gx < 3; gx++) for (int gy = 0; gy < 4; gy++) jerk = Math.max(jerk, K.hit(s, loose(gx, gy), 0.09));
        shake(t, 0.16 * jerk + 0.26 * Math.sin(Math.PI * K.cut(k * 1.02)), 21);
        lens();
        warmRoom(0.25 + 0.75 * flood);
        shot.fogStart = 14; shot.air = 0.0085;
        lampAt(1 - 0.6 * flood);
        showCracks(K.mix(54, 210, K.go(s, 0, 0.8)), 0.30, s);
        shot.key(CX, 7.2, CZ - 2, 34, GOLD, 230 * (0.10 + 0.9 * flood)); shot.shadowTo(0, 1.5, 5, 74); shot.keySoft = 3; shot.keyOutside = 1;
        shot.light(lamp.x, lamp.y, lamp.z, 5, WARM, 1.2); shot.light(0, 6.5, 0, 14, COLD, 9);
        lavaLight(0.4 + 0.6 * flood);
        shot.rim(0, 0.25, 1, GOLD, 1.3 * flood);
        shot.exposure = K.mix(0.95, 0.8, flood); shot.bloom = 0.12;
        cast.crucible(g, t); hammerAt(t);
        for (int i = 0; i < 90; i++) { double q = frac(K.rnd(i, 61) + s / 1.3), x = K.rnd(i, 62, -4.4, 4.4), y = K.rnd(i, 63, 0.5, 6.8); glow.dot(4, x, y - q * 1.4, 4.5 - q * 1.6, 0.8 + q * 1.4, 0xE9A060, 0.045 * (1 - q) * K.go(q, 0, 0.2) * K.go(s, 0.05, 0.5), 0.5, K.rnd(i, 64)); }
        // old dust trickles down from the arch, for the first time in ages
        for (int i = 0; i < (low ? 120 : 340); i++) {
            double x = K.rnd(i, 160, -4.6, 4.6), q = s - 0.05 - K.rnd(i, 161, 0, 1.4), top = 2.6 + Math.sqrt(Math.max(0, 22.5 - x * x));
            if (Math.abs(K.wave(x * 2.3, 6)) < 0.18 || q < 0 || q > 1.1) continue; // in thin threads, not everywhere
            double y = top - 0.5 * q - 6.5 * q * q;
            if (y > 0.05) glow.dot(0, x + 0.05 * Math.sin(i + q * 9), y, 4.4 - K.rnd(i, 162, 0, 0.5) - 0.5 * q, K.rnd(i, 163, 0.010, 0.026), 0xFFC27A, K.cut(q / 0.05) * 0.9, 2.2, 0);
            if (i % 9 == 0) glow.dot(4, x, y + 0.5, 4.3, 0.35 + q, 0xE9A060, 0.10 * K.cut(q / 0.1) * K.cut(1 - q / 0.6), 0.7, K.rnd(i, 164));
        }
        embers(120, 4);
    }

    /** five quiet stones high up in the hall, one for every crystal of the nucleus */
    private void stones(double t, double power) {
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(90 + (i - 2) * 38), x = CX + Math.cos(a) * 10.4, z = CZ + Math.sin(a) * 10.4, y = 15.2 + (i % 2) * 1.3 + 0.12 * Math.sin(t * 0.9 + i);
            g.push().at(x, y, z).turn(5, t * 14 + i * 50, 6); Props.gem(g, 0.5, 2.0, Props.GEMS[i], 0.05 * power); g.pop();
            glow.dot(1, x, y, z, 1.5, Props.GEMS[i], 0.20 * power, 0.5, 0);
            shot.light(x, y, z, 7, Props.GEMS[i], 2.2 * power);
        }
    }

    /** The crucible tips over the mold. */
    private void pour(double t) {
        double k = (t - FORGE) / (CLOSE - FORGE), e = K.soft(k), flow = K.soft(t, POUR, POUR + 0.7), in = Casting.arriving(t);
        inside(true);
        camera(K.mix(7.7, 7.2, k), K.mix(9.7, 9.2, e), K.mix(10.6, 11.0, k), K.mix(-0.75, -0.5, e), K.mix(7.6, 7.15, e), CZ, K.mix(65, 61, e));
        shake(t, 0.10 * flow, 9);
        lens();
        warmRoom(0.55 + 0.15 * flow); lavaLight(0.5); shot.fire = 0.5;
        cast.crucible(g, t); hammerAt(t);
        cast.stream(g, t, TOP + Casting.level(t));
        cast.metal(g, t, 99);
        cast.splash(g, glow, t, low);
        stones(t, 1);
        Vector3f lip = Casting.lip(t), pot = Casting.middle(t);
        shot.light(pot.x + 0.8, pot.y + 2.6, CZ - 0.6, 6, 0xFFA040, 12); shot.light(pot.x + 4.5, pot.y + 1.5, CZ - 6.0, 11, 0xFFD8B0, 40); shot.light(pot.x - 4, pot.y + 1, CZ - 4, 9, COLD, 22);
        shot.key(CX + 0.2, K.mix(9.6, 7.4, flow), CZ - 1.3, 26, GOLD, 9 + 46 * flow); shot.shadowTo(CX + 1.2, 1, CZ - 7, 116); shot.keySoft = 5;
        shot.light(CX, 7, CZ + 6.5, 20, 0xFFB890, 26); shot.light(lip.x + 0.3, lip.y + 0.2, CZ - 0.8, 5, GOLD, 6 * flow); shot.light(CX, TOP + 1.5, CZ - 0.4, 5, GOLD, 9 * in); shot.light(3.7, 3.4, CZ - 0.6, 4.5, 0xFFD2A0, 6);
        shot.rim(-0.6, 0.5, 0.7, GOLD, 0.9);
        shot.exposure = 0.98;
        glow.dot(1, lip.x - 0.8, lip.y + 0.7, CZ, 1.6, GOLD, 0.30 * K.soft(t, TIP, POUR), 0.6, 0);
        if (in > 0) glow.dot(1, CX, TOP + 0.9, CZ, 2.0, GOLD, 0.45 * in, 0.9, 0);
        embers(170, 5);
    }

    /** The mold fills up. */
    private void fill(double t) {
        double k = (t - CLOSE) / (PRESS - CLOSE), in = Casting.arriving(t), hot = K.cut(0.35 + 0.65 * K.soft(k * 1.6));
        inside(false);
        camera(K.mix(-3.7, -3.1, k), K.mix(8.9, 8.3, k), K.mix(15.6, 16.1, k), 0.05, 5.80, CZ - 0.05, K.mix(43, 39, K.soft(k)));
        shake(t, 0.09 * in, 11);
        lens();
        warmRoom(0.42); lavaLight(0.45);
        cast.stream(g, t, TOP + Casting.level(t));
        cast.metal(g, t, 99);
        cast.splash(g, glow, t, low);
        shot.key(CX - 0.4, 8.6, CZ - 1.6, 16, GOLD, 9 + 10 * in); shot.shadowTo(CX + 0.4, 4, CZ + 0.8, 100); shot.keySoft = 4;
        shot.light(CX, TOP + 1.7, CZ, 5, 0xFFA040, 4 * hot + 3 * in); shot.light(CX - 5, 8, CZ - 5, 12, COLD, 3);
        shot.rim(0.5, 0.5, 1, GOLD, 0.7);
        shot.exposure = 0.86; shot.bloom = 0.07; shot.focus = 5.5; shot.blur = 0.35;
        glow.dot(1, CX, TOP + 0.8, CZ - 0.3, 1.7, GOLD, 0.20 * hot + 0.15 * in, 0.7, 0);
        for (int i = 0; i < 26; i++) { double q = frac(K.rnd(i, 170) + t * 0.6), a = K.rnd(i, 171, 0, 6.283); glow.dot(4, CX + Math.cos(a) * 1.3, TOP + 0.7 + 2.4 * q, CZ + Math.sin(a) * 0.7, 0.35 + 0.8 * q, 0xF0A050, 0.055 * hot * K.cut(q / 0.2) * (1 - q), 0.8, K.rnd(i, 172)); }
        embers(80, 4);
    }

    private double hammerY(double t) {
        double low1 = TOP + Casting.HIGH[0], low2 = TOP + Casting.HIGH[1], low3 = Casting.BAR_TOP + 0.004;
        if (t < PRESS) return 15.2;
        if (t < HIT1) { // up on its chains, tooth by tooth, then it falls
            double r = K.go(t, PRESS + 0.10, HIT1 - 0.36) * 4, n = Math.floor(r), y = 8.4 + 0.75 * (n + K.soft(K.cut((r - n) * 1.7)));
            return K.mix(y, low1, Math.pow(K.go(t, HIT1 - 0.26, HIT1), 2.4));
        }
        double f = HIT1 + FREEZE[0];
        if (t < HIT2) { double up = K.mix(low1, 13.2, K.inOut(K.go(t, f + 0.18, HIT2 - 0.36))); return K.mix(up, low2, Math.pow(K.go(t, HIT2 - 0.28, HIT2), 2.4)); }
        f = HIT2 + FREEZE[1];
        if (t < BOOM) { double up = K.mix(low2, 14.6, Math.pow(K.go(t, f + 0.22, BLACK - 0.42), 1.25)); return K.mix(up, 5.6, Math.pow(K.go(t, BLACK - 0.36, BLACK), 2.0)); }
        return low3 + 4.4 * Math.pow(K.go(t, SHOW + 0.15, HERO + 0.1), 1.7);
    }
    private void hammerAt(double t) {
        double y = hammerY(t);
        if (y > 24.9) return;
        g.push().at(CX, y, CZ).normals(); hammer.draw(g, 0.21); g.pop();
        for (int s = -1; s <= 1; s += 2) { g.paint(Props.IRON, 0xFFB0A8A8, 0, 0.7); g.cube(CX + s * 2.62, y + 1.35, CZ, 0.32, 0.30, 0.34); Casting.chain(g, CX + s * 2.72, y + 1.5, CZ, CX + s * 2.72, 31, 1.5); }
    }

    /** The last drop, the hammer goes up, two hits. */
    private void press(double t) {
        boolean two = t >= TWO;
        double h1 = K.hit(t, HIT1 + FREEZE[0], 0.20), h2 = K.hit(t, HIT2 + FREEZE[1], 0.22), hot = Casting.hot(t), k = two ? (t - TWO) / (HIGH - TWO) : (t - PRESS) / (TWO - PRESS);
        inside(true);
        if (!two) camera(6.9 - 0.4 * k, 8.3 - 0.2 * k, 11.6 + 0.3 * k, 0.75, K.mix(6.5, 6.1, K.soft(k)), CZ, 60);
        else camera(-4.5 + 0.45 * k, 8.1 - 0.2 * k, 14.9 + 0.3 * k, 0.15, 6.5, CZ, 48);
        shake(t, 0.6 * K.hit(t, HIT1, 0.24) + 0.85 * K.hit(t, HIT2, 0.26), 25);
        lens();
        warmRoom(0.5); lavaLight(0.42); shot.fire = 0.55;
        if (!two) cast.crucible(g, t);
        double y = hammerY(t);
        hammerAt(t);
        cast.stream(g, t, TOP + 1.2);
        cast.metal(g, t, y); cast.cracks(g, t);
        if (!two) cast.splash(g, glow, t, low);
        stones(t, 0.8);
        shot.key(CX + (two ? -1.6 : 1.2), TOP + 2.0, CZ - 2.9, 22, 0xFFA040, 10 + 16 * h1 + 18 * h2); shot.shadowTo(CX + (two ? 2 : 1), 1, CZ - 8, 116); shot.keySoft = 5;
        shot.light(CX, TOP + 1.7, CZ - 0.9, 6, 0xFF9A38, 9 * hot + 8 * (h1 + h2)); shot.light(CX, 7, CZ + 6.5, 20, 0xFFB890, 24); shot.light(two ? -5 : 7, 7, CZ - 8, 14, COLD, two ? 4 : 7); shot.light(3.7, 3.4, CZ - 0.6, 4.5, 0xFFD2A0, 6);
        shot.rim(0, 0.35, 1, GOLD, 0.9);
        shot.exposure = 0.92; shot.split = 0.05 * (h1 * 0.5 + h2 * 0.7);
        glow.dot(1, CX, TOP + 0.9, CZ - 0.9, 1.8 + 1.5 * (h1 + h2), GOLD, 0.35, 0.5 * hot + 0.8 * (h1 + h2), 0);
        for (int c = 0; c < 2; c++) sparks(t, HITS[c] + FREEZE[c] * 0.6, FORCE[c], 130 + c * 130, c);
        Casting.steam(glow, t, HIT1 + 0.1, HIGH, 0.07, 0xF0A868);
        embers(150, 5);
        shot.shock.set((float) CX, 2, (float) CZ);
        for (int c = 0; c < 2; c++) { double q = t - HITS[c] - FREEZE[c]; if (q >= 0 && q < 0.7) { shot.shockRadius = 15 * K.out(q / 0.7) * (0.6 + 0.4 * FORCE[c]); shot.shockWide = 0.9; double p = 8 * FORCE[c] * (1 - q / 0.7); shot.shockColor.set((float) p, (float) (p * 0.36), (float) (p * 0.05)); } }
    }

    /** It goes up much higher than before, and takes light and sound with it. Then it falls. */
    private void high(double t) {
        double k = (t - HIGH) / (BLACK - HIGH), breath = K.soft(k * 1.15), y = hammerY(t), hot = Casting.hot(t);
        inside(true);
        double el = Math.toRadians(K.mix(36, 55, K.soft(k * 1.25)) - 7 * K.in(K.go(t, BLACK - 0.32, BLACK))); camera(0.25 - 0.25 * k, 4.75, 15.9 + 0.35 * k, 0, 4.75 + 6 * Math.sin(el), 15.9 + 0.35 * k + 6 * Math.cos(el), K.mix(72, 68, k));
        shake(t, 0.05 + 0.10 * breath, 17);
        lens();
        double room = 1 - 0.80 * breath;
        warmRoom(0.5 * room); lavaLight(0.5 * room); shot.fire = 0.55 * (0.3 + 0.7 * room);
        hammerAt(t);
        cast.metal(g, t, 99);
        stones(t, 0.8 * room);
        shot.key(CX - 1.2, TOP + 2.0, CZ - 2.2, 20, 0xFFA040, 9 * (1 - 0.4 * breath)); shot.shadowTo(CX, 10, CZ + 1, 120); shot.keySoft = 5;
        shot.light(CX, TOP + 1.7, CZ - 0.6, 8, 0xFF9030, 12 * hot); shot.light(CX, y - 2.2, CZ - 0.8, 6, 0xFF9A48, 6.5 - 2.5 * breath); shot.light(CX, 7, CZ + 6.5, 20, 0xFFB890, 20 * room);
        shot.rim(0, 0.35, 1, GOLD, 0.8);
        shot.exposure = 0.95; shot.vignette = 0.5 + 0.35 * breath;
        glow.dot(1, CX, TOP + 1.0, CZ - 0.3, 1.8, GOLD, 0.3, 0.5, 0);
        for (int i = 0; i < (low ? 70 : 220); i++) { double q = frac(K.rnd(i, 81) + Math.pow(k, 1.6) * 3.2), r = K.rnd(i, 82, 5, 11) * (1 - 0.7 * K.in(q)), b = K.rnd(i, 83, 0, 6.28) + q * 1.4, h = TOP + 1 + K.rnd(i, 84, -3.5, 8) * (1 - q); if (shot.cam.distance((float) (CX + Math.cos(b) * r), (float) h, (float) (CZ + Math.sin(b) * r)) < 4) continue; double r2 = r + 0.45; glow.line(0, CX + Math.cos(b) * r, h, CZ + Math.sin(b) * r, CX + Math.cos(b - 0.05) * r2, h + 0.05, CZ + Math.sin(b - 0.05) * r2, 0.014, 0xFFB860, breath * q * (1 - q) * 3, 5, 0); }
        shot.fadeAmount = K.in(K.go(t, BLACK - 0.11, BLACK - 0.01));
    }

    /** Sparks that fly low and fast out of the hit. */
    private void sparks(double t, double t0, double force, int n, int seed) {
        double q = t - t0;
        if (q < 0 || q > 1.1) return;
        if (low) n /= 3;
        for (int i = 0; i < n; i++) {
            double a = K.rnd(i, 90 + seed, 0, 6.283), up = Math.pow(K.rnd(i, 93 + seed), 1.6) * 1.1, v = K.rnd(i, 96 + seed, 4, 17) * (0.6 + 0.4 * force), life = K.rnd(i, 99 + seed, 0.25, 1.0);
            if (q > life) continue;
            double drag = (1 - Math.exp(-2.2 * q)) / 2.2, old = (1 - Math.exp(-2.2 * Math.max(0, q - 0.028))) / 2.2, cx = Math.cos(a) * Math.cos(up), sz = Math.sin(a) * Math.cos(up), sy = Math.sin(up);
            double r0 = 1.7, x = CX + cx * (r0 + v * drag), z = CZ + sz * (r0 * 0.6 + v * drag), y = TOP + 1.15 + sy * v * drag - 5.5 * q * q, qo = Math.max(0, q - 0.028), xo = CX + cx * (r0 + v * old), zo = CZ + sz * (r0 * 0.6 + v * old), yo = TOP + 1.15 + sy * v * old - 5.5 * qo * qo;
            glow.line(0, xo, yo, zo, x, y, z, K.rnd(i, 102, 0.012, 0.03) * (0.7 + 0.5 * force), K.mixColor(0xFFF2C8, 0xFF7A1E, q / life), 1 - Math.pow(q / life, 3), 13, 0);
        }
    }

    /** BOOM: the third and last press. */
    private void boom(double t) {
        inside(true);
        double q = t - BOOM, boom = K.hit(t, BOOM, 0.32), k = K.out5(q / 0.9);
        camera(CX - 1.0, 3.6, CZ - 10.6 - 1.7 * k - 0.5 * q, CX + 0.35, 6.9 - 0.3 * q, CZ, 72 - 4 * k);
        shake(t, 1.25 * K.cut(1 - q / 1.0), 24);
        lens();
        double dusty = K.soft(q, 0.28, 0.8);
        warmRoom(0.7); lavaLight(0.55 + 0.25 * boom); shot.fire = 0.85 + 0.3 * boom;
        shot.fog.mul((float) (0.3 + 0.7 * dusty)); shot.air *= 0.15 + 0.85 * dusty; shot.bloom = 0.055 + 0.025 * dusty;
        Casting.rubble(g, t);
        hammerAt(t);
        stones(t, 0.8 + boom);
        shot.key(CX, 12.5, CZ + 9.5, 44, GOLD, 40 + 40 * boom); shot.shadowTo(CX, 5.0, CZ - 1, 84); shot.keySoft = 3;
        shot.light(CX, TOP + 1.1, CZ - 1.9, 8, GOLD, 7 + 22 * boom); shot.light(CX + 6, 3, CZ + 4, 14, 0xFF7A22, 9); shot.light(CX - 6, 3, CZ + 4, 14, 0xFF7A22, 9); shot.light(-3, 8, 9, 16, COLD, 5);
        shot.rim(CX - shot.cam.x, 1.6, CZ - shot.cam.z, GOLD, 1.5);
        shot.exposure = 0.86; shot.split = 0.10 * boom;
        // the ring, the light, the wall of dust
        double p = 10 * K.cut(1 - q / 0.95), press = Casting.BAR_TOP;
        shot.shock.set((float) CX, 2, (float) CZ); shot.shockRadius = 1 + 25 * K.out(q / 1.0); shot.shockWide = 1.3; shot.shockColor.set((float) p, (float) (p * 0.40), (float) (p * 0.07));
        glow.ring(CX, press - 0.1, CZ, 1 + 24 * K.out(q / 0.9), GOLD, 0.8 * K.cut(1 - q / 0.8), 1.0); // soft: together with the white it must not count as a third flash
        glow.rays(CX, press, CZ + 2.2, 21 * K.out(q / 0.25), 30, 0.2 + q * 0.25, GOLD, 0.95 * K.cut(1 - q / 1.1), 1.9, 9);
        glow.dot(1, CX, press, CZ - 1.7, 1.6 + 1.6 * K.out(q / 0.2), GOLD, 0.6 * K.cut(1 - q / 0.7), 1.0, 0);
        // light squeezes out between hammer and mold
        for (int s = -1; s <= 1; s += 2) glow.line(1, CX, press - 0.12, CZ - 1.6, CX + s * (2.6 + 5 * K.out(q / 0.15)), press - 0.12, CZ - 1.6, 0.16, HOT, K.cut(1 - q / 0.7), 5, 0);
        for (int i = 0; i < (low ? 30 : 84); i++) { double an = K.rnd(i, 110, 0, 6.283), r = 2 + (12 + K.rnd(i, 111, -3, 3)) * K.out(q / 1.0); glow.dot(4, CX + Math.cos(an) * r, 2.4 + K.rnd(i, 112, 0, 2.6) + q, CZ + Math.sin(an) * r, 1.4 + 2.2 * q, 0xF09A48, 0.13 * K.cut(1 - q / 1.4) * dusty, 1.0, K.rnd(i, 113)); }
        Casting.steam(glow, t, BOOM, SHOW, 0.13 * K.soft(q, 0.1, 0.5), 0xE8C8A8);
        shot.bendX = 0.5; shot.bendY = 0.56; shot.bendRadius = 0.05 + 1.5 * q / 0.6; shot.bendPower = 0.035 * K.cut(1 - q / 0.6);
        sparks(t, BOOM, 1.4, 420, 3); sparks(t, BOOM + 0.05, 1.0, 200, 4);
        embers(110, 5);
        if (!calm) { double fl = q < 0.03 ? 1 : K.cut(1 - (q - 0.03) / 0.20); shot.fade = 0xFFEFC4; shot.fadeAmount = 0.92 * fl * fl * fl; }
    }

    /** Dust settles, steam, the hammer goes up slowly: the finished bar lies in the open mold and cools down to gold. */
    private void show(double t) {
        double k = (t - SHOW) / (HERO - SHOW), e = K.soft(k), y = hammerY(t), open = K.soft(t, SHOW + 0.35, SHOW + 1.0), heat = 1 - K.soft(t, SHOW + 0.45, HERO - 0.05);
        inside(false);
        camera(K.mix(-3.3, -2.7, e), K.mix(6.55, 7.75, e), K.mix(15.9, 16.0, e), 0.05, K.mix(6.0, 5.62, e), CZ, K.mix(42, 36, e));
        shake(t, 0.10 * (1 - k), 9);
        lens();
        warmRoom(0.38); lavaLight(0.4);
        hammerAt(t); Casting.rubble(g, t);
        g.push().at(CX, Casting.BAR_Y, CZ).scale(U);
        Ingot.draw(g, -1.1 + 2.3 * K.soft(t, SHOW + 0.7, HERO + 0.1), 0, 0, false, heat);
        g.pop();
        shot.key(CX - 2.6, 11.5, CZ - 5.5, 22, 0xFFD9A8, 18 + 5 * open); shot.shadowTo(CX, 5.4, CZ, 40); shot.keySoft = 3; shot.keyOutside = 0.6;
        shot.light(CX, Casting.BAR_TOP + 0.5, CZ - 0.3, 4.5, 0xFF8A30, 1 + 7 * heat); shot.light(CX + 3.4, 7.2, CZ - 1.5, 7, GOLD, 2.2 * open); shot.light(CX - 5, 8, CZ + 2, 12, COLD, 5);
        shot.rim(0.4, 0.6, 1, GOLD, 0.8);
        shot.exposure = 0.90; shot.bloom = 0.07; shot.focus = 5; shot.blur = 0.4;
        glow.dot(1, CX, Casting.BAR_TOP, CZ - 0.9, 1.6, 0xFFA040, 0.30 * heat, 0.7, 0);
        Casting.steam(glow, t, SHOW - 0.8, HERO - 0.5, 0.17 * (1 - 0.6 * e), 0xD8D0CC);
        for (int i = 0; i < 40; i++) { double q = t - SHOW - 0.2 - K.rnd(i, 180, 0, 0.5); if (q < 0 || q > 0.7) continue; double a = K.rnd(i, 181, -0.5, 0.5) + (i % 2 == 0 ? 0 : Math.PI), v = K.rnd(i, 182, 2, 5); glow.dot(4, CX + Math.cos(a) * (1.9 + v * q * (1 - 0.5 * q)), TOP + 0.75 + 0.5 * q, CZ + Math.sin(a) * (1.0 + v * q), 0.25 + 1.0 * q, 0xDCD4D0, 0.13 * K.cut(q / 0.05) * (1 - q / 0.7), 0.9, K.rnd(i, 183)); } // it hisses out at both sides
        dust(160, CX, 7, CZ, 6, 4, 6, new Vector3f((float) CX, 6.6f, (float) CZ), 3.2, 0xFFD7A0, 4);
        shot.fadeAmount = 0;
    }

    /** You lift it over your head, slowly: it is heavy. */
    private void hero(double t) {
        things.add(forge); things.add(anvil); things.add(wall);
        double s = t - HERO, lift = K.inOut(K.go(t, HERO + 0.12, TITLE - 0.12)), slam = K.hit(t, TITLE, 0.16), strain = Math.sin(Math.PI * K.cut(lift)), u = U;
        pose.set(new Pose());
        pose.x = CX; pose.y = TOP; pose.z = CZ; pose.turn = 180;
        pose.rArm = K.mix(160, 176, lift) + 1.0 * Math.sin(t * 2.2) + 0.7 * strain * K.wave(t * 13, 7); pose.lArm = pose.rArm; pose.rElbow = pose.lElbow = K.mix(34, 6, lift); pose.rOut = pose.lOut = K.mix(-19, -21, lift);
        pose.reach = K.mix(2.3, 3.45, lift) + 0.75 * strain;
        pose.headX = K.mix(12, -16, lift); pose.lean = K.mix(6, -5, lift);
        double bend = K.mix(47, 0, lift); pose.rLeg = 5 + bend; pose.lLeg = -5 + bend; pose.rKnee = pose.lKnee = bend * 2; pose.rLegOut = pose.lLegOut = 7; pose.hip = 0.75 * (1 - Math.cos(Math.toRadians(bend)));
        actor.items = false;
        actor.draw(encoder, stage, pose, things);
        Vector3f right = actor.hand(0), left = actor.hand(1), a = new Vector3f(right).add(left).mul(0.5f);
        // it lies exactly on both hands
        double yaw = K.mix(10, 23, lift) + 5 * Math.sin(s * 0.9), pitch = K.mix(-22, -40, lift), roll = -9 * lift;
        Matrix3f turn = new Matrix3f().rotateZ((float) Math.toRadians(roll)).rotateYXZ((float) Math.toRadians(yaw), (float) Math.toRadians(pitch), 0);
        double px = CX, pz = a.z + 0.02, py = Math.max(right.y - Ingot.under(turn, u, right.x - px, right.z - pz), left.y - Ingot.under(turn, u, left.x - px, left.z - pz));
        for (Vector3f c : actor.hat()) py = Math.max(py, c.y + 0.012 - Ingot.under(turn, u, c.x - px, c.z - pz)); // never through the head

        double k = K.soft(s / (END - HERO) * 1.1), ang = Math.toRadians(K.mix(34, 3, k)), d = K.mix(6.9, 8.4, K.soft(s / 2.6));
        camera(CX + Math.sin(ang) * d, K.mix(5.6, 5.35, k), CZ - Math.cos(ang) * d, CX, K.mix(6.25, 6.42, K.soft(s / 1.6)), CZ, 50);
        shake(t, 0.35 * slam, 24);
        lens();
        shot.sky.set(0.0075f, 0.0110f, 0.0210f); shot.ground.set(0.006f, 0.005f, 0.006f); shot.fog.set(0.0012f, 0.0019f, 0.0040f);
        shot.fogThick = 0.02; shot.fogFall = 0.03; shot.fogStart = 8; shot.air = 0.0042; shot.bloom = 0.065; shot.vignette = 0.55; shot.contrast = 0.35; shot.fire = 0.002; shot.exposure = 0.86;
        // strong light from behind and above, soft light on you
        shot.key(CX, 15.5, CZ + 6.0, 24, GOLD, 70 + 25 * lift + 25 * slam); shot.shadowTo(CX, 5.6, CZ - 0.2, 34); shot.keySoft = 2; shot.keyOutside = 0;
        Vector3f side = new Vector3f(shot.cam).sub(shot.look).normalize();
        shot.light(shot.cam.x + side.z * 1.8, shot.cam.y + 1.6, shot.cam.z - side.x * 1.8, 11, 0xFFE6D2, 3.5 + 1.3 * lift);
        shot.light(CX + side.x * 2.3 + side.z * 0.9, TOP + 1.15, CZ + side.z * 2.3 - side.x * 0.9, 4.2, 0xFFF0E2, 3.7 + 1.2 * lift); shot.light(CX + side.x * 2.0 - side.z * 1.3, TOP + 0.55, CZ + side.z * 2.0 + side.x * 1.3, 3.6, 0xFFEAD8, 1.8 + 0.6 * lift);
        shot.light(CX - 10, 11, CZ + 2, 22, COLD, 5); shot.light(CX + 10, 12, CZ + 6, 22, COLD, 5);
        shot.rim(CX - shot.cam.x, 4.5, CZ - shot.cam.z, GOLD, 2.6);
        // two edges from the side, one light for the front of the bar
        double w = u * u * 3;
        shot.light(px + 9.2 * u, py + 1.5 * u, pz - 1.0 * u, 8 * u, GOLD, 2.5 * w); shot.light(px - 9.2 * u, py + 1.5 * u, pz - 1.0 * u, 8 * u, GOLD, 4 * w);
        shot.light(px + 5 * u, py + 8.0 * u, pz - 5.5 * u, 13 * u, 0xFFD49A, 24 * w); shot.light(px - 3 * u, py + 2.0 * u, pz - 9 * u, 12 * u, 0xFFC884, 13 * w);
        shot.light(a.x, a.y + 0.10, a.z - 0.30, 2.6, GOLD, 0.35);
        g.push().at(px, py, pz).turn(0, 0, roll).turn(pitch, yaw, 0).scale(u);
        double shine = K.mix(-14, 14, K.go(t, SHINE, SHINE + 0.70));
        Ingot.draw(g, yaw / 20, shine, Math.abs(shine) > 13.9 ? 0 : 2.4, false, 0);
        g.m.transformPosition(corner.set((float) -Ingot.A2, (float) Ingot.H, (float) -Ingot.B2));
        g.pop();
        // light rays from behind it, they grow while it goes up
        Vector3f far = new Vector3f((float) px, (float) py, (float) pz), dir = new Vector3f(far).sub(shot.cam).normalize();
        far.add(dir.mul((float) (6.0 * u)));
        glow.rays(far.x, far.y, far.z, K.mix(3.0, 5.9, lift), 15, t * 0.10, GOLD, 0.10 + 0.52 * lift + 0.25 * slam, 0.62 + 0.3 * slam, 5);
        glow.dot(1, far.x, far.y, far.z, 11 * u, GOLD, 0.12 + 0.18 * lift + 0.15 * slam, 0.5, 0);
        flash(corner, Math.sin(Math.PI * K.go(t, TITLE - 0.02, TITLE + 0.38)) + 0.5 * Math.sin(Math.PI * K.go(t, SHINE + 0.42, SHINE + 0.76)));
        // gold dust that stays
        for (int i = 0; i < (low ? 60 : 170); i++) { double r = K.rnd(i, 130, 1, 9), an = K.rnd(i, 131, 0, 6.283), h = frac(K.rnd(i, 132) - t * K.rnd(i, 133, 0.02, 0.06)) * 12; glow.dot(0, CX + Math.cos(an + t * 0.08) * r, 2.5 + h, CZ + Math.sin(an + t * 0.08) * r, K.rnd(i, 134, 0.008, 0.026), GOLD, 0.4 + 0.6 * Math.abs(K.wave(t * 1.2 + i, 6)), 8, 0); }
        if (t >= TITLE - 0.09) Letters.title(this, "DIVAN'S ALLOY", t - TITLE, 0xFFFFD98A, GOLD);
        if (t > OUT) shot.alpha = 1 - K.soft(t, OUT, END);
    }
    /** a short star of light on an edge */
    private void flash(Vector3f at, double k) {
        if (k < 0.02) return;
        Vector3f d = new Vector3f(shot.look).sub(shot.cam).normalize(), r = new Vector3f(d).cross(0, 1, 0).normalize(), u = new Vector3f(r).cross(d), p = new Vector3f(at).sub(new Vector3f(d).mul(0.3f));
        for (Vector3f a : new Vector3f[]{r, u}) { double l = (a == u ? 0.62 : 0.95) * k; glow.line(1, p.x - a.x * l, p.y - a.y * l, p.z - a.z * l, p.x + a.x * l, p.y + a.y * l, p.z + a.z * l, 0.045, HOT, k, 6, 0); }
        glow.dot(1, p.x, p.y, p.z, 0.28 * k, HOT, 0.8, 3, 0);
    }
    /** for the letters */
    Geo lit() { return g; }
}
