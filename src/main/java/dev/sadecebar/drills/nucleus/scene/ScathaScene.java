package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static dev.sadecebar.drills.nucleus.scene.WhenScatha.*;

/**
 * SCATHA PET, all of it from your own point of view. The time runs backwards, the worm is whole again and gone. Then something much bigger comes through the wall behind you.
 * You could hit it once more. You let the drill fall and give it a gem instead. It eats, it lets you touch it, its armor heals, gems grow where the crack was, and it takes you through the stone into the giant cave.
 * There it becomes small, and it stays beside you. Every place is built for the scene, 1 wide and 2 high in the tunnel, the same for everybody.
 */
public final class ScathaScene extends Scene {
    private static final int[] FIVE = Worm.FIVE; private static final int AMBER = 0xFF9A2E, COLD = 0x9DB4E8, LAMP = 0xF6ECE2;
    private Stage.Draw narrow, wide, broken, tube, land, ledge, gemsNarrow, gemsBroken, gemsTube, gemsLand;
    private final Geo blocks = new Geo(30000);
    private final Worm worm = new Worm();
    private final Head pet;
    private final Pose you = new Pose(), to = new Pose(), held = new Pose();
    private final List<Stage.Draw> mine = java.util.Collections.synchronizedList(new ArrayList<>());
    private final long made = System.nanoTime();
    private static final BlockState[] STONES = {Nest.block("minecraft:stone"), Nest.block("minecraft:andesite"), Nest.block("minecraft:cobblestone"), Nest.block("minecraft:tuff")};
    public ScathaScene(Stage stage, Actor actor, ItemStack pet) { super(stage, actor); this.pet = new Head(pet); titleDist = 1.25; }
    @Override public double from() { return 0; }
    @Override public double until() { return END; }
    @Override protected double fast(double t) { return Math.max(part(t, WALL - 0.1, SLOW, 0.1), Math.max(part(t, BOOM - 0.05, BOOM + 1.2, 0.1), Math.max(part(t, JUMP, OUT + 0.8, 0.1), part(t, TITLE - 0.05, TITLE + 1.0, 0.1)))); }
    @Override public boolean there() { synchronized (mine) { for (Stage.Draw d : mine) if (!d.there()) return false; } return super.there() && (pet.ready() || System.nanoTime() - made > 2_500_000_000L); }
    @Override public void close() { synchronized (mine) { for (Stage.Draw d : mine) stage.drop(d); mine.clear(); } blocks.close(); super.close(); }

    // ---------------------------------------------------------------- the places
    private static boolean way(int x, int y, int z) { return x == 0 && y >= 0 && y < 2 && z >= -4 && z < 7; }
    private static double rough(int x, int y, int z, int k) { return 0.62 * Cave.noise(x * 0.45, y * 0.45, z * 0.45, k) + 0.38 * Cave.noise(x * 0.95, y * 0.95, z * 0.95, k + 1) - 0.5; }
    private static int stone(int x, int y, int z) { double n = Cave.noise(x * 0.33, y * 0.33, z * 0.33, 61); return K.rnd(x * 71 + y * 13 + z * 1009, 7) < 0.08 ? 3 : n > 0.60 ? 2 : n < 0.34 ? 4 : 1; }
    private static double curveX(double z) { return 2.6 * Math.sin(z * 0.105) + 0.9 * Math.sin(z * 0.23 + 1); }
    private static double curveY(double z) { return 2.0 * Math.sin(z * 0.085 + 0.6) + 0.5 * Math.sin(z * 0.27); }
    private Stage.Draw real(Rock r, double size, double x, double y, double z) { Geo b = new Geo(60000); b.push().at(x, y, z); r.draw(b, size, 0.16); b.pop(); Stage.Draw d = stage.still(b, Nest.atlas(), Nest.sharp(), true); mine.add(d); b.close(); return d; }
    @Override public void build() {
        String[] kinds = {"stone", "andesite", "cobblestone", "tuff"};
        narrow = real(new Rock(-3, -2, -10, 4, 4, 9, kinds).fill((x, y, z) -> way(x, y, z) || x == 0 && y == 0 && z >= -9 && z < -4 ? 0 : stone(x, y, z)), 1, -0.5, 0, 0);
        wide = real(new Rock(-6, -3, -6, 7, 7, 34, kinds).fill((x, y, z) -> way(x, y, z) || z >= 3 && y >= -1 && Math.pow(x / 2.5, 2) + Math.pow((y - 1.2) / 2.5, 2) < 1 + 0.9 * rough(x, y, z, 62) - (z < 5 ? 0.35 : 0) ? 0 : stone(x, y, z)), 1, -0.5, 0, 0);
        broken = real(new Rock(-7, -3, -6, 8, 9, 34, kinds).fill((x, y, z) -> way(x, y, z) || z >= -4 && y >= (z < 1 ? 0 : -1) && Math.pow(x / (z < -1 ? 2.1 : 3.8), 2) + Math.pow((y - 2.2) / (z < -1 ? 2.8 : 3.9), 2) < 1 + 0.9 * rough(x, y, z, 62) ? 0 : stone(x, y, z)), 1, -0.5, 0, 0);
        tube = real(new Rock(-9, -8, -8, 10, 10, 76, kinds).fill((x, y, z) -> { double cx = curveX(z + 0.5), cy = curveY(z + 0.5); return Math.hypot((x - cx) / 1.12, y + 0.5 - cy) < 2.55 + 1.5 * rough(x, y, z, 64) ? 0 : stone(x, y, z); }), 1, -0.5, 0, 0);
        land(); Geo b = new Geo(60000); b.clear();
        double[][] a = {{-0.49, 1.15, 2.4, 0.9, 0, -1, 0.15, FIVE[0], 1}, {0.49, 0.35, 4.6, -0.9, 0.2, -1, 0.17, FIVE[4], 1}, {0.49, 1.55, -2.3, -0.9, 0, -1, 0.13, FIVE[1], 1}, {-0.3, 1.98, 5.6, 0.1, 0, 1, 0.13, FIVE[3], 1}, {-0.49, 0.25, -1.2, 0.9, 0, -1, 0.12, FIVE[3], 1}};
        for (int i = 0; i < a.length; i++) Cave.cluster(b, a[i], 40 + i, 1, 0.045); gemsNarrow = still(b, true); b.clear();
        for (int i = 0; i < 26; i++) { double z = -1.5 + 0.8 * i, an = K.rnd(i, 301) * 6.283, x = 0, y = 1.6; while (Math.hypot(x, y - 1.6) < 6 && !solid(x, y, z)) { x += 0.08 * Math.cos(an); y += 0.08 * Math.sin(an); } if (y < 0.3) continue; Cave.cluster(b, new double[]{x, y, z, -1.4 * Math.cos(an), 0.2, y > 3 ? 1 : -1, K.rnd(i, 302, 0.2, 0.42), FIVE[i % 5], 1}, 60 + i, 1, 0.030); }
        gemsBroken = still(b, true); b.clear();
        for (int i = 0; i < VEINS; i++) { double[] v = vein(i); Cave.cluster(b, new double[]{v[0], v[1], v[2], -1.5 * v[3], 0.1, v[4] > 0.6 ? 1 : -1, v[5], FIVE[(int) v[6]], 1}, 90 + i, 1, 0.035); }
        gemsTube = still(b, true); b.close();
    }
    private static boolean solid(double x, double y, double z) { int bx = (int) Math.floor(x + 0.5), by = (int) Math.floor(y), bz = (int) Math.floor(z); return !(bz >= -4 && by >= (bz < 1 ? 0 : -1) && Math.pow(bx / (bz < -1 ? 2.1 : 3.8), 2) + Math.pow((by - 2.2) / (bz < -1 ? 2.8 : 3.9), 2) < 1 + 0.9 * rough(bx, by, bz, 62)); }
    /** the gems in the walls of the ride: x, y, z, direction x, y, size, color */
    private static final int VEINS = 40;
    private static double[] vein(int i) {
        double z = 3 + 68.0 * i / VEINS, an = (i * 2.4 + 0.7 * K.rnd(i, 311)) % 6.283, x = curveX(z), y = curveY(z), cx = Math.cos(an), cy = Math.sin(an);
        for (int k = 0; k < 60; k++) { int bx = (int) Math.floor(x + 0.5), by = (int) Math.floor(y), bz = (int) Math.floor(z); if (Math.hypot((bx - curveX(bz + 0.5)) / 1.12, by + 0.5 - curveY(bz + 0.5)) >= 2.55 + 1.5 * rough(bx, by, bz, 64)) break; x += 0.08 * cx; y += 0.08 * cy; }
        return new double[]{x, y, z, cx, cy, K.rnd(i, 312, 0.34, 0.66), K.rnd(i, 313) < 0.6 ? (int) (z / 7.5) % 5 : (int) (5 * K.rnd(i, 314)) % 5};
    }
    // ---- the giant cave: five lands around the crystals in the middle, fire below. Own work, no map of a server
    private static final double S = 2.5; private static final double LX = 0, LY = 24, LZ = -46;
    private static double hill(int x, int z) {
        double r = Math.hypot(x, z), n = Cave.noise(x * 0.13, 1, z * 0.13, 71), m = Cave.noise(x * 0.32, 2, z * 0.32, 72); int q = zone(x, z);
        if (r < 5.5) return -5; if (r < 8) return -9.5;
        double h = q == 0 ? -7 + 6 * n + 3 * m : q == 1 ? -8 + 3 * Math.floor(3.2 * n) + m : q == 2 ? -8 + 9 * n * n + 3 * m : -8 + 4 * n + (Math.floorMod(x, 5) < 3 && Math.floorMod(z, 6) < 3 && K.rnd(Math.floorDiv(x, 5) * 31 + Math.floorDiv(z, 6), 73) > 0.45 ? 5 * K.rnd(Math.floorDiv(x, 5) * 17 + Math.floorDiv(z, 6), 74) : 0);
        double split = Math.min(Math.abs(Math.abs(x) - Math.abs(z)), 9); if (split < 1.6 + 1.2 * m) h = Math.min(h, -9.6); // rivers of fire between the lands
        return h;
    }
    /** 0 jungle left, 1 goblins right, 2 mithril far, 3 the old city near */
    private static int zone(int x, int z) { return Math.abs(x) > Math.abs(z) ? x < 0 ? 0 : 1 : z > 0 ? 2 : 3; }
    private static final int[] SOFT = {0x2FD07A, 0xFF9340, 0x45C8E8, 0x9A8CFF};
    private void land() {
        String[] k = {"stone", "moss_block", "azalea_leaves", "orange_terracotta", "brown_terracotta", "prismarine", "cyan_terracotta", "stone_bricks", "polished_andesite", "magma_block", "deepslate", "smooth_basalt", "amethyst_block", "calcite", "tuff"};
        land = real(new Rock(-36, -12, -36, 36, 24, 40, k).fill((x, y, z) -> {
            double r = Math.hypot(x, z * 0.95), n = rough(x, y, z, 75), top = 19.5 - 9 * Math.pow(r / 33, 4) + 5 * n;
            if (r > 30 + 7 * n + 0.10 * y || y > top) return Math.hypot(x * S - LX, (y + 0.5) * S - LY - 1.5) < 4 && z * S > LZ - 22 && z < 0 ? 0 : n > 0.16 ? 12 : n < -0.14 ? 15 : 11;
            double h = hill(x, z); if (y >= h) { if (zone(x, z) == 0 && r > 9 && y < h + 5) { int tx = Math.floorDiv(x, 4), tz = Math.floorDiv(z, 4); if (K.rnd(tx * 97 + tz, 76) > 0.35) { double dx = Math.floorMod(x, 4) - 1.5, dz = Math.floorMod(z, 4) - 1.5, up = y - Math.floor(hill(tx * 4 + 1, tz * 4 + 1)); if (up >= 2 && up <= 4 && Math.hypot(dx, dz) + 0.5 * Math.abs(up - 3) < 1.9) return 3; } } return 0; }
            boolean last = y + 1 >= h; int q = zone(x, z);
            if (r < 6.5) return last ? 13 : 14; if (h <= -9.4) return 10;
            return q == 0 ? last ? 2 : 1 : q == 1 ? Math.floorMod(y, 3) == 0 ? 5 : 4 : q == 2 ? n > 0 ? 6 : 7 : n > 0.1 ? 9 : 8;
        }), S, 0, 0, 0);
        ledge = real(new Rock(-5, -4, -5, 6, 1, 4, "stone", "andesite", "cobblestone", "tuff").fill((x, y, z) -> { boolean in = Math.hypot(x, z + 1.0) < 3.4 + 1.4 * rough(x, 0, z, 77) - 0.9 * Math.max(0, -y - 1); return y < 0 && in ? stone(x, y, z) : 0; }), 1, LX - 0.5, LY, LZ);
        Geo b = new Geo(120000); b.clear();
        // the five giants in the middle
        for (int i = 0; i < 5; i++) { double an = i * Math.PI * 2 / 5 + 0.35; b.push().at(8 * Math.cos(an), -13.5, 8 * Math.sin(an)); b.m.rotateY((float) -an).rotateZ((float) Math.toRadians(-13)); b.normals(); Cave.crystal(b, 2.5, 25 + 5 * K.rnd(i, 320), FIVE[i], 0.050, 0.2); b.pop(); Cave.cluster(b, new double[]{11 * Math.cos(an + 0.5), -13, 11 * Math.sin(an + 0.5), 0.3 * Math.cos(an), 0.3 * Math.sin(an), -1, 3.2, FIVE[(i + 1) % 5], 1}, 200 + i, 1, 0.040); }
        b.push().at(0, -13.5, 0); Cave.crystal(b, 2.9, 36, 0x6E4CD8, 0.050, 0.2); b.pop();
        for (int i = 0; i < 74; i++) { // small ones everywhere on the ground
            double an = K.rnd(i, 321) * 6.283, d = 22 + 48 * Math.sqrt(K.rnd(i, 322)), x = d * Math.cos(an), z = d * Math.sin(an); int bx = (int) Math.floor(x / S), bz = (int) Math.floor(z / S); double h = hill(bx, bz); if (h < -9.4) continue; int q = zone(bx, bz);
            Cave.cluster(b, new double[]{x, Math.ceil(h) * S - 0.2, z, 0.5 * (K.rnd(i, 323) - 0.5), 0.5 * (K.rnd(i, 324) - 0.5), -1, K.rnd(i, 325, 1.0, 2.6), i % 4 == 0 ? FIVE[i % 5] : SOFT[q], 1}, 220 + i, 1, 0.045);
        }
        for (int i = 0; i < 40; i++) { // and under the roof
            double an = K.rnd(i, 331) * 6.283, d = 12 + 50 * Math.sqrt(K.rnd(i, 332)), x = d * Math.cos(an), z = d * Math.sin(an); int bx = (int) Math.floor(x / S), bz = (int) Math.floor(z / S), y = 6; while (y < 22) { double r = Math.hypot(bx, bz * 0.95), n = rough(bx, y, bz, 75); if (r > 30 + 7 * n + 0.10 * y || y > 19.5 - 9 * Math.pow(r / 33, 4) + 5 * n) break; y++; }
            Cave.cluster(b, new double[]{x, y * S + 0.3, z, 0.2 * (K.rnd(i, 333) - 0.5), 0.2 * (K.rnd(i, 334) - 0.5), 1, K.rnd(i, 335, 1.6, 3.6), FIVE[i % 5], 1}, 320 + i, 1, 0.040);
        }
        b.paint(Props.LAVA, 0xFFFFFFFF, 0.12, 0); b.box(-85, -26, -85, 85, -23.4, 85, 2);
        gemsLand = still(b, false); b.close();
    }

    // ---------------------------------------------------------------- you
    /** Your eyes: the place, turn 0 looks to +z and 180 back, down in degrees. */
    private void eyes(double x, double y, double z, double turn, double down, double lens) {
        double a = Math.toRadians(turn), b = Math.toRadians(down); camera(x, y, z, x - 4 * Math.sin(a) * Math.cos(b), y - 4 * Math.sin(b), z + 4 * Math.cos(a) * Math.cos(b), lens);
    }
    private static double turnTo(Vector3f from, Vector3f at) { return -Math.toDegrees(Math.atan2(at.x - from.x, at.z - from.z)); }
    private static double downTo(Vector3f from, Vector3f at) { return -Math.toDegrees(Math.atan2(at.y - from.y, Math.hypot(at.x - from.x, at.z - from.z))); }
    /** The body under the eyes, standing. */
    private void stand(double x, double y, double z, double turn) { double a = Math.toRadians(turn); you.set(new Pose()); you.x = x + 0.10 * Math.sin(a); you.y = y; you.z = z - 0.10 * Math.cos(a); you.turn = turn; you.lArm = 8; you.lOut = 8; you.lElbow = 16; carry(0); }
    /** Sits against the wall at the end of the tunnel. */
    private void sit(double x, double z, double turn) { stand(x, 0, z, turn); you.hip = 0.62; you.rLeg = 84; you.rLegOut = 9; you.rKnee = 26; you.lLeg = 78; you.lLegOut = 12; you.lKnee = 44; you.lean = -6; you.lArm = -22; you.lOut = 26; you.lElbow = 24; }
    private void carry(double swing) { you.rArm = 37 + swing; you.rElbow = 38; you.rOut = 5; you.rTurn = -4; }
    /** the empty hand open in front of you */
    /** the empty hand goes down and comes back with the gem */
    private void offer(double t, double k) { double dip = Math.sin(Math.PI * k); you.rArm = K.mix(52, 50, k) - 24 * dip + 1.6 * K.wave(t * 9, 81) * k; you.rElbow = K.mix(52, 58, k) - 18 * dip + 1.4 * K.wave(t * 11, 82) * k; you.rTurn = K.mix(14, 26, k) + 1.4 * K.wave(t * 10, 83) * k; you.rOut = 2; }
    private void me(int first, boolean items) { actor.first = first; actor.items = items; actor.put(you, 0); }
    /** the thing that has left the hand: still where the hand was (held), moved on by m */
    private void loose(Matrix4f m) { actor.first = 1; actor.items = true; actor.itemsOnly = true; actor.loose = m; actor.put(held, 0); actor.itemsOnly = false; actor.loose = null; }

    // ---------------------------------------------------------------- things that fly
    private void block(int kind, double x, double y, double z, double size, double a, double b, double c) {
        double near = Math.sqrt((x - shot.cam.x) * (x - shot.cam.x) + (y - shot.cam.y) * (y - shot.cam.y) + (z - shot.cam.z) * (z - shot.cam.z)); if (near < size + 0.45) return;
        blocks.push(); blocks.at(x, y, z).turn(a, b, c).scale(size).at(-0.5, -0.5, -0.5); Nest.model(blocks, STONES[Math.floorMod(kind, 4)], null, null, 0, 1); blocks.pop();
    }
    /** Stones that burst out of a wall at x, y, z to the direction dz. q = their own time */
    private void burst(int seed, int n, double x, double y, double z, double wide, double dz, double q, double big, double fall) {
        for (int i = 0; i < (low ? n / 2 : n); i++) {
            int s = seed * 1000 + i; double a = K.rnd(s, 1) * 6.283, r = wide * Math.sqrt(K.rnd(s, 2)), v = K.rnd(s, 3, 0.35, 1), sx = Math.cos(a) * r, sy = Math.sin(a) * r, go = (1 - Math.exp(-1.3 * q)) / 1.3;
            double px = x + sx + sx * 1.7 * v * go, py = y + sy + (1.2 + sy) * 1.4 * v * go - fall * q * q, pz = z + dz * (3 + 9 * v) * go; double sz = big * (0.10 + 0.42 * K.rnd(s, 4) * K.rnd(s, 5)); if (py < sz * 0.5 && fall > 0 && dz != 0 && y < 5) py = sz * 0.5;
            block(i, px, py, pz, sz, 500 * q * K.rnd(s, 6, -1, 1) + 360 * K.rnd(s, 7), 400 * q * K.rnd(s, 8, -1, 1) + 360 * K.rnd(s, 9), 90 * K.rnd(s, 10));
        }
    }
    private void dust(int seed, int n, double x, double y, double z, double wide, double grow, int rgb, double alpha) {
        for (int i = 0; i < (low ? n / 2 : n); i++) { int s = seed * 1000 + i; double a = K.rnd(s, 21) * 6.283, r = wide * Math.sqrt(K.rnd(s, 22)) * grow, px = x + r * Math.cos(a), py = y + r * Math.sin(a) * 0.8, pz = z + wide * grow * (K.rnd(s, 23) - 0.5), near = Math.abs(pz - shot.cam.z); glow.dot(4, px, py, pz, (0.35 + 0.6 * K.rnd(s, 24)) * (0.5 + 0.7 * grow) * wide * 0.6, rgb, alpha * K.cut(near / 0.8), 0.8, K.rnd(s, 25)); }
    }
    /** fine dust that hangs in the air of the tunnel */
    private void motes(double t, int n, double x, double y, double z, double wx, double wy, double wz, int rgb, double alpha) {
        for (int i = 0; i < (low ? n / 2 : n); i++) { double px = x + wx * (K.rnd(i, 31) - 0.5) + 0.06 * Math.sin(t * 0.6 + i), py = y + wy * ((K.rnd(i, 32) + 0.012 * t * (1 + K.rnd(i, 34))) % 1 - 0.5), pz = z + wz * (K.rnd(i, 33) - 0.5) + 0.05 * Math.sin(t * 0.4 + i * 2); double far = Math.sqrt((px - shot.cam.x) * (px - shot.cam.x) + (py - shot.cam.y) * (py - shot.cam.y) + (pz - shot.cam.z) * (pz - shot.cam.z)); if (far > 0.6) glow.dot(0, px, py, pz, 0.003 + 0.005 * K.rnd(i, 35), rgb, alpha * (0.4 + 0.6 * K.rnd(i, 36)), 1.4, 0); }
    }
    private void dark(double k) {
        shot.sky.set(0.040f, 0.043f, 0.056f).mul((float) k); shot.ground.set(0.024f, 0.023f, 0.026f).mul((float) k); shot.fog.set(0.0022f, 0.0026f, 0.0042f); shot.fogStart = 1.5; shot.fogThick = 0.10; shot.fogFall = 0; shot.fogFloor = 0;
        shot.air = 0; shot.vignette = 0.55; shot.contrast = 0.20; shot.bloom = 0.06; shot.grain = 0.018; shot.exposure = 1.15; shot.corners = 0.6;
    }
    /** a soft light that comes from where you are, like you see in the game in a dark tunnel. It is not the drill. */
    private void lamp(double power) { Vector3f d = new Vector3f(shot.look).sub(shot.cam).normalize(); shot.light(shot.cam.x - 0.15 * d.x, shot.cam.y + 0.20, shot.cam.z - 0.15 * d.z, 7.5, LAMP, 1.15 * power); }

    // ---------------------------------------------------------------- the picture
    @Override protected void frame(double t) {
        blocks.clear(); actor.begin(); actor.itemSize = 0.60f; actor.first = 0; actor.items = true; actor.itemsOnly = false; actor.loose = null; actor.left(false);
        worm.jaw = 0.15; java.util.Arrays.fill(worm.gems, 0); worm.heal = 0; worm.headLight = 0; worm.crack = 0; worm.beat = 0; worm.slip = 0; worm.head = true; worm.first = 0; worm.last = Worm.PIECES; java.util.Arrays.fill(worm.lit, 0);
        if (t < SHUT + 0.15) rewind(t); else if (t < WALL) coming(t); else if (t < SLOW) comes(t); else if (t < GEM) choice(t); else if (t < LIGHT) gift(t); else if (t < BOOM) eaten(t); else if (t < RIDE) bond(t); else if (t < OUT) ride(t); else if (t < LEDGE) out(t); else reveal(t);
        actor.end(encoder, stage, things, Double.NaN); actor.first = 0; actor.items = true; actor.itemSize = 1;
        if (!blocks.empty()) things.add(stage.moving(encoder, blocks, Nest.atlas(), Nest.sharp(), true));
        if (t > END - FADE) shot.alpha = 1 - K.soft(t, END - FADE, END);
    }

    // ---- 1: the time runs backwards
    private static final Worm.Path SMALL = new Worm.Path(0.02, 0.52, -1.55, 0.13, 0.50, -2.3, -0.12, 0.42, -3.1, 0, 0.45, -4.0, 0, 0.50, -5.0, 0, 0.50, -7.0, 0, 0.5, -9);
    private static double click(int i) { return CLICK + STEP * Math.max(0, i); }
    private void rewind(double t) {
        double back = K.soft(t, CLICK - 0.05, SLIDE), slide = K.inOut2(K.go(t, SLIDE - 0.10, SHUT)), shut = K.go(t, SHUT - 0.16, SHUT), stop = K.soft(t, 0.03, 0.16), still = stop * (1 - K.soft(t, SHUT - 0.1, SHUT + 0.15));
        double kick = K.hit(t, 0, 0.05), join = K.soft(t, SLIDE, SHUT + 0.15); // at the end all of it is as the next beat begins
        eyes(K.mix(0.02, -0.02, join), 1.60 + 0.012 * Math.sin(t * 2.2) * join, 0.12, 180 + K.mix(1.5 * K.wave(t * 0.7, 90), 1.2 * K.wave(t * 0.8, 91), join), K.mix(25, 13, slide) + 1.5 * K.wave(t * 0.7, 92) * join, K.mix(66, 70, slide)); shake(t, 0.45 * kick, 25); lens(); dark(0.9); lamp(K.mix(0.56, 0.95, join));
        shot.color = K.mix(1.05, 0.18, still); shot.split = 0.55 * still; shot.contrast = 0.20 - 0.08 * still; shot.exposure = 1.15 - 0.15 * still;
        things.add(narrow); things.add(gemsNarrow);
        // the arm goes the way back: from the hit up to where it came from
        stand(0.02 * (1 - join), 0, 0.12, 180); double u = K.inOut(back); carry(2 * Math.sin(t * 2.2) * join + K.mix(20, 0, K.soft(t, SLIDE, SHUT)) + 20 * Math.sin(Math.PI * u) * (1 - K.soft(t, SLIDE, SHUT))); you.rTurn = K.mix(22, -4, u); me(1, true);
        worm.slip = 5.4 * slide; worm.first = Worm.PIECES; worm.head = false;
        double size = 0.52, gap = 0.07; worm.aim(SMALL, size, 0, 0, 0);
        for (int i = -1; i < Worm.PIECES; i++) {
            double c = click(i), p = K.in(K.go(t, c - 0.20, c)); Vector3f m = SMALL.at(worm.slip + (i < 0 ? 0 : Worm.behind(i, gap) * size));
            if (t >= c) { if (i < 0) worm.head = true; else { worm.first = 0; worm.last = Math.max(i + 1, worm.last == Worm.PIECES && i < Worm.PIECES - 1 ? i + 1 : worm.last); } double f = K.hit(t, c, 0.06); glow.dot(1, m.x, m.y, m.z, 0.55, 0xDDE4FF, 0.55 * f, 1.6, 0); continue; }
            double open = K.out(K.go(t + 0.03 * i, -0.12, 0.13)) + 0.02 * t;
            for (int k = 0; k < 12; k++) {
                int s = 40 + (i + 1) * 20 + k; double a = K.rnd(s, 41) * 6.283, e = K.rnd(s, 42, -0.5, 1.1), r = K.rnd(s, 43, 0.25, 0.85) * open * (1 - p), hx = ((k % 3) - 1) * 0.15, hy = ((k / 3) % 2 - 0.5) * 0.22, hz = (k / 6 - 0.5) * 0.22;
                double x = m.x + hx * size + r * Math.cos(a) * Math.cos(e) * 0.75, y = Math.max(0.05, m.y + hy * size + r * Math.sin(e)), z = m.z + hz * size + r * Math.sin(a) * Math.cos(e) * 0.8; x = Math.max(-0.45, Math.min(0.45, x)); y = Math.min(1.9, y);
                g.push().at(x, y, z).turn(360 * K.rnd(s, 44) * (1 - p) * open, 360 * K.rnd(s, 45) * (1 - p) * open, 0); double h = 0.052 * (0.7 + 0.8 * K.rnd(s, 46)); g.paint(Tiles.id("stone"), 0xFF000000 | (k % 3 == 0 ? 0xAAB2FF : k % 3 == 1 ? 0x747AB8 : 0x3C4264), 0, 0.16); g.cube(0, 0, 0, h, h * 0.75, h); g.pop();
            }
        }
        if (t >= click(0)) { int n = 0; for (int i = 0; i < Worm.PIECES; i++) if (t >= click(i)) n = i + 1; worm.first = 0; worm.last = n; } else worm.last = 0;
        worm.jaw = 0.2; worm.draw(g, SMALL, size, gap, 0, 0, 0, 0.03 * slide, -t);
        // sparks of the last hit, they stand in the air too
        for (int i = 0; i < 46; i++) { double a = K.rnd(i, 51) * 6.283, e = K.rnd(i, 52, -0.8, 1.2), r = K.rnd(i, 53, 0.1, 0.75) * K.out(K.go(t, -0.05, 0.12)) * (1 - K.in(K.go(t, CLICK - 0.1, CLICK + 0.12))); if (t > CLICK + 0.12) break; glow.dot(0, 0.02 + r * Math.cos(a) * Math.cos(e) * 0.7, 0.72 + r * Math.sin(e), -1.35 + r * Math.sin(a) * Math.cos(e), 0.012, 0xFFE9C8, 0.9, 3, 0); }
        shot.light(0.1, 1.35, -1.0, 3.2, 0xD6DCFF, 0.5 * (1 - slide)); shot.light(0, 0.95, K.mix(-1.9, -3.6, slide), 2.6, 0xC8D2FF, 0.8);
        plug(shut, t);
    }
    /** the block that closes the hole again */
    private void plug(double k, double t) {
        if (k >= 1) { blocks.push(); blocks.at(-0.5, 0, -5).at(0.5, 0.5, 0.5).scale(0.9995).at(-0.5, -0.5, -0.5); Nest.model(blocks, STONES[0], null, null, 0, 1); blocks.pop(); if (t - SHUT < 0.5) dust(3, 10, 0, 0.45, -3.8, 0.55, K.out((t - SHUT) / 0.5), 0x9098B0, 0.10 * (1 - K.soft(t - SHUT, 0.1, 0.5))); return; }
        if (k <= 0) return;
        for (int i = 0; i < 27; i++) { double p = K.in(K.cut(k * 1.4 - 0.4 * K.rnd(i, 61))), x = (i % 3 - 1) / 3.0, y = (i / 3 % 3) / 3.0 + 1 / 6.0, z = -4.83 + (i / 9) / 3.0, r = (1 - p) * K.rnd(i, 62, 0.3, 0.9), a = K.rnd(i, 63) * 6.283; block(0, x * (1 - 0.0 * p) + r * 0.4 * Math.cos(a), Math.max(0.1, y + r * Math.sin(a) * 0.6), z + r * 1.6, 0.333, 200 * r, 160 * r, 0); }
    }

    // ---- 2: something is coming
    private static double step(double t) { double k = 0; for (int i = 0; i < SQUELCH.length; i++) k = Math.max(k, (0.5 + 0.25 * i) * K.hit(t, SQUELCH[i], 0.16)); return k; }
    private void coming(double t) {
        double turn = 180 + 180 * K.inOut2(K.go(t, TURN, TURNED)), h = step(t), tense = K.soft(t, SHUT, WALL);
        eyes(0.02 * Math.cos(Math.toRadians(turn)), 1.60 + 0.012 * Math.sin(t * 2.2), K.mix(0.12, -0.12, K.soft(t, TURN, TURNED)), turn + 1.2 * K.wave(t * 0.8, 91), K.mix(13, 3, K.soft(t, SHUT, TURN + 0.5)) + 1.5 * K.wave(t * 0.7, 92), 70); shake(t, 0.34 * h, 14); lens(); dark(K.mix(0.9, 0.62, tense));
        double flick = 1 - 0.55 * h - 0.35 * K.soft(t, SQUELCH[2] + 0.05, SQUELCH[2] + 0.12) * (1 - K.soft(t, SQUELCH[2] + 0.22, SQUELCH[2] + 0.42)); lamp(0.95 * flick); shot.light(0, 0.95, -3.6, 2.6, 0xC8D2FF, 0.8 * (1 - K.soft(t, SHUT + 0.15, SHUT + 0.8)));
        things.add(narrow); things.add(gemsNarrow); plug(1, t);
        stand(0, 0, K.mix(0.12, -0.12, K.soft(t, TURN, TURNED)), turn); carry(2 * Math.sin(t * 2.2)); me(1, true);
        // small stones jump on the floor, grains fall from the roof, more every time
        for (int i = 0; i < 54; i++) {
            double x = K.rnd(i, 101, -0.44, 0.44), z = K.rnd(i, 102, -3.6, 6.4), s = K.rnd(i, 103, 0.012, 0.040), y = 0; for (int k = 0; k < 3; k++) { double q = t - SQUELCH[k] - 0.02 * K.rnd(i, 104 + k), v = (0.8 + 0.5 * k) * K.rnd(i, 107 + k, 0.5, 1.2); if (q > 0) y = Math.max(y, Math.max(v * q - 4.9 * q * q, 0.35 * v * (q - v / 4.9) - 4.9 * (q - v / 4.9) * (q - v / 4.9))); }
            block(i, x, s * 0.5 + Math.max(0, y), z, s, 600 * y, 90 * K.rnd(i, 110), 0);
        }
        for (int k = 0; k < 3; k++) for (int i = 0; i < 26 + 22 * k; i++) { int s = 200 + k * 100 + i; double q = t - SQUELCH[k] - 0.12 * K.rnd(s, 111); if (q < 0 || q > 0.75) continue; double y = 1.98 - 4.0 * q * q - 0.3 * q; if (y > 0.02) glow.dot(0, K.rnd(s, 112, -0.45, 0.45), y, K.rnd(s, 113, -3.4, 6.6), 0.007, 0xA8B0C8, 0.55, 0.8, 0); }
        motes(t, 90, 0, 1, 1.5, 1, 2, 10, 0xB8C4E0, 0.25);
    }
    // ---- 3: the worm
    private static final double WX = 0.05, WY = 1.05, WZ = -3.52, SIZE = 2.0; // where your eyes are when you sit, how big it is
    private static Worm.Path line(double x, double y, double z, double... rest) { double[] p = new double[3 + rest.length]; p[0] = x; p[1] = y; p[2] = z; System.arraycopy(rest, 0, p, 3, rest.length); return new Worm.Path(p); }
    private void hollow(double power) { shot.key(0.8, 3.2, 17, 34, COLD, 150 * power); shot.shadowTo(0, 1.4, 0, 40); shot.keySoft = 2.2; shot.keyOutside = 0; shot.keyBias = 0.05; shot.air = 0.045; }
    private void comes(double t) {
        double q = t - WALL, throw_ = K.go(t, THROWN, BACK), fly = 1 - Math.pow(1 - throw_, 1.6), land = K.hit(t, BACK, 0.18), roar = K.soft(t, ROAR, ROAR + 0.15) * (1 - K.soft(t, SLOW - 0.35, SLOW)); boolean open = t >= THROWN + 0.25;
        double z = K.mix(-0.12 - 0.25 * K.soft(q / 0.4), WZ, fly), y = K.mix(1.60, WY, K.in(throw_)) + 0.22 * Math.sin(Math.PI * throw_);
        eyes(WX * fly, y, z, 360 + 2 * K.wave(t * 2, 98), K.mix(3, -4, fly) - 13 * Math.sin(Math.PI * K.go(t, THROWN, BACK + 0.12)) + 9 * land, K.mix(70, 80, K.soft(q / 0.5)) - 6 * K.soft(t, BACK, SLOW)); shake(t, 0.60 * Math.exp(-q / 0.30) + 0.20 * roar + 0.55 * land, 12); shot.roll += 7 * Math.sin(Math.PI * throw_); lens(); dark(0.7); hollow(K.soft(q / 0.25)); shot.fogStart = 5; shot.fogThick = 0.055;
        lamp(K.mix(1, 0.36, K.soft(q / 0.10)) + 0.45 * K.soft(t, BACK + 0.10, SLOW)); // steady: a lamp that flickers is a row of flashes
        things.add(open ? broken : wide); if (open) things.add(gemsBroken); else things.add(gemsNarrow);
        if (throw_ > 0.55) sit(WX, WZ, 360); else { stand(WX * fly, y - 1.60, z, 360); } double up = K.soft(t, WALL + 0.1, THROWN + 0.1) * (1 - K.soft(t, BACK, SLOW)); carry(26 * up); you.lArm = K.mix(you.lArm, 92, up); you.lElbow = K.mix(you.lElbow, 48, up); you.lTurn = 26 * up; me(throw_ > 0.55 ? 2 : 1, true);
        // it comes: the head breaks through, then it is over you
        double in = K.out(K.go(t, WALL + 0.10, WALL + 0.60)), on = K.inOut(K.go(t, THROWN - 0.05, BACK + 0.10)), hz = K.mix(K.mix(11, 3.4, in), -0.55, on);
        worm.jaw = 0.25 + 0.85 * roar; worm.crack = 1; worm.draw(g, line(0.10 * Math.sin(t * 5), 1.45 + 0.12 * Math.sin(t * 7) + 0.25 * on, hz, 0, 1.5, hz + 2, 0.7, 1.7, hz + 5, -0.6, 1.6, hz + 9, 0.3, 1.5, hz + 14, 0, 1.4, hz + 22), SIZE, 0.05, 3 * K.wave(t * 6, 121), 4 * K.wave(t * 6, 122) - 8 * roar, 5 * K.wave(t * 5, 123), 0.02, t);
        { Vector3f f = worm.point(0, 0.05, 0.95); shot.light(f.x, f.y + 0.5, f.z, 4.5, 0xC4D0FF, 1.1 * K.soft(q / 0.4)); }
        burst(5, 110, 0, 1.3, 6.6, 1.5, -1, q, 1.15, 2.2); if (q > 0.55) burst(6, 70, 0, 1.6, 0.5, 1.4, -1, t - THROWN, 0.9, 2.6);
        dust(7, 34, 0, 1.2, K.mix(6.5, 3.5, K.out(q / 0.8)), 2.2, K.out(q / 0.7), 0x8E9AC0, 0.13 * Math.exp(-q / 0.9)); if (open) dust(8, 20, 0, 1.2, -1.0, 1.8, K.out((t - THROWN) / 0.8), 0x8E9AC0, 0.10 * Math.exp(-(t - THROWN) / 0.8));
        if (roar > 0) for (int i = 0; i < 40; i++) { double k = (K.rnd(i, 131) + t * 2.6) % 1, a = K.rnd(i, 132) * 6.283, r = 0.35 + 1.5 * k; glow.line(0, r * 0.4 * Math.cos(a), 1.5 + r * 0.4 * Math.sin(a), hz - 1.2 - 2.4 * k, r * 0.55 * Math.cos(a), 1.5 + r * 0.55 * Math.sin(a), hz - 1.7 - 2.9 * k, 0.008, 0xC8D4F4, 0.25 * roar * Math.sin(Math.PI * k), 1, 0); }
        shot.fade = calm ? 0x20242E : 0xBFC8E0; shot.fadeAmount = (calm ? 0.2 : 0.38) * K.hit(t, WALL, 0.07); double wink = K.soft(t, BACK - 0.03, BACK + 0.02) * (1 - K.soft(t, BACK + 0.06, BACK + 0.26)); if (wink > 0.02) { shot.fade = 0; shot.fadeAmount = 0.92 * wink; }
    }

    // ---- 4: the choice
    private static double beat(double t) { double k = 0; for (double b : BEATS) k = Math.max(k, Math.max(K.hit(t, b, 0.13), 0.6 * K.hit(t, b + 0.21, 0.11))); return k; }
    /** where the head is while it stands over you, and while it comes down to your hand */
    private static Worm.Path over(double t, double up) { double s = Math.sin(t * 1.1) * 0.07; return line(0.12 + s, K.mix(1.72, 3.15, up), K.mix(-0.55, -0.62, up), 0.05, K.mix(1.6, 3.35, up), K.mix(1.4, 0.9, up), 0.5, K.mix(1.7, 2.3, up), 3.2, -0.7, 1.4, 6.0, 0.4, 1.4, 10, 0, 1.4, 18); }
    private void room(double t, double cold, double lampPower) { dark(0.62); hollow(cold); lamp(lampPower); shot.fogStart = 5; shot.fogThick = 0.055; things.add(broken); things.add(gemsBroken); }
    /** stones and dust that hang in the air because the time goes so slowly */
    private void hang(double t, double left) {
        for (int i = 0; i < 46; i++) { double x = K.rnd(i, 141, -1.7, 1.7), y = K.rnd(i, 142, 0.2, 3.4), z = K.rnd(i, 143, -2.9, 3.5), q = t - BACK; if (Math.hypot(x, z + 0.6) < 1.35 && y > 0.4) continue; y -= 0.05 * q * q * left; if (y < 0.06) y = 0.06; block(i, x, y, z, 0.03 + 0.10 * K.rnd(i, 144) * K.rnd(i, 145), 30 * q + 360 * K.rnd(i, 146), 22 * q, 0); }
        motes(t, 160, 0, 1.6, -1, 3.6, 3.6, 7, 0xB8C8F0, 0.4);
    }
    private void choice(double t) {
        double up = K.inOut2(K.go(t, SLOW - 0.15, RISEN)), lift = K.inOut2(K.go(t, LIFT, RISEN + 0.1)), near = K.inOut2(K.go(t, CRACK - 0.25, CRACK + 0.35)), look = K.inOut2(K.go(t, LOOK - 0.25, LOOK + 0.40)), b = beat(t), q = t - DROP;
        worm.jaw = 0.32 + 0.10 * Math.sin(t * 2) - 0.12 * look; worm.crack = 1; worm.beat = b * near; Worm.Path w = over(t, up); double down = K.mix(0, 58, up), tilt = -8 * near; worm.aim(w, SIZE, 0, down, tilt);
        sit(WX, WZ, 360); double shake_ = 0.9 * lift * (1 - K.soft(t, LOOK - 0.45, LOOK - 0.05)); you.rArm = K.mix(46, 96, lift) - 34 * look + shake_ * K.wave(t * 10, 151); you.rElbow = K.mix(40, 30, lift) + 26 * look + shake_ * K.wave(t * 9, 152); you.rTurn = K.mix(-4, 14, look); you.rOut = 2; held.set(you);
        if (q > 0) { double k = K.soft(q / 0.4); held.rArm = 62; held.rElbow = 56; held.rTurn = 14; you.rArm = 62 - 10 * k + 2 * K.wave(t * 9, 153) * (1 - K.soft(t, GEM - 0.25, GEM)); you.rElbow = 56 - 4 * k; }
        me(2, q <= 0); Vector3f hand = actor.hand(0); if (q > 0) fallen(t, hand);
        Vector3f eye = new Vector3f((float) WX, (float) WY, (float) WZ), at = worm.point(0.10, 0.05, 0.47), cr = worm.point(0.02, 0.31, 0.47), d = new Vector3f(hand).add(0.06f * (float) K.soft(q / 0.42), (float) K.mix(0.10, -0.42, K.soft(q / 0.42)), (float) K.mix(0.10, 0.34, K.soft(q / 0.42))); at.lerp(cr, (float) near).lerp(d, (float) look);
        double turn = turnTo(eye, at); eyes(eye.x, eye.y, eye.z, turn, downTo(eye, at), K.mix(K.mix(74, 34, near), 62, look) - 1.2 * b * near); shake(t, (0.10 + 0.16 * b * near) * (1 - 0.7 * look), 7); lens(); room(t, 1 - 0.65 * K.soft(t, LOOK - 0.30, LOOK), 0.85 - 0.50 * K.soft(t, LOOK - 0.30, LOOK + 0.05)); shot.air *= 1 - 0.75 * near;
        shot.rim(0, 0.6, 1, COLD, 0.8); shot.light(cr.x - 0.2, cr.y - 0.1, cr.z - 0.55, 2.2, 0xFF6A50, 0.30 * b * near); shot.light(eye.x - 0.6, eye.y + 0.9, eye.z + 0.5, 5, 0xC8D2F0, 0.9 + 0.5 * near - 0.95 * K.soft(t, LOOK - 0.30, LOOK + 0.05)); shot.vignette = 0.55 + 0.25 * near * (1 - 0.5 * look); shot.color = 1.0 - 0.25 * near * (1 - look);
        worm.draw(g, w, SIZE, 0.05, 0, down, tilt, 0.006, t); hang(t, 1);
        breathOf(t, 0.6);
        shot.focus = shot.cam.distance(at.x, at.y, at.z); shot.blur = 0.45 * near;
    }
    /** The drill falls out of the open hand, hits the floor once and lies there. */
    private void fallen(double t, Vector3f hand) {
        double q = Math.max(0, t - DROP), T = CLANG - DROP; actor.first = 1; actor.items = false; Vector3f h = hand; double floor = -(h.y - 0.10), k = Math.min(1, q / T), y = floor * k * k, r = 78 * k, x = 0.20 * k, z = 0.62 * k;
        if (q > T) { double p = q - T, v = 1.1; y = floor + Math.max(0, v * p - 4.9 * p * p); r = 78 + 12 * K.soft(p / 0.22); x = 0.20 + 0.05 * K.out(p / 0.25); z = 0.62 + 0.13 * K.out(p / 0.25); }
        loose(new Matrix4f().translate((float) (h.x + x), (float) (h.y + y), (float) (h.z + z)).rotateY((float) Math.toRadians(0.45 * r)).rotateZ((float) Math.toRadians(-r)).translate(-h.x, -h.y, -h.z));
    }
    private void breathOf(double t, double k) { Vector3f m = worm.point(0, -0.10, 0.55), f = worm.point(0, -0.12, 0.85); for (int i = 0; i < 12; i++) { double p = (t * 0.55 + K.rnd(i, 161) * 0.35) % 1, a = Math.sin(Math.PI * p) * 0.06 * k; glow.dot(4, K.mix(m.x, f.x, p * 1.6) + 0.25 * (K.rnd(i, 162) - 0.5) * (0.4 + p), K.mix(m.y, f.y, p * 1.6) + 0.15 * (K.rnd(i, 163) - 0.5), K.mix(m.z, f.z, p * 1.6), 0.10 + 0.22 * p, 0xBCC8E8, a, 0.8, K.rnd(i, 164)); } }

    // ---- 5: the gift
    private void gem(double x, double y, double z, double size, double turn, double power, int color) {
        if (size <= 0) return; g.push().at(x, y, z).turn(0, turn, 0); g.at(0, -0.075 * size, 0); Cave.crystal(g, 0.052 * size, 0.17 * size, color, 0.10 * power, 0.3); g.pop(); g.push().at(x, y, z).turn(180, turn, 0); g.at(0, 0.075 * size, 0); Cave.crystal(g, 0.052 * size, 0.055 * size, color, 0.10 * power, 0.3); g.pop();
        glow.dot(1, x, y, z, 0.34 * size, color, 0.42 * power, 1.6, 0); glow.dot(1, x, y, z, 0.12 * size, 0xFFF0D8, 0.5 * power, 2.4, 0); shot.light(x, y + 0.10, z + 0.02, 3.4, color, 0.95 * power);
        for (int i = 0; i < 9; i++) { double p = (shot.time * 0.45 + K.rnd(i, 171)) % 1, a = K.rnd(i, 172) * 6.283 + p; glow.dot(0, x + 0.10 * Math.cos(a), y - 0.05 + 0.26 * p, z + 0.10 * Math.sin(a), 0.005, 0xFFD9A0, 0.8 * power * Math.sin(Math.PI * p), 3, 0); }
    }
    private static final double[] MEAL = {0.06, 1.12, -1.42}; // its head in front of your face, before it opens the mouth
    private static Worm.Path before(double t, double dz) { return line(MEAL[0], MEAL[1] + 0.02 * Math.sin(t * 2.1), MEAL[2] + dz, 0.05, 1.35, MEAL[2] + 1.7 + dz, 0.75, 2.2, 2.0, -0.7, 2.0, 5.0, 0.4, 1.5, 9, 0, 1.4, 17); }
    /** the same line with one point more, for the change to the bow */
    private static Worm.Path longer(double t) { double dz = -0.24; return line(MEAL[0], MEAL[1] + 0.02 * Math.sin(t * 2.1), MEAL[2] + dz, 0.05, 1.35, MEAL[2] + 1.7 + dz, 0.75, 2.2, 2.0, -0.7, 2.0, 5.0, 0.1, 1.8, 7, 0.4, 1.5, 9, 0, 1.4, 17); }
    private void gift(double t) {
        double out = K.inOut(K.go(t, GEM, GEM + 0.60)), come = K.inOut2(K.go(t, NEAR - 0.35, MOUTH)), open = K.inOut(K.go(t, MOUTH - 0.05, BITE - 0.18)), on = K.inOut2(K.go(t, MOUTH + 0.05, BITE)), shut = K.in(K.go(t, BITE - 0.13, BITE + 0.03)), b = beat(t);
        if (t > BITE + 0.05) { eyes(WX, WY, WZ, 360, 6, 66); lens(); dark(0); shot.fade = 0; shot.fadeAmount = 1; return; }
        Worm.Path w = Worm.Path.mix(over(t, 1), before(t, -0.62 * on), come); double down = K.mix(58, 4, come) - 6 * open; worm.crack = 1; worm.jaw = (0.20 + 0.10 * (1 - come) + 0.95 * open) * (1 - 0.85 * shut); worm.aim(w, SIZE, 0, down, -4 * come);
        sit(WX, WZ, 360); offer(GEM, 0); actor.itemsOnly = true; me(2, false); actor.itemsOnly = false; Vector3f was = new Vector3f(actor.hand(0)); offer(t, out); held.set(you); held.rArm = 62; held.rElbow = 56; held.rTurn = 14; me(2, false); Vector3f hand = new Vector3f(actor.hand(0)); lying(t);
        Vector3f eye = new Vector3f((float) WX, (float) (WY + 0.02 * out), (float) WZ), at = new Vector3f(was).add(0.06f, -0.42f, 0.34f).lerp(new Vector3f(hand).add(0.06f, 0.05f, 0), (float) K.soft(out, 0.35, 1)), face = worm.point(0, 0.02, 0.46); at.lerp(face, (float) (0.46 * come)); eyes(eye.x, eye.y, eye.z, turnTo(eye, at) * 1.0, downTo(eye, at), K.mix(62, 70, come)); shake(t, 0.10 + 0.10 * b, 9); lens(); room(t, K.mix(0.35, 0.45, come), K.mix(0.35, 0.25, out));
        double g1 = K.back(K.go(t, GEM + 0.15, GEM + 0.60), 1.4); gem(hand.x, hand.y + 0.13 + 0.012 * Math.sin(t * 3), hand.z, g1, 60 * t, (0.8 + 0.25 * b) * K.soft(t, GEM + 0.1, GEM + 0.6), AMBER);
        worm.draw(g, w, SIZE, 0.05, 0, down, -4 * come, 0.006, t); hang(t, 1); breathOf(t, 0.5 + 0.8 * come);
        shot.light(eye.x - 0.7, eye.y + 0.8, eye.z + 0.4, 4.5, 0xC8D2F0, K.mix(0.45, 0.7, out)); shot.focus = shot.cam.distance(at.x, at.y, at.z); shot.blur = 0.45 * (1 - K.soft(out, 0, 0.6)); shot.vignette = K.mix(0.675, 0.55, out); shot.fade = 0; shot.fadeAmount = K.soft(t, BITE - 0.05, BITE + 0.03); shot.rim(0, 0.6, 1, COLD, 0.5);
    }
    private void lying(double t) { Vector3f real = new Vector3f(actor.hand(0)); actor.first = 1; actor.items = false; Pose keep = new Pose().set(held); actor.visible = true; actor.itemsOnly = true; actor.put(held, 0); actor.itemsOnly = false; Vector3f h = new Vector3f(actor.hand(0)); fallen(t, h); held.set(keep); }

    // ---- 6: it has eaten
    private static double chew(double t) { double k = 0; for (double c : CHEW) k = Math.max(k, Math.sin(Math.PI * K.go(t, c - 0.12, c + 0.10))); double q = t - CHEW[2]; if (q > 0.15 && q < 1.3) k = Math.max(k, 0.45 * Math.max(0, Math.sin(q * 17)) * (1 - K.soft(q, 0.8, 1.3))); return k; }
    private static final double PAT = 122; // the arm when the hand lies on its nose
    private void eaten(double t) {
        double light = K.soft(t, LIGHT, LIGHT + 0.45), tilt = K.inOut2(K.go(t, TILT, TILT + 0.45)), touch = K.inOut2(K.go(t, TOUCH - 0.45, TOUCH)), purr = K.soft(t, PURR, PURR + 0.3) * (0.7 + 0.3 * Math.sin(t * 3)), lean = K.inOut2(K.go(t, PURR, PURR + 0.6));
        Worm.Path w = before(t, 0.10 - 0.34 * lean); double tl = 21 * tilt - 13 * lean + 0.5 * purr * Math.sin(t * 150), dn = 3 + 3 * lean; worm.crack = 1; worm.jaw = 0.10 + 0.20 * chew(t); worm.aim(w, SIZE, 0, dn, tl);
        sit(WX, WZ, 360); offer(t, 1); 
        you.rArm = K.mix(you.rArm, PAT, touch); you.rElbow = K.mix(you.rElbow, 10, touch); you.rTurn = K.mix(you.rTurn, 20, touch); held.set(new Pose().set(you)); Pose real = new Pose().set(you); held.rArm = 62; held.rElbow = 56; held.rTurn = 14; me(2, false); Vector3f hand = new Vector3f(actor.hand(0)); lying(t); you.set(real);
        Vector3f eye = new Vector3f((float) WX, (float) WY + 0.02f, (float) WZ), at = new Vector3f(hand).add(0, 0.12f, 0).lerp(worm.point(0, 0.10, 0.46), (float) K.mix(0.35, 0.90, K.soft(t, LIGHT + 0.3, TILT + 0.3))); eyes(eye.x, eye.y, eye.z, turnTo(eye, at), downTo(eye, at), K.mix(68, 64, lean)); shot.roll += 5 * tilt * (1 - 0.6 * lean); shake(t, 0.08 + 0.05 * purr, 8); lens(); room(t, 0.55, 0.9);
        shot.light(eye.x - 0.3, eye.y + 0.5, eye.z + 0.35, 3.4, 0xFFD2A0, 0.8 * K.soft(t, LIGHT, TOUCH) + 0.5 * lean); shot.rim(0, 0.6, 1, COLD, 0.6);
        worm.draw(g, w, SIZE, 0.05, 0, dn, tl, 0.006, t); hang(t, 0.4);
        Vector3f m = worm.point(0, -0.12, 0.5); for (int i = 0; i < 40; i++) { double q = t - CHEW[i % 3] - 0.05 * K.rnd(i, 181); if (q < 0 || q > 0.7) continue; double a = K.rnd(i, 182) * 6.283, v = K.rnd(i, 183, 0.2, 0.7); glow.dot(0, m.x + 0.4 * (K.rnd(i, 184) - 0.5) + v * q * Math.cos(a), m.y + 0.5 * v * q - 3.5 * q * q, m.z - 0.05 + v * q * Math.sin(a), 0.010, i % 3 == 0 ? 0xFFF0D0 : AMBER, 0.9 * (1 - q / 0.7), 3, 0); } // crumbs of the gem
        if (lean > 0) for (int i = 0; i < 5; i++) { double q = (t - PURR) * 0.8 - 0.22 * i; if (q < 0 || q > 1) continue; Vector3f c = worm.point(K.rnd(i, 185, -0.35, 0.35), 0.35, 0.45); glow.dot(1, c.x, c.y + 0.35 * q, c.z - 0.1, 0.10, 0xFFC890, 0.20 * Math.sin(Math.PI * q), 1.2, 0); }
        shot.fade = 0; shot.fadeAmount = 1 - light;
    }

    // ---- 7: the bond
    private void bond(double t) {
        double q = t - BOOM, hot = Math.exp(-q / 0.22), pull = K.inOut2(K.go(t, BOOM, BOOM + 0.75)), close = K.inOut2(K.go(t, GEMS - 0.50, GEMS + 0.05)), nuz = Math.sin(Math.PI * K.go(t, GEMS + 0.42, JUMP + 0.02)), jump = K.in(K.go(t, JUMP - 0.08, RIDE)), all = K.soft(t, SEG, SEG + SEGSTEP * 9);
        for (int i = 0; i < Worm.PIECES; i++) { double s = t - SEG - SEGSTEP * i; worm.lit[i] = s < 0 ? 0 : 0.55 + 0.45 * Math.exp(-s / 0.3); } worm.headLight = K.soft(q / 0.12) * (0.7 + 0.3 * hot); worm.heal = K.go(t, HEAL, HEAL + 0.45); worm.crack = 1; worm.jaw = 0.12 + 0.25 * hot; for (int i = 0; i < 5; i++) worm.gems[i] = K.back(K.go(t, GEMS + GEMSTEP * i, GEMS + GEMSTEP * i + 0.26), 1.5);
        Worm.Path a = longer(t), b = line(-0.45, 1.15, -0.1, -0.15, 1.60, 1.5, 1.95, 2.70, 3.0, 1.0, 4.35, 4.3, -1.5, 4.0, 5.2, -2.2, 2.2, 6.6, 0.3, 1.5, 10), c = line(0.0, 0.98, -0.40, 0.20, 1.50, 1.2, 1.95, 2.70, 2.5, 1.0, 4.35, 4.0, -1.5, 4.0, 5.0, -2.2, 2.2, 6.4, 0.3, 1.5, 10);
        Worm.Path w = Worm.Path.mix(Worm.Path.mix(a, b, pull), c, close); if (jump > 0) w = Worm.Path.mix(w, line(0, 0.1, -2.6, 0, 0.6, -0.8, 0.6, 1.8, 1.4, 0, 2.2, 3.5, -0.8, 2.2, 6, 0, 1.8, 9, 0, 1.6, 14), jump);
        worm.slip = -0.42 * nuz; double dn = K.mix(4, 14, pull) + 18 * close - 9 * nuz, tl = 8 * (1 - pull) + 10 * Math.sin(q * 2.2) * close; worm.aim(w, SIZE, 0, dn, tl);
        sit(WX, WZ, 360); double arm = 1 - K.soft(t, BOOM + 0.05, BOOM + 0.6); you.rArm = K.mix(40, PAT, arm); you.rElbow = K.mix(34, 10, arm); you.rTurn = 20; Pose real = new Pose().set(you); held.set(you); held.rArm = 62; held.rElbow = 56; held.rTurn = 14; me(2, false); Vector3f hand = new Vector3f(actor.hand(0)); if (q < 0.6) hand = new Vector3f(hand); lying(t);
        Vector3f eye = new Vector3f((float) WX, (float) (WY + 0.02 + 0.8 * jump), (float) WZ), at = worm.point(0, 0.10 + 0.36 * close, 0.46 - 0.16 * close); Vector3f over = new Vector3f(0.35f, 2.55f, 3.0f); at.lerp(over, (float) (0.80 * pull * (1 - close)));
        eyes(eye.x, eye.y, eye.z, turnTo(eye, at), downTo(eye, at) - 20 * jump, K.mix(K.mix(64, 78, pull), 60, close) + 40 * jump); shake(t, 0.85 * hot + 0.06 + 0.1 * jump, 16); lens(); room(t, 0.30, 0.6); shot.fogThick = 0.03; shot.air = 0.0018;
        worm.draw(g, w, SIZE, 0.05, 0, dn, tl, 0.010, t); hang(t, 0);
        // the light: out of the hand, then in every piece, each in its own color
        Vector3f p0 = hand; glow.dot(1, p0.x, p0.y, p0.z + 0.2, 0.25 + 0.5 * K.out(q / 0.25), 0xFFD9A8, 0.6 * hot, 3, 0); glow.rays(p0.x, p0.y, p0.z + 0.4, 2.6 * K.out(q / 0.3), 24, 0.3 * q, 0xFFD2A0, 0.16 * hot, 1.4, 21); shot.light(p0.x, p0.y + 0.1, p0.z, 6, 0xFFC890, 1.8 * hot);
        int n = 0; for (int i = 0; i < Worm.PIECES; i++) { double s = t - SEG - SEGSTEP * i; if (s < 0) continue; Vector3f m = worm.at[i + 1]; int col = FIVE[i % 5]; double f = Math.exp(-s / 0.22); glow.dot(1, m.x, m.y, m.z, 1.3 + 0.9 * f, col, 0.035 + 0.22 * f, 1.0, 0); if (i % 2 == 0 && n++ < 5) shot.light(m.x * 0.7, m.y + 0.2, m.z - 1.1, 5.5, col, 0.8 + 1.8 * f); for (int k = 0; k < 14; k++) { double u = s * K.rnd(i * 20 + k, 191, 0.6, 1.6); if (u > 1) continue; double an = K.rnd(i * 20 + k, 192) * 6.283, r = 1.05 + 0.9 * u; glow.dot(0, m.x + r * Math.cos(an), m.y + r * Math.sin(an), m.z + (K.rnd(i * 20 + k, 193) - 0.5), 0.020, col, 0.9 * (1 - u), 4, 0); } }
        Vector3f hd = worm.point(0, 0.1, 0.5); shot.light(hd.x, hd.y + 0.3, hd.z - 0.7, 5, 0xFFE6CC, 1.0 + 0.5 * close); for (int i = 0; i < 5; i++) { double s = t - GEMS - GEMSTEP * i; if (s < 0) continue; Vector3f o = worm.gem(i); double f = Math.exp(-s / 0.16); glow.dot(1, o.x, o.y, o.z, 0.40 + 0.25 * f, Worm.color(i), 0.07 + 0.34 * f, 1.5, 0); for (int k = 0; k < 12; k++) { int n2 = 700 + i * 20 + k; double an = K.rnd(n2, 1) * 6.283, v = K.rnd(n2, 2, 0.5, 1.6); if (s < 0.7) glow.dot(0, o.x + v * s * Math.cos(an), o.y + 0.2 + 1.2 * v * s - 2.4 * s * s, o.z - 0.1 + v * s * Math.sin(an), 0.014, Worm.color(i), 1 - s / 0.7, 4, 0); } }
        double hl = K.hit(t, HEAL + 0.40, 0.18); if (t > HEAL) { Vector3f cr = worm.point(0.02, 0.32, 0.5); glow.dot(1, cr.x, cr.y, cr.z, 0.5, 0xE8D8FF, 0.4 * hl + 0.05, 1.5, 0); }
        shot.rim(0, 0.6, 1, 0xD8C8FF, 0.8); shot.bloom = 0.075; shot.fade = calm ? 0xFFB860 : 0xFFE6C4; shot.fadeAmount = (calm ? 0.25 : 0.70) * K.hit(t, BOOM, 0.07); if (jump > 0.5) { shot.fade = 0xFFE9D0; shot.fadeAmount = (calm ? 0.16 : 0.26) * K.soft(t, RIDE - 0.10, RIDE); }
    }

    // ---- 8: the ride
    private static double far(double t) { double q = t - RIDE; return 5 + 22.5 * q + 1.2 * q * q; }
    private static final double[] SKINS = {13.5, 22.5, 31.0, 39.5, 48.0, 57.0}, CHESTS = {17.5, 29.5, 42.0, 54.0};
    private static double when(double z) { double lo = RIDE - 0.5, hi = OUT + 0.5; for (int i = 0; i < 30; i++) { double m = (lo + hi) / 2; if (far(m) < z) lo = m; else hi = m; } return lo; }
    private void ride(double t) {
        double z = far(t), q = t - RIDE, left = OUT - t, x = curveX(z), y = curveY(z), ax = curveX(z + 5), ay = curveY(z + 5), bank = (curveX(z + 6) - 2 * curveX(z) + curveX(z - 6)) * -6, bump = 0.03 * Math.sin(t * 11);
        double crash = 0; for (double s : SKINS) crash = Math.max(crash, K.hit(t, when(s - 3.6), 0.12));
        camera(x, y + 0.72 + bump, z, ax, ay + 0.15 + 0.25 * bump, z + 5, 86 + 4 * crash); shake(t, 0.26 + 0.40 * crash, 14); shot.roll += bank; lens(); dark(1.1); shot.fogStart = 9; shot.fogThick = 0.035; shot.fog.set(0.012f, 0.009f, 0.020f); shot.move.set(0, 0, (float) (0.13 * (calm ? 0.5 : 1)));
        things.add(tube); things.add(gemsTube); lamp(0.20); shot.vignette = 0.52; shot.exposure = 0.90;
        // its head is before you, your hands hold the plates of its back
        java.util.Arrays.fill(worm.lit, 0.7); worm.headLight = 0.7; worm.heal = 1; worm.crack = 1; java.util.Arrays.fill(worm.gems, 1); worm.jaw = 0.35 + 0.35 * crash;
        double[] p = new double[18]; double[] off = {3.35, 1.7, 0.1, -1.6, -3.4, -8}; for (int i = 0; i < 6; i++) { p[i * 3] = curveX(z + off[i]); p[i * 3 + 1] = curveY(z + off[i]) + (i == 0 ? -0.35 : i == 1 ? -0.62 : -0.95) + 0.10 * Math.sin(t * 9 - i); p[i * 3 + 2] = z + off[i]; }
        worm.draw(g, new Worm.Path(p), 1.55, 0.02, 0, -4, 5 * Math.sin(t * 6), 0.02, t);
        stand(x, y + 0.72 - 1.60, z, Math.toDegrees(-Math.atan2(ax - x, 5))); you.rArm = 58; you.rElbow = 6; you.rTurn = 10; you.lArm = 58; you.lElbow = 6; you.lTurn = 10; you.rOut = you.lOut = 4; you.lean = 10; me(1, false);
        // walls of stone, one after the other, and it goes right through them
        for (int i = 0; i < SKINS.length; i++) {
            double w = SKINS[i], s = t - when(w - 3.6); if (z > w + 5) continue; if (s < 0) { if (w - z < 17) wall(w); } else { burst(30 + i, 46, curveX(w), curveY(w), w, 2.4, 1, s * 1.15, 1.25, 1.2); if (s < 0.5) dust(40 + i, 9, curveX(w), curveY(w), w + 14 * s, 2.0, K.out(s / 0.4), 0x6A6684, 0.06 * (1 - s / 0.5)); }
        }
        // the light travels with you and goes slowly from color to color, all equally bright: no gem may light up the whole tunnel, that would flash
        for (int i = 0; i < 4; i++) { double a = (z + 9 * i) / 19 + 0.4 * i; int n = (int) Math.floor(a), c = K.mixColor(FIVE[Math.floorMod(n, 5)], FIVE[Math.floorMod(n + 1, 5)], K.soft(a - n)); double d = 3.2 + 4.8 * i, sx = i % 2 == 0 ? -0.7 : 0.7; shot.light(curveX(z + d) + sx, curveY(z + d) + 0.9, z + d, 8.5, c, (i == 0 ? 0.50 : 1.15) * even(c)); }
        // the gems burst when you pass
        int lights = 0; for (int i = 0; i < VEINS; i++) {
            double[] v = vein(i); double s = t - when(v[2] - 4.5); if (v[2] < z - 1.5 || v[2] > z + 24) continue; int c = FIVE[(int) v[6]]; double d = v[2] - z; if (s < 0) { glow.dot(1, v[0], v[1], v[2], 0.6, c, 0.16, 1.2, 0); if (lights < 3) { lights++; shot.light(v[0] - 0.4 * v[3], v[1] - 0.4 * v[4], v[2], 1.4, c, 0.11 * even(c)); } continue; }
            double f = Math.exp(-s / 0.18) * K.soft(d, 0.8, 4.5); glow.dot(1, v[0] - 0.3 * v[3], v[1] - 0.3 * v[4], v[2], 0.4 + 0.8 * K.out(s / 0.2), c, 0.50 * f * even(c), 3, 0); if (lights < 6) { lights++; shot.light(v[0] - 0.4 * v[3], v[1] - 0.4 * v[4], v[2], 1.4, c, (0.09 * K.soft(d, 0.8, 4.5) + 0.09 * f) * even(c)); }
            for (int k = 0; k < (low ? 8 : 18); k++) { int e = i * 40 + k; double sp = K.rnd(e, 201, 2, 7), an = K.rnd(e, 202) * 6.283, px = v[0] - v[3] * sp * s + 1.6 * s * Math.cos(an), py = v[1] - v[4] * sp * s + 1.6 * s * Math.sin(an), pz = v[2] + s * K.rnd(e, 203, 3, 13); if (k % 3 == 0) { if (pz - z > 0.9) { g.push().at(px, py, pz).turn(400 * s + 90 * k, 300 * s, 0); Cave.crystal(g, 0.05, 0.20, c, 0.10, 0.2); g.pop(); } } else glow.line(0, px, py, pz, px + 0.05 * v[3], py, pz - 0.35, 0.016, k % 5 == 0 ? 0xFFFFFF : c, 0.7 * (1 - K.soft(s, 0.3, 0.7)), 4, 0); }
        }
        for (int i = 0; i < CHESTS.length; i++) { double w = CHESTS[i]; if (w < z - 1 || w > z + 22) continue; int s = i % 2 == 0 ? 1 : -1; double cx = curveX(w) + 1.55 * s, cy = curveY(w) - 1.15, o = K.back(K.go(t, when(w - 7), when(w - 7) + 0.20), 1.5), sq = t - when(w - 7); chest(cx, cy, w, s * 58 + 180, o); if (sq > 0) { shot.light(cx, cy + 0.8, w - 0.3, 1.6, 0xFFC860, 0.18 * Math.exp(-sq / 0.5) * K.soft(w - z, 0.5, 5)); glow.dot(1, cx, cy + 0.6, w, 0.6, 0xFFC860, 0.45 * Math.exp(-sq / 0.4) * K.soft(w - z, 0.5, 5), 3, 0); for (int k = 0; k < 26; k++) { int e = 9000 + i * 40 + k; double an = K.rnd(e, 211) * 6.283, v = K.rnd(e, 212, 0.5, 2.0); glow.dot(0, cx + v * sq * Math.cos(an), cy + 0.6 + 3.4 * v * sq - 5 * sq * sq, w + v * sq * Math.sin(an) + 3 * sq, 0.030, k % 3 == 0 ? 0xFFFFFF : k % 3 == 1 ? 0xFFD060 : FIVE[k % 5], 1 - K.soft(sq, 0.4, 0.8), 5, 0); } } }
        for (int i = 0; i < (low ? 40 : 110); i++) { double k = (K.rnd(i, 221) + t * 1.5) % 1, a = K.rnd(i, 222) * 6.283, r = K.rnd(i, 223, 1.0, 2.2), pz = z + 15 * (1 - k) + 0.6; glow.line(0, curveX(pz) + r * Math.cos(a), curveY(pz) + r * Math.sin(a), pz, curveX(pz) + r * Math.cos(a), curveY(pz) + r * Math.sin(a), pz + 0.9, 0.006, 0xDCD8FF, 0.35 * Math.sin(Math.PI * k), 1.2, 0); }
        double end = 1 - K.soft(left / 0.55); if (end > 0) { double ez = far(OUT) + 1; glow.dot(1, curveX(ez), curveY(ez), ez, 3.4, 0xF0E4FF, 0.9 * end, 5, 0); shot.fade = calm ? 0xBFA8E8 : 0xF4ECFF; shot.fadeAmount = (calm ? 0.4 : 0.92) * K.in(1 - left / 0.16 < 0 ? 0 : 1 - left / 0.16); }
        if (q < 0.35) { shot.fade = 0xFFE9D0; shot.fadeAmount = (calm ? 0.16 : 0.26) * (1 - K.soft(q / 0.35)); }
    }
    /** so much stronger a lamp of this color has to be to look as bright as the others */
    private static double even(int c) { return Math.pow(0.5 / (0.30 * (c >> 16 & 255) / 255 + 0.59 * (c >> 8 & 255) / 255 + 0.11 * (c & 255) / 255), 0.9); }
    private void wall(double z) { for (int i = -3; i < 4; i++) for (int k = -3; k < 4; k++) { double x = Math.floor(curveX(z)) + i, y = Math.floor(curveY(z)) + k + 0.5; if (Math.hypot(x - curveX(z), y - curveY(z)) < 3.6) { blocks.push(); blocks.at(x - 0.5, y - 0.5, z); Nest.model(blocks, STONES[stone((int) x, (int) y, (int) z) - 1], null, null, 0, 1 - 0.2 * K.rnd(i * 9 + k, 231)); blocks.pop(); } } }
    /** A treasure chest, own work: the front looks to +z. */
    private void chest(double x, double y, double z, double turn, double open) {
        g.push().at(x, y, z).turn(0, turn, 0).scale(0.95); int oak = Tiles.id("oak_planks"), dark = Tiles.id("dark_oak_planks");
        g.paint(oak, 0xFFE8B060, 0, 0); g.box(-0.42, 0, -0.42, 0.42, 0.56, 0.42, 63 & ~2); g.paint(dark, 0xFFB08050, 0, 0); for (int s = -1; s < 2; s += 2) for (int k = -1; k < 2; k += 2) g.cube(0.42 * s, 0.28, 0.42 * k, 0.04, 0.285, 0.04); g.box(-0.45, 0.52, -0.45, 0.45, 0.58, 0.45, 63 & ~2); g.paint(0, 0xFFFFC04A, 0.10 * open, 0); g.box(-0.38, 0.30, -0.38, 0.38, 0.50, 0.38, 2);
        g.push().at(0, 0.58, -0.42).turn(-105 * open, 0, 0).at(0, 0, 0.42); g.paint(oak, 0xFFE8B060, 0, 0); g.box(-0.42, 0, -0.42, 0.42, 0.26, 0.42); g.paint(dark, 0xFFB08050, 0, 0); g.box(-0.45, 0, -0.45, 0.45, 0.05, 0.45); g.box(-0.45, 0.22, -0.45, 0.45, 0.29, 0.45); g.paint(Props.GOLD, 0xFFFFFFFF, 0.02, 0.7); g.box(-0.07, -0.10, 0.42, 0.07, 0.12, 0.50); g.pop(); g.pop();
    }

    // ---- 9: out into the giant cave
    private void cave(double power) {
        shot.sky.set(0.105f, 0.095f, 0.150f).mul((float) power); shot.ground.set(0.110f, 0.060f, 0.050f).mul((float) power); shot.fog.set(0.030f, 0.022f, 0.052f); shot.air = 0.0007; shot.fogStart = 20; shot.fogThick = 0.0075; shot.fogFall = 0; shot.corners = 0.6; shot.vignette = 0.42; shot.contrast = 0.18; shot.bloom = 0.075; shot.grain = 0.012; shot.exposure = 1.2; shot.color = 1.1;
        things.add(land); things.add(gemsLand); shot.fire = 1.1;
        shot.key(6, 46, 8, 110, 0xE8DCFF, 1500 * power); shot.shadowTo(0, -12, -4, 88); shot.keySoft = 2.5; shot.keyOutside = 0.6; shot.keyBias = 0.35;
        for (int i = 0; i < 5; i++) { double an = i * Math.PI * 2 / 5 + 0.35; shot.light(15 * Math.cos(an), 2, 15 * Math.sin(an), 46, FIVE[i], 60 * power); glow.dot(1, 9 * Math.cos(an), 0, 9 * Math.sin(an), 13, FIVE[i], 0.16 * power, 1.3, 0); }
        shot.light(-44, 6, 0, 40, SOFT[0], 45 * power); shot.light(44, 6, 0, 40, SOFT[1], 45 * power); shot.light(0, 8, 46, 44, SOFT[2], 50 * power); shot.light(0, 4, -30, 34, SOFT[3], 30 * power);
        for (int i = 0; i < 26; i++) { double a = K.rnd(i, 241) * 6.283, d = 20 + 42 * K.rnd(i, 242); glow.dot(4, d * Math.cos(a), -16 + 14 * K.rnd(i, 243), d * Math.sin(a), 9 + 8 * K.rnd(i, 244), i % 3 == 0 ? 0xFF9050 : 0x9A88D8, 0.035 * power, 0.9, K.rnd(i, 245)); }
        for (int i = 0; i < (low ? 120 : 300); i++) { double a = K.rnd(i, 246) * 6.283, d = 66 * Math.sqrt(K.rnd(i, 247)), y = -20 + 58 * ((K.rnd(i, 248) + 0.012 * shot.time) % 1); glow.dot(0, d * Math.cos(a), y, d * Math.sin(a), 0.07 + 0.08 * K.rnd(i, 249), FIVE[i % 5], 0.5 + 0.4 * Math.sin(shot.time * 2 + i), 2.2, 0); }
    }
    /** its own time while it is in the air: fast out of the rock, almost still at the top */
    private static double air(double t) { double q = t - OUT; return 0.62 * (1 - Math.exp(-q / 0.42)) + 0.20 * q; }
    private void out(double t) {
        double q = t - OUT, u = air(t), x = LX + 1.2 * Math.sin(u * 2), y = LY + 5 + 24 * u - 15 * u * u, z = LZ - 13 + 33 * u, down = K.mix(-6, 27, K.soft(q, 0.05, 1.0)), small = K.go(t, SHRINK - 0.30, LEDGE);
        eyes(x, y, z, 4 * Math.sin(u * 3), down, K.mix(88, 78, K.soft(q))); shake(t, 0.55 * Math.exp(-q / 0.3) + 0.06, 12); shot.roll += 9 * Math.sin(u * 3.4); lens(); cave(1);
        java.util.Arrays.fill(worm.lit, 0.8 + small); worm.headLight = 0.8 + small; worm.heal = 1; worm.crack = 1; java.util.Arrays.fill(worm.gems, 1); worm.jaw = 0.25 + 0.55 * K.soft(q, 0.15, 0.4) * (1 - K.soft(q, 0.9, 1.3));
        double[] p = new double[18], off = {0.105, 0.055, 0.0, -0.07, -0.16, -0.40}; for (int i = 0; i < 6; i++) { double v = u + off[i]; p[i * 3] = LX + 1.2 * Math.sin(v * 2) - K.soft(q, 0.25, 0.9) * (i == 0 ? 2.1 : i == 1 ? 1.0 : i == 2 ? 0.25 : 0); p[i * 3 + 1] = LY + 5 + 24 * v - 15 * v * v - (i == 0 ? 1.0 : i == 1 ? 1.35 : 1.65) - 0.35 * K.soft(q, 0.25, 0.9) * (i == 0 ? 1.6 : 1); p[i * 3 + 2] = LZ - 13 + 33 * v; }
        if (small < 1) worm.draw(g, new Worm.Path(p), 1.55, 0.02, 10 * Math.sin(q * 2.5), 6, 9 * Math.sin(q * 3), 0.015, t);
        shot.light(x - 1, y + 2.5, z + 1.5, 9, 0xFFEAD8, 3); shot.light(x + 1.5, y, z + 4, 8, 0xC0A8FF, 3);
        stand(x, y - 1.60, z, 4 * Math.sin(u * 3)); double joy = K.soft(q, 0.35, 0.8); you.rArm = K.mix(56, 112, joy) + 5 * joy * Math.sin(t * 9); you.rElbow = K.mix(6, 22, joy); you.lArm = K.mix(56, 108, joy) + 5 * joy * Math.sin(t * 9 + 1); you.lElbow = K.mix(6, 24, joy); you.rTurn = K.mix(10, -46, joy); you.lTurn = K.mix(10, -46, joy); you.rOut = you.lOut = 4; me(1, false);
        for (int i = 0; i < 60; i++) { double v = K.rnd(i, 251, 0.4, 1), a = K.rnd(i, 252) * 6.283, s = u; block(i, LX + (2.2 + 9 * v * s) * Math.cos(a), LY + 4 + (2.2 + 7 * v * s) * Math.sin(a) + 14 * s - 30 * s * s * v, LZ - 14 + 40 * s * v, 0.15 + 0.5 * K.rnd(i, 253) * K.rnd(i, 254), 300 * s + 90 * i, 200 * s, 0); }
        if (small > 0) { Vector3f h = worm.at[0]; double k = K.in(small); for (int i = 0; i < 90; i++) { double pz = K.rnd(i, 261), a = K.rnd(i, 262) * 6.283, r = 2.4 * (1 - k) * K.rnd(i, 263, 0.4, 1); Vector3f m = worm.at[i % 6]; glow.dot(0, K.mix(m.x + r * Math.cos(a), h.x, k), K.mix(m.y + r * Math.sin(a), h.y, k), K.mix(m.z, h.z, k), 0.05, FIVE[i % 5], 0.9 * K.soft(small * 3), 5, 0); } glow.dot(1, h.x, h.y, h.z, 1.5 + 3 * k, 0xF4E8FF, 0.85 * small, 5, 0); }
        shot.fade = calm ? 0xBFA8E8 : 0xF4ECFF; shot.fadeAmount = Math.max((calm ? 0.4 : 0.92) * (1 - K.soft(q / 0.40)), (calm ? 0.3 : 0.62) * K.in(K.go(t, LEDGE - 0.22, LEDGE)));
    }

    // ---- 10: it is small, and it stays
    /** its round before you, seen from your eyes: where it is at time s */
    private static Vector3f round(double s, double x, double y, double z) {
        double k = K.go(s, LEDGE, BUMP - 0.20), a = 9.8 * (0.35 * k + 0.65 * K.inOut(k)), wide = K.mix(0.3, 1, K.out(K.go(s, LEDGE, LEDGE + 0.45)));
        return new Vector3f((float) (x + 2.5 * wide * Math.sin(a)), (float) (y - 0.10 + 0.55 * wide * Math.sin(a * 1.5)), (float) (z + 3.5 + 1.75 * wide * Math.cos(a)));
    }
    private void reveal(double t) {
        double q = t - LEDGE, w = t - TITLE, hot = K.hit(t, TITLE, 0.45), bonk = K.hit(t, BUMP, 0.16), sit = K.inOut2(K.go(t, BUMP + 0.12, SIT)), on = K.soft(w / 0.15);
        double x = LX + 0.0, y = LY + 1.60 + 0.010 * Math.sin(t * 1.8), z = LZ + 0.6, follow = K.soft(q, 0.1, 0.5) * (1 - K.soft(t, BUMP - 0.3, BUMP)); Vector3f round = round(t, x, y, z), next = round(t + 0.02, x, y, z).sub(round);
        eyes(x, y, z - 0.03 * bonk, -0.10 * follow * Math.toDegrees(Math.atan2(round.x - x, round.z - z)), 7 + 8 * bonk - 1 * on, 72 - 3 * K.soft(w / 2.5)); shake(t, 0.5 * bonk + 0.6 * hot, 15); shot.roll += 4 * bonk; lens(); cave(1 + 0.9 * hot); things.add(ledge);
        Vector3f d = new Vector3f(shot.look).sub(shot.cam).normalize(), rt = new Vector3f(d).cross(0, 1, 0).normalize(), up = new Vector3f(rt).cross(d);
        Vector3f hit = new Vector3f(shot.cam).fma(0.60f, d).fma(0.05f, up).fma(-0.04f, rt), side = new Vector3f(shot.cam).fma(1.16f, d).fma((float) (0.02 * Math.sin(t * 1.3)), rt).fma((float) (0.185 + 0.030 * Math.sin(t * 2.4)), up);
        double go = K.in(K.go(t, BUMP - 0.32, BUMP)), away = K.out(K.go(t, BUMP, BUMP + 0.25)); Vector3f m = new Vector3f(round).lerp(hit, (float) go); if (t >= BUMP) m.set(hit).fma((float) (0.55 * away), d).fma((float) (0.10 * Math.sin(Math.PI * away)), up).lerp(side, (float) sit);
        double home = Math.toDegrees(Math.atan2(shot.cam.x - m.x, shot.cam.z - m.z)), way = Math.toDegrees(Math.atan2(next.x, next.z)), turn = ((way - home) % 360 + 540) % 360 - 180, face = home + turn * (1 - Math.max(K.soft(t, BUMP - 0.42, BUMP - 0.15), t >= BUMP ? 1 : 0)), nod = 16 * Math.sin((t - BUMP) * 24) * K.hit(t, BUMP + 0.02, 0.22), happy = 10 * Math.sin(t * 5) * K.soft(t, SIT, SIT + 0.3) * (1 - 0.5 * K.soft(w, 1.2, 2)), size = K.mix(0.34, 0.43, sit);
        if (!pet.draw(actor, m.x, m.y, m.z, face + 7 * Math.sin(t * 1.7) * sit, 4 + nod, happy + nod, size)) { java.util.Arrays.fill(worm.gems, 1); worm.heal = 1; worm.crack = 0; g.push().at(m.x, m.y, m.z).turn(4 + nod, face + 7 * Math.sin(t * 1.7) * sit, happy + nod).scale(size); worm.head(g); g.pop(); }
        // the trail in five colors
        if (t < BUMP + 0.45) for (int i = 0; i < 34; i++) { double s = Math.floor(t / 0.013) * 0.013 - i * 0.013, e = s - 0.013; // the pieces stand still in the air, else they flicker
            if (e < LEDGE || s > BUMP - 0.22) continue; Vector3f p0 = round(s, x, y, z), p1 = round(e, x, y, z); double k = i / 34.0; for (int c = 0; c < 5; c++) { double h = (c - 2) * 0.055 * (1 - 0.6 * k); float ex = 0.45f * (p0.x - p1.x), ey = 0.45f * (p0.y - p1.y), ez = 0.45f * (p0.z - p1.z); glow.line(0, p0.x + ex, p0.y + h + ey, p0.z + ez, p1.x - ex, p1.y + h - ey, p1.z - ez, 0.026 * (1 - k), FIVE[c], 0.24 * (1 - k) * (1 - K.soft(t, BUMP, BUMP + 0.4)), 2.2, 0); } }
        if (bonk > 0.02) for (int i = 0; i < 16; i++) { double an = i * 0.3927, s = t - BUMP, e = 0.10 + 0.5 * K.out(s / 0.3); Vector3f p = new Vector3f(hit).fma((float) (e * Math.cos(an)), rt).fma((float) (e * Math.sin(an)), up).fma(0.15f, d); glow.dot(0, p.x, p.y, p.z, 0.014, i % 2 == 0 ? 0xFFF4D8 : FIVE[i % 5], 0.9 * bonk, 4, 0); }
        stand(x, LY, z, 0); double pat = K.soft(t, SIT + 0.1, SIT + 0.5) * (1 - K.soft(w, -0.35, -0.05)); you.rArm = 14; you.rElbow = 14; you.lArm = 10; me(1, false);
        shot.light(m.x - 0.5 * d.x, m.y + 0.5, m.z - 0.5 * d.z, 2.4, 0xFFF0E0, 0.9); glow.dot(1, m.x, m.y, m.z, 0.45, 0xC8B0FF, 0.16, 1.2, 0);
        // the big hit: light goes up from the five giants, a ring runs over all the lands
        if (w > 0) {
            double grow = K.out(w / 0.55); for (int i = 0; i < 5; i++) { double an = i * Math.PI * 2 / 5 + 0.35, bx = 9 * Math.cos(an), bz = 9 * Math.sin(an); glow.line(2, bx, -10, bz, bx * 1.8, -10 + 62 * grow, bz * 1.8, 1.7 + 1.4 * hot, FIVE[i], 0.40 + 0.35 * hot, 2.4, i / 5.0); }
            glow.line(2, 0, -8, 0, 0, -8 + 64 * grow, 0, 2.6 + 2 * hot, 0xE6DCFF, 0.45 + 0.4 * hot, 3, 0.9); double rr = 6 + 75 * (1 - Math.exp(-w / 0.9)); glow.ring(0, -9, 0, rr, 0xD8C8FF, 0.5 * (1 - K.soft(rr, 40, 80)), 3);
            for (int i = 0; i < (low ? 60 : 160); i++) { double fall = K.rnd(i, 271, 0.5, 1.1), k = (w * fall / 3 + K.rnd(i, 272)) % 1, an = K.rnd(i, 273) * 6.283, e = K.rnd(i, 274, 1.6, 9), px = x + e * Math.sin(an), pz = z + 2 + e * Math.abs(Math.cos(an)), py = y + 3.6 - 6.5 * k; glow.dot(0, px + 0.1 * Math.sin(t * 3 + i), py, pz, 0.020 + 0.02 * K.rnd(i, 275), i % 6 == 5 ? 0xFFFFFF : FIVE[i % 5], on * Math.sin(Math.PI * k) * (0.5 + 0.5 * Math.sin(t * 9 + i)), 4, 0); }
        }
        if (t >= TITLE - 0.09) Letters.title(this, "SCATHA PET", w, Props.CRYSTAL, 0xFFFFFF, 0xB6A4FF, 0.34, 0.075, 0.25, 0xC8B0FF, 0.62, 0.235);
        shot.fade = calm ? 0xBFA8E8 : 0xF4ECFF; shot.fadeAmount = Math.max((calm ? 0.3 : 0.62) * (1 - K.soft(q / 0.45)), (calm ? 0.2 : 0.45) * K.hit(t, TITLE, 0.08));
    }
}
