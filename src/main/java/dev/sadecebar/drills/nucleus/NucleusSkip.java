package dev.sadecebar.drills.nucleus;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

/**
 * The skip button of the cutscenes. Any new press of a key or mouse button shows it in the lower right corner, holding the skip key fills it, and when it is full the cutscene is skipped.
 * It only listens: every key does in the game what it always does.
 */
public final class NucleusSkip {
    private NucleusSkip() {}

    private static final double STAYS = 2.5, HOLD = 0.8, BACK = 0.35, IN = 0.1, OUT = 0.35; // seconds
    private static final int H = 17, EDGE = 3, FULL = 0xFF8A4A00, FULL_LINE = 0xFFFFA820; // dark enough for the white words on it

    static KeyMapping key; // null when the game did not take it
    private static boolean holding, full, hit;
    private static double fill, seen, left;
    private static long last;

    /** A cutscene begins. What is held down already does not count. */
    static void begin() { holding = full = hit = false; fill = seen = left = 0; last = System.nanoTime(); }

    // ---- from the mixins, before the game handles the press

    public static void key(KeyEvent e) { if (counts()) press(key != null && key.matches(e)); }
    public static void mouse(int button) { if (counts()) press(key != null && key.matches(InputConstants.Type.MOUSE.getOrCreate(button))); }
    /** In a menu or in the chat the keys belong to that. */
    private static boolean counts() { return NucleusShow.inScene() && Minecraft.getInstance().gui.screen() == null; }
    private static void press(boolean skips) { move(); left = STAYS; if (skips) holding = true; }

    /** The player was hurt: they should know that they can get out. With a menu in front it waits until that is closed. */
    static void hurt() { hit = true; }

    /** Every tick. true = the button was held until it was full. */
    static boolean tick(Minecraft mc) {
        if (key != null) while (key.consumeClick()) { } // a press outside of a cutscene means nothing later
        if (!NucleusShow.inScene()) return false;
        if (hit && mc.gui.screen() == null) { hit = false; left = STAYS; }
        move();
        if (!full) return false;
        begin(); // the next cutscene of this run needs a new press
        return true;
    }

    private static void move() {
        long now = System.nanoTime();
        double d = Math.min(0.1, (now - last) / 1e9);
        last = now;
        boolean free = Minecraft.getInstance().gui.screen() == null;
        if (!free) left = 0;
        if (holding && (!free || !key.isDown())) holding = false;
        fill = Math.max(0, Math.min(1, fill + (holding ? d / HOLD : -d / BACK)));
        if (holding) { left = STAYS; if (fill >= 1) full = true; } else left -= d;
        seen = Math.max(0, Math.min(1, seen + (left > 0 ? d / IN : -d / OUT)));
    }

    /** Over the picture of the cutscene, under every menu. */
    public static void draw(GuiGraphicsExtractor g) {
        if (!NucleusShow.inScene()) return;
        try {
            move();
            if (seen < 0.03) return;
            Minecraft mc = Minecraft.getInstance();
            Font f = mc.font;
            boolean none = key == null || key.isUnbound();
            String cap = none ? "" : f.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), 90), text = none ? "No skip key is set" : "Hold to skip";
            int capW = none ? 0 : f.width(cap) + 8, w = 6 + (none ? 0 : capW + 6) + f.width(text) + 7;
            var win = mc.getWindow();
            int p = size(win.getHeight()), W = win.getWidth(), H1 = win.getHeight();
            while (p > 1 && (w + 2 * EDGE) * p > W * 0.6) p--;
            float k = (float) p / win.getGuiScale();
            int x = W / p - EDGE - w, y = H1 / p - EDGE - H;
            g.nextStratum();
            g.pose().pushMatrix();
            g.pose().scale(k, k);
            Ui.box(g, x - 1, y - 1, w + 2, H + 2, see(0xFF050B16), see(0xFF050B16)); // a dark line around it, for bright pictures
            Ui.box(g, x, y, w, H, see(0xFF0A1830), see(Ui.FRAME));
            int full = (int) Math.round((w - 2) * fill);
            if (full > 0) { g.fill(x + 1, y + 1, x + 1 + full, y + H - 2, see(FULL)); g.fill(x + 1, y + H - 2, x + 1 + full, y + H - 1, see(FULL_LINE)); } // it runs behind the key
            int tx = x + 6;
            if (!none) {
                Ui.box(g, tx, y + 2, capW, 13, see(Ui.EDGE), see(0xFF050B16)); // a key: light from above, darker front
                g.fill(tx + 1, y + 3, tx + capW - 1, y + 12, see(Ui.HOVER));
                g.text(f, cap, tx + 4, y + 4, see(0xFFFFFFFF), false);
                tx += capW + 6;
            }
            g.text(f, text, tx, y + 5, see(0xFFFFFFFF), false);
            g.pose().popMatrix();
        } catch (Throwable t) { NucleusChat.problem("drawing the skip button", t); }
    }

    private static int see(int argb) { return (int) Math.round((argb >>> 24) * seen) << 24 | argb & 0xFFFFFF; }

    /** Points of the screen for one point of the button, whatever the GUI scale is. With this size it stays below or beside the titles, the lowest one ends four percent above the edge. */
    static int size(int height) { return Math.max(1, height / 450); }

    /** Only for tests: how much of it can be seen, and how full it is. */
    static double[] look() { return new double[]{seen, fill}; }
}
