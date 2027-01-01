package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.SkyblockProfile;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes down every slot of the accessory menus, exactly as the game sends it, so the reader for them does not have to guess.
 * Only what is on the screen already, only into a file on this computer. Nothing is clicked and nothing is sent.
 */
final class AccLog {
    static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("sadecebar-accessory-debug.log");
    /** The number of the page is in front since 0.27.3; behind the name it was before. */
    static final Pattern TITLE = Pattern.compile("^(?:\\((\\d+)/(\\d+)\\) )?Accessory Bag(?: \\((\\d+)/(\\d+)\\))?$");
    /** So many ticks nothing may change before a page counts as complete: the server sends the items one after the other. */
    static final int STILL = 6;
    private static final int MOST = 400; // looks in one game, so a menu that changes all the time cannot fill the disk
    private static final long FULL = 12_000_000;

    private final Executor worker;
    private final Set<Long> written = new HashSet<>();
    private final Map<String, Set<Integer>> pages = new TreeMap<>(); // profile -> the pages that are in the file
    private final Map<String, Integer> all = new TreeMap<>();
    private long last;
    private int still;
    private boolean started;
    private volatile boolean full;

    AccLog(Executor worker) { this.worker = worker; }

    static boolean isMenu(String title) { return title.contains("Accessor"); }
    /** {page, pages}, or null for a menu that is not the bag itself. */
    static int[] page(String title) {
        Matcher m = TITLE.matcher(title);
        if (!m.matches()) return null;
        String a = m.group(1) != null ? m.group(1) : m.group(3), b = m.group(2) != null ? m.group(2) : m.group(4);
        return a == null ? new int[]{1, 1} : new int[]{Integer.parseInt(a), Integer.parseInt(b)};
    }

    Set<Integer> read() { return pages.getOrDefault(SkyblockProfile.name(), Set.of()); }
    int pagesOf() { return all.getOrDefault(SkyblockProfile.name(), 0); }
    boolean isFull() { return full; }

    /** Called every tick while the menu is open. @return true when a page was written down just now */
    boolean look(Minecraft mc, AbstractContainerScreen<?> s, String title) {
        List<Slot> top = new ArrayList<>(), mine = new ArrayList<>();
        long hash = title.hashCode();
        for (Slot sl : s.getMenu().slots) {
            if (!sl.hasItem()) continue;
            boolean own = sl.container == mc.player.getInventory();
            if (own && !accessory(sl.getItem())) continue;
            (own ? mine : top).add(sl);
            hash = hash * 31 + sl.index;
            hash = hash * 31 + ItemStack.hashItemAndComponents(sl.getItem());
        }
        still = hash == last ? still + 1 : 0;
        last = hash;
        if (still != STILL || top.isEmpty() || full || written.size() >= MOST || !written.add(hash)) return false;
        StringBuilder b = new StringBuilder(32_000);
        if (!started) { started = true; b.append("\n######## game started, mod ").append(FabricLoader.getInstance().getModContainer("sadecebar_drills").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?")).append('\n'); }
        int[] page = page(title);
        b.append("\n==== ").append(LocalDateTime.now().withNano(0)).append("  profile ").append(SkyblockProfile.name()).append("  title ").append(codes(s.getTitle())).append("  page ").append(page == null ? "-" : page[0] + "/" + page[1]).append("  slots ").append(s.getMenu().slots.size()).append('\n');
        TreeMap<String, List<Integer>> plain = new TreeMap<>();
        for (Slot sl : top) if (blank(sl.getItem())) plain.computeIfAbsent(BuiltInRegistries.ITEM.getKey(sl.getItem().getItem()).getPath(), k -> new ArrayList<>()).add(sl.index);
        plain.forEach((k, v) -> b.append("decoration ").append(k).append(' ').append(v).append('\n'));
        for (Slot sl : top) if (!blank(sl.getItem())) write(b, "slot " + sl.index, sl.getItem());
        for (Slot sl : mine) write(b, "in my inventory " + sl.index, sl.getItem());
        if (page != null) { pages.computeIfAbsent(SkyblockProfile.name(), k -> new TreeSet<>()).add(page[0]); all.put(SkyblockProfile.name(), page[1]); }
        worker.execute(() -> {
            try {
                if (Files.exists(FILE) && Files.size(FILE) > FULL) { full = true; return; }
                Files.createDirectories(FILE.getParent());
                Files.writeString(FILE, b, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable t) { full = true; System.err.println("[sadecebar_drills] accessory log failed: " + t); }
        });
        return true;
    }

    static boolean accessory(ItemStack st) {
        ItemLore l = st.get(DataComponents.LORE);
        if (l == null) return false;
        for (int i = l.lines().size() - 1; i >= 0; i--) { String t = ForgeData.strip(l.lines().get(i).getString()); if (!t.isBlank()) return t.contains("ACCESSORY"); }
        return false;
    }

    /** A pane without a name and without text. */
    private static boolean blank(ItemStack st) {
        ItemLore l = st.get(DataComponents.LORE);
        return ForgeData.strip(st.getHoverName().getString()).isBlank() && (l == null || l.lines().isEmpty());
    }

    private static void write(StringBuilder b, String where, ItemStack st) {
        CustomData data = st.get(DataComponents.CUSTOM_DATA);
        b.append(where).append(": ").append(BuiltInRegistries.ITEM.getKey(st.getItem())).append(" x").append(st.getCount()).append("  name ").append(codes(st.getHoverName())).append('\n');
        if (data != null) b.append("    data ").append(ascii(data.copyTag().toString())).append('\n');
        var model = st.get(DataComponents.ITEM_MODEL);
        if (model != null) b.append("    model ").append(model).append('\n');
        var head = st.get(DataComponents.PROFILE);
        if (head != null) head.partialProfile().properties().get("textures").forEach(p -> b.append("    head ").append(p.value()).append('\n'));
        if (Boolean.TRUE.equals(st.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE))) b.append("    glint\n");
        ItemLore l = st.get(DataComponents.LORE);
        if (l != null) for (Component c : l.lines()) b.append("    | ").append(codes(c)).append('\n');
    }

    /** The text with its colors, {gold}like this. Signs that are no normal letters are written as their number. */
    static String codes(Component c) {
        StringBuilder b = new StringBuilder();
        String was = "";
        for (Component p : c.toFlatList()) {
            Style s = p.getStyle();
            String now = (s.getColor() == null ? "-" : s.getColor().serialize()) + (s.isBold() ? ",bold" : "") + (s.isItalic() ? ",italic" : "") + (s.isUnderlined() ? ",line" : "") + (s.isStrikethrough() ? ",strike" : "") + (s.isObfuscated() ? ",magic" : "");
            if (!now.equals(was)) b.append('{').append(now).append('}');
            was = now;
            b.append(ascii(p.getString()));
        }
        return b.toString();
    }

    private static String ascii(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) if (ch >= 32 && ch < 127) b.append(ch); else b.append(String.format("\\u%04x", (int) ch));
        return b.toString();
    }
}
