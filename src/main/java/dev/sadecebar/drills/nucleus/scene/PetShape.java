package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The Ender Dragon pet as it floats beside you in the game: its head with its own picture, pixel by pixel, so it can be a black shape first and then open its eyes.
 * Epic and legendary look the same. The picture comes from the game's texture server; when it is not there in time a plain dark dragon head of my own takes its place.
 */
final class PetShape {
    /** what one side shows, 8 x 8: color and if it shines. Sides: 0 front, 1 back, 2 right (-x), 3 left (+x), 4 top, 5 bottom */
    private final int[][][] color = new int[2][6][64];
    private final boolean[][] shine = new boolean[6][64];
    private static final int[][] AT = {{8, 8}, {24, 8}, {0, 8}, {16, 8}, {8, 0}, {16, 0}};
    private CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> face;
    private boolean real, plain;

    PetShape(ItemStack pet) {
        var who = pet.get(DataComponents.PROFILE);
        if (who != null) try { face = Minecraft.getInstance().playerSkinRenderCache().lookup(who); } catch (RuntimeException ignored) { }
    }
    /** true = the real picture is there */
    boolean ready() {
        if (real || plain) return real;
        try {
            if (face == null || !face.isDone() || face.isCompletedExceptionally()) return false;
            var body = face.join().map(f -> f.playerSkin().body()).orElse(null);
            if (!(body instanceof ClientAsset.DownloadedTexture)) return false;
            if (Minecraft.getInstance().getTextureManager().getTexture(body.texturePath()) instanceof DynamicTexture t && t.getPixels() != null) { read(t.getPixels()); real = true; }
        } catch (RuntimeException ignored) { }
        return real;
    }
    /** From now on it stays as it is. */
    void decide() { if (!ready() && !plain) { plain = true; own(); } }

    private void read(NativeImage im) {
        if (im.getWidth() < 64 || im.getHeight() < 16) throw new IllegalStateException();
        for (int l = 0; l < 2; l++) for (int s = 0; s < 6; s++) for (int i = 0; i < 64; i++) color[l][s][i] = im.getPixel(AT[s][0] + 32 * l + i % 8, AT[s][1] + i / 8);
        for (int s = 0; s < 6; s++) for (int i = 0; i < 64; i++) { int c = color[0][s][i], r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255; shine[s][i] = r > 85 && b > 85 && g < 0.72 * Math.min(r, b); }
    }
    /** A dark head with eyes and an open mouth, drawn by me. */
    private void own() {
        String[] front = {"........", ".#....#.", ".##..##.", "........", "#.#..#.#", "########", ".######.", "........"}, side = {"........", "........", ".....##.", "....##..", "........", "......##", ".....###", "........"};
        for (int s = 0; s < 6; s++) for (int i = 0; i < 64; i++) {
            color[1][s][i] = 0; int x = i % 8, y = i / 8, n = 24 + (int) (14 * K.rnd(i + 70 * s, 61)); color[0][s][i] = 0xFF000000 | n << 16 | n - 4 << 8 | n + 4;
            boolean on = s == 0 ? front[y].charAt(x) == '#' : s == 2 ? side[y].charAt(x) == '#' : s == 3 && side[y].charAt(7 - x) == '#';
            if (on) { shine[s][i] = true; color[0][s][i] = y > 3 ? 0xFFE04CD8 : 0xFFF07CF0; }
        }
    }

    /**
     * The matrix of g is used: the middle of the head at 0, it looks to +z, one block wide.
     * light 0 = a black shape, 1 = as it is. open 0..1 = how far the eyes and the mouth are open, burn = how strong they shine. gold 0..1 = from purple to gold.
     */
    void draw(Geo g, double light, double open, double burn, double gold) {
        g.normals();
        double h = 0.5, p = 1 / 8.0;
        int dark = g.color;
        for (int s = 0; s < 6; s++) for (int i = 0; i < 64; i++) {
            int x = i % 8, y = i / 8; double k = 0, own = 0; int c = color[0][s][i];
            if (shine[s][i]) {
                double lum = ((c >> 16 & 255) * 0.45 + (c >> 8 & 255) * 0.25 + (c & 255) * 0.30) / 255; // the bright middle opens first
                k = K.soft((open * 1.35 - (1 - lum) * 0.75) / 0.35);
                int warm = K.mixColor(0xC85A00, 0xFFE9A0, K.cut(lum * 1.35 - 0.2)); if (gold > 0) c = K.mixColor(c, warm, gold);
                own = k * burn * (0.35 + 0.9 * lum);
            }
            int shade = K.mixColor(0, c, shine[s][i] ? Math.max(light * k, k) : light);
            g.paint(0, 0xFF000000 | shade, own, 0);
            side(g, s, -h + x * p, h - (y + 1) * p, h, p);
        }
        for (int s = 0; s < 6; s++) for (int i = 0; i < 64; i++) { // horns, teeth and scales lie on top, as thick as in the game
            int c = color[1][s][i]; if ((c >>> 24) < 128) continue;
            g.paint(0, 0xFF000000 | K.mixColor(0, c, light), 0, 0); plate(g, s, -h + (i % 8) * p, h - (i / 8 + 1) * p, h, p);
        }
        g.color = dark;
    }
    /** x to the right and y up as you see it when you look at the side */
    private static double[] put(int s, double x, double y, double d) {
        return switch (s) { case 0 -> new double[]{x, y, d}; case 1 -> new double[]{-x, y, -d}; case 2 -> new double[]{-d, y, x}; case 3 -> new double[]{d, y, -x}; case 4 -> new double[]{x, d, -y}; default -> new double[]{x, -d, y}; };
    }
    private static void side(Geo g, int s, double x, double y, double d, double p) { g.face(put(s, x, y, d), put(s, x + p, y, d), put(s, x + p, y + p, d), put(s, x, y + p, d)); }
    private static void plate(Geo g, int s, double x, double y, double h, double p) {
        double t = 0.25 / 8, k = (h + t) / h, x0 = x * k, y0 = y * k, x1 = (x + p) * k, y1 = (y + p) * k, d = h + t;
        double[] a = put(s, x0, y0, d), b = put(s, x1, y0, d), c = put(s, x1, y1, d), e = put(s, x0, y1, d), a0 = put(s, x0, y0, h), b0 = put(s, x1, y0, h), c0 = put(s, x1, y1, h), e0 = put(s, x0, y1, h);
        g.face(a, b, c, e); g.face(a0, b0, b, a); g.face(b0, c0, c, b); g.face(c0, e0, e, c); g.face(e0, a0, a, e);
    }
}
