package dev.sadecebar.drills.forge;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counts owned items by SkyBlock id. Reads the inventory, and remembers what was in sacks, backpacks and the
 * ender chest when the player opened them. Only looks at what is already on screen; opens and requests nothing.
 */
public final class OwnedItems {
    private static final Pattern ENDER = Pattern.compile("^Ender Chest \\((\\d+)/\\d+\\)");
    private static final Pattern BACKPACK = Pattern.compile("Backpack.*\\(Slot #(\\d+)\\)");
    private static final Pattern SACK = Pattern.compile("^(?:.* )?Sack$");
    private static final Pattern STORED = Pattern.compile("Stored: ([\\d.,]+[kKmMbB]?)/[\\d.,]+[kKmMbB]?");
    private static final Pattern GEM_NAME = Pattern.compile("([A-Za-z]+) Gemstones?$");
    private static final Pattern GEM_LINE = Pattern.compile("^\\s*(Rough|Flawed|Fine|Flawless|Perfect): ([\\d.,]+[kKmMbB]?)");
    private static final Pattern CHANGE = Pattern.compile("^\\s*([+-][\\d,]+) (.+?) \\([^()]*\\)\\s*$");
    public static final String SACKS = "sacks";

    public record Place(String text, long amount, long seen) {}

    private OwnedItems() {}

    /** @return "ender:1", "backpack:3", "sacks", or null for any other menu */
    public static String storageKey(String title) {
        Matcher m = ENDER.matcher(title);
        if (m.find()) return "ender:" + m.group(1);
        m = BACKPACK.matcher(title);
        if (m.find()) return "backpack:" + m.group(1);
        return SACK.matcher(title).find() ? SACKS : null;
    }

    /** Remembers the open storage menu. @return true if anything is different from before */
    public static boolean remember(ForgeState.Profile p, String key, AbstractContainerMenu menu, net.minecraft.world.Container playerInventory) {
        Map<String, Long> now = new LinkedHashMap<>();
        boolean any = false;
        for (Slot s : menu.slots) {
            if (s.container == playerInventory) continue;
            ItemStack st = s.getItem();
            if (st.isEmpty()) continue;
            any = true;
            if (key.equals(SACKS)) readSackIcon(st, now);
            else {
                String id = SkyblockItems.idOf(st);
                if (id != null) now.merge(id, (long) st.getCount(), Long::sum);
            }
        }
        if (!any) return false; // the server has not sent the items yet
        ForgeState.Stored old = p.storage.get(key);
        Map<String, Long> merged = now;
        if (key.equals(SACKS)) {
            if (now.isEmpty()) return false;
            merged = old == null ? new LinkedHashMap<>() : new LinkedHashMap<>(old.items); // each sack menu shows only some items
            merged.putAll(now);
        }
        boolean changed = old == null || !old.items.equals(merged);
        ForgeState.Stored s = old == null ? new ForgeState.Stored() : old;
        s.seen = System.currentTimeMillis();
        s.items = merged;
        p.storage.put(key, s);
        return changed;
    }

    private static void readSackIcon(ItemStack st, Map<String, Long> out) {
        ItemLore lore = st.get(DataComponents.LORE);
        if (lore == null) return;
        String name = ForgeData.strip(st.getHoverName().getString()).trim();
        Matcher gem = GEM_NAME.matcher(name);
        for (Component c : lore.lines()) {
            String line = ForgeData.strip(c.getString());
            Matcher m = STORED.matcher(line);
            if (m.find()) {
                String id = SkyblockItems.idOf(st);
                if (id == null) id = ForgeData.current.idForName(name);
                if (id != null) out.put(id, number(m.group(1)));
                return;
            }
            m = GEM_LINE.matcher(line);
            if (gem.find(0) && m.find()) out.put((m.group(1) + "_" + gem.group(1) + "_GEM").toUpperCase(java.util.Locale.ROOT), number(m.group(2)));
        }
    }

    /**
     * "[Sacks] +5 items" chat messages list the exact changes in their hover text. They only adjust numbers that
     * were already read from a sack menu. The game gives names here, not ids, so only exact known names count.
     */
    public static boolean onSackMessage(ForgeState.Profile p, Component message) {
        ForgeState.Stored sacks = p.storage.get(SACKS);
        if (sacks == null || !ForgeData.strip(message.getString()).startsWith("[Sacks]")) return false;
        Set<String> hovers = new HashSet<>();
        for (Component c : message.toFlatList()) if (c.getStyle().getHoverEvent() instanceof HoverEvent.ShowText t) hovers.add(ForgeData.strip(t.value().getString()));
        boolean changed = false;
        for (String h : hovers) for (String line : h.split("\n")) {
            Matcher m = CHANGE.matcher(line);
            if (!m.find()) continue;
            String id = ForgeData.current.idForName(m.group(2));
            Long before = id == null ? null : sacks.items.get(id);
            if (before == null) continue;
            sacks.items.put(id, Math.max(0, before + Long.parseLong(m.group(1).replace(",", "").replace("+", ""))));
            changed = true;
        }
        if (changed) sacks.seen = System.currentTimeMillis();
        return changed;
    }

    static long number(String s) {
        String t = s.replace(",", "").toLowerCase(java.util.Locale.ROOT);
        double f = t.endsWith("k") ? 1e3 : t.endsWith("m") ? 1e6 : t.endsWith("b") ? 1e9 : 1;
        try { return (long) (Double.parseDouble(f == 1 ? t : t.substring(0, t.length() - 1)) * f); } catch (NumberFormatException e) { return 0; }
    }

    public static Map<String, Long> inventory(Minecraft mc) {
        Map<String, Long> m = new HashMap<>();
        if (mc.player != null) for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
            String id = SkyblockItems.idOf(st);
            if (id != null) m.merge(id, (long) st.getCount(), Long::sum);
        }
        return m;
    }

    private static ForgeTodo.Source source(String key) {
        return key.equals(SACKS) ? ForgeTodo.Source.SACKS : key.startsWith("ender") ? ForgeTodo.Source.ENDER : ForgeTodo.Source.BACKPACK;
    }

    public static Map<String, long[]> all(Map<String, Long> inventory, ForgeState.Profile p) {
        Map<String, long[]> all = new HashMap<>();
        int n = ForgeTodo.Source.values().length;
        inventory.forEach((id, c) -> all.computeIfAbsent(id, k -> new long[n])[ForgeTodo.Source.INVENTORY.ordinal()] += c);
        p.storage.forEach((key, s) -> s.items.forEach((id, c) -> all.computeIfAbsent(id, k -> new long[n])[source(key).ordinal()] += c));
        return all;
    }

    /** Every place an item is in, for the tooltip. */
    public static List<Place> places(String id, Map<String, Long> inventory, ForgeState.Profile p) {
        List<Place> l = new ArrayList<>();
        long inv = inventory.getOrDefault(id, 0L);
        if (inv > 0) l.add(new Place("in inventory", inv, 0));
        p.storage.forEach((key, s) -> {
            long c = s.items.getOrDefault(id, 0L);
            if (c <= 0) return;
            String[] k = key.split(":");
            l.add(new Place(key.equals(SACKS) ? "in sacks" : k[0].equals("ender") ? "in ender chest page " + k[1] : "in backpack " + k[1], c, s.seen));
        });
        return l;
    }

    /** When the numbers of a source were read; the oldest one counts. 0 = live. */
    public static long seen(ForgeTodo.Source src, String id, ForgeState.Profile p) {
        long old = 0;
        for (Map.Entry<String, ForgeState.Stored> e : p.storage.entrySet())
            if (source(e.getKey()) == src && e.getValue().items.getOrDefault(id, 0L) > 0 && (old == 0 || e.getValue().seen < old)) old = e.getValue().seen;
        return src == ForgeTodo.Source.INVENTORY ? 0 : old;
    }

    public static String ago(long t) {
        long s = Math.max(0, (System.currentTimeMillis() - t) / 1000);
        return s < 60 ? "just now" : s < 3600 ? s / 60 + "m ago" : s < 86400 ? s / 3600 + "h ago" : s / 86400 + "d ago";
    }
}
