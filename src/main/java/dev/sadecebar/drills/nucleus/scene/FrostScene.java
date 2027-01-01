package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;

import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import static dev.sadecebar.drills.nucleus.scene.WhenFrost.*;

/**
 * FROSTBITTEN DYE: the mineshaft tries to make you one of its frozen explorers. The lamps go out behind you, a white wall of frost comes through the tunnel, you run, it has you. The ice closes over your head,
 * the last beat of the heart, nothing. Then your eyes light up inside the ice, it cracks, and you break out. With every step out of the mist one piece of your armor takes the color of the dye.
 */
public final class FrostScene extends ShaftScene {
    private static final int DYE_COLOR = 0x09D8EB, PALE = 0xBDF6FF;
    private static final BlockState LAMP = Nest.block("minecraft:lantern[hanging=true]"), PACKED = Nest.block("minecraft:packed_ice"), BLUE = Nest.block("minecraft:blue_ice");
    /** how high the snow lies in the middle of the way, from z = 5 on */
    private static final double[] SNOW = {0, 0, 0.25, 0.375, 0.375, 0.375, 0.25, 0.125, 0, 0, 0.125, 0.375, 0.625, 0.875, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.125, 0.125, 0.125, 0, 0, 0.125, 0.125, 0, 0, 0};
    private static double floor(double z) { double q = Math.max(0, Math.min(SNOW.length - 1.001, z - 5)); int i = (int) q; return K.mix(SNOW[i], SNOW[i + 1], q - i); }
    private static final double[] LAMPS = {52, 47.5, 43, 38.5, 34, 29.5, 25, 20.5};
    /** where you freeze, and the others who sit there already: x, z, turn */
    private static final double HERE = 10.0;
    private static final double[][] SIT = {{-2.35, 11.0, 158}, {2.15, 11.6, 200}, {-4.2, 12.2, 140}};
    private static final double[] SITS = {0.18, 0.12, 0.0};
    private static final Corpse.Kind[] KINDS = {Corpse.Kind.UMBER, Corpse.Kind.TUNGSTEN, Corpse.Kind.LAPIS};
    private final Corpse body = new Corpse();
    private final Head dye;
    private final Pose you = new Pose(), to = new Pose();
    private final long made = System.nanoTime();
    private final int ice = Tiles.id("packed_ice"), white = Tiles.id("white");

    public FrostScene(Stage stage, Actor actor, net.minecraft.world.item.ItemStack prize) { super(stage, actor); dye = new Head(prize); wear(); }
    /** the second look: everything worn has the color of the dye. Again after the figure was read again */
    public void wear() { actor.dye(DYE_COLOR); }
    @Override public void build() {
        hall = new Hall();
        Geo b = new Geo(80000); hall.put(b); place = stage.still(b, Nest.atlas(), Nest.sharp(), true); b.close();
    }
    @Override public boolean there() { return place != null && place.there() && super.there() && (dye.ready() && body.ready() || System.nanoTime() - made > 2_500_000_000L); }
    @Override public void close() { if (place != null) stage.drop(place); place = null; super.close(); }
    @Override public double from() { return 0; }
    @Override public double until() { return END; }
    @Override protected double fast(double t) { return part(t, BOOM - 0.1, BOOM + 1.6, 0.08); }

    // ---- light

    private void frost(double z, double up, double edge) { shot.frost = true; shot.frostZ = z; shot.frostY = up; shot.frostEdge = edge; }
    private void cyan(double far, double power) { shot.gold(DYE_COLOR, 0.50 * power, far); shot.goldFirst = 180; shot.goldTurn = 6; shot.goldWide = 5; shot.crack(DYE_COLOR, 1); shot.iceGlow = 0.62 * power; shot.fog.lerp(new Vector3f(0.002f, 0.022f, 0.028f), (float) (0.7 * K.soft(far / 40))); }
    /** The lamps on their chains. How bright each one is: they go out one after the other, or when the frost has them */
    private void lamps(double t, double front, double wind) {
        for (int i = 0; i < LAMPS.length; i++) {
            double z = LAMPS[i], x = tunnel(z), on = i < OFF.length ? off(t, OFF[i], i) : i == 4 ? off(t, LAST_LAMP, i) : 1; on *= K.soft(front - z - 0.4);
            double sway = wind * (7 + 4 * Math.sin(i * 2.1)) * Math.sin(t * 2.6 + i * 1.3), tilt = wind * 5 * Math.sin(t * 2.1 + i);
            g.push(); g.at(x, 6, z).turn(tilt, 0, sway); g.paint(white, 0xFF1A2026, 0, 0.6); g.box(-0.035, -2.45, -0.035, 0.035, 0, 0.035); g.pop();
            blocks.push(); blocks.at(x, 6, z).turn(tilt, 0, sway).at(-0.5, -3.4, -0.5); Nest.model(blocks, LAMP, null, null, 0.12 * on, 1); blocks.pop();
            if (on > 0.01) { double bx = x + 3 * Math.sin(Math.toRadians(sway)); shot.light(bx, 2.75, z, 7.5, 0xFFB560, 2.6 * on); glow.dot(1, bx, 2.85, z, 0.75, 0xFFB050, 0.55 * on, 2, 0); }
        }
    }
    private static double off(double t, double when, int i) { double q = t - when; return q < -0.35 ? 1 : q < 0 ? (K.wave(q * 17 + i * 5, i) > -0.1 ? 1 : 0.35) : Math.max(0, 0.6 - q * 6); }

    // ---- ice

    /** A spike of ice out of one place, in steps like everything here. up 0..1 = how far it has grown */
    private void spike(double x, double y, double z, double tx, double tz, double turn, double high, double wide, double up, int rgb, double own) {
        if (up <= 0.01) return; g.push(); g.at(x, y, z).turn(0, turn, 0).turn(tx, 0, tz); double h = high * up; int n = 5;
        for (int i = 0; i < n; i++) { double k = 1 - i / (double) n, w = wide * k * (0.4 + 0.6 * up); g.paint(ice, 0xFF000000 | rgb, own * (0.5 + i * 0.25), 0); g.push(); g.at(0, 0, 0).turn(0, i * 11, 0); g.box(-w, h * i / n - 0.02, -w, w, h * (i + 1) / n, w); g.pop(); }
        g.pop();
    }
    /** Spikes that shoot out of the floor and the walls of the tunnel where the frost arrives */
    private void teeth(double front, double a, double b) {
        for (int i = 0; i < 210; i++) {
            double z = K.mix(18, 56, K.rnd(i, 1)); if (z < a || z > b) continue; double up = K.back(K.cut((z - front - 0.2) / 1.1), 1.4); if (up <= 0) continue; int side = i % 5; double x = tunnel(z), h = 0.35 + 1.0 * K.rnd(i, 2), w = 0.05 + 0.08 * K.rnd(i, 3);
            if (side < 2) spike(x + (side == 0 ? -1 : 1) * K.rnd(i, 4, 0.8, 2.0), 0, z, 50 * (K.rnd(i, 5) - 0.6), 30 * (K.rnd(i, 6) - 0.5), 0, h, w, up, 0xDDF0FF, 0.004);
            else if (side < 4) spike(x + (side == 2 ? -2.1 : 2.1), 0.4 + 3 * K.rnd(i, 4), z, -40 * K.rnd(i, 5), side == 2 ? -70 : 70, 0, h * 0.9, w, up, 0xDDF0FF, 0.004);
            else spike(x + K.rnd(i, 4, -1.6, 1.6), 6, z, 180 + 30 * (K.rnd(i, 5) - 0.5), 0, 0, h * 1.5, w, up, 0xDDF0FF, 0.004);
        }
    }
    /** The white wall itself: rolling frost that fills the tunnel */
    private void wall(double t, double z, double power) {
        int n = low ? 45 : 110;
        for (int i = 0; i < n; i++) { double u = K.rnd(i, 21) + t * (0.35 + 0.4 * K.rnd(i, 22)), k = u - Math.floor(u), deep = 4.5 * K.rnd(i, 23), zz = z + 0.7 + deep + 0.8 * Math.sin(t * 1.7 + i), r = 0.5 + 1.6 * K.rnd(i, 24); if (zz - shot.cam.z < 0.6 && zz - shot.cam.z > -3) continue; glow.dot(4, tunnel(zz) + 2.4 * (K.rnd(i, 25) * 2 - 1), 4.6 * k * k + 0.1, zz, r, i % 3 == 0 ? 0xEAF6FF : 0xB4D4F4, power * 0.17 * Math.sin(Math.PI * k), 1.0, K.rnd(i, 26)); }
        for (int i = 0; i < (low ? 60 : 170); i++) { double u = K.rnd(i, 31) + t * (1.1 + K.rnd(i, 32)), k = u - Math.floor(u), zz = z + 1.2 - 6.5 * k, a = K.rnd(i + 200 * (int) u, 33) * 6.283, d = 0.6 + 1.7 * K.rnd(i, 34); if (Math.abs(zz - shot.cam.z) < 0.5) continue; glow.line(0, tunnel(zz) + d * Math.sin(a), 1.9 + 1.6 * Math.cos(a), zz, tunnel(zz - 0.5) + d * Math.sin(a), 1.9 + 1.6 * Math.cos(a), zz - 0.45, 0.012, 0xEAF6FF, 0.75 * power * (1 - k), 1.3, 0); }
        shot.light(tunnel(z + 1), 2.6, z + 1.0, 9, 0xBFE0FF, 3.4 * power); shot.light(tunnel(z + 4), 3.0, z + 4, 11, 0xBFE0FF, 3.2 * power);
    }
    /** Crystals that sit on the boots and around them; grown 0..1 */
    private void base(double x, double z, double grown, int rgb, double own) {
        for (int i = 0; i < 34; i++) { double a = K.rnd(i, 41) * 6.283, d = 0.28 + 0.75 * K.rnd(i, 42), up = K.back(K.cut(grown * 2.2 - 1.2 * K.rnd(i, 43)), 1.3); spike(x + d * Math.sin(a), LOW - 0.08, z + d * Math.cos(a), 28 + 22 * K.rnd(i, 45), 0, Math.toDegrees(a), (0.22 + 0.55 * K.rnd(i, 44)) * (1.25 - 0.6 * d), 0.05 + 0.05 * K.rnd(i, 46), up, rgb, own); }
    }
    /** Lumps of ice on the body, as far up as it has climbed */
    private void lumps(double x, double z, double high) {
        for (int i = 0; i < 46; i++) { double h = 1.55 * K.rnd(i, 51), k = K.soft((high - LOW - h - 0.05) / 0.12); if (k <= 0) continue; double a = K.rnd(i, 52) * 6.283, d = h < 0.75 ? 0.20 : 0.27; g.push(); g.at(x + d * Math.sin(a), LOW + h, z + d * 0.75 * Math.cos(a)).turn(50 * K.rnd(i, 53), 360 * K.rnd(i, 54), 40 * K.rnd(i, 55)); g.paint(ice, 0xFFD6ECFF, 0.003, 0); g.cube(0, 0, 0, (0.022 + 0.040 * K.rnd(i, 56)) * k); g.pop(); }
    }
    private void chips(double x, double y, double z, double q, int n, double fast, int seed) {
        if (q < 0 || q > 0.9) return; for (int i = 0; i < n; i++) { int s = seed * 100 + i; double a = K.rnd(s, 61) * 6.283, e = 0.2 + 1.1 * K.rnd(s, 62), v = fast * (0.4 + 0.8 * K.rnd(s, 63)), h = y + v * Math.sin(e) * q - 4.2 * q * q; if (h < 0.02) continue; g.push(); g.at(x + v * Math.cos(e) * Math.sin(a) * q, h, z + v * Math.cos(e) * Math.cos(a) * q).turn(400 * q + 90 * i, 300 * q, 0); g.paint(ice, 0xFFE4F4FF, 0.01, 0); g.cube(0, 0, 0, (0.012 + 0.022 * K.rnd(s, 64)) * (1 - K.soft(q, 0.6, 0.9))); g.pop(); }
    }
    private void others(double own) { for (int i = 0; i < SIT.length; i++) { double[] s = SIT[i]; body.headX = i == 1 ? 30 : 20; body.headZ = i == 1 ? 9 : -7; body.put(actor, blocks, s[0], SITS[i], s[1], s[2], KINDS[i], own); double a = Math.toRadians(s[2]); for (int k = 0; k < 7; k++) spike(s[0] - 0.42 * Math.sin(a) + 0.7 * (K.rnd(k + 9 * i, 71) - 0.5), 0, s[1] - 0.42 * Math.cos(a) + 0.5 * (K.rnd(k + 9 * i, 72) - 0.5), 22 * (K.rnd(k + 9 * i, 73) - 0.5), 22 * (K.rnd(k + 9 * i, 74) - 0.5), 40 * k, 0.6 + 0.9 * K.rnd(k + 9 * i, 75), 0.13, 1, 0xCFE6FF, 0.002 + own * 0.5); } body.headX = 24; body.headZ = -7; }

    // ---- the picture

    @Override protected void frame(double t) {
        blocks.clear(); actor.begin(); actor.left(t >= CAUGHT); // the right hand reaches for us and carries the dye later
        things.add(place);
        if (t < LOOK) walk(t); else if (t < RUN) look(t); else if (t < CAUGHT) run(t); else if (t < CLIMB) boots(t); else if (t < OVER) climb(t); else if (t < FACE) statue(t); else if (t < BOOM) face(t); else if (t < MIST) boom(t); else if (t < STAND) steps(t); else end(t);
        actor.end(encoder, stage, things, Double.NaN);
        if (!blocks.empty()) things.add(stage.moving(encoder, blocks, Nest.atlas(), Nest.sharp(), true));
        if (t < LIGHT + 1.0) { shot.fade = 0; shot.fadeAmount = 1 - K.soft(t, LIGHT, LIGHT + 1.0); }
        if (t > END - OUT) shot.alpha = 1 - K.soft(t, END - OUT, END);
    }
    private void sitting() { for (int i = 0; i < hall.seats.size(); i++) { double[] q = hall.seats.get(i); body.put(actor, blocks, q[0], q[1], q[2], q[3], new Corpse.Kind[]{Corpse.Kind.LAPIS, Corpse.Kind.UMBER, Corpse.Kind.TUNGSTEN}[i % 3], 0); } }
    private void carry(double step) { you.rArm = 13 + 6 * Math.sin(step * Math.PI); you.rElbow = 20; you.rOut = 7; }

    /** you walk toward us, the lamps behind you go out one after another */
    private void walk(double t) {
        double k = t / LOOK, z = 38.0 - 1.15 * t, x = tunnel(z) - 0.25, zc = z - K.mix(3.1, 2.45, K.soft(k)), dark = 0; for (double o : OFF) dark += K.soft(t, o, o + 0.3) / OFF.length;
        camera(tunnel(zc) + 0.42, 1.12 + 0.02 * K.wave(t * 0.8, 2), zc, tunnel(z + 1.5) - 0.05, 1.50, z + 1.5, 60); lens(); air(K.mix(0.30, 0.16, dark)); shot.fogStart = 5; shot.fogThick = 1 / 26.0; frost(1000, -9, 0);
        lamps(t, 1000, 0.3 + 0.7 * dark); double step = t * 1.6; you.set(new Pose()); you.walk(step, 0.9, 0.85); you.x = x; you.z = z; you.turn = way(z); carry(step); you.headX = 4; you.headY = 13 * Math.sin(t * 0.9) - 20 * K.soft(t, 4.1, 4.6); actor.put(you, 1);
        shot.light(tunnel(z - 1.8) - 0.5, 2.4, z - 1.9, 5, 0xBFD8FF, 0.75); shot.rim(0.2, 0.5, 1, K.mixColor(0xFFC080, 0xBFD8FF, dark), 1.1);
        sitting(); puff(t, x, 1.52, z - 0.35, 0.10, 0.12, -0.35); draught(t, 0.35 + 0.4 * dark, zc - 1, z + 9);
    }
    /** The last lamp goes out. You stand still and look back over your shoulder: far away in the dark something white comes. You look ahead again and run */
    private static final double SIDE = -1; // over the shoulder on the side of the tunnel
    private void look(double t) {
        double q = t - LOOK, k = K.go(t, LOOK, RUN), z = 32.4, x = tunnel(z) - 0.95, stop = K.soft(q / 0.45), away = K.inOut(K.go(t, RUN - 0.92, RUN - 0.62)), see = K.inOut2(K.go(t, LAST_LAMP + 0.05, LAST_LAMP + 0.60)) * (1 - away), fear = K.soft(t, WALL + 0.62, WALL + 0.88) * (1 - away), go = K.go(t, RUN - 0.70, RUN), run = K.soft(go / 0.6), step = (t - RUN) * 3.5, front = K.mix(55, 37.2, K.in(K.go(t, WALL, RUN)) * 0.55 + 0.45 * K.go(t, WALL, RUN)), near = K.soft(front, 58, 42);
        camera(tunnel(29.4) + K.mix(1.10, 0.95, k), 1.66, K.mix(29.0, 29.6, K.soft(k)), 2.0, 1.60, 40, K.mix(56, 51, K.soft(k))); shake(t, 0.40 * near, 14); lens(); air(K.mix(0.14, 0.22, near)); shot.fogStart = 6; shot.fogThick = 1 / K.mix(20, 30, near); frost(front, -9, 0.8);
        lamps(t, front, 1 + near); z -= 1.4 * go * go; x = K.mix(x, tunnel(z), 0.35 * go * go); you.set(new Pose()); if (run > 0) you.walk(step, 1.75 * run, 1.0); else { you.walk(LOOK * 1.6, 0.9 * (1 - stop), 0.85); carry(LOOK * 1.6); }
        you.x = x; you.z = z; you.y = run * (floor(z) + 0.09 * Math.abs(Math.sin(step * Math.PI))); you.turn = way(z) + SIDE * 14 * see; you.twist = SIDE * 29 * see; you.headY = SIDE * 79 * see + 9 * Math.sin(q * 5) * K.soft(q, 0.1, 0.5) * (1 - K.soft(t, LAST_LAMP - 0.2, LAST_LAMP + 0.1)); you.headX = -4 * see - 8 * run; you.lean = 15 * run - 5 * fear;
        you.rArm *= 1 + 0.7 * run; you.lArm *= 1 + 0.7 * run; you.rArm += 9 * (1 - run) - 14 * fear; you.lArm += 6 * (1 - run) + 12 * fear; you.rElbow = K.mix(18 - 8 * fear, 44, run); you.lElbow = K.mix(14, 62, run); you.rOut = 7 + 8 * fear + 8 * run; you.lOut = 8 + 8 * fear; you.rLeg += 7 * see; you.lLeg -= 7 * see; you.rKnee += 4 * fear; you.lKnee += 8 * fear; you.hip += 0.03 * Math.max(run, fear); actor.put(you, 1);
        shot.light(x + 1.4, 2.5, 29.8, 5, 0xBFD8FF, 0.45); shot.rim(0.1, 0.3, 1, 0xCFE6FF, 0.4 + 2.2 * near);
        sitting(); teeth(front, 36, 57); if (t > WALL - 0.2) wall(t, front, K.soft(t, WALL - 0.2, WALL + 0.9)); draught(t, 0.5, 30, 46);
    }
    /** you run, and everything behind you freezes */
    private void run(double t) {
        double k = K.go(t, RUN, CAUGHT), z = K.mix(31.0, 12.2, 0.88 * k + 0.12 * K.soft(k)), x = tunnel(z), front = z + K.mix(8.2, 2.3, K.soft(k)), zc = z - K.mix(3.0, 2.5, k), look = 0.5 + 0.5 * Math.sin((t - RUN) * 2.4 - 1.2);
        camera(tunnel(zc) + 0.55 * Math.sin(t * 0.8), 0.92 + floor(zc), zc, K.mix(x, tunnel(z + 3), 0.5), 1.45 + 0.7 * floor(z), z + 2, 72); shake(t, 0.30 + 0.28 * k, 13); lens(); air(0.24); shot.fogStart = 7; shot.fogThick = 1 / 30.0; frost(front, -9, 0.9);
        lamps(t, front, 2.2); double step = (t - RUN) * 3.5; you.set(new Pose()); you.walk(step, 1.75, 1.0); you.x = x; you.z = z; you.turn = way(z); you.lean = 15; you.rArm *= 1.7; you.lArm *= 1.7; you.rElbow = you.lElbow = 62; you.hip += 0.03; you.y = floor(z) + 0.09 * Math.abs(Math.sin(step * Math.PI)); you.headX = -8; you.headY = 62 * K.soft(look * 2 - 1.15); actor.put(you, 1);
        shot.light(tunnel(zc) - 0.4, 2.2, zc + 0.3, 5.5, 0xBFD8FF, 0.8); shot.rim(0.1, 0.4, 1, 0xDCEEFF, 2.2);
        sitting(); teeth(front, z, z + 22); wall(t, front, 1); puff(t * 2.2, x, 1.5, z - 0.4, 0.05, 0.1, -0.1); draught(t, 0.9, zc, z + 8);
    }
    private static final double LOW = 0.37; // the snow where you freeze
    /** how far the ice has climbed */
    private static double high(double t) { double h = -0.2 + 0.42 * K.out(K.go(t, GRAB[0], GRAB[0] + 0.30)) + 0.22 * K.out(K.go(t, GRAB[1], GRAB[1] + 0.30)); double[] to = {0.30, 0.30, 0.28, 0.24}; for (int i = 0; i < 4; i++) h += to[i] * K.out(K.go(t, UP[i], UP[i] + 0.45)); return LOW + h + 0.03 * K.go(t, CLIMB, OVER) + 0.75 * K.inOut(K.go(t, OVER + 0.25, OVER + 1.15)); }
    /** You, held by the ice: the legs stand still first, then the rest, one arm reaches for us. free 1..0 = how much you still move */
    private void held(double t) {
        double q = t - CAUGHT, free = 1 - K.soft(t, CLIMB + 0.3, UP[3] + 0.4), pull = Math.sin(t * 7.5) * free, reach = K.inOut2(K.go(t, CLIMB + 0.2, UP[2])), slow = K.go(t, GRAB[0], GRAB[1]);
        you.set(new Pose()); you.x = 0; you.y = LOW; you.z = HERE; you.turn = 180 + 3 * pull; you.rLeg = 24; you.rKnee = 10; you.lLeg = K.mix(-20, -16, slow); you.lKnee = K.mix(34, 14, slow) + 5 * pull * (1 - slow); you.hip = 0.05;
        you.lean = K.mix(16, 7, K.soft(q / 0.8)) + 3 * pull; you.twist = 6 * pull; you.lArm = K.mix(26, 4, reach) + 14 * pull; you.lOut = 18; you.lElbow = K.mix(24, 8, reach); you.rArm = K.mix(20 + 14 * pull, 97, reach) + 2.0 * Math.sin(t * 3.1) * free; you.rOut = K.mix(10, 2, reach); you.rElbow = K.mix(24, 5, reach);
        you.headX = K.mix(42, -4, K.soft(t, GRAB[1] + 0.2, CLIMB + 0.6)) - 5 * reach; you.headY = 5 * pull * (1 - reach);
    }
    private void hallLight(double cold, double power) { air(cold); shot.key(0.9, 14, 7.6, 50, 0xDCEBFF, 190 * power); shot.shadowTo(0, 0.6, HERE + 0.2, 30); shot.keySoft = 2.0; shot.keyOutside = 0.04; shot.keyBias = 0.04; }
    /** the ice has your boots */
    private void boots(double t) {
        double q = t - CAUGHT, k = K.go(t, CAUGHT, CLIMB), h = high(t), hit = Math.max(K.hit(t, GRAB[0], 0.13), K.hit(t, GRAB[1], 0.13));
        camera(K.mix(1.05, 0.80, k), 0.86, K.mix(8.0, 8.15, k), 0.02, 0.66, HERE + 0.1, 42 - 1.5 * hit); shake(t, 0.55 * hit + 0.12, 15); lens(); hallLight(0.22, 0.55); frost(K.mix(11.6, 9.2, K.out(q / 1.6)), h, 0.7);
        held(t); you.z += 0.5 * (1 - K.out(q / 0.35)); actor.put(you, 1); base(0, HERE, K.soft(t, GRAB[0] - 0.05, GRAB[1] + 0.5), 0xDDF0FF, 0.004); lumps(0, HERE, h);
        for (int i = 0; i < 2; i++) chips(i == 0 ? 0.12 : -0.12, 0.5, HERE - 0.2, t - GRAB[i], 26, 2.4, i + 1);
        shot.light(-0.9, 1.2, 8.2, 3.0, 0xCFE6FF, 0.45); shot.rim(0.1, 0.4, 1, 0xDCEEFF, 2.0); others(0); wall(t, 12.8, 0.5 * (1 - 0.6 * k)); storm(t, 0.35, 0.8, -1.5, -5);
    }
    /** it climbs; your hand comes toward us, slower and slower */
    private void climb(double t) {
        double k = K.go(t, CLIMB, OVER), h = high(t), hit = 0, beat = 0; for (double u : UP) hit = Math.max(hit, K.hit(t, u, 0.14)); for (double b : BEATS) beat = Math.max(beat, K.hit(t, b, 0.14));
        camera(K.mix(-0.75, -0.50, k), K.mix(1.48, 1.68, k), K.mix(7.20, 7.65, K.soft(k)), K.mix(0.10, 0.06, k), K.mix(1.35, 1.63, k), HERE, K.mix(50, 44, k) - 0.7 * beat - 1.0 * hit); shake(t, 0.50 * hit + 0.06, 15); lens(); hallLight(K.mix(0.22, 0.17, k), K.mix(0.55, 0.50, k)); frost(9.2, h, 0.8);
        held(t); actor.put(you, 1); base(0, HERE, 1, 0xDDF0FF, 0.004); lumps(0, HERE, h); for (int i = 0; i < 4; i++) chips(0, h, HERE - 0.2, t - UP[i], 30, 2.2, i + 5);
        shot.light(-1.6, 2.0, 7.8, 4.0, 0xCFE6FF, 0.85 - 0.3 * k); shot.rim(0.1, 0.4, 1, 0xDCEEFF, 1.8); others(0); wall(t, 12.6, 0.32 * (1 - k)); storm(t, 0.35 - 0.2 * k, 0.6, -1.4, -3); double b = 1.9 - 1.1 * k; puff(t, 0, 1.55, HERE - 0.35, 0.05, 0.10, -0.25 * b);
        shot.focus = shot.cam.distance(0, 1.4f, (float) HERE - 0.2f); shot.blur = 0.35;
    }
    /** nothing but ice: one more of them */
    private void statue(double t) {
        double q = t - OVER, k = K.go(t, OVER, FACE), e = K.inOut2(K.go(t, OVER + 0.5, FACE - 0.2)), beat = Math.max(0.7 * K.hit(t, BEATS[4], 0.16), 0.5 * K.hit(t, BEATS[5], 0.18)), still = K.soft(t, BEATS[5] - 0.4, BEATS[5] + 0.8);
        camera(K.mix(-0.50, 1.25, e), K.mix(1.68, 1.50, e), K.mix(7.65, 5.3, e), K.mix(0.06, -0.15, e), K.mix(1.63, 1.50, e), HERE, K.mix(44, 52, e) - 0.5 * beat); lens(); hallLight(K.mix(0.17, 0.12, still), K.mix(0.50, 0.40, still)); frost(9.2, high(t), 0.8 * (1 - K.soft(q, 1.1, 1.6)));
        held(OVER); actor.put(you, 1); base(0, HERE, 1, 0xDDF0FF, 0.004); lumps(0, HERE, 9); shot.rim(0.1, 0.4, 1, 0xDCEEFF, 1.5 - 0.5 * still); others(0); beamAt(0, HERE, 0.75 * (1 - 0.3 * still)); storm(t, 0.13 * (1 - still), 0.3, -0.9, -0.6); snow(t, (int) (200 * K.soft(q, 0.5, 2)), 0xDCEBFF, 0.5);
        shot.light(-1.8, 2.1, 7.6, 5, 0xCFE6FF, 0.6 * (1 - 0.6 * still));
    }
    private void beamAt(double x, double z, double glowing) { for (int i = 0; i < 5; i++) { double a = i * 2.4, d = 1.1 * Math.sqrt(i / 5.0); glow.line(7, x + 0.6 + d * Math.sin(a), 22, z - 2.5 + d * Math.cos(a), x + 1.3 * d * Math.sin(a), -1, z + 1.3 * d * Math.cos(a), 1.5 + 0.3 * (i % 3), 0xCFE6FF, 0.045 * glowing, 1.0, i / 5.0); } }
    /** Two eyes on the face, in front of whatever helmet is worn. Returns the point between them */
    private Vector3f eyes(double open, double power) {
        Vector3f[] h = actor.hat(); Vector3f r = new Vector3f(h[1]).sub(h[0]).div(9), b = new Vector3f(h[2]).sub(h[0]).div(9), d = new Vector3f(b).cross(r).normalize(r.length()); if (d.y > 0) d.negate(); // one pixel to the side, back and down
        Vector3f mid = new Vector3f(h[0]).add(h[1]).mul(0.5f).fma(5.0f, d).fma(-0.75f, b);
        if (open > 0) for (int s = -1; s <= 1; s += 2) {
            Vector3f p = new Vector3f(mid).fma(2f * s, r); g.push(); g.m.mul(new org.joml.Matrix4f(r.x, r.y, r.z, 0, d.x, d.y, d.z, 0, b.x, b.y, b.z, 0, p.x, p.y, p.z, 1)); g.normals(); g.paint(white, 0xFF000000 | K.mixColor(DYE_COLOR, 0xE8FFFF, 0.35), 0.35 * power, 0); g.box(-1, -0.5 * open, -0.12, 1, 0.5 * open, 0.12); g.pop();
            glow.dot(1, p.x, p.y, p.z, 0.15 * power, DYE_COLOR, 0.42 * open, 3, 0); glow.line(1, p.x - 5 * r.x, p.y - 5 * r.y, p.z - 5 * r.z, p.x + 5 * r.x, p.y + 5 * r.y, p.z + 5 * r.z, 0.030, DYE_COLOR, 0.45 * open * power, 3, 0);
        }
        return mid;
    }
    /** close to the frozen face. Nothing. Then the eyes */
    private void face(double t) {
        double k = K.go(t, FACE, BOOM), open = K.out(K.go(t, EYES, EYES + 0.25)), hit = 0; for (double c : CRACK) hit = Math.max(hit, K.hit(t, c, 0.12)); double run = 0.16 * K.out(K.go(t, CRACK[0], CRACK[0] + 0.18)) + 0.30 * K.out(K.go(t, CRACK[1], CRACK[1] + 0.25)) + 1.9 * K.out(K.go(t, CRACK[2], BOOM)), rest = K.in(K.go(t, CRACK[2], BOOM));
        held(OVER); actor.put(you, 1); Vector3f e = eyes(0, 0); double far = K.mix(1.28, 1.02, K.soft(k)) + 0.35 * rest;
        camera(e.x - 0.20 * (1 - k) - 0.06, e.y + 0.02, e.z - far, e.x, e.y - 0.05 - 0.10 * rest, e.z, 40 - 1.0 * hit); shake(t, 0.35 * hit + 0.45 * rest, 18); lens(); eyes(open, 0.75 + 0.25 * Math.sin(t * 9) * 0.3 + 0.8 * rest); hallLight(0.12, 0.28 * (1 - 0.6 * open)); frost(9.2, 9, 0);
        shot.crack(DYE_COLOR, 0.7 + 0.8 * hit + 2.0 * rest); shot.crackAt.set(e.x, e.y, e.z); shot.crackFar = run; base(0, HERE, 1, 0xDDF0FF, 0.004); lumps(0, HERE, 9); others(0);
        shot.light(e.x, e.y, e.z - 0.35, 1.6, DYE_COLOR, 0.24 * open + 0.9 * rest); shot.light(e.x - 0.8, e.y + 0.7, e.z - 0.9, 2.2, 0xCFE6FF, 0.35); shot.rim(0.1, 0.4, 1, K.mixColor(0xDCEEFF, DYE_COLOR, open), 1.2); for (int i = 0; i < 3; i++) chips(e.x + 0.1 * (i - 1), e.y - 0.05, e.z - 0.05, t - CRACK[i], 7 + 5 * i, 1.3, i + 11);
        snow(t, 120, 0xDCEBFF, 0.4); shot.focus = far; shot.blur = 0.5; if (rest > 0) glow.rays(e.x, e.y - 0.2, e.z, 1.6 * rest, 19, 0.3 + 0.2 * t, DYE_COLOR, 0.35 * rest, 2, 5);
        shot.fade = 0xD8FCFF; shot.fadeAmount = (calm ? 0.3 : 0.8) * K.soft(t, BOOM - 0.12, BOOM);
    }
    /** The time of all that flies: fast at first, then almost still */
    private static double slow(double t) { double q = t - BOOM; return 0.62 * (1 - Math.exp(-q / 0.35)) + 0.10 * q; }
    /** you break out, the ice flies past us, everything in the mineshaft lights up */
    private void boom(double t) {
        double q = t - BOOM, s = slow(t), hot = Math.exp(-q / 0.5), r = 0.4 + 22 * (1 - Math.exp(-q / 0.9)), open = K.out(q / 0.35);
        camera(-1.5 + 0.12 * q, 1.20 + 0.10 * q, 6.2 - 0.55 * K.out(q / 1.2), 0.1, 1.85 + 0.10 * q, HERE, 62 + 6 * (1 - Math.exp(-q / 0.3))); shake(t, 0.85 * Math.exp(-q / 0.32), 17); lens(); air(0.34); cyan(8 + 90 * K.out(q / 1.6), 0.72); shot.exposure = 1.05; frost(9.2, -9, 0);
        you.set(new Pose()); you.y = LOW; you.z = HERE; you.turn = 180; you.lean = K.mix(7, -13, open); you.headX = K.mix(0, -18, open); you.rArm = K.mix(97, 58, open); you.lArm = K.mix(46, 58, open); you.rOut = K.mix(2, 62, open); you.lOut = K.mix(16, 62, open); you.rElbow = you.lElbow = 18; you.rLeg = 12; you.lLeg = -10; you.lKnee = 8; you.rLegOut = you.lLegOut = 7; you.hip = 0.03; actor.put(you, 1); eyes(1, 1.1);
        glow.dot(1, 0, 1.1, HERE, 1.5 + 1.6 * open, DYE_COLOR, 0.24 + 0.4 * hot, 4, 0); glow.dot(1, 0, 1.2, HERE + 0.3, 0.8, 0xE8FFFF, 0.8 * hot, 9, 0); glow.rays(0, 1.2, HERE + 0.4, 12 * K.out(q / 0.35), 28, 0.3 + 0.10 * q, DYE_COLOR, 0.20 + 0.2 * hot, 2.2, 7); shot.light(0, 1.9, HERE - 0.6, 16, DYE_COLOR, 1.6 + 6 * hot); shot.light(-1.2, 1.9, 6.2, 6, 0xCFF8FF, 1.2); shot.rim(0, 0.5, 1, DYE_COLOR, 2.6);
        shock(0, HERE, r, 1); for (int i = 0; i < (low ? 110 : 240); i++) {
            double a = K.rnd(i, 81) * 6.283, e = 0.05 + 1.25 * K.rnd(i, 82), v = 3 + 15 * K.rnd(i, 83), far = v * s, x = far * Math.sin(a) * Math.cos(e), y = 0.9 + 0.7 * (K.rnd(i, 84) - 0.5) + far * Math.sin(e) * 0.75 - 1.1 * s * s * q, z = HERE + far * Math.cos(a) * Math.cos(e); if (y < 0.03) continue; double near = shot.cam.distance((float) x, (float) y, (float) z); if (near < 0.8) continue;
            double size = (0.03 + 0.20 * K.rnd(i, 85) * K.rnd(i, 86)) * K.cut((near - 0.8) / 0.5); g.push(); g.at(x, y, z).turn(360 * K.rnd(i, 87) + 520 * s * K.rnd(i, 88, -1, 1), 360 * K.rnd(i, 89) + 380 * s, 0); g.paint(ice, 0xFFC4F4FF, 0.012 + 0.03 * hot, 0); g.box(-size, -size * 1.5, -size * 0.5, size, size * 1.5, size * 0.5); g.pop();
        }
        for (int i = 0; i < (low ? 60 : 170); i++) { double a = K.rnd(i, 91) * 6.283, e = (K.rnd(i, 92) - 0.15) * 1.5, d = 0.4 + (4 + 12 * K.rnd(i, 93)) * s, l = (0.2 + 0.6 * K.rnd(i, 94)) * (0.25 + hot), cx = Math.sin(a) * Math.cos(e), cy = Math.sin(e), cz = Math.cos(a) * Math.cos(e); if (1.1 + d * cy < 0.05) continue; glow.line(0, d * cx, 1.1 + d * cy, HERE + d * cz, (d + l) * cx, 1.1 + (d + l) * cy, HERE + (d + l) * cz, 0.016, i % 4 == 0 ? 0xE8FFFF : DYE_COLOR, 0.35 + 0.6 * hot, 5, 0); }
        others(0); base(0, HERE, 1 - 0.5 * open, 0x9CEFFF, 0.02); mist(t, HERE, 0.9 * K.soft(q, 0.3, 1.6)); snow(t, 380, 0xC8F8FF, 0.8); shot.bloom = 0.07 + 0.04 * hot; shot.fade = 0xD8FCFF; shot.fadeAmount = (calm ? 0.25 : 0.75) * K.hit(t, BOOM, 0.10);
    }
    private void shock(double x, double z, double r, double power) { float w = (float) (power * (1 - K.soft(r, 13, 21))); shot.shock.set((float) x, 0, (float) z); shot.shockRadius = r; shot.shockWide = 0.6; shot.shockAll = true; shot.shockColor.set(0.05f * w, 2.9f * w, 3.5f * w); if (w > 0.02) glow.ring(x, 0.5, z, r, 0x8CF4FF, 0.30 * w, 3); }
    /** cold mist around the place where the ice was */
    private void mist(double t, double z, double power) { for (int i = 0; i < (low ? 24 : 60); i++) { double a = K.rnd(i, 101) * 6.283 + 0.06 * t, d = 0.6 + 3.6 * K.rnd(i, 102), y = 0.2 + 1.6 * K.rnd(i, 103) * K.rnd(i, 104), x = d * Math.sin(a), zz = z + 0.8 + 0.7 * d * Math.cos(a); if (zz - shot.cam.z < 1.6) continue; glow.dot(4, x, y, zz, 0.9 + 1.2 * K.rnd(i, 105), i % 3 == 0 ? 0xD0F4FA : 0x3CB8CC, 0.055 * power, 1.1, K.rnd(i, 106)); } }
    private static final double[] LINE = {0.34, 0.76, 1.46, 2.10}, SEE = {0.24, 0.62, 1.16, 1.58};
    private static double z(double t) { double s = (t - STEP[0]) / (STEP[1] - STEP[0]) + 1; return 9.6 - 0.62 * Math.max(0, Math.min(4.4, s)); }
    /** which height the color has reached */
    private static double dyed(double t) { double l = -0.2; for (int i = 0; i < 4; i++) l = K.mix(l, LINE[i], K.out(K.go(t, STEP[i], STEP[i] + 0.34))); return l; }
    /** Figure in both looks, the edge between them is light */
    private void both(double t) { double h = dyed(t) + you.y, run = 0; for (double s : STEP) run = Math.max(run, K.hit(t, s, 0.20)); shot.line = true; shot.lineAt = h; shot.lineColor.set(0.02f, 0.75f, 0.90f); shot.lineLight = 0.25 + 3.2 * run; shot.lineWide = 0.07; if (h < you.y + 2.05) actor.put(you, 1); actor.put(you, 2); }
    /** crystals where your feet came down */
    private void prints(double t) { for (int i = 0; i < 4; i++) { double q = t - STEP[i]; if (q < 0) continue; double zz = z(STEP[i]) - 0.16, x = (i % 2 == 0 ? 1 : -1) * 0.13; for (int j = 0; j < 13; j++) { int s = i * 20 + j; double a = K.rnd(s, 111) * 6.283, d = 0.16 + 0.42 * K.rnd(s, 112); spike(x + d * Math.sin(a), floor(zz) - 0.05, zz + 0.12 + d * Math.cos(a), 24 + 30 * K.rnd(s, 113), 0, Math.toDegrees(a), 0.12 + 0.40 * K.rnd(s, 114) * (1.1 - d), 0.030 + 0.03 * K.rnd(s, 115), K.back(K.go(q, 0.5 * d, 0.5 * d + 0.30), 1.6), 0x86EEFF, 0.022 + 0.05 * Math.exp(-q / 0.4)); } } }
    /** you walk out of the mist, every step gives one piece of the armor its color */
    private void steps(double t) {
        double k = K.go(t, MIST, STAND), z = z(t), hit = 0, see = 0.30; int n = -1; for (int i = 0; i < 4; i++) { hit = Math.max(hit, K.hit(t, STEP[i], 0.15)); see = K.mix(see, SEE[i], K.inOut2(K.go(t, STEP[i] - 0.45, STEP[i] + 0.25))); if (t >= STEP[i]) n = i; }
        double up = K.soft((see - 0.24) / 1.34), f = floor(z); see += f; camera(K.mix(0.85, 0.35, up), see + K.mix(0.10, -0.12, up), z - K.mix(1.9, 2.25, up), 0.02, see, z, 47 - 1.8 * hit); shake(t, 0.42 * hit, 16); lens(); air(0.26); cyan(100, 0.40 + 0.15 * hit); shot.exposure = 1.0; frost(9.2, -9, 0);
        double step = (t - STEP[0]) / (STEP[1] - STEP[0]); you.set(new Pose()); you.walk(step, 1.0, 0.95 * K.soft(t, MIST - 0.6, MIST + 0.3)); you.x = 0; you.y = f; you.z = z; you.turn = 180; you.headX = 5; you.lean = 4; carry(step); both(t); eyes(1, 0.55);
        double h = n < 0 ? 0.2 : (LINE[n] + (n == 0 ? 0 : LINE[n - 1])) / 2; shot.light(0.5, h + f + 0.2, z - 0.9, 3.5, DYE_COLOR, 0.15 + 0.9 * hit); shot.light(-1.2, 2.2, z - 1.7, 5, 0xD8F6FF, 1.1); shot.light(0, 1.9, HERE + 1.4, 9, DYE_COLOR, 1.8); shot.rim(0, 0.5, 1, DYE_COLOR, 2.4);
        if (n >= 0) { double q = t - STEP[n]; shock(0, z(STEP[n]), 0.2 + 9 * (1 - Math.exp(-q / 0.7)), 0.45 * Math.exp(-q / 0.5)); for (int i = 0; i < 46; i++) { int s = n * 100 + i; double a = K.rnd(s, 121) * 6.283, d = 0.28 + 1.3 * (1 - Math.exp(-q / 0.35)) * K.rnd(s, 122), y = K.mix(n == 0 ? 0.03 : LINE[n - 1], LINE[n] - 0.05, K.rnd(s, 123)) + f + 0.35 * q; glow.dot(0, d * Math.sin(a), y, z + d * Math.cos(a), 0.013 + 0.012 * K.rnd(s, 124), i % 3 == 0 ? 0xE8FFFF : DYE_COLOR, Math.exp(-q / 0.35), 6, 0); } }
        prints(t); others(0); mist(t, HERE, 1); glow.dot(1, 0, 1.4, HERE + 1.5, 2.6, DYE_COLOR, 0.16, 2, 0); snow(t, 260, 0xC8F8FF, 0.7);
    }
    /** a crown of ice grows behind you, the dye floats over your hand */
    private void end(double t) {
        double q = t - STAND, z = z(STAND), e = K.inOut2(q / 1.3), hit = K.hit(t, TITLE, 0.16), grow = t - CROWN, come = K.back(K.go(t, DYE, DYE + 0.55), 1.3), lift = K.inOut2(K.go(t, STAND + 0.05, DYE + 0.25));
        camera(K.mix(0.35, 0.50 - 0.05 * q, e), K.mix(1.46 + floor(z), 1.28, e), K.mix(z - 2.25, z - 3.45 - 0.05 * q, e), K.mix(0.02, 0.10, e), K.mix(1.58 + floor(z), 1.85, e), z, K.mix(47, 58, e)); shake(t, 0.42 * hit + 0.45 * K.hit(t, CROWN, 0.5), 16); lens(); air(0.28); cyan(100, 0.55 + 0.3 * K.hit(t, DYE, 0.4)); shot.exposure = 1.05; frost(9.2, -9, 0);
        you.set(new Pose()); you.y = floor(z); you.z = z; you.turn = 180; you.headX = K.mix(5, 10, lift) - 12 * K.soft(t, CROWN, CROWN + 0.8); you.headY = -22 * lift * (1 - K.soft(t, CROWN + 0.2, CROWN + 0.9)); you.rArm = K.mix(13, 60, lift); you.rOut = K.mix(7, 60, lift); you.rElbow = K.mix(20, 22, lift); you.lArm = 12; you.lOut = 9; you.lElbow = 18; you.rLegOut = you.lLegOut = 5; both(t); eyes(1, 0.6);
        Vector3f h = actor.hand(0); double y = h.y + 0.38 + 0.035 * Math.sin(q * 2.1), hot = K.hit(t, DYE, 0.3);
        if (come > 0.01) { if (!dye.draw(actor, h.x, y, h.z, 150 + 55 * q, 10, 0, 0.42 * come)) { g.push(); g.at(h.x, y, h.z).turn(10, 150 + 55 * q, 0); g.paint(white, 0xFF000000 | DYE_COLOR, 0.05, 0); g.cube(0, 0, 0, 0.17 * come); g.pop(); } glow.dot(1, h.x, y, h.z + 0.1, 0.62 + 0.6 * hot, DYE_COLOR, 0.22 + 0.5 * hot, 3, 0); glow.rays(h.x, y, h.z + 0.25, 1.5, 15, 0.2 + 0.15 * q, DYE_COLOR, 0.28, 2, 3); shot.light(h.x, y, h.z - 0.45, 3.5, DYE_COLOR, 0.8 + 3 * hot); }
        for (int i = 0; i < 60; i++) { double p = t * 0.55 + K.rnd(i, 131), k = p - Math.floor(p), a = K.rnd(i, 132) * 6.283 + 3 * k, d = 0.45 * (1 - 0.6 * k); glow.dot(0, h.x + d * Math.sin(a), y - 0.35 + 0.8 * k, h.z + d * Math.cos(a), 0.010 + 0.010 * K.rnd(i, 133), i % 3 == 0 ? 0xE8FFFF : DYE_COLOR, come * Math.sin(Math.PI * k), 6, 0); }
        if (grow > 0) for (int i = 0; i < 46; i++) { double a = (K.rnd(i, 141) * 2 - 1) * 1.45, layer = i % 2, d = 3.0 + 1.5 * layer + 0.8 * K.rnd(i, 142), late = 0.42 * Math.abs(a) + 0.15 * layer, up = K.back(K.go(grow, late, late + 0.55), 1.1), tall = (2.6 + 3.6 * Math.cos(a) * K.rnd(i, 143, 0.55, 1) + 1.4 * layer); spike(1.15 * d * Math.sin(a), -0.1, z + 0.9 + 0.62 * d * Math.cos(a), 9 + 16 * K.rnd(i, 144), 0, Math.toDegrees(a), tall, 0.20 + 0.16 * K.rnd(i, 145), up, K.mixColor(0x9CF2FF, 0xDDFBFF, K.rnd(i, 146)), 0.010 + 0.05 * K.hit(grow, late, 0.4)); }
        prints(t); mist(t, HERE, 0.7); snow(t, 300, 0xC8F8FF, 0.75); glow.dot(1, 0, 2.2, z + 3.2, 4.5, DYE_COLOR, 0.16, 1.4, 0); glow.rays(0, 1.9, z + 3.4, 11 * K.soft(grow, 0, 0.8), 26, 0.2 + 0.05 * q, DYE_COLOR, 0.20 * K.soft(grow, 0, 0.6), 1.8, 9);
        shot.light(-1.6, 2.4, z - 2.4, 6, 0xD8F6FF, 1.5); shot.light(0, 3.2, z + 1.6, 10, DYE_COLOR, 2.4); shot.rim(0, 0.5, 1, DYE_COLOR, 2.4); if (grow > 0) shock(0, z, 0.3 + 18 * (1 - Math.exp(-grow / 0.9)), 0.6);
        if (t >= TITLE - 0.09) Letters.title(this, "FROSTBITTEN DYE", t - TITLE, ice, 0xF4FFFF, DYE_COLOR, 0.34, 0.050, 0.10, DYE_COLOR, 0.80, 0.350);
    }
}
