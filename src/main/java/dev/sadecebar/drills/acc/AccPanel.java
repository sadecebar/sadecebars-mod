package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.acc.AccData.Acc;
import dev.sadecebar.drills.acc.AccData.Rarity;
import dev.sadecebar.drills.acc.AccLevels.Check;
import dev.sadecebar.drills.acc.AccLevels.State;
import dev.sadecebar.drills.acc.AccPlan.Badge;
import dev.sadecebar.drills.acc.AccPlan.Improve;
import dev.sadecebar.drills.acc.AccPlan.Missing;
import dev.sadecebar.drills.acc.AccPlan.Need;
import dev.sadecebar.drills.acc.AccPlan.Status;
import dev.sadecebar.drills.acc.AccPlan.Step;
import dev.sadecebar.drills.acc.AccPlan.Upgrade;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.mixin.ContainerScreenAccessor;
import dev.sadecebar.drills.popup.PopupConfig;
import dev.sadecebar.drills.ui.SidePanel;
import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The panel to the right of the Accessory Bag, with the tabs Missing, Upgrades and Improve. */
public final class AccPanel extends SidePanel {
    private static final int HEAD = 57, FOOT = 13, BAR = 5, ROW = 23, ORANGE = 0xFFFF9A3C, SOFT_RED = 0xFFE08080;
    private static final String[] MISSING_SORT = {"Game Stage", "Easiest now", "Most power"}, UPGRADE_SORT = {"Ready first", "Game Stage", "Most power"}, FILTER = {"All", "Recomb", "Enrich"};
    private static final String EVERYTHING = "You have everything";
    private static final String RECOMB = "Missing recomb", ENRICH = "Missing enrichment";
    private static final String[] RARITIES = {"", "COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};

    private enum Kind { HEADER, NOTE, BAG, MISSING, UPGRADE, IMPROVE, NEED, VISIT, STEP, TEXT, TITLE, BUTTONS }
    private record Line(int y, int h, Kind kind, Object what, String line, String text, int color) {}

    private final AccFeature feature;
    private List<Line> lines = List.of();
    /** What the list was made from: it is only made again when one of these changed. */
    private List<Object> built;
    /** The row that is open, by its line. */
    private String open = "";
    /** The row that was opened or pinned just now: the list moves until all of it is visible. */
    private String reveal;
    /** The line under the mouse, marked in the bag. */
    private String hovered;

    AccPanel(AccFeature feature) {
        this.feature = feature;
        search = new EditBox(mc.font, 0, 0, 100, 12, Component.literal("Search"));
        search.setMaxLength(30);
        search.setBordered(false);
    }

    private AccState.Profile p() { return feature.profile(); }
    private static AccData data() { return AccData.current; }

    @Override protected int head() { return HEAD; }
    @Override protected int foot() { return FOOT; }
    @Override protected int barW() { return BAR; }
    /** The list takes about half of the room (whole rows of the last tab), but five rows when there is room for them. The rest comes by scrolling. */
    @Override protected int most(int room) {
        int other = HEAD + FOOT, rows = Math.round(((int) (room / scale) - other) / 2f / ROW);
        return Math.min(room, (int) Math.ceil((other + Math.max(rows, 5) * ROW) * scale));
    }
    @Override protected String title() { return "Accessories"; }
    @Override protected String shortTitle() { return "Accessories"; }
    @Override protected boolean minimized() { return PopupConfig.I.accessoryMinimized; }
    @Override protected void minimize(boolean on) { PopupConfig.I.accessoryMinimized = on; PopupConfig.save(); }
    @Override protected double scrolled() { return p().scroll; }
    @Override protected void scrollTo(double to) { p().scroll = to; }
    @Override protected int pickHeight() { return 0; }
    @Override protected void enter() { search.setFocused(false); }

    // the search box is always there, so it only has the keyboard after a click on it
    @Override public boolean typing() { return visible && !minimized() && search.isFocused(); }
    @Override public boolean key(KeyEvent e) {
        if (!typing()) return false;
        if (e.isEscape() || e.isConfirmation()) { search.setFocused(false); return true; }
        return super.key(e);
    }
    @Override public boolean press(double x, double y, int button) { search.setFocused(false); return super.press(x, y, button); }
    @Override public void hidden() { super.hidden(); search.setFocused(false); hovered = null; }

    // ---------------------------------------------------------------- what is in the list

    static int color(Rarity r) {
        return r == null ? WHITE : switch (r) { case COMMON -> WHITE; case UNCOMMON -> GREEN; case RARE -> 0xFF7A7AFF; case EPIC -> 0xFFD04AD0; case LEGENDARY -> GOLD; case MYTHIC -> 0xFFFF55FF; case SPECIAL -> RED; };
    }
    private static ItemStack icon(String id) { AccData d = data(); return d.items.item(id) != null ? SkyblockItems.stack(d.items, id) : SkyblockItems.stack(id); }
    static String name(String id) { AccData d = data(); return AccShops.money(id) ? AccShops.name(id) : d.items.item(id) != null ? d.items.item(id).plainName : ForgeData.current.plainName(id); }
    static String num(long n) { return n >= 1_000_000_000 ? tenth(n / 100_000_000) + "B" : n >= 1_000_000 ? tenth(n / 100_000) + "M" : n >= 100_000 ? n / 1000 + "k" : String.format(Locale.ROOT, "%,d", n); }
    /** Never rounded up, or "2M / 2M" would not be enough. */
    private static String tenth(long n) { return n / 10 + (n % 10 == 0 ? "" : "." + n % 10); }
    private static String much(Need n) { return (n.have() < 0 ? "?" : num(n.have())) + " / " + num(n.need()); }
    static String from(String npc) { return npc.endsWith(" Shop") ? "at the " + npc : "from " + npc; }
    /** Is the NPC there? Empty for one that always is. */
    private static String when(AccShops.Visit v) {
        long now = AccShops.now();
        return switch (v.state()) { case ALWAYS -> ""; case HERE -> "\u2714 There now, " + AccShops.span(v.to() - now) + " left"; case AWAY -> "Comes in " + AccShops.span(v.from() - now); case UNKNOWN -> v.text(); };
    }

    private boolean wanted(String name, Rarity r) {
        String q = search.getValue().toLowerCase(Locale.ROOT).trim();
        return (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) && (p().rarity.isEmpty() || r != null && r.name().equals(p().rarity));
    }
    private int inner() { return pw > 0 && !minimized() ? (int) (pw / scale) : MAX_W; }
    private List<FormattedCharSequence> wrap(String s, int w, int most) {
        List<FormattedCharSequence> l = mc.font.split(Component.literal(s), Math.max(40, w));
        return l.size() <= most ? l : l.subList(0, most);
    }

    private static void add(List<Line> l, int[] y, int h, Kind k, Object what, String line, String text, int color) { l.add(new Line(y[0], h, k, what, line, text, color)); y[0] += h; }

    @Override protected void prepare(AbstractContainerScreen<?> screen) {
        AccPlan plan = feature.plan();
        AccState.Profile p = p();
        List<Object> now = java.util.Arrays.asList(plan, data(), p, p.tab, p.missingSort, p.upgradeSort, p.improveFilter, p.rarity, List.copyOf(p.pinned), search.getValue(), open, inner(), p.bag.complete);
        if (now.equals(built)) return; // the same list as in the last frame
        built = now;
        List<Line> l = new ArrayList<>();
        int[] y = {0};
        if (plan != null && data() != null) switch (p.tab) { case 0 -> missing(l, y, plan); case 1 -> upgrades(l, y, plan); default -> improve(l, y, plan); }
        lines = l;
        contentH = y[0];
    }

    private void missing(List<Line> l, int[] y, AccPlan plan) {
        AccState.Profile p = p();
        List<AccPlan.Elsewhere> bag = plan.elsewhere.stream().filter(e -> wanted(e.acc().name, e.acc().rarity)).toList();
        if (!bag.isEmpty()) {
            add(l, y, 13, Kind.HEADER, null, null, "Put these in the bag (" + bag.size() + ")", GREEN);
            for (AccPlan.Elsewhere e : bag) add(l, y, 21, Kind.BAG, e.acc(), e.line(), "You have this already", HAVE);
        }
        Map<String, String> stages = new HashMap<>();
        for (Missing m : plan.missing) stages.put(m.line(), m.stage());
        Comparator<Missing> stage = Comparator.comparing(Missing::line, plan.byStage(stages));
        Comparator<Missing> order = switch (p.missingSort) {
            case 1 -> Comparator.comparingDouble((Missing m) -> -AccPlan.near(m.status(), m.needs())).thenComparing(stage);
            case 2 -> Comparator.comparingInt((Missing m) -> -m.power()).thenComparing(stage);
            default -> stage;
        };
        List<Missing> show = new ArrayList<>(plan.missing.stream().filter(m -> wanted(m.name(), m.acc() == null ? null : m.acc().rarity)).toList());
        show.sort(Comparator.comparing((Missing m) -> !p.pinned.contains(m.line())).thenComparing(m -> !AccReady.all(m.status())).thenComparing(order));
        String head = null;
        long all = show.stream().filter(m -> !p.pinned.contains(m.line()) && AccReady.all(m.status())).count();
        for (Missing m : show) {
            boolean pin = p.pinned.contains(m.line());
            boolean can = !pin && AccReady.all(m.status());
            String h = pin ? "Pinned" : can ? EVERYTHING : p.missingSort != 0 && all > 0 ? "The others" : p.missingSort == 0 ? m.stage().isEmpty() ? "No Game Stage" : m.stage() + " Game Stage" : null;
            if (h != null && !h.equals(head)) { long n = can ? all : show.stream().filter(x -> pin ? p.pinned.contains(x.line()) : !p.pinned.contains(x.line()) && !AccReady.all(x.status()) && (p.missingSort != 0 || x.stage().equals(m.stage()))).count(); add(l, y, 13, Kind.HEADER, null, null, h + " (" + n + ")", can ? GREEN : GOLD); }
            head = h;
            boolean isOpen = m.line().equals(open);
            int rows = wrap(how(m), inner() - 32, isOpen ? 9 : 1).size();
            add(l, y, 12 + 9 * Math.max(1, rows), Kind.MISSING, m, m.line(), null, 0);
            if (isOpen) details(l, y, m.line(), m.acc(), m.needs(), null, m.requires());
        }
        if (show.isEmpty()) add(l, y, 13, Kind.NOTE, null, null, plan.missing.isEmpty() && p.bag.complete ? "Nothing is missing" : "Nothing here", GREY);
    }
    private static String how(Missing m) { return !m.how().isEmpty() ? m.how() : m.acc() != null && !m.acc().need.isEmpty() ? "Requires " + m.acc().need : "The game does not say how"; }

    private void upgrades(List<Line> l, int[] y, AccPlan plan) {
        AccState.Profile p = p();
        Map<String, String> stages = new HashMap<>();
        for (Upgrade u : plan.upgrades) { AccBag.Own o = p.bag.own.get(u.line()); if (o != null) stages.put(u.line(), o.stage); }
        Comparator<Upgrade> stage = Comparator.comparing(Upgrade::line, plan.byStage(stages));
        Comparator<Upgrade> order = switch (p.upgradeSort) {
            case 1 -> stage;
            case 2 -> Comparator.comparingInt((Upgrade u) -> -u.gain()).thenComparing(stage);
            default -> Comparator.comparingDouble((Upgrade u) -> -AccPlan.near(u.status(), u.needs())).thenComparing(stage);
        };
        List<Upgrade> show = new ArrayList<>(plan.upgrades.stream().filter(u -> wanted(u.now().name + " " + u.next().name, u.next().rarity)).toList());
        show.sort(Comparator.comparing((Upgrade u) -> !p.pinned.contains(u.line())).thenComparing(u -> !AccReady.all(u.status())).thenComparing(order));
        List<Upgrade> free = show.stream().filter(u -> !p.pinned.contains(u.line())).toList();
        long all = free.stream().filter(u -> AccReady.all(u.status())).count();
        Boolean head = null;
        for (Upgrade u : show) {
            boolean can = AccReady.all(u.status());
            if (all > 0 && !p.pinned.contains(u.line()) && (head == null || head != can)) { add(l, y, 13, Kind.HEADER, null, null, can ? EVERYTHING + " (" + all + ")" : "The others (" + (free.size() - all) + ")", can ? GREEN : GOLD); head = can; }
            add(l, y, 30, Kind.UPGRADE, u, u.line(), null, 0);
            if (u.line().equals(open)) details(l, y, u.line(), u.next(), u.needs(), u, u.requires());
        }
        if (show.isEmpty()) add(l, y, 13, Kind.NOTE, null, null, "Nothing here", GREY);
    }

    /** What stands under an open row: the recipe, what it requires, the whole way up. */
    private void details(List<Line> l, int[] y, String line, Acc made, List<Need> needs, Upgrade u, Check requires) {
        if (u != null && !u.how().isEmpty()) for (FormattedCharSequence s : wrap(u.how(), inner() - 16, 9)) add(l, y, 9, Kind.TEXT, s, line, null, GREY);
        AccShops.Offer offer = made == null ? null : feature.plan().offer(made);
        if (offer != null) {
            add(l, y, 12, Kind.TITLE, null, line, "Buy " + from(offer.npc()), AQUA);
            for (Need n : needs) add(l, y, 18, Kind.NEED, n, line, null, 0);
            AccShops.Visit v = feature.plan().visit(offer);
            if (v.state() != AccShops.State.ALWAYS) add(l, y, 11, Kind.VISIT, v, line, null, 0);
            for (String hint : needs.stream().filter(n -> n.have() < 0).map(n -> AccShops.hint(n.id())).distinct().toList()) for (FormattedCharSequence s : wrap(hint, inner() - 10 - BAR, 9)) add(l, y, 10, Kind.TEXT, s, line, null, GREY);
        } else if (!needs.isEmpty()) {
            AccData.Recipe r = made.recipes.getFirst();
            add(l, y, 12, Kind.TITLE, null, line, r.type().equals("forge") ? "Forge" + (r.seconds() > 0 ? ", " + dev.sadecebar.drills.forge.ForgeTodo.time(r.seconds()) : "") : "Craft", AQUA);
            for (Need n : needs) add(l, y, 18, Kind.NEED, n, line, null, 0);
        }
        for (Component c : requirement(requires)) for (FormattedCharSequence s : mc.font.split(c, Math.max(40, inner() - 10 - BAR))) add(l, y, 10, Kind.TEXT, s, line, null, c.getStyle().getColor().getValue() | 0xFF000000);
        if (u != null && u.way().size() > 1) {
            add(l, y, 12, Kind.TITLE, null, line, "The way up", AQUA);
            for (Step s : u.way()) add(l, y, 18, Kind.STEP, s, line, null, 0);
        }
        add(l, y, 16, Kind.BUTTONS, made, line, null, 0);
    }

    /** Met, not met with what the player has, or not known with how the mod gets to know it. */
    private static List<Component> requirement(Check c) {
        String s = "Requires " + c.text();
        return switch (c.state()) {
            case NONE -> List.of();
            case MET -> List.of(Component.literal("\u2714 " + s).withColor(GREEN));
            case NOT_MET -> List.of(Component.literal("\u2718 " + s + ", " + c.own()).withColor(RED));
            case UNKNOWN -> List.of(Component.literal("? " + s + ", not known yet").withColor(YELLOW), Component.literal(AccLevels.hint(c.text(), data().rules)).withColor(GREY));
        };
    }

    private void improve(List<Line> l, int[] y, AccPlan plan) {
        AccState.Profile p = p();
        List<Improve> show = new ArrayList<>(plan.improve.stream().filter(i -> wanted(i.own().name, i.own().rarity) && (p.improveFilter == 0 || (p.improveFilter == 1 ? i.recomb() : i.enrich()) == Badge.MISSING)).toList());
        show.sort(Comparator.comparingInt((Improve i) -> -i.recombGain()).thenComparing(i -> i.enrich() != Badge.MISSING).thenComparing(i -> i.own().name));
        for (Improve i : show) add(l, y, ROW, Kind.IMPROVE, i, i.line(), null, 0);
        if (show.isEmpty()) add(l, y, 13, Kind.NOTE, null, null, "Nothing to improve here", GREY);
    }

    // ---------------------------------------------------------------- drawing

    @Override public void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        hovered = null;
        super.draw(screen, g, mouseX, mouseY, partial);
        marks(screen, g);
    }

    /** In the bag itself: a frame around the accessory under the mouse, and small letters for what it can still get. */
    private void marks(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
        AccPlan plan = feature.plan();
        if (plan == null || feature.places().isEmpty()) return;
        ContainerScreenAccessor a = (ContainerScreenAccessor) screen;
        Map<String, Improve> todo = new HashMap<>();
        if (PopupConfig.I.accessoryDots) for (Improve i : plan.improve) todo.put(i.line(), i);
        for (Slot sl : screen.getMenu().slots) {
            String line = feature.places().get(sl.index);
            if (line == null || !sl.hasItem()) continue;
            int x = a.sadecebar$left() + sl.x, y = a.sadecebar$top() + sl.y;
            Improve i = todo.get(line);
            if (i != null && !p().bag.gone.containsKey(line)) {
                if (i.recomb() == Badge.MISSING) dot(g, "R", x, y);
                if (i.enrich() == Badge.MISSING) dot(g, "E", x + 11, y);
            }
            if (line.equals(hovered)) { g.outline(x - 1, y - 1, 18, 18, GREEN); g.outline(x - 2, y - 2, 20, 20, 0xA0208020); }
        }
    }
    private void dot(GuiGraphicsExtractor g, String s, int x, int y) {
        g.fill(x, y, x + 5, y + 6, 0xE0071325);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + 1, y + 1);
        pose.scale(0.5f, 0.5f);
        g.text(mc.font, s, 1, 0, ORANGE, false);
        pose.popMatrix();
    }

    @Override protected void body(GuiGraphicsExtractor g, int w, int h, int mx, int my, boolean over, float partial, List<Component> tip) {
        AccPlan plan = feature.plan();
        AccState.Profile p = p();
        AccBag bag = p.bag;
        if (data() == null || plan == null) { g.text(mc.font, "Reading your bag...", 6, 20, GREY, false); return; }
        int third = (w - 8) / 3;
        String[] tabs = {"Missing", "Upgrades", "Improve"};
        int[] many = {plan.missing.size(), plan.upgrades.size(), plan.improve.size()};
        for (int i = 0; i < 3; i++) {
            int k = i, x = 3 + i * (third + 1);
            String all = tabs[i] + " " + many[i];
            boolean ready = i == 0 ? plan.missing.stream().anyMatch(m -> AccReady.all(m.status())) : i == 1 && plan.upgrades.stream().anyMatch(u -> AccReady.all(u.status()));
            button(g, x, 16, i == 2 ? w - 3 - x : third, 12, mc.font.width(all) <= third - (ready ? 12 : 2) ? all : tabs[i], mx, my, over, p.tab == i, () -> { if (p.tab != k) p.scroll = 0; p.tab = k; feature.dirty(); });
            if (ready) Ui.smallMark(g, x + third - 6, 14);
        }
        summary(g, w, mx, my, over, plan, bag, tip);
        // order, rarity, search
        int bw = Math.min(74, (w - 8) / 3), rw = Math.min(62, (w - 8) / 3);
        String sort = p.tab == 0 ? MISSING_SORT[Math.floorMod(p.missingSort, 3)] : p.tab == 1 ? UPGRADE_SORT[Math.floorMod(p.upgradeSort, 3)] : "Show: " + FILTER[Math.floorMod(p.improveFilter, 3)];
        cycle(g, 3, 43, bw, sort, mx, my, over, by -> { if (p.tab == 0) p.missingSort = Math.floorMod(p.missingSort + by, 3); else if (p.tab == 1) p.upgradeSort = Math.floorMod(p.upgradeSort + by, 3); else p.improveFilter = Math.floorMod(p.improveFilter + by, 3); });
        if (over && mx >= 3 && mx < 3 + bw && my >= 43 && my < 55) tip.add(Component.literal(p.tab == 2 ? "Click: show something else" : "Click: another order"));
        int now = List.of(RARITIES).indexOf(p.rarity);
        cycle(g, 4 + bw, 43, rw, p.rarity.isEmpty() ? "All rarities" : p.rarity.charAt(0) + p.rarity.substring(1).toLowerCase(Locale.ROOT), mx, my, over, by -> p.rarity = RARITIES[Math.floorMod(Math.max(0, now) + by, RARITIES.length)]);
        int sx = 5 + bw + rw, sw = w - 3 - sx;
        Ui.box(g, sx, 43, sw, 12, Ui.PANEL, search.isFocused() ? Ui.EDGE : Ui.LINE);
        search.setX(sx + 3); search.setY(45); search.setWidth(sw - 6);
        search.extractRenderState(g, mx, my, partial);
        if (search.getValue().isEmpty() && !search.isFocused()) g.text(mc.font, fit("Search", sw - 6), sx + 4, 45, DARK, false);
        hits.add(new Hit(sx, 43, sx + sw, 55, () -> search.setFocused(true), () -> { search.setValue(""); search.setFocused(true); }));

        list(g, w, HEAD, h - FOOT, mx, my, over, tip, plan);
        if (!drawToast(g, w, h - 12, mx, my, over)) {
            boolean full = bag.slots > 0 && bag.used >= bag.slots;
            g.text(mc.font, fit(full ? "Your bag is full, new ones need a slot" : bag.slots > 0 ? bag.slots - bag.used + " free slots" : "Open a page to see your slots", w - 8), 4, h - 10, full ? RED : DARK, false);
        }
    }

    private void cycle(GuiGraphicsExtractor g, int x, int y, int w, String label, int mx, int my, boolean over, java.util.function.IntConsumer by) {
        button(g, x, y, w, 12, label, mx, my, over, false, () -> { });
        hits.removeLast();
        hits.add(new Hit(x, y, x + w, y + 12, () -> { by.accept(1); p().scroll = 0; feature.dirty(); }, () -> { by.accept(-1); p().scroll = 0; feature.dirty(); }));
    }

    private void summary(GuiGraphicsExtractor g, int w, int mx, int my, boolean over, AccPlan plan, AccBag bag, List<Component> tip) {
        String power = num(plan.power) + " Power", owned = bag.complete ? plan.owned + " / " + plan.lines + " owned" : "Pages read: " + bag.read.size() + "/" + bag.pages;
        g.text(mc.font, power, 4, 32, GOLD, false);
        int gain = p().tab == 0 ? plan.fromMissing : p().tab == 1 ? plan.fromUpgrades : plan.fromRecombs, x = 4 + mc.font.width(power + " ");
        String more = "+" + num(gain) + " here";
        int right = w - 4 - mc.font.width(owned);
        if (gain > 0 && x + mc.font.width(more) + 6 < right) g.text(mc.font, more, x, 32, GREEN, false);
        g.text(mc.font, owned, right, 32, bag.complete ? GREY : YELLOW, false);
        if (!over || my < 30 || my >= 42) return;
        tip.add(Component.literal("Your Accessory Power: " + num(plan.power)).withColor(GOLD));
        tip.add(Component.literal("  all missing ones: +" + num(plan.fromMissing)).withColor(GREY));
        tip.add(Component.literal("  the next upgrades: +" + num(plan.fromUpgrades)).withColor(GREY));
        tip.add(Component.literal("  " + plan.recombs + " Recombobulators: +" + num(plan.fromRecombs)).withColor(GREY));
        if (plan.enrichments > 0) tip.add(Component.literal("  " + plan.enrichments + (plan.enrichments == 1 ? " Enrichment: " : " Enrichments: ") + String.format(Locale.ROOT, "%,d", (long) plan.enrichments * data().rules.bits) + " Bits, +" + plan.enrichments + " Tuning").withColor(GREY));
        if (!bag.complete) tip.add(Component.literal("Open all pages once, then nothing is left out").withColor(YELLOW));
    }

    private void list(GuiGraphicsExtractor g, int w, int top, int bottom, int mx, int my, boolean over, List<Component> tip, AccPlan plan) {
        AccState.Profile p = p();
        int view = bottom - top;
        if (reveal != null) { // the row and everything under it, or its beginning when it is taller than the list
            int from = -1, to = 0;
            for (Line l : lines) if (reveal.equals(l.line)) { if (from < 0) from = l.y; to = l.y + l.h; }
            if (from >= 0) p.scroll = Math.min(from, Math.max(p.scroll, to - view));
            reveal = null;
        }
        p.scroll = Math.max(0, Math.min(p.scroll, contentH - view));
        int off = (int) p.scroll;
        boolean inView = over && my >= top && my < bottom;
        g.enableScissor(1, top, w - 1, bottom);
        for (Line l : lines) {
            int y = top + l.y - off, right = w - 2 - BAR;
            if (y + l.h <= top || y >= bottom) continue;
            boolean hov = inView && my >= y && my < y + l.h && mx < right;
            if (hov && l.line != null) hovered = l.line;
            boolean detail = l.kind == Kind.NEED || l.kind == Kind.STEP || l.kind == Kind.TEXT || l.kind == Kind.TITLE || l.kind == Kind.BUTTONS;
            if (detail || l.line != null && l.line.equals(open) && l.kind != Kind.IMPROVE) g.fill(1, y, right + 1, y + l.h, 0x285C7899);
            if (hov && !detail && l.line != null) g.fill(1, y, right + 1, y + l.h, 0x30FFFFFF);
            switch (l.kind) {
                case HEADER -> g.text(mc.font, l.text, 4, y + 3, l.color, true);
                case NOTE -> g.text(mc.font, fit(l.text, w - 10), 4, y + 3, l.color, false);
                case BAG -> { Acc a = (Acc) l.what; g.item(icon(a.id), 3, y + 2); g.text(mc.font, fit(a.name, right - 24), 22, y + 2, color(a.rarity), false); g.text(mc.font, fit(l.text, right - 24), 22, y + 11, l.color, false); }
                case MISSING -> {
                    Missing m = (Missing) l.what;
                    boolean isOpen = l.line.equals(open);
                    g.item(m.acc() != null ? icon(m.acc().id) : new ItemStack(net.minecraft.world.item.Items.PAPER), 3, y + 2);
                    String gain = m.acc() == null ? "?" : "+" + m.power();
                    int gx = right - mc.font.width(gain);
                    g.text(mc.font, gain, gx, y + 2, GREEN, false);
                    int nx = 22;
                    if (m.status() == Status.READY) { g.text(mc.font, "\u2714", nx, y + 2, GREEN, false); nx += mc.font.width("\u2714") + 2; }
                    else if (m.status() == Status.UNSURE) { g.text(mc.font, "?", nx, y + 2, YELLOW, false); nx += 9; }
                    g.text(mc.font, fit(m.name(), gx - nx - 3), nx, y + 2, m.acc() != null ? color(m.acc().rarity) : WHITE, false);
                    String how = how(m);
                    State st = m.requires().state();
                    int hc = st == State.MET ? HAVE : st == State.NOT_MET ? SOFT_RED : GREY;
                    if (isOpen) { int ty = y + 11; for (FormattedCharSequence s : wrap(how, w - 32, 9)) { g.text(mc.font, s, 22, ty, hc, false); ty += 9; } }
                    else { g.text(mc.font, fit((st == State.MET ? "\u2714 " : st == State.NOT_MET ? "\u2718 " : "") + how, right - 24), 22, y + 11, hc, false); if (hov) { tip.add(Component.literal(m.name()).withColor(m.acc() != null ? color(m.acc().rarity) : WHITE)); for (FormattedCharSequence s : wrap(how, 200, 9)) tip.add(text(s, GREY)); tip.addAll(requirement(m.requires())); tip.add(Component.literal("Click: recipe and more").withColor(YELLOW)); } }
                    rowHit(1, y, right + 1, y + l.h, top, bottom, () -> toggle(m.line()), null);
                }
                case UPGRADE -> upgrade(g, (Upgrade) l.what, y, w, l.h, top, bottom, hov, tip);
                case IMPROVE -> improveRow(g, (Improve) l.what, y, w, hov, tip);
                case TEXT -> g.text(mc.font, (FormattedCharSequence) l.what, 8, y, l.color, false);
                case TITLE -> g.text(mc.font, fit(l.text, w - 14), 8, y + 2, l.color, false);
                case NEED -> {
                    Need n = (Need) l.what;
                    g.item(icon(n.id()), 10, y + 1);
                    String much = much(n);
                    int nx = right - mc.font.width(much);
                    g.text(mc.font, much, nx, y + 5, n.have() >= n.need() ? GREEN : YELLOW, false);
                    g.text(mc.font, fit(name(n.id()), nx - 32), 29, y + 5, WHITE, false);
                }
                case VISIT -> {
                    AccShops.Visit v = (AccShops.Visit) l.what;
                    g.text(mc.font, fit(when(v), w - 14), 8, y + 1, v.state() == AccShops.State.HERE ? GREEN : v.state() == AccShops.State.AWAY ? YELLOW : GREY, false);
                }
                case STEP -> {
                    Step s = (Step) l.what;
                    boolean on = p.checked.contains(s.acc().id);
                    checkbox(g, 8, y + 4, on);
                    g.item(icon(s.acc().id), 20, y + 1);
                    String gain = "+" + s.gain();
                    int gx = right - mc.font.width(gain);
                    g.text(mc.font, gain, gx, y + 5, GREEN, false);
                    g.text(mc.font, fit(s.acc().name, gx - 42), 39, y + 5, on ? DARK : color(s.acc().rarity), false);
                    if (hov) tip.addAll(requirement(s.requires()));
                    rowHit(1, y, right + 1, y + l.h, top, bottom, () -> { if (!p.checked.remove(s.acc().id)) p.checked.add(s.acc().id); feature.dirty(); }, null);
                }
                case BUTTONS -> {
                    boolean pin = p.pinned.contains(l.line);
                    listButton(g, 8, y + 2, pin ? "Unpin" : "Pin on top", mx, my, inView, top, bottom, () -> { if (!p.pinned.remove(l.line)) p.pinned.add(l.line); reveal = l.line; feature.dirty(); });
                    Acc made = (Acc) l.what;
                    if (made != null && ForgeData.current.recipes.containsKey(made.id)) listButton(g, 12 + mc.font.width(pin ? "Unpin" : "Pin on top") + 8, y + 2, "Add to forge to-do", mx, my, inView, top, bottom, () -> { ForgeFeature.I.addTarget(made.id); toast("Added to your forge to-do", null); });
                }
            }
        }
        g.disableScissor();
        scrollbar(g, w, top, view, contentH, off);
    }

    private void toggle(String line) {
        open = line.equals(open) ? "" : line;
        reveal = open.isEmpty() ? null : open;
    }

    /** Wide and bright, so it is seen at once that there is more. */
    @Override protected void scrollbar(GuiGraphicsExtractor g, int w, int top, int view, int content, int off) {
        if (content <= view) return;
        int len = Math.max(16, view * view / content), y = top + (view - len) * off / Math.max(1, content - view), x = w - 1 - BAR;
        g.fill(x, top, x + BAR, top + view, Ui.PANEL);
        g.fill(x, top, x + 1, top + view, Ui.LINE);
        g.fill(x + 1, y, x + BAR, y + len, dragBar ? WHITE : GOLD);
    }

    private static Component text(FormattedCharSequence s, int color) { StringBuilder b = new StringBuilder(); s.accept((i, st, c) -> { b.appendCodePoint(c); return true; }); return Component.literal(b.toString()).withColor(color); }

    private void listButton(GuiGraphicsExtractor g, int x, int y, String s, int mx, int my, boolean inView, int top, int bottom, Runnable run) {
        int w = mc.font.width(s) + 8;
        boolean hov = inView && mx >= x && mx < x + w && my >= y && my < y + 12;
        Ui.box(g, x, y, w, 12, hov ? Ui.HOVER : Ui.RAISE, hov ? Ui.FRAME : Ui.LINE);
        g.text(mc.font, s, x + 4, y + 2, WHITE, false);
        rowHit(x, y, x + w, y + 12, top, bottom, run, null);
    }

    private void upgrade(GuiGraphicsExtractor g, Upgrade u, int y, int w, int h, int top, int bottom, boolean hov, List<Component> tip) {
        int right = w - 2 - BAR;
        boolean isOpen = u.line().equals(open);
        g.item(icon(u.now().id), 3, y + 6);
        g.text(mc.font, ">", 21, y + 10, GREY, false);
        g.item(icon(u.next().id), 28, y + 6);
        String gain = "+" + u.gain();
        int gx = right - mc.font.width(gain);
        g.text(mc.font, gain, gx, y + 2, GREEN, false);
        g.text(mc.font, fit(u.now().name, gx - 50), 47, y + 2, color(u.recomb() && u.now().rarity != null ? u.now().rarity.up() : u.now().rarity), false);
        g.text(mc.font, fit("> " + u.next().name, right - 47 - badges(g, u, right, y + 11)), 47, y + 11, color(u.recomb() && u.next().rarity != null ? u.next().rarity.up() : u.next().rarity), false);
        String s; int c;
        switch (u.status()) {
            case READY -> { s = feature.plan().offer(u.next()) != null ? "\u2714 You can buy it" : "\u2714 Ready"; c = GREEN; }
            case AWAY -> { AccShops.Offer o = feature.plan().offer(u.next()); AccShops.Visit v = feature.plan().visit(o); s = v.open() ? "? Requires " + u.requires().text() : v.state() == AccShops.State.AWAY ? o.npc() + " comes in " + AccShops.span(v.from() - AccShops.now()) : when(v); c = YELLOW; }
            case UNSURE -> { s = "? " + u.requires().text() + " not known yet"; c = YELLOW; }
            case LOCKED -> { s = "\u2718 " + u.requires().text() + ", " + u.requires().own(); c = RED; }
            case MATERIALS -> { Need n = u.needs().getFirst(); s = much(n) + " " + name(n.id()) + (u.needs().stream().filter(x -> x.have() < x.need()).count() > 1 ? ", ..." : ""); c = YELLOW; }
            default -> { s = u.how().isEmpty() ? "Not crafted" : u.how(); c = GREY; }
        }
        g.text(mc.font, fit(s, right - 49), 47, y + 20, c, false);
        rowHit(1, y, right + 1, y + h, top, bottom, () -> toggle(u.line()), null);
        if (!hov || isOpen) return;
        tip.add(Component.literal(u.now().name + " > " + u.next().name).withColor(color(u.next().rarity)));
        if (!u.how().isEmpty()) for (FormattedCharSequence x : wrap(u.how(), 200, 9)) tip.add(text(x, GREY));
        for (Need n : u.needs()) tip.add(Component.literal(much(n) + " " + name(n.id())).withColor(n.have() >= n.need() ? GREEN : YELLOW));
        tip.addAll(requirement(u.requires()));
        if (!u.inBag()) tip.add(Component.literal("You have it, but not in the bag").withColor(ORANGE));
        tip.add(Component.literal("Click: recipe and the way up").withColor(YELLOW));
    }

    /** R and E at the right end of the row, for what is missing. @return how much room they take */
    private int badges(GuiGraphicsExtractor g, Upgrade u, int right, int y) {
        int x = right;
        for (int i = 1; i >= 0; i--) {
            Badge b = i == 0 ? u.recombBadge() : u.enrichBadge();
            if (b != Badge.MISSING) continue;
            x -= 8;
            g.text(mc.font, i == 0 ? "R" : "E", x + 2, y, ORANGE, false);
        }
        return right - x;
    }

    private void improveRow(GuiGraphicsExtractor g, Improve i, int y, int w, boolean hov, List<Component> tip) {
        int right = w - 2 - BAR;
        ItemStack st = icon(i.own().id);
        g.item(st, 3, y + 3);
        String gain = i.recombGain() > 0 ? "+" + i.recombGain() : "";
        int gx = right - mc.font.width(gain);
        g.text(mc.font, gain, gx, y + 2, GREEN, false);
        g.text(mc.font, fit(i.own().name, gx - 25), 22, y + 2, color(i.own().rarity), false);
        boolean recomb = i.recomb() == Badge.MISSING, enrich = i.enrich() == Badge.MISSING;
        int x = 22;
        if (recomb && enrich && 22 + 20 + mc.font.width(RECOMB + ENRICH) > right) badge(g, x, y + 11, "Missing both"); // a narrow panel; the tooltip names them
        else {
            if (recomb) x = badge(g, x, y + 11, RECOMB) + 4;
            if (enrich) badge(g, x, y + 11, ENRICH);
        }
        if (!hov) return;
        tip.add(Component.literal(i.own().name).withColor(color(i.own().rarity)));
        if (recomb) tip.add(Component.literal(RECOMB + ": +" + i.recombGain() + " Power").withColor(ORANGE));
        if (enrich) tip.add(Component.literal(String.format(Locale.ROOT, ENRICH + ": +1 Tuning, %,d Bits from Elizabeth", data().rules.bits)).withColor(ORANGE));
        Acc a = data().get(i.own().id);
        if (a != null && a.next != null) tip.add(Component.literal(recomb && enrich ? "Both stay when you upgrade it" : "It stays when you upgrade it").withColor(DARK));
    }
    private int badge(GuiGraphicsExtractor g, int x, int y, String s) {
        int w = mc.font.width(s) + 8;
        Ui.box(g, x, y, w, 11, Ui.PANEL, 0xFF8A5220);
        g.text(mc.font, s, x + 4, y + 2, ORANGE, false);
        return x + w;
    }
}
