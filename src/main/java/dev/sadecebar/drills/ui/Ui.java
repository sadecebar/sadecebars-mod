package dev.sadecebar.drills.ui;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * Look and controls shared by every menu of the mod. The colors and the corner pattern are those of the item
 * tooltips in Hypixel's SkyBlock resource pack, so the menus look like part of the game.
 * Controls are drawn again every frame and note where they can be clicked; the screen passes its input on.
 */
public final class Ui {
    public static final int BG = 0xF4071325, PANEL = 0xFF0C1C34, RAISE = 0xFF15294A, HOVER = 0xFF1F3B66, LINE = 0xFF27436E, EDGE = 0xFF5C7899, FRAME = 0xFFB1C7DA;
    public static final int GOLD = 0xFFFFAA00, GREEN = 0xFF55FF55, TEXT = 0xFFEAF1F9, MUTED = 0xFF93A9C4, FAINT = 0xFF667E9F, RED = 0xFFFF6B6B;
    /** Red for a white sign on it; {@link #RED} is for text on dark and too light for that. */
    public static final int ALERT = 0xFFE62E2E;

    private record Hit(int x0, int y0, int x1, int y1, Runnable left, Runnable right, DoubleConsumer drag, Runnable drop, DoubleConsumer wheel) {
        boolean in(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
    }

    public GuiGraphicsExtractor g;
    public Font font;
    public int mx, my;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> moving = new HashMap<>();
    private Hit held;
    private double mouseY; // where the mouse is while something is dragged
    private float step;
    private long last;
    private int clipTop = Integer.MIN_VALUE, clipBottom = Integer.MAX_VALUE;

    public void begin(GuiGraphicsExtractor g, Font font, int mx, int my) {
        this.g = g; this.font = font; this.mx = mx; this.my = my;
        hits.clear();
        long now = System.nanoTime();
        step = last == 0 ? 1 : (float) Math.min(1, 1 - Math.exp(-(now - last) / 45e6)); // about 0.1 s, at any frame rate
        last = now;
    }

    /** Moves the value with this name smoothly towards its target. */
    public float glide(String name, float target) {
        float v = moving.getOrDefault(name, target);
        v += (target - v) * step;
        if (Math.abs(target - v) < 0.01f) v = target;
        moving.put(name, v);
        return v;
    }
    public void glideFrom(String name, float start) { moving.put(name, start); }

    // ---------------------------------------------------------------- shapes

    /** Window with the tooltip frame: thin light line, broken corners with a small notch. */
    public static void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x50000000);
        g.fill(x, y, x + w, y + h, BG);
        int r = x + w - 1, b = y + h - 1;
        g.fill(x + 7, y + 1, r - 6, y + 2, FRAME);
        g.fill(x + 7, b - 1, r - 6, b, FRAME);
        g.fill(x + 1, y + 7, x + 2, b - 6, FRAME);
        g.fill(r - 1, y + 7, r, b - 6, FRAME);
        for (int c = 0; c < 4; c++) {
            boolean right = (c & 1) == 1, low = (c & 2) == 2;
            dot(g, x, y, r, b, right, low, 1, 1, 1, 1);
            dot(g, x, y, r, b, right, low, 3, 1, 5, 1);
            dot(g, x, y, r, b, right, low, 3, 2, 3, 3);
            dot(g, x, y, r, b, right, low, 1, 3, 2, 3);
            dot(g, x, y, r, b, right, low, 1, 4, 1, 5);
        }
    }

    private static void dot(GuiGraphicsExtractor g, int x, int y, int r, int b, boolean right, boolean low, int i0, int j0, int i1, int j1) {
        int x0 = right ? r - i1 : x + i0, x1 = right ? r - i0 : x + i1, y0 = low ? b - j1 : y + j0, y1 = low ? b - j0 : y + j1;
        g.fill(x0, y0, x1 + 1, y1 + 1, FRAME);
    }

    /** Box with a one pixel line around it and cut corners. */
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int line) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        frame(g, x, y, w, h, line);
    }

    /** Only the line of {@link #box}, for something that is already drawn. */
    public static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int line) {
        g.fill(x + 1, y, x + w - 1, y + 1, line);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, line);
        g.fill(x, y + 1, x + 1, y + h - 1, line);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, line);
    }

    public static final int MARK_W = 8, MARK_H = 11;

    /** A white "!" on red, as tall as the text beside it when it starts two pixels above it. */
    public static void mark(GuiGraphicsExtractor g, int x, int y) {
        box(g, x, y, MARK_W, MARK_H, ALERT, ALERT);
        g.fill(x + 3, y + 2, x + 5, y + 6, 0xFFFFFFFF);
        g.fill(x + 3, y + 7, x + 5, y + 9, 0xFFFFFFFF);
    }

    /** The same for the corner of an icon: 7 by 7 pixels with a dark line around them, so it stands out from any picture. */
    public static void smallMark(GuiGraphicsExtractor g, int x, int y) {
        box(g, x - 1, y - 1, 9, 9, 0xFF071325, 0xFF071325);
        box(g, x, y, 7, 7, ALERT, ALERT);
        g.fill(x + 3, y + 1, x + 4, y + 4, 0xFFFFFFFF);
        g.fill(x + 3, y + 5, x + 4, y + 6, 0xFFFFFFFF);
    }

    private static final int[] CODES = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xD04AD0, 0xFFAA00, 0xAAAAAA, 0x777777, 0x7A7AFF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    /** Color of an item name that begins with color codes. Purple and blue are a bit lighter than in the game, they are hard to read on dark. */
    public static int rarity(String name) {
        int c = 0xFFFFFF;
        for (int k = 0; k + 1 < name.length() && name.charAt(k) == '\u00a7'; k += 2) {
            int d = Character.digit(name.charAt(k + 1), 16);
            if (d >= 0) c = CODES[d];
        }
        return 0xFF000000 | c;
    }

    public String fit(String s, int w) {
        if (font.width(s) <= w) return s;
        return font.plainSubstrByWidth(s, Math.max(0, w - font.width("\u2026"))) + "\u2026";
    }
    public void text(String s, int x, int y, int color) { g.text(font, s, x, y, color, false); }
    public void textRight(String s, int right, int y, int color) { g.text(font, s, right - font.width(s), y, color, false); }
    public void textMid(String s, int x, int w, int y, int color) { g.text(font, s, x + (w - font.width(s) + 1) / 2, y, color, false); }

    // ---------------------------------------------------------------- clicking

    public boolean over(int x, int y, int w, int h) { return held == null && mx >= x && mx < x + w && my >= y && my < y + h && my >= clipTop && my < clipBottom; }
    public void cursor(CursorType c) { g.requestCursor(c); }

    private void hit(int x, int y, int w, int h, Runnable left, Runnable right, DoubleConsumer drag, Runnable drop, DoubleConsumer wheel) {
        int y0 = Math.max(y, clipTop), y1 = Math.min(y + h, clipBottom);
        if (y1 > y0) hits.add(new Hit(x, y0, x + w, y1, left, right, drag, drop, wheel));
    }

    /** Makes an area clickable and says whether the mouse is on it. */
    public boolean area(int x, int y, int w, int h, Runnable left, Runnable right) {
        hit(x, y, w, h, left, right, null, null, null);
        boolean o = over(x, y, w, h);
        if (o) cursor(CursorTypes.POINTING_HAND);
        return o;
    }

    /** Everything until {@link #unclip} is cut to this area, also for clicks. */
    public void clip(int x, int y, int w, int h) { g.enableScissor(x, y, x + w, y + h); clipTop = y; clipBottom = y + h; }
    public void unclip() { g.disableScissor(); clipTop = Integer.MIN_VALUE; clipBottom = Integer.MAX_VALUE; }

    public static void click() { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }

    public boolean press(double x, double y, int button) {
        mouseY = y;
        for (int i = hits.size() - 1; i >= 0; i--) { // the last one drawn is on top
            Hit h = hits.get(i);
            if (!h.in(x, y)) continue;
            if (button == 0 && h.drag != null) { held = h; h.drag.accept(x); return true; }
            Runnable r = button == 0 ? h.left : button == 1 ? h.right : null;
            if (r == null) continue;
            click();
            r.run();
            return true;
        }
        return false;
    }
    public boolean drag(double x, double y) { if (held == null) return false; mouseY = y; held.drag.accept(x); return true; }
    public boolean release() {
        Hit h = held;
        held = null;
        if (h == null) return false;
        if (h.drop != null) h.drop.run();
        return true;
    }
    public boolean wheel(double x, double y, double by) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).wheel != null && hits.get(i).in(x, y)) { hits.get(i).wheel.accept(by); return true; }
        return false;
    }

    // ---------------------------------------------------------------- controls

    public static final int BUTTON_H = 16;

    public void button(int x, int y, int w, String label, boolean main, Runnable run) {
        boolean o = area(x, y, w, BUTTON_H, run, null);
        if (main) box(g, x, y, w, BUTTON_H, o ? 0xFFFFC447 : GOLD, o ? 0xFFFFE0A0 : 0xFFFFC447);
        else box(g, x, y, w, BUTTON_H, o ? HOVER : RAISE, o ? FRAME : LINE);
        textMid(fit(label, w - 6), x, w, y + 4, main ? 0xFF071325 : TEXT);
    }

    /** Switch; the right edge is given. Position, color and the word all say the same thing. */
    public void toggle(String name, int right, int y, boolean on, boolean word, Runnable run) {
        int w = 24, h = 12, x = right - w;
        boolean o = area(word ? x - 24 : x, y - 2, word ? w + 24 : w, h + 4, run, null);
        float t = glide("toggle " + name, on ? 1 : 0);
        box(g, x, y, w, h, on ? 0xFF2C7A3D : PANEL, o ? FRAME : on ? 0xFF4FB463 : EDGE);
        int kx = x + 2 + Math.round(t * (w - 13));
        g.fill(kx, y + 2, kx + 9, y + h - 2, on ? 0xFFFFFFFF : MUTED);
        if (word) textRight(on ? "On" : "Off", x - 6, y + 2, on ? GREEN : MUTED);
    }

    /** Slider with its value on the right. "at" is 0 to 1; moving it calls set, letting go calls done. */
    public void slider(int x, int y, int w, String value, double at, double oneStep, DoubleConsumer set, Runnable done) {
        int track = w - 42;
        double p = Math.max(0, Math.min(1, at));
        double[] turned = {p}; // several steps of the wheel can come before the next picture
        boolean mine = held != null && held.x0 == x - 3 && held.y0 == y - 2;
        hit(x - 3, y - 2, track + 6, 16, null, null, m -> set.accept(Math.max(0, Math.min(1, (m - x - 2) / (track - 5)))), done,
                by -> { turned[0] = Math.max(0, Math.min(1, turned[0] + Math.signum(by) * oneStep)); set.accept(turned[0]); done.run(); });
        boolean o = over(x - 3, y - 2, track + 6, 16) || mine;
        if (o) cursor(CursorTypes.RESIZE_EW);
        int kx = x + (int) Math.round(p * (track - 5));
        box(g, x, y + 4, track, 4, PANEL, LINE);
        g.fill(x + 1, y + 5, kx + 1, y + 7, GOLD);
        g.fill(kx, y + 1, kx + 5, y + 11, 0xFF071325);
        g.fill(kx + 1, y, kx + 4, y + 12, o ? 0xFFFFFFFF : FRAME);
        g.fill(kx, y + 1, kx + 5, y + 11, o ? 0xFFFFFFFF : FRAME);
        textRight(value, x + w, y + 2, TEXT);
    }

    /** Two or more choices next to each other. */
    public void choice(int x, int y, int w, String[] names, int selected, IntConsumer pick) {
        int cell = w / names.length;
        box(g, x, y, w, BUTTON_H, PANEL, LINE);
        for (int i = 0; i < names.length; i++) {
            int k = i, cx = x + i * cell, cw = i == names.length - 1 ? w - i * cell : cell;
            boolean o = area(cx, y, cw, BUTTON_H, () -> pick.accept(k), null);
            if (i == selected) box(g, cx, y, cw, BUTTON_H, HOVER, FRAME);
            textMid(fit(names[i], cw - 4), cx, cw, y + 4, i == selected ? TEXT : o ? TEXT : MUTED);
        }
    }

    /** One value out of a list, with an arrow on both sides. */
    public void picker(int x, int y, int w, String value, Runnable back, Runnable next) {
        box(g, x, y, w, BUTTON_H, PANEL, LINE);
        boolean a = area(x, y, 16, BUTTON_H, back, null), b = area(x + w - 16, y, 16, BUTTON_H, next, null);
        if (a) box(g, x, y, 16, BUTTON_H, HOVER, FRAME);
        if (b) box(g, x + w - 16, y, 16, BUTTON_H, HOVER, FRAME);
        text("<", x + 6, y + 4, a ? TEXT : MUTED);
        text(">", x + w - 10, y + 4, b ? TEXT : MUTED);
        textMid(fit(value, w - 36), x + 16, w - 32, y + 4, TEXT);
    }

    /** Thin scroll bar that can also be dragged. */
    public void scrollbar(int x, int y, int h, int content, double at, DoubleConsumer set) {
        if (content <= h) return;
        int len = Math.max(16, h * h / content), ky = y + (int) Math.round((h - len) * at / (content - h));
        g.fill(x, y, x + 3, y + h, PANEL);
        g.fill(x, ky, x + 3, ky + len, over(x - 2, y, 7, h) ? FRAME : EDGE);
        hit(x - 2, y, 7, h, null, null, m -> set.accept((mouseY - y - len / 2.0) / (h - len) * (content - h)), null, null);
    }
}
