package dev.sadecebar.drills.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The small forge with its smith, own pixel art (textures/forge_scene.png). Everything moves by the clock, so there is nothing
 * to remember between two frames. Works in art pixels: x 0 to {@link #W} from the left, y 0 to {@link #H} from the top of the room;
 * what does not fit is cut off at the top, where there is only wall.
 */
public final class ForgeScene {
    public enum Mood { FORGING, READY, RESTING }

    public static final int W = 68, H = 160;
    /** Head of the smith and the highest point the hammer gets to, both counted from the lower edge. */
    public static final int HEAD_X = 53, HAMMER_TOP = 52;
    private static final Identifier ART = Identifier.fromNamespaceAndPath("sadecebar_drills", "textures/forge_scene.png");
    private static final int FLOOR = 153, FRAME = 52, SMITH_X = 20, SMITH_Y = FLOOR - 3 - FRAME, ITEM_X = 22, ITEM_Y = FLOOR - 29;
    private static final int TOP = 0, SWING = 1, HIT = 2, BOUNCE = 3, HOLD = 4, BLINK = 5, CHEER = 6, SLEEP = 8;

    // three hits, then a short rest with a look at the work. Up slowly, down fast, and the hit stays for a moment: that makes the hammer heavy
    private static final int[] HIT_FRAMES = {HOLD, TOP, SWING, HIT, BOUNCE}, HIT_TIMES = {90, 280, 50, 140, 110};
    private static final int ONE_HIT = 670, DOWN = 420, HITS = 3;
    /** One round of work in milliseconds. */
    public static final int ROUND = 3000;
    private static final int[] SPARKS = {0xFFFFFBE8, 0xFFFFE98A, 0xFFFFB52E, 0xFFF2761B, 0xFF9C2E1C};
    private static final int[] FLICKER = {200, 255, 215, 240, 180, 235, 205, 250, 190};
    private static final int[] TWINKLE_X = {20, 39, 34}, TWINKLE_Y = {25, 27, 17};

    private ForgeScene() {}

    private static void art(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) { art(g, x, y, u, v, w, h, 255); }
    private static void art(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int alpha) {
        g.blit(RenderPipelines.GUI_TEXTURED, ART, x, y, (float) u, (float) v, w, h, w, h, 512, 256, alpha << 24 | 0xFFFFFF);
    }

    /** An anvil in one dark color, for a free slot. 12x8 GUI pixels. */
    public static void smallAnvil(GuiGraphicsExtractor g, int x, int y) { art(g, x, y, 280, 136, 12, 8); }

    /** Picture of the smith while he works, t = milliseconds inside a {@link #ROUND}. */
    static int working(long t) {
        if (t >= HITS * ONE_HIT) return t >= 2500 && t < 2620 ? BLINK : HOLD;
        t %= ONE_HIT;
        for (int i = 0; ; i++) { if (t < HIT_TIMES[i]) return HIT_FRAMES[i]; t -= HIT_TIMES[i]; }
    }

    /** Draws it into this area of the GUI. scale = GUI pixels per art pixel, always a whole number. now = milliseconds. */
    public static void draw(GuiGraphicsExtractor g, int x, int y, int h, int scale, Mood mood, ItemStack item, long now) {
        g.enableScissor(x, y, x + W * scale, y + h);
        g.pose().pushMatrix();
        try {
            g.pose().translate(x, y + h - H * scale);
            g.pose().scale(scale, scale);
            scene(g, mood, item, now, h / scale);
        } finally {
            g.pose().popMatrix();
            g.disableScissor();
        }
    }

    private static void scene(GuiGraphicsExtractor g, Mood mood, ItemStack item, long now, int rows) {
        boolean rest = mood == Mood.RESTING;
        art(g, 0, 0, rest ? W : 0, 0, W, H);
        if (rows >= 98) art(g, 40, H - 74, 216, 120, 26, 14); // the tools on the wall, only where nothing covers them
        if (rows >= 134) art(g, 41, H - 130, 296, 120, 20, 32); // a banner higher up, for a tall room
        smoke(g, now, rest);
        if (rest) art(g, 4, FLOOR - 17, 208 + (int) (now / 700 % 2) * 16, 104, 16, 14);
        else {
            art(g, 0, 83, 144, 120, W, 70, FLICKER[(int) (now / 130 % FLICKER.length)]);
            art(g, 4, FLOOR - 17, 144 + (int) (now / 110 % 4) * 16, 104, 16, 14);
        }
        long t = now % ROUND;
        int frame = switch (mood) {
            case FORGING -> working(t);
            case READY -> CHEER + (t < 2080 ? (int) (t / 260 % 2) : 0); // jumps for joy, with a little break
            case RESTING -> SLEEP + (int) (now / 1300 % 2);
        };
        if (!rest && !item.isEmpty()) g.item(item, ITEM_X, ITEM_Y - (frame == BOUNCE ? 1 : 0)); // it hops after a hit
        art(g, SMITH_X, SMITH_Y, 144 + frame % 7 * FRAME, frame / 7 * FRAME, FRAME, FRAME);
        if (mood == Mood.FORGING) sparks(g, now);
        if (mood == Mood.READY) twinkle(g, now);
        if (rest) snore(g, now);
    }

    private static void smoke(GuiGraphicsExtractor g, long now, boolean little) {
        int n = little ? 1 : 3;
        for (int i = 0; i < n; i++) {
            double p = (now % 4500 / 4500.0 + i / (double) n) % 1;
            int size = (int) (p * 3.99), px = 12 + (int) Math.round(2.4 * Math.sin(p * 7 + i) * p + p * 3), py = FLOOR - 59 - (int) (p * 34);
            art(g, px - 4, py - 4, 216 + size * 9, 136, 9, 9, (int) ((little ? 70 : 105) * (1 - p)));
        }
    }

    private static double random(long seed) { long v = seed * 0x9E3779B97F4A7C15L; v ^= v >>> 29; v *= 0xBF58476D1CE4E5B9L; return (v >>> 40) / (double) (1 << 24); }

    /** They fly up from the anvil at every hit and fall down again. */
    private static void sparks(GuiGraphicsExtractor g, long now) {
        long t = now % ROUND, hit = t / ONE_HIT;
        if (hit > HITS) return;
        long age = t - hit * ONE_HIT - DOWN;
        if (age < 0) { hit--; age += ONE_HIT; } // the last ones of the hit before
        if (hit < 0 || hit >= HITS || age > 520) return;
        int hx = 29, hy = FLOOR - 15;
        if (age < 70) art(g, hx - 3, hy - 3, 266, 136, 7, 7);
        double s = age / 1000.0;
        for (int i = 0; i < 12; i++) {
            long seed = now / ROUND * 97 + hit * 31 + i * 7 + 1;
            double angle = Math.PI * (0.08 + 0.84 * random(seed)), speed = 26 + 40 * random(seed + 1000), life = 240 + 280 * random(seed + 2000);
            if (age > life) continue;
            int px = (int) Math.round(hx + Math.cos(angle) * speed * s), py = (int) Math.round(hy - Math.sin(angle) * speed * s + 75 * s * s);
            if (py < FLOOR + 5) g.fill(px, py, px + 1, py + 1, SPARKS[(int) (age / life * (SPARKS.length - 0.01))]);
        }
    }

    private static void twinkle(GuiGraphicsExtractor g, long now) {
        for (int i = 0; i < 3; i++) {
            long t = (now + i * 430L) % 1290;
            if (t > 480) continue;
            int px = TWINKLE_X[i], py = FLOOR - TWINKLE_Y[i];
            if (t > 120 && t < 360) art(g, px - 3, py - 3, 266, 136, 7, 7); else art(g, px - 1, py - 1, 274, 136, 3, 3);
        }
    }

    private static void snore(GuiGraphicsExtractor g, long now) {
        for (int i = 0; i < 2; i++) {
            double p = (now % 3600 / 3600.0 + i * 0.5) % 1;
            int px = 57 + (int) Math.round(p * 5 + Math.sin(p * 9)), py = FLOOR - 40 - (int) (p * 18), alpha = (int) (255 * Math.min(1, Math.min(p * 6, (1 - p) * 2.5)));
            if (p < 0.35) art(g, px, py, 261, 136, 3, 3, alpha); else art(g, px, py, 256, 136, 4, 4, alpha);
        }
    }
}
