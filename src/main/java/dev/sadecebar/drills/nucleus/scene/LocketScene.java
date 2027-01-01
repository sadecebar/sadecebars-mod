package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;

import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static dev.sadecebar.drills.nucleus.scene.WhenLocket.*;

/**
 * SHATTERED LOCKET, the big win of a Vanguard corpse. Cold and lonely first: you walk through a tunnel of ice with snow in the wind, past frozen explorers, into the giant hall of the Vanguard. It holds a lump of ice.
 * You move the ice away with your hand, and there is only light in it. The light runs through the hall and up one wall after the other, the explorers become golden dust, all of it flies back - and goes out. One second of nothing.
 * Then the jackpot: the locket pops up as a giant, the only time it is seen, and coins rain.
 */
public final class LocketScene extends ShaftScene {
    private static final BlockState PACKED = Nest.block("minecraft:packed_ice"), BLUE = Nest.block("minecraft:blue_ice");
    private static final Corpse.Kind[] KINDS = {Corpse.Kind.LAPIS, Corpse.Kind.UMBER, Corpse.Kind.TUNGSTEN};
    private static final int FRONT = 3; // the side with the frame looks to the camera
    private final Stage.Draw[] heaps = new Stage.Draw[14]; // they grow, layer by layer
    private final Geo cube = new Geo(400); // the real locket, drawn with its own picture
    private final Corpse vanguard = new Corpse().vanguard(), body = new Corpse();
    private final Locket locket = new Locket(dev.sadecebar.drills.nucleus.Loot.stack("SHATTERED_PENDANT"));
    private final List<Stage.Draw> mine = java.util.Collections.synchronizedList(new ArrayList<>());
    private final Pose you = new Pose(), to = new Pose();
    private final long made = System.nanoTime();

    public LocketScene(Stage stage, Actor actor) { super(stage, actor); snowFrom = OPEN; }
    @Override public void build() {
        hall = new Hall();
        Geo b = new Geo(80000);
        hall.put(b); place = stage.still(b, Nest.atlas(), Nest.sharp(), true); mine.add(place); b.close();
        for (int i = 0; i < heaps.length; i++) { Geo h = new Geo(12000); heap(h, 430, -3.9, 4.7, 2.4, 1.9, 1, i); heap(h, 430, 3.6, 4.6, 2.5, 2.1, 2, i); heap(h, 130, 0.4, 6.2, 2.4, 0.25, 3, i); if (!h.empty()) heaps[i] = still(h, true); h.close(); }
    }
    /** The heads and the locket come from the game's own server of skins. Without them there are plain blocks. */
    @Override public boolean there() { synchronized (mine) { for (Stage.Draw d : mine) if (!d.there()) return false; } return super.there() && (locket.skin() != null && vanguard.ready() && body.ready() || System.nanoTime() - made > 2_500_000_000L); }
    @Override public void close() { synchronized (mine) { for (Stage.Draw d : mine) stage.drop(d); mine.clear(); } cube.close(); super.close(); }
    @Override public double from() { return 0; }
    @Override public double until() { return END; }
    @Override protected double fast(double t) { return Math.max(part(t, OPEN - 0.25, OPEN + 1.0, 0.08), part(t, POP - 0.05, POP + 1.2, 0.08)); }

    private void golden(double far, double power) {
        shot.gold(0xFFB648, 1.55 * power, far); shot.goldFirst = 180; shot.goldTurn = 9; shot.goldWide = 5; shot.goldFirst = 180;
        shot.fog.lerp(new Vector3f(0.085f, 0.043f, 0.010f), (float) (0.75 * K.soft(far / 45)));
    }
    // ---- the things

    private void seats(double[] up, double own) {
        for (int i = 0; i < hall.seats.size(); i++) { double[] q = hall.seats.get(i); double u = up == null ? 0 : up[i]; body.headX = K.mix(24, -16, u); body.put(actor, blocks, q[0], q[1], q[2], q[3], KINDS[i % 3], own * u); }
        body.headX = 24;
    }
    /** up 0..1: it lifts its head */
    private void vanguard(double up, double own) { double x = vanguard.headX, z = vanguard.headZ; vanguard.headX = K.mix(x, -18, up); vanguard.headZ = K.mix(z, 0, up); vanguard.put(actor, blocks, 0.1, 0, 4.05, 4, Corpse.Kind.VANGUARD, own); vanguard.headX = x; vanguard.headZ = z; }
    /** The player with everything that is worn and held. busy = the right hand is needed, then the left one holds the thing */
    private void me(boolean busy) { actor.left(busy); actor.put(you, 0); }
    /** Carries it at the side, like everybody does. The arm swings only a little */
    private void carry(double step) { you.rArm = 13 + 6 * Math.sin(step * Math.PI); you.rElbow = 20; you.rOut = 7; }
    private void kneel(double x, double z, double turn) {
        you.set(new Pose()); you.x = x; you.z = z; you.turn = turn; you.hip = 0.36; you.rLeg = -4; you.rKnee = 86; you.lLeg = 82; you.lKnee = 80; you.lean = 14;
        you.rArm = 62; you.rOut = 4; you.rElbow = 16; you.lArm = -12; you.lOut = 20; you.lElbow = 4; you.headX = 16; // the left hand holds the thing low beside the knee
    }
    /** Your right hand at the lump: how high (0 low .. 1 top), how far from left to right (0 .. 1), pulled back (0 .. 1) */
    private void touch(double high, double over, double back) { you.rArm = K.mix(70, 97, high) + 4 * Math.sin(Math.PI * over) - 26 * back; you.rTurn = K.mix(84, 20, over); you.rOut = 0; you.rElbow = 6 + 52 * back; }
    /** The real locket: middle, edge in blocks, turned. own = how much it shines by itself */
    private void locket(double x, double y, double z, double edge, double tx, double ty, double tz, double own) { cube.push(); cube.at(x, y, z).turn(tx, ty, tz); locket.draw(cube, edge / 8, FRONT, 0xFFFFFFFF, own, 0.25); cube.pop(); }
    private void ice(double x, double y, double z, double edge, double tx, double ty, double tz, double crack, double glow, double left, double away) { g.push(); g.at(x, y, z).turn(tx, ty, tz); Locket.ice(g, edge / 8, crack, glow, left, away); g.pop(); }
    private void piece(BlockState b, double x, double y, double z, double s, int i, double own, double spin) {
        blocks.push(); blocks.at(x, y, z).turn(360 * K.rnd(i, 21) + spin * K.rnd(i, 26, -1, 1), 360 * K.rnd(i, 22) + spin * K.rnd(i, 27, -1, 1), 360 * K.rnd(i, 23)).scale(s * (0.7 + 0.6 * K.rnd(i, 24)), s * (0.7 + 1.1 * K.rnd(i, 25)), s).at(-0.5, -0.5, -0.5); Nest.model(blocks, b, null, null, own, 1); blocks.pop();
    }
    /** Ice that has come loose and hangs in the air. up 0..1 = how far it has risen from the floor and out of the walls, q = its own slow time */
    private void floating(int n, double from, double to, double nearX, double nearZ, double free, double up, double q) {
        for (int i = 0; i < (low ? n / 2 : n); i++) {
            double a = K.rnd(i, 11) * 6.283, d = K.mix(from, to, Math.sqrt(K.rnd(i, 12))), y = (0.6 + 13 * K.rnd(i, 13)) * (0.35 + 0.65 * up) + 0.10 * Math.sin(q * 0.7 + i), x = d * Math.sin(a), z = 4 + d * Math.cos(a); if (Math.hypot(x - nearX, z - nearZ) < free) continue;
            piece(i % 3 == 0 ? BLUE : PACKED, x, y, z, (0.14 + 0.75 * K.rnd(i, 14) * K.rnd(i, 15) * Math.min(1, d / 6)) * K.soft(up * 3), i, 0.004, 40 * q);
        }
    }
    /** Golden dust that rises */
    private void dust(double x, double y, double z, int n, double wide, double high, double t, double power) {
        for (int i = 0; i < (low ? n / 2 : n); i++) { double u = K.rnd(i, 31) + t * K.rnd(i, 35, 0.35, 0.75), k = u - Math.floor(u), a = K.rnd(i, 32) * 6.283 + 2.2 * k, d = wide * (0.25 + 0.75 * K.rnd(i, 33)) * (1 + 0.8 * k); glow.dot(0, x + d * Math.sin(a), y + high * k * k, z + d * Math.cos(a) * 0.7, 0.012 + 0.022 * K.rnd(i, 34) * (1 - 0.5 * k), i % 4 == 0 ? 0xFFF2C8 : 0xFFC050, power * (1 - k) * K.cut(k * 12), 5, 0); }
    }
    /** What a figure becomes: golden dust that leaves it where the edge is just now, and rises */
    private void ashes(double x, double y, double z, int seed, double t) {
        for (int i = 0; i < (low ? 160 : 420); i++) {
            int s = seed * 1000 + i; double h = 1.45 * Math.pow(K.rnd(s, 71), 1.25), born = GOLD + (GATHER - 0.40 - GOLD) * (0.12 + 0.80 * K.cut(1 - (h + 0.15) / 1.9)), q = t - born; if (q < 0) continue;
            double a = K.rnd(s, 72) * 6.283, d = (h < 0.45 ? 0.55 : h > 0.95 ? 0.24 : 0.32) * Math.sqrt(K.rnd(s, 73)), up = 0.55 * q * q + 0.35 * q, out = 0.45 * q * K.rnd(s, 74);
            glow.dot(0, x + (d + out) * Math.sin(a), y + h + up, z + (d + out) * Math.cos(a) - 2.6 * q * q * (0.5 + K.rnd(s, 76)), 0.020 + 0.026 * K.rnd(s, 75), i % 4 == 0 ? 0xFFF2C8 : 0xFFBE48, (1 - K.soft(q, 0.8, 1.6)) * K.cut(q * 14), 6, 0);
        }
    }
    private void crumbs(double x, double y, double z, double t) {
        for (int i = 0; i < 120; i++) {
            int n = i % 5; double q = t - BRUSH[n] - SWEEP * K.rnd(i, 40); if (q < 0 || q > 0.8 || K.rnd(i, 47) > 0.4 + 0.15 * n) continue;
            double a = K.rnd(i, 41) * 6.283, d = 0.11 + 0.07 * K.rnd(i, 42) + 0.5 * q * K.rnd(i, 48), h = y + 0.10 - 0.22 * K.rnd(i, 43) + 0.35 * q * K.rnd(i, 49) - 2.6 * q * q;
            g.push(); g.at(x + d * Math.sin(a), h, z + d * Math.cos(a)).turn(300 * q + 90 * i, 200 * q + 40 * i, 0); g.paint(Tiles.id("blue_ice"), 0xFFE4F2FF, 0.004, 0); g.cube(0, 0, 0, (0.005 + 0.011 * K.rnd(i, 46)) * (1 - K.soft(q, 0.55, 0.8))); g.pop();
        }
    }

    // ---- the coins

    private boolean free; // nothing in front of the title and the giant locket
    private void coin(double x, double y, double z, double size, int i, double spin) {
        if (free) { Vector3f d = new Vector3f(shot.look).sub(shot.cam).normalize(), v = new Vector3f((float) x, (float) y, (float) z).sub(shot.cam); if (v.dot(d) < 12 && v.angle(new Vector3f(0, 6.7f, 0.6f).sub(shot.cam)) < 0.22) return; if (v.dot(d) < titleDist + 0.8 && v.dot(new Vector3f(d).cross(0, 1, 0).normalize().cross(d)) < 0) return; }
        g.push(); g.at(x, y, z).turn(360 * K.rnd(i, 101) + spin * K.rnd(i, 115, 0.6, 1.4), 360 * K.rnd(i, 102) + 0.35 * spin, 360 * K.rnd(i, 103)); g.scale(size); Locket.coin(g, 0.020); g.pop();
    }
    /** Coins that rain down around x, z since a moment. None closer than 1.3 to the camera. */
    private void rain(int n, double x, double z, double from, double to, double high, double since) {
        for (int i = 0; i < (low ? n / 2 : n); i++) {
            double fall = K.rnd(i, 116, 3.0, 4.6), u = since * fall / high - K.rnd(i, 106); if (u < 0) continue; int round = (int) u; u -= round;
            int s = i + 5000 * round; double a = K.rnd(s, 104) * 6.283, d = K.mix(from, to, Math.sqrt(K.rnd(s, 105))), px = x + d * Math.sin(a), py = 0.1 + high * (1 - u), pz = z + d * Math.cos(a), far = Math.sqrt((px - shot.cam.x) * (px - shot.cam.x) + (py - shot.cam.y) * (py - shot.cam.y) + (pz - shot.cam.z) * (pz - shot.cam.z)); if (far < 1.3) continue;
            coin(px, py, pz, (0.19 + 0.10 * K.rnd(i, 107)) * K.cut((far - 1.3) / 0.5), i, 420 * since); if (i % 3 == 0) glow.line(0, px, py + 0.15, pz, px, py + 0.75, pz, 0.02, 0xFFC860, 0.35, 2, 0);
            double glint = Math.pow(Math.max(0, Math.sin(since * 7 + i * 2.1)), 12); if (glint > 0.05) glow.dot(0, px + 0.05, py + 0.06, pz + 0.05, 0.055, 0xFFF4D0, glint, 6, 0);
        }
    }
    /** Coins that shoot out of a point. q = their own time */
    private void fountain(int n, double x, double y, double z, double q, double spin) {
        for (int i = 0; i < (low ? n / 2 : n); i++) {
            double a = K.rnd(i, 111) * 6.283, e = 0.12 + 1.2 * K.rnd(i, 112), v = 3.5 + 14 * K.rnd(i, 113), far = v * (1 - Math.exp(-1.5 * q)) / 1.5, px = x + far * Math.sin(a) * Math.cos(e), py = y + far * Math.sin(e) - 1.7 * q * q, pz = z + far * Math.cos(a) * Math.cos(e); if (py < 0.05 || Math.hypot(px, pz) > 16) continue;
            double near = Math.sqrt((px - shot.cam.x) * (px - shot.cam.x) + (py - shot.cam.y) * (py - shot.cam.y) + (pz - shot.cam.z) * (pz - shot.cam.z)); if (near > 1.4) coin(px, py, pz, (0.20 + 0.10 * K.rnd(i, 114)) * K.cut((near - 1.4) / 0.5), i, spin);
        }
    }
    /** A heap of coins on the floor. Only one layer of it, the lowest is 0 */
    private void heap(Geo g, int n, double x, double z, double wide, double high, int seed, int layer) {
        for (int i = 0; i < n; i++) {
            int s = seed * 1000 + i; double a = K.rnd(s, 108) * 6.283, d = wide * Math.pow(K.rnd(s, 109), 0.75), top = high * Math.pow(1 - d / wide, 1.3), y = top * Math.sqrt(K.rnd(s, 110)), when = 0.75 * y / high + 0.25 * K.rnd(s, 112); if ((int) Math.min(heaps.length - 1, when * heaps.length) != layer) continue;
            g.push(); g.at(x + d * Math.sin(a), 0.04 + y, z + d * Math.cos(a)).turn(90 + 34 * (K.rnd(s, 101) - 0.5), 360 * K.rnd(s, 102), 34 * (K.rnd(s, 103) - 0.5)).scale(0.24 + 0.05 * K.rnd(s, 111)); Locket.coin(g, 0.020); g.pop();
        }
    }
    private void glints(double t) { for (int i = 0; i < 40; i++) { double p = t * 0.9 + K.rnd(i, 121) * 9, k = p - Math.floor(p); int s = i + 100 * (int) p, m = i % 2; if (k > 0.35) continue; double a = K.rnd(s, 122) * 6.283, d = 2.1 * Math.pow(K.rnd(s, 123), 0.75), h = 2.0 * Math.pow(1 - d / 2.45, 1.3); glow.dot(0, (m == 0 ? -3.9 : 3.6) + d * Math.sin(a), 0.12 + h, 4.65 + d * Math.cos(a), 0.06, 0xFFF4D0, Math.sin(Math.PI * k / 0.35), 6, 0); } }

    // ---- the picture

    /** how strong the last beat of the heart still is */
    private static double beat(double t) { double k = 0; for (double b : BEATS) k = Math.max(k, K.hit(t, b, 0.12)); return k; }
    /** The time of all that flies: fast at first, then almost still. */
    private static double slow(double t) { double q = t - OPEN; return 0.75 * (1 - Math.exp(-q / 0.42)) + 0.045 * q; }

    @Override protected void frame(double t) {
        blocks.clear(); cube.clear(); actor.begin(); things.add(place); free = false;
        if (t < FACE) walk(t); else if (t < HALL) face(t); else if (t < KNEEL) hall(t); else if (t < CRACK) hand(t); else if (t < OPEN) clear(t); else if (t < WALLS) open(t); else if (t < WAKE) walls(t); else if (t < GATHER) wake(t); else end(t);
        actor.end(encoder, stage, things, Double.NaN);
        if (!blocks.empty()) things.add(stage.moving(encoder, blocks, Nest.atlas(), Nest.sharp(), true));
        if (!cube.empty() && locket.skin() != null) things.add(stage.moving(encoder, cube, locket.skin(), Nest.sharp(), true));
        if (t < LIGHT + 1.0) { shot.fade = 0; shot.fadeAmount = 1 - K.soft(t, LIGHT, LIGHT + 1.0); }
        if (t > END - OUT) shot.alpha = 1 - K.soft(t, END - OUT, END);
    }

    /** you go through the tunnel, cold light falls in from the front */
    private void walk(double t) {
        double k = t / FACE, z = 41.6 - 1.42 * t, x = tunnel(z) - 0.55, e = K.soft(k), zc = z + K.mix(2.5, 1.65, e);
        camera(tunnel(zc) + K.mix(0.75, 1.45, e) + 0.03 * K.wave(t * 0.9, 1), 0.86 + 0.02 * K.wave(t * 0.8, 2), zc, x - 0.15, 1.20, z - 1.8, 68); lens(); air(0.55); shot.fogStart = 4; shot.fogThick = 1 / 24.0;
        double step = t * 1.75; you.set(new Pose()); you.walk(step, 0.9, 0.85); you.x = x; you.z = z; you.turn = way(z) - 6; carry(step); you.headX = 6; you.headY = -10 + 14 * Math.sin(t * 0.9); me(false);
        daylight(1); shot.rim(0.2, 0.5, -1, 0xBFD8FF, 1.0);
        seats(null, 0); puff(t, x - 0.05, 1.55, z - 0.35, 0.25, 0.12, -0.25); draught(t, 1, z - 9, z + 3);
    }
    /** the light runs over the face of a frozen explorer */
    private void face(double t) {
        double k = K.go(t, FACE, HALL), q[] = hall.seats.get(2), z = K.mix(37.3, 33.7, k), x = K.mix(3.30, 3.62, k);
        camera(q[0] + 1.24, 0.58 + 0.06 * k, q[2] - 1.85, q[0] + K.mix(1.25, 0.95, K.soft(k)), 1.0, q[2] + 0.5, K.mix(66, 60, k)); lens(); air(0.50); shot.fogStart = 5; shot.fogThick = 1 / 24.0;
        double step = (t - FACE) * 1.75; you.set(new Pose()); you.walk(step, 0.85, 0.8); you.x = x; you.z = z; you.turn = K.mix(182, 186, k); carry(step); you.headY = 58 * K.soft(k, 0.15, 0.55); you.headX = 14 * K.soft(k, 0.15, 0.55); me(false);
        daylight(1); shot.rim(0.2, 0.5, -1, 0xBFD8FF, 0.8);
        seats(null, 0); puff(t, x, 1.55, z - 0.3, -0.1, 0.1, -0.3); draught(t, 0.9, 30, 38);
    }
    /** the giant hall, the storm blows through it, and you are very small */
    private void hall(double t) {
        double k = K.go(t, HALL, KNEEL), e = K.inOut2(k), x = K.mix(0.95, -0.75, k), z = K.mix(13.2, 7.3, k);
        camera(K.mix(1.5, 1.0, e), K.mix(1.25, 5.6, e), K.mix(16.4, 15.9, e), K.mix(0.2, 0.0, e), K.mix(2.6, 2.9, e), 0, K.mix(72, 78, e)); lens(); air(0.66); beam(1, 1.2); storm(t, 1, 6.5, -2.4, 2.0); cold(1);
        double step = (t - HALL) * 1.85; you.set(new Pose()); you.walk(step, 0.9, 0.85); you.x = x; you.z = z; you.turn = 164; you.headX = -14 * (1 - k); carry(step); me(false);
        vanguard(0, 0);
    }
    /** you kneel: it holds a lump of ice */
    private void hand(double t) {
        double k = K.go(t, KNEEL, CRACK), down = K.inOut2(K.go(t, KNEEL + 0.05, KNEEL + 1.05)), reach = K.inOut2(K.go(t, KNEEL + 0.9, CRACK - 0.1));
        camera(K.mix(2.55, 2.05, k), K.mix(1.25, 1.05, k), K.mix(7.3, 6.7, k), -0.50, K.mix(0.92, 0.74, k), 4.75, 42); lens(); air(0.52); beam(0.8, 0.8); storm(t, 0.9, 5.5, -2.0, -1.5); cold(0.7);
        vanguard(0, 0); Vector3f o = new Vector3f(vanguard.rHand); kneel(-1.02, 5.42, 196); to.set(you); you.set(new Pose()); you.x = -1.02; you.z = 5.42 + 0.35 * (1 - down); you.turn = 196; you.headX = 26; you.rArm = 6; you.lArm = 6; you.mix(to, down); you.rArm = K.mix(you.rArm - 34 * down, to.rArm, reach); me(true);
        lump(o, 0.05, 0, t); shot.light(o.x - 0.05, o.y - 0.05, o.z + 0.30, 2.2, 0xFFB648, 0.35 * reach); glow.dot(1, o.x - 0.05, o.y - 0.09, o.z, 0.26, 0xFFC060, 0.35 * reach, 2, 0);
        shot.rim(0.4, 0.5, -0.8, 0xBFD8FF, 0.8); puff(t, -0.88, K.mix(1.45, 1.10, down), 5.05, 0.25, 0.10, -0.35);
    }
    private void lump(Vector3f o, double crack, double light, double t) { g.push(); g.at(o.x - 0.05, o.y - 0.09, o.z + 0.02).turn(6, 4, 8); Locket.cleared(g, 0.03, crack, light, BRUSH, SWEEP, t); g.pop(); }
    /** your hand moves the ice away, and there is only light in it */
    private void clear(double t) {
        double k = K.go(t, CRACK, OPEN), b = beat(t), n = 0; for (double s : BRUSH) n += K.soft(t, s + 0.10, s + SWEEP + 0.10) / 5; double rest = K.in(K.go(t, BRUSH[4] + 0.12, OPEN));
        vanguard(0, 0); Vector3f o = new Vector3f(vanguard.rHand); double x = o.x - 0.05, y = o.y - 0.09, z = o.z + 0.02, in = K.soft(k);
        camera(o.x + K.mix(1.12, 1.00, in), o.y + K.mix(0.62, 0.54, in), o.z + K.mix(0.92, 0.84, in), o.x - 0.08, o.y - K.mix(0.03, 0.00, in), o.z + 0.05, 46 - 0.8 * b); shake(t, 0.05 * n + 0.10 * b * n + 0.25 * rest, 13); lens(); air(K.mix(0.42, 0.26, n)); beam(0.5 - 0.25 * n, 0.4); storm(t, 0.25, 4, -1.5, -1);
        kneel(-1.10, 5.05, 222); you.lean = 20; you.headX = 6; you.headY = -6;
        int i = 0; while (i < 4 && t >= BRUSH[i + 1] - 0.20) i++; double q = t - BRUSH[i]; double[] high = {0.95, 0.42, 0.10, 0.62, 0.35};
        if (q < 0) touch(high[i], 0, K.soft(-q / 0.30)); else { double over = K.inOut(K.cut(q / SWEEP)), away = K.soft(q, SWEEP, SWEEP + 0.24); touch(high[i], K.mix(over, 0.15, K.soft(q, SWEEP + 0.05, SWEEP + 0.34)), 0.85 * away); }
        me(true);
        double glowing = 0.06 + 0.72 * n + 0.22 * b * n + 0.35 * rest; lump(o, 0.05 + 0.10 * n, glowing, t);
        shot.light(x + 0.1, y + 0.05, z + 0.38, 1.8, 0xFFB648, (0.02 + 0.30 * n) * (0.8 + 0.6 * b) + 0.7 * rest); glow.dot(1, x, y, z + 0.05, 0.24 + 0.18 * n + 0.30 * rest, 0xFFA23A, 0.10 + 0.40 * n + 0.15 * b * n + 0.4 * rest, 2.0, 0); shot.light(o.x + 0.5, o.y + 1.1, o.z + 1.2, 2.6, K.mixColor(0xBFD8FF, 0xFFC880, n), 0.55 + 0.35 * n); if (n > 0) glow.rays(x, y, z, 0.55 + 0.7 * n + 0.8 * rest, 13, 0.4 + 0.14 * t, 0xFFB450, 0.20 * n + 0.08 * b * n + 0.2 * rest, 1.5, 21);
        crumbs(x, y, z, t); shot.focus = shot.cam.distance((float) x, (float) y, (float) z); shot.blur = 0.5; shot.bloom = 0.05;
        shot.fade = 0xFFE2A0; shot.fadeAmount = (calm ? 0.3 : 0.85) * K.soft(t, OPEN - 0.16, OPEN);
    }
    /** the light runs out of your hands through the hall */
    private void open(double t) {
        double q = t - OPEN, s = slow(t), r = 0.4 + 19 * (1 - Math.exp(-q / 0.75)), hot = Math.exp(-q / 0.55);
        camera(3.4 - 0.10 * q, 1.15 + 0.12 * q, 11.2 + 0.55 * K.out(q / 1.2), -0.3, 2.3 + 0.2 * q, 3.0, 66 + 6 * (1 - Math.exp(-q / 0.3))); shake(t, 0.75 * Math.exp(-q / 0.35), 17); lens(); air(0.35); golden(0.5 + 12.5 * K.out(q / 1.7), 1.25);
        vanguard(0, 0); Vector3f o = new Vector3f(vanguard.rHand); kneel(-1.05, 5.6, 200); you.lean = K.mix(14, -4, K.out(q / 0.35)); you.headX = K.mix(16, -8, K.out(q / 0.35)); you.rArm = K.mix(80, 104, K.out(q / 0.35)); you.lArm = K.mix(34, 96, K.out(q / 0.35)); you.lOut = 18; you.rOut = 10; me(true);
        shot.light(o.x, o.y + 0.1, o.z + 0.1, 16, 0xFFC060, 5 + 7 * hot); shot.light(o.x, 3.2, o.z, 22, 0xFFB040, 5 + 8 * hot);
        glow.dot(1, o.x, o.y, o.z, 1.7 + 1.0 * K.out(q / 0.3), 0xFFC868, 0.50 + 0.35 * hot, 6, 0); glow.dot(1, o.x, o.y, o.z, 0.65, 0xFFF4D8, 0.6 + 0.4 * hot, 12, 0); glow.rays(o.x, o.y, o.z, 11 * K.out(q / 0.35), 26, 0.3 + 0.12 * q, 0xFFC468, 0.24 + 0.14 * hot, 2.4, 7);
        shot.shock.set(o.x, 0, o.z); shot.shockRadius = (float) r; shot.shockWide = 0.55f; shot.shockAll = true; float w = (float) (1 - K.soft(r, 11, 18)); shot.shockColor.set(9f * w, 5.2f * w, 1.6f * w); if (w > 0.02) glow.ring(o.x, 0.7, o.z, r, 0xFFD890, 0.35 * w, 3);
        for (int i = 0; i < (low ? 60 : 170); i++) { double a = K.rnd(i, 61) * 6.283, e = (K.rnd(i, 62) - 0.2) * 1.6, d = 0.5 + (4 + 12 * K.rnd(i, 63)) * s, l = (0.25 + 0.6 * K.rnd(i, 64)) * (0.3 + hot), cx = Math.sin(a) * Math.cos(e), cy = Math.sin(e), cz = Math.cos(a) * Math.cos(e); if (o.y + d * cy < 0.1) continue; glow.line(0, o.x + d * cx, o.y + d * cy, o.z + d * cz, o.x + (d + l) * cx, o.y + (d + l) * cy, o.z + (d + l) * cz, 0.018, 0xFFD080, 0.35 + 0.6 * hot, 5, 0); }
        floating(90, 2.5, 13, -1.05, 5.6, 1.4, K.out(q / 1.3), s); snow(t, 420, 0xFFE8BC, 0.8); shot.bloom = 0.07 + 0.04 * hot;
        shot.fade = 0xFFE2A0; shot.fadeAmount = (calm ? 0.25 : 0.80) * K.hit(t, OPEN, 0.10);
    }
    private static double turn(double t, int i) { return K.inOut(K.go(t, WALL[i] - 0.12, WALL[i] + 0.36)); }
    private static double lit(double t) { double far = 12; for (int i = 0; i < WALL.length; i++) far += FAR[i] * K.out(K.go(t, WALL[i], WALL[i] + 0.36)); return far; }
    private static final double[] FAR = {21, 20, 21, 30};
    /** one wall after the other lights up like the reels of a slot machine, ice and snow hang in the air */
    private void walls(double t) {
        double k = K.go(t, WALLS, WAKE), hit = 0; for (double w : WALL) hit = Math.max(hit, K.hit(t, w, 0.12));
        camera(K.mix(2.0, 1.2, k), 0.85, 8.9, -2.7 + 1.5 * turn(t, 1) + 1.7 * turn(t, 2) - 0.8 * turn(t, 3), 3.0 + 0.5 * turn(t, 1) + 1.6 * turn(t, 3), 0, 73 - 1.2 * hit); shake(t, 0.34 * hit, 15); lens(); air(0.45); golden(lit(t), 1.0); shot.goldFirst = -90; shot.goldTurn = 38; beam(0.3, 0.5); shot.light(0, 9, 0, 30, 0xFFC060, 26 * K.hit(t, WALL[3], 0.25));
        double up = K.inOut2(K.go(t, WALLS - 0.5, WALLS + 0.8)); vanguard(0, 0); Vector3f o = new Vector3f(vanguard.rHand); kneel(-0.95, 5.75, 196); to.set(new Pose()); to.headX = -26; to.headY = K.mix(24, -20, K.soft(k, 0.1, 0.65)); to.rArm = 8; to.rOut = 10; to.lArm = 6; to.lOut = 10; to.rLegOut = to.lLegOut = 3; you.mix(to, up); you.turn = K.mix(196, 188, up); me(true);
        shot.light(o.x, o.y + 0.3, o.z + 0.3, 12, 0xFFC060, 4); glow.dot(1, o.x, o.y, o.z + 0.05, 0.75, 0xFFC868, 0.8, 5, 0); glow.dot(1, o.x, o.y, o.z + 0.05, 0.30, 0xFFF4D8, 0.8, 9, 0); glow.rays(o.x, o.y, o.z, 2.6, 15, 0.2 + 0.1 * t, 0xFFC868, 0.20, 1.8, 5); shot.rim(0, 0.4, -1, 0xFFC868, 1.4);
        double s = slow(t); floating(150, 1.6, 15, 1.8, 8.9, 1.3, 1, s); snow(t, 700, 0xFFE8BC, 0.85);
    }
    /** the light reaches the explorers in the tunnel: they lift their heads and become golden dust */
    private void wake(double t) {
        double k = K.go(t, WAKE, GATHER), front = K.mix(31, 58, K.soft(t, WAKE, GOLD - 0.25)), gone = K.go(t, GOLD, GATHER - 0.40), line = K.mix(1.75, -0.15, K.inOut2(gone)), lost = K.soft(gone * 3);
        camera(tunnel(51) + 0.05, 0.78 + 0.06 * k, K.mix(51.0, 50.6, k), tunnel(43) + K.mix(0.1, 0.55, K.soft(k)), K.mix(1.15, 1.25, k), 43, K.mix(62, 59, k)); lens(); air(0.10 + 0.14 * k);
        double lz = Math.min(front, 41) - 0.5; shot.light(tunnel(lz), 2.0, lz, 26, 0xFFB84A, 24 * K.soft(k * 4)); glow.dot(1, tunnel(39), 1.8, 39, 3.2, 0xFFC060, 0.6 * K.soft(k * 3) + 0.3 * lost, 4, 0); glow.rays(tunnel(39), 1.8, 39, 7 + 5 * lost, 18, 0.4 + 0.2 * k, 0xFFC468, 0.16 * K.soft(k * 3) + 0.10 * lost, 1.6, 3); shot.light(tunnel(50) + 0.6, 1.8, 50, 6, 0xFFD9A0, 0.8 * K.soft(k * 2)); shot.fog.lerp(new Vector3f(0.05f, 0.028f, 0.008f), (float) K.soft(k * 3)); shot.fogStart = 6; shot.fogThick = 1 / 30.0;
        double[] up = new double[hall.seats.size()]; for (int i = 0; i < up.length; i++) { double z = hall.seats.get(i)[2]; up[i] = K.inOut2(K.go(front, z - 1.5, z + 3.5)); }
        if (gone > 0) { shot.line = true; shot.lineAt = line; shot.lineColor.set(1.0f, 0.62f, 0.16f); shot.lineLight = 3.2; shot.lineWide = 0.10; actor.side(2); body.bare = line < 1.15; }
        seats(up, 0.03 + 0.06 * lost); actor.side(0); body.bare = false;
        for (int i = 2; i < up.length; i++) if (up[i] > 0) { double[] q = hall.seats.get(i); double x = q[0] + (q[3] > 0 ? 0.25 : -0.25); dust(q[0] + (q[3] > 0 ? 0.35 : -0.35), q[1] + 0.2, q[2], 130, 0.36, 2.4, t, up[i]); if (gone > 0) ashes(x, q[1], q[2], i, t); shot.light(q[0] + (q[3] > 0 ? 0.7 : -0.7), 1.0, q[2] + 0.5, 3, 0xFFC868, 0.7 * up[i] + 0.5 * lost); }
        
    }
    private static final double PX = -0.35, PZ = 4.55; // over the hand of the Vanguard
    /** All the light flies back to the middle and goes out. One second of nothing. Then it pops up: the only time the locket is seen. */
    private void end(double t) {
        double q = t - POP, in = K.go(t, GATHER, DARK - 0.05), off = K.soft(t, DARK - 0.55, DARK), bang = K.out(q / 0.55), last = K.hit(t, LAST, 0.13), hit = K.hit(t, TITLE, 0.16); boolean won = q >= 0;
        camera(K.mix(0.75, K.mix(0.95, 0.35, K.soft(q / 4.8)), bang), K.mix(1.45, 1.75, bang), K.mix(K.mix(9.6, 9.0, K.soft(in)), K.mix(13.0, 13.7, K.cut(q / 4.8)), bang), K.mix(-0.45, 0.1, bang), K.mix(1.55, 4.1, bang), K.mix(3.5, 2.0, bang), K.mix(60, 66, bang)); shake(t, won ? 0.85 * Math.exp(-q / 0.30) + 0.5 * hit : 0.18 * in * (1 - off), 16); lens();
        Vector3f v; vanguard(K.inOut2(K.go(q, 0.7, 2.0)), won ? 0.01 : 0); v = new Vector3f(vanguard.rHand);
        double yes = 5 * Math.sin(q * 5.5) * K.soft(q, 1.3, 1.6) * (1 - K.soft(q, 3.0, 3.6)), arms = K.back(K.go(q, 0.75, 1.20), 1.2), jump = K.out(q / 0.22) * (1 - K.soft(q, 0.35, 0.8));
        you.set(new Pose()); you.x = -1.2 - 0.12 * K.out(q / 0.3); you.z = 5.6 + 0.35 * K.out(q / 0.3); you.turn = 172; you.headX = K.mix(18, -34, K.out(q / 0.4)); you.lean = -9 * jump; you.rArm = K.mix(6 + 60 * jump, 160 + yes, K.cut(arms)); you.rOut = 14; you.lArm = K.mix(6 + 60 * jump, 158 - yes, K.cut(arms)); you.lOut = 16; you.rLegOut = you.lLegOut = 6; you.rLeg = -8 * jump; me(true);
        if (!won) {
            double light = 1 - off; air(K.mix(0.05, 0.32, light)); golden(K.mix(66, 1.0, K.inOut2(in)), 0.75 * (1 - K.soft(t, DARK - 0.12, DARK))); beam(0.045 * K.soft(t, DARK, DARK + 0.5) + 0.12 * light, 0.05);
            double p = light * (0.7 + 0.6 * in); shot.light(v.x, v.y + 0.25, v.z + 0.35, 9, 0xFFC060, 3.2 * p + 0.35 * last); glow.dot(1, v.x, v.y, v.z + 0.05, 0.55 + 0.35 * in * light, 0xFFC868, 0.75 * p + 0.16 * last, 4.5, 0); glow.dot(1, v.x, v.y, v.z + 0.05, 0.26, 0xFFF4D8, 0.8 * p, 8, 0); glow.rays(v.x, v.y, v.z, 3.0 * light, 15, 0.2 + 0.1 * t, 0xFFC868, 0.20 * p, 1.8, 5);
            streams(t, v); snow(t, 260, K.mixColor(0xFFE8BC, 0xBFD8FF, off), 0.35 * light + 0.12); double br = K.go(t, DARK + 0.25, DARK + 1.15); if (br > 0 && br < 1) breath(-1.12, 1.55, 5.15, 0.20 * br, 0.15 * br, -0.35, 0.5 + 0.2 * br, 0.05 * Math.sin(Math.PI * br)); shot.bloom = 0.05;
            return;
        }
        double fly = K.out(q / 0.62), come = K.back(K.go(q, 0, 0.72), 1.1), y = K.mix(v.y, 6.7, fly) + 0.9 * Math.sin(Math.PI * K.cut(q / 0.62)) * (1 - fly) + 0.10 * Math.sin(q * 1.6) * K.soft(q), z = K.mix(v.z, 0.6, fly), x = K.mix(v.x, 0, fly), tq = 28 + 14 * Math.sin((q - 1.2) * 0.7) * K.soft(q - 1.2) - 1080 * Math.pow(1 - K.go(q, 0, 1.35), 2.6), hot = Math.exp(-q / 0.5), on = K.soft(q / 0.4);
        air(0.30); golden(6 + 95 * K.out(q / 0.9), 0.62 + 0.5 * hot); free = q > 0.7;
        locket(x, y, z, K.mix(0.24, 4.4, Math.max(0.0, come)), 12 * fly, tq, 0, 0.030 + 0.05 * hot);
        glow.rays(x, y, z - 3.2 * fly, 19 * K.out(q / 0.5), 34, 0.2 + 0.07 * q, 0xFFC468, (0.26 + 0.12 * hit + 0.25 * hot) * on, 1.7, 11); glow.dot(1, x, y, z - 3.4 * fly, K.mix(1.5, 10, fly), 0xFFB648, 0.26 * on + 0.10 * hit + 0.45 * hot, 1.4 + 3 * hot, 0);
        shot.light(2.5, y + 1.5, z + 6.5, 14, 0xFFD9A0, 9 * fly); shot.light(-5, 3.7, 4.6, 14, 0xFFB648, 7); shot.light(0, 3, 6, 14, 0xFFC060, 5 + 4 * hit + 14 * hot); shot.rim(0, 0.5, -1, 0xFFC868, 1.5);
        double r = 0.4 + 21 * (1 - Math.exp(-q / 0.7)); float w = (float) (1 - K.soft(r, 12, 19)); shot.shock.set(v.x, 0, v.z); shot.shockRadius = (float) r; shot.shockWide = 0.55f; shot.shockAll = true; shot.shockColor.set(8f * w, 4.6f * w, 1.4f * w);
        double fly2 = 0.80 * (1 - Math.exp(-q / 0.45)) + 0.55 * q; if (q < 2.6) fountain(260, v.x, v.y, v.z, fly2, 700 * fly2); for (int i = 0; i < heaps.length; i++) if (heaps[i] != null && q > 0.55 + 2.9 * Math.pow(i / (double) heaps.length, 0.8)) things.add(heaps[i]);
        if (q > 0.6) glints(t); rain(460, 0.2, 5.0, 1.4, 9.5, 12, Math.max(0, q - 0.25)); snow(t, 200, 0xFFE8BC, 0.7); if (t >= TITLE - 0.09) Letters.title(this, "SHATTERED LOCKET", t - TITLE, 0xFFFFFF, 0xFFB648); shot.bloom = 0.06 + 0.04 * hot;
        shot.fade = 0xFFE2A0; shot.fadeAmount = (calm ? 0.25 : 0.80) * K.hit(t, POP, 0.09);
    }
    /** The golden dust of the explorers comes out of the tunnel, over your head, into the hand of the Vanguard */
    private void streams(double t, Vector3f v) {
        for (int i = 0; i < (low ? 220 : 620); i++) {
            double born = GATHER - 0.9 + (DARK - GATHER - 0.1) * K.rnd(i, 81), life = 1.0 + 0.35 * K.rnd(i, 82), k = (t - born) / life; if (k < 0 || k > 1) continue; k = k * k * (1.6 - 0.6 * k);
            double a = K.rnd(i, 83) * 6.283 + 3.0 * k, wide = (1.5 + 2.4 * K.rnd(i, 84)) * (1 - k), sx = tunnel(20) + wide * Math.sin(a), sy = 2.6 + 0.7 * wide * Math.cos(a), px = K.mix(sx, v.x, k), py = K.mix(sy + 1.4 * Math.sin(Math.PI * k), v.y, k * k), pz = K.mix(19, v.z, k); double near = shot.cam.distance((float) px, (float) py, (float) pz), seen = K.soft(near, 2.6, 4.2); if (seen <= 0) continue; // nothing big and bright right in front of the eyes
            glow.dot(0, px, py, pz, 0.022 + 0.030 * K.rnd(i, 85), i % 4 == 0 ? 0xFFF2C8 : 0xFFBE48, seen * K.cut(k * 8) * (1 - K.soft(k, 0.94, 1)), 6, 0); if (i % 3 == 0) glow.line(0, px, py, pz, px + (sx - v.x) * 0.02, py + 0.02, pz + 0.30 * (0.3 + k), 0.012, 0xFFC860, 0.5 * seen * K.cut(k * 6), 4, 0);
        }
    }
}
