package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Tiles;
import dev.sadecebar.drills.nucleus.stage.Voxels;

/** The Dragon Egg: the shape and the picture of the block, in cubes of 1/16, so it can break. */
final class Egg {
    private Egg() {}
    static final int TILE = Tiles.id("dragon_egg");
    private static final int[][] SHAPE = {{6, 15, 6, 10, 16, 10}, {5, 14, 5, 11, 15, 11}, {4, 13, 4, 12, 14, 12}, {3, 0, 3, 13, 13, 13}, {2, 1, 2, 14, 11, 14}, {1, 3, 1, 15, 8, 15}};
    static boolean at(int x, int y, int z) { for (int[] s : SHAPE) if (x >= s[0] && y >= s[1] && z >= s[2] && x < s[3] && y < s[4] && z < s[5]) return true; return false; }
    static Voxels cubes() { Voxels v = new Voxels(0, 0, 0, 16, 16, 16); for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) if (at(x, y, z)) v.set(x, y, z, TILE); return v; }
    /** When a cube of the egg falls to the cracks, 0..1, or 9 = never. Cracks run zigzag down from the top. */
    static double crack(int x, int y, int z) {
        double a = Math.atan2(z - 7.5, x - 7.5), best = 9;
        for (int i = 0; i < 6; i++) {
            double a0 = -Math.PI + (i + 0.35 + 0.3 * K.rnd(i, 90)) * Math.PI / 3, way = 0.42 * (Math.abs((y * 0.21 + K.rnd(i, 91)) % 1 - 0.5) * 2 - 0.5) + 0.22 * (K.rnd(y / 2 + 20 * i, 92) - 0.5), d = Math.abs(Math.IEEEremainder(a - a0 - way, 2 * Math.PI)), r = Math.hypot(x - 7.5, z - 7.5);
            if (d * r < 0.62) best = Math.min(best, (15 - y) / 16.0 * (i % 2 == 0 ? 0.80 : 1) + (i % 2 == 0 ? 0.02 : 0.20) + 0.05 * K.rnd(x + 16 * y, 93));
        }
        return best;
    }
}
