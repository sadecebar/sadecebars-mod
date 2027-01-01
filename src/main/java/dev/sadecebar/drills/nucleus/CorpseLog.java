package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.popup.InSkyblock;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Writes down what the game shows when a Frozen Corpse is opened, and which kinds of blocks and which light there are in a mineshaft, so the corpse reveal looks and sounds like the real place.
 * Only how many blocks of each kind, never where they are: this is no copy of the map. Nothing is sent, and what players write and their names are left out.
 */
public final class CorpseLog {
    private CorpseLog() {}

    static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("sadecebar-corpse-debug.log");
    /** Milliseconds before and after a corpse, the size where the file is full, and so many corpses of a type are written down with everything around them. */
    static final long BEFORE = 4_000, AFTER = 8_000, FULL = 8_000_000;
    static final int WHOLE = 20;
    private static final long[] LOOKS = {5_000, 60_000, 180_000};
    private static final Pattern TUNNEL = Pattern.compile("Glacite|Fossil|Dwarven Base Camp"), TAB = Pattern.compile("(?i)corpse|looted|mineshaft|cold");

    private enum Place { NOWHERE, TUNNELS, SHAFT }
    private record Line(long at, String text) {}
    private static final LootReader READER = new LootReader(true);
    private static final Deque<Line> chat = new ArrayDeque<>(), sounds = new ArrayDeque<>();
    private static final List<String> lines = new ArrayList<>();
    private static final Map<String, Integer> whole = new HashMap<>(); // type -> so many are in the file
    private static final Map<String, Integer> heard = new TreeMap<>();
    private static final AtomicInteger corpses = new AtomicInteger();
    private static volatile boolean broken, full;
    private static Object level;
    private static Place place = Place.NOWHERE;
    private static long came, opened, sent;
    private static int looks, tunnelLooks, ticks, extra, problems;
    private static boolean everything;
    private static Map<String, Integer> bag = Map.of();
    /** for tests */
    public static String testArea, testZone;

    static boolean on() { return NucleusConfig.I.recorder; }
    /** For the menu, only the corpses. */
    static String status() {
        int n = corpses.get();
        if (broken) return "Could not write the file";
        if (full) return "The file is full";
        return n == 0 ? "No corpse yet" : "Recorded " + n + (n == 1 ? " corpse" : " corpses");
    }
    static boolean found() { return corpses.get() > 0 && !broken && !full; }

    static void init() {
        DragonLog.WRITER.execute(() -> {
            try {
                if (!Files.exists(FILE)) return;
                Map<String, Integer> m = new HashMap<>();
                try (var l = Files.lines(FILE, StandardCharsets.UTF_8)) { l.filter(s -> s.startsWith("=== CORPSE ")).forEach(s -> m.merge(s.split(" ")[2], 1, Integer::sum)); }
                full = Files.size(FILE) > FULL;
                int n = m.values().stream().mapToInt(i -> i).sum();
                Minecraft.getInstance().execute(() -> { m.forEach((k, v) -> whole.merge(k, v, Integer::sum)); corpses.addAndGet(n); });
            } catch (Throwable t) { problem("counting", t); }
        });
        ClientReceiveMessageEvents.ALLOW_GAME.register(Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first"), (message, overlay) -> {
            if (!overlay && on() && place == Place.SHAFT) try { read(message); } catch (Throwable t) { problem("reading", t); }
            return true; // never stops a message
        });
    }
    private static boolean listening;
    private static void sound(SoundInstance s) {
        if (!on() || place == Place.NOWHERE) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (!mc.isSameThread() || mc.player == null || s.getIdentifier().getNamespace().equals("sadecebar_drills")) return;
            String id = s.getIdentifier().getNamespace().equals("minecraft") ? s.getIdentifier().getPath() : s.getIdentifier().toString();
            if (heard.size() < 150 || heard.containsKey(id)) heard.merge(id, 1, Integer::sum);
            if (place != Place.SHAFT) return;
            double far = s.isRelative() ? 0 : Math.sqrt(mc.player.distanceToSqr(s.getX(), s.getY(), s.getZ()));
            String t = String.format(Locale.ROOT, "SOUND %s, volume %.2f, pitch %.2f, %.1f from me", id, s.getVolume(), s.getPitch(), far);
            if (opened != 0) { if (everything && extra++ < 120) say(t); return; }
            sounds.add(new Line(System.currentTimeMillis(), t));
            if (sounds.size() > 80) sounds.poll();
        } catch (Throwable t) { problem("listening", t); }
    }

    private static void read(Component message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        boolean was = READER.items();
        LootReader.Answer a = READER.line(message.getString(), now);
        if (!a.hold() && DragonLog.talk(mc, ForgeData.strip(message.getString()).strip())) return; // what players write is nobody's business
        String text = DragonLog.clean(message);
        if (!was && READER.items()) begin(mc, READER.kind(), now);
        if (opened != 0) say("CHAT " + text);
        else { chat.add(new Line(now, "CHAT " + text)); if (chat.size() > 40) chat.poll(); }
        if (a.done() == null) return;
        for (LootReader.Item i : a.done()) if (Loot.corpseId(i.name()) == null) say("UNKNOWN thing " + i.name());
        for (String s : READER.strange()) say("UNKNOWN line in the loot: " + s);
        for (LootReader.Item i : a.done()) if (CorpseDrops.RARE.contains(String.valueOf(Loot.corpseId(i.name())))) say("RARE " + i.name());
    }

    private static void begin(Minecraft mc, String type, long now) {
        end("the next corpse");
        everything = whole.merge(type, 1, Integer::sum) <= WHOLE;
        opened = now; extra = 0;
        head("CORPSE " + type);
        for (Deque<Line> d : List.of(sounds, chat)) { if (everything || d == chat) for (Line l : d) if (now - l.at() < (d == chat ? 500 : BEFORE)) lines.add(String.format(Locale.ROOT, "%+7.2f %s", (l.at() - now) / 1000.0, l.text())); d.clear(); }
        bag = DragonLog.bag(mc);
        if (!everything) return;
        say("ME " + DragonLog.at(mc.player.getX(), mc.player.getY(), mc.player.getZ()) + " looks " + Math.round(mc.player.getYRot()) + " " + Math.round(mc.player.getXRot()));
        say("SIDEBAR " + String.join(" | ", sidebar(mc)));
        say(DragonLog.look(mc));
        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof ArmorStand s && s.distanceTo(mc.player) < 8 && n++ < 16) say(String.format(Locale.ROOT, "STAND %.1f from me, turned %d: %s%s", s.distanceTo(mc.player), Math.round(s.getYRot()), DragonLog.text(s), pose(s)));
    }
    /** How the frozen body sits. */
    private static String pose(ArmorStand s) {
        StringBuilder b = new StringBuilder();
        for (EquipmentSlot q : new EquipmentSlot[]{EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (!s.getItemBySlot(q).isEmpty()) b.append(' ').append(q.getName()).append(" [").append(DragonLog.clean(s.getItemBySlot(q).getHoverName())).append(']');
        Rotations[] r = {s.getHeadPose(), s.getBodyPose(), s.getLeftArmPose(), s.getRightArmPose(), s.getLeftLegPose(), s.getRightLegPose()};
        String[] n = {"head", "body", "left arm", "right arm", "left leg", "right leg"};
        for (int i = 0; i < 6; i++) b.append(String.format(Locale.ROOT, ", %s %.0f %.0f %.0f", n[i], r[i].x(), r[i].y(), r[i].z()));
        return b.toString();
    }
    private static void end(String why) {
        if (opened == 0) return;
        if (everything) say("END " + why);
        opened = 0;
        corpses.incrementAndGet();
        flush(true);
    }

    static void tick(Minecraft mc) {
        if (!listening) { listening = true; mc.getSoundManager().addListener((s, w, range) -> sound(s)); }
        long now = System.currentTimeMillis();
        if (level != mc.level) { level = mc.level; leave(); }
        if (!on() || mc.level == null || mc.player == null) { if (opened != 0) end("switched off"); flush(false); return; }
        if (READER.busy()) READER.tick(now);
        if (ticks++ % 20 == 0) where(mc, now);
        if (opened != 0) {
            Map<String, Integer> b = DragonLog.bag(mc);
            Set<String> ids = new HashSet<>(b.keySet()); ids.addAll(bag.keySet());
            for (String id : ids) { int more = b.getOrDefault(id, 0) - bag.getOrDefault(id, 0); if (more != 0 && extra++ < 120) say(String.format(Locale.ROOT, "BAG %+d %s%s", more, id, mc.gui.screen() != null ? ", a menu is open" : "")); }
            bag = b;
            if (now - opened > AFTER) end("time is over");
        }
        if (place == Place.SHAFT && looks < LOOKS.length && now - came > LOOKS[looks]) { looks++; look(mc, 9, 400); }
        if (place == Place.TUNNELS && tunnelLooks < 4 && now - came > 10_000) { tunnelLooks++; came = now + 240_000; look(mc, 3, 40); }
        count();
        flush(false);
    }

    private static void where(Minecraft mc, long now) {
        String area = testArea != null ? testArea : InSkyblock.now() ? NucleusChat.area() : "", zone = testZone != null ? testZone : String.join(" ", sidebar(mc));
        Place p = area.contains("Mineshaft") ? Place.SHAFT : area.equals("Dwarven Mines") && TUNNEL.matcher(zone).find() ? Place.TUNNELS : Place.NOWHERE;
        if (p == place || p == Place.NOWHERE && place == Place.SHAFT && area.isEmpty()) return;
        if (place != Place.NOWHERE) leave();
        place = p; came = now; looks = 0;
        if (p != Place.SHAFT) return;
        head("SHAFT");
        say("SIDEBAR " + String.join(" | ", sidebar(mc)));
        List<String> tab = new ArrayList<>();
        if (mc.getConnection() != null) for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) { Component n = i.getTabListDisplayName(); if (n != null && TAB.matcher(n.getString()).find() && tab.size() < 20) tab.add(DragonLog.clean(n).strip()); }
        say("TAB " + String.join(" | ", tab));
    }
    private static void leave() {
        if (opened != 0) end("left the island");
        if (place != Place.NOWHERE && !heard.isEmpty()) { StringBuilder b = new StringBuilder("SOUNDS in the " + place.name().toLowerCase(Locale.ROOT) + ":"); heard.forEach((k, v) -> b.append(' ').append(k).append(" x").append(v)); say(b.toString()); }
        heard.clear(); chat.clear(); sounds.clear(); READER.reset(); todo = null;
        place = Place.NOWHERE;
    }

    /** The lines beside the screen, with colors. */
    static List<String> sidebar(Minecraft mc) {
        List<String> l = new ArrayList<>();
        try {
            var b = mc.level.getScoreboard();
            var o = b.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (o == null) return l;
            for (PlayerScoreEntry e : b.listPlayerScores(o).stream().filter(e -> !e.isHidden()).sorted((x, y) -> y.value() - x.value()).limit(20).toList()) l.add(DragonLog.clean(PlayerTeam.formatNameForTeam(b.getPlayersTeam(e.owner()), e.ownerName())).strip());
        } catch (RuntimeException e) { problem("reading the sidebar", e); }
        return l;
    }

    // ---- which kinds of blocks there are: a few parts of the world with every tick, so nothing stands still

    private static Deque<LevelChunkSection> todo;
    private static final Map<String, Integer> kinds = new HashMap<>();
    private static int parts;
    private static void look(Minecraft mc, int chunks, int high) {
        todo = new ArrayDeque<>(); kinds.clear(); parts = 0;
        int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
        for (int x = cx - chunks; x <= cx + chunks; x++) for (int z = cz - chunks; z <= cz + chunks; z++) {
            LevelChunk c = mc.level.getChunkSource().getChunk(x, z, false);
            if (c == null) continue;
            LevelChunkSection[] all = c.getSections();
            for (int i = 0; i < all.length; i++) if (!all[i].hasOnlyAir() && Math.abs((c.getSectionYFromSectionIndex(i) << 4) + 8 - mc.player.getY()) < high) todo.add(all[i]);
        }
        say(DragonLog.look(mc) + ", biome " + mc.level.getBiome(mc.player.blockPosition()).getRegisteredName() + ", " + String.join(" | ", sidebar(mc).stream().filter(s -> s.contains("\\u23e3") || s.contains("Cold")).toList()));
    }
    private static void count() {
        if (todo == null) return;
        for (int i = 0; i < 12 && !todo.isEmpty(); i++, parts++) todo.poll().getStates().count((state, n) -> { if (!state.isAir()) kinds.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), n, Integer::sum); });
        if (!todo.isEmpty()) return;
        todo = null;
        StringBuilder b = new StringBuilder("BLOCKS in " + parts + " parts of the " + place.name().toLowerCase(Locale.ROOT) + ":");
        kinds.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(200).forEach(e -> b.append(' ').append(e.getKey()).append(' ').append(e.getValue()));
        say(b.toString());
    }

    // ---- the file

    /** The end of the game. */
    static void stop() { try { leave(); flush(true); } catch (Throwable t) { problem("closing", t); } }

    private static void head(String what) { lines.add("=== " + what + " " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")) + ", mod " + FabricLoader.getInstance().getModContainer("sadecebar_drills").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?")); }
    private static void say(String s) { lines.add(opened == 0 ? "        " + s : String.format(Locale.ROOT, "%+7.2f %s", (System.currentTimeMillis() - opened) / 1000.0, s)); }

    private static void flush(boolean now) {
        long t = System.currentTimeMillis();
        if (lines.isEmpty() || !now && t - sent < 3000) return;
        sent = t;
        String all = String.join("\n", lines) + "\n";
        lines.clear();
        DragonLog.WRITER.execute(() -> {
            try {
                if (Files.exists(FILE) && Files.size(FILE) > FULL) { full = true; return; }
                Files.createDirectories(FILE.getParent());
                Files.writeString(FILE, all, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable e) { broken = true; problem("writing", e); }
        });
    }
    private static void problem(String where, Throwable t) { if (problems++ < 5) System.err.println("[sadecebar_drills] corpse log problem while " + where + ": " + t); }
}
