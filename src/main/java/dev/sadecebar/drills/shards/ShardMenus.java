package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.shards.ShardData.Shard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads Hunting Fortune, attribute levels and owned shards out of the menus the player opens. Every title and text in
 * here was recorded in the real menus ("Record menu texts") and confirmed. Only looks; it never opens or clicks anything.
 */
public final class ShardMenus {
    private static final Set<String> STATS = Set.of("Stats & Equipment", "Your Stats Breakdown");
    /** "(1/12) Attribute Menu", "Hunting Box" */
    private static final Pattern TITLE = Pattern.compile("^(?:\\((\\d+)/(\\d+)\\) )?(Attribute Menu|Hunting Box|Fusion Box)$");
    private static final Pattern ID = Pattern.compile("\\(ID ([A-Z]\\d+)\\)"), SOURCE = Pattern.compile("Source: (.+?) Shard \\(([A-Z]\\d+)\\)");
    private static final Pattern OWNED = Pattern.compile("Owned: ([\\d,]+) Shards?\\b"), IN_BOX = Pattern.compile("Hunting Box: ([\\d,]+)"), KINDS = Pattern.compile("Shards: ([\\d,]+)");
    private static final Pattern TO_MAX = Pattern.compile("Syphon ([\\d,]+) (?:more|shards?) to max!"), NEXT = Pattern.compile("Syphon ([\\d,]+) more to level up!"), FOUND = Pattern.compile("Attributes Found: [\\d,]+/([\\d,]+)");
    private static final Pattern FORTUNE = Pattern.compile("Hunting Fortune ([\\d,]+(?:\\.\\d+)?)"), TAB = Pattern.compile("^\\s*Hunting (\\d+): ");
    private static final int[] ROMAN = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
    private static final String[] NUMERAL = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    /** What the pages of the Hunting Box showed so far, to know when all of it was seen. */
    private final Map<Integer, Map<String, Integer>> pages = new LinkedHashMap<>();
    private int pageCount, kinds;
    private String before = "";

    private static int num(String s) { return Integer.parseInt(s.replace(",", "")); }
    static String name(ItemStack st) { return ForgeData.strip(st.getHoverName().getString()).trim(); }
    /** All lines in one, so it does not matter where the game breaks them. */
    static String lore(ItemStack st) {
        ItemLore lore = st.get(DataComponents.LORE);
        StringBuilder b = new StringBuilder();
        if (lore != null) for (Component c : lore.lines()) b.append(ForgeData.strip(c.getString()).trim()).append(' ');
        return b.toString();
    }

    /** The shard an item in one of these menus stands for, or null. */
    public static Shard shard(ShardData d, ItemStack st) {
        if (d == null || st.isEmpty()) return null;
        String lore = lore(st);
        Matcher m = SOURCE.matcher(lore);
        if (m.find()) return shard(d, m.group(1), m.group(2));
        m = ID.matcher(lore);
        return m.find() ? shard(d, name(st), m.group(1)) : null;
    }
    /** The name counts more: numbers can move when the game gets new shards. */
    private static Shard shard(ShardData d, String name, String id) { Shard s = d.byName(name); return s != null ? s : d.get(id); }

    /** Menus where the list is shown beside. */
    public static boolean here(ShardData d, String title) { return TITLE.matcher(title).matches() || title.contains("Fusion") || d != null && d.isAttribute(title); }
    public static boolean fusion(String title) { return title.contains("Fusion"); }

    /** Called a few times per second while a menu is open. @return true if something new was read */
    public boolean read(ShardData d, ShardState.Profile p, String title, AbstractContainerMenu menu, Container own, long now) {
        boolean stats = STATS.contains(title);
        Matcher t = TITLE.matcher(title);
        if (!stats && !t.matches() || d == null) { before = ""; return false; }
        StringBuilder look = new StringBuilder(title);
        Map<ItemStack, String> items = new LinkedHashMap<>();
        for (Slot sl : menu.slots) if (sl.container != own && sl.hasItem()) { String l = lore(sl.getItem()); items.put(sl.getItem(), l); look.append('\n').append(name(sl.getItem())).append(' ').append(l); }
        String seen = look.toString();
        if (!seen.equals(before)) { before = seen; return false; } // wait until everything has arrived and stands still
        if (stats) return fortune(p, items, now);
        int page = t.group(1) == null ? 1 : num(t.group(1)), of = t.group(2) == null ? 1 : num(t.group(2));
        return switch (t.group(3)) {
            case "Attribute Menu" -> attributes(d, p, items, page, of, now);
            case "Hunting Box" -> box(d, p, items, page, of, now);
            default -> fusionBox(d, p, items);
        };
    }

    private static boolean fortune(ShardState.Profile p, Map<ItemStack, String> items, long now) {
        for (Map.Entry<ItemStack, String> e : items.entrySet()) {
            if (!name(e.getKey()).equals("Hunting Stats")) continue;
            Matcher m = FORTUNE.matcher(e.getValue());
            double v = m.find() ? Double.parseDouble(m.group(1).replace(",", "")) : 0; // the menu leaves out stats you have nothing of
            boolean news = v != p.fortune || now - p.fortuneSeen > 60_000;
            p.fortune = v;
            p.fortuneSeen = now;
            return news;
        }
        return false;
    }

    /** With a search or a filter the menu does not show everything; then nothing is concluded from what is missing. */
    private static boolean all(Map<ItemStack, String> items) {
        for (Map.Entry<ItemStack, String> e : items.entrySet()) {
            String n = name(e.getKey());
            if (n.equals("Search") && !e.getValue().trim().endsWith("Category! Click to search!") && !e.getValue().trim().endsWith("Category!  Click to search!")) return false;
            if (n.equals("Filter") && !e.getValue().contains("\u25b6 None")) return false;
        }
        return true;
    }

    private static boolean attributes(ShardData d, ShardState.Profile p, Map<ItemStack, String> items, int page, int of, long now) {
        boolean news = false;
        int found = 0, total = 0;
        for (Map.Entry<ItemStack, String> e : items.entrySet()) {
            String l = e.getValue();
            Matcher m = FOUND.matcher(l);
            if (m.find()) total = num(m.group(1));
            m = SOURCE.matcher(l);
            if (!m.find()) continue;
            Shard s = shard(d, m.group(1), m.group(2));
            if (s == null) continue;
            m = TO_MAX.matcher(l);
            int left = m.find() ? num(m.group(1)) : l.contains("(MAX!)") ? 0 : -1;
            if (left < 0) continue; // cannot be syphoned
            found++;
            Integer old = p.toMax.put(s.id, left);
            news |= old == null || old != left;
            // switched off by the player: it has a level but does nothing
            news |= l.contains("Enabled: ") && !l.contains("Enabled: Yes") ? p.off.add(s.id) : p.off.remove(s.id);
        }
        if (found == 0) return false;
        if (total > 0) p.attributes = total;
        if (all(items)) {
            if (p.attributePages != of) { p.attributePages = of; p.pagesRead.clear(); }
            news |= p.pagesRead.add(page);
        }
        news |= now - p.attributesSeen > 60_000;
        p.attributesSeen = now;
        return news;
    }

    private boolean box(ShardData d, ShardState.Profile p, Map<ItemStack, String> items, int page, int of, long now) {
        boolean news = false;
        int n = -1;
        Map<String, Integer> here = new HashMap<>();
        for (Map.Entry<ItemStack, String> e : items.entrySet()) {
            String l = e.getValue();
            if (name(e.getKey()).equals("Hunting Box")) { Matcher m = KINDS.matcher(l); if (m.find()) n = num(m.group(1)); continue; }
            Matcher o = OWNED.matcher(l), id = ID.matcher(l);
            if (!o.find() || !id.find()) continue;
            Shard s = shard(d, name(e.getKey()), id.group(1));
            if (s == null) continue;
            here.put(s.id, num(o.group(1)));
            news |= level(d, p, s, l);
        }
        for (Map.Entry<String, Integer> e : here.entrySet()) news |= p.own(e.getKey(), e.getValue());
        if (n < 0) return news;
        if (pageCount != of || kinds != n) { pages.clear(); pageCount = of; kinds = n; }
        if (all(items)) pages.put(page, here); else pages.clear();
        Set<String> seen = new TreeSet<>();
        pages.values().forEach(m -> seen.addAll(m.keySet()));
        if (pages.size() == of && seen.size() >= n) { // all of it was seen, so everything else is used up
            for (String id : new TreeSet<>(p.owned.keySet())) if (!seen.contains(id)) news |= p.own(id, 0);
            news |= now - p.boxSeen > 60_000;
            p.boxSeen = now;
        }
        return news;
    }

    /** The Hunting Box also tells how far the attribute of an owned shard is. */
    private static boolean level(ShardData d, ShardState.Profile p, Shard s, String lore) {
        int left = -1;
        if (lore.contains("Attribute Maxed!")) left = 0;
        else {
            Matcher m = NEXT.matcher(lore), a = Pattern.compile(Pattern.quote(s.attribute) + "(?: ([IVX]+))? \\(").matcher(lore);
            if (m.find() && a.find()) for (int i : ROMAN) if (i < 10 && NUMERAL[i].equals(a.group(1) == null ? "" : a.group(1))) left = d.total(s.rarity, 10) - d.total(s.rarity, i + 1) + num(m.group(1));
        }
        if (left < 0) return false;
        Integer old = p.toMax.put(s.id, left);
        return old == null || old != left;
    }

    /** Shows only shards that can be fused, so a missing one says nothing. */
    private static boolean fusionBox(ShardData d, ShardState.Profile p, Map<ItemStack, String> items) {
        boolean news = false;
        for (Map.Entry<ItemStack, String> e : items.entrySet()) {
            Matcher o = IN_BOX.matcher(e.getValue()), id = ID.matcher(e.getValue());
            if (!o.find() || !id.find()) continue;
            Shard s = shard(d, name(e.getKey()), id.group(1));
            if (s != null) news |= p.own(s.id, num(o.group(1)));
        }
        return news;
    }

    /** Hunting level from the tab list, which shows it on hunting islands. */
    public static boolean readTab(Minecraft mc, ShardState.Profile p) {
        if (mc.getConnection() == null) return false;
        for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) {
            Component c = i.getTabListDisplayName();
            if (c == null) continue;
            Matcher m = TAB.matcher(ForgeData.strip(c.getString()));
            if (!m.find()) continue;
            int level = Integer.parseInt(m.group(1));
            if (level == p.huntingLevel) return false;
            p.huntingLevel = level;
            return true;
        }
        return false;
    }
}
