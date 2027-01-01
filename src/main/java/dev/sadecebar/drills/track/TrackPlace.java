package dev.sadecebar.drills.track;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Here the player pulls the tracker to its place. The game goes on behind it. */
public final class TrackPlace extends Screen {
    private final Screen parent;
    private boolean pulling;
    private double grabX, grabY;

    public TrackPlace(Screen parent) { super(Component.literal("Place of the tracker")); this.parent = parent; }

    @Override public void removed() { TrackFeature.I.changed(20); }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        TrackData.Sum s = TrackFeature.I.sum();
        TrackView v = TrackFeature.I.view;
        v.draw(g, -1, -1, false, s.empty() ? TrackView.example() : s);
        int x0 = (int) v.box[0] - 3, y0 = (int) v.box[1] - 3, x1 = (int) v.box[2] + 3, y1 = (int) v.box[3] + 3, c = pulling || inside(mx, my) ? 0xFFFFAA00 : 0x90FFFFFF;
        g.fill(x0, y0, x1, y0 + 1, c); g.fill(x0, y1 - 1, x1, y1, c); g.fill(x0, y0 + 1, x0 + 1, y1 - 1, c); g.fill(x1 - 1, y0 + 1, x1, y1 - 1, c);
        String[] help = {"Pull the tracker to its place", "Mouse wheel: size " + Math.round(TrackData.I.size * 100) + "%    R: reset    Esc: done"};
        int w = Math.max(font.width(help[0]), font.width(help[1])) + 16, x = (width - w) / 2, y = Math.max(4, height - 72);
        g.fill(x, y, x + w, y + 28, 0xD0071325);
        for (int i = 0; i < 2; i++) g.text(font, help[i], (width - font.width(help[i])) / 2, y + 5 + i * 11, i == 0 ? 0xFFEAF1F9 : 0xFF93A9C4, false);
    }

    private boolean inside(double x, double y) { double[] b = TrackFeature.I.view.box; return x >= b[0] - 3 && x <= b[2] + 3 && y >= b[1] - 3 && y <= b[3] + 3; }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (e.button() != 0 || !inside(e.x(), e.y())) return super.mouseClicked(e, twice);
        pulling = true; grabX = TrackFeature.I.view.box[0] - e.x(); grabY = TrackFeature.I.view.box[1] - e.y();
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (!pulling) return super.mouseDragged(e, dx, dy);
        double[] b = TrackFeature.I.view.box;
        TrackData.I.atX = Math.max(0, Math.min(width - (b[2] - b[0]), e.x() + grabX)) / width;
        TrackData.I.atY = Math.max(0, Math.min(height - (b[3] - b[1]), e.y() + grabY)) / height;
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) { pulling = false; return super.mouseReleased(e); }
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        TrackData.I.size = Math.max(0.5, Math.min(2, Math.round((TrackData.I.size + Math.signum(sy) * 0.05) * 20) / 20.0));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if (e.key() == 82) { TrackData.I.atX = TrackData.I.atY = -1; TrackData.I.size = 1; return true; } // R
        return super.keyPressed(e);
    }
    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
