package dev.sadecebar.drills.track;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.ForgeState;
import dev.sadecebar.drills.forge.SkyblockProfile;
import dev.sadecebar.drills.nucleus.LootReader;
import dev.sadecebar.drills.nucleus.NucleusFeature;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Glacite Tunnels Tracker: what mining, mobs and corpses gave in the Glacite Tunnels and the mineshafts, and what it is worth.
 * It only reads what the game shows anyway: the inventory, the messages about the sacks and the loot lines. Nothing is sent and nothing is clicked.
 */
public final class TrackFeature {
    public static final TrackFeature I = new TrackFeature();
    enum Place { NOWHERE, TUNNELS, SHAFT }

    private static final Path LOG = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("sadecebar-tracker-debug.log");
    private static final long LOG_FULL = 3_000_000, NO_NAME = 30_000;
    private static final Pattern ZONE = Pattern.compile("(?:^|[^A-Za-z])(Glacite Tunnels|Great Glacite Lake)$"), LAST = Pattern.compile("Last (\\d+)s"), CHANGE = Pattern.compile("^\\s*([+-][\\d,]+) (.+?) \\([^()]*\\)\\s*$"),
            MOVED = Pattern.compile("^Moved ([\\d,]+) (.+) from your Sacks to your inventory"), BOUGHT = Pattern.compile("^\\[Bazaar\\] (?:Claimed|Bought) ([\\d,]+)x (.+?) (?:worth .* bought for|for) "),
            CRAFTED = Pattern.compile("^You Supercrafted (.+?)(?: x([\\d,]+))?!"), CHARM = Pattern.compile("^CHARM! You charmed .+ and received ([\\d,]+) (.+? Shard)s?!"), POWDER = Pattern.compile("^Glacite: ([\\d,]+)$"), PROFILE = Pattern.compile("^Profile: ([A-Za-z]+)(.*)$");

    /** Files and the internet, never on the game thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "sadecebar-tracker"); t.setDaemon(true); return t; });
    private final TrackCount count = new TrackCount(TrackItems::made, TrackItems::gem);
    private final TrackClock clock = new TrackClock();
    private final LootReader reader = new LootReader(true);
    final TrackView view = new TrackView(this);

    private boolean started;
    private Place place = Place.NOWHERE;
    private int ticks, missing, quiet, saveIn = -1, problems;
    private Object level, shaftLevel;
    /** The last one that was known. */
    private String lastArea = "";
    /** Since when the player is on another island whose tab list may still say where the player was before, or 0. */
    private long moved;
    private static final long OLD_LIST = 8000;
    private long entered, waitMs, waitPowder;
    private int waitShafts;
    private final Deque<long[]> visits = new ArrayDeque<>(); // from, to; the last one is still open when to = 0
    private Map<String, Long> bag = new HashMap<>();
    private long settling, same; // since when the inventory is loading, and since when it did not change any more
    private long stashAt, powderAt, powder = -1;
    private float yaw, pitch;
    private double mouseX, mouseY;
    /** Goes up with every change of the numbers. */
    int version;
    /** Only for tests. */
    public static String testArea, testZone;
    public static Long testNow;

    private TrackFeature() {}
    static long now() { return testNow != null ? testNow : System.currentTimeMillis(); }

    public void init() {
        TrackData.load();
        TrackItems.data();
        TrackPrices.load(worker);
        ClientReceiveMessageEvents.ALLOW_GAME.register(Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first"), (message, overlay) -> { // before other mods change the text
            if (!overlay && TrackData.I.enabled) try { read(message); } catch (Throwable t) { problem("reading the chat", t); }
            return true; // never stops a message
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("sadecebar_drills", "tracker"), (g, delta) -> {
            Screen s = Minecraft.getInstance().gui.screen();
            if (visible() && !(s instanceof InventoryScreen) && !(s instanceof TrackPlace)) try { view.draw(g, -1, -1, false); } catch (Throwable t) { problem("drawing", t); }
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> { // with the inventory open the words can be clicked
            if (!(screen instanceof InventoryScreen)) return;
            view.closed();
            ScreenEvents.afterForeground(screen).register((s, g, mx, my, d) -> { if (visible()) try { view.draw(g, mx, my, true); } catch (Throwable t) { problem("drawing", t); } });
            ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> { try { return !visible() || e.button() != 0 || !view.click(e.x(), e.y()); } catch (Throwable t) { problem("a click", t); return true; } });
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> stop());
        started = true;
    }

    /** Only in the Glacite Tunnels and in a mineshaft. */
    boolean visible() { return started && TrackData.I.enabled && place != Place.NOWHERE && problems < 5; }
    private void problem(String where, Throwable t) { if (problems++ < 5) { System.err.println("[sadecebar_drills] tracker problem while " + where + ": " + t); t.printStackTrace(); } }

    // ---------------------------------------------------------------- every tick

    public void tick(Minecraft mc) {
        if (!started) return;
        try {
            long now = now();
            ticks++;
            if (saveIn > 0 && --saveIn == 0) save();
            if (reader.busy()) loot(reader.tick(now), now);
            if (!TrackData.I.enabled || mc.player == null || mc.level == null) { leave(now); return; }
            if (level != mc.level) { level = mc.level; leave(now); settling = same = moved = now; reader.reset(); powder = -1; }
            if (ticks % 10 == 0) where(mc, now);
            if (place != Place.NOWHERE) {
                busy(mc, now);
                if (ticks % 20 == 0) { tabList(mc, now); TrackPrices.check(worker); }
            }
            if (ticks % 5 == 0) inventory(mc, now);
            book(mc, now);
            if (ticks % 60 == 0) flush();
        } catch (Throwable t) { problem("ticking", t); }
    }

    private void where(Minecraft mc, long now) {
        String area = testArea != null ? testArea : NucleusFeature.area(), zone = "";
        // out of a mineshaft: for a moment the tab list still says "Mineshaft", that is no new one
        if (!area.isEmpty() && !area.equals(lastArea) || now < moved || now - moved > OLD_LIST) moved = 0;
        if (!area.isEmpty()) lastArea = area;
        if (moved != 0 && area.contains("Mineshaft")) return;
        Place p = area.contains("Mineshaft") ? Place.SHAFT : Place.NOWHERE;
        if (area.equals("Dwarven Mines") && !(zone = zone(mc)).isEmpty()) p = Place.TUNNELS;
        if (p == Place.NOWHERE && place != Place.NOWHERE && ++missing < 4) return; // the lines beside the screen are sometimes gone for a moment
        missing = 0;
        if (p == place) return;
        if (p == Place.NOWHERE) { leave(now); return; }
        boolean arrived = place == Place.NOWHERE;
        place = p;
        if (arrived) { entered = now; visits.add(new long[]{now, 0}); while (visits.size() > 20) visits.poll(); waitMs += clock.active(now, limit()); }
        if (p == Place.SHAFT && shaftLevel != mc.level) { shaftLevel = mc.level; waitShafts++; }
        log("PLACE " + p + (zone.isEmpty() ? "" : " " + zone));
    }

    /** The line beside the screen that says where the player is, or "" when that is not in the Glacite Tunnels. */
    private static String zone(Minecraft mc) {
        if (testZone != null) return ZONE.matcher(testZone).find() ? testZone : "";
        var b = mc.level.getScoreboard();
        var o = b.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (o == null) return "";
        for (PlayerScoreEntry e : b.listPlayerScores(o)) {
            if (e.isHidden()) continue;
            Matcher m = ZONE.matcher(PlayerTeam.formatNameForTeam(b.getPlayersTeam(e.owner()), e.ownerName()).getString().replaceAll("\u00a7+.", "").replaceAll("[^\\x20-\\x7e]", " ").trim()); // the server puts codes like "\u00a7p" into the middle of the words
            if (m.find()) return m.group(1);
        }
        return "";
    }

    private void leave(long now) {
        if (place == Place.NOWHERE) return;
        place = Place.NOWHERE;
        waitMs += clock.stop(now, limit());
        if (!visits.isEmpty()) visits.peekLast()[1] = now;
        view.closed();
        log("PLACE left");
    }
    /** How long the player was there between these times. */
    private long here(long from, long to) {
        long ms = 0;
        for (long[] v : visits) ms += Math.max(0, Math.min(to, v[1] == 0 ? to : v[1]) - Math.max(from, v[0]));
        return ms;
    }

    // ---------------------------------------------------------------- is the player doing something

    private static long limit() { return TrackData.I.afk * 1000L; }

    private void busy(Minecraft mc, long now) {
        var p = mc.player; var o = mc.options; var m = mc.mouseHandler;
        boolean any = p.getYRot() != yaw || p.getXRot() != pitch || o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown() || o.keyJump.isDown()
                || o.keyAttack.isDown() && !o.toggleAttack().get() || o.keyUse.isDown() && !o.toggleUse().get() || mc.gui.screen() != null && (m.xpos() != mouseX || m.ypos() != mouseY);
        yaw = p.getYRot(); pitch = p.getXRot(); mouseX = m.xpos(); mouseY = m.ypos();
        if (any) waitMs += clock.active(now, limit());
    }
    boolean afk() { return clock.afk(now(), limit()); }

    // ---------------------------------------------------------------- the inventory

    private static Map<String, Long> look(Minecraft mc) {
        Map<String, Long> m = new HashMap<>();
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (i != 8) put(m, inv.getItem(i)); // in the last slot of the hotbar is the menu, or the arrows
        put(m, mc.player.containerMenu.getCarried());
        for (int i = 1; i <= 4; i++) put(m, mc.player.inventoryMenu.getSlot(i).getItem()); // where things are crafted
        return m;
    }
    private static void put(Map<String, Long> m, ItemStack s) { String id = s.isEmpty() ? null : TrackItems.of(s); if (id != null) m.merge(id, (long) s.getCount(), Long::sum); }

    private void inventory(Minecraft mc, long now) {
        Map<String, Long> cur = look(mc), old = bag;
        bag = cur;
        if (settling != 0) { // another island: the server sends the inventory again
            if (settling > now) settling = same = now; // the clock of the computer was set back
            if (!cur.equals(old) || mc.player.getInventory().isEmpty()) same = now;
            if (now - same > 1500 || now - settling > 10_000) settling = 0;
            return;
        }
        boolean menu = mc.player.containerMenu != mc.player.inventoryMenu;
        if (menu || quiet > 0) { // buying, storing and crafting in a menu is no loot
            quiet = menu ? 3 : quiet - 1;
            if (menu && mc.gui.screen() != null && mc.gui.screen().getTitle().getString().contains("Sack")) old.forEach((id, n) -> { long less = n - cur.getOrDefault(id, 0L); if (less > 0) count.gone(id, less, now); });
            return;
        }
        if (cur.equals(old)) return;
        Map<String, Long> more = new HashMap<>();
        old.forEach((id, n) -> { long less = n - cur.getOrDefault(id, 0L); if (less > 0) { count.gone(id, less, now); log("BAG -" + less + " " + id); } });
        cur.forEach((id, n) -> { long d = n - old.getOrDefault(id, 0L); if (d > 0) more.put(id, d); });
        if (more.isEmpty() || place == Place.NOWHERE) return;
        log("BAG " + more + " new " + count.came(more, now));
    }

    /** "Profile: Strawberry \u2672" is an ironman. The part "Powders" is not there for everyone. */
    private void tabList(Minecraft mc, long now) {
        if (mc.getConnection() == null) return;
        for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) {
            Component c = i.getTabListDisplayName();
            if (c == null) continue;
            String line = ForgeData.strip(c.getString()).trim();
            if (profile(mc, line)) continue;
            Matcher m = POWDER.matcher(line);
            if (!m.find()) continue;
            long n = number(m.group(1));
            if (powder >= 0 && now - powderAt < 5000 && n > powder) waitPowder += n - powder;
            powder = n; powderAt = now;
        }
    }

    private boolean profile(Minecraft mc, String line) {
        Matcher m = PROFILE.matcher(line);
        if (!m.find() || !m.group(1).equals(SkyblockProfile.name())) return false; // right after a switch the tab list still has the old one
        TrackData.Profile p = TrackData.I.profile(key(mc));
        boolean iron = m.group(2).contains("\u2672") || m.group(2).contains("Ironman");
        if (iron != p.ironman) { p.ironman = iron; version++; changed(100); log("PROFILE ironman " + iron); }
        return true;
    }

    // ---------------------------------------------------------------- for the loot of a corpse on the screen

    /** Once a second in a mineshaft: the prices and the kind of profile have to be known before there is loot, also when the tracker is switched off. */
    public void ready(Minecraft mc) {
        if (!started) return;
        try {
            if (!TrackData.I.enabled && mc.player != null && mc.getConnection() != null) for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) if (i.getTabListDisplayName() != null) profile(mc, ForgeData.strip(i.getTabListDisplayName().getString()).trim());
            TrackPrices.check(worker);
        } catch (Throwable t) { problem("getting ready", t); }
    }
    /** The item of an id, for example FLAWED_JADE_GEM. All gemstones are in it. */
    public static net.minecraft.world.item.ItemStack icon(String id) { return TrackItems.icon(id); }
    /** What this is worth with the prices of the tracker, 0 = no price. */
    public static double worth(String id, long n) { return id == null ? 0 : n * TrackPrices.worth(id); }
    /** What the key for this corpse costs. An ironman finds it and pays nothing. */
    public double key(String corpse) { String k = TrackData.key(corpse); return k == null || ironman() ? 0 : TrackPrices.of(k, true); }
    /** false = the prices are still on their way */
    public boolean priced() { return started && (TrackPrices.any() || TrackData.I.prices == 2); }
    public static String coins(double c) { return TrackView.shortly(c); }

    // ---------------------------------------------------------------- the chat

    private static long number(String s) { try { return Long.parseLong(s.replace(",", "").replace("+", "")); } catch (NumberFormatException e) { return 0; } }

    void read(Component message) {
        long now = now();
        String raw = message.getString(), text = ForgeData.strip(raw).trim();
        if (text.startsWith("[Sacks]")) { sacks(message, text, now); return; }
        if (place == Place.SHAFT || reader.busy()) loot(reader.line(raw, now), now);
        if (text.contains("stash") && (text.startsWith("You have successfully transferred") || text.startsWith("From stash") || text.startsWith("You picked up"))) { stashAt = now; quiet = Math.max(quiet, 8); return; }
        Matcher m = MOVED.matcher(text);
        if (m.find()) { bought(m.group(2), number(m.group(1)), now, 15_000); return; }
        m = BOUGHT.matcher(text);
        if (m.find()) { bought(m.group(2), number(m.group(1)), now, TrackCount.SACKS); return; }
        m = CRAFTED.matcher(text);
        if (m.find()) { bought(m.group(1), m.group(2) == null ? 1 : number(m.group(2)), now, TrackCount.SACKS); return; }
        m = CHARM.matcher(text);
        if (place != Place.NOWHERE && m.find()) {
            String id = TrackItems.byName(m.group(2));
            if (id == null) log("UNKNOWN shard " + m.group(2)); else { Map<String, Long> one = new HashMap<>(Map.of(id, number(m.group(1)))); log("SHARD " + count.came(one, now)); }
        }
    }
    private void bought(String name, long n, long now, long ms) {
        String id = TrackItems.byName(name);
        if (id == null) return;
        count.known(id, n, now, ms);
        log("NOT LOOT " + n + " " + id);
    }

    /** "[Sacks] +241 items, -576 items. (Last 8s.)": what exactly stands in the text that comes up under the mouse. */
    private void sacks(Component message, String text, long now) {
        Matcher m = LAST.matcher(text);
        long time = (m.find() ? Long.parseLong(m.group(1)) : 30) * 1000 + 500, there = here(now - time, now);
        if (there <= 0) return;
        Set<String> hovers = new HashSet<>();
        for (Component c : message.toFlatList()) if (c.getStyle().getHoverEvent() instanceof HoverEvent.ShowText t) hovers.add(ForgeData.strip(t.value().getString()));
        Map<String, Long> more = new HashMap<>(), less = new HashMap<>();
        for (String h : hovers) for (String line : h.split("\n")) {
            m = CHANGE.matcher(line);
            if (!m.find()) continue;
            String id = TrackItems.byName(m.group(2));
            long n = number(m.group(1).substring(1));
            if (id == null) { log("UNKNOWN in the sacks: " + line.trim()); continue; }
            if (m.group(1).startsWith("-")) less.merge(id, n, Long::sum);
            else if (TrackItems.onlyHere(id) || there * 2 >= time) more.merge(id, n, Long::sum);
            else log("FROM BEFORE " + n + " " + id);
        }
        if (stashAt != 0 && now - stashAt < time) { stashAt = 0; log("SACKS from the stash " + more); return; }
        if (hovers.isEmpty()) log("SACKS without a list");
        log("SACKS +" + more + " -" + less + " new " + count.sacks(more, less, now));
    }

    private void loot(LootReader.Answer a, long now) {
        if (a.done() == null) return;
        Map<String, Long> items = new HashMap<>();
        long p = 0;
        for (LootReader.Item i : a.done()) {
            if (i.name().equals("Glacite Powder")) { p += i.count(); continue; }
            String id = TrackItems.byName(i.name());
            if (id == null) log("UNKNOWN in a corpse: " + i.name()); else items.merge(id, (long) i.count(), Long::sum);
        }
        if (now - powderAt < 5000 && powder >= 0) p = 0; // the tab list has it too
        log("CORPSE " + reader.kind() + " " + items + " powder " + p);
        count.corpse(reader.kind(), items, p, now);
    }

    // ---------------------------------------------------------------- writing down

    private String key(Minecraft mc) { return SkyblockProfile.key(mc); }
    /** The profile is known a moment after joining. What was found until then waits. */
    private boolean named(long now) { return !SkyblockProfile.name().equals(SkyblockProfile.UNKNOWN) || place != Place.NOWHERE && now - entered > NO_NAME; }

    private void book(Minecraft mc, long now) {
        if (!count.waits() && waitMs < 1000 && waitPowder == 0 && waitShafts == 0 || !named(now)) return;
        List<TrackCount.Entry> l = count.ready(now, NucleusFeature.corpseSecret()); // nothing is told before the "???" and the cutscene
        if (l.isEmpty() && waitMs < 1000 && waitPowder == 0 && waitShafts == 0) return;
        TrackData.Profile p = TrackData.I.profile(key(mc));
        for (TrackData.Sum s : List.of(p.session, p.total)) { for (TrackCount.Entry e : l) s.add(e); s.ms += waitMs; s.powder += waitPowder; s.shafts += waitShafts; }
        boolean more = !l.isEmpty() || waitShafts > 0;
        waitMs = waitPowder = waitShafts = 0;
        version++;
        if (more || saveIn < 0) changed(more ? 100 : 600);
    }
    /** What stands on the screen now. */
    TrackData.Sum sum() { TrackData.Profile p = TrackData.I.profile(key(Minecraft.getInstance())); return TrackData.I.showTotal ? p.total : p.session; }
    boolean ironman() { return TrackData.I.profile(key(Minecraft.getInstance())).ironman; }
    long time(TrackData.Sum s) { return s.ms + waitMs + (place == Place.NOWHERE ? 0 : clock.open(now(), limit())); }

    public void show(boolean total) { TrackData.I.showTotal = total; version++; changed(20); }
    public void resetSession() { TrackData.I.profile(key(Minecraft.getInstance())).session = new TrackData.Sum(); waitMs = 0; if (place != Place.NOWHERE) { clock.stop(now(), limit()); clock.active(now(), limit()); } version++; changed(20); log("RESET session"); }
    public void resetTotal() { TrackData.I.profile(key(Minecraft.getInstance())).total = new TrackData.Sum(); resetSession(); }

    // ---------------------------------------------------------------- files

    public void changed(int in) { if (saveIn < 0 || saveIn > in) saveIn = in; }
    private void save() { saveIn = -1; String json = TrackData.I.json(); worker.execute(() -> ForgeState.write(TrackData.FILE, json)); }

    private final List<String> lines = new ArrayList<>();
    private boolean full;
    private void log(String s) { if (TrackData.I.log && !full && lines.size() < 2000) lines.add(LocalDateTime.now().withNano(0) + " " + s); }
    private void flush() {
        if (lines.isEmpty()) return;
        String all = String.join("\n", lines) + "\n";
        lines.clear();
        worker.execute(() -> {
            try {
                if (Files.exists(LOG) && Files.size(LOG) > LOG_FULL) { full = true; return; }
                Files.createDirectories(LOG.getParent());
                Files.writeString(LOG, all, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable t) { full = true; System.err.println("[sadecebar_drills] tracker log could not be written: " + t); }
        });
    }

    private void stop() {
        try {
            leave(now());
            Minecraft mc = Minecraft.getInstance();
            List<TrackCount.Entry> l = count.ready(now() + 10_000, false);
            if (named(now()) && (!l.isEmpty() || waitMs > 0)) { TrackData.Profile p = TrackData.I.profile(key(mc)); for (TrackData.Sum s : List.of(p.session, p.total)) { for (TrackCount.Entry e : l) s.add(e); s.ms += waitMs; s.powder += waitPowder; s.shafts += waitShafts; } }
            save(); flush();
            worker.shutdown();
            worker.awaitTermination(3, TimeUnit.SECONDS);
        } catch (Throwable t) { problem("stopping", t); }
    }
}
