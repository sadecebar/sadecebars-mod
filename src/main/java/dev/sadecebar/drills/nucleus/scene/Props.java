package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.Glow;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Tiles;
import dev.sadecebar.drills.nucleus.stage.Voxels;

/** Everything that is built for the scenes, all self-made out of cubes and the block pictures of the game. */
final class Props {
    private Props() {}
    static final int BRICKS = Tiles.id("deepslate_bricks"), TILE = Tiles.id("deepslate_tiles"), POLISHED = Tiles.id("polished_deepslate"), CHISELED = Tiles.id("chiseled_deepslate"), COBBLED = Tiles.id("cobbled_deepslate"), SLATE = Tiles.id("deepslate"), TUFF = Tiles.id("polished_tuff"), TUFF_BRICKS = Tiles.id("tuff_bricks"), TUFF_CHISELED = Tiles.id("chiseled_tuff"),
            BLACK = Tiles.id("polished_blackstone_bricks"), BLACK_FLAT = Tiles.id("polished_blackstone"), BLACK_CHISELED = Tiles.id("chiseled_polished_blackstone"), GILDED = Tiles.id("gilded_blackstone"), GOLD = Tiles.id("gold_block"), RAW = Tiles.id("raw_gold_block"), IRON = Tiles.id("iron_block"), NETHERITE = Tiles.id("netherite_block"), ANVIL = Tiles.id("anvil"),
            BASALT = Tiles.id("smooth_basalt"), LAVA = Tiles.id("lava_still"), MAGMA = Tiles.id("magma"), CRYSTAL = Tiles.id("amethyst_block"), GLOW = Tiles.id("glowstone"), SHROOM = Tiles.id("shroomlight"), WHITE = 0, LIQUID = Tiles.id("copper_block"), LAMPS = Tiles.id("shroomlight"), OBSIDIAN = Tiles.id("obsidian"), QUARTZ = Tiles.id("quartz_block_side");
    static final int[] GEMS = {0x2EE67C, 0xFF8420, 0xB050FF, 0x3A80FF, 0xFFDC38}; // Jade, Amber, Amethyst, Sapphire, Topaz

    /** A dwarf of stone, 14 blocks high, looks to +z. Cubes of a quarter block. Big plain shapes, so it reads from far away. */
    static Voxels dwarf() {
        Voxels v = new Voxels(-20, 0, -12, 20, 60, 18);
        int s = Tiles.id("stone"), a = Tiles.id("andesite"), d = Tiles.id("polished_andesite"), b = Tiles.id("calcite");
        v.fill(-15, 0, -11, 15, 3, 16, BLACK_FLAT); v.fill(-14, 3, -10, 14, 6, 15, BRICKS); v.fill(-13, 6, -9, 13, 7, 14, POLISHED); // base
        v.both(2, 7, -4, 9, 10, 8, a); v.both(3, 10, -4, 9, 17, 4, a); // boots, legs
        v.fill(-10, 15, -6, 10, 23, 6, d); for (int i = -10; i < 10; i += 4) v.fill(i, 14, 6, i + 3, 23, 7, a); // skirt in plates
        v.fill(-11, 23, -7, 11, 25, 7, BLACK_FLAT); v.fill(-2, 22, 7, 2, 26, 8, GOLD); // belt
        v.fill(-10, 25, -6, 10, 38, 6, s);
        v.both(9, 31, -7, 18, 39, 7, a); v.both(10, 39, -6, 17, 41, 6, a); v.both(9, 30, -8, 19, 32, 8, d); v.both(12, 41, -2, 15, 43, 2, a); // wide shoulders
        v.both(12, 21, -4, 17, 31, 4, s); v.both(11, 18, -2, 17, 24, 9, a); v.both(5, 18, 6, 13, 23, 12, a); // arms come together in front
        v.fill(-5, 17, 8, 5, 24, 15, s); for (int i = -4; i < 5; i += 3) v.fill(i, 17, 15, i + 2, 24, 16, s); // two hands on the handle
        v.fill(-1, 12, 10, 2, 30, 13, BLACK_FLAT); v.fill(-2, 29, 9, 3, 32, 14, a);
        v.fill(-10, 7, 7, 10, 14, 16, d); v.fill(-11, 8, 8, 11, 13, 15, a); v.fill(-2, 9, 16, 2, 12, 17, GOLD); // hammer head stands on the floor
        v.fill(-7, 37, -6, 7, 50, 6, s); // head
        v.fill(-8, 36, 0, 8, 43, 7, b); v.fill(-8, 32, 5, 8, 39, 10, b); v.fill(-7, 28, 6, 7, 34, 11, b); v.fill(-5, 25, 7, 5, 30, 12, b); v.fill(-3, 23, 8, 3, 26, 12, b); // beard falls in steps
        for (int i = -7; i < 7; i += 3) { v.fill(i, 29, 11, i + 1, 40, 12, b); v.fill(i + 1, 33, 10, i + 2, 38, 11, b); }
        v.both(5, 23, 9, 8, 33, 12, b); v.both(5, 25, 9, 8, 26, 13, GOLD); // two braids
        v.fill(-7, 35, 7, 7, 42, 11, b); v.both(0, 40, 6, 8, 43, 12, b); v.both(7, 37, 6, 10, 42, 10, b); // moustache
        v.fill(-2, 42, 6, 2, 47, 11, s); v.fill(-3, 42, 6, 3, 44, 10, s); // nose
        v.both(2, 44, 5, 6, 46, 7, -1); // eyes lie deep under the brow
        v.both(1, 46, 6, 8, 49, 10, a); // brow
        v.fill(-9, 48, -8, 9, 51, 9, d); v.fill(-8, 51, -7, 8, 55, 7, a); v.fill(-6, 55, -5, 6, 57, 5, a); v.fill(-3, 57, -3, 3, 58, 3, a); // helmet with a wide rim
        v.fill(-1, 51, 7, 1, 57, 8, GOLD);
        v.both(9, 47, -4, 11, 52, 3, d); v.both(11, 49, -3, 16, 53, 2, QUARTZ); v.both(14, 52, -3, 18, 57, 1, QUARTZ); v.both(16, 56, -2, 19, 60, 0, QUARTZ); // big horns
        return v;
    }

    /** The hall in front of the wall: x -13..13, z -34..5, open to the wall. */
    static void hall(Geo g) {
        Voxels v = new Voxels(-14, -2, -36, 14, 18, 8);
        v.fill(-14, -2, -36, 14, 0, 8, TILE);
        for (int z = -36; z < 5; z++) for (int x = -14; x < 14; x++) { int r = Math.abs(2 * x + 1) / 2; if (r == 2) v.set(x, -1, z, z % 4 == 0 ? GILDED : BLACK_FLAT); else if (r < 2) v.set(x, -1, z, (x + z & 1) == 0 ? POLISHED : TILE); else if (K.rnd(x + 90, z + 90) < 0.12) v.set(x, -1, z, COBBLED); }
        for (int z = -36; z < 8; z++) for (int y = 0; y < 18; y++) for (int s = 0; s < 2; s++) v.set(s == 0 ? -14 : 13, y, z, y == 1 || y == 12 ? CHISELED : BRICKS);
        v.fill(-14, 17, -36, 14, 18, 8, TILE);
        for (int z = -32; z <= 0; z += 8) for (int s = -1; s <= 1; s += 2) { // pillars on both sides
            int x = s < 0 ? -11 : 8;
            if (z == 0 || z == -8) continue; // the dwarfs stand here
            v.fill(x - 1, 0, z - 1, x + 4, 1, z + 4, BLACK_FLAT); v.fill(x, 1, z, x + 3, 13, z + 3, BRICKS); v.fill(x, 4, z, x + 3, 5, z + 3, GILDED); v.fill(x - 1, 12, z - 1, x + 4, 14, z + 4, POLISHED);
            v.fill(x - 1, 14, z - 2, x + 4, 15, z + 5, BRICKS); v.fill(s < 0 ? x : x - 3, 15, z, s < 0 ? x + 6 : x + 3, 17, z + 3, BRICKS);
            v.set(x + 1, 5, s < 0 ? z + 3 : z - 1, CHISELED);
        }
        // broken stones on the floor
        for (int i = 0; i < 46; i++) { int x = (int) K.rnd(i, 71, -12, 12), z = (int) K.rnd(i, 72, -33, 3); if (Math.abs(x) > 3) { v.set(x, 0, z, COBBLED); if (K.rnd(i, 73) < 0.3) v.set(x + 1, 0, z, COBBLED); } }
        v.draw(g, 1);
    }

    /** Dust of ages on the floor of the hall, in thin pixels. Nobody has walked here. */
    static void oldDust(Geo g) {
        int[] tones = {0xFF8E8272, 0xFF9C907E, 0xFF7E7364, 0xFFA99D8A};
        for (int z = -21 * 8; z < 5 * 8; z++) for (int x = -9 * 8; x < 9 * 8; x++) {
            double wx = x / 8.0, wz = z / 8.0, n = 0.5 + 0.28 * Math.sin(wx * 1.1 + wz * 0.7) * Math.sin(wz * 1.3 - wx * 0.5 + 2) + 0.20 * Math.sin(wx * 2.7 + 1) * Math.sin(wz * 2.2) + 0.30 * (K.rnd(x * 311 + z, 81) - 0.5) + 0.16 * (K.rnd(Math.floorDiv(x, 4) * 311 + Math.floorDiv(z, 4), 82) - 0.5);
            boolean joint = Math.floorMod(x, 8) == 0 || Math.floorMod(z, 8) == 0; // it lies thick in the joints
            if (n + (joint ? 0.16 : 0) - Math.max(0, Math.abs(wx) - 5) * 0.08 < 0.40) continue;
            g.paint(0, tones[(int) (K.rnd(x * 97 + z * 5, 83) * 3.99)], 0, 0);
            g.box(wx, 0, wz, wx + 0.125, n > 0.62 ? 0.022 : 0.010, wz + 0.125, 2);
        }
    }

    static final double GATE = 4.7;
    static boolean gate(int x, int y) { double dx = x + 0.5, dy = Math.max(0, y + 0.5 - 2.5); return dx * dx + dy * dy < GATE * GATE && y >= 0; }

    /** The wall at z 5..7 with a round hole, seen from the hall. */
    static void wall(Geo g) {
        Voxels v = new Voxels(-14, -1, 4, 14, 18, 7);
        for (int y = 0; y < 18; y++) for (int x = -14; x < 14; x++) {
            if (gate(x, y)) continue;
            double r = Math.hypot(x + 0.5, Math.max(0, y + 0.5 - 2.5));
            int t = r < GATE + 1.1 ? (x + y & 1) == 0 ? CHISELED : POLISHED : r < GATE + 2.1 ? GILDED : y % 5 == 4 ? POLISHED : BRICKS;
            v.fill(x, y, 5, x + 1, y + 1, 7, t);
            if (r < GATE + 1.1) v.set(x, y, 4, t);
            else if (r > GATE + 2.1 && K.rnd(x + 40, y + 7) < 0.10) v.set(x, y, 4, COBBLED);
        }
        v.draw(g, 1);
    }

    /** The hidden forge around (0, 0, 20). */
    static final double CX = 0, CZ = 20;
    static void forge(Geo g) {
        int R = 17;
        Voxels v = new Voxels(-19, -4, 5, 19, 32, 40);
        for (int z = 5; z < 40; z++) for (int x = -19; x < 19; x++) {
            double dx = x + 0.5 - CX, dz = z + 0.5 - CZ, r = Math.hypot(dx, dz), a = Math.toDegrees(Math.atan2(dz, dx));
            if (z < 7) { for (int y = -1; y < 32; y++) if (!gate(x, y)) v.set(x, y, z, y < 0 ? TILE : BRICKS); if (z == 6) for (int y = 0; y < 14; y++) { double q = Math.hypot(x + 0.5, Math.max(0, y + 0.5 - 2.5)); if (!gate(x, y) && q < GATE + 1.1) v.set(x, y, z, BLACK_CHISELED); } continue; }
            if (r > R + 1.6) continue;
            boolean wall = r > R;
            boolean ring = r > 9.2 && r < 11.8, spoke = r >= 5.6 && r <= 9.3 && Math.abs(Math.abs(dx) - Math.abs(dz)) < 1.0;
            boolean bridge = Math.abs(dx) < 2.6 && dz < 0;
            v.fill(x, -4, z, x + 1, -2, z + 1, BLACK);
            if (wall) { for (int y = -2; y < 32; y++) v.set(x, y, z, y % 7 == 2 ? BLACK_CHISELED : y % 7 == 3 ? POLISHED : BRICKS); continue; }
            if ((ring || spoke) && !bridge) v.set(x, -2, z, LAVA);
            else {
                boolean edge = r > 8.4 && r < 12.8 || r < 9.3 && Math.abs(Math.abs(dx) - Math.abs(dz)) < 2.2 && r > 5.4;
                v.fill(x, -2, z, x + 1, 0, z + 1, bridge && Math.abs(dx) > 1.9 ? BLACK_FLAT : edge ? BLACK_FLAT : (x + z & 1) == 0 ? POLISHED : TILE);
            }
            if (r < 5.3) v.fill(x, 0, z, x + 1, 1, z + 1, r > 4.4 ? POLISHED : BLACK_FLAT);
            if (r < 4.0) v.fill(x, 1, z, x + 1, 2, z + 1, r > 3.2 ? BLACK_CHISELED : POLISHED);
        }
        for (int i = 0; i < 8; i++) { // pillars and arches
            double a = Math.toRadians(22.5 + i * 45), px = CX + Math.cos(a) * 14.3, pz = CZ + Math.sin(a) * 14.3;
            int x = (int) Math.round(px) - 1, z = (int) Math.round(pz) - 1;
            v.fill(x - 1, 0, z - 1, x + 4, 2, z + 4, BLACK_FLAT); v.fill(x, 2, z, x + 3, 20, z + 3, BRICKS); v.fill(x - 1, 19, z - 1, x + 4, 22, z + 4, BLACK_FLAT);
            for (int k = 0; k < 7; k++) { double q = k / 6.0; int ax = (int) Math.round(K.mix(px, CX, q * 0.5)) - 1, az = (int) Math.round(K.mix(pz, CZ, q * 0.5)) - 1, ay = 22 + (int) (6 * Math.sin(q * Math.PI / 2)); v.fill(ax, ay, az, ax + 2, ay + 2, az + 2, BRICKS); }
        }
        for (int i = 0; i < 4; i++) { // gold falls out of the wall into the ring
            double a = Math.toRadians(new double[]{0, 60, 120, 180}[i]);
            for (int y = -2; y < 13; y++) for (int k = -1; k <= 1; k++) { int x = (int) Math.floor(CX + Math.cos(a) * 16.6 - Math.sin(a) * k), z = (int) Math.floor(CZ + Math.sin(a) * 16.6 + Math.cos(a) * k); v.set(x, y, z, LAVA); if (y == 12) for (int e = -1; e < 4; e++) for (int c = -1; c <= 1; c++) v.set((int) Math.floor(CX + Math.cos(a) * 15.6 - Math.sin(a) * (k + c)), 12 + e, (int) Math.floor(CZ + Math.sin(a) * 15.6 + Math.cos(a) * (k + c)), e == 1 && k + c == 0 ? BLACK_CHISELED : BLACK_FLAT); }
            for (int r = 12; r < 17; r++) for (int k = -1; k <= 1; k++) { int x = (int) Math.floor(CX + Math.cos(a) * r - Math.sin(a) * k), z = (int) Math.floor(CZ + Math.sin(a) * r + Math.cos(a) * k); v.set(x, 0, z, -1); v.set(x, -1, z, -1); v.set(x, -2, z, LAVA); }
        }
        v.draw(g, 1);
        chains(g);
    }

    /** Beams from pillar to pillar, and thin lines of gold that are let into the stone. */
    static void lines(Geo g) {
        for (int i = 0; i < 8; i++) {
            double a = 22.5 + i * 45;
            g.push().at(CX, 0, CZ).turn(0, -a, 0); // +x now points to the pillar
            g.paint(GOLD, 0xFFFFFFFF, 0.012, 1);
            for (int k = -1; k <= 1; k += 2) g.box(12.70, 2.4, k * 1.0 - 0.05, 12.80, 17.2, k * 1.0 + 0.05);
            g.paint(CHISELED); for (double y = 4.4; y < 17; y += 3.5) g.box(12.58, y, -0.42, 12.84, y + 0.84, 0.42);
            g.pop();
            g.push().at(CX, 0, CZ).turn(0, -a - 22.5, 0);
            g.paint(BRICKS); g.box(12.5, 17.2, -4.6, 14.0, 19.0, 4.6);
            g.paint(BLACK_FLAT); g.box(12.3, 19.0, -5.0, 14.2, 19.6, 5.0);
            g.paint(GOLD, 0xFFFFFFFF, 0.012, 1); g.box(12.42, 18.0, -4.5, 12.6, 18.14, 4.5);
            g.pop();
        }
        for (int i = 0; i < 32; i++) { // thin ring around the middle
            double a = i * 11.25;
            g.push().at(CX, 0, CZ).turn(0, -a, 0); g.paint(GOLD, 0xFFFFFFFF, 0.012, 1); g.box(4.62, 0.96, -0.46, 4.78, 1.03, 0.46); if (i % 4 != 2) g.box(8.72, -0.04, -0.87, 8.88, 0.03, 0.87); g.pop();
        }
        g.paint(GOLD, 0xFFFFFFFF, 0.012, 1);
        for (int s = -1; s <= 1; s += 2) g.box(s * 1.95 - 0.08, -0.02, 7, s * 1.95 + 0.08, 0.035, 14.9);
    }

    /** The king of the dwarfs, 30 blocks high, watches over the anvil. */
    static void king(Geo g) {
        g.push().at(CX, 0, 34.6).turn(0, 180, 0); dwarf().draw(g, 0.5); g.pop();
        for (int s = -1; s <= 1; s += 2) { g.paint(0, 0xFFFFA030, 0.4, 0); g.cube(CX + s * 2.0, 22.5, 34.6 - 2.7, 0.7, 0.28, 0.1); }
    }

    private static void chains(Geo g) {
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(i * 36 + 18), r = i % 2 == 0 ? 8.6 : 11.4, x = CX + Math.cos(a) * r, z = CZ + Math.sin(a) * r, low = 9.5 + 3.5 * K.rnd(i, 31);
            if (z < 9.5) continue;
            for (double y = low; y < 31; y += 0.55) { g.paint(NETHERITE, 0xFFFFFFFF, 0, 0.7); boolean e = ((int) Math.round((y - low) / 0.55) & 1) == 0; g.box(x - (e ? 0.14 : 0.05), y, z - (e ? 0.05 : 0.14), x + (e ? 0.14 : 0.05), y + 0.62, z + (e ? 0.05 : 0.14)); }
            g.paint(NETHERITE, 0xFFD0B070, 0, 0.8); g.box(x - 0.5, low - 0.15, z - 0.5, x + 0.5, low, z + 0.5); g.box(x - 0.5, low - 1.35, z - 0.5, x + 0.5, low - 1.2, z + 0.5);
            for (int k = 0; k < 4; k++) { double px = x + (k & 1) * 0.86 - 0.43, pz = z + (k >> 1) * 0.86 - 0.43; g.box(px - 0.06, low - 1.2, pz - 0.06, px + 0.06, low - 0.15, pz + 0.06); }
            g.paint(SHROOM, 0xFFFFD090, 0.32, 0); g.box(x - 0.3, low - 1.2, z - 0.3, x + 0.3, low - 0.2, z + 0.3);
        }
    }

    /** Huge anvil, 3 blocks high, stands on (0, 2, 20). Cubes of a fifth of a block. */
    static final double ANVIL_TOP = 5;
    static void anvil(Geo g) {
        Voxels v = new Voxels(-22, 0, -9, 22, 15, 9);
        v.fill(-11, 0, -8, 11, 2, 8, NETHERITE); v.fill(-10, 2, -7, 10, 3, 7, GOLD); v.fill(-9, 3, -6, 9, 5, 6, NETHERITE); v.fill(-6, 5, -4, 6, 9, 4, NETHERITE); v.fill(-8, 8, -5, 8, 10, 5, NETHERITE);
        v.fill(-13, 10, -7, 13, 15, 7, NETHERITE); v.fill(-13, 11, -8, 13, 12, 8, GOLD); v.fill(-14, 11, -7, 14, 12, 7, GOLD);
        for (int i = 0; i < 8; i++) v.fill(13 + i, 11 + i / 3, -6 + i * 3 / 4, 14 + i, 15, 6 - i * 3 / 4, NETHERITE);
        v.fill(-17, 11, -5, -13, 15, 5, NETHERITE);
        v.fill(-2, 5, 4, 2, 9, 5, GOLD); v.fill(-2, 5, -5, 2, 9, -4, GOLD);
        g.push().at(CX, 2, CZ).normals(); v.draw(g, 0.2); g.pop();
    }

    /** The hammer of the giants: one heavy block on a long handle. The middle of its flat bottom is at 0, 0, 0. Cubes of a quarter block. */
    static Voxels hammer() {
        Voxels v = new Voxels(-12, 0, -8, 12, 110, 8);
        v.fill(-10, 0, -6, 10, 1, 6, IRON); v.fill(-11, 1, -7, 11, 10, 7, NETHERITE); v.fill(-10, 10, -6, 10, 11, 6, NETHERITE);
        v.both(7, 1, -8, 9, 10, 8, IRON); v.both(7, 10, -7, 9, 11, 7, IRON); // two iron straps
        v.fill(-2, 4, 7, 2, 8, 8, GOLD); v.fill(-2, 4, -8, 2, 8, -7, GOLD); v.fill(-1, 5, 8, 1, 7, 8, GOLD);
        v.fill(-3, 11, -3, 3, 14, 3, IRON);
        v.fill(-2, 14, -2, 2, 110, 2, Tiles.id("stripped_dark_oak_log"));
        for (int y = 24; y < 110; y += 14) v.fill(-3, y, -3, 3, y + 2, 3, IRON);
        return v;
    }

    /** Six-sided gem that stands on its tip, middle at 0, 0, 0. */
    static void gem(Geo g, double r, double h, int color, double own) {
        g.paint(CRYSTAL, 0xFF000000 | color, own, 0.25);
        double body = h * 0.28;
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i, b = a + Math.PI / 3, ax = Math.cos(a) * r, az = Math.sin(a) * r, bx = Math.cos(b) * r, bz = Math.sin(b) * r, k = 0.86;
            g.own = (float) (own * (i % 2 == 0 ? 1 : 0.62));
            g.face(new double[]{bx * k, -body, bz * k}, new double[]{ax * k, -body, az * k}, new double[]{ax, body, az}, new double[]{bx, body, bz});
            g.own *= 1.3f;
            g.face(new double[]{bx, body, bz}, new double[]{ax, body, az}, new double[]{ax * 0.22, h * 0.5, az * 0.22}, new double[]{bx * 0.22, h * 0.5, bz * 0.22});
            g.own *= 0.6f;
            g.face(new double[]{0, -h * 0.5, 0}, new double[]{0, -h * 0.5, 0.0001}, new double[]{ax * k, -body, az * k}, new double[]{bx * k, -body, bz * k});
            g.face(new double[]{bx * 0.22, h * 0.5, bz * 0.22}, new double[]{ax * 0.22, h * 0.5, az * 0.22}, new double[]{0, h * 0.5, 0.0001}, new double[]{0, h * 0.5, 0});
        }
    }

    /** A miner's lamp that hangs from 0, 0, 0. */
    static void lamp(Geo g, double power) {
        double u = 1 / 16.0;
        g.paint(NETHERITE, 0xFFB8A070, 0, 0.7);
        g.box(-0.4 * u, -2 * u, -0.4 * u, 0.4 * u, 0.4 * u, 0.4 * u); g.box(-2 * u, -3 * u, -2 * u, 2 * u, -2 * u, 2 * u); g.box(-2.6 * u, -8 * u, -2.6 * u, 2.6 * u, -7 * u, 2.6 * u); g.box(-1.4 * u, -2.2 * u, -1.4 * u, 1.4 * u, -1.6 * u, 1.4 * u);
        for (int i = 0; i < 4; i++) { double x = (i & 1) * 4 - 2, z = (i >> 1) * 4 - 2; g.box((x - 0.35) * u, -7 * u, (z - 0.35) * u, (x + 0.35) * u, -3 * u, (z + 0.35) * u); }
        g.paint(SHROOM, 0xFFFFE0A8, 0.55 * power, 0);
        g.box(-1.5 * u, -7 * u, -1.5 * u, 1.5 * u, -3.2 * u, 1.5 * u);
    }
}
