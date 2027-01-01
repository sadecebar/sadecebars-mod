package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.popup.InSkyblock;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Writes down what lies around after a dragon of the Dragon's Nest has died, so the dragon reveal can be built on facts: which things appear, where, when, and what of it is one's own.
 * It only looks and writes one file on this computer. Nothing is sent, picked up or hidden, and the names of other players are left out.
 */
public final class DragonLog {
    private DragonLog() {}

    static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("sadecebar-dragon-debug.log");
    /** Milliseconds: how long it looks after a dragon died, how far back it remembers, and the size where the file is full. */
    static final long WINDOW = 60_000, BEFORE = 5_000, FULL = 12_000_000;
    private static final EquipmentSlot[] HOLDS = {EquipmentSlot.HEAD, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.CHEST};
    private static final Pattern SPAWNED = Pattern.compile("The (.{2,20}) Dragon has spawned!"), DOWN = Pattern.compile("^\\s*([A-Z]{3,12}) DRAGON DOWN!\\s*$"),
            TOPIC = Pattern.compile("(?i)dragon|summoning eye|your damage|damager|drop|pet\\b|picked up|loot|inventory|essence|fragment|pearl|\\u262c"),
            TALK = Pattern.compile("^((?:\\[\\d+] )?(?:\\S )?(?:\\[[A-Z+]+] )?)(\\w{2,16})(?: \\S)?: |^(?:Party|Guild|Officer|Co-op) > |^(?:From|To) (?:\\[|\\w{2,16}: )");
    /** Words of items and dragons: a player with such a name must not make holes in the names of the loot. */
    private static final Set<String> WORDS = Set.of("dragon", "ender", "old", "young", "strong", "wise", "superior", "unstable", "protector", "holy", "fragment", "pearl", "pet", "claw", "horn", "scale", "lvl", "aspect", "power", "rune", "end", "the", "summoning", "eye", "your", "damage", "position", "damager");

    /** One thing in the world. */
    private static final class Seen { int n; long born; String text = "", bag = ""; double x, y, z; int tick; }
    private static final Map<UUID, Seen> seen = new HashMap<>();
    private static final Map<UUID, String> others = new HashMap<>(); // another player -> P1, P2 ...
    private static final List<String> lines = new ArrayList<>();
    static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "sadecebar-dragon-log"); t.setDaemon(true); return t; });
    private static Object level;
    private static long down, sent, last; // 0 = no dragon has died
    private static int number, ticks, things, problems;
    private static Map<String, Integer> bag = Map.of();
    private static final Set<String> bosses = new HashSet<>();
    private static volatile boolean broken, full;
    private static final AtomicInteger dragons = new AtomicInteger(); // in the file
    /** for tests */
    public static String testArea;
    static boolean quiet;

    static boolean on() { return NucleusConfig.I.recorder; }
    private static boolean here() { return testArea != null ? testArea.equals("The End") : InSkyblock.now() && NucleusChat.area().equals("The End"); }

    /** For the menu. */
    public static String status() {
        int n = dragons.get();
        return broken ? "Could not write the file" : full ? "The file is full" : n == 0 ? "No dragon yet" : "Recorded " + n + (n == 1 ? " dragon" : " dragons");
    }
    public static boolean found() { return dragons.get() > 0 && !broken && !full; }
    private static void count() {
        try { if (Files.exists(FILE)) { try (var l = Files.lines(FILE, StandardCharsets.UTF_8)) { dragons.addAndGet((int) l.filter(s -> s.startsWith("=== DOWN")).count()); } full = Files.size(FILE) > FULL; } }
        catch (Throwable t) { problem("counting", t); }
    }

    static void init() {
        WRITER.execute(DragonLog::count);
        ClientReceiveMessageEvents.ALLOW_GAME.register(Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first"), (message, overlay) -> {
            if (!overlay && on()) try { read(message); } catch (Throwable t) { problem("reading", t); }
            return true; // never stops a message
        });
    }

    private static void read(Component message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || testArea == null && !InSkyblock.now()) return;
        String area = testArea != null ? testArea : NucleusChat.area();
        if (!area.isEmpty() && !area.equals("The End")) return; // right after a teleport the tab list does not know the area yet
        String plain = ForgeData.strip(message.getString());
        if (talk(mc, plain.strip())) return; // what players write is nobody's business
        var d = DOWN.matcher(plain);
        if (d.matches()) { begin(mc, d.group(1)); say("CHAT " + clean(message)); return; }
        if (SPAWNED.matcher(plain).find()) { finish(mc, "a new dragon"); bosses.clear(); head("SPAWN"); say("CHAT " + clean(message)); return; }
        if (down != 0 || here() && TOPIC.matcher(plain).find()) say("CHAT " + clean(message));
    }

    static boolean talk(Minecraft mc, String s) {
        var m = TALK.matcher(s);
        if (!m.find()) return false;
        if (m.group(2) == null || !m.group(1).isEmpty()) return true;
        if (mc.getConnection() != null) for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) if (i.getProfile().name().equals(m.group(2))) return true;
        return mc.level.players().stream().anyMatch(p -> p.getGameProfile().name().equals(m.group(2)));
    }

    private static void head(String what) { lines.add("=== " + what + " " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")) + ", mod " + FabricLoader.getInstance().getModContainer("sadecebar_drills").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?")); }

    private static void begin(Minecraft mc, String type) {
        finish(mc, "another dragon");
        long now = System.currentTimeMillis();
        down = now;
        things = 0;
        number = 0;
        others.clear();
        known.clear();
        head("DOWN " + type);
        say(String.format(Locale.ROOT, "ME %s, %d players near, %d things known", at(mc.player.getX(), mc.player.getY(), mc.player.getZ()), mc.level.players().size() - 1, seen.size()));
        for (AbstractClientPlayer p : mc.level.players()) if (p != mc.player && p.distanceTo(mc.player) < 60) say(String.format(Locale.ROOT, "PLAYER %s %s, %.1f from me", who(p), at(p.getX(), p.getY(), p.getZ()), p.distanceTo(mc.player)));
        nest(mc);
        for (Map.Entry<UUID, Seen> e : seen.entrySet()) { // what came a moment before the chat line
            Seen s = e.getValue();
            if (s.born < now - BEFORE) continue;
            s.n = ++number; things++;
            lines.add(String.format(Locale.ROOT, "%+7.2f NEW #%d %s %s", (s.born - now) / 1000.0, s.n, s.text, at(s.x, s.y, s.z)));
        }
        bag = bag(mc);
    }

    /** Where the altar is and how much of the island the game has loaded: the scene is going to play there. */
    private static void nest(Minecraft mc) {
        Map<String, List<BlockPos>> found = new TreeMap<>();
        int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4, chunks = 0;
        for (int x = cx - 8; x <= cx + 8; x++) for (int z = cz - 8; z <= cz + 8; z++) {
            LevelChunk c = mc.level.getChunkSource().getChunk(x, z, false);
            if (c == null) continue;
            chunks++;
            if (Math.abs(x - cx) > 6 || Math.abs(z - cz) > 6) continue;
            LevelChunkSection[] all = c.getSections();
            for (int i = 0; i < all.length; i++) {
                if (all[i].hasOnlyAir() || !all[i].maybeHas(DragonLog::altar)) continue;
                int y0 = c.getSectionYFromSectionIndex(i) << 4;
                for (int k = 0; k < 4096; k++) {
                    BlockState b = all[i].getBlockState(k & 15, k >> 8, k >> 4 & 15);
                    if (!altar(b)) continue;
                    String name = BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath() + (b.is(Blocks.END_PORTAL_FRAME) ? b.getValue(EndPortalFrameBlock.HAS_EYE) ? " with eye" : " empty" : "");
                    List<BlockPos> l = found.computeIfAbsent(name, q -> new ArrayList<>());
                    if (l.size() < 24) l.add(new BlockPos((x << 4) + (k & 15), y0 + (k >> 8), (z << 4) + (k >> 4 & 15)));
                }
            }
        }
        say("NEST " + chunks + " of 289 chunks loaded, view distance " + mc.options.getEffectiveRenderDistance() + ", dimension " + mc.level.dimension().identifier());
        found.forEach((k, v) -> say("NEST " + k + ": " + String.join(" ", v.stream().map(p -> p.getX() + "," + p.getY() + "," + p.getZ()).toList())));
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof EndCrystal) say("NEST crystal " + at(e.getX(), e.getY(), e.getZ()));
        if (!shaped) try { shape(mc, found); } catch (Throwable t) { problem("reading the place", t); }
    }

    private static boolean shaped; // once per game, it does not change
    /** The colors of the air, and how the ground around the altar lies, so the camera of the scene finds its way. */
    private static void shape(Minecraft mc, Map<String, List<BlockPos>> found) {
        say(look(mc));
        List<BlockPos> frames = new ArrayList<>();
        found.forEach((k, v) -> { if (k.startsWith("end_portal_frame") || k.equals("dragon_egg")) frames.addAll(v); });
        if (frames.isEmpty()) return;
        int x = 0, y = 0, z = 0;
        for (BlockPos f : frames) { x += f.getX(); y += f.getY(); z += f.getZ(); }
        int cx = Math.round(x / (float) frames.size()), cy = Math.round(y / (float) frames.size()), cz = Math.round(z / (float) frames.size());
        Map<String, Integer> kinds = new java.util.LinkedHashMap<>();
        List<String> rows = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dz = -24; dz <= 24; dz++) {
            StringBuilder b = new StringBuilder();
            for (int dx = -24; dx <= 24; dx++) { // how high the ground is, and what it is made of
                int dy = 6;
                while (dy > -20 && mc.level.getBlockState(at.set(cx + dx, cy + dy, cz + dz)).isAir()) dy--;
                String name = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(at).getBlock()).getPath();
                b.append(dx == -24 ? "" : " ").append(dy).append('.').append(kinds.computeIfAbsent(name, q -> kinds.size()));
            }
            rows.add(b.toString());
        }
        say("SHAPE around " + cx + "," + cy + "," + cz + ", rows go south, height.block: " + String.join(" ", kinds.keySet()));
        for (String r : rows) lines.add("        | " + r);
        shaped = true;
    }
    /** The light and the fog where the camera is. */
    static String look(Minecraft mc) {
        var p = mc.gameRenderer.mainCamera().attributeProbe();
        return String.format(Locale.ROOT, "LOOK fog #%08x from %.1f to %.1f, sky #%08x to %.1f, block light #%08x, sky light #%08x x%.2f level %.1f, ambient #%08x, light here %d", p.getValue(EnvironmentAttributes.FOG_COLOR, 1f), p.getValue(EnvironmentAttributes.FOG_START_DISTANCE, 1f), p.getValue(EnvironmentAttributes.FOG_END_DISTANCE, 1f),
                p.getValue(EnvironmentAttributes.SKY_COLOR, 1f), p.getValue(EnvironmentAttributes.SKY_FOG_END_DISTANCE, 1f), p.getValue(EnvironmentAttributes.BLOCK_LIGHT_TINT, 1f), p.getValue(EnvironmentAttributes.SKY_LIGHT_COLOR, 1f), p.getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, 1f), p.getValue(EnvironmentAttributes.SKY_LIGHT_LEVEL, 1f),
                p.getValue(EnvironmentAttributes.AMBIENT_LIGHT_COLOR, 1f), mc.level.getRawBrightness(mc.player.blockPosition(), 0));
    }
    private static boolean altar(BlockState b) { Block k = b.getBlock(); return k == Blocks.END_PORTAL_FRAME || k == Blocks.DRAGON_EGG || k == Blocks.END_PORTAL || k == Blocks.BEACON; }

    static void tick(Minecraft mc) {
        if (level != mc.level) { if (level != null) finish(mc, "left the island"); level = mc.level; seen.clear(); bosses.clear(); }
        if (!on() || mc.level == null || mc.player == null || down == 0 && !here()) { if (down != 0 && !on()) finish(mc, "switched off"); flush(false); return; }
        long now = System.currentTimeMillis();
        ticks++;
        for (Entity e : mc.level.entitiesForRendering()) {
            boolean loot = e instanceof ArmorStand || e instanceof ItemEntity || e instanceof Display.TextDisplay || e instanceof Display.ItemDisplay;
            if (!loot) continue;
            Seen s = seen.get(e.getUUID());
            boolean fresh = s == null;
            if (fresh) { s = new Seen(); s.born = now; seen.put(e.getUUID(), s); }
            s.tick = ticks; s.x = e.getX(); s.y = e.getY(); s.z = e.getZ();
            if (!fresh && down == 0 && (now - s.born > BEFORE || ticks % 4 != 0)) continue; // between two fights nobody needs every change
            String text = text(e);
            if (down != 0 && fresh) { s.n = ++number; things++; s.text = text; say("NEW #" + s.n + " " + text + " " + place(mc, e.getX(), e.getY(), e.getZ())); last = now; }
            else if (!text.equals(s.text)) { s.text = text; if (down != 0) { if (s.n == 0) s.n = ++number; say("NOW #" + s.n + " " + text + (now - s.born > BEFORE + now - down ? ", was there long before" : "") + " " + place(mc, e.getX(), e.getY(), e.getZ())); last = now; } }
            if (down == 0 && text.contains("Dragon") && bosses.size() < 40 && bosses.add(text.replaceAll("[\\d,.]+", "#"))) say("FIGHT " + text + " " + at(e.getX(), e.getY(), e.getZ())); // the name of the living dragon
        }
        for (var i = seen.entrySet().iterator(); i.hasNext(); ) {
            Seen s = i.next().getValue();
            if (s.tick == ticks) continue;
            i.remove();
            if (down != 0 && s.n != 0) { say(String.format(Locale.ROOT, "GONE #%d after %.2f s, last %s", s.n, (now - s.born) / 1000.0, place(mc, s.x, s.y, s.z))); last = now; }
        }
        if (down != 0) {
            Map<String, Integer> b = bag(mc);
            Set<String> ids = new HashSet<>(b.keySet()); ids.addAll(bag.keySet());
            for (String id : ids) { int more = b.getOrDefault(id, 0) - bag.getOrDefault(id, 0); if (more != 0) { say(String.format(Locale.ROOT, "BAG %+d %s%s", more, id, mc.gui.screen() != null ? ", a menu is open" : "")); last = now; } }
            bag = b;
            if (ticks % 40 == 0) { StringBuilder p = new StringBuilder("ME " + at(mc.player.getX(), mc.player.getY(), mc.player.getZ())); for (AbstractClientPlayer q : mc.level.players()) if (q != mc.player && q.distanceTo(mc.player) < 60) p.append(", ").append(who(q)).append(' ').append(at(q.getX(), q.getY(), q.getZ())); say(p.toString()); }
            if (now - down > WINDOW) finish(mc, "time is over");
        }
        flush(false);
    }

    private static void finish(Minecraft mc, String why) {
        if (down == 0) return;
        say("END " + why + ", " + things + " things, the last change " + String.format(Locale.ROOT, "%.2f", last < down ? 0 : (last - down) / 1000.0) + " s after the dragon");
        down = 0;
        dragons.incrementAndGet();
        flush(true);
        if (quiet || mc.player == null) return;
        mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Sadecebar's Mod: ").withStyle(ChatFormatting.GOLD).append(Component.literal("dragon recorded, " + things + " things. Thanks!").withStyle(ChatFormatting.WHITE)));
    }

    /** Another world or the end of the game. */
    static void stop() { try { finish(Minecraft.getInstance(), "the game was closed"); flush(true); WRITER.shutdown(); WRITER.awaitTermination(2, TimeUnit.SECONDS); } catch (Throwable t) { problem("closing", t); } }

    // ---- how things are written

    static String text(Entity e) {
        StringBuilder b = new StringBuilder(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath());
        Component name = e.getCustomName();
        if (name != null) b.append(" \"").append(clean(name)).append('"');
        switch (e) {
            case ItemEntity i -> b.append(" [").append(item(i.getItem())).append(']');
            case ArmorStand a -> { for (EquipmentSlot s : HOLDS) { ItemStack st = a.getItemBySlot(s); if (!st.isEmpty()) b.append(' ').append(s.getName()).append(" [").append(item(st)).append(']'); } if (a.isMarker()) b.append(" marker"); if (a.isSmall()) b.append(" small"); }
            case Display.TextDisplay t -> { var r = t.textRenderState(); if (r != null) b.append(" text \"").append(clean(r.text())).append('"'); }
            case Display.ItemDisplay d -> { var r = d.itemRenderState(); if (r != null && !r.itemStack().isEmpty()) b.append(" shows [").append(item(r.itemStack())).append(']'); }
            default -> { }
        }
        if (name != null && !e.isCustomNameVisible()) b.append(" name-hidden");
        if (e.isInvisible()) b.append(" invisible");
        if (e.isCurrentlyGlowing()) b.append(" glowing");
        return b.toString();
    }
    private static String item(ItemStack s) {
        String id = SkyblockItems.idOf(s);
        return (id == null ? BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() : id) + " x" + s.getCount() + " \"" + clean(s.getHoverName()) + '"';
    }
    static Map<String, Integer> bag(Minecraft mc) {
        Map<String, Integer> m = new HashMap<>();
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (!s.isEmpty()) { String id = SkyblockItems.idOf(s); m.merge((id == null ? BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() : id) + " \"" + clean(s.getHoverName()) + '"', s.getCount(), Integer::sum); } }
        return m;
    }
    static String at(double x, double y, double z) { return String.format(Locale.ROOT, "(%.2f %.2f %.2f)", x, y, z); }
    private static String place(Minecraft mc, double x, double y, double z) {
        StringBuilder b = new StringBuilder(at(x, y, z)).append(String.format(Locale.ROOT, " me %.1f", Math.sqrt(mc.player.distanceToSqr(x, y, z))));
        AbstractClientPlayer best = null; double far = 40 * 40;
        for (AbstractClientPlayer p : mc.level.players()) { double q = p.distanceToSqr(x, y, z); if (p != mc.player && q < far) { far = q; best = p; } }
        return best == null ? b.toString() : b.append(String.format(Locale.ROOT, " %s %.1f", who(best), Math.sqrt(far))).toString();
    }
    private static String who(AbstractClientPlayer p) { return others.computeIfAbsent(p.getUUID(), k -> "P" + (others.size() + 1)); }

    /** With color codes, and without the names of other players. */
    static String clean(Component c) {
        StringBuilder b = new StringBuilder();
        String before = "";
        for (Component p : c.toFlatList()) {
            TextColor k = p.getStyle().getColor();
            String code = k == null ? "" : code(k.getValue());
            if (p.getStyle().isBold()) code += "&l";
            if (!code.equals(before)) b.append(code.isEmpty() ? "&r" : code);
            before = code;
            b.append(p.getString());
        }
        return names(escaped(b.toString()));
    }
    private static final int[] COLORS = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static String code(int rgb) {
        for (int i = 0; i < 16; i++) if (COLORS[i] == (rgb & 0xFFFFFF)) return "&" + Integer.toHexString(i);
        return String.format("&#%06x", rgb & 0xFFFFFF);
    }
    private static String escaped(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (c == '\u00a7') b.append('&'); else if (c < 0x20 || c > 0x7e) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
        return b.toString();
    }
    private static final Pattern RANKED = Pattern.compile("(\\[(?:&.)*[A-Z]{3,9}(?:&.|\\+)*](?:&.)* ?)\\w{2,16}"), DAMAGER = Pattern.compile("(Damager(?:&.|[ -])*(?:\\[[^\\]]*](?:&.| )*)?)\\w{2,16}");
    private static final Map<String, String> known = new HashMap<>();
    static String names(String s) {
        if (known.size() > 4000) known.clear();
        return known.computeIfAbsent(s, DragonLog::hide);
    }
    private static String hide(String s) {
        s = DAMAGER.matcher(RANKED.matcher(s).replaceAll("$1<player>")).replaceAll("$1<player>");
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return s;
        String me = mc.player.getGameProfile().name();
        for (AbstractClientPlayer p : mc.level.players()) s = without(s, p.getGameProfile().name(), me);
        if (mc.getConnection() != null) for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) s = without(s, i.getProfile().name(), me);
        return s;
    }
    private static String without(String s, String name, String me) {
        if (name.length() < 3 || name.startsWith("!") || name.equals(me) || !s.contains(name) || WORDS.contains(name.toLowerCase(Locale.ROOT))) return s;
        return s.replaceAll("(?<!(?<!&)\\w)" + Pattern.quote(name) + "(?!\\w)", "<player>");
    }

    // ---- the file

    private static void say(String s) { lines.add(down == 0 ? "        " + s : String.format(Locale.ROOT, "%+7.2f %s", (System.currentTimeMillis() - down) / 1000.0, s)); }

    private static void flush(boolean now) {
        long t = System.currentTimeMillis();
        if (lines.isEmpty() || !now && t - sent < 3000) return;
        sent = t;
        String all = String.join("\n", lines) + "\n";
        lines.clear();
        WRITER.execute(() -> {
            try {
                if (Files.exists(FILE) && Files.size(FILE) > FULL) { full = true; return; }
                Files.createDirectories(FILE.getParent());
                Files.writeString(FILE, all, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable e) { broken = true; problem("writing", e); }
        });
    }
    private static void problem(String where, Throwable t) { if (problems++ < 5) System.err.println("[sadecebar_drills] dragon log problem while " + where + ": " + t); }
}
