package dev.sadecebar.drills.nucleus.stage;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.InflaterInputStream;

/**
 * The hall of the Vanguard for the scene of the Shattered Locket: a round hall of gray stone with a hole in the middle, and the tunnel of ice that leads to it. Built once (hall.py), the same for everybody;
 * own work, nothing of the map of a server is in it, and nothing of the world around the player is read.
 * The hole is at 0, 0, the floor at y = 0, one comes from +z. Every corner has its cold light and knows how much of the light of the gold reaches it: Shot.gold says how far that light has come.
 */
public final class Hall {
    /** where the frozen explorers sit in the tunnel: place and turn; the big pieces of ice: middle and size; points on the veins of gold: place and size */
    public final List<double[]> seats = new ArrayList<>(), ices = new ArrayList<>(), veins = new ArrayList<>();
    private final BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
    private final BlockState[] kinds;
    private final boolean[] vein, ice;
    private final int r, low, count, shapes;
    private final byte[] x, y, z, kind, side, dark, light, sx, sy, sz, sk, sl;
    private static final Direction[] SIDES = Direction.values();
    private static final double[] DARK = {1, 0.78, 0.56, 0.36};

    /** Slow, on any thread. */
    public Hall() {
        byte[] all;
        try (InputStream in = Hall.class.getResourceAsStream("/assets/sadecebar_drills/scene/hall.bin")) { all = new InflaterInputStream(in).readAllBytes(); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
        JsonObject head = JsonParser.parseString(new String(Nest.take(b, b.getInt()), StandardCharsets.UTF_8)).getAsJsonObject();
        r = head.get("r").getAsInt(); low = head.get("low").getAsInt(); shapes = head.get("shapes").getAsInt(); count = head.get("faces").getAsInt();
        JsonArray names = head.getAsJsonArray("blocks");
        kinds = new BlockState[names.size()]; vein = new boolean[names.size()]; ice = new boolean[names.size()];
        for (int i = 0; i < kinds.length; i++) kinds[i] = Nest.block(names.get(i).getAsString());
        for (var e : head.getAsJsonArray("veins")) vein[e.getAsInt()] = true;
        for (var e : head.getAsJsonArray("ice")) ice[e.getAsInt()] = true;
        read(head, "seats", seats); read(head, "ices", ices); read(head, "gold", veins);
        x = Nest.take(b, count); y = Nest.take(b, count); z = Nest.take(b, count); kind = Nest.take(b, count); side = Nest.take(b, count); dark = Nest.take(b, count);
        light = Nest.take(b, count * 16);
        for (int c = 0; c < 16; c++) for (int i = 1, o = c * count; i < count; i++) light[o + i] += light[o + i - 1]; // only the difference to the face before is in the file
        sx = Nest.take(b, shapes); sy = Nest.take(b, shapes); sz = Nest.take(b, shapes); sk = Nest.take(b, shapes); sl = Nest.take(b, shapes * 32);
    }
    private static void read(JsonObject o, String name, List<double[]> to) { for (var e : o.getAsJsonArray(name)) { JsonArray a = e.getAsJsonArray(); double[] d = new double[a.size()]; for (int i = 0; i < d.length; i++) d[i] = a.get(i).getAsDouble(); to.add(d); } }

    public void put(Geo g) {
        BakedQuad[][] known = new BakedQuad[kinds.length * 6][];
        RandomSource dice = RandomSource.create(0);
        List<BlockStateModelPart> parts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int k = kind[i], bx = (x[i] & 255) - r, by = (y[i] & 255) + low, bz = (z[i] & 255) - r;
            Direction d = SIDES[side[i]];
            BakedQuad[] all = known[k * 6 + side[i]];
            if (all == null) { // some blocks have a few looks, for example turned ones
                List<BakedQuad> l = new ArrayList<>();
                for (int s = 0; s < 8; s++) { dice.setSeed(s * 7919L + 3); parts.clear(); models.get(kinds[k]).collectParts(dice, parts); for (BlockStateModelPart p : parts) { l.addAll(p.getQuads(d)); if (!p.getQuads(d).isEmpty()) break; } }
                known[k * 6 + side[i]] = all = l.toArray(new BakedQuad[0]);
            }
            if (all.length == 0) continue;
            BakedQuad f = all[Math.floorMod(bx * 73 ^ by * 151 ^ bz * 283, all.length)];
            for (int c = 0; c < 4; c++) {
                Vector3fc q = f.position(c); long uv = f.packedUV(c);
                boolean u = (d.getAxis() == Direction.Axis.X ? q.z() : q.x()) > 0.5f, v = (d.getAxis() == Direction.Axis.Y ? q.z() : q.y()) > 0.5f;
                int at = (u ? 1 : 0) + (v ? 2 : 0), rgb = 0;
                for (int j = 0; j < 4; j++) rgb |= (light[(4 * at + j) * count + i] & 255) << (j == 3 ? 24 : 16 - 8 * j);
                g.raw(bx - 0.5f + q.x(), by + q.y(), bz - 0.5f + q.z(), d.getStepX(), d.getStepY(), d.getStepZ(), UVPair.unpackU(uv), UVPair.unpackV(uv), rgb, (byte) 6, (byte) (ice[k] ? 255 : 0), (byte) (vein[k] ? 255 : 0), (byte) Math.round(255 * DARK[dark[i] >> 2 * at & 3]));
            }
        }
        for (int i = 0; i < shapes; i++) shape(g, i);
    }
    /** snow, slabs: all their faces, the light between the eight corners of the block */
    private void shape(Geo g, int i) {
        int bx = (sx[i] & 255) - r, by = (sy[i] & 255) + low, bz = (sz[i] & 255) - r;
        List<BlockStateModelPart> parts = new ArrayList<>();
        models.get(kinds[sk[i]]).collectParts(RandomSource.create(42), parts);
        for (BlockStateModelPart p : parts) for (int s = 0; s <= 6; s++) for (BakedQuad f : p.getQuads(s == 6 ? null : SIDES[s])) {
            Direction d = f.direction();
            if (d == Direction.DOWN) continue;
            double way = d == Direction.UP ? 1 : d.getAxis() == Direction.Axis.Z ? 0.84 : 0.70;
            for (int c = 0; c < 4; c++) {
                Vector3fc q = f.position(c); long uv = f.packedUV(c); int rgb = 0;
                for (int k = 0; k < 4; k++) {
                    double v = 0;
                    for (int e = 0; e < 8; e++) v += ((e & 1) != 0 ? q.x() : 1 - q.x()) * ((e & 2) != 0 ? q.y() : 1 - q.y()) * ((e & 4) != 0 ? q.z() : 1 - q.z()) * (sl[i * 32 + e * 4 + k] & 255);
                    rgb |= (int) Math.max(0, Math.min(255, Math.round(v * Math.sqrt(way)))) << (k == 3 ? 24 : 16 - 8 * k);
                }
                g.raw(bx - 0.5f + q.x(), by + q.y(), bz - 0.5f + q.z(), d.getStepX(), d.getStepY(), d.getStepZ(), UVPair.unpackU(uv), UVPair.unpackV(uv), rgb, (byte) 6, (byte) 0, (byte) 0, (byte) 255);
            }
        }
    }
}
