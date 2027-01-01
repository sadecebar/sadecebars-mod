package dev.sadecebar.drills.nucleus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Here the player pulls the drops to the place on the screen where they should appear. The game goes on behind it. */
public final class LootPlace extends Screen {
    private static final int EDGE = 0xFFFFAA00;
    private final Screen parent;
    private boolean pulling;
    private double grabX, grabY;

    public LootPlace(Screen parent) { super(Component.literal("Place of the drops")); this.parent = parent; }

    @Override protected void init() { LootShow.place(true); }
    @Override public void removed() { LootShow.place(false); NucleusConfig.save(); }
    @Override public void tick() { if (!LootShow.busy()) LootShow.place(true); } // after real drops came in between

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        LootLayout l = LootShow.layout();
        if (l != null) {
            double k = Minecraft.getInstance().getWindow().getGuiScale();
            int x0 = (int) (l.x0 / k) - 3, y0 = (int) (l.y0 / k) - 3, x1 = (int) (l.x1 / k) + 3, y1 = (int) (l.y1 / k) + 3, c = pulling || inside(mx, my) ? EDGE : 0x90FFFFFF;
            g.fill(x0, y0, x1, y0 + 1, c); g.fill(x0, y1 - 1, x1, y1, c); g.fill(x0, y0 + 1, x0 + 1, y1 - 1, c); g.fill(x1 - 1, y0 + 1, x1, y1 - 1, c);
        }
        String[] help = {"Pull the drops to their place", "Mouse wheel: size " + Math.round(NucleusConfig.I.size * 100) + "%    R: reset    Esc: done"};
        int w = Math.max(font.width(help[0]), font.width(help[1])) + 16, x = (width - w) / 2, y = Math.max(4, height - 72);
        g.fill(x, y, x + w, y + 28, 0xD0071325);
        for (int i = 0; i < 2; i++) g.text(font, help[i], (width - font.width(help[i])) / 2, y + 5 + i * 11, i == 0 ? 0xFFEAF1F9 : 0xFF93A9C4, false);
    }

    private boolean inside(double mx, double my) {
        LootLayout l = LootShow.layout();
        double k = Minecraft.getInstance().getWindow().getGuiScale();
        return l != null && mx * k >= l.x0 - 9 && mx * k <= l.x1 + 9 && my * k >= l.y0 - 9 && my * k <= l.y1 + 9;
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        LootLayout l = LootShow.layout();
        if (e.button() != 0 || l == null || !inside(e.x(), e.y())) return super.mouseClicked(e, twice);
        double k = Minecraft.getInstance().getWindow().getGuiScale();
        pulling = true; grabX = l.midX - e.x() * k; grabY = l.midY - e.y() * k;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (!pulling) return super.mouseDragged(e, dx, dy);
        var w = Minecraft.getInstance().getWindow();
        double k = w.getGuiScale();
        NucleusConfig.I.atX = Math.max(0, Math.min(1, (e.x() * k + grabX) / w.getWidth()));
        NucleusConfig.I.atY = Math.max(0, Math.min(1, (e.y() * k + grabY) / w.getHeight()));
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) { pulling = false; return super.mouseReleased(e); }
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        NucleusConfig.I.size = Math.max(0.5, Math.min(1.5, Math.round((NucleusConfig.I.size + Math.signum(sy) * 0.05) * 20) / 20.0));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if (e.key() == 82) { NucleusConfig.I.atX = NucleusConfig.I.atY = -1; NucleusConfig.I.size = 1; return true; } // R
        return super.keyPressed(e);
    }
    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
