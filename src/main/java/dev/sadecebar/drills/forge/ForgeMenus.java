package dev.sadecebar.drills.forge;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads two menus the player opened: the forge slots in "The Forge" and the Quick Forge perk in
 * "Heart of the Mountain". Only looks; it never opens or clicks anything.
 */
public final class ForgeMenus {
    private static final int FIRST = 10, LAST = 16; // the row with the forge slots
    private static final Pattern LEFT = Pattern.compile("Time Remaining: (.+)"), PART = Pattern.compile("(\\d+)\\s*([dhms])");
    private static final Pattern PERCENT = Pattern.compile("forge\\s+by\\s+([\\d.]+)%"), LEVEL = Pattern.compile("Level (\\d+)");

    private ForgeMenus() {}

    private static List<String> lore(ItemStack st) {
        List<String> l = new ArrayList<>();
        ItemLore lore = st.get(DataComponents.LORE);
        if (lore != null) for (Component c : lore.lines()) l.add(ForgeData.strip(c.getString()).trim());
        return l;
    }

    /** "1d 2h 3m 4s" to seconds; 0 when there is no time in it (finished). */
    public static long seconds(String s) {
        long n = 0;
        Matcher m = PART.matcher(s);
        while (m.find()) n += Long.parseLong(m.group(1)) * switch (m.group(2)) { case "d" -> 86400; case "h" -> 3600; case "m" -> 60; default -> 1; };
        return n;
    }

    /** Reads the forge slots and notes when that was. @return true if something in them is different from before */
    public static boolean readSlots(ForgeState.Profile p, AbstractContainerMenu menu, Container playerInventory, long now) {
        List<ForgeState.Busy> busy = new ArrayList<>();
        int open = 0;
        for (int i = FIRST; i <= LAST && i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            ItemStack st = s.getItem();
            if (s.container == playerInventory || st.isEmpty()) continue;
            String name = ForgeData.strip(st.getHoverName().getString()).trim();
            List<String> lore = lore(st);
            String id = SkyblockItems.idOf(st);
            if (id == null || !ForgeData.current.recipes.containsKey(id)) id = ForgeData.current.idForName(name);
            if (id != null && ForgeData.current.recipes.containsKey(id)) {
                long left = 0;
                for (String line : lore) { Matcher m = LEFT.matcher(line); if (m.find()) left = seconds(m.group(1)); }
                open++;
                busy.add(new ForgeState.Busy(i - FIRST + 1, id, Math.max(1, Math.round(ForgeData.current.recipes.get(id).count)), now + left * 1000));
            } else if (name.startsWith("Slot #")) {
                String all = String.join(" ", lore).toLowerCase(Locale.ROOT);
                boolean red = st.getHoverName().getString().startsWith("\u00a7c") || SkyblockItems.isRed(st.getHoverName());
                if (!red && !all.contains("requires") && !all.contains("locked")) open++;
            }
        }
        if (open == 0) return false; // the server has not sent the items yet
        p.forgeSeen = now;
        for (ForgeState.Busy a : busy) { // the longest time seen is the start of the progress bar
            a.total = a.end - now;
            for (ForgeState.Busy b : p.busy) if (a.slot == b.slot && a.id.equals(b.id) && Math.abs(a.end - b.end) < 90_000) b.total = a.total = Math.max(a.total, b.total);
        }
        boolean same = open == p.slots && busy.size() == p.busy.size();
        for (int i = 0; same && i < busy.size(); i++) {
            ForgeState.Busy a = busy.get(i), b = p.busy.get(i);
            // the menu counts in seconds, so the end moves a little every time; that is no change
            same = a.slot == b.slot && a.id.equals(b.id) && (Math.abs(a.end - b.end) < 90_000 || a.end <= now && b.end <= now);
        }
        if (same) return false;
        p.slots = open;
        p.busy = busy;
        return true;
    }

    /** Reads the Quick Forge perk. @return percent off, 0 when it is locked or switched off, -1 when it is not on screen */
    public static double readQuickForge(AbstractContainerMenu menu, Container playerInventory) {
        for (Slot s : menu.slots) {
            ItemStack st = s.getItem();
            if (s.container == playerInventory || st.isEmpty() || !ForgeData.strip(st.getHoverName().getString()).trim().equals("Quick Forge")) continue;
            String all = String.join(" ", lore(st));
            if (all.isEmpty()) return -1;
            return quickForge(all);
        }
        return -1;
    }

    public static double quickForge(String lore) {
        if (lore.contains("DISABLED") || lore.contains("Click to unlock") || lore.contains("Requires ")) return 0;
        Matcher m = PERCENT.matcher(lore); // the first one is what you have, a second one would be the next level
        if (m.find()) return Math.min(100, Double.parseDouble(m.group(1)));
        m = LEVEL.matcher(lore);
        if (!m.find()) return 0;
        int level = Integer.parseInt(m.group(1));
        return level <= 0 ? 0 : level >= 20 ? 30 : 10 + level * 0.5;
    }
}
