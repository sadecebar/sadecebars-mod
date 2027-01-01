package dev.sadecebar.drills.nucleus.stage;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStream;
import java.nio.ByteBuffer;

/** The block pictures of the game (or of the player's resource pack) side by side in one picture, 8 x 8, with smaller copies for far away. */
public final class Tiles implements AutoCloseable {
    public static final String[] NAMES = {"white", "deepslate_bricks", "deepslate_tiles", "cracked_deepslate_bricks", "cracked_deepslate_tiles", "polished_deepslate", "chiseled_deepslate", "cobbled_deepslate",
            "deepslate", "tuff_bricks", "polished_tuff", "chiseled_tuff", "polished_blackstone_bricks", "polished_blackstone", "gilded_blackstone", "gold_block", "raw_gold_block", "iron_block", "netherite_block", "anvil",
            "smooth_basalt", "basalt_side", "obsidian", "magma", "lava_still", "amethyst_block", "blackstone", "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone", "copper_block", "quartz_block_side", "glowstone", "shroomlight",
            "oak_planks", "dark_oak_planks", "stripped_dark_oak_log", "coal_block", "chiseled_tuff_bricks", "heavy_core", "lodestone_side", "stone", "andesite", "calcite", "polished_andesite", "smooth_stone", "tuff", "dripstone_block", "blue_ice", "prismarine",
            "end_stone", "end_stone_bricks", "end_portal_frame_side", "end_portal_frame_top", "dragon_egg", "crying_obsidian", "packed_ice"};
    private static final int SIDE = 8, LEVELS = 5;
    public GpuTexture texture;
    public GpuTextureView view;

    public static int id(String name) { for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i; throw new IllegalArgumentException(name); }

    private int full;
    private final java.util.ArrayDeque<ByteBuffer> ready = new java.util.ArrayDeque<>();
    private int sent;

    /** Reads and shrinks the pictures. Slow, but it can run on any thread. */
    public void read() {
        int best = 16;
        int[][] px = new int[NAMES.length][];
        int[] size = new int[NAMES.length];
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals("white")) { px[i] = new int[]{-1}; size[i] = 1; continue; }
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace("textures/block/" + NAMES[i] + ".png")); NativeImage im = NativeImage.read(in)) {
                int w = im.getWidth(); // moving pictures are stacked, the first one is enough
                px[i] = new int[w * w];
                size[i] = w;
                for (int y = 0; y < w; y++) for (int x = 0; x < w; x++) px[i][y * w + x] = im.getPixel(x, Math.min(y, im.getHeight() - 1));
                if (NAMES[i].equals("amethyst_block")) for (int k = 0; k < px[i].length; k++) { int c = px[i][k], v = Math.min(255, 70 + (int) ((((c >> 16 & 255) * 3 + (c >> 8 & 255) * 5 + (c & 255) * 2) / 10) * 1.05)); px[i][k] = 0xFF000000 | v * 0x10101; } // colorless crystal, every gem gives its own color
                if (NAMES[i].equals("packed_ice")) for (int k = 0; k < px[i].length; k++) { int c = px[i][k]; px[i][k] = 0xFF000000 | K.mixColor(c & 0xFFFFFF, 0xF4FAFF, 0.5); }
                if (NAMES[i].equals("calcite")) for (int k = 0; k < px[i].length; k++) { int c = px[i][k]; px[i][k] = 0xFF000000 | (c >> 16 & 255) * 3 / 4 << 16 | (c >> 8 & 255) * 3 / 4 << 8 | (c & 255) * 3 / 4; }
                best = Math.max(best, Math.min(64, Integer.highestOneBit(w)));
            } catch (Exception e) { px[i] = new int[]{0xFF606060}; size[i] = 1; System.err.println("[sadecebar_drills] stage picture " + NAMES[i] + ": " + e); }
        }
        int full = best * SIDE;
        float[] level = new float[full * full * 4];
        for (int i = 0; i < NAMES.length; i++) for (int y = 0; y < best; y++) for (int x = 0; x < best; x++) {
            int c = px[i][y * size[i] / best * size[i] + x * size[i] / best], o = ((i / SIDE * best + y) * full + i % SIDE * best + x) * 4;
            level[o] = c >> 16 & 255; level[o + 1] = c >> 8 & 255; level[o + 2] = c & 255; level[o + 3] = c >>> 24;
        }
        for (int l = 0, w = full; l < LEVELS; l++, w /= 2) {
            ByteBuffer b = MemoryUtil.memAlloc(w * w * 4);
            for (int i = 0; i < w * w * 4; i++) b.put(i, (byte) Math.round(level[i]));
            ready.add(b);
            float[] next = new float[w / 2 * (w / 2) * 4];
            for (int y = 0; y < w / 2; y++) for (int x = 0; x < w / 2; x++) for (int k = 0; k < 4; k++) next[(y * (w / 2) + x) * 4 + k] = (level[(2 * y * w + 2 * x) * 4 + k] + level[(2 * y * w + 2 * x + 1) * 4 + k] + level[((2 * y + 1) * w + 2 * x) * 4 + k] + level[((2 * y + 1) * w + 2 * x + 1) * 4 + k]) / 4;
            level = next;
        }
        this.full = full;
    }

    /** One step on the render thread, after read(). true = all of it is there. */
    public boolean send() {
        if (texture == null) {
            texture = RenderSystem.getDevice().createTexture("nucleus tiles", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, full, full, 1, LEVELS);
            view = RenderSystem.getDevice().createTextureView(texture);
        }
        ByteBuffer b = ready.poll();
        if (b != null) { int w = full >> sent; RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, b, sent++, 0, 0, 0, w, w); MemoryUtil.memFree(b); }
        return ready.isEmpty();
    }

    @Override public void close() { for (ByteBuffer b : ready) MemoryUtil.memFree(b); ready.clear(); if (view != null) view.close(); if (texture != null) texture.close(); view = null; texture = null; sent = 0; }
    long memory() { return texture == null ? 0 : full * (long) full * 4 * 4 / 3; }
}
