package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.nucleus.Loot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;

/** The pet the player has out, as the player list on the left side of Tab shows it. Not there: a Mole, and no level. */
record PetNow(ItemStack head, int level) {
    private static final int[] TIERS = {0xFFFFFF, 0x55FF55, 0x5555FF, 0xAA00AA, 0xFFAA00, 0xFF55FF};

    static PetNow look() {
        try {
            var c = Minecraft.getInstance().getConnection();
            if (c != null) for (PlayerInfo i : c.getListedOnlinePlayers()) {
                PetNow p = read(i.getTabListDisplayName());
                if (p != null) return p;
            }
        } catch (RuntimeException e) { /* then the Mole */ }
        return new PetNow(Loot.stack("MOLE;4"), 0);
    }

    /** null = this line is no pet */
    static PetNow read(Component line) {
        if (line == null) return null;
        Matcher m = PetHeads.NAME.matcher(ForgeData.strip(line.getString()).trim());
        if (!m.find()) return null;
        String name = m.group(2).trim(), id = name.toUpperCase(Locale.ROOT).replace(' ', '_');
        int level = Math.min(200, Integer.parseInt(m.group(1)));
        ItemStack mine = PetHeads.head(name); // the way it looks in the Pets menu
        if (!mine.isEmpty()) return new PetNow(mine, level);
        for (int t : new int[]{tier(line, name), 4, 5, 3, 2, 1, 0}) {
            if (t < 0) continue;
            ItemStack s = Loot.stack(id + ";" + t);
            if (!s.isEmpty() && s.get(net.minecraft.core.component.DataComponents.PROFILE) != null) return new PetNow(s, level);
        }
        return new PetNow(ItemStack.EMPTY, level); // a pet without a known head: only its bonus
    }
    /** The color of its name tells how rare it is. */
    private static int tier(Component line, String name) {
        int[] r = {-1};
        line.visit((Style st, String s) -> {
            int at = s.indexOf('\u00a7') >= 0 ? s.lastIndexOf('\u00a7', Math.max(0, s.indexOf(name))) : -1;
            if (s.contains(name)) {
                if (at >= 0 && at + 1 < s.length()) r[0] = List.of('f', 'a', '9', '5', '6', 'd').indexOf(s.charAt(at + 1));
                else if (st.getColor() != null) for (int i = 0; i < TIERS.length; i++) if (TIERS[i] == st.getColor().getValue()) r[0] = i;
            }
            return Optional.empty();
        }, Style.EMPTY);
        return r[0];
    }
}
