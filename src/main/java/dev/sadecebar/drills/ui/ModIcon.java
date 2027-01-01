package dev.sadecebar.drills.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The icon of the mod, 16x16 on the GUI grid. There is one picture per GUI scale, so its pixels are never stretched unevenly. */
public final class ModIcon {
    private ModIcon() {}

    public static void draw(GuiGraphicsExtractor g, int x, int y) {
        int size = 16 * Math.max(1, Math.min(4, Minecraft.getInstance().getWindow().getGuiScale()));
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("sadecebar_drills", "textures/icon_" + size + ".png"), x, y, 0f, 0f, 16, 16, size, size, size, size);
    }
}
