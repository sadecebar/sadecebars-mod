package dev.sadecebar.drills.track;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The tracker on the screen: only text with small icons, or the same things on a dark background that lets the game shine through. With the inventory open some of its words can be clicked. */
final class TrackView {
    private static final String C = "\u00a7", TITLE = "Glacite Tunnels Tracker";
    /** Worth a lot, but not at the bazaar: they stand at the top without a price. */
    private static final Set<String> RARE = Set.of("SHATTERED_PENDANT", "DYE_FROSTBITTEN", "CAGED_WISP", "LITTLEFOOT_FLUFF");

    record Row(String id, long n, double coins) {}
    /** right = stands at the right edge of the window, rule = with a line below it; both only there. */
    private record Line(String icon, String text, String right, int high, boolean rule) {
        Line(String icon, String text, int high) { this(icon, text, null, high, false); }
    }
    /** The window: room at its edges, and its color. A good third of the game is still seen through it. */
    private static final int PAD = 6, GLASS = 0xA0071325, EDGE = 0xC05C7899, RULE = 0xB0395A88;
    private record Word(int x, int y, int w, Runnable run) {}

    private final TrackFeature f;
    private final List<Line> lines = new ArrayList<>();
    private final List<Word> words = new ArrayList<>();
    private int made = -1, prices = -1;
    private long madeAt, sureUntil;
    private int width, height;
    private boolean lastOpen, lastAfk, lastWindow;
    /** Where it was drawn: left, top, right, bottom. */
    final double[] box = new double[4];
    private double scale = 1;

    TrackView(TrackFeature f) { this.f = f; }

    // ---------------------------------------------------------------- numbers

    static String shortly(double c) {
        String m = c < 0 ? "-" : "";
        c = Math.abs(c);
        if (c < 999.5) return m + Math.round(c);
        if (c < 9995) return m + String.format(Locale.ROOT, "%.1fk", c / 1e3);
        if (c < 999_500) return m + Math.round(c / 1e3) + "k";
        return m + (c < 999_995_000 ? String.format(Locale.ROOT, "%.2fM", c / 1e6) : String.format(Locale.ROOT, "%.2fB", c / 1e9));
    }
    static String full(long n) { return String.format(Locale.ROOT, "%,d", n); }
    static String time(long ms) { long s = ms / 1000; return s < 60 ? s + "s" : s < 3600 ? s / 60 + "m " + s % 60 + "s" : s / 3600 + "h " + s / 60 % 60 + "m"; }

    /** All things, the best first. */
    static List<Row> rows(TrackData.Sum s) {
        List<Row> l = new ArrayList<>();
        s.items.forEach((id, n) -> l.add(new Row(id, n, n * TrackPrices.worth(id))));
        l.sort(Comparator.comparing((Row r) -> !(r.coins == 0 && (RARE.contains(r.id) || TrackPrices.of(r.id, false) > 1e6))).thenComparing(r -> -r.coins).thenComparing(Row::id));
        return l;
    }
    /** What the used keys would cost now. */
    static double keys(TrackData.Sum s) { double d = 0; for (Map.Entry<String, Long> e : s.keys.entrySet()) d += e.getValue() * TrackPrices.of(e.getKey(), true); return d; }

    // ---------------------------------------------------------------- lines

    private void make(TrackData.Sum s, boolean open) {
        lines.clear();
        boolean win = TrackData.I.window;
        List<Row> all = rows(s), top = new ArrayList<>();
        for (Row r : all) if (r.n > 0 && top.size() < TrackData.I.rows) top.add(r);
        // one more line only says "+1 more item", so then the item itself can stand there
        if (all.size() == top.size() + 1 && all.getLast().n > 0) top = all;
        double rest = 0, sum = 0;
        for (Row r : all) { sum += r.coins; if (!top.contains(r)) rest += r.coins; }
        int more = all.size() - top.size();
        if (win) for (Row r : top) lines.add(new Line(r.id, C + "7" + full(r.n) + " " + TrackItems.color(r.id) + TrackItems.name(r.id), r.coins == 0 ? C + "8no price" : C + "6" + shortly(r.coins), 11, false));
        else for (Row r : top) lines.add(new Line(r.id, C + "7" + full(r.n) + "x " + TrackItems.color(r.id) + TrackItems.name(r.id) + C + "7: " + (r.coins == 0 ? C + "8no price" : C + "6" + shortly(r.coins)), 11));
        if (more > 0 && win) lines.add(new Line(null, C + "7+" + more + (more == 1 ? " more item" : " more items"), C + "6" + shortly(rest), 11, false));
        else if (more > 0) lines.add(new Line(null, C + "7+" + more + (more == 1 ? " more item: " : " more items: ") + C + "6" + shortly(rest), 11));
        if (!s.keys.isEmpty() && !f.ironman()) { // an ironman finds the keys and pays nothing
            long n = 0;
            for (long k : s.keys.values()) n += k;
            String id = s.keys.keySet().stream().max(Comparator.comparingDouble(k -> TrackPrices.of(k, true))).orElseThrow();
            double cost = keys(s);
            sum -= cost;
            if (win) lines.add(new Line(id, C + "7" + full(n) + " " + (s.keys.size() == 1 ? TrackItems.color(id) + TrackItems.name(id) : C + "fCorpse Keys") + C + "7 used", C + "c" + shortly(-cost), 11, false));
            else lines.add(new Line(id, C + "7" + full(n) + "x " + (s.keys.size() == 1 ? TrackItems.color(id) + TrackItems.name(id) : C + "fCorpse Keys") + C + "f used" + C + "7: " + C + "c" + shortly(-cost), 13));
        }
        if (s.empty()) lines.add(new Line(null, C + "7Nothing yet, start mining", 12));
        if (win) { foot(s, sum); return; }
        if (!lines.isEmpty()) { Line l = lines.removeLast(); lines.add(new Line(l.icon, l.text, 13)); } // a little room under the list
        if (s.powder > 0) lines.add(new Line(null, C + "bGlacite Powder" + C + "7: " + C + "f" + full(s.powder), 10));
        StringBuilder b = new StringBuilder();
        for (String[] k : new String[][]{{"LAPIS", "9"}, {"UMBER", "6"}, {"TUNGSTEN", "7"}, {"VANGUARD", "f"}}) {
            int n = s.corpses.getOrDefault(k[0], 0);
            if (n > 0) b.append(' ').append(C).append(k[1]).append(n).append(' ').append(k[0].charAt(0)).append(k[0].substring(1).toLowerCase(Locale.ROOT));
        }
        String shafts = s.shafts == 0 ? "" : C + "eShafts" + C + "7: " + C + "f" + full(s.shafts);
        if (!b.isEmpty()) lines.add(new Line(null, C + "eCorpses" + C + "7:" + b + (shafts.isEmpty() ? "" : "  " + shafts), 10));
        else if (!shafts.isEmpty()) lines.add(new Line(null, shafts, 10));
        long ms = f.time(s);
        lines.add(new Line(null, C + "eTime" + C + "7: " + C + "b" + time(ms) + (f.afk() ? C + "7 (AFK, stopped)" : ""), 10));
        String hour = ms < 60_000 ? "" : C + "7 (" + C + "6" + shortly(sum * 3_600_000.0 / ms) + "/h" + C + "7)";
        lines.add(new Line(null, C + "eTotal Profit" + C + "7: " + (!TrackPrices.any() && TrackData.I.prices != 2 ? C + "8loading prices" : (sum < 0 ? C + "c" : C + "6") + shortly(sum) + hour), 10));
    }

    /** What stands under the list in the window. */
    private void foot(TrackData.Sum s, double sum) {
        Line l = lines.removeLast();
        lines.add(new Line(l.icon, l.text, l.right, 17, true));
        long ms = f.time(s);
        boolean priced = TrackPrices.any() || TrackData.I.prices == 2;
        lines.add(new Line(null, C + "fProfit", !priced ? C + "8loading prices" : (sum < 0 ? C + "c" : C + "a") + shortly(sum), 10, false));
        if (ms >= 60_000 && priced) lines.add(new Line(null, C + "7Per hour", C + "6" + shortly(sum * 3_600_000.0 / ms) + "/h", 10, false));
        int corpses = 0;
        for (int n : s.corpses.values()) corpses += n;
        StringBuilder b = new StringBuilder();
        if (s.powder > 0) b.append(C).append('b').append(full(s.powder)).append(C).append("7 Powder  ");
        if (s.shafts > 0) b.append(C).append('f').append(full(s.shafts)).append(C).append(s.shafts == 1 ? "7 Shaft  " : "7 Shafts  ");
        if (corpses > 0) b.append(C).append('f').append(full(corpses)).append(C).append(corpses == 1 ? "7 Corpse" : "7 Corpses");
        if (!b.isEmpty()) lines.add(new Line(null, b.toString().trim(), 10));
    }

    // ---------------------------------------------------------------- drawing

    /** The inventory was opened or closed: a half done reset is forgotten. */
    void closed() { sureUntil = 0; }

    void draw(GuiGraphicsExtractor g, double mx, double my, boolean open) { draw(g, mx, my, open, f.sum()); }

    void draw(GuiGraphicsExtractor g, double mx, double my, boolean open, TrackData.Sum s) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        long now = System.currentTimeMillis();
        boolean afk = f.afk();
        if (made != f.version || prices != TrackPrices.version || now - madeAt > 500 || open != lastOpen || afk != lastAfk || TrackData.I.window != lastWindow) { lastWindow = TrackData.I.window; made = f.version; prices = TrackPrices.version; madeAt = now; lastOpen = open; lastAfk = afk; make(s, open); }
        if (lastWindow) { window(g, font, mx, my, open, s, now); return; }
        int w = font.width(C + "l" + TITLE), h = open ? 23 : 12;
        for (Line l : lines) { w = Math.max(w, font.width(l.text) + (l.icon == null ? 0 : 13)); h += l.high; }
        if (open) h += 12;
        place(g, w, h);
        double x = box[0], y = box[1], lx = (mx - x) / scale, ly = (my - y) / scale;
        var p = g.pose();
        p.pushMatrix();
        p.translate((float) x, (float) y);
        p.scale((float) scale, (float) scale);
        try {
            g.text(font, C + "b" + C + "l" + TITLE, 0, 0, -1, true);
            int ty = 12;
            if (open) { // only where it can be clicked
                String showing = C + "7Showing: ";
                g.text(font, showing, 0, 11, -1, true);
                int at = font.width(showing);
                boolean total = TrackData.I.showTotal;
                at += word(g, font, "[Session]", at, 11, !total, lx, ly, () -> f.show(false)) + 4;
                word(g, font, "[Total]", at, 11, total, lx, ly, () -> f.show(true));
                ty = 23;
            }
            for (Line l : lines) {
                if (l.icon != null) icon(g, l.icon, 0, ty - 1);
                g.text(font, l.text, l.icon == null ? 0 : 13, ty, -1, true);
                ty += l.high;
            }
            if (open) {
                String t = RESET;
                if (now < sureUntil) ask(g, font, 0, ty + 2, -1, lx, ly);
                else {
                boolean over = over(font, t, 0, ty + 2, lx, ly);
                g.text(font, C + (over ? "c" : "8") + t, 0, ty + 2, -1, true);
                words.add(new Word(0, ty + 2, font.width(t), this::reset));
                }
            }
        } finally { p.popMatrix(); }
    }

    /** So big it is: finds its place, always inside the picture. */
    private void place(GuiGraphicsExtractor g, int w, int h) {
        width = w; height = h;
        scale = TrackData.I.size;
        double gw = g.guiWidth(), gh = g.guiHeight();
        double x = TrackData.I.atX < 0 ? 6 : TrackData.I.atX * gw, y = TrackData.I.atY < 0 ? 60 : TrackData.I.atY * gh;
        x = Math.max(0, Math.min(x, gw - w * scale)); y = Math.max(0, Math.min(y, gh - h * scale));
        box[0] = x; box[1] = y; box[2] = x + w * scale; box[3] = y + h * scale;
        words.clear();
    }

    private void window(GuiGraphicsExtractor g, Font font, double mx, double my, boolean open, TrackData.Sum s, long now) {
        boolean total = TrackData.I.showTotal;
        String title = C + "fGlacite Tunnels", state = C + "6" + (total ? "Total" : "Session") + C + "7 " + time(f.time(s)) + (lastAfk ? C + "c AFK" : ""), reset = RESET;
        int w = 13 + font.width(title) + 14 + font.width(state), h = 17;
        if (open) { w = Math.max(w, Math.max(font.width("[Session][Total]") + 18, font.width(SURE + YES) + 12) + font.width(reset)); h += 13; }
        for (Line l : lines) { w = Math.max(w, (l.icon == null ? 0 : 13) + font.width(l.text) + (l.right == null ? 0 : 12 + font.width(l.right))); h += l.high; }
        place(g, w + 2 * PAD, h + 2 * PAD - 2); // under the last letters is empty room already
        double lx = (mx - box[0]) / scale, ly = (my - box[1]) / scale;
        int x0 = PAD, x1 = PAD + w, y = PAD;
        var p = g.pose();
        p.pushMatrix();
        p.translate((float) box[0], (float) box[1]);
        p.scale((float) scale, (float) scale);
        try {
            dev.sadecebar.drills.ui.Ui.box(g, 0, 0, width, height, GLASS, EDGE);
            icon(g, "GLACITE_JEWEL", x0, y - 1);
            g.text(font, title, x0 + 13, y, -1, true);
            g.text(font, state, x1 - font.width(state), y, -1, true);
            g.fill(x0, y + 12, x1, y + 13, RULE);
            y += 17;
            if (open && now < sureUntil) { ask(g, font, x0, y, x1 - font.width(reset), lx, ly); y += 13; }
            else if (open) { // only where it can be clicked
                int at = x0 + word(g, font, "[Session]", x0, y, !total, lx, ly, () -> f.show(false)) + 4;
                word(g, font, "[Total]", at, y, total, lx, ly, () -> f.show(true));
                int rx = x1 - font.width(reset);
                g.text(font, C + (over(font, reset, rx, y, lx, ly) ? "c" : "8") + reset, rx, y, -1, true);
                words.add(new Word(rx, y, font.width(reset), this::reset));
                y += 13;
            }
            for (Line l : lines) {
                if (l.icon != null) icon(g, l.icon, x0, y - 1);
                g.text(font, l.text, l.icon == null ? x0 : x0 + 13, y, -1, true);
                if (l.right != null) g.text(font, l.right, x1 - font.width(l.right), y, -1, true);
                if (l.rule) g.fill(x0, y + l.high - 5, x1, y + l.high - 4, RULE);
                y += l.high;
            }
        } finally { p.popMatrix(); }
    }
    private static void icon(GuiGraphicsExtractor g, String id, int x, int y) { var p = g.pose(); p.pushMatrix(); p.translate(x, y); p.scale(0.625f, 0.625f); g.item(TrackItems.icon(id), 0, 0); p.popMatrix(); }
    private static final String RESET = "[Reset session]", SURE = "Are you sure?", YES = "[Yes]", NO = "[No]";
    private long askedAt;
    private void reset() { askedAt = System.currentTimeMillis(); sureUntil = askedAt + 10_000; }
    /**
     * "Are you sure?" with its two answers. The Yes is never where [Reset session] was, and what comes within
     * half a second is still the first click, so nobody resets by clicking twice.
     * @param noAt where the No stands, or -1 for right after the Yes
     */
    private void ask(GuiGraphicsExtractor g, Font font, int x, int y, int noAt, double lx, double ly) {
        int first = font.width(RESET), free = noAt < 0 ? Math.max(font.width(SURE), first) : font.width(SURE);
        int yx = x + free + 6, nx = noAt < 0 ? yx + font.width(YES) + 5 : noAt;
        g.text(font, C + "c" + SURE, x, y, -1, true);
        g.text(font, C + (over(font, YES, yx, y, lx, ly) ? "c" : "f") + YES, yx, y, -1, true);
        g.text(font, C + (over(font, NO, nx, y, lx, ly) ? "a" : "f") + NO, nx, y, -1, true);
        words.add(new Word(yx, y, font.width(YES), () -> { if (late()) { sureUntil = 0; f.resetSession(); } }));
        words.add(new Word(nx, y, noAt < 0 ? font.width(NO) : first, () -> { if (late()) sureUntil = 0; }));
        words.add(new Word(x, y, free, () -> {}));
    }
    private boolean late() { return System.currentTimeMillis() - askedAt >= 500; }

    private static boolean over(Font font, String t, int x, int y, double mx, double my) { return mx >= x - 1 && mx < x + font.width(t) + 1 && my >= y - 2 && my < y + 10; }
    private int word(GuiGraphicsExtractor g, Font font, String t, int x, int y, boolean on, double mx, double my, Runnable run) {
        boolean over = over(font, t, x, y, mx, my);
        g.text(font, C + (on ? "a" : over ? "f" : "8") + t, x, y, -1, true);
        words.add(new Word(x, y, font.width(t), run));
        return font.width(t);
    }

    /** @return true when one of the words was hit */
    boolean click(double mx, double my) {
        double lx = (mx - box[0]) / scale, ly = (my - box[1]) / scale;
        for (Word w : words) if (lx >= w.x - 1 && lx < w.x + w.w + 1 && ly >= w.y - 2 && ly < w.y + 10) { dev.sadecebar.drills.ui.Ui.click(); w.run.run(); return true; }
        return false;
    }

    /** For the page that moves it: an example when there is nothing yet. */
    static TrackData.Sum example() {
        TrackData.Sum s = new TrackData.Sum();
        String[] ids = {"FROZEN_SCUTE", "ENCHANTED_UMBER", "GLACITE_JEWEL", "ENCHANTED_TUNGSTEN", "SUSPICIOUS_SCRAP", "FLAWED_ONYX_GEM", "ENCHANTED_GLACITE", "FLAWED_PERIDOT_GEM", "ENCHANTED_HARD_STONE", "FINE_ONYX_GEM"};
        long[] n = {1, 64, 7, 38, 3, 820, 142, 410, 236, 9};
        for (int i = 0; i < ids.length; i++) s.items.put(ids[i], n[i]);
        s.keys.put("UMBER_KEY", 1L); s.corpses.put("LAPIS", 3); s.corpses.put("UMBER", 1); s.shafts = 2; s.powder = 84_200; s.ms = 4_320_000;
        return s;
    }
}
