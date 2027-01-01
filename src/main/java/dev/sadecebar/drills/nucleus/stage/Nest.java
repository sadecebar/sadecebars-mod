package dev.sadecebar.drills.nucleus.stage;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.InflaterInputStream;

/**
 * The Dragon's Nest of the scene. It was built once and is always the same for everybody: which blocks stand where, and the finished light on every corner, come from the file nest.bin of the mod.
 * Only the pictures of the blocks come from the game. Own work (made by nest.py), nothing of the map of a server is in it, and nothing of the world around the player is read.
 * The middle of the altar is 0, 0, 0 (a block covers half a meter to every side of its number). One comes to it from +z, up the steps.
 */
public final class Nest {
    /** One frame of the altar: its middle at the bottom, and how it is turned (degrees). */
    public record Frame(double x, double y, double z, double turn) {}
    /** where the egg stands, where the glass over the altar begins, how far the ground lies below the altar */
    public static final double EGG = 1, BEAM = 9, LOW = -4;
    public final List<Frame> frames = new ArrayList<>();
    /** the tops of the black needles, and the crystals of purple glass (x, y, z, size) */
    public final List<Vector3f> spires = new ArrayList<>();
    public final List<float[]> crystals = new ArrayList<>();
    public final BlockState frame = Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(EndPortalFrameBlock.HAS_EYE, true);

    private final BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
    private final BlockState[] kinds;
    private final int r, low, count, shapes;
    private final int[] faces = new int[3];
    private final byte[] x, y, z, kind, side, dark, light;
    private final byte[] sx, sy, sz, sk, sl;

    /** Slow, on any thread. */
    public Nest() {
        byte[] all;
        try (InputStream in = Nest.class.getResourceAsStream("/assets/sadecebar_drills/scene/nest.bin")) { all = new InflaterInputStream(in).readAllBytes(); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
        JsonObject head = JsonParser.parseString(new String(take(b, b.getInt()), StandardCharsets.UTF_8)).getAsJsonObject();
        r = head.get("r").getAsInt(); low = head.get("low").getAsInt(); shapes = head.get("shapes").getAsInt();
        JsonArray names = head.getAsJsonArray("blocks"), f = head.getAsJsonArray("faces");
        kinds = new BlockState[names.size()];
        for (int i = 0; i < kinds.length; i++) kinds[i] = block(names.get(i).getAsString());
        for (int i = 0; i < 3; i++) faces[i] = f.get(i).getAsInt();
        count = faces[0] + faces[1] + faces[2];
        for (var e : head.getAsJsonArray("frames")) { JsonArray a = e.getAsJsonArray(); frames.add(new Frame(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(), a.get(3).getAsDouble())); }
        frames.sort(java.util.Comparator.comparingDouble(q -> { double a = Math.atan2(q.x, q.z) - 0.2; return a < 0 ? a + 2 * Math.PI : a; })); // from the front around
        for (var e : head.getAsJsonArray("spires")) { JsonArray a = e.getAsJsonArray(); spires.add(new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat())); }
        for (var e : head.getAsJsonArray("crystals")) { JsonArray a = e.getAsJsonArray(); crystals.add(new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat()}); }
        x = take(b, count); y = take(b, count); z = take(b, count); kind = take(b, count); side = take(b, count); dark = take(b, count);
        light = take(b, count * 12);
        for (int c = 0; c < 12; c++) for (int i = 1, o = c * count; i < count; i++) light[o + i] += light[o + i - 1]; // only the difference to the face before is in the file
        sx = take(b, shapes); sy = take(b, shapes); sz = take(b, shapes); sk = take(b, shapes); sl = take(b, shapes * 24);
    }
    static byte[] take(ByteBuffer b, int n) { byte[] a = new byte[n]; b.get(a); return a; }
    public static BlockState block(String s) {
        int i = s.indexOf('[');
        BlockState b = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(i < 0 ? s : s.substring(0, i))).defaultBlockState();
        if (i > 0) for (String p : s.substring(i + 1, s.length() - 1).split(",")) { String[] q = p.split("="); var k = b.getBlock().getStateDefinition().getProperty(q[0]); if (k != null) b = with(b, k, q[1]); }
        return b;
    }
    private static <T extends Comparable<T>> BlockState with(BlockState b, net.minecraft.world.level.block.state.properties.Property<T> p, String v) { return p.getValue(v).map(q -> b.setValue(p, q)).orElse(b); }

    /** The picture with all blocks, and how it is read: sharp from near, smaller copies far away. */
    public static GpuTextureView atlas() { return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getTextureView(); }
    public static GpuSampler sharp() { return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true); }

    /** The height of the way to the altar under the feet: flat, up the steps, flat. */
    public static double way(double z) { return Math.max(LOW, Math.min(-1, -1 - 0.5 * (z - 6.75))); }

    private static final Direction[] SIDES = Direction.values();
    private static final double[] DARK = {1, 0.8, 0.6, 0.4};

    /** part 0 = around the altar (throws shadows), 1 = everything far away, 2 = the glass */
    public void put(Geo g, int part) {
        int from = part == 0 ? 0 : part == 1 ? faces[0] : faces[0] + faces[1];
        BakedQuad[][] known = new BakedQuad[kinds.length * 6][];
        RandomSource dice = RandomSource.create(0);
        List<BlockStateModelPart> parts = new ArrayList<>();
        for (int i = from; i < from + faces[part]; i++) {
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
                int at = (u ? 1 : 0) + (v ? 2 : 0), o = 3 * at;
                int red = light[o * count + i] & 255, green = light[(o + 1) * count + i] & 255, blue = light[(o + 2) * count + i] & 255;
                double shade = DARK[dark[i] >> 2 * at & 3];
                if (part == 2) g.raw(bx - 0.5f + q.x(), by + q.y(), bz - 0.5f + q.z(), d.getStepX(), d.getStepY(), d.getStepZ(), UVPair.unpackU(uv), UVPair.unpackV(uv), 0xFFFFFFFF, (byte) 7, (byte) 0, (byte) 0, (byte) Math.round(255 * Math.min(1, 0.35 + Math.max(red, Math.max(green, blue)) / 200.0)));
                else g.raw(bx - 0.5f + q.x(), by + q.y(), bz - 0.5f + q.z(), d.getStepX(), d.getStepY(), d.getStepZ(), UVPair.unpackU(uv), UVPair.unpackV(uv), 0xFF000000 | red << 16 | green << 8 | blue, (byte) 8, (byte) 0, (byte) 0, (byte) Math.round(255 * shade));
            }
        }
        if (part == 0) for (int i = 0; i < shapes; i++) shape(g, i);
    }
    /** slabs, rods: all their faces, the light between the eight corners of the block */
    private void shape(Geo g, int i) {
        int bx = (sx[i] & 255) - r, by = (sy[i] & 255) + low, bz = (sz[i] & 255) - r;
        BlockState b = kinds[sk[i]];
        List<BlockStateModelPart> parts = new ArrayList<>();
        models.get(b).collectParts(RandomSource.create(42), parts);
        double own = b.getLightEmission() / 15.0;
        for (BlockStateModelPart p : parts) for (int s = 0; s <= 6; s++) for (BakedQuad f : p.getQuads(s == 6 ? null : SIDES[s])) {
            Direction d = f.direction();
            double way = d == Direction.UP ? 1 : d == Direction.DOWN ? 0.55 : d.getAxis() == Direction.Axis.Z ? 0.84 : 0.70;
            for (int c = 0; c < 4; c++) {
                Vector3fc q = f.position(c); long uv = f.packedUV(c); int rgb = 0;
                for (int k = 0; k < 3; k++) {
                    double v = 0;
                    for (int e = 0; e < 8; e++) v += ((e & 1) != 0 ? q.x() : 1 - q.x()) * ((e & 2) != 0 ? q.y() : 1 - q.y()) * ((e & 4) != 0 ? q.z() : 1 - q.z()) * (sl[i * 24 + e * 3 + k] & 255);
                    rgb = rgb << 8 | (int) Math.max(0, Math.min(255, Math.round(v * Math.sqrt(way))));
                }
                g.raw(bx - 0.5f + q.x(), by + q.y(), bz - 0.5f + q.z(), d.getStepX(), d.getStepY(), d.getStepZ(), UVPair.unpackU(uv), UVPair.unpackV(uv), 0xFF000000 | rgb, (byte) 8, (byte) Math.round(255 * 0.055 * own), (byte) 0, (byte) 255);
            }
        }
    }

    /** The model of a block, its lower corner at 0 of the matrix of g. only = part of the name of the picture, or null; not = leave these out. */
    public static void model(Geo g, BlockState b, String only, String not, double own, double shade) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(b).collectParts(RandomSource.create(42), parts);
        g.normals();
        Vector3f n = new Vector3f(), e1 = new Vector3f(), e2 = new Vector3f();
        for (BlockStateModelPart p : parts) for (int s = 0; s <= 6; s++) for (BakedQuad f : p.getQuads(s == 6 ? null : SIDES[s])) {
            String name = f.materialInfo().sprite().contents().name().getPath();
            if (only != null && !name.contains(only) || not != null && name.contains(not)) continue;
            Vector3fc a = f.position(0), c = f.position(1), e = f.position(2);
            e1.set(c).sub(a); e2.set(e).sub(a); e1.cross(e2, n); if (n.lengthSquared() > 0) n.normalize();
            for (int i = 0; i < 4; i++) {
                Vector3fc q = f.position(i); long uv = f.packedUV(i);
                int tile = g.tile; float o = g.own, m = g.metal; g.tile = 0; g.own = (float) own; g.metal = 0;
                g.corner(q.x(), q.y(), q.z(), n.x, n.y, n.z, UVPair.unpackU(uv), UVPair.unpackV(uv), shade);
                g.tile = tile; g.own = o; g.metal = m;
            }
        }
    }

    /** The sky of the End around everything, with the picture of the game: six walls, the picture sixteen times on each. */
    public static void sky(Geo g, double size, int rgb, double own) {
        g.clear().paint(9, 0xFF000000 | rgb, own, 0);
        for (int i = 0; i < 6; i++) {
            g.push(); if (i < 4) g.turn(0, 90 * i, 0); else g.turn(i == 4 ? 90 : -90, 0, 0);
            double[][] c = {{-1, -1, 0, 0}, {1, -1, 16, 0}, {1, 1, 16, 16}, {-1, 1, 0, 16}};
            for (double[] q : c) g.corner(q[0] * size, q[1] * size, -size, 0, 0, 1, q[2], q[3], 1);
            g.pop();
        }
    }
}
