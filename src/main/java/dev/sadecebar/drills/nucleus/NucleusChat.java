package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.popup.InSkyblock;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;

/**
 * Sees the loot of a Crystal Nucleus run in the chat, and keeps those lines back until the animation is over.
 * Other mods still get every line at once, only the drawing in the chat waits. Every line that was kept comes back once, in the old order.
 */
public final class NucleusChat {
    private record Kept(Component text, boolean server) {}

    private static final long LONGEST = 82_000; // whatever happens, after this time the chat is complete again
    private static final LootReader READER = new LootReader();
    private static final Deque<Kept> KEPT = new ArrayDeque<>();
    private static boolean keepNext, bypass, showing;
    private static long since;
    private static final EnumSet<Special> proof = EnumSet.noneOf(Special.class); // "ALLOY! you found ..." came before the loot
    private static long proofAt, blockAt;
    private static Loot lastBlock;
    private static int jade = -1; // how many Jade Dyes were in the inventory when the block ended
    private static int quiet;     // ticks since a menu was closed
    private static Object level;
    /** Only for tests. */
    public static Boolean testHollows;

    private NucleusChat() {}

    public static void init() {
        Identifier first = Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first");
        ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(first, Event.DEFAULT_PHASE); // before other mods change the text
        ClientReceiveMessageEvents.ALLOW_GAME.register(first, (message, overlay) -> {
            if (byMod(message)) return true;
            keepNext = false; line = message.getString();
            if (!overlay) try { read(message.getString()); if (NucleusConfig.I.surprise && DragonDrops.secret() && DragonDrops.tells(message.getString())) { keepNext = true; if (KEPT.isEmpty()) since = System.currentTimeMillis(); } } catch (Throwable t) { problem("reading", t); }
            return true; // never stops a message
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> { NucleusShow.stop(); reset(); }));
    }

    private static Component mod; // what another mod writes into the chat right now
    private static String line;   // the last line of the server
    /** From the mixin: another mod starts to write a line, null = it is done. */
    public static void modLine(Component text) { mod = text; }
    /** Is this a line of another mod? It never tells about new loot, but it can tell too early about loot that has to stay a surprise. */
    static boolean byMod(Component message) { if (message != mod) mod = null; return mod != null; }

    private static void read(String text) {
        NucleusConfig c = NucleusConfig.I;
        if (!c.enabled || !READER.busy() && !worthALook(text) || !hollows()) { if (READER.busy()) { READER.reset(); free(); } return; }
        long now = System.currentTimeMillis();
        String found = LootReader.foundBy(text, Minecraft.getInstance().getUser().getName());
        Special s = found == null ? null : Special.of(found);
        if (s != null) {
            if (c.surprise) keepNext = true;
            if (Already.has(s.id)) { } // the server's own line can come long after the loot, it is not a second drop
            else if (lastBlock != null && now - blockAt < 30_000 && !READER.items()) foundLater(s);
            else { proof.add(s); proofAt = now; }
        }
        LootReader.Answer a = READER.line(text, now);
        if (a.giveBack()) free();
        if (a.hold() && c.surprise) keepNext = true;
        if (a.done() != null) block(a.done(), now);
        if (keepNext && KEPT.isEmpty()) since = now;
    }

    /** The chat is complete again, but only when nothing has to stay a surprise. */
    private static void free() { if (!showing && proof.isEmpty() && !DragonDrops.secret()) giveBack(); }

    /** A special drop of the last run that was not in its loot lines, or not under this name. */
    private static void foundLater(Special s) {
        if (Already.has(s.id)) return;
        Already.add(s.id);
        if (lastBlock.specials.contains(s) || NucleusShow.add(lastBlock, s)) return;
        lastBlock = lastBlock.with(s);
        start(lastBlock);
    }

    private static boolean worthALook(String t) { return t.indexOf('\u25ac') >= 0 || t.contains("CRYSTAL NUCLEUS") || t.indexOf('!') > 0 && special(t); }
    private static boolean special(String t) { for (Special s : Special.NUCLEUS) if (t.contains(s.title)) return true; return false; }

    private static void block(List<LootReader.Item> items, long now) {
        Loot l = Loot.of(items);
        if (now - proofAt < 10_000) for (Special s : proof) if (!l.specials.contains(s)) l.add(s.title, 1);
        l.sort();
        for (Special s : l.specials) { if (Already.shownAlone(s.id)) l.play.remove(s); Already.add(s.id); }
        proof.clear();
        lastBlock = l;
        blockAt = now;
        jade = l.specials.contains(Special.JADE_DYE) ? -1 : countJade();
        if (NucleusConfig.I.debug) System.out.println("[sadecebar_drills] nucleus loot " + LootReader.names(items) + " " + l.specials);
        start(l);
    }

    private static void start(Loot l) {
        showing = NucleusShow.start(l);
        if (!showing) release = true;
    }
    private static boolean release; // after the line that is being handled now was kept

    /** Called by the show when it goes on with something that had to wait. */
    static void showing() { showing = true; since = System.currentTimeMillis(); }
    /** Called by the show, also when it was skipped, stopped or broken. */
    static void showOver() { showing = false; giveBack(); }

    /** Something about the last run is not told yet. */
    static boolean secret() { return READER.busy() || !proof.isEmpty() || lastBlock != null && NucleusShow.secret(lastBlock); }

    private static int ticks;
    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (++ticks % 20 == 0 && mc.player != null && NucleusConfig.I.nucleusProfit && NucleusConfig.I.popup && NucleusConfig.I.enabled && hollows()) dev.sadecebar.drills.track.TrackFeature.I.ready(mc); // the prices, before a run ends
        if (READER.busy()) { LootReader.Answer a = READER.tick(now); if (a.giveBack()) free(); if (a.done() != null) block(a.done(), now); }
        if (release) { release = false; free(); }
        if (!EARLY.isEmpty() && !between()) { List<Object[]> l = new ArrayList<>(EARLY); EARLY.clear(); for (Object[] o : l) put((Component) o[0], (boolean) o[1]); }
        if (!proof.isEmpty() && now - proofAt > 5000 && !READER.busy()) { Loot l = new Loot(); for (Special s : proof) { l.add(s.title, 1); Already.alone(s.id); } proof.clear(); start(l); } // the drop is sure, but the loot lines never came
        if (level != mc.level) { level = mc.level; jade = -1; if (!NucleusShow.lives(l -> true)) { NucleusShow.stop(); giveBack(); } } // a cutscene goes on in the next world, and the chat waits for its end
        else if (mc.level == null && NucleusShow.lives(l -> true) && NucleusGuard.left(mc)) { NucleusShow.stop(); giveBack(); } // thrown out on the way to another server
        if (!KEPT.isEmpty() && (now - since > LONGEST || !showing && !READER.busy() && proof.isEmpty() && !DragonDrops.secret())) giveBack();
        // the dye may have another name in the chat than expected: then the item itself, when it is picked up, starts its scene
        if (mc.gui.screen() != null) quiet = 10; else if (quiet > 0) quiet--;
        if (jade >= 0 && quiet > 0) jade = Math.max(0, countJade()); // moving things around in a menu is not a drop
        else if (jade >= 0 && mc.player != null) {
            if (now - blockAt > 300_000 || mc.player.tickCount % 20 == 0 && !hollows()) { jade = -1; return; }
            int n = countJade();
            if (n > jade) { jade = -1; foundLater(Special.JADE_DYE); }
            else jade = n;
        }
    }

    private static int countJade() {
        var p = Minecraft.getInstance().player;
        if (p == null) return -1;
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (Special.JADE_DYE.id.equals(dev.sadecebar.drills.forge.SkyblockItems.idOf(p.getInventory().getItem(i)))) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    /** From the mixin, right before a line gets into the chat. true = not now. */
    public static boolean keep(Component text, boolean server) {
        if (bypass) return false;
        if (server && mod != null && !text.getString().equals(line)) server = false; // not when it only repeats the line of the server
        boolean asServer = server || mod != null; // so it comes back the way it came
        if (CorpseDrops.keep(text, server, asServer) | ScathaDrops.keep(text, server, asServer)) { if (server) keepNext = false; return true; }
        boolean k;
        if (server) { k = keepNext; keepNext = false; }
        else if (NucleusConfig.I.surprise && DragonDrops.secret() && DragonDrops.tells(text.getString())) { k = true; if (KEPT.isEmpty()) since = System.currentTimeMillis(); }
        else k = (keepNext || !KEPT.isEmpty()) && NucleusConfig.I.surprise && tells(text.getString()); // a line of another mod about this loot, it can even come before the line it is about
        if (!k) return false;
        KEPT.add(new Kept(text, asServer));
        return true;
    }

    private static boolean tells(String s) { return s.contains("Crystal Nucleus") || s.contains("Tracker Drop") || s.contains("Divan's Alloy") || s.contains("Jade Dye") || s.contains("Quick Claw"); }

    /** On the way from one server to the next the game puts its old chat back, and a line that came in that moment would be gone. So it waits. */
    private static final List<Object[]> EARLY = new ArrayList<>();
    private static boolean between() { Minecraft mc = Minecraft.getInstance(); return mc.level == null && !NucleusGuard.left(mc); }
    /** Puts a line into the chat that was kept before. */
    static void put(Component text, boolean server) {
        if (between()) { EARLY.add(new Object[]{text, server}); return; }
        ChatComponent chat = Minecraft.getInstance().gui.hud.getChat();
        bypass = true;
        try { if (server) chat.addServerSystemMessage(text); else chat.addClientSystemMessage(text); } catch (Throwable t) { problem("giving a line back", t); } finally { bypass = false; }
    }

    static void giveBack() {
        if (KEPT.isEmpty() || between()) return;
        List<Kept> all = new ArrayList<>(KEPT);
        KEPT.clear();
        ChatComponent chat = Minecraft.getInstance().gui.hud.getChat();
        bypass = true;
        try {
            for (Kept k : all) try { if (k.server()) chat.addServerSystemMessage(k.text()); else chat.addClientSystemMessage(k.text()); } catch (Throwable t) { problem("giving a line back", t); }
        } finally { bypass = false; }
    }

    static void reset() { READER.reset(); proof.clear(); lastBlock = null; jade = -1; showing = release = keepNext = false; giveBack(); KEPT.clear(); EARLY.clear(); }
    public static int kept() { return KEPT.size(); }

    // ---- the drop pop-up

    /**
     * May the big pop-up of the mod show this item, which came at this time? null = not yet, it could be from a run whose cutscene has not shown it.
     * false = never, the cutscene has shown it.
     */
    public static Boolean popup(String id, long came) {
        Special s = null;
        for (Special x : Special.NUCLEUS) if (x.id.equals(id)) s = x;
        NucleusConfig c = NucleusConfig.I;
        if (s == null) { Boolean b = CorpseDrops.popup(id, came); return b == null || !b ? b : DragonDrops.popup(id, came); }
        if (!c.enabled || !c.wants(s) || NucleusShow.cutscene == null) return true;
        if (NucleusShow.played(s, came - 90_000)) return false;
        return showing || READER.busy() || !proof.isEmpty() || hollows() && System.currentTimeMillis() - came < 5000 ? null : true;
    }

    // ---- where am I

    private static long lookedAt;
    private static String area = "";
    public static String testArea;
    /** The tab list says "Area: Crystal Hollows" or "Area: The End". */
    static String area() {
        if (testArea != null) return testArea;
        long now = System.currentTimeMillis();
        if (now - lookedAt < 1000) return area;
        lookedAt = now;
        area = "";
        var c = Minecraft.getInstance().getConnection();
        if (c == null || !InSkyblock.now()) return area;
        for (PlayerInfo i : c.getListedOnlinePlayers()) {
            Component n = i.getTabListDisplayName();
            String s = n == null ? "" : ForgeData.strip(n.getString()).trim();
            if (s.startsWith("Area: ")) return area = s.substring(6).trim();
        }
        return area;
    }
    static boolean hollows() { return testHollows != null ? testHollows : area().equals("Crystal Hollows"); }
    static boolean theEnd() { return area().equals("The End"); }

    private static int problems;
    static void problem(String where, Throwable t) { if (problems++ < 5) { System.err.println("[sadecebar_drills] nucleus problem while " + where + ": " + t); if (NucleusConfig.I.debug) t.printStackTrace(); } }
}
