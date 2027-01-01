package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.forge.ForgeTodo;
import dev.sadecebar.drills.forge.OwnedItems;
import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.mixin.ContainerScreenAccessor;
import dev.sadecebar.drills.popup.PopupConfig;
import dev.sadecebar.drills.shards.ShardData.Shard;
import dev.sadecebar.drills.shards.ShardState.Target;
import dev.sadecebar.drills.ui.SidePanel;
import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The shard to-do list to the right of the Hunting Box, the Attribute Menu and the fusion menus: what to hunt and what to fuse. */
public final class ShardPanel extends SidePanel {
    private static final int HEAD = 42, FOOT = 27, PICK_H = 21;
    private static final String[] ORDER = {"Fastest", "Fewest", "Name"};

    private enum Kind { HEADER, TARGET, HUNT, USE, HAND, FUSE, NOTE, LOST, SPARE, MAKE }
    private record Line(int y, int h, Kind kind, Object what, String text, int color) {}

    private final ShardFeature feature;
    private List<Line> lines = List.of();
    private List<Shard> found = List.of();
    private String foundFor;
    /** The tick the panel was drawn last. */
    private int drawn;
    private boolean highlight;
    private ShardExtra extras;
    private String extrasFor;
    /** The fusion of extra shards that is marked in the menu, or null for the first one. */
    private String chosen;
    private static final int CELL = 40, SPARE_ROWS = 3;

    ShardPanel(ShardFeature feature) { this.feature = feature; }

    private ShardState.Profile p() { return feature.profile(); }
    private static ShardData data() { return ShardData.current; }

    @Override protected int head() { return picking ? 31 : HEAD; }
    @Override protected int foot() { return FOOT; }
    @Override protected String title() { return "Shard to-do"; }
    @Override protected String shortTitle() { return "Shards"; }
    @Override protected boolean minimized() { return PopupConfig.I.shardMinimized; }
    @Override protected void minimize(boolean on) { PopupConfig.I.shardMinimized = on; PopupConfig.save(); }
    @Override protected double scrolled() { return p().scroll; }
    @Override protected void scrollTo(double to) { p().scroll = to; feature.dirty(); }
    @Override protected int pickHeight() { return found.size() * PICK_H; }
    @Override protected boolean alwaysTyping() { return false; }
    @Override protected void openPicker() { super.openPicker(); foundFor = null; }
    @Override protected void enter() { if (found.size() == 1 || !found.isEmpty() && exact(found.get(0), search.getValue().toLowerCase(Locale.ROOT).trim())) pick(found.get(0), false); }
    private static boolean exact(Shard s, String q) { return s.name.equalsIgnoreCase(q) || s.attribute.equalsIgnoreCase(q); }

    static int color(Shard s) {
        return switch (s.rarity) { case COMMON -> WHITE; case UNCOMMON -> GREEN; case RARE -> 0xFF7A7AFF; case EPIC -> 0xFFD04AD0; case LEGENDARY -> GOLD; };
    }
    static ItemStack icon(Shard s) { return SkyblockItems.stack(data().items, s.item); }
    private static String num(long n) { return ForgeTodo.num(n); }

    // ---------------------------------------------------------------- what is in the list

    @Override protected void prepare(AbstractContainerScreen<?> screen) {
        highlight = false;
        // a newly opened menu starts with the to-do page; the next page of a menu follows at once and keeps the picker
        if (feature.ticks - drawn > 20) closePicker();
        drawn = feature.ticks;
        ShardData d = data();
        if (d == null) { lines = List.of(); contentH = 0; return; }
        ShardState.Profile p = p();
        List<Line> l = new ArrayList<>();
        int[] y = {0};
        extras(d, p);
        if (p.extraView) { extraLines(l, y, d); lines = l; contentH = y[0]; return; }
        for (Target t : p.targets) { Shard s = d.get(t.shard); if (s != null) add(l, y, 21 + 9 * notes(d, p, t, s).size() + 3, Kind.TARGET, t, null, 0); }
        ShardPlan plan = feature.plan();
        if (plan != null && !p.targets.isEmpty()) if (p.fuseView) fuseLines(l, y, plan, screen); else huntLines(l, y, plan, p);
        lines = l;
        contentH = y[0];
    }

    private static void add(List<Line> l, int[] y, int h, Kind k, Object what, String text, int color) { l.add(new Line(y[0], h, k, what, text, color)); y[0] += h; }

    /** Works it out again when something changed. */
    private void extras(ShardData d, ShardState.Profile p) {
        ShardPlan plan = feature.plan();
        if (plan == null) { extras = null; extrasFor = null; return; }
        String key = System.identityHashCode(plan) + "|" + System.identityHashCode(d) + "|" + p.owned + p.extra + p.toMax.hashCode() + p.targets.size();
        if (key.equals(extrasFor)) return;
        extrasFor = key;
        extras = new ShardExtra(d, p, plan);
    }
    private int inner() { return pw > 0 && !minimized() ? (int) (pw / scale) : MAX_W; }

    private void extraLines(List<Line> l, int[] y, ShardData d) {
        if (extras == null) return;
        if (!extras.spare.isEmpty()) {
            int row = Math.max(1, (inner() - 8) / CELL);
            add(l, y, 13, Kind.HEADER, null, "Your extra shards (maxed)", GREEN);
            add(l, y, 18 * Math.min(SPARE_ROWS, (extras.spare.size() + row - 1) / row) + 2, Kind.SPARE, null, null, 0);
        }
        if (extras.makes.isEmpty()) { if (!extras.spare.isEmpty()) add(l, y, 13, Kind.NOTE, null, "No fusion for something you still need", GREY); return; }
        add(l, y, 13, Kind.HEADER, null, "You can make (" + extras.makes.size() + "), hardest first", GOLD);
        for (ShardExtra.Make m : extras.makes) add(l, y, 42 + 9 * effect(d, m.out(), inner()).size(), Kind.MAKE, m, null, 0);
    }
    /** What the shard is good for, in as many lines as it needs. */
    private List<net.minecraft.util.FormattedCharSequence> effect(ShardData d, Shard s, int w) {
        String t = ShardExtra.effect(d, s);
        return mc.font.split(Component.literal(s.attribute).withColor(AQUA).append(Component.literal(t.isEmpty() ? "" : ", each level: " + t).withColor(GREY)), w - 12);
    }

    private void huntLines(List<Line> l, int[] y, ShardPlan plan, ShardState.Profile p) {
        List<ShardPlan.Hunt> open = new ArrayList<>(plan.hunts.stream().filter(h -> h.left() > 0).toList());
        if (p.byPlace) open.sort(Comparator.comparing((ShardPlan.Hunt h) -> how(h.shard())).thenComparing(h -> -h.hours()));
        double hours = 0;
        for (ShardPlan.Hunt h : open) hours += h.hours();
        if (!open.isEmpty()) {
            add(l, y, 13, Kind.HEADER, "sort", "To hunt (" + open.size() + ")  " + ShardPlan.time(hours), GOLD);
            for (ShardPlan.Hunt h : open) add(l, y, how(h.shard()).isEmpty() ? 21 : 30, Kind.HUNT, h, null, 0);
        }
        for (Shard s : plan.impossible) add(l, y, 21, Kind.LOST, s, s.fusionData ? "No known way with these settings" : "No fusion data yet", RED);
        if (!plan.uses.isEmpty()) {
            add(l, y, 13, Kind.HEADER, null, "You have, use it (" + plan.uses.size() + ")", GREEN);
            for (ShardPlan.Use u : plan.uses) add(l, y, 21, Kind.USE, u, null, 0);
        }
        if (!p.extra.isEmpty()) {
            add(l, y, 13, Kind.HEADER, null, "Checked by hand", GREY);
            for (Map.Entry<String, Integer> e : p.extra.entrySet()) if (data().get(e.getKey()) != null) add(l, y, 21, Kind.HAND, data().get(e.getKey()), num(e.getValue()) + " more than your box shows", DARK);
        }
        if (open.isEmpty() && plan.impossible.isEmpty()) add(l, y, 13, Kind.NOTE, null, plan.fuses.isEmpty() ? "You have all the shards you need" : "Nothing to hunt, open the Fuse list", GREEN);
    }

    private void fuseLines(List<Line> l, int[] y, ShardPlan plan, AbstractContainerScreen<?> screen) {
        if (plan.fuses.isEmpty()) { add(l, y, 13, Kind.NOTE, null, "Nothing to fuse, hunting is faster", GREY); return; }
        add(l, y, 13, Kind.HEADER, null, "To fuse, in this order (" + plan.fuses.size() + ")", GOLD);
        for (ShardPlan.Fuse f : plan.fuses) add(l, y, 39, Kind.FUSE, f, null, 0);
    }

    /** What is in the way of this target. */
    private List<Component> notes(ShardData d, ShardState.Profile p, Target t, Shard s) {
        List<Component> n = new ArrayList<>();
        if (s.hunting > 0 && p.huntingLevel < s.hunting) n.add(Component.literal("Requires Hunting " + s.hunting).withColor(p.huntingLevel > 0 ? RED : GREY));
        ShardPlan plan = feature.plan();
        if (plan != null && plan.impossible.contains(s)) n.add(Component.literal(s.fusionData ? "No known way to get it" : "No fusion data yet").withColor(RED));
        return n;
    }

    /** First way to hunt it; "Fusing..." is not hunting. */
    static String how(Shard s) { for (String h : s.howToHunt) if (!h.startsWith("Fus")) return h; return ""; }

    private static int canFuse(ShardState.Profile p, ShardPlan.Fuse f) {
        Shard a = data().shards.get(f.recipe().a()), b = data().shards.get(f.recipe().b());
        if (a.fuse <= 0 || b.fuse <= 0) return 0;
        return Math.min(f.crafts(), a == b ? p.owned(a) / (2 * a.fuse) : Math.min(p.owned(a) / a.fuse, p.owned(b) / b.fuse));
    }
    private static String key(ShardPlan.Fuse f) { return data().shards.get(f.recipe().a()).id + "+" + data().shards.get(f.recipe().b()).id + ">" + f.out().id; }
    private static boolean checked(ShardState.Profile p, ShardPlan.Fuse f) { return p.fused.getOrDefault(key(f), -1) == f.crafts(); }

    // ---------------------------------------------------------------- drawing

    @Override public void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.draw(screen, g, mouseX, mouseY, partial);
        if (visible && !minimized() && ShardMenus.fusion(ForgeFeature.title(screen))) markSlots(screen, g);
    }

    /** In the fusion menus: a frame around the two shards of the next fusion. */
    private void markSlots(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
        ShardPlan plan = feature.plan();
        if (plan == null) return;
        if (p().extraView) { if (marked() != null) mark(screen, g, marked().best().recipe()); return; }
        for (ShardPlan.Fuse f : plan.fuses) if (!checked(p(), f) && canFuse(p(), f) > 0) { mark(screen, g, f.recipe()); return; }
    }
    /** The clicked fusion, or the first one. */
    private ShardExtra.Make marked() {
        if (extras == null || extras.makes.isEmpty()) return null;
        for (ShardExtra.Make m : extras.makes) if (m.out().id.equals(chosen)) return m;
        return extras.makes.getFirst();
    }
    private void mark(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, ShardData.Recipe r) {
        ContainerScreenAccessor a = (ContainerScreenAccessor) screen;
        for (Slot sl : screen.getMenu().slots) {
            if (sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
            Shard s = ShardMenus.shard(data(), sl.getItem());
            if (s == null || s.index != r.a() && s.index != r.b()) continue;
            int x = a.sadecebar$left() + sl.x, y = a.sadecebar$top() + sl.y;
            g.outline(x - 1, y - 1, 18, 18, GREEN);
            g.outline(x - 2, y - 2, 20, 20, 0xA0208020);
            highlight = true;
        }
    }

    @Override protected void body(GuiGraphicsExtractor g, int w, int h, int mx, int my, boolean over, float partial, List<Component> tip) {
        if (data() == null) { g.text(mc.font, "Loading the shard data...", 6, 20, GREY, false); return; }
        int top = head(), bottom = h - FOOT;
        if (picking) drawPicker(g, w, top, bottom, mx, my, over, partial, tip);
        else drawList(g, w, top, bottom, mx, my, over, tip);
        drawFooter(g, w, h, mx, my, over, tip);
    }

    private void drawList(GuiGraphicsExtractor g, int w, int top, int bottom, int mx, int my, boolean over, List<Component> tip) {
        ShardState.Profile p = p();
        ShardPlan plan = feature.plan();
        int bw = (w - 9) / 4;
        button(g, 3, 16, w - 9 - 3 * bw + 1, 12, mc.font.width("+ Add shard") <= bw - 2 ? "+ Add shard" : "+ Add", mx, my, over, false, this::openPicker);
        long hunts = plan == null ? 0 : plan.hunts.stream().filter(x -> x.left() > 0).count(), fuses = plan == null ? 0 : plan.fuses.size();
        button(g, w - 5 - 3 * bw + 1, 16, bw - 1, 12, hunts > 0 ? "Hunt " + hunts : "Hunt", mx, my, over, !p.fuseView && !p.extraView, () -> view(false, false));
        button(g, w - 4 - 2 * bw + 1, 16, bw - 1, 12, fuses > 0 ? "Fuse " + fuses : "Fuse", mx, my, over, p.fuseView && !p.extraView, () -> view(true, false));
        int extra = extras == null ? 0 : extras.makes.size();
        button(g, w - 3 - bw + 1, 16, bw - 1, 12, extra > 0 && mc.font.width("Extras " + extra) <= bw - 2 ? "Extras " + extra : "Extras", mx, my, over, p.extraView, () -> view(false, true));
        drawStats(g, w, mx, my, over, tip);

        int view = bottom - top;
        p.scroll = Math.max(0, Math.min(p.scroll, contentH - view));
        int off = (int) p.scroll;
        if (lines.isEmpty()) {
            g.textWithWordWrap(mc.font, Component.literal(!p.extraView ? "Nothing on the list. Press + Add shard and pick what you want to max." : missing(p) != null ? missing(p) + ", then this shows what your extra shards can make." : extras == null ? "Working it out..." : "No extra shards. Shards of maxed attributes show up here."), 6, top + 6, w - 12, GREY);
            return;
        }
        boolean inView = over && my >= top && my < bottom;
        g.enableScissor(1, top, w - 1, bottom);
        int step = 0;
        for (Line l : lines) {
            if (l.kind == Kind.FUSE) step++;
            int y = top + l.y - off, right = w - 5;
            if (y + l.h <= top || y >= bottom) continue;
            boolean hov = inView && my >= y && my < y + l.h && mx < w - 4;
            if (hov && l.kind != Kind.HEADER && l.kind != Kind.NOTE && l.kind != Kind.SPARE) g.fill(1, y, right + 1, y + l.h, 0x30FFFFFF);
            switch (l.kind) {
                case HEADER -> {
                    g.text(mc.font, l.text, 4, y + 3, l.color, true);
                    if (l.what != null) {
                        String s = p.byPlace ? "by place" : "by time";
                        int sx = right - mc.font.width(s);
                        if (sx > 10 + mc.font.width(l.text)) {
                            g.text(mc.font, s, sx, y + 3, hov && mx >= sx - 3 ? WHITE : DARK, false);
                            rowHit(sx - 3, y, right, y + l.h, top, bottom, () -> { p.byPlace = !p.byPlace; feature.dirty(); }, null);
                        }
                    }
                }
                case NOTE -> g.text(mc.font, fit(l.text, w - 10), 4, y + 3, l.color, false);
                case TARGET -> drawTarget(g, l, y, w, top, bottom, mx, my, hov, tip);
                case HUNT -> drawHunt(g, l, y, w, top, bottom, hov, tip);
                case FUSE -> drawFuse(g, l, step, y, w, top, bottom, mx, hov, tip);
                case USE -> {
                    ShardPlan.Use u = (ShardPlan.Use) l.what;
                    simple(g, u.shard(), y, w, "Use " + num(u.count()) + " of your " + num(p.owned(u.shard())), HAVE);
                    if (hov) tooltip(tip, u.shard(), null);
                }
                case HAND -> {
                    Shard s = (Shard) l.what;
                    checkbox(g, 4, y + 6, true);
                    simple(g, s, y, w, l.text, l.color);
                    rowHit(1, y, right + 1, y + l.h, top, bottom, () -> { p.extra.remove(s.id); feature.dirty(); }, null);
                    if (hov) tooltip(tip, s, "Click: uncheck");
                }
                case SPARE -> {
                    int row = Math.max(1, (w - 8) / CELL), i = 0, room = row * SPARE_ROWS, all = extras.spare.size();
                    for (Map.Entry<Shard, Integer> e : extras.spare.entrySet()) {
                        if (all > room && i == room - Math.min(2, row)) { g.text(mc.font, "+" + (all - i) + " more", 4 + i % row * CELL, y + i / row * 18 + 5, GREY, false); break; }
                        int x = 4 + i % row * CELL, cy = y + i++ / row * 18;
                        boolean enough = e.getValue() >= e.getKey().fuse;
                        g.item(icon(e.getKey()), x, cy);
                        g.text(mc.font, num(e.getValue()), x + 18, cy + 5, enough ? WHITE : DARK, false);
                        if (inView && mx >= x && mx < x + CELL && my >= cy && my < cy + 18) tooltip(tip, e.getKey(), enough ? null : e.getKey().fuse + " are needed for one fusion");
                    }
                }
                case MAKE -> drawMake(g, l, y, w, top, bottom, hov, tip);
                case LOST -> { simple(g, (Shard) l.what, y, w, l.text, l.color); if (hov) tooltip(tip, (Shard) l.what, null); }
            }
        }
        g.disableScissor();
        scrollbar(g, w, top, view, contentH, off);
    }

    private void view(boolean fuse, boolean extra) { ShardState.Profile p = p(); if (p.extraView != extra) p.scroll = 0; p.fuseView = fuse; p.extraView = extra; feature.dirty(); }

    /** One thing the extra shards can become: which two, how often, and what it is good for. */
    private void drawMake(GuiGraphicsExtractor g, Line l, int y, int w, int top, int bottom, boolean hov, List<Component> tip) {
        ShardData d = data();
        ShardState.Profile p = p();
        ShardExtra.Make m = (ShardExtra.Make) l.what;
        ShardData.Recipe r = m.best().recipe();
        Shard a = d.shards.get(r.a()), b = d.shards.get(r.b()), out = m.out();
        int right = w - 5, times = m.best().times();
        if (m == marked()) g.fill(1, y, right + 1, y + l.h - 1, 0x3055FF55);
        int x = piece(g, a.fuse, a, 4, y);
        g.text(mc.font, "+", x, y + 6, GREY, false); x += 9;
        x = piece(g, b.fuse, b, x, y);
        g.text(mc.font, "->", x, y + 6, GREY, false); x += 14;
        x = piece(g, r.amount(), out, x, y);
        String often = times + (times == 1 ? " time" : " times");
        if (right - x >= mc.font.width(often)) g.text(mc.font, often, right - mc.font.width(often), y + 6, GOLD, false);
        g.text(mc.font, fit(a.name + " + " + b.name, right - 4), 4, y + 19, WHITE, false);
        int now = p.level(d, out), then = now;
        while (then < 10 && d.total(out.rarity, then + 1) <= p.used(d, out) + p.owned(out) + m.made()) then++;
        String level = then > now ? "Lv " + now + " > " + then : "Lv " + now, to = "-> " + num(m.made()) + "x " + out.name;
        int lw = mc.font.width(level) + 6;
        g.text(mc.font, fit(to, right - 4 - lw), 4, y + 28, color(out), false);
        g.text(mc.font, level, right - lw + 6, y + 28, then > now ? GREEN : DARK, false);
        int ey = y + 39;
        for (var line : effect(d, out, w)) { g.text(mc.font, line, 4, ey, WHITE, false); ey += 9; }
        rowHit(1, y, right + 1, y + l.h, top, bottom, () -> { chosen = out.id; feature.dirty(); }, null);
        if (!hov) return;
        tooltip(tip, out, null);
        tip.add(Component.empty());
        tip.add(Component.literal("Fuse " + often + ": uses " + num((long) times * a.fuse * (a == b ? 2 : 1)) + " " + a.name + (a == b ? "" : " and " + num((long) times * b.fuse) + " " + b.name)).withColor(GOLD));
        if (!Double.isInfinite(m.hours()) && m.hours() > 0) tip.add(Component.literal("Saves about " + ShardPlan.time(m.hours()) + " of hunting").withColor(GREEN));
        if (out.hunting > p.huntingLevel) tip.add(Component.literal("Requires Hunting " + out.hunting).withColor(RED));
        int more = 0;
        for (ShardExtra.Way o : m.other()) {
            if (more++ == 4) { tip.add(Component.literal("  and " + (m.other().size() - 4) + " more").withColor(DARK)); break; }
            if (more == 1) tip.add(Component.literal("Or with:").withColor(GREY));
            Shard oa = d.shards.get(o.recipe().a()), ob = d.shards.get(o.recipe().b());
            tip.add(Component.literal("  " + oa.name + " + " + ob.name + ", makes " + num((long) o.times() * o.recipe().amount())).withColor(DARK));
        }
        tip.add(Component.literal("Click: mark these two in the fusion menu").withColor(YELLOW));
    }

    private void simple(GuiGraphicsExtractor g, Shard s, int y, int w, String text, int color) {
        g.item(icon(s), 15, y + 2);
        g.text(mc.font, fit(s.name, w - 39), 34, y + 2, color(s), true);
        g.text(mc.font, fit(text, w - 39), 34, y + 12, color, false);
    }

    /** What the player still has to open once, or null. */
    private static String missing(ShardState.Profile p) {
        int pages = p.pagesLeft();
        return p.boxSeen == 0 ? "Open your Hunting Box once" : pages < 0 ? "Open your Attribute Menu once" : p.fortune < 0 ? "Open your stats once (Fortune)" : pages > 0 ? pages + (pages == 1 ? " attribute page" : " attribute pages") + " not read yet" : null;
    }

    /** One line with the stats the plan is made with, or with the menu that still has to be opened. */
    private void drawStats(GuiGraphicsExtractor g, int w, int mx, int my, boolean over, List<Component> tip) {
        ShardState.Profile p = p();
        int pages = p.pagesLeft();
        String open = missing(p);
        String s = open != null ? open : "Fortune " + ForgeTodo.trim(Math.max(0, p.fortune)) + (p.huntingLevel > 0 ? "   Hunting " + p.huntingLevel : "") + "   Box " + OwnedItems.ago(p.boxSeen);
        g.text(mc.font, fit(s, w - 8), 4, 31, open != null ? YELLOW : DARK, false);
        if (!over || my < 29 || my >= HEAD) return;
        tip.add(Component.literal("What the plan is made with").withColor(GOLD));
        stat(tip, "Hunting Fortune: ", p.fortune < 0 ? null : ForgeTodo.trim(p.fortune) + (p.fortuneSeen > 0 ? ", read " + OwnedItems.ago(p.fortuneSeen) : ", set by hand"), "not known, open Stats & Equipment");
        stat(tip, "Hunting Box: ", p.boxSeen == 0 ? null : p.owned.size() + " kinds of shards, read " + OwnedItems.ago(p.boxSeen), "not read yet, open /huntingbox (all pages)");
        stat(tip, "Attribute levels: ", pages != 0 ? null : "all read, last " + OwnedItems.ago(p.attributesSeen), pages < 0 ? "not read yet, open /attributemenu" : p.toMax.size() + " read, " + pages + " pages to go in /attributemenu");
        stat(tip, "Hunting level: ", p.huntingLevel > 0 ? String.valueOf(p.huntingLevel) : null, "not seen yet (it is in the tab list on hunting islands)");
        tip.add(Component.literal("Change it by hand: /sadecebar, Shards").withColor(DARK));
    }
    private static void stat(List<Component> tip, String what, String value, String missing) { tip.add(Component.literal(what).withColor(GREY).append(Component.literal(value != null ? value : missing).withColor(value != null ? GREEN : YELLOW))); }

    private void drawTarget(GuiGraphicsExtractor g, Line l, int y, int w, int top, int bottom, int mx, int my, boolean hov, List<Component> tip) {
        ShardData d = data();
        ShardState.Profile p = p();
        Target t = (Target) l.what;
        Shard s = d.get(t.shard);
        int right = w - 5, need = p.need(d, t), have = Math.min(need, p.owned(s));
        boolean done = have >= need, maxed = t.amount == 0 && need == 0;
        g.fill(1, y, right + 1, y + l.h - 1, 0x30FFAA00);

        int bx = right - 11, by = y + 11;
        smallButton(g, bx, by, "x", RED, mx, my, top, bottom, () -> remove(t, s), null);
        boolean shift = mc.hasShiftDown();
        smallButton(g, bx - 11, by, "+", WHITE, mx, my, top, bottom, () -> more(t, s, shift ? 10 : 1), null);
        smallButton(g, bx - 22, by, "-", WHITE, mx, my, top, bottom, () -> more(t, s, shift ? -10 : -1), null);

        g.item(icon(s), 3, y + 2);
        ShardPlan.Target goal = goal(s);
        String time = done ? "" : goal == null || feature.plan().impossible.contains(s) ? "" : ShardPlan.time(goal.hours());
        int tw = time.isEmpty() ? 0 : mc.font.width(time) + 6;
        g.text(mc.font, fit(s.name, right - 22 - tw), 22, y + 2, done ? GREEN : color(s), true);
        if (tw > 0) g.text(mc.font, time, right - mc.font.width(time), y + 2, GOLD, false);
        String amount = maxed ? "\u2714 " + (t.level >= 10 ? "MAXED" : "Level " + t.level) : (done ? "\u2714 " : "") + num(have) + " / " + num(need);
        g.text(mc.font, amount, 22, y + 12, done ? GREEN : have > 0 ? YELLOW : GREY, false);
        int ax = 22 + mc.font.width(amount) + 6, room = bx - 24 - ax;
        String goalText = maxed ? "" : t.amount > 0 ? "pieces" : "Lv " + (p.known(s) ? p.level(d, s) : "?") + " > " + t.level;
        if (room > 12) g.text(mc.font, fit(goalText, room), ax, y + 12, DARK, false);
        int ny = y + 21;
        for (Component n : notes(d, p, t, s)) { g.text(mc.font, fit(n.getString(), right - 24), 22, ny, 0xFF000000 | (n.getStyle().getColor() == null ? 0xFFFFFF : n.getStyle().getColor().getValue()), false); ny += 9; }
        // how far it is on the way to its level
        int all = t.amount > 0 ? t.amount : d.total(s.rarity, t.level), got = t.amount > 0 ? have : all - need + have, bar = right - 1;
        g.fill(1, y + l.h - 3, bar, y + l.h - 1, Ui.PANEL);
        if (all > 0) g.fill(1, y + l.h - 3, 1 + (int) ((bar - 1) * (long) Math.max(0, got) / all), y + l.h - 1, done ? 0xFF2F9E2F : 0xFFB87A00);
        rowHit(1, y, right + 1, y + l.h, top, bottom, null, () -> mode(t, s));
        if (hov) tooltip(tip, s, t.amount > 0 ? "Right-click: up to a level instead of an amount" : "- and +: which level   Right-click: a fixed amount instead");
    }

    private ShardPlan.Target goal(Shard s) {
        if (feature.plan() != null) for (ShardPlan.Target t : feature.plan().targets) if (t.shard() == s) return t;
        return null;
    }

    private void more(Target t, Shard s, int by) {
        if (t.amount > 0) t.amount = Math.max(1, Math.min(9999, t.amount == 1 && by == 10 ? 10 : t.amount + by));
        else t.level = Math.max(Math.min(10, p().level(data(), s) + 1), Math.min(10, t.level + by));
        feature.dirty();
    }
    private void mode(Target t, Shard s) {
        if (t.amount > 0 && !s.syphon) return;
        if (t.amount > 0) { t.amount = 0; t.level = 10; } else t.amount = Math.max(1, p().need(data(), t));
        feature.dirty();
    }

    private void drawHunt(GuiGraphicsExtractor g, Line l, int y, int w, int top, int bottom, boolean hov, List<Component> tip) {
        ShardPlan.Hunt h = (ShardPlan.Hunt) l.what;
        Shard s = h.shard();
        int right = w - 5;
        checkbox(g, 4, y + 6, false);
        g.item(icon(s), 15, y + 2);
        String time = ShardPlan.time(h.hours());
        int tw = mc.font.width(time) + 6;
        g.text(mc.font, fit(s.name, right - 34 - tw), 34, y + 2, color(s), true);
        g.text(mc.font, time, right - mc.font.width(time), y + 2, GOLD, false);
        String amount = num(h.have()) + " / " + num(h.need());
        g.text(mc.font, amount, 34, y + 12, h.have() > 0 ? YELLOW : GREY, false);
        int ax = 34 + mc.font.width(amount) + 6;
        if (right - ax > 20) g.text(mc.font, fit(rate(h.perHour()) + " per hour", right - ax), ax, y + 12, AQUA, false);
        if (l.h > 21) g.text(mc.font, fit(how(s), right - 34), 34, y + 21, DARK, false);
        rowHit(1, y, right + 1, y + l.h, top, bottom, () -> {
            ShardState.Profile p = p();
            p.extra.merge(s.id, h.left(), Integer::sum);
            feature.dirty();
            toast("Checked off " + s.name, () -> { p.extra.remove(s.id); feature.dirty(); });
        }, null);
        if (hov) tooltip(tip, s, "Click: I have them");
    }
    private static String rate(double v) { return v >= 100 ? num(Math.round(v)) : ForgeTodo.trim(Math.round(v * 10) / 10.0); }

    private void drawFuse(GuiGraphicsExtractor g, Line l, int step, int y, int w, int top, int bottom, int mx, boolean hov, List<Component> tip) {
        ShardPlan.Fuse f = (ShardPlan.Fuse) l.what;
        ShardState.Profile p = p();
        Shard a = data().shards.get(f.recipe().a()), b = data().shards.get(f.recipe().b()), out = f.out();
        int right = w - 5, now = canFuse(p, f);
        boolean done = checked(p, f);
        if (now > 0 && !done) g.fill(1, y, right + 1, y + l.h - 1, 0x3055FF55);
        checkbox(g, 4, y + 5, done);
        // 5x (icon) + 5x (icon) -> 2x (icon)
        int x = 16;
        x = piece(g, a.fuse, a, x, y);
        g.text(mc.font, "+", x, y + 6, GREY, false); x += 9;
        x = piece(g, b.fuse, b, x, y);
        g.text(mc.font, "->", x, y + 6, GREY, false); x += 14;
        x = piece(g, f.recipe().amount(), out, x, y);
        String times = f.crafts() + (f.crafts() == 1 ? " time" : " times");
        if (right - x >= mc.font.width(times)) g.text(mc.font, times, right - mc.font.width(times), y + 6, done ? DARK : GOLD, false);
        g.text(mc.font, fit(step + ". " + a.name + " + " + b.name, right - 4), 4, y + 19, done ? DARK : WHITE, false);
        String to = "-> " + num(f.made()) + "x " + out.name;
        g.text(mc.font, fit(to, right - 4), 4, y + 28, done ? DARK : color(out), false);
        String state = done ? "done" : f.loop() ? "in turns" : now >= f.crafts() ? "ready" : now > 0 ? now + " ready now" : "";
        int sx = right - mc.font.width(state);
        if (sx > 10 + mc.font.width(to)) g.text(mc.font, state, sx, y + 28, done ? DARK : GREEN, false);
        rowHit(1, y, right + 1, y + l.h, top, bottom, () -> { if (p.fused.remove(key(f)) == null || !done) p.fused.put(key(f), f.crafts()); feature.dirty(); }, null);
        if (!hov) return;
        tip.add(Component.literal(feature.plan().text(f)).withColor(color(out)));
        tip.add(Component.literal("Repeat " + times + ", makes " + num(f.made())).withColor(GOLD));
        for (Shard s : a == b ? List.of(a) : List.of(a, b)) {
            int need = f.crafts() * s.fuse * (a == b ? 2 : 1), have = p.owned(s);
            tip.add(Component.literal(s.name + ": " + num(have) + " / " + num(need) + (have >= need ? "" : ", " + num(need - have) + " missing")).withColor(have >= need ? GREEN : GREY));
        }
        if (f.loop()) tip.add(Component.literal("These fusions feed each other: do them in turns").withColor(YELLOW));
        tip.add(Component.literal(done ? "Click: uncheck" : "Click: check it off").withColor(DARK));
    }

    private int piece(GuiGraphicsExtractor g, int n, Shard s, int x, int y) {
        String t = String.valueOf(n);
        g.text(mc.font, t, x, y + 6, WHITE, false);
        x += mc.font.width(t) + 1;
        g.item(icon(s), x, y + 2);
        return x + 19;
    }

    private void tooltip(List<Component> tip, Shard s, String hint) {
        ShardState.Profile p = p();
        ShardPlan plan = feature.plan();
        List<Component> item = Screen.getTooltipFromItem(mc, icon(s));
        for (Component c : item) if (!c.getString().contains("-click to")) tip.add(c); // the lines about clicking belong to the real item
        while (tip.size() > 1 && tip.get(tip.size() - 1).getString().isBlank()) tip.remove(tip.size() - 1);
        tip.add(Component.empty());
        if (p.known(s)) tip.add(Component.literal(p.maxed(s) ? "Your attribute is maxed" : "Your level: " + p.level(data(), s) + ", " + num(p.toMax.get(s.id)) + " more to max").withColor(p.maxed(s) ? GREEN : GREY));
        else if (s.syphon) tip.add(Component.literal("Your level is not read yet: open its page in /attributemenu").withColor(YELLOW));
        tip.add(Component.literal(p.owned(s) > 0 ? "You have " + num(p.owned(s)) : "You have none").withColor(p.owned(s) > 0 ? GREEN : DARK));
        if (plan != null && s.index < plan.solver.rate.length && plan.solver.rate[s.index] > 0) {
            tip.add(Component.literal("You hunt about " + rate(plan.solver.rate[s.index]) + " per hour").withColor(AQUA));
            for (String h : s.howToHunt) if (!h.startsWith("Fus")) tip.add(Component.literal("  " + h).withColor(GREY));
        }
        if (hint != null) tip.add(Component.literal(hint).withColor(YELLOW));
    }

    private void drawFooter(GuiGraphicsExtractor g, int w, int h, int mx, int my, boolean over, List<Component> tip) {
        int y = h - FOOT + 2;
        g.fill(1, h - FOOT, w - 1, h - FOOT + 1, Ui.LINE);
        ShardPlan plan = feature.plan();
        ShardState.Profile p = p();
        if (!drawToast(g, w, y, mx, my, over)) {
            String open = picking ? missing(p) : null;
            String t = open != null ? open : p.extraView && !picking ? (extras == null || extras.makes.isEmpty() ? "Nothing to fuse right now" : "Pick one, then the list updates") : p.targets.isEmpty() ? "Pick a shard you want to max" : plan == null || feature.thinking() ? "Working it out..." : plan.hours <= 0 && plan.impossible.isEmpty() ? "Everything is there" : "Time left: " + ShardPlan.time(plan.hours);
            g.text(mc.font, fit(t, w - 8), 4, y + 2, open != null ? YELLOW : GOLD, false);
            if (over && my >= y && my < y + 11 && plan != null && !p.targets.isEmpty() && (picking || !p.extraView)) {
                tip.add(Component.literal("Hunting: " + ShardPlan.time(plan.hours - plan.fuseHours)).withColor(GREY));
                tip.add(Component.literal("Fusing: " + ShardPlan.time(plan.fuseHours)).withColor(GREY));
                if (!plan.impossible.isEmpty()) tip.add(Component.literal("Without the shards that have no known way").withColor(RED));
            }
        }
        int half = (w - 7) / 2;
        button(g, 3, h - 13, half, 11, w < 150 ? "Clear done" : "Clear completed", mx, my, over, false, this::clearDone);
        String st = feature.updateStatus();
        button(g, w - 3 - half, h - 13, half, 11, st != null ? st : w < 150 ? "Update" : "Update data", mx, my, over, false, feature::updateData);
        if (over && my >= h - 13 && mx >= w - 3 - half) {
            tip.add(Component.literal("Downloads the newest shard data from GitHub"));
            tip.add(Component.literal(data().shards.size() + " shards, data from " + (data().date.length() >= 10 ? data().date.substring(0, 10) : "?")).withColor(GREY));
            tip.add(Component.literal("Data: SkyShards and NotEnoughUpdates-REPO (MIT)").withColor(DARK));
        }
    }

    // ---------------------------------------------------------------- picker: every shard, the ones still to max first

    private void drawPicker(GuiGraphicsExtractor g, int w, int top, int bottom, int mx, int my, boolean over, float partial, List<Component> tip) {
        ShardData d = data();
        ShardState.Profile p = p();
        button(g, 3, 16, 12, 12, "<", mx, my, over, false, this::closePicker);
        int ow = w >= 150 ? mc.font.width("Fastest") + 8 : 0;
        if (ow > 0) button(g, w - 3 - ow, 16, ow, 12, ORDER[Math.floorMod(p.order, 3)], mx, my, over, false, () -> { p.order = (p.order + 1) % 3; feature.dirty(); });
        if (ow > 0 && over && my >= 16 && my < 28 && mx >= w - 3 - ow) tip.add(Component.literal("Order: " + new String[]{"least time to max first", "fewest shards to max first", "by name"}[Math.floorMod(p.order, 3)]));
        searchBox(g, 17, w - 20 - (ow > 0 ? ow + 2 : 0), mx, my, partial, "Search shard or attribute");

        ShardPlan plan = feature.plan();
        String q = search.getValue().toLowerCase(Locale.ROOT).trim(), key = q + "|" + p.order + "|" + System.identityHashCode(plan) + "|" + p.toMax.hashCode() + "|" + p.owned.hashCode() + "|" + System.identityHashCode(d);
        if (!key.equals(foundFor)) {
            if (foundFor == null || !foundFor.startsWith(q + "|" + p.order + "|")) pickScroll = 0;
            foundFor = key;
            find(d, p, plan, q);
        }
        int view = bottom - top, content = pickHeight();
        pickScroll = Math.max(0, Math.min(pickScroll, content - view));
        if (found.isEmpty()) { g.text(mc.font, "No shard found", 6, top + 6, GREY, false); return; }
        boolean inView = over && my >= top && my < bottom;
        g.enableScissor(1, top, w - 1, bottom);
        for (int i = (int) pickScroll / PICK_H; i < found.size(); i++) {
            int y = top + i * PICK_H - (int) pickScroll, right = w - 6;
            if (y >= bottom) break;
            Shard s = found.get(i);
            boolean hov = inView && my >= y && my < y + PICK_H && mx < w - 4, maxed = p.maxed(s), there = p.target(s.id) != null;
            if (hov) g.fill(1, y, w - 4, y + PICK_H, 0x40FFFFFF);
            g.item(icon(s), 4, y + 2);
            String a = maxed ? "MAXED" : p.known(s) ? "Lv " + p.level(d, s) : "", b = maxed || !s.syphon ? "" : time(p, plan, s);
            g.text(mc.font, fit(s.name, right - 30 - mc.font.width(a)), 24, y + 2, maxed ? DARK : color(s), !maxed);
            g.text(mc.font, a, right - mc.font.width(a), y + 2, maxed ? 0xFF4F9E4F : GREY, false);
            g.text(mc.font, fit(there ? "\u2714 on the list" : s.attribute, right - 30 - mc.font.width(b)), 24, y + 12, there ? GREEN : DARK, false);
            g.text(mc.font, b, right - mc.font.width(b), y + 12, maxed ? DARK : GOLD, false);
            rowHit(1, y, w - 4, y + PICK_H, top, bottom, () -> pick(s, false), () -> pick(s, true));
            if (hov) {
                tooltip(tip, s, null);
                if (!maxed && s.syphon) tip.add(Component.literal(num(Math.max(0, left(d, p, s))) + " more shards to max" + (b.isEmpty() ? "" : ", about " + b.substring(b.lastIndexOf("  ") + 1).trim())).withColor(GOLD));
                tip.add(Component.literal(maxed || !s.syphon ? "Right-click: add a fixed amount" : "Click: add   Shift-click: add more   Right-click: fixed amount").withColor(YELLOW));
            }
        }
        g.disableScissor();
        scrollbar(g, w, top, view, content, (int) pickScroll);
    }

    /** Shards still missing until level 10, after the ones in the box. */
    private static int left(ShardData d, ShardState.Profile p, Shard s) { return p.toMax.getOrDefault(s.id, d.total(s.rarity, 10)) - p.owned(s); }
    private static double hours(ShardData d, ShardState.Profile p, ShardPlan plan, Shard s) {
        int n = left(d, p, s);
        return n <= 0 ? 0 : plan == null || s.index >= plan.solver.cost.length ? Double.POSITIVE_INFINITY : n * plan.solver.cost[s.index];
    }
    /** "29 left  1h 20m" */
    private static String time(ShardState.Profile p, ShardPlan plan, Shard s) {
        int n = left(data(), p, s);
        if (n <= 0) return "enough";
        double h = hours(data(), p, plan, s);
        return num(n) + " left" + (Double.isInfinite(h) ? "" : "  " + ShardPlan.time(h));
    }

    private void find(ShardData d, ShardState.Profile p, ShardPlan plan, String q) {
        Map<Shard, Double> sort = new HashMap<>();
        for (Shard s : d.shards) {
            String n = (s.name + " " + s.attribute + " " + s.id).toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String word : q.split("\\s+")) all &= n.contains(word);
            if (all) sort.put(s, p.order == 0 ? hours(d, p, plan, s) : p.order == 1 ? left(d, p, s) : 0.0);
        }
        found = sort.keySet().stream().sorted(Comparator.comparing((Shard s) -> !exact(s, q)).thenComparing(s -> p.maxed(s) || !s.syphon).thenComparing(sort::get).thenComparing(s -> s.name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private void pick(Shard s, boolean amount) {
        ShardState.Profile p = p();
        boolean before = p.target(s.id) != null;
        feature.add(s, amount);
        if (p.target(s.id) != null && !before && !mc.hasShiftDown()) { picking = false; p.scroll = 0; p.extraView = false; }
    }

    // ---------------------------------------------------------------- actions with undo

    private void remove(Target t, Shard s) {
        ShardState.Profile p = p();
        int at = p.targets.indexOf(t);
        p.targets.remove(t);
        feature.dirty();
        toast("Removed " + s.name, () -> { if (p.target(t.shard) == null) p.targets.add(Math.min(Math.max(0, at), p.targets.size()), t); feature.dirty(); });
    }

    private void clearDone() {
        ShardData d = data();
        ShardState.Profile p = p();
        List<Target> before = new ArrayList<>(p.targets);
        // a level is only done when the shards were syphoned, or its number would come back
        p.targets.removeIf(t -> { Shard s = d.get(t.shard); return s != null && (t.amount > 0 ? p.owned(s) >= t.amount : p.need(d, t) == 0); });
        int n = before.size() - p.targets.size();
        if (n == 0) { toast("Nothing is completed yet", null); return; }
        feature.dirty();
        toast("Cleared " + n + " completed", () -> { p.targets.clear(); p.targets.addAll(before); feature.dirty(); });
    }

    /** For the tests: whether slots are marked right now. */
    boolean marking() { return highlight; }
}
