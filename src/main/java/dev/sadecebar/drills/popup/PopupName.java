package dev.sadecebar.drills.popup;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.InputStream;

/**
 * The name of the item in big letters with the pop-up. It fades together with the item. Drawing only.
 * The whole name is drawn once into a picture that has the size it is shown in, so every pixel of it is one pixel of the screen.
 */
public final class PopupName {
    private static final Identifier SHEET = Identifier.withDefaultNamespace("textures/font/ascii.png"), PICTURE = Identifier.fromNamespaceAndPath("sadecebar_drills", "popup_name_picture");
    private static String text;
    private static int color;
    private static long start, length;
    private static String made;                // what the picture was made for, null = make a new one
    private static SmoothText.Picture picture; // null = this name needs the normal font

    private PopupName() {}

    public static void init() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("sadecebar_drills", "popup_name"), (g, delta) -> {
            try { draw(g); } catch (Throwable t) { text = null; }
        });
        try { // other resource packs can bring another font
            ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.fromNamespaceAndPath("sadecebar_drills", "popup_name"), (ResourceManagerReloadListener) m -> made = null);
        } catch (Throwable ignored) { }
    }

    static void show(String name, int rgb, int ticks) {
        text = name;
        color = bright(rgb & 0xFFFFFF);
        start = System.nanoTime();
        length = ticks * 50_000_000L;
    }

    /** Dark colors like epic purple get lighter, so they can be read on grass and stone. */
    private static int bright(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        double missing = Math.max(0, 140 - (0.3 * r + 0.59 * g + 0.11 * b)) / 255;
        return (int) (r + (255 - r) * missing) << 16 | (int) (g + (255 - g) * missing) << 8 | (int) (b + (255 - b) * missing);
    }

    /** How big the item is at this point of the animation, 0 to 1. Same curve as the game's totem animation. */
    static double size(double p) {
        double p2 = p * p, p3 = p2 * p;
        double turn = 10.25 * p3 * p2 - 24.95 * p2 * p2 + 25.5 * p3 - 13.8 * p2 + 4 * p;
        return 1 / (10 - 9 * Math.sin(turn * Math.PI));
    }

    private static void draw(GuiGraphicsExtractor g) {
        if (text == null) return;
        Minecraft mc = Minecraft.getInstance();
        double p = (System.nanoTime() - start) / (double) length;
        if (p >= 1) { // over: free the picture
            text = made = null;
            picture = null;
            mc.getTextureManager().release(PICTURE);
            return;
        }
        if (!PopupConfig.I.showName) return;
        double show = Math.max(0, Math.min(1, (size(p) - 0.3) / 0.35));
        int alpha = (int) (255 * show);
        if (alpha < 8) return;

        // all sizes from here on are screen pixels
        Font font = mc.font;
        int gui = mc.getWindow().getGuiScale(), w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight(), tw = font.width(text);
        // whole screen pixels per letter pixel keep the letters sharp; about 1/27 of the screen height
        double dots = Math.max(1, Math.round(h / 216.0));
        while (dots > 1 && tw * dots > w - 16 * gui) dots--;
        if (tw * dots > w - 8 * gui) dots = Math.max(0.5, (w - 8.0 * gui) / tw);
        String want = text + "|" + color + "|" + dots;
        if (!want.equals(made)) { make(mc, dots); made = want; }
        if (picture == null && dots > 1) dots -= dots % 2; // the normal font may have half pixels, so an even size

        // Tall items reach from 18% to 82.5% of the screen and are drawn over the HUD, so the name stays outside of that:
        // under the item if it fits above the action bar, otherwise (big GUI scale) over the item.
        double half = 4.5 * dots, low = h * 0.825, middle = low + 2 * half <= h - 70 * gui ? low + half : h * 0.17 - half;
        int x = (int) Math.round((w - (tw - 1) * dots) / 2), y = (int) Math.round(middle - 4 * dots);
        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui);
        if (picture != null) {
            int pw = picture.width(), ph = picture.height();
            g.blit(RenderPipelines.GUI_TEXTURED, PICTURE, x - picture.left(), y - picture.top(), 0f, 0f, pw, ph, pw, ph, alpha << 24 | 0xFFFFFF);
        } else if (show >= 0.5) { // no fading here, see-through copies on top of each other would be patchy
            int border = Math.max(1, (int) Math.round(dots * 0.6)), dark = (color >> 16 & 255) / 8 << 16 | (color >> 8 & 255) / 8 << 8 | (color & 255) / 8;
            for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (Math.abs(i) + Math.abs(j) < 4) plain(g, font, x + Math.round(i * border / 2f), y + Math.round(j * border / 2f), dots, dark);
            plain(g, font, x, y, dots, color);
        }
        g.pose().popMatrix();
    }

    /** Draws the name into the picture. Without a picture (special characters, a font without the usual letter sheet) the normal font is used. */
    private static void make(Minecraft mc, double dots) {
        picture = null;
        try (InputStream in = mc.getResourceManager().open(SHEET); NativeImage sheet = NativeImage.read(in)) {
            SmoothText letters = new SmoothText(sheet.getPixels(), sheet.getWidth(), sheet.getHeight());
            for (char c : text.toCharArray()) if (c != ' ' && (letters.advance(c) == 0 || letters.advance(c) != mc.font.width(String.valueOf(c)))) return;
            SmoothText.Picture p = letters.draw(text, dots, mc.font.width(" "), color);
            NativeImage image = new NativeImage(p.width(), p.height(), false);
            for (int i = 0; i < p.argb().length; i++) image.setPixel(i % p.width(), i / p.width(), p.argb()[i]);
            mc.getTextureManager().register(PICTURE, new DynamicTexture(() -> "Sadecebar's Mod item name", image)); // closes the one before
            picture = p;
        } catch (Throwable t) { System.err.println("[sadecebar_drills] the item name uses the normal font: " + t); }
    }

    private static void plain(GuiGraphicsExtractor g, Font font, int x, int y, double dots, int rgb) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale((float) dots, (float) dots);
        g.text(font, text, 0, 0, 0xFF000000 | rgb, false);
        g.pose().popMatrix();
    }
}
