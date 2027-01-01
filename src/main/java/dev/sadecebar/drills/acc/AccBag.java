package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.acc.AccData.Rarity;
import dev.sadecebar.drills.forge.ForgeData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the player's bag has shown so far, one of these per account and profile. Every accessory line has one place in the bag:
 * either the accessory, or a gray dye with its name. The places change with the sorting, so they are only used to look at them, never to know which accessory it is.
 */
public final class AccBag {
    private static final Pattern POWER = Pattern.compile("Accessory Power: \\+?([\\d,]+)"), SLOTS = Pattern.compile("Current Accessory Bag Slots: ([\\d,]+)/([\\d,]+)"), STAGE = Pattern.compile("^(\\w+) Game Stage$");
    private static final String ENRICHED = "This has been Enriched";

    /** One place of the menu. The texts are without colors. id = "" when it is no SkyBlock item. */
    public record Cell(int slot, String item, String id, String name, String colored, List<String> lore, boolean recomb, boolean oldEnrichment) {}

    /** An accessory in the bag. */
    public static final class Own {
        public String id, name, stage = "", hint = "";
        public Rarity rarity;
        public int power;
        public boolean recomb, enriched;
    }
    /** A gray dye: the line of this accessory is not in the bag. */
    public static final class Gone {
        public String name, colored = "", stage = "", how = "";
    }

    /** By line, see {@link AccData#lineOf}. A line is never in both. */
    public Map<String, Own> own = new LinkedHashMap<>();
    public Map<String, Gone> gone = new LinkedHashMap<>();
    /** The pages that were looked at with the same sorting; all of them once, and the rest is only news. */
    public TreeSet<Integer> read = new TreeSet<>();
    public int pages;
    public String sorting = "";
    /** The version of the data the lines are named after. */
    public String data = "";
    public boolean complete;
    /** Places the bag has and uses, and the power it says it has. -1 = not seen yet. */
    public int slots = -1, used = -1, power = -1;
    /** The place of a line while the game sorts by Game Stage. */
    public Map<String, Integer> stageOrder = new LinkedHashMap<>();

    void repair() {
        if (own == null) own = new LinkedHashMap<>();
        if (gone == null) gone = new LinkedHashMap<>();
        if (read == null) read = new TreeSet<>();
        if (stageOrder == null) stageOrder = new LinkedHashMap<>();
        if (sorting == null) sorting = "";
        if (data == null) data = "";
        own.values().removeIf(o -> o == null || o.id == null || o.name == null);
        gone.values().removeIf(g -> g == null || g.name == null);
    }

    /** The calculation runs beside the game, so it gets its own lists. What is in them is never changed, only replaced. */
    AccBag copy() {
        AccBag b = new AccBag();
        b.own.putAll(own); b.gone.putAll(gone); b.read.addAll(read); b.stageOrder.putAll(stageOrder);
        b.pages = pages; b.sorting = sorting; b.data = data; b.complete = complete; b.slots = slots; b.used = used; b.power = power;
        return b;
    }

    static String line(AccData d, String id, String name) { return d.get(id) != null ? d.get(id).line : d.lineOf(name); }

    /** New data can put an accessory into another line, so everything gets the names of now. @return true when that was needed */
    public boolean rename(AccData d) {
        if (data.equals(d.commit)) return false;
        Map<String, Own> o = new LinkedHashMap<>();
        Map<String, Gone> g = new LinkedHashMap<>();
        Map<String, Integer> order = new LinkedHashMap<>();
        own.forEach((k, x) -> { String n = line(d, x.id, x.name); o.put(n, x); if (stageOrder.containsKey(k)) order.put(n, stageOrder.get(k)); });
        gone.forEach((k, x) -> { String n = d.lineOf(x.name); if (!o.containsKey(n)) g.put(n, x); if (stageOrder.containsKey(k)) order.putIfAbsent(n, stageOrder.get(k)); });
        own = o; gone = g; stageOrder = order;
        data = d.commit;
        return true;
    }

    /** Reads one complete page. @return true when something is different from before */
    public boolean look(AccData d, int page, int pages, List<Cell> cells) {
        rename(d);
        String before = print();
        String sort = "";
        for (Cell c : cells) {
            if (c.name.equals("Accessory Bag") && c.id.isEmpty()) for (String l : c.lore) { Matcher m = POWER.matcher(l); if (m.find()) power = number(m.group(1)); }
            for (String l : c.lore) {
                Matcher m = SLOTS.matcher(l);
                if (m.find()) { used = number(m.group(1)); slots = number(m.group(2)); }
            }
            if (c.name.equals("Sort")) for (String l : c.lore) if (l.trim().startsWith("\u25b6")) sort = l.replace("\u25b6", "").trim();
        }
        List<Cell> places = cells.stream().filter(c -> !c.id.isEmpty() || c.item.equals("gray_dye")).toList();
        if (places.isEmpty()) return false;
        int k = 0;
        for (Cell c : places) {
            String line = line(d, c.id.isEmpty() ? null : c.id, c.name);
            if (c.id.isEmpty()) { own.remove(line); gone.put(line, gone(c)); } else { gone.remove(line); own.put(line, own(c)); }
            if (sort.equals("Game Stage")) stageOrder.put(line, page * 1000 + k);
            k++;
        }
        if (!sort.equals(sorting) || pages > this.pages) { // another order: what was on a page before can be on another one now
            if (pages > this.pages) complete = false;
            read.clear();
        }
        sorting = sort;
        this.pages = Math.max(pages, this.pages);
        read.add(page);
        if (read.size() >= this.pages) complete = true;
        return !print().equals(before);
    }

    private static int number(String s) { return Integer.parseInt(s.replace(",", "")); }

    private static Own own(Cell c) {
        Own o = new Own();
        o.id = c.id; o.name = c.name; o.recomb = c.recomb;
        for (String l : c.lore) {
            Matcher m = POWER.matcher(l);
            if (m.find()) o.power = number(m.group(1));
            m = STAGE.matcher(l.trim());
            if (m.find()) o.stage = m.group(1);
            if (l.contains("ACCESSORY") || l.contains("SPECIAL HELMET")) o.rarity = Rarity.of(l);
        }
        for (String p : sentences(c.lore)) {
            if (p.contains(ENRICHED)) o.enriched = true;
            if (p.startsWith("Upgrade") || p.startsWith("Recipe unlocked")) o.hint = p;
        }
        return o;
    }

    private static Gone gone(Cell c) {
        Gone g = new Gone();
        g.name = c.name; g.colored = c.colored;
        StringBuilder b = new StringBuilder();
        for (String p : sentences(c.lore)) { Matcher m = STAGE.matcher(p); if (m.find()) g.stage = m.group(1); else b.append(b.isEmpty() ? "" : " ").append(p); }
        g.how = b.toString();
        return g;
    }

    /** The game breaks its sentences into short lines; an empty line stands between two of them. Its own signs (icons) are left out. */
    static List<String> sentences(List<String> lore) {
        List<String> out = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        for (String l : lore) {
            String s = plain(l);
            if (s.isEmpty()) { if (!b.isEmpty()) out.add(b.toString()); b.setLength(0); }
            else b.append(b.isEmpty() ? "" : " ").append(s);
        }
        if (!b.isEmpty()) out.add(b.toString());
        return out;
    }
    /** Without colors and without the icons of Hypixel's font. */
    static String plain(String s) { return ForgeData.strip(s).replaceAll("[\\ue000-\\uf8ff]", "").replaceAll("\\s+", " ").trim(); }

    private String print() {
        StringBuilder b = new StringBuilder().append(read).append(pages).append(complete).append(slots).append(used).append(power).append(sorting);
        own.forEach((k, o) -> b.append(k).append(o.id).append(o.power).append(o.recomb).append(o.enriched).append(o.hint));
        gone.forEach((k, g) -> b.append(k).append(g.how));
        return b.toString();
    }
}
