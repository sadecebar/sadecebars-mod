package dev.sadecebar.drills.forge;

import dev.sadecebar.drills.popup.PopupConfig;
import dev.sadecebar.drills.ui.SidePanel;
import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The forge to-do list to the right of the forge menu. */
public final class ForgePanel extends SidePanel {
    private static final int HEAD = 31, FOOT = 27;

    /** One line of the list; positions are only rebuilt when the list, the view or the width changes. */
    private record Line(int y, int h, ForgeTodo.Row row, ForgeTodo.Total total, String header, List<ForgeTodo.Source> places) {}

    private final ForgeFeature feature;
    private List<Line> lines = new ArrayList<>();
    private int linesFor = -1, tipLines;

    private List<String> found = List.of();
    private String foundFor;
    private ForgeData foundIn;

    ForgePanel(ForgeFeature feature) { this.feature = feature; }

    public void changed() { linesFor = -1; }

    private ForgeTodo todo() { return feature.todo(); }
    /** Height of everything under the list: tips, time, buttons. */
    @Override protected int foot() { return FOOT + (tipLines == 0 ? 0 : 14 + 10 * tipLines); }

    @Override protected int head() { return HEAD; }
    @Override protected String title() { return "Forge to-do"; }
    @Override protected String shortTitle() { return "Forge"; }
    @Override protected boolean minimized() { return PopupConfig.I.forgeMinimized; }
    @Override protected void minimize(boolean on) { PopupConfig.I.forgeMinimized = on; PopupConfig.save(); }
    @Override protected double scrolled() { return todo().profile().scroll; }
    @Override protected void scrollTo(double to) { todo().profile().scroll = to; feature.dirty(); }
    @Override protected int pickHeight() { return found.size() * 19; }
    @Override protected void enter() { if (found.size() == 1) { feature.addTarget(found.get(0)); closePicker(); } }

    // ---------------------------------------------------------------- layout

    @Override protected void prepare(AbstractContainerScreen<?> s) {
        rebuildLines(Math.round(Math.min(MAX_W, s.width) / scale));
        if (!minimized()) tipLines = picking || !PopupConfig.I.forgeTips || todo().slotSeconds <= 0 ? 0 : Math.max(1, Math.min(3, todo().tips.size()));
    }

    private void rebuildLines(int w) {
        int key = (((todo().version * 31 + w) * 31 + feature.collapseVersion) * 2) + (todo().profile().totals ? 1 : 0);
        if (key == linesFor) return;
        linesFor = key;
        List<Line> l = new ArrayList<>();
        int[] y = {0};
        if (todo().profile().totals) {
            for (int part = 0; part < 2; part++) {
                List<ForgeTodo.Total> list = part == 0 ? todo().toForge : todo().toCollect;
                if (list.isEmpty()) continue;
                l.add(new Line(y[0], 13, null, null, (part == 0 ? "To forge" : "To collect") + " (" + list.size() + ")", null));
                y[0] += 13;
                for (ForgeTodo.Total t : list) add(l, y, null, t, t.haveBy, t.coming);
            }
        } else for (ForgeTodo.Row r : todo().roots) addTree(l, y, r);
        lines = l;
        contentH = y[0];
    }

    private void addTree(List<Line> l, int[] y, ForgeTodo.Row r) {
        add(l, y, r, null, r.haveBy, r.coming);
        if (!r.collapsed()) for (ForgeTodo.Row k : r.kids) addTree(l, y, k);
    }

    private static void add(List<Line> l, int[] y, ForgeTodo.Row r, ForgeTodo.Total t, long[] by, long coming) {
        List<ForgeTodo.Source> places = new ArrayList<>();
        for (ForgeTodo.Source s : ForgeTodo.Source.values()) if (by[s.ordinal()] > 0) places.add(s);
        int h = 21 + 9 * places.size() + (coming > 0 ? 9 : 0);
        l.add(new Line(y[0], h, r, t, null, places));
        y[0] += h;
    }

    // ---------------------------------------------------------------- drawing

    @Override protected void body(GuiGraphicsExtractor g, int w, int h, int mx, int my, boolean over, float partial, List<Component> tip) {
        int top = HEAD, bottom = h - foot();
        if (picking) drawPicker(g, w, top, bottom, mx, my, over, partial, tip);
        else drawList(g, w, top, bottom, mx, my, over, tip);
        if (tipLines > 0) drawTips(g, w, bottom, mx, my, over, tip);
        drawFooter(g, w, h, mx, my, over, tip);
    }

    private void drawList(GuiGraphicsExtractor g, int w, int top, int bottom, int mx, int my, boolean over, List<Component> tip) {
        ForgeState.Profile p = todo().profile();
        int bw = (w - 8) / 3;
        button(g, 3, 16, w - 8 - 2 * bw + 1, 12, mc.font.width("+ Add item") <= bw - 2 ? "+ Add item" : "+ Add", mx, my, over, false, this::openPicker);
        button(g, w - 4 - 2 * bw + 1, 16, bw - 1, 12, "List", mx, my, over, !p.totals, () -> { p.totals = false; p.scroll = 0; feature.dirty(); });
        button(g, w - 3 - bw + 1, 16, bw - 1, 12, "Totals", mx, my, over, p.totals, () -> { p.totals = true; p.scroll = 0; feature.dirty(); });

        int view = bottom - top;
        p.scroll = Math.max(0, Math.min(p.scroll, contentH - view));
        int off = (int) p.scroll;
        if (lines.isEmpty()) {
            String msg = p.targets.isEmpty() ? "Nothing on the list. Press + Add item and pick what you want to forge." : "Everything is done.";
            g.textWithWordWrap(mc.font, Component.literal(msg), 6, top + 6, w - 12, GREY);
            return;
        }
        boolean inView = over && my >= top && my < bottom;
        g.enableScissor(1, top, w - 1, bottom);
        for (Line l : lines) {
            int y = top + l.y - off;
            if (y + l.h <= top || y >= bottom) continue;
            if (l.header != null) { g.text(mc.font, l.header, 4, y + 3, GOLD, true); continue; }
            boolean hov = inView && my >= y && my < y + l.h && mx < w - 4;
            if (l.row != null) drawRow(g, l, y, w, top, bottom, mx, my, hov, tip); else drawTotal(g, l, y, w, top, bottom, mx, hov, tip);
        }
        g.disableScissor();
        scrollbar(g, w, top, view, contentH, off);
    }

    private void drawRow(GuiGraphicsExtractor g, Line l, int y, int w, int top, int bottom, int mx, int my, boolean hov, List<Component> tip) {
        ForgeTodo.Row r = l.row;
        int x = 3 + Math.min(r.depth, 6) * (w < 150 ? 5 : 8), right = w - 5;
        if (r.depth == 0) g.fill(1, y, right + 1, y + l.h, 0x30FFAA00);
        if (hov) g.fill(1, y, right + 1, y + l.h, 0x30FFFFFF);

        // buttons first in the list, so they win over the row behind them
        if (r.parent == null) {
            int bx = right - 11, by = y + 11;
            smallButton(g, bx, by, "x", RED, mx, my, top, bottom, () -> removeTarget(r.target), null);
            boolean shift = mc.hasShiftDown();
            smallButton(g, bx - 11, by, "+", WHITE, mx, my, top, bottom, () -> { todo().setAmount(r.target, r.target.amount + (shift ? 10 : 1)); feature.dirty(); }, null);
            smallButton(g, bx - 22, by, "-", WHITE, mx, my, top, bottom, () -> { todo().setAmount(r.target, r.target.amount - (shift ? 10 : 1)); feature.dirty(); }, null);
        }
        if (!r.kids.isEmpty()) {
            g.text(mc.font, r.collapsed() ? "\u25b6" : "\u25bc", x, y + 6, hov ? WHITE : GREY, false);
            rowHit(x - 2, y, x + 9, y + 21, top, bottom, () -> { todo().toggleCollapsed(r); feature.collapseVersion++; feature.dirty(); }, null);
        }
        checkbox(g, x + 9, y + 6, r.done);
        g.item(SkyblockItems.stack(r.id), x + 20, y + 2);

        int tx = x + 39, room = right - tx;
        name(g, r.id, tx, y + 2, room, r.done);
        int line2 = r.parent == null ? room - 34 : room;
        String amount = r.done ? "\u2714 " + ForgeTodo.num(r.implied || r.need == 0 ? r.full : r.need) : ForgeTodo.num(r.have) + " / " + ForgeTodo.num(r.need);
        amounts(g, amount, tag(r.id, r.recipe), r.done, r.have, r.need, r.forge(), tx, y + 12, line2);
        places(g, l, r.id, r.haveBy, r.coming, tx, y + 21, room);

        rowHit(1, y, right + 1, y + l.h, top, bottom, () -> { todo().toggle(r); feature.dirty(); }, () -> { todo().backToAuto(r); feature.dirty(); });
        if (hov) tooltip(tip, r.id, r.recipe, r.crafts, r.mark != null && !r.implied ? (r.mark ? "Checked by hand" : "Unchecked by hand, auto count is off here") : null);
    }

    private void drawTotal(GuiGraphicsExtractor g, Line l, int y, int w, int top, int bottom, int mx, boolean hov, List<Component> tip) {
        ForgeTodo.Total t = l.total;
        int right = w - 5;
        if (hov) g.fill(1, y, right + 1, y + l.h, 0x30FFFFFF);
        checkbox(g, 4, y + 6, false);
        g.item(SkyblockItems.stack(t.id), 15, y + 2);
        int tx = 34, room = right - tx;
        ForgeData.Recipe rec = t.forge ? todo().data().recipes.get(t.id) : null;
        name(g, t.id, tx, y + 2, room, false);
        amounts(g, ForgeTodo.num(t.have) + " / " + ForgeTodo.num(t.need), tag(t.id, rec), false, t.have, t.need, t.forge, tx, y + 12, room);
        places(g, l, t.id, t.haveBy, t.coming, tx, y + 21, room);
        rowHit(1, y, right + 1, y + l.h, top, bottom, () -> checkAll(t.id), null);
        if (hov) tooltip(tip, t.id, rec, t.crafts, null);
    }

    private void name(GuiGraphicsExtractor g, String id, int x, int y, int room, boolean done) {
        String s = fit(todo().data().plainName(id), room);
        if (done) g.fill(x - 2, y + 4, x + mc.font.width(s) + 1, y + 5, 0xFF2F9E2F); // behind the letters, so the name stays readable
        g.text(mc.font, s, x, y, done ? GREEN : color(id), !done);
    }

    private int color(String id) {
        if (id.equals(ForgeData.COINS)) return GOLD;
        ForgeData.ItemInfo i = todo().data().item(id);
        return i == null ? WHITE : Ui.rarity(i.name);
    }

    private String tag(String id, ForgeData.Recipe r) {
        return r != null ? "Forge " + ForgeTodo.time(todo().seconds(r)) : id.equals(ForgeData.COINS) ? "Coins" : "Collect / Craft";
    }

    private void amounts(GuiGraphicsExtractor g, String amount, String tag, boolean done, long have, long need, boolean forge, int x, int y, int room) {
        int aw = mc.font.width(amount);
        g.text(mc.font, amount, x, y, done || have >= need ? GREEN : have > 0 ? YELLOW : GREY, false);
        if (room - aw > 14) g.text(mc.font, fit(tag, room - aw - 6), x + aw + 6, y, done ? DARK : forge ? GOLD : AQUA, false);
    }

    /** "1,200 in sacks (last seen 5m ago)" */
    private void places(GuiGraphicsExtractor g, Line l, String id, long[] by, long coming, int x, int y, int room) {
        for (ForgeTodo.Source s : l.places) {
            long seen = OwnedItems.seen(s, id, todo().profile());
            String t = ForgeTodo.num(by[s.ordinal()]) + " " + s.text, ago = seen > 0 ? OwnedItems.ago(seen) : null;
            String full = ago == null ? t : t + " (last seen " + ago + ")";
            if (mc.font.width(full) > room) full = t + " (" + ago + ")"; // narrow panel
            g.text(mc.font, fit(full, room), x, y, HAVE, false);
            y += 9;
        }
        if (coming > 0) g.text(mc.font, fit(inForge(id, coming), room), x, y, 0xFFE8B95A, false);
    }

    /** "5 in the forge (done in 4h 2m)" */
    private String inForge(String id, long n) {
        long now = System.currentTimeMillis(), end = 0;
        for (ForgeState.Busy b : todo().profile().busy) if (b.id.equals(id)) end = Math.max(end, b.end);
        return ForgeTodo.num(n) + (end <= now ? " ready in the forge" : " in the forge (done in " + ForgeTodo.time((end - now) / 1000.0) + ")");
    }

    /** A few lines with what is useful to forge next. Only a hint: nothing is started or picked for the player. */
    private void drawTips(GuiGraphicsExtractor g, int w, int y, int mx, int my, boolean over, List<Component> tip) {
        g.fill(1, y, w - 1, y + 14 + 10 * tipLines, Ui.PANEL);
        g.fill(1, y, w - 1, y + 1, Ui.LINE);
        g.text(mc.font, "Tips", 4, y + 4, GOLD, false);
        boolean ho = over && mx >= w - 12 && mx < w - 2 && my >= y + 2 && my < y + 13;
        g.text(mc.font, "x", w - 9, y + 3, ho ? WHITE : DARK, false);
        hits.add(new Hit(w - 12, y + 2, w - 2, y + 13, () -> {
            PopupConfig.I.forgeTips = false; PopupConfig.save();
            toast("Tips are off (/sadecebar turns them on)", () -> { PopupConfig.I.forgeTips = true; PopupConfig.save(); });
        }, null));
        if (ho) tip.add(Component.literal("Hide the tips"));

        ForgeState.Profile p = todo().profile();
        long now = System.currentTimeMillis(), next = Long.MAX_VALUE;
        int ready = 0;
        for (ForgeState.Busy b : p.busy) if (b.end <= now) ready++; else next = Math.min(next, b.end);
        String slots = p.slots == 0 ? "" : ready > 0 ? ready + " to collect" + (p.slots > p.busy.size() ? ", " + (p.slots - p.busy.size()) + " free" : "") : p.slots > p.busy.size() ? p.slots - p.busy.size() + " of " + p.slots + " slots free"
                : "all " + p.slots + " slots full, next in " + ForgeTodo.time((next - now) / 1000.0);
        int sx = 4 + mc.font.width("Tips") + 8;
        slots = fit(slots, w - 14 - sx);
        g.text(mc.font, slots, w - 14 - mc.font.width(slots), y + 4, ready > 0 ? GREEN : GREY, false);

        List<ForgeTodo.Tip> tips = todo().tips;
        if (tips.isEmpty()) { g.text(mc.font, fit("Everything you still need is in the forge", w - 8), 4, y + 14, WHITE, false); return; }
        for (int i = 0; i < tipLines && i < tips.size(); i++) {
            ForgeTodo.Tip t = tips.get(i);
            int ty = y + 13 + 10 * i;
            boolean hov = over && my >= ty && my < ty + 10;
            if (hov) g.fill(1, ty, w - 1, ty + 10, 0x30FFFFFF);
            String name = ForgeTodo.num(t.count) + "x " + todo().data().plainName(t.id), note;
            if (t.ready >= t.count) note = "you have everything";
            else if (t.ready > 0) note = "enough for " + ForgeTodo.num(t.ready);
            else {
                var m = t.missing.entrySet().iterator().next();
                note = "get " + ForgeTodo.num(m.getValue()) + " " + todo().data().plainName(m.getKey()).replace("Enchanted ", "Ench. ") + (t.missing.size() > 1 ? " +" + (t.missing.size() - 1) : "");
            }
            name = fit(name, w - 8);
            g.text(mc.font, name, 4, ty + 1, color(t.id), false);
            int nx = 4 + mc.font.width(name) + 6;
            if (w - 4 - nx > 30) g.text(mc.font, fit(note, w - 4 - nx), nx, ty + 1, t.ready > 0 ? HAVE : GREY, false);
            hits.add(new Hit(1, ty, w - 1, ty + 10, () -> show(t.row), null));
            if (!hov) continue;
            tip.add(Component.literal("You could forge this next: " + ForgeTodo.num(t.count) + "x " + todo().data().plainName(t.id)).withColor(color(t.id)));
            tip.add(Component.literal(todo().forgeTime(t.row.recipe, t.count)).withColor(GOLD));
            if (t.ready > 0) tip.add(Component.literal("You have the parts for " + ForgeTodo.num(t.ready) + " of them").withColor(GREEN));
            t.missing.forEach((id, n) -> tip.add(Component.literal("Still missing: " + ForgeTodo.num(n) + " " + todo().data().plainName(id)).withColor(GREY)));
            tip.add(Component.literal("Click: show it in the list").withColor(DARK));
        }
    }

    /** Opens the list down to this row and scrolls to it. */
    private void show(ForgeTodo.Row r) {
        todo().profile().totals = false;
        todo().reveal(r);
        linesFor = -1;
        rebuildLines(0);
        for (Line l : lines) if (l.row == r) todo().profile().scroll = l.y - 21;
        linesFor = -1;
        feature.collapseVersion++;
        feature.dirty();
    }

    private void tooltip(List<Component> tip, String id, ForgeData.Recipe r, long crafts, String note) {
        tip.addAll(Screen.getTooltipFromItem(mc, SkyblockItems.stack(id)));
        List<OwnedItems.Place> places = OwnedItems.places(id, feature.inventory(), todo().profile());
        tip.add(Component.empty());
        if (r != null) tip.add(Component.literal(todo().forgeTime(r, crafts)).withColor(GOLD));
        if (!id.equals(ForgeData.COINS)) {
            if (places.isEmpty()) tip.add(Component.literal("You have none (inventory and opened storage)").withColor(DARK));
            for (OwnedItems.Place p : places) tip.add(Component.literal("You have " + ForgeTodo.num(p.amount()) + " " + p.text() + (p.seen() > 0 ? " (last seen " + OwnedItems.ago(p.seen()) + ")" : "")).withColor(GREEN));
        }
        if (note != null) tip.add(Component.literal(note + " (right-click: use auto count)").withColor(YELLOW));
    }

    private void drawFooter(GuiGraphicsExtractor g, int w, int h, int mx, int my, boolean over, List<Component> tip) {
        int y = h - FOOT + 2;
        g.fill(1, h - FOOT, w - 1, h - FOOT + 1, Ui.LINE);
        if (!drawToast(g, w, y, mx, my, over)) {
            double qf = feature.quickForge();
            Mayor.Result mayor = Mayor.now;
            boolean cole = mayor != null && mayor.holder() != null, read = todo().profile().quickForge >= 0;
            int n = todo().slots();
            String t = "Forge time (" + n + (n == 1 ? " slot): " : " slots): ") + ForgeTodo.time(todo().slotSeconds), q = "  Quick Forge " + trim(qf) + "%";
            if (cole) q = qf > 0 ? "  Quick Forge + " + mayor.holder() : "  " + mayor.holder();
            else if (qf <= 0) q = "";
            if (mc.font.width(t) > w - 8) t = "Forge: " + ForgeTodo.time(todo().slotSeconds);
            g.text(mc.font, fit(t, w - 8), 4, y + 2, GOLD, false);
            int tw = mc.font.width(t);
            if (tw + mc.font.width(q) <= w - 8) g.text(mc.font, q, 4 + tw, y + 2, DARK, false);
            if (over && my >= y && my < y + 11) {
                tip.add(Component.literal("Time to forge everything still open when all " + n + " slots are refilled right away"));
                tip.add(Component.literal("In one slot only: " + ForgeTodo.time(todo().forgeSeconds)).withColor(GREY));
                if (todo().profile().slots == 0) tip.add(Component.literal("Open The Forge menu once, so your real number of slots is known").withColor(YELLOW));
                tip.add(Component.literal("Quick Forge: " + trim(qf) + "%" + (read ? "  (from your Heart of the Mountain)" : "")).withColor(read ? GREEN : GREY));
                if (!read) tip.add(Component.literal("Open /hotm once with Quick Forge on the screen and it is read for you").withColor(YELLOW));
                if (mayor != null) tip.add(Component.literal("Mayor " + mayor.mayor() + ": " + mayor.text()).withColor(cole ? GREEN : GREY));
            }
        }
        int half = (w - 7) / 2;
        button(g, 3, h - 13, half, 11, w < 150 ? "Clear done" : "Clear completed", mx, my, over, false, this::clearCompleted);
        String st = feature.updateStatus();
        button(g, w - 3 - half, h - 13, half, 11, st != null ? st : w < 150 ? "Update" : "Update recipes", mx, my, over, false, feature::updateData);
        if (over && my >= h - 13 && mx >= w - 3 - half) {
            tip.add(Component.literal("Downloads the newest recipe data from GitHub"));
            tip.add(Component.literal(todo().data().recipes.size() + " forge recipes, data from " + (todo().data().date.length() >= 10 ? todo().data().date.substring(0, 10) : "?")).withColor(GREY));
            tip.add(Component.literal(RepoImport.CREDIT).withColor(DARK));
        }
    }

    private static String trim(double d) { return ForgeTodo.trim(d); }

    // ---------------------------------------------------------------- item picker

    @Override protected void openPicker() {
        super.openPicker();
        foundFor = null;
    }

    private void drawPicker(GuiGraphicsExtractor g, int w, int top, int bottom, int mx, int my, boolean over, float partial, List<Component> tip) {
        button(g, 3, 16, 12, 12, "<", mx, my, over, false, this::closePicker);
        searchBox(g, 17, w - 20, mx, my, partial, "Search...");

        String q = search.getValue().toLowerCase(Locale.ROOT).trim();
        ForgeData d = todo().data();
        if (!q.equals(foundFor) || foundIn != d) {
            foundFor = q; foundIn = d; pickScroll = 0;
            found = d.recipes.keySet().stream().filter(id -> {
                String n = d.plainName(id).toLowerCase(Locale.ROOT);
                for (String word : q.split("\\s+")) if (!n.contains(word)) return false;
                return true;
            }).sorted(Comparator.comparing(d::plainName, String.CASE_INSENSITIVE_ORDER)).toList();
        }
        int view = bottom - top, content = found.size() * 19;
        pickScroll = Math.max(0, Math.min(pickScroll, content - view));
        if (found.isEmpty()) { g.text(mc.font, "No forge item found", 6, top + 6, GREY, false); return; }
        boolean inView = over && my >= top && my < bottom;
        g.enableScissor(1, top, w - 1, bottom);
        for (int i = (int) pickScroll / 19; i < found.size(); i++) {
            int y = top + i * 19 - (int) pickScroll;
            if (y >= bottom) break;
            String id = found.get(i);
            boolean hov = inView && my >= y && my < y + 19 && mx < w - 4;
            if (hov) g.fill(1, y, w - 4, y + 19, 0x40FFFFFF);
            g.item(SkyblockItems.stack(id), 4, y + 1);
            String t = ForgeTodo.time(todo().seconds(d.recipes.get(id)));
            int tw = w >= 150 ? mc.font.width(t) + 8 : 0;
            g.text(mc.font, fit(d.plainName(id), w - 30 - tw), 24, y + 5, color(id), true);
            if (tw > 0) g.text(mc.font, t, w - 6 - mc.font.width(t), y + 5, DARK, false);
            rowHit(1, y, w - 4, y + 19, top, bottom, () -> { feature.addTarget(id); if (!mc.hasShiftDown()) { picking = false; showTarget(id); } }, null);
            if (hov) {
                tooltip(tip, id, d.recipes.get(id), 1, null);
                tip.add(Component.literal("Click: add   Shift-click: add and keep this list open").withColor(YELLOW));
            }
        }
        g.disableScissor();
        scrollbar(g, w, top, view, content, (int) pickScroll);
    }

    private void showTarget(String id) {
        ForgeState.Profile p = todo().profile();
        p.totals = false;
        linesFor = -1;
        rebuildLines(0);
        for (Line l : lines) if (l.row != null && l.row.parent == null && l.row.id.equals(id)) p.scroll = l.y;
        linesFor = -1;
        feature.dirty();
    }

    // ---------------------------------------------------------------- actions with undo

    private void removeTarget(ForgeState.Target t) {
        withUndo("Removed " + todo().data().plainName(t.id), () -> todo().remove(t));
    }

    private void clearCompleted() {
        int[] n = {0};
        withUndo("", () -> n[0] = todo().clearCompleted());
        if (n[0] == 0) toast("No finished items to clear", null);
        else toast = "Cleared " + n[0] + " finished";
    }

    private void withUndo(String text, Runnable change) {
        ForgeState.Profile p = todo().profile();
        List<ForgeState.Target> before = new ArrayList<>(p.targets);
        change.run();
        feature.dirty();
        toast(text, () -> {
            for (int i = 0; i < before.size(); i++) if (!p.targets.contains(before.get(i))) p.targets.add(Math.min(i, p.targets.size()), before.get(i));
            if (todo().profile() == p) todo().recompute();
            feature.dirty();
        });
    }

    private void checkAll(String id) {
        List<ForgeState.Target> targets = new ArrayList<>(todo().profile().targets);
        List<java.util.Map<String, Boolean>> marks = new ArrayList<>();
        for (ForgeState.Target t : targets) marks.add(new java.util.LinkedHashMap<>(t.marks));
        todo().checkAll(id);
        feature.dirty();
        toast("Checked off " + todo().data().plainName(id), () -> {
            for (int i = 0; i < targets.size(); i++) targets.get(i).marks = marks.get(i);
            todo().recompute();
            feature.dirty();
        });
    }
}
