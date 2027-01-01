package dev.sadecebar.drills.popup;

import dev.sadecebar.drills.nucleus.NucleusChat;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Looks only at the player's own inventory contents (already on the client) and notices when the count of
 * a listed item goes up while no menu is open. Reads nothing from the server, sends nothing.
 */
public final class DropDetector {
    private static Map<String, Integer> last = null;
    private static final Map<String, Long> cooldown = new HashMap<>();
    private static int warmup = 0;
    /** An item that a Crystal Nucleus cutscene may be about: the pop-up waits, so it does not tell too early. */
    private record Waiting(ItemStack stack, DropList.Drop drop, long came) {}
    private static Waiting waiting;

    private DropDetector() {}

    public static void tick(Minecraft mc) {
        try {
            if (mc.player == null || mc.level == null) { last = null; warmup = 0; waiting = null; return; }
            if (waiting != null) {
                Waiting w = waiting;
                Boolean may = NucleusChat.popup(w.drop().id, w.came());
                if (may != null && (!may || mc.gui.screen() == null)) { waiting = null; if (may) PopupShow.show(mc, w.stack(), w.drop()); }
            }
            Map<String, Integer> now = new HashMap<>();
            Map<String, ItemStack> sample = new HashMap<>();
            for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
                if (st.isEmpty()) continue;
                String key = keyOf(st);
                if (key == null) continue;
                now.merge(key, st.getCount(), Integer::sum);
                sample.putIfAbsent(key, st);
            }
            boolean menuOpen = mc.gui.screen() != null;
            if (last == null || warmup < 60) { warmup++; last = now; return; }
            if (!menuOpen && PopupConfig.I.enabled) {
                long tick = mc.level.getGameTime();
                for (Map.Entry<String, Integer> e : now.entrySet()) {
                    int before = last.getOrDefault(e.getKey(), 0);
                    if (e.getValue() <= before) continue;
                    DropList.Drop d = DropList.BY_ID.get(e.getKey());
                    if (d == null || PopupConfig.I.disabled.contains(d.id)) continue;
                    Long cd = cooldown.get(d.id);
                    if (cd != null && tick - cd < 60) continue;
                    cooldown.put(d.id, tick);
                    Boolean may = NucleusChat.popup(d.id, System.currentTimeMillis());
                    if (may == null) { waiting = new Waiting(sample.get(e.getKey()).copy(), d, System.currentTimeMillis()); continue; }
                    if (!may) continue;
                    PopupShow.show(mc, sample.get(e.getKey()), d);
                    break; // one pop-up at a time
                }
            }
            last = now;
        } catch (Throwable ignored) { }
    }

    /** Maps an item stack to the id used in the drop list, or null if it is not a listed item. */
    private static String keyOf(ItemStack st) {
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        if (cd != null) {
            CompoundTag tag = cd.copyTag();
            String id = tag.getString("id").orElse("");
            if (!id.isEmpty()) {
                if (id.equals("ENCHANTED_BOOK")) {
                    CompoundTag en = tag.getCompoundOrEmpty("enchantments");
                    for (String k : en.keySet()) {
                        int lvl = en.getInt(k).orElse(0);
                        String book = "ENCHANTMENT_" + k.toUpperCase(Locale.ROOT) + "_" + lvl;
                        if (DropList.BY_ID.containsKey(book)) return book;
                        if (k.equals("sharpness") && lvl == 7) return "X_Enchanted Book (Sharpness VII)";
                    }
                }
                if (DropList.BY_ID.containsKey(id)) return id;
            }
        }
        String name = st.getHoverName().getString().trim().toLowerCase(Locale.ROOT);
        DropList.Drop byName = DropList.BY_NAME.get(name);
        return byName == null ? null : byName.id;
    }
}
