package dev.sadecebar.drills.ui;

import dev.sadecebar.drills.forge.SkyblockProfile;
import dev.sadecebar.drills.mixin.ContainerScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * A to-do panel to the right of a container menu: frame, title, list with scroll bar, picker with search, undo.
 * What is in it comes from the subclass. Clicks on the panel stay in the panel; the container is never touched.
 */
public abstract class SidePanel {
    protected static final int GOLD = Ui.GOLD, GREY = Ui.MUTED, DARK = Ui.FAINT, GREEN = 0xFF55FF55, WHITE = 0xFFFFFFFF, RED = 0xFFFF5555, AQUA = 0xFF55FFFF, YELLOW = 0xFFFFFF55, HAVE = 0xFF8FBF8F;
    protected static final int GAP = 6, MARGIN = 4, MAX_W = 256, GOOD_W = 170, MIN_W = 40;

    protected record Hit(int x0, int y0, int x1, int y1, Runnable left, Runnable right) {
        public Hit { }
        boolean in(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
    }

    protected final Minecraft mc = Minecraft.getInstance();
    protected final List<Hit> hits = new ArrayList<>();

    // panel rectangle in screen pixels, and the scale of what is inside it
    protected int px, py, pw, ph;
    protected float scale = 1;
    protected boolean visible;

    /** Height of everything in the list. */
    protected int contentH;
    protected boolean picking;
    protected EditBox search;
    protected double pickScroll;

    protected String toast;
    protected Runnable undo;
    private long toastUntil;
    private boolean ownPress;
    protected boolean dragBar;

    // ---------------------------------------------------------------- what a panel has to know

    /** Title, and the word on the small button when it is minimized. */
    protected abstract String title();
    protected abstract String shortTitle();
    protected abstract boolean minimized();
    protected abstract void minimize(boolean on);
    /** Height of everything above and under the list. */
    protected abstract int head();
    protected abstract int foot();
    protected abstract double scrolled();
    protected abstract void scrollTo(double to);
    /** Height of everything in the picker. */
    protected abstract int pickHeight();
    /** The tallest it may get, in screen pixels. room: from the upper to the lower edge of the screen. */
    protected int most(int room) { return room; }
    /** How wide the scroll bar is. */
    protected int barW() { return 3; }
    /** Called before the panel gets its size. */
    protected abstract void prepare(AbstractContainerScreen<?> screen);
    protected abstract void body(GuiGraphicsExtractor g, int w, int h, int mx, int my, boolean over, float partial, List<Component> tip);
    /** Enter in the search box. */
    protected abstract void enter();

    // ---------------------------------------------------------------- for the outside

    /** {x, y, w, h} of the area the panel uses right now, or null. */
    public int[] bounds() { return visible ? new int[]{px, py, pw, ph} : null; }
    public boolean contains(double x, double y) { return visible && x >= px && x < px + pw && y >= py && y < py + ph; }
    public void hidden() { visible = false; ownPress = dragBar = false; }
    public void closePicker() { picking = false; }

    public void toast(String text, Runnable undo) { this.toast = text; this.undo = undo; this.toastUntil = System.currentTimeMillis() + (undo == null ? 4000 : 8000); }
    public void clearToast() { toast = null; undo = null; }

    /** Draws the panel in this menu and gives it the mouse and the keyboard first. here: whether it belongs to this menu right now. */
    public void attach(AbstractContainerScreen<?> s, BooleanSupplier here, Predicate<KeyEvent> otherKey, BiConsumer<String, Throwable> fail) {
        ScreenEvents.afterForeground(s).register((sc, g, mx, my, d) -> {
            try { if (here.getAsBoolean()) draw(s, g, mx, my, d); else hidden(); } catch (Throwable t) { fail.accept("draw", t); }
        });
        ScreenMouseEvents.allowMouseClick(s).register((sc, e) -> !guard("click", fail, () -> here.getAsBoolean() && press(e.x(), e.y(), e.button())));
        ScreenMouseEvents.allowMouseRelease(s).register((sc, e) -> !guard("release", fail, () -> here.getAsBoolean() && release(e.x(), e.y())));
        ScreenMouseEvents.allowMouseDrag(s).register((sc, e, dx, dy) -> !guard("drag", fail, () -> here.getAsBoolean() && drag(e.x(), e.y())));
        ScreenMouseEvents.allowMouseScroll(s).register((sc, x, y, h, v) -> !guard("scroll", fail, () -> here.getAsBoolean() && scroll(x, y, v)));
        ScreenKeyboardEvents.allowKeyPress(s).register((sc, e) -> !guard("key", fail, () -> here.getAsBoolean() && (key(e) || otherKey.test(e))));
        ScreenKeyboardEvents.allowCharType(s).register((sc, e) -> !guard("char", fail, () -> here.getAsBoolean() && character(e)));
    }
    private static boolean guard(String what, BiConsumer<String, Throwable> fail, BooleanSupplier c) { try { return c.getAsBoolean(); } catch (Throwable t) { fail.accept(what, t); return false; } }

    // ---------------------------------------------------------------- layout and frame

    private void place(AbstractContainerScreen<?> s) {
        ContainerScreenAccessor a = (ContainerScreenAccessor) s;
        px = a.sadecebar$left() + a.sadecebar$width() + GAP;
        int room = s.width - MARGIN - px;
        if (room < MIN_W) { visible = false; return; } // no room without covering slots
        visible = true;
        if (minimized()) {
            scale = 1; pw = Math.min(room, mc.font.width(shortTitle() + " \u25b6") + 8); ph = 14;
            py = Math.max(MARGIN, a.sadecebar$top());
            return;
        }
        // little room: draw everything at 3/4 size, so more fits into the narrow strip
        scale = room >= GOOD_W ? 1f : 0.75f;
        pw = Math.min(room, MAX_W);
        int content = picking ? 10_000 : Math.max(48, contentH);
        int maxH = most(s.height - 2 * MARGIN);
        ph = Math.min(maxH, (int) Math.ceil((head() + foot() + content + 2) * scale));
        py = Math.max(MARGIN, Math.min(a.sadecebar$top(), s.height - MARGIN - ph));
    }

    public void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        prepare(screen);
        place(screen);
        hits.clear();
        if (!visible) return;
        Font font = mc.font;
        int mx = (int) ((mouseX - px) / scale), my = (int) ((mouseY - py) / scale);
        boolean over = contains(mouseX, mouseY);
        List<Component> tip = new ArrayList<>();
        int w = (int) (pw / scale), h = (int) (ph / scale);

        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(scale, scale);
        Ui.box(g, 0, 0, w, h, Ui.BG, Ui.EDGE);

        if (minimized()) {
            g.text(font, shortTitle() + " \u25b6", 4, 3, over ? WHITE : GOLD, true);
            hits.add(new Hit(0, 0, w, h, () -> minimize(false), null));
            g.pose().popMatrix();
            return;
        }

        // title bar
        g.fill(1, 1, w - 1, 14, Ui.PANEL);
        g.text(font, title(), 4, 4, GOLD, true);
        boolean known = !SkyblockProfile.name().equals(SkyblockProfile.UNKNOWN);
        String prof = known ? SkyblockProfile.name() : "no profile";
        int profX = w - 16 - font.width(prof);
        if (profX > 8 + font.width(title())) {
            g.text(font, prof, profX, 4, known ? DARK : RED, false);
            if (over && my < 14 && mx >= profX && mx < w - 14) tip.add(Component.literal(known ? "SkyBlock profile this list belongs to" : "Profile not detected yet. This list is kept apart."));
        }
        button(g, w - 13, 2, 11, 11, "_", mx, my, over, false, () -> minimize(true));
        body(g, w, h, mx, my, over, partial, tip);
        g.pose().popMatrix();

        if (tip.isEmpty()) return;
        // beside the panel instead of on top of the list, when there is room for it (a tooltip starts 12 px right of its x)
        int tw = 0;
        for (Component c : tip) tw = Math.max(tw, font.width(c));
        int tx = px - tw - 20;
        g.setTooltipForNextFrame(font, tip, Optional.empty(), tx + 12 >= 6 ? tx : mouseX, mouseY);
    }

    // ---------------------------------------------------------------- parts

    protected void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int mx, int my, boolean over, boolean active, Runnable run) {
        boolean hov = over && mx >= x && mx < x + w && my >= y && my < y + h;
        Ui.box(g, x, y, w, h, hov ? Ui.HOVER : Ui.RAISE, hov ? Ui.FRAME : Ui.LINE);
        if (active) g.fill(x, y + h - 1, x + w, y + h, GOLD);
        String t = fit(label, w - 2);
        g.text(mc.font, t, x + (w - mc.font.width(t) + 1) / 2, y + (h - 8) / 2, active ? GOLD : WHITE, false);
        hits.add(new Hit(x, y, x + w, y + h, run, null));
    }

    protected String fit(String s, int w) {
        if (mc.font.width(s) <= w) return s;
        String dots = "\u2026";
        return mc.font.plainSubstrByWidth(s, Math.max(0, w - mc.font.width(dots))) + dots;
    }

    protected void scrollbar(GuiGraphicsExtractor g, int w, int top, int view, int content, int off) {
        if (content <= view) return;
        int len = Math.max(12, view * view / content), y = top + (view - len) * off / Math.max(1, content - view);
        g.fill(w - 4, top, w - 1, top + view, Ui.PANEL);
        g.fill(w - 4, y, w - 1, y + len, dragBar ? Ui.FRAME : Ui.EDGE);
    }

    /** Adds a click area, cut to the visible part of the list so hidden rows cannot be clicked. */
    protected void rowHit(int x0, int y0, int x1, int y1, int top, int bottom, Runnable left, Runnable right) {
        if (y1 > top && y0 < bottom) hits.add(new Hit(x0, Math.max(y0, top), x1, Math.min(y1, bottom), left, right));
    }

    protected void smallButton(GuiGraphicsExtractor g, int x, int y, String s, int color, int mx, int my, int top, int bottom, Runnable left, Runnable right) {
        boolean hov = mx >= x && mx < x + 10 && my >= y && my < y + 9 && my >= top && my < bottom;
        g.fill(x, y, x + 10, y + 9, hov ? Ui.EDGE : Ui.RAISE);
        g.text(mc.font, s, x + 3, y + (s.equals("x") ? 0 : 1), color, false);
        rowHit(x, y, x + 10, y + 9, top, bottom, left, right);
    }

    protected void checkbox(GuiGraphicsExtractor g, int x, int y, boolean on) {
        g.fill(x, y, x + 9, y + 9, on ? 0xFF1E5A2E : Ui.PANEL);
        g.outline(x, y, 9, 9, on ? GREEN : Ui.EDGE);
        if (on) g.text(mc.font, "\u2714", x + 1, y, GREEN, false);
    }

    /** Message with its Undo button. @return false when there is none right now */
    protected boolean drawToast(GuiGraphicsExtractor g, int w, int y, int mx, int my, boolean over) {
        if (toast != null && System.currentTimeMillis() > toastUntil) clearToast();
        if (toast == null) return false;
        int uw = undo == null ? 0 : mc.font.width("Undo") + 8;
        g.text(mc.font, fit(toast, w - 8 - uw), 4, y + 2, WHITE, false);
        if (undo != null) button(g, w - 3 - uw, y, uw, 11, "Undo", mx, my, over, true, () -> { Runnable u = undo; clearToast(); u.run(); });
        return true;
    }

    /** Typing goes to the search box at once. */
    protected void openPicker() {
        picking = true;
        pickScroll = 0;
        search = new EditBox(mc.font, 0, 0, 100, 12, Component.literal("Search"));
        search.setMaxLength(40);
        search.setBordered(false);
        search.setFocused(true);
    }

    protected void searchBox(GuiGraphicsExtractor g, int x, int w, int mx, int my, float partial, String hint) {
        Ui.box(g, x, 16, w, 12, Ui.PANEL, search.isFocused() ? Ui.EDGE : Ui.LINE);
        search.setX(x + 3); search.setY(18); search.setWidth(w - 6);
        search.extractRenderState(g, mx, my, partial);
        if (search.getValue().isEmpty()) g.text(mc.font, fit(hint, w - 10), x + (search.isFocused() ? 8 : 4), 18, DARK, false);
        hits.add(new Hit(x, 16, x + w, 28, () -> search.setFocused(true), () -> { search.setValue(""); search.setFocused(true); }));
    }

    // ---------------------------------------------------------------- input; "true" = the container must not see it

    public boolean press(double x, double y, int button) {
        ownPress = contains(x, y);
        if (!ownPress) { if (picking && search != null && !alwaysTyping()) search.setFocused(false); return false; }
        double mx = (x - px) / scale, my = (y - py) / scale;
        int w = (int) (pw / scale), h = (int) (ph / scale);
        if (!minimized() && button == 0 && mx >= w - 2 - barW() && my >= head() && my < h - foot() && content() > h - foot() - head()) { dragBar = true; dragTo(my); return true; }
        for (Hit hit : hits) {
            if (!hit.in(mx, my)) continue;
            Runnable r = button == 0 ? hit.left : button == 1 ? hit.right : null;
            if (r != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                r.run();
            }
            break;
        }
        return true;
    }

    public boolean release(double x, double y) {
        boolean own = ownPress;
        ownPress = dragBar = false;
        return own;
    }

    public boolean drag(double x, double y) {
        if (dragBar) dragTo((y - py) / scale);
        return ownPress;
    }

    public boolean scroll(double x, double y, double amount) {
        if (!contains(x, y)) return false;
        if (picking) pickScroll -= amount * 28; else scrollTo(scrolled() - amount * 28);
        return true;
    }

    private int content() { return picking ? pickHeight() : contentH; }

    private void dragTo(double my) {
        int view = (int) (ph / scale) - foot() - head(), len = Math.max(12, view * view / Math.max(1, content()));
        double to = (my - head() - len / 2.0) / Math.max(1, view - len) * (content() - view);
        if (picking) pickScroll = to; else scrollTo(to);
    }

    /** Whether the search box keeps the keyboard for as long as the picker is open. */
    protected boolean alwaysTyping() { return true; }
    public boolean typing() { return visible && picking && !minimized() && search != null && search.isFocused(); }

    public boolean key(KeyEvent e) {
        if (!typing()) return false;
        if (e.isEscape()) { closePicker(); return true; }
        if (e.isConfirmation()) { enter(); if (!picking) return true; }
        search.keyPressed(e);
        return true; // letters like E must not close the menu while typing
    }

    public boolean character(CharacterEvent e) { return typing() && (search.charTyped(e) || true); }
}
