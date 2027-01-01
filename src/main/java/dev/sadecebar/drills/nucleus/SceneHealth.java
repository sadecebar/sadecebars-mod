package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.nucleus.scene.Cinema;
import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The health of the player in the lower left corner while the scene of the Scatha pet covers the screen, as large as the skip button on the other side. */
final class SceneHealth {
    private SceneHealth() {}
    private static final Identifier EMPTY = Identifier.withDefaultNamespace("hud/heart/container"), FULL = Identifier.withDefaultNamespace("hud/heart/full");
    private static final int H = 15, BAR = 62, EDGE = 3;
    /** Only for tests: how much of the bar is filled, -1 = it is not there. */
    static double shown = -1;

    static void draw(GuiGraphicsExtractor g) {
        shown = -1;
        try {
            double see = Cinema.covers();
            Minecraft mc = Minecraft.getInstance();
            if (see < 0.03 || mc.player == null) return;
            double part = Math.max(0, Math.min(1, mc.player.getHealth() / Math.max(1, mc.player.getMaxHealth())));
            shown = part;
            var win = mc.getWindow();
            int p = NucleusSkip.size(win.getHeight()), x = EDGE, y = win.getHeight() / p - EDGE - H, w = 5 + 9 + 4 + BAR + 5, a = (int) Math.round(255 * see) << 24;
            float k = (float) p / win.getGuiScale();
            g.nextStratum();
            g.pose().pushMatrix();
            g.pose().scale(k, k);
            Ui.box(g, x - 1, y - 1, w + 2, H + 2, a | 0x050B16, a | 0x050B16);
            Ui.box(g, x, y, w, H, a | 0x0A1830, a | Ui.FRAME & 0xFFFFFF);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, EMPTY, x + 5, y + 3, 9, 9, a | 0xFFFFFF);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, FULL, x + 5, y + 3, 9, 9, a | 0xFFFFFF);
            int bx = x + 18, by = y + 5, full = (int) Math.ceil(BAR * part);
            g.fill(bx, by, bx + BAR, by + 5, a | 0x30080C);
            if (full > 0) { g.fill(bx, by, bx + full, by + 5, a | 0xD8202A); g.fill(bx, by, bx + full, by + 1, a | 0xFF6A70); }
            g.pose().popMatrix();
        } catch (Throwable t) { NucleusChat.problem("drawing the health", t); }
    }
}
