package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.OwnedItems;
import dev.sadecebar.drills.popup.InSkyblock;
import dev.sadecebar.drills.popup.PopupConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Debug mode for the shard planner: writes the titles and texts of the menus the player opens to a file on this
 * computer, so the real texts are known before anything is read from them. Only looks; the file is sent nowhere.
 */
public final class ShardRecorder {
    private static final int PER_TITLE = 15, PER_LINE = 20, MAX_CHARS = 4_000_000;
    private static final Pattern TOPIC = Pattern.compile("hunt|fortune|shard|attribute|syphon|fus(?:e|ed|ing|ion)\\b|profile:|skills?:", Pattern.CASE_INSENSITIVE);
    /** Menus have to be about hunting: "fortune" alone is on half of all tools and gems. */
    private static final Pattern MENU_TOPIC = Pattern.compile("hunt(?!er)|shard|attribute (?:menu|level)|syphon|\\bfus(?:e|ed|ing|ion)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern CHEST = Pattern.compile("(?:Large )?Chest|.*(?:Backpack|Sack|Trade|Storage).*|You {2,}.*", Pattern.CASE_INSENSITIVE);
    /** Lines written by players are left out. */
    private static final Pattern TALK = Pattern.compile("^(?:Party|Guild|Officer|Co-op|From|To|P|G|O)\\b.{0,3}[> ].*:|^\\[[^\\]]{1,8}] .*?\\w{2,16}.{0,6}: |^\\w{2,16}: ");

    private static final Pattern OLD = Pattern.compile("^\\d{4}-\\S+ +(MENU|TAB|CHAT|hover) +(.*)$");

    private final Path file;
    private final Executor worker;
    private final Set<String> written = new HashSet<>();
    private final Map<String, Integer> perTitle = new HashMap<>();
    private String last = "", label = "";
    private long labelUntil;
    private int ticks;
    private long chars;
    private boolean started;
    public int menus, lines;
    private volatile boolean broken;
    private boolean full;

    ShardRecorder(Path file, Executor worker) { this.file = file; this.worker = worker; }

    static boolean on() { return PopupConfig.I.shardDebug; }

    /** "Recorded 3 menus", with the ones from earlier games */
    public String status() { return broken ? "Could not write the file" : full ? "The file is full" : menus == 0 ? "No menu yet, open your Hunting Box" : "Recorded " + menus + (menus == 1 ? " menu" : " menus"); }

    /** True as soon as a menu is in the file. */
    public boolean found() { return !broken && !full && menus > 0; }

    /** It is on by default, so what earlier games wrote counts too: the file stays small and nothing is in it a hundred times. */
    private void start() {
        started = true;
        try {
            if (!Files.exists(file)) return;
            chars = Files.size(file);
            for (String l : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                Matcher m = OLD.matcher(l);
                if (!m.matches()) continue;
                if (m.group(1).equals("MENU")) { menus++; perTitle.merge(m.group(2).replaceFirst("\"  slots \\d+, type .*$", "").substring(1), 1, Integer::sum); }
                else perTitle.merge(m.group(1) + m.group(2).replaceAll("\\d+", "#"), 1, Integer::sum);
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] old shard debug file: " + t); }
    }

    private void label(String s) { label = s; labelUntil = System.currentTimeMillis() + 4000; }

    void tick(Minecraft mc) {
        if (!on() || mc.player == null || ++ticks % 10 != 0) return;
        if (!InSkyblock.now()) { last = label = ""; return; }
        if (!started) start();
        if (ticks % 100 == 0) readTab(mc);
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || s instanceof InventoryScreen || s instanceof CreativeModeInventoryScreen) { last = label = ""; return; }
        String title = ForgeData.strip(s.getTitle().getString()).trim();
        if (OwnedItems.storageKey(title) != null || CHEST.matcher(title).matches()) { label = ""; return; } // what is in chests is nobody's business
        StringBuilder b = new StringBuilder();
        int items = 0;
        for (Slot sl : s.getMenu().slots) if (sl.container != mc.player.getInventory() && sl.hasItem()) { items++; item(b, sl.index, sl.getItem()); }
        String now = title + "\n" + b;
        if (items == 0 || !now.equals(last)) { last = now; if (about(now)) label("Reading..."); else label = ""; return; } // wait until everything has arrived and stands still
        if (!about(now)) { label = ""; return; }
        if (!written.add(now)) { if (label.equals("Reading...")) label("Recorded"); return; }
        label("Recorded");
        if (perTitle.merge(escaped(legacy(s.getTitle())), 1, Integer::sum) > PER_TITLE) return; // enough of this menu is in the file
        menus++;
        write("MENU \"" + escaped(legacy(s.getTitle())) + "\"  slots " + s.getMenu().slots.size() + ", type " + s.getClass().getSimpleName() + "\n" + b);
    }

    private static boolean about(String menu) { return MENU_TOPIC.matcher(ForgeData.strip(menu.replace('&', '\u00a7'))).find(); }

    private static void item(StringBuilder b, int slot, ItemStack st) {
        ItemLore lore = st.get(DataComponents.LORE);
        String name = legacy(st.getHoverName());
        if (ForgeData.strip(name).isBlank() && (lore == null || lore.lines().isEmpty())) return; // glass
        b.append("  slot ").append(slot).append("  x").append(st.getCount()).append("  ").append(escaped(name));
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        if (cd != null) { String t = cd.copyTag().toString(); b.append("   data ").append(escaped(t.length() > 200 ? t.substring(0, 200) + "..." : t)); }
        b.append('\n');
        if (lore != null) for (Component c : lore.lines()) b.append("      | ").append(escaped(legacy(c))).append('\n');
    }

    private void readTab(Minecraft mc) {
        if (mc.getConnection() == null) return;
        for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) {
            Component c = i.getTabListDisplayName();
            if (c != null && TOPIC.matcher(ForgeData.strip(c.getString())).find()) line("TAB ", c);
        }
    }

    void onChat(Component msg) {
        if (!on() || !InSkyblock.now()) return;
        if (!started) start();
        String plain = ForgeData.strip(msg.getString()).trim();
        if (!TOPIC.matcher(plain).find() || TALK.matcher(plain).find()) return;
        line("CHAT", msg);
        for (Component c : msg.toFlatList()) if (c.getStyle().getHoverEvent() instanceof HoverEvent.ShowText t) line("     hover", t.value());
    }

    private void line(String kind, Component c) {
        String s = escaped(legacy(c));
        if (perTitle.merge(kind.trim() + s.replaceAll("\\d+", "#"), 1, Integer::sum) > (kind.equals("CHAT") ? PER_LINE : 1)) return; // the same line with another number tells little new
        lines++;
        write(kind + " " + s + "\n");
    }

    /** Small note in the corner, so the player sees that it works. */
    void draw(GuiGraphicsExtractor g) {
        if (!on() || label.isEmpty() || System.currentTimeMillis() > labelUntil) return;
        Minecraft mc = Minecraft.getInstance();
        String t = "Shard Planner: " + (broken ? "Could not write the file" : full ? "The file is full" : label);
        int y = PopupConfig.I.forgeDebug ? 28 : 2;
        g.fill(2, y, 10 + mc.font.width(t), y + 13, 0xE0000000);
        g.text(mc.font, t, 6, y + 3, label.startsWith("Recorded") ? 0xFF55FF55 : 0xFFFFAA00, false);
    }

    private void write(String text) {
        if (full = chars + text.length() > MAX_CHARS) return;
        chars += text.length();
        String out = LocalDateTime.now().withNano(0) + "  " + text;
        worker.execute(() -> {
            try { Files.writeString(file, out, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
            catch (Throwable e) { broken = true; System.err.println("[sadecebar_drills] shard debug file: " + e); }
        });
    }

    /** Text with color codes, because the color often says if something is locked. */
    static String legacy(Component c) {
        StringBuilder b = new StringBuilder();
        String before = "";
        for (Component p : c.toFlatList()) {
            TextColor k = p.getStyle().getColor();
            String code = k == null ? "" : code(k.getValue());
            if (p.getStyle().isBold()) code += "\u00a7l";
            if (p.getStyle().isStrikethrough()) code += "\u00a7m";
            if (!code.equals(before)) b.append(code.isEmpty() ? "\u00a7r" : code);
            before = code;
            b.append(p.getString());
        }
        return b.toString();
    }
    private static String code(int rgb) {
        int[] known = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
        for (int i = 0; i < 16; i++) if (known[i] == (rgb & 0xFFFFFF)) return "\u00a7" + Integer.toHexString(i);
        return String.format("\u00a7#%06x", rgb & 0xFFFFFF);
    }
    static String escaped(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (c == '\u00a7') b.append('&'); else if (c < 0x20 || c > 0x7e) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
        return b.toString();
    }
}
