package dev.sadecebar.drills.popup;

import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Shown instead of the menu outside SkyBlock. Text only: at the title screen the game cannot make items yet, and trying to crashes it. */
final class JoinFirstScreen extends Screen {
    private static final String TEXT = "Join Hypixel SkyBlock to open this menu";
    private final Screen parent;
    private final Ui ui = new Ui();

    JoinFirstScreen(Screen parent) {
        super(Component.literal(TEXT));
        this.parent = parent;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractBackground(g, mx, my, partial);
        g.fill(0, 0, width, height, 0x59030A14);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        ui.begin(g, font, mx, my);
        int w = Math.min(font.width(TEXT) + 40, width - 12), h = 74, x = (width - w) / 2, y = (height - h) / 2;
        Ui.window(g, x, y, w, h);
        ui.textMid("Sadecebar's Mod", x, w, y + 12, Ui.GOLD);
        ui.textMid(ui.fit(TEXT, w - 16), x, w, y + 27, Ui.TEXT);
        ui.button(x + (w - 80) / 2, y + h - Ui.BUTTON_H - 12, 80, "Back", true, this::onClose);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) { return ui.press(e.x(), e.y(), e.button()) || super.mouseClicked(e, dbl); }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == 257 || e.key() == 335) { Ui.click(); onClose(); return true; } // Enter
        return super.keyPressed(e);
    }

    @Override
    public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
