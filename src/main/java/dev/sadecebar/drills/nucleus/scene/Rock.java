package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import java.util.ArrayList;
import java.util.List;

/** Blocks of the game in a grid, only the faces that touch air, dark in the corners like in the game. Block 0, 0, 0 lies between 0 and 1 on every side. */
final class Rock {
    interface Fill { /** 0 = air, else the number of the block + 1 */ int at(int x, int y, int z); }
    private final int x0, y0, z0, nx, ny, nz;
    private final byte[] kind;
    private final BlockState[] states;
    private static final Direction[] SIDES = Direction.values();
    /** what is outside of the grid: true = rock, no faces there */
    boolean closed = true;
    Rock(int x0, int y0, int z0, int x1, int y1, int z1, String... blocks) {
        this.x0 = x0; this.y0 = y0; this.z0 = z0; nx = x1 - x0; ny = y1 - y0; nz = z1 - z0; kind = new byte[nx * ny * nz];
        states = new BlockState[blocks.length]; for (int i = 0; i < blocks.length; i++) states[i] = Nest.block("minecraft:" + blocks[i]);
    }
    Rock fill(Fill f) { int i = 0; for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) kind[i++] = (byte) f.at(x + x0, y + y0, z + z0); return this; }
    int at(int x, int y, int z) { x -= x0; y -= y0; z -= z0; return x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz ? closed ? 1 : 0 : kind[(y * nz + z) * nx + x]; }
    private boolean solid(int x, int y, int z) { return at(x, y, z) != 0; }
    private static final double[] DARK = {1, 0.78, 0.58, 0.42};
    /** size = how big a block is, tone = how much the blocks differ in light */
    void draw(Geo g, double size, double tone) {
        BakedQuad[][] known = new BakedQuad[states.length * 6][];
        var models = Minecraft.getInstance().getModelManager().getBlockStateModelSet(); RandomSource dice = RandomSource.create(0); List<BlockStateModelPart> parts = new ArrayList<>();
        g.normals(); g.paint(0, 0xFFFFFFFF, 0, 0);
        for (int y = y0; y < y0 + ny; y++) for (int z = z0; z < z0 + nz; z++) for (int x = x0; x < x0 + nx; x++) {
            int k = at(x, y, z) - 1; if (k < 0) continue;
            for (int s = 0; s < 6; s++) {
                Direction d = SIDES[s]; int dx = d.getStepX(), dy = d.getStepY(), dz = d.getStepZ(); if (solid(x + dx, y + dy, z + dz)) continue;
                BakedQuad[] all = known[k * 6 + s];
                if (all == null) { List<BakedQuad> l = new ArrayList<>(); for (int i = 0; i < 6; i++) { dice.setSeed(i * 7919L + 3); parts.clear(); models.get(states[k]).collectParts(dice, parts); for (BlockStateModelPart p : parts) { l.addAll(p.getQuads(d)); if (!p.getQuads(d).isEmpty()) break; } } known[k * 6 + s] = all = l.toArray(new BakedQuad[0]); }
                if (all.length == 0) continue;
                int h = x * 73 ^ y * 151 ^ z * 283; BakedQuad f = all[Math.floorMod(h, all.length)]; double own = 1 - tone * K.rnd(h, 5);
                for (int c = 0; c < 4; c++) {
                    Vector3fc q = f.position(c); long uv = f.packedUV(c);
                    int ax = q.x() > 0.5f ? 1 : -1, ay = q.y() > 0.5f ? 1 : -1, az = q.z() > 0.5f ? 1 : -1; boolean a, b, e;
                    if (dx != 0) { a = solid(x + dx, y + ay, z); b = solid(x + dx, y, z + az); e = solid(x + dx, y + ay, z + az); }
                    else if (dy != 0) { a = solid(x + ax, y + dy, z); b = solid(x, y + dy, z + az); e = solid(x + ax, y + dy, z + az); }
                    else { a = solid(x + ax, y, z + dz); b = solid(x, y + ay, z + dz); e = solid(x + ax, y + ay, z + dz); }
                    int n = a && b ? 3 : (a ? 1 : 0) + (b ? 1 : 0) + (e ? 1 : 0);
                    g.corner((x + q.x()) * size, (y + q.y()) * size, (z + q.z()) * size, dx, dy, dz, UVPair.unpackU(uv), UVPair.unpackV(uv), DARK[n] * own);
                }
            }
        }
    }
}
