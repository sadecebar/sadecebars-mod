package dev.sadecebar.drills.nucleus.stage;

/** A box of small cubes. Only faces that can be seen are drawn, and corners get darker like in the game with smooth lighting. */
public final class Voxels {
    public final int w, h, d;
    private final byte[] a;
    private final int ox, oy, oz;
    private static final double[] DARK = {0.42, 0.62, 0.82, 1};
    private static final int BRICKS = Tiles.id("deepslate_bricks"), CRACKED = Tiles.id("cracked_deepslate_bricks"), TILES = Tiles.id("deepslate_tiles"), CRACKED_TILES = Tiles.id("cracked_deepslate_tiles"), BLACK = Tiles.id("polished_blackstone_bricks"), BLACK_CRACKED = Tiles.id("cracked_polished_blackstone_bricks"),
            GOLD = Tiles.id("gold_block"), RAW = Tiles.id("raw_gold_block"), LAVA = Tiles.id("lava_still"), MAGMA = Tiles.id("magma"), IRON = Tiles.id("iron_block"), NETHERITE = Tiles.id("netherite_block"), GLOW = Tiles.id("glowstone"), SHROOM = Tiles.id("shroomlight"), GILDED = Tiles.id("gilded_blackstone"), COPPER = Tiles.id("copper_block"), ANVIL = Tiles.id("anvil");
    public int tint = 0xFFFFFFFF;
    /** how strong liquid metal glows */
    public double hot;
    /** tiles from this number on are plain colors, see color() */
    public static final int OWN = 90;
    private final int[] colors = new int[24];
    private final double[] owns = new double[24], metals = new double[24];
    public void color(int i, int rgb, double own, double metal) { colors[i] = 0xFF000000 | rgb; owns[i] = own; metals[i] = metal; }
    public int hotTint = 0xFFFFA838;
    /** no faces at the very bottom */
    public boolean open;
    /** no faces at the outer border, so the rock around a room can be looked through from outside */
    public boolean inside;
    /** draws only cubes for which this is true */
    public Part part;
    public interface Part { boolean at(int x, int y, int z); }
    /** the block picture under the plain colors */
    public int ownTile;

    public Voxels(int x0, int y0, int z0, int x1, int y1, int z1) { ox = x0; oy = y0; oz = z0; w = x1 - x0; h = y1 - y0; d = z1 - z0; a = new byte[w * h * d]; }

    public int get(int x, int y, int z) { x -= ox; y -= oy; z -= oz; return x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d ? 0 : a[(y * d + z) * w + x]; }
    /** tile -1 = empty */
    public void set(int x, int y, int z, int tile) { x -= ox; y -= oy; z -= oz; if (x >= 0 && y >= 0 && z >= 0 && x < w && y < h && z < d) a[(y * d + z) * w + x] = (byte) (tile + 1); }
    public void clear() { java.util.Arrays.fill(a, (byte) 0); }
    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, int tile) { for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) set(x, y, z, tile); }
    /** the same on the left side */
    public void both(int x0, int y0, int z0, int x1, int y1, int z1, int tile) { fill(x0, y0, z0, x1, y1, z1, tile); fill(-x1, y0, z0, -x0, y1, z1, tile); }

    private static double own(int t) { return t == LAVA ? 0.13 : t == MAGMA ? 0.05 : t == GLOW ? 0.25 : t == SHROOM ? 0.3 : 0; }
    private static double metal(int t) { return t == GOLD ? 1 : t == RAW ? 0.75 : t == IRON ? 0.8 : t == NETHERITE || t == ANVIL ? 0.55 : t == GILDED ? 0.25 : t == COPPER ? 1 : 0; }

    /** size = blocks per cube. The matrix of g is used. */
    public void draw(Geo g, double size) {
        double[] q = new double[12], s = new double[4], uv = new double[8];
        for (int y = oy; y < oy + h; y++) for (int z = oz; z < oz + d; z++) for (int x = ox; x < ox + w; x++) {
            int t = get(x, y, z) - 1;
            if (t < 0 || part != null && !part.at(x, y, z)) continue;
            int pick = t;
            double lucky = K.rnd((int) Math.floor(x * size) * 31 + (int) Math.floor(y * size) * 1009, (int) Math.floor(z * size));
            if (lucky < 0.13) pick = t == BRICKS ? CRACKED : t == TILES ? CRACKED_TILES : t == BLACK ? BLACK_CRACKED : t;
            if (t >= OWN) g.paint(ownTile, colors[t - OWN], owns[t - OWN], metals[t - OWN]);
            else g.paint(pick, t == COPPER && hot > 0 ? hotTint : tint, t == COPPER ? hot : own(t), metal(t));
            for (int f = 0; f < 6; f++) {
                int ax = f >> 1, dir = (f & 1) * 2 - 1, nx = ax == 0 ? dir : 0, ny = ax == 1 ? dir : 0, nz = ax == 2 ? dir : 0;
                int there = get(x + nx, y + ny, z + nz);
                if (there != 0 || open && y + ny < oy) continue;
                if (inside && (x + nx < ox || y + ny < oy || z + nz < oz || x + nx >= ox + w || y + ny >= oy + h || z + nz >= oz + d)) continue;
                // two directions along the face so that u x v = normal
                int ux, uy, uz, vx, vy, vz;
                if (ax == 0) { ux = 0; uy = 0; uz = -dir; vx = 0; vy = 1; vz = 0; } else if (ax == 1) { ux = 1; uy = 0; uz = 0; vx = 0; vy = 0; vz = -dir; } else { ux = dir; uy = 0; uz = 0; vx = 0; vy = 1; vz = 0; }
                for (int i = 0; i < 4; i++) {
                    int a = i == 1 || i == 2 ? 1 : -1, b = i > 1 ? 1 : -1;
                    double cx = x + 0.5 + (nx + a * ux + b * vx) * 0.5, cy = y + 0.5 + (ny + a * uy + b * vy) * 0.5, cz = z + 0.5 + (nz + a * uz + b * vz) * 0.5;
                    boolean s1 = get(x + nx + a * ux, y + ny + a * uy, z + nz + a * uz) != 0, s2 = get(x + nx + b * vx, y + ny + b * vy, z + nz + b * vz) != 0, c = get(x + nx + a * ux + b * vx, y + ny + a * uy + b * vy, z + nz + a * uz + b * vz) != 0;
                    s[i] = DARK[s1 && s2 ? 0 : 3 - (s1 ? 1 : 0) - (s2 ? 1 : 0) - (c ? 1 : 0)];
                    q[i * 3] = cx * size; q[i * 3 + 1] = cy * size; q[i * 3 + 2] = cz * size;
                    double wu = (ux != 0 ? cx * ux : cz * uz) * size, wv = -(vy != 0 ? cy : cz * vz) * size;
                    uv[i * 2] = wu; uv[i * 2 + 1] = wv;
                }
                int first = s[0] + s[2] < s[1] + s[3] ? 1 : 0;
                for (int k = 0; k < 4; k++) { int i = k + first & 3; g.corner(q[i * 3], q[i * 3 + 1], q[i * 3 + 2], nx, ny, nz, uv[i * 2], uv[i * 2 + 1], s[i]); }
            }
        }
    }
}
