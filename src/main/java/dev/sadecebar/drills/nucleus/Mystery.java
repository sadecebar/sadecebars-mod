package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.nucleus.scene.Rattle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The "???": three big letters made of blocks, turning like the items beside them, that shake harder and harder, fill with light and burst.
 * Up to that moment they are the same for every item to the last point: nothing in here is told what is inside.
 */
final class Mystery {
    private Mystery() {}
    /** seconds: here it opens */
    static final double OPEN = Rattle.LONG;
    /** the three letters in their own large pixels, and how many of these fit into the height that is free for it */
    static final int WIDE = 17, HIGH = 7;
    static final double FIT = 18;
    private static final int[] SIGN = {0b01110, 0b10001, 0b00001, 0b00010, 0b00100, 0b00000, 0b00100};
    private static final int[][] DOTS; // column and row of every point of the three letters
    static {
        List<int[]> l = new ArrayList<>();
        for (int k = 0; k < 3; k++) for (int y = 0; y < HIGH; y++) for (int x = 0; x < 5; x++) if ((SIGN[y] >> 4 - x & 1) != 0) l.add(new int[]{k * 6 + x, y});
        DOTS = l.toArray(int[][]::new);
    }

    private static double cut(double x) { return Math.max(0, Math.min(1, x)); }
    private static double soft(double x) { x = cut(x); return x * x * (3 - 2 * x); }
    private static int argb(double a, int rgb) { return (int) Math.round(cut(a) * 255) << 24 | rgb & 0xFFFFFF; }

    /** A box in parts of a pixel: the matrix may be turned and made larger. */
    private static void box(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int argb) {
        if ((argb >>> 24) < 2) return;
        g.pose().pushMatrix(); g.pose().scale(1 / 32f, 1 / 32f);
        try { g.fill((int) Math.round(x0 * 32), (int) Math.round(y0 * 32), (int) Math.round(x1 * 32), (int) Math.round(y1 * 32), argb); } finally { g.pose().popMatrix(); }
    }
    private static void stroke(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, double wide, int argb) {
        double l = Math.hypot(x1 - x0, y1 - y0); if (l < 0.01) return;
        g.pose().pushMatrix(); g.pose().translate((float) x0, (float) y0); g.pose().rotate((float) Math.atan2(y1 - y0, x1 - x0));
        try { box(g, -wide * 0.3, -wide / 2, l + wide * 0.3, wide / 2, argb); } finally { g.pose().popMatrix(); }
    }

    // ---- the letters are blocks in the same picture as the items: the same camera, the same light, the same shadow

    private static final net.minecraft.resources.Identifier WHITE = net.minecraft.resources.Identifier.fromNamespaceAndPath("sadecebar_drills", "loot_white");
    private static final float THICK = 2.4f;
    private static final Vector3f KEY = new Vector3f(-0.30f, 0.62f, 0.73f).normalize();
    private static double now, spin, lit;
    private static final LootModel LETTERS = LootModel.of(Mystery::letters, WIDE);

    static void makeWhite(net.minecraft.client.Minecraft mc) {
        var n = new com.mojang.blaze3d.platform.NativeImage(4, 4, false);
        for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) n.setPixel(x, y, -1);
        mc.getTextureManager().register(WHITE, new net.minecraft.client.renderer.texture.DynamicTexture(() -> "Sadecebar's Mod white", n));
    }
    private static net.minecraft.client.renderer.rendertype.RenderType paint() { return net.minecraft.client.renderer.rendertype.RenderTypes.entitySolid(WHITE); }

    private static void letters(PoseStack p, SubmitNodeCollector to) {
        double q = Math.min(now, OPEN);
        float light = (float) lit;
        for (int k = 0; k < 3; k++) {
            int n = k;
            p.pushPose();
            p.translate((k - 1) * 6f, 0, 0);
            // every letter turns like the items do; when it is about to open all of it stands still
            p.mulPose(new Quaternionf().rotationX((float) Math.toRadians(12 + 3 * Math.sin(q * 0.9 + k * 0.5))).rotateY((float) Math.toRadians(-27 + 11 * Math.sin(q * 1.25 + k * 0.45) - spin)));
            to.submitCustomGeometry(p, paint(), (pose, v) -> {
                for (int[] d : DOTS) if (d[0] / 6 == n) {
                    int x = d[0] % 6, y = d[1];
                    block(pose, v, x - 2.5f, 2.5f - y, -THICK / 2, 1, 1, THICK, tint(n, x, y, light), light, full(x - 1, y) ? 0 : 1, full(x + 1, y) ? 0 : 1, full(x, y + 1) ? 0 : 1, full(x, y - 1) ? 0 : 1);
                }
            });
            p.popPose();
        }
    }
    private static boolean full(int x, int y) { return x >= 0 && x < 5 && y >= 0 && y < HIGH && (SIGN[y] >> 4 - x & 1) != 0; }
    /** White above, a little violet below, every point a bit different like on the pictures of the items. */
    private static int tint(int letter, int x, int y, double light) {
        double k = y / 6.0 * 0.85 + 0.30 * (LootLayout.rnd(letter * 40 + y * 5 + x, 51) - 0.5);
        return LootShow.mix(LootShow.mix(0xFCFAFF, 0xB4A9CC, cut(k)), 0xFFFFFF, light);
    }
    /** One block from its corner. The four numbers at the end: is its left, right, lower, upper side seen. light 0..1 = it shines by itself, then the side it is seen from does not matter any more. */
    private static void block(PoseStack.Pose pose, VertexConsumer v, float x, float y, float z, float w, float h, float d, int rgb, float light, int left, int right, int low, int up) {
        float a = x + w, b = y + h, c = z + d;
        side(pose, v, rgb, light, 0, 0, 1, x, y, c, a, y, c, a, b, c, x, b, c);
        side(pose, v, rgb, light, 0, 0, -1, a, y, z, x, y, z, x, b, z, a, b, z);
        if (left > 0) side(pose, v, rgb, light, -1, 0, 0, x, y, z, x, y, c, x, b, c, x, b, z);
        if (right > 0) side(pose, v, rgb, light, 1, 0, 0, a, y, c, a, y, z, a, b, z, a, b, c);
        if (low > 0) side(pose, v, rgb, light, 0, -1, 0, x, y, z, a, y, z, a, y, c, x, y, c);
        if (up > 0) side(pose, v, rgb, light, 0, 1, 0, x, b, c, a, b, c, a, b, z, x, b, z);
    }
    private static void side(PoseStack.Pose pose, VertexConsumer v, int rgb, float light, float nx, float ny, float nz, float... at) {
        Vector3f n = pose.transformNormal(nx, ny, nz, new Vector3f()).lerp(KEY, light * 0.8f).normalize();
        rgb = LootShow.mix(rgb, 0x2A2140, (Math.abs(nx) * 0.24 + (ny < 0 ? 0.32 : 0)) * (1 - light)); // the sides a bit darker, as on the items
        for (int i = 0; i < 12; i += 3) v.addVertex(pose, at[i], at[i + 1], at[i + 2]).setColor(0xFF000000 | rgb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(n.x, n.y, n.z);
    }

    /** The three letters on a wheel that still turns. big = how much of their size, tilt = degrees. */
    static void roll(List<LootPicture.Thing> things, double x, double y, double high, double q, double big, double tilt) {
        now = Math.max(0, q); spin = 0; lit = 0;
        things.add(new LootPicture.Thing(LETTERS, x, y, high / FIT * WIDE * big, 0, tilt, 0));
    }

    /** x, y = middle and high = height, in screen pixels. q = seconds since the drops came, big = how far it has grown (in = the same, for its first turn), alpha = how much of it is there. */
    static void draw(GuiGraphicsExtractor g, List<LootPicture.Thing> things, double x, double y, double high, double q, double big, double in, double alpha) {
        double hit = Rattle.knock(q), open = Rattle.cracks(q), flick = q >= OPEN ? 1 : 0.88 + 0.12 * Math.sin(q * 31);
        LootShow.glow(g, x, y, high * 0.72, high * 0.52, 0, alpha * 0.40); // quiet ground, so it can be read on everything
        LootShow.glow(g, x, y, high * (0.62 + 0.20 * open + 0.10 * hit), high * (0.40 + 0.20 * open + 0.10 * hit), 0xFFFFFF, alpha * (0.05 + 0.42 * open * flick + 0.20 * hit));
        now = q; spin = 95 * (1 - cut(in)); lit = cut(0.34 * open * open + 0.20 * hit); // never so bright that the sides cannot be seen any more
        things.add(new LootPicture.Thing(LETTERS, x + Rattle.x(q) * high, y - Rattle.y(q) * high, high / FIT * WIDE * big * (1 + 0.06 * hit), 0, 0, -Rattle.tilt(q)));
    }

    // ---- the blocks the letters were made of fly apart

    private static double apart; private static int paintOf, good;
    private static final LootModel PIECES = LootModel.of(Mystery::pieces, WIDE);
    private static void pieces(PoseStack p, SubmitNodeCollector to) {
        double q = apart; int color = paintOf, effect = good;
        for (int i = 0; i < DOTS.length; i++) {
            double px = DOTS[i][0] + 0.5 - WIDE / 2.0, py = HIGH / 2.0 - DOTS[i][1] - 0.5, a = Math.atan2(py * 1.6, px + 0.01) + (LootLayout.rnd(i, 34) - 0.5) * 0.9;
            double far = (9 + 11 * LootLayout.rnd(i, 35) + 2.5 * effect) * (1 - Math.exp(-q / 0.16)), size = (1 - soft((q - 0.30) / 0.55)) * (1.15 + 0.25 * LootLayout.rnd(i, 33));
            if (size < 0.03) continue;
            p.pushPose();
            p.translate((float) (px + Math.cos(a) * far), (float) (py + Math.sin(a) * far * 0.8 - 16 * q * q), (float) ((LootLayout.rnd(i, 32) - 0.2) * far * 0.9));
            p.mulPose(new Quaternionf().rotationXYZ((float) ((LootLayout.rnd(i, 36) - 0.5) * 22 * q), (float) ((LootLayout.rnd(i, 37) - 0.5) * 22 * q - 0.5), (float) ((LootLayout.rnd(i, 38) - 0.5) * 14 * q)));
            p.scale((float) size, (float) size, (float) size);
            int c = LootShow.mix(0xFFFFFF, color, soft(q / 0.35) * 0.75); float light = (float) Math.exp(-q / 0.25);
            to.submitCustomGeometry(p, paint(), (pose, v) -> block(pose, v, -0.5f, -0.5f, -0.5f, 1, 1, 1, c, light, 1, 1, 1, 1));
            p.popPose();
        }
    }
    /** q = seconds since it broke */
    static void pieces(List<LootPicture.Thing> things, double x, double y, double high, double q, int effect, int color) {
        if (q > 0.9) return;
        apart = q; paintOf = color; good = effect;
        things.add(new LootPicture.Thing(PIECES, x, y, high / FIT * WIDE, 0, 0, 0));
    }

    /** What flies away when it breaks. q = seconds since then, effect 0..2 = how good the item is, color = its rarity. Drawn before (back) and after the item. */
    static void burst(GuiGraphicsExtractor g, double x, double y, double high, double q, int effect, int color, double alpha, boolean calm, boolean low, boolean back) {
        double u = high / 26;
        if (back) {
            double flash = Math.exp(-q / 0.10) * (calm ? 0.35 : 1), rest = 0.30 + 0.12 * effect;
            LootShow.glow(g, x, y, high * (1.0 + 0.25 * effect), high * (1.0 + 0.25 * effect), LootShow.mix(color, 0xFFFFFF, 0.1), alpha * (rest + 0.5 * Math.exp(-q / 0.35)));
            LootShow.glow(g, x, y, high * (1.3 + 0.5 * effect) * (0.6 + 1.2 * cut(q / 0.12)), high * (1.3 + 0.5 * effect) * (0.6 + 1.2 * cut(q / 0.12)), 0xFFFFFF, alpha * 0.9 * flash);
            // rays: stay longer the better it is
            int n = effect == 0 ? 0 : effect == 1 ? 10 : 18; double ray = effect == 2 ? 0.55 + 0.45 * Math.exp(-q / 0.5) : Math.exp(-q / 0.55);
            for (int i = 0; i < n; i++) { double a = i * 6.283 / n + 0.25 * (LootLayout.rnd(i, 31) - 0.5) + q * (i % 2 == 0 ? 0.22 : -0.16), len = high * (0.75 + 0.75 * LootLayout.rnd(i, 32)) * (effect == 2 ? 1.25 : 0.95) * (0.4 + 0.6 * soft(q / 0.14)); ray(g, x, y, a, len, high * 0.075, color, alpha * 0.30 * ray * (0.6 + 0.4 * LootLayout.rnd(i, 33))); }
            return;
        }
        // a ring of light
        for (int r = 0; r < (effect == 2 ? 2 : 1); r++) { double k = q - 0.07 * r; if (k < 0 || k > 0.6) continue; double e = 1 - Math.pow(1 - cut(k / 0.5), 3), rad = high * (0.35 + (0.75 + 0.45 * effect) * e), a = (1 - soft(k / 0.5)) * 0.9; int n = low ? 40 : 72; for (int i = 0; i < n; i++) { double b = i * 6.2832 / n, b2 = (i + 1.05) * 6.2832 / n; g.pose().pushMatrix(); g.pose().translate((float) x, (float) y); try { stroke(g, Math.cos(b) * rad, Math.sin(b) * rad, Math.cos(b2) * rad, Math.sin(b2) * rad, u * (0.9 - 0.6 * e), argb(alpha * a, LootShow.mix(color, 0xFFFFFF, 0.35))); } finally { g.pose().popMatrix(); } } }
        int n = (low ? 8 : effect == 0 ? 16 : effect == 1 ? 34 : 64);
        for (int i = 0; i < n; i++) { double life = 0.5 + 0.9 * LootLayout.rnd(i, 37) * (1 + 0.4 * effect); if (q > life) continue; double a = 6.283 * LootLayout.rnd(i, 38), sp = (20 + 60 * LootLayout.rnd(i, 39)) * (1 + 0.35 * effect), drag = (1 - Math.exp(-2.6 * q)) / 2.6, s = u * (0.35 + 0.55 * LootLayout.rnd(i, 40)) * (1 - soft(q / life)); double px = x + Math.cos(a) * sp * drag * u * 1.6, py = y + (Math.sin(a) * sp * drag * 1.6 + 26 * q * q) * u; g.pose().pushMatrix(); g.pose().translate((float) px, (float) py); try { box(g, -s, -s, s, s, argb(alpha * 0.95, i % 3 == 0 ? 0xFFFFFF : LootShow.mix(color, 0xFFFFFF, 0.25))); } finally { g.pose().popMatrix(); } }
    }
    private static void ray(GuiGraphicsExtractor g, double x, double y, double a, double len, double wide, int rgb, double alpha) {
        g.pose().pushMatrix(); g.pose().translate((float) x, (float) y); g.pose().rotate((float) a);
        try { LootShow.glow(g, len * 0.5, 0, len * 0.55, wide, rgb, alpha); } finally { g.pose().popMatrix(); }
    }
}
