package dev.sadecebar.drills.nucleus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Where every drop of one run stands. All numbers are pixels of the screen, so the GUI scale changes nothing.
 * The best things stand in the middle row, large and with their name, the gems below them. Everything is always shown: when there is little room, all of it gets smaller together.
 */
public final class LootLayout {
    /** The free part of the screen. */
    public record Area(double x0, double y0, double x1, double y1) {
        double wide() { return x1 - x0; }
        double high() { return y1 - y0; }
    }
    /** x y = middle of the model, size = its longer side. amount and name are drawn below it, dots = screen pixels for one pixel of the letters. */
    public record Spot(Loot.Entry entry, int kind, double x, double y, double size, List<String> name, int nameDots, double nameY, String amount, int amountDots, double amountY, double left, double top, double right, double bottom) {
        public boolean best() { return kind == BEST; }
    }
    public static final int BEST = 0, OTHER = 1, FINE = 2, FLAWED = 3, HIDDEN = 4;
    public static final int GROUP = 0, CLUSTER = 1;
    private static final double LOOSE = 9; // so much the things of the loose group stand out of line
    private static final List<String> GEMS = List.of("Ruby", "Amber", "Topaz", "Jade", "Sapphire", "Amethyst", "Jasper", "Opal", "Onyx", "Aquamarine", "Citrine", "Peridot");

    public final List<Spot> spots = new ArrayList<>();
    /** pixels for one unit: 1 on a 1080p screen at size 1 */
    public final double unit;
    /** the middle, after it was moved into the free part of the screen */
    public final double midX, midY;
    /** the part of the screen it was made for */
    public final Area area;
    public double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;

    private static final class Cell { Loot.Entry e; int kind, nameDots, amountDots; double size, wide, high; List<String> name = List.of(); String amount; }

    /** atX, atY = where the middle should be (0..1 of the screen), or negative = the usual place of this style. */
    public LootLayout(Loot loot, int style, Area area, double screenHigh, double scale, double atX, double atY, double screenWide, ToIntFunction<String> width) {
        this.area = area;
        double u = 0, w = 0, h = 0;
        List<List<Cell>> rows = null;
        for (int way = 0; way < WAYS; way++) { // the way that can be shown largest
            double k = screenHigh / 1080 * scale;
            for (int tries = 0; tries < 80 && k > u * 1.02; tries++, k *= 0.96) {
                List<List<Cell>> r = rows(loot, style, way, area.wide(), k, width);
                if (r == null) break;
                double rw = 0, rh = -gapY(style, k), loose = style == GROUP ? LOOSE * k : 0;
                for (List<Cell> l : r) { rw = Math.max(rw, wide(l, k, style)); rh += high(l) + gapY(style, k); }
                rh += bow(style, k, rw) + loose; rw += loose; // room for the different heights
                if (rw > area.wide() || rh > area.high()) continue;
                rows = r; u = k; w = rw; h = rh;
                break;
            }
        }
        if (rows == null) throw new IllegalStateException("no room for the loot on this screen");
        unit = u;
        double cx = atX < 0 ? (area.x0 + area.x1) / 2 : atX * screenWide, cy = atY < 0 ? style == GROUP ? area.y0 + h / 2 + (area.high() - h) * 0.30 : (area.y0 + area.y1) / 2 : atY * screenHigh;
        cx = Math.max(area.x0 + w / 2, Math.min(area.x1 - w / 2, cx));
        cy = Math.max(area.y0 + h / 2, Math.min(area.y1 - h / 2, cy));
        midX = cx; midY = cy;
        double loose = style == GROUP ? LOOSE * u : 0, y = cy - h / 2 + bow(style, u, w - loose) + loose / 2;
        w -= loose;
        int n = 0;
        for (List<Cell> r : rows) {
            double x = cx - wide(r, u, style) / 2, rh = high(r), tall = 0;
            for (Cell c : r) tall = Math.max(tall, c.size);
            for (Cell c : r) {
                if (c.e == null) { x += c.wide + gapX(style, u); continue; }
                double k = w < 1 ? 0 : (x + c.wide / 2 - cx) / (w / 2), up = -bow(style, u, w) * k * k;
                double jx = (rnd(n, 1) - 0.5) * loose, jy = (rnd(n, 2) - 0.5) * loose;
                double my = y + tall / 2 + up + jy, mx = x + c.wide / 2 + jx, bottom = my + c.size / 2 + 5 * u;
                double nameY = bottom;
                bottom += c.name.size() * 9.0 * c.nameDots + (c.name.isEmpty() ? 0 : 2 * u);
                double amountY = bottom;
                bottom += 8.0 * c.amountDots;
                if (c.kind == HIDDEN) bottom = my + c.size / 2 + c.high;
                Spot s = new Spot(c.e, c.kind, mx, my, c.size, c.name, c.nameDots, nameY, c.amount, c.amountDots, amountY, mx - c.wide / 2, my - c.size / 2, mx + c.wide / 2, bottom);
                spots.add(s);
                x0 = Math.min(x0, s.left); x1 = Math.max(x1, s.right); y0 = Math.min(y0, s.top); y1 = Math.max(y1, s.bottom);
                x += c.wide + gapX(style, u);
                n++;
            }
            y += rh + gapY(style, u);
        }
    }

    private static double gapX(int style, double u) { return (style == GROUP ? 22 : 16) * u; }
    private static double gapY(int style, double u) { return (style == GROUP ? 20 : 16) * u; }
    /** The ends of the rows stand a little higher, less in a narrow group, so that nothing touches. */
    private static double bow(int style, double u, double wide) { return style == GROUP ? Math.min(34 * u, wide * 0.0425) : 0; }
    private static double wide(List<Cell> r, double u, int style) { double w = -gapX(style, u); for (Cell c : r) w += c.wide + gapX(style, u); return w; }
    private static double high(List<Cell> r) { double tall = 0, below = 0; for (Cell c : r) { tall = Math.max(tall, c.size); below = Math.max(below, c.high); } double h = 0; for (Cell c : r) h = Math.max(h, tall / 2 + c.size / 2 + c.high); return h; }

    static int kind(Loot.Entry e) {
        String n = e.name();
        if (e == Loot.MYSTERY) return HIDDEN;
        if (e.special() != null || e.more() || e.rank() >= 3) return BEST;
        return n.startsWith("Fine ") ? FINE : n.startsWith("Flawed ") || n.startsWith("Rough ") ? FLAWED : OTHER;
    }

    private static final int WAYS = 2;
    /** way 0 = the preferred shape, 1 = the other one when it can be shown larger. null = this shape does not work here. */
    private static List<List<Cell>> rows(Loot loot, int style, int way, double room, double u, ToIntFunction<String> width) {
        List<Cell> best = new ArrayList<>(), other = new ArrayList<>(), fine = new ArrayList<>(), flawed = new ArrayList<>();
        List<Loot.Entry> all = new ArrayList<>(loot.entries);
        java.util.Collections.reverse(all); // the best one first
        if (all.remove(Loot.MYSTERY)) all.add(0, Loot.MYSTERY); // always in the middle
        for (Loot.Entry e : all) { int k = kind(e); (k == HIDDEN || k == BEST ? best : k == OTHER ? other : k == FINE ? fine : flawed).add(cell(e, k, u, width)); }
        Comparator<Cell> gems = Comparator.comparingInt(c -> gem(c.e.name()));
        fine.sort(gems); flawed.sort(gems);
        List<List<Cell>> rows = new ArrayList<>();
        if (style == GROUP && way == 0) { // one wide row: the best in the middle, then the other things, the fine gems outside. The flawed gems below.
            int o = best.isEmpty() ? 0 : other.size(), left = Math.max(0, Math.min(fine.size(), (o + fine.size()) / 2 - o / 2)); // as many on both sides, so the best is really in the middle
            List<Cell> top = new ArrayList<>(fine.subList(0, left)), mid = new ArrayList<>(best.isEmpty() ? other : best);
            List<Cell> side = best.isEmpty() ? List.of() : other;
            top.addAll(side.subList(0, side.size() / 2));
            top.addAll(fromTheMiddle(mid));
            top.addAll(side.subList(side.size() / 2, side.size()));
            top.addAll(fine.subList(left, fine.size()));
            if (!top.isEmpty()) rows.add(top);
            if (!flawed.isEmpty()) rows.add(flawed);
        } else if (style == GROUP) {
            List<Cell> top = new ArrayList<>(best);
            top.addAll(other);
            for (List<Cell> part : cut(top, room, u, style)) rows.add(fromTheMiddle(part));
            rows.addAll(cut(fine, room, u, style));
            rows.addAll(cut(flawed, room, u, style));
        } else if (way == 0) { // a table: every kind of gem has its column
            for (List<Cell> part : cut(best, room, u, style)) rows.add(fromTheMiddle(part));
            rows.addAll(cut(other, room, u, style));
            java.util.TreeSet<Integer> kinds = new java.util.TreeSet<>();
            double same = 0;
            for (List<Cell> l : List.of(fine, flawed)) for (Cell c : l) { if (!kinds.add(gem(c.e.name())) && l.stream().filter(q -> gem(q.e.name()) == gem(c.e.name())).count() > 1) return null; same = Math.max(same, c.wide); }
            for (List<Cell> l : List.of(fine, flawed)) if (!l.isEmpty()) {
                List<Cell> r = new ArrayList<>();
                for (int k : kinds) { Cell c = l.stream().filter(q -> gem(q.e.name()) == k).findFirst().orElseGet(Cell::new); c.wide = same; r.add(c); }
                rows.add(r);
            }
        } else {
            for (List<Cell> part : cut(best, room, u, style)) rows.add(fromTheMiddle(part));
            List<Cell> rest = new ArrayList<>(other);
            rest.addAll(fine); rest.addAll(flawed);
            int columns = Math.max(3, Math.min(5, (int) Math.round(Math.sqrt(rest.size() * 1.5))));
            double same = 0;
            for (Cell c : rest) same = Math.max(same, c.wide);
            for (Cell c : rest) c.wide = same;
            for (int i = 0; i < rest.size(); i += columns) rows.add(new ArrayList<>(rest.subList(i, Math.min(rest.size(), i + columns))));
        }
        return rows;
    }

    /** As many rows as needed, all about the same length. */
    private static List<List<Cell>> cut(List<Cell> l, double room, double u, int style) {
        List<List<Cell>> r = new ArrayList<>();
        if (l.isEmpty()) return r;
        for (int parts = 1; parts <= l.size(); parts++) {
            r.clear();
            boolean fits = true;
            for (int i = 0; i < parts; i++) {
                List<Cell> p = new ArrayList<>(l.subList(l.size() * i / parts, l.size() * (i + 1) / parts));
                if (wide(p, u, style) > room) fits = false;
                r.add(p);
            }
            if (fits) break;
        }
        return r;
    }
    private static List<Cell> fromTheMiddle(List<Cell> l) {
        java.util.LinkedList<Cell> r = new java.util.LinkedList<>();
        for (int i = 0; i < l.size(); i++) if (i % 2 == 0) r.addLast(l.get(i)); else r.addFirst(l.get(i));
        return r;
    }

    private static Cell cell(Loot.Entry e, int kind, double u, ToIntFunction<String> width) {
        Cell c = new Cell();
        c.e = e; c.kind = kind;
        if (kind == HIDDEN) { // room for every item, so nothing has to move and nothing can be read from it
            c.nameDots = Math.max(1, (int) Math.round(2.4 * u)); c.amountDots = Math.max(1, (int) Math.round(3.0 * u));
            c.size = 164 * u; c.amount = ""; c.wide = 214 * u; c.high = 5 * u + 18.0 * c.nameDots + 2 * u + 8.0 * c.amountDots;
            return c;
        }
        boolean pet = e.special() != null && e.special().dragon(); // by far the largest thing in its list
        c.size = (kind == BEST ? pet ? 226 : e.special() != null ? 164 : 134 : kind == OTHER ? 90 : kind == FINE ? 78 : 68) * u;
        c.amountDots = Math.max(1, (int) Math.round((kind == BEST ? 3.0 : 2.9) * u));
        c.nameDots = Math.max(1, (int) Math.round((pet ? 3.0 : 2.4) * u));
        c.amount = "x" + String.format(java.util.Locale.ROOT, "%,d", Math.max(1, e.count()));
        if (kind == BEST || e.name().startsWith("Enchanted Book")) c.name = lines(title(e.name()), 190 * u / c.nameDots, width);
        double w = Math.max(c.size, width.applyAsInt(c.amount) * c.amountDots);
        for (String s : c.name) w = Math.max(w, width.applyAsInt(s) * c.nameDots);
        c.wide = w;
        c.high = 5 * u + c.name.size() * 9.0 * c.nameDots + (c.name.isEmpty() ? 0 : 2 * u) + 8.0 * c.amountDots;
        return c;
    }

    /** The name below the thing that came out of the "???". */
    static List<String> nameOf(Loot.Entry e, Spot s, ToIntFunction<String> width) { return lines(title(e.name()), (s.right - s.left) / s.nameDots, width); }

    static String title(String n) {
        if (n.startsWith("Enchanted Book (") && n.indexOf(')') > 16) return n.substring(16, n.indexOf(')'));
        return n.endsWith(" Gemstone") && !n.startsWith("Dwarven") ? n.substring(0, n.length() - 9) : n;
    }
    /** One line, or two of about the same length. */
    private static List<String> lines(String s, double room, ToIntFunction<String> width) {
        if (width.applyAsInt(s) <= room || s.indexOf(' ') < 0) return List.of(s);
        int at = -1;
        double least = 1e9;
        for (int i = s.indexOf(' '); i > 0; i = s.indexOf(' ', i + 1)) { double l = Math.max(width.applyAsInt(s.substring(0, i)), width.applyAsInt(s.substring(i + 1))); if (l < least) { least = l; at = i; } }
        return List.of(s.substring(0, at), s.substring(at + 1));
    }

    private static int gem(String n) { for (int i = 0; i < GEMS.size(); i++) if (n.contains(" " + GEMS.get(i))) return i; return 99; }
    static double rnd(int i, int k) { int h = i * 374761393 + k * 668265263; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000; }

    /** Only for tests: what is wrong with this layout, or an empty text. */
    public String problems(Area a) {
        StringBuilder r = new StringBuilder();
        if (x0 < a.x0 - 1 || y0 < a.y0 - 1 || x1 > a.x1 + 1 || y1 > a.y1 + 1) r.append(String.format(java.util.Locale.ROOT, "outside %.0f %.0f %.0f %.0f of %s; ", x0, y0, x1, y1, a));
        for (int i = 0; i < spots.size(); i++) for (int k = i + 1; k < spots.size(); k++) {
            Spot p = spots.get(i), q = spots.get(k);
            if (p.left < q.right - 1 && q.left < p.right - 1 && p.top < q.bottom - 1 && q.top < p.bottom - 1) r.append(p.entry.name()).append(" touches ").append(q.entry.name()).append("; ");
        }
        return r.toString();
    }
}
