package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.track.TrackFeature;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * The loot of a Frozen Corpse in a Glacite Mineshaft: reads its lines from the chat, shows it on the screen, and gives the chat its lines when it has been shown.
 * Every corpse has a number, and so has every line that waits. Two corpses quickly after each other are shown one after the other, each with its own lines.
 * It only reads and draws: nothing is sent and nothing is clicked. Other mods get every line at once, only the drawing in the chat waits.
 */
public final class CorpseDrops {
    private CorpseDrops() {}

    static final String DYE = "DYE_FROSTBITTEN";
    /** The drops that get a cutscene or stand above everything else, the best one first. */
    static final List<String> RARE = List.of(DYE, "SHATTERED_PENDANT", "CAGED_WISP");
    /** Milliseconds: so long after a corpse the dye may turn up in the inventory; so long the lines wait at most after their loot should have been shown. */
    private static final long LATE = 5000, SPARE = 5000;
    private static final Pattern PROFIT = Pattern.compile("(?i)profit for .{0,20}corpse|corpse profit");

    private static final long LONGEST = 100_000; // whatever happens, after this time the chat is complete again
    private record Kept(Component text, boolean server, int corpse, long since) {}
    private static final Deque<Kept> KEPT = new ArrayDeque<>();
    private static final LootReader READER = new LootReader(true);
    private static final Map<String, Long> proof = new LinkedHashMap<>(); // "WOW! you found ..." came before the loot
    private static final TreeMap<Integer, Long> due = new TreeMap<>();    // corpse -> when its lines come back whatever happens
    private static boolean keepNext;
    private static int lastNo; // the number of last
    private static final long SCENE = 45_000; // so long a cutscene and the list after it take at most
    private static int corpse, shown, no; // the last complete one, the last one whose lines may be seen, the number for the line that comes now
    private static long shownUntil, lastAt;
    private static Loot last;
    private static Object level;
    private static int dye = -1, quiet; // how many are in the inventory, ticks since a chest or something like it was closed
    private static long dyeCame;
    private static int ticks;
    private static Set<String> words;
    /** Only for tests. */
    static int seen, strange;

    static void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register(Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first"), (message, overlay) -> { // before other mods change the text
            if (NucleusChat.byMod(message)) return true;
            keepNext = false;
            if (!overlay) try { read(message.getString(), System.currentTimeMillis(), false); } catch (Throwable t) { NucleusChat.problem("reading a corpse", t); keepNext = false; }
            return true; // never stops a message
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(CorpseDrops::reset));
    }

    static boolean on() { return NucleusConfig.I.corpse; }
    /** The tab list says "Area: Mineshaft". Right after a teleport it says nothing yet. */
    static boolean here() { String a = NucleusChat.area(); return a.contains("Mineshaft") || a.isEmpty() && !NucleusChat.hollows() && dev.sadecebar.drills.popup.InSkyblock.now(); }
    /** Something about a corpse is not told yet. */
    static boolean secret() { return READER.busy() || corpse > shown || !proof.isEmpty(); }

    // ---- reading

    private static boolean worthALook(String t) { return t.indexOf('\u25ac') >= 0 || t.contains("CORPSE LOOT!") || t.indexOf('!') > 0 && (t.contains("Frostbitten") || t.contains("Locket") || t.contains("Wisp")); }

    private static void read(String text, long now, boolean example) {
        if (!example && !READER.busy() && !worthALook(text)) return;
        if (!on() && !example || !example && !here()) { if (READER.busy()) { READER.reset(); free(corpse + 1); } return; }
        String id = example ? null : rare(LootReader.foundBy(text, Minecraft.getInstance().getUser().getName()));
        no = corpse + 1;
        if (id != null) {
            if (Already.has(id)) no = corpse; // the server's own line can come long after the loot, it is not a second drop
            else if (last != null && !last.test && now - lastAt < LATE && !READER.items()) { late(id); no = corpse; }
            else proof.put(id, now);
        }
        LootReader.Answer a = READER.line(text, now);
        if (a.giveBack() && proof.isEmpty()) other();
        if (a.done() != null) { block(a.done(), now, example); no = corpse; }
        boolean hold = (a.hold() || id != null) && NucleusConfig.I.surprise;
        if (!example) keepNext = hold;
    }
    private static String rare(String name) { String id = name == null ? null : Loot.corpseId(name); return id != null && RARE.contains(id) ? id : null; }

    /** All lines of a corpse are here. */
    private static void block(List<LootReader.Item> items, long now, boolean example) {
        List<String> more = new ArrayList<>(proof.keySet());
        proof.clear();
        if (!example) {
            int n = countDye();
            if (dyeCame > 0 && now - dyeCame < 2000 || dye >= 0 && n > dye && quiet == 0) more.add(DYE); // it was in the inventory before the last line
            dyeCame = 0;
            dye = n;
        }
        Loot l = Loot.corpse(READER.kind(), items, more);
        l.test = example;
        if (example) l.play.addAll(l.specials);
        else for (String id : RARE) if (l.has(id)) { if (Already.shownAlone(id)) l.play.remove(Special.ofCorpse(id)); Already.add(id); }
        seen++; strange += READER.strange().size();
        if (NucleusConfig.I.debug) { System.out.println("[sadecebar_drills] corpse " + READER.kind() + " " + LootReader.names(items)); for (String s : READER.strange()) System.out.println("[sadecebar_drills] corpse, unknown line: " + s); }
        show(l, now);
        if (example) return;
        last = l; lastAt = now; lastNo = corpse;
    }

    private static void show(Loot l, long now) {
        if (corpse <= shown) shownUntil = now; // nothing is waiting any more
        int n = ++corpse;
        l.whenShown = () -> shown = Math.max(shown, n);
        shownUntil = Math.max(now, shownUntil) + (long) (LootShow.length(NucleusShow.before(l), false) * 1000) + l.play.size() * SCENE;
        due.put(n, shownUntil + SPARE);
        boolean ok = false;
        try { ok = NucleusShow.start(l); } catch (Throwable t) { NucleusChat.problem("showing a corpse", t); }
        if (!ok) shown = Math.max(shown, n); // the lines come with the next tick, because the last one of them is not in the chat yet
    }
    static double seconds() { return Math.max(2, Math.min(6, NucleusConfig.I.corpseSeconds)); }

    /** A special drop that was not in the lines of its corpse. */
    private static void late(String id) {
        if (last == null || last.has(id)) return;
        Already.add(id);
        boolean before = NucleusShow.waitsFor(last); // it is not on the screen yet
        last.addId(id);
        if (before) return;
        if (!last.play.isEmpty() && NucleusShow.scenes()) { // the other things have been seen already: now only its cutscene
            last.known = true;
            if (NucleusShow.waitsFor(last)) { // it comes as soon as these are gone
                shownUntil += SCENE;
                due.computeIfPresent(lastNo, (k, v) -> v + SCENE); // the lines wait for it too
                NucleusShow.soon(last);
                return;
            }
            Loot l = last.copy();
            l.known = true;
            show(last = l, System.currentTimeMillis());
            lastNo = corpse;
            return;
        }
        double left = LootShow.left(last);
        if (left > 1.5 && NucleusShow.changed(last)) {
            long more = (long) ((LootShow.left(last) - left) * 1000); // with a "???" it stays longer, and the lines wait for that
            if (more > 0) { shownUntil += more; due.computeIfPresent(lastNo, (k, v) -> v + more); }
            return;
        }
        show(last = last.copy(), System.currentTimeMillis());
        lastNo = corpse;
    }

    // ---- every tick

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (READER.busy()) {
            LootReader.Answer a = READER.tick(now);
            if (a.giveBack() && proof.isEmpty()) other();
            if (a.done() != null) block(a.done(), now, false);
        }
        if (level != mc.level) { level = mc.level; if (NucleusShow.lives(l -> l.corpse != null)) moved(); else reset(); }
        if (!proof.isEmpty() && !READER.busy() && now - proof.values().iterator().next() > LATE) { // the drop is sure, but the loot lines never came
            Loot l = Loot.corpse("", List.of(), new ArrayList<>(proof.keySet()));
            for (String id : proof.keySet()) Already.alone(id);
            proof.clear();
            show(l, now);
        }
        while (!due.isEmpty() && (due.firstKey() <= shown || now > due.firstEntry().getValue())) shown = Math.max(shown, due.pollFirstEntry().getKey());
        if (!KEPT.isEmpty() && now - KEPT.peek().since() > LONGEST) shown = corpse;
        if (!KEPT.isEmpty()) free(shown);
        example(mc, now);
        if (NucleusConfig.I.corpseProfit && ++ticks % 20 == 0 && mc.player != null && on() && NucleusChat.area().contains("Mineshaft")) TrackFeature.I.ready(mc);
        if (mc.player == null || !on()) { dye = -1; return; }
        if (mc.player.containerMenu != mc.player.inventoryMenu) quiet = 10; else if (quiet > 0) quiet--;
        int n = here() ? countDye() : -1;
        if (n > dye && dye >= 0 && quiet == 0) { // taking one out of a chest is not a drop
            if (Already.has(DYE)) { } // the chat was faster than the bag
            else if (last != null && !last.test && now - lastAt < LATE) late(DYE); else dyeCame = now;
        }
        dye = n;
    }

    private static int countDye() {
        var p = Minecraft.getInstance().player;
        if (p == null) return -1;
        int n = dyes(p.containerMenu.getCarried());
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += dyes(p.getInventory().getItem(i));
        return n;
    }
    private static int dyes(net.minecraft.world.item.ItemStack s) { return !s.isEmpty() && DYE.equals(dev.sadecebar.drills.forge.SkyblockItems.idOf(s)) ? s.getCount() : 0; }

    /** Another world, but a cutscene of a corpse goes on: only a corpse that was not complete yet is over, its lines are in the chat again. */
    private static void moved() {
        READER.reset();
        proof.clear();
        dye = -1; dyeCame = 0; keepNext = false;
        List<Kept> half = new ArrayList<>();
        KEPT.removeIf(k -> k.corpse() > corpse && half.add(k));
        for (Kept k : half) NucleusChat.put(k.text(), k.server());
    }
    /** Another world: everything that waited is in the chat again. */
    static void reset() {
        READER.reset();
        proof.clear(); due.clear(); examples.clear();
        last = null; dye = -1; dyeCame = shownUntil = 0; keepNext = false;
        free(shown = ++corpse); // also the lines of a corpse that was not complete yet
    }

    // ---- the chat

    /** Right before a line gets into the chat. true = not now. */
    static boolean keep(Component text, boolean server, boolean asServer) {
        boolean k = server && keepNext;
        int n = no;
        if (server) keepNext = false;
        if (!k && !server && NucleusConfig.I.surprise && secret() && tells(text.getString())) { k = true; n = READER.busy() || corpse <= shown ? corpse + 1 : corpse; } // a line of another mod about this loot
        if (k) KEPT.add(new Kept(text, asServer, n, System.currentTimeMillis()));
        return k;
    }

    private static boolean tells(String text) {
        if (PROFIT.matcher(text).find()) return true;
        if (words == null) { words = new HashSet<>(Loot.corpseNames()); words.removeIf(w -> w.length() < 6); }
        String t = text.toLowerCase(Locale.ROOT);
        for (String w : words) if (t.contains(w)) return true;
        return false;
    }

    /** All lines up to this corpse go into the chat, in their old order. */
    /** What was held last is no corpse. The lines of a corpse that is still a surprise stay where they are. */
    private static void other() { int n = corpse; List<Kept> now = new ArrayList<>(); KEPT.removeIf(k -> k.corpse() > n && now.add(k)); for (Kept k : now) NucleusChat.put(k.text(), k.server()); }
    private static void free(int upTo) {
        List<Kept> now = new ArrayList<>();
        KEPT.removeIf(k -> k.corpse() <= upTo && now.add(k));
        for (Kept k : now) NucleusChat.put(k.text(), k.server());
    }
    public static int kept() { return KEPT.size(); }

    /** May the big pop-up of the mod show this item, which came at this time? null = not yet. */
    static Boolean popup(String id, long came) {
        if (!on() || !NucleusConfig.I.surprise || !Loot.corpseGives(id)) return true;
        if (secret()) return null;
        return NucleusChat.area().contains("Mineshaft") && System.currentTimeMillis() - came < 1500 ? null : true; // the item can come a moment before its line
    }

    // ---- an example: the same lines as from the server, read the same way as the real ones, but nobody sees them in the chat

    private record Example(long at, long asked, Special scene, List<Component> lines) {}
    private static final Deque<Example> examples = new ArrayDeque<>();
    private static final String LINE = "\u25ac".repeat(64);
    private static final String[][] SAMPLES = {
            {"\u00a7f\u00a7lVANGUARD", "\u00a75Umber Key \u00a78x2", "\u00a75Glacite Amalgamation", "\u00a75Flawless Onyx Gemstone \u00a78x2", "\u00a75Refined Tungsten", "\u00a79Suspicious Scrap \u00a78x8", "\u00a7b+500 HOTM Exp", "\u00a7bGlacite Powder \u00a78x31,534"},
            {"\u00a79\u00a7lLAPIS", "\u00a7aGreen Goblin Egg", "\u00a7cRed Goblin Egg", "\u00a7aFlawed Aquamarine Gemstone \u00a78x20", "\u00a7b+100 HOTM Exp", "\u00a7bGlacite Powder \u00a78x5,232"},
            {"\u00a76\u00a7lUMBER", "\u00a7fEnchanted Book \u00a77(\u00a79Ice Cold I\u00a77)", "\u00a79Fine Citrine Gemstone \u00a78x4", "\u00a79Fine Peridot Gemstone \u00a78x16", "\u00a79Suspicious Scrap \u00a78x4", "\u00a7bGlacite Powder \u00a78x8,628"},
            {"\u00a7f\u00a7lVANGUARD", "\u00a75Umber Key \u00a78x2", "\u00a75Flawless Onyx Gemstone \u00a78x2", "\u00a75Refined Tungsten", "\u00a76Shattered Locket", "\u00a79Suspicious Scrap \u00a78x8", "\u00a7b+500 HOTM Exp", "\u00a7bGlacite Powder \u00a78x31,534"},
            {"\u00a77\u00a7lTUNGSTEN", "\u00a79Blue Goblin Egg", "\u00a79Fine Onyx Gemstone \u00a78x4", "\u00a75Tungsten Key", "\u00a7bGlacite Powder \u00a78x10,131"},
            {"\u00a77\u00a7lTUNGSTEN", "\u00a79Blue Goblin Egg", "\u00a79Fine Onyx Gemstone \u00a78x4", "\u00a75Refined Tungsten", "\u00a75Frostbitten Dye", "\u00a79Suspicious Scrap \u00a78x4", "\u00a7bGlacite Powder \u00a78x10,131"}};
    /** So many corpses quickly after each other. */
    static void example(int many) { for (int i = 0; i < many; i++) example(i % 4 == 3 ? 4 : i % 4, i * 700L, null); }
    /** A corpse with this in it, and its cutscene. */
    static void example(Special s) { example(s == Special.SHATTERED_LOCKET ? 3 : 5, 0, s); }
    private static void example(int which, long later, Special scene) {
        long now = System.currentTimeMillis();
        if (NucleusConfig.I.corpseProfit) TrackFeature.I.ready(Minecraft.getInstance());
        {
            String[] s = SAMPLES[which];
            List<Component> l = new ArrayList<>();
            l.add(line("\u00a7a\u00a7l" + LINE)); l.add(line("  \u00a7b\u00a7l" + s[0] + " \u00a7b\u00a7lCORPSE LOOT! ")); l.add(line("")); l.add(line("  \u00a7a\u00a7lREWARDS"));
            for (int k = 1; k < s.length; k++) l.add(line("    " + s[k]));
            l.add(line("\u00a7a\u00a7l" + LINE));
            examples.add(new Example(now + later, now, scene, l));
        }
    }
    private static Component line(String s) { return Component.literal(s); }
    private static void example(Minecraft mc, long now) {
        if (examples.isEmpty() || READER.busy() || now < examples.peek().at()) return;
        // outside of a mineshaft its sounds and its cutscene are not there yet, the example waits a moment for them
        dev.sadecebar.drills.nucleus.scene.Cinema.corpseSoon(examples.peek().scene());
        if (now - examples.peek().asked() < 6000 && !dev.sadecebar.drills.nucleus.scene.Cinema.corpseReady(examples.peek().scene())) return;
        for (Component c : examples.poll().lines()) read(c.getString(), now, true); // nothing of it gets into the chat (wish of the player)
    }
}
