package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.nucleus.scene.Cinema;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Sees when the player gets a Scatha pet in the Crystal Hollows, and keeps it a surprise until it has been shown. Every line still reaches the other mods at once, only its drawing in the chat waits.
 * It only reads what the game has anyway: nothing is sent, clicked or moved.
 */
public final class ScathaDrops {
    private ScathaDrops() {}
    private record Kept(Component text, boolean server) {}

    /** milliseconds: the longest scene and five seconds. After that everything can be seen, whatever happened */
    static long LONGEST = Math.round(dev.sadecebar.drills.nucleus.scene.WhenScatha.END * 1000) + 5_000;
    /** the same when there is only the card */
    static final long CARD = 22_000;
    private static boolean played; // with its cutscene
    /** So long after "You hear the sound of something approaching..." a new pet in the bag can come from that worm. */
    private static final long WORM = 120_000;
    private static final Deque<Kept> KEPT = new ArrayDeque<>();
    private static boolean secret, keepNext;
    private static long since, wormAt, lineAt, bagAt, newAt;
    private static String line = "";
    private static ScathaPet last;                 // the newest one
    private static int kills; private static long killsAt; // what Scatha-Pro has said about it
    private static int have = -1, quiet, warm;     // pets in the bag, ticks since a menu was closed, ticks since the world is there
    private static final int[] EACH = new int[5];  // the same for every rarity
    private static int owed;                       // pets the chat has told about that are not in the bag yet
    private static ItemStack found = ItemStack.EMPTY;
    private static Object level;
    /** milliseconds: so long after a hit or a shot its thing counts as the one that did it */
    private static final long HIT = 3_000;
    private static ItemStack tool = ItemStack.EMPTY; private static long toolAt; private static boolean swung;
    /** Only for tests: how many effects of other mods had to wait. */
    public static int stopped;

    static void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register(Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first"), (message, overlay) -> { // before other mods change the text or act on it
            if (NucleusChat.byMod(message)) return true;
            keepNext = false;
            if (!overlay) try { read(message, System.currentTimeMillis()); } catch (Throwable t) { NucleusChat.problem("reading a pet drop", t); keepNext = false; told(); }
            return true; // never stops a message
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(ScathaDrops::reset));
    }

    static boolean on() { return NucleusConfig.I.scatha; }
    /** A pet has dropped and the player has not seen it yet. */
    public static boolean secret() { return secret; }
    /** Does this text tell it? */
    static boolean tells(String text) { String t = text.toLowerCase(Locale.ROOT); return t.contains("scatha") || t.contains("pet drop!") || t.startsWith("[\uf250]"); } // the last one is the sign of Scatha-Pro
    /** From the hooks: an effect or a sound of another mod about the drop. true = not now. It would only come too early, so it is left out. */
    public static boolean stops() { if (!secret) fresh(); if (secret) stopped++; return secret; }
    /** A big title of the server or of another mod. */
    public static boolean stopsTitle(Component text) { return secret && text != null && (tells(text.getString()) || text.getString().toLowerCase(Locale.ROOT).contains("drop!")) && stops(); }

    // ---- reading

    private static void read(Component message, long now) {
        String t = ScathaReader.plain(message.getString());
        if (t.startsWith("You hear the sound of something approaching")) { wormAt = now; return; }
        if (!on()) return;
        ScathaReader.Found f = ScathaReader.pet(message);
        if (f == null) {
            if (ScathaReader.strange(t) && (NucleusConfig.I.debug || t.contains("Scatha"))) System.out.println("[sadecebar_drills] a pet line of an unknown kind: " + message.getString());
            keepNext = secret && tells(t);
            return;
        }
        if (!NucleusChat.hollows()) return;
        if (now - lineAt < 2000 && t.equals(line)) { keepNext = secret; return; }
        line = t; lineAt = now;
        if (now - bagAt < 5000 && last != null) { bagAt = 0; last.magic = f.magic(); ScathaHall.look(); keepNext = secret; return; } // the bag was faster, it is shown already
        int rank = f.rank();
        if (!found.isEmpty()) { rank = rank(found); newAt = 0; found = ItemStack.EMPTY; } else owed++;
        if (NucleusConfig.I.debug) System.out.println("[sadecebar_drills] scatha pet, rank " + rank + ", magic find " + f.magic() + ": " + message.getString());
        show(new ScathaPet(rank, f.magic(), 0));
        keepNext = secret;
    }

    /** A real one. */
    private static void show(ScathaPet pet) {
        long now = System.currentTimeMillis();
        pet.tool = tool(now);
        if (pet.kills == 0 && now - killsAt < 5000) pet.kills = kills;
        last = pet;
        show(pet, NucleusConfig.I.scathaScene, false, NucleusConfig.I.surprise);
        ScathaHall.add(pet); // after it has started, because writing a file takes a moment
    }
    private static void show(ScathaPet pet, boolean scene, boolean test, boolean hide) {
        since = System.currentTimeMillis(); played = scene;
        secret = hide;
        Loot l = Loot.scatha(pet, scene);
        l.test = test;
        l.whenShown = ScathaDrops::told;
        boolean yes = false;
        try { yes = NucleusShow.start(l); } catch (Throwable t) { NucleusChat.problem("showing a scatha pet", t); }
        if (yes) secret = hide; else told(); // an example that had to go for it has just said that everything can be seen
    }

    /** It has been shown, or it never will be: everything can be seen now. Called more than once. */
    static void told() {
        secret = false;
        if (KEPT.isEmpty()) return;
        List<Kept> all = new ArrayList<>(KEPT);
        KEPT.clear();
        for (Kept k : all) NucleusChat.put(k.text(), k.server());
    }

    /** Right before a line gets into the chat. true = not now. */
    static boolean keep(Component text, boolean server, boolean asServer) {
        boolean k = server && keepNext;
        if (server) keepNext = false;
        else {
            String t = ScathaReader.plain(text.getString());
            if (!secret && t.startsWith("[\uf250]")) fresh();
            int n = ScathaReader.kills(t);
            if (n > 0) { kills = n; killsAt = System.currentTimeMillis(); if (last != null && last.kills == 0 && killsAt - since < 8000) { last.kills = n; ScathaHall.look(); } }
            k = secret && tells(t);
        }
        if (k) KEPT.add(new Kept(text, asServer));
        return k;
    }
    public static int kept() { return KEPT.size(); }

    // ---- the bag, in case the line looks different than expected

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        example(mc, now);
        if (mc.level != level) { level = mc.level; have = -1; warm = 0; owed = 0; newAt = 0; found = ItemStack.EMPTY; if (secret && !NucleusShow.lives(l -> l.pet != null)) told(); }
        var p = mc.player;
        if (p == null) return;
        if (secret && NucleusShow.scathaWaits()) since = now; // the time counts from the start of the scene
        if (secret && now - since > (played ? LONGEST : CARD)) told();
        if (!on() || !NucleusChat.hollows()) { have = -1; warm = 0; return; }
        hand(mc, now);
        if (mc.gui.screen() != null) quiet = 10; else if (quiet > 0) quiet--;
        if (have >= 0) warm++;
        bag(mc, now);
        if (newAt != 0 && now - newAt > 1000) { // and still no line about it
            newAt = 0; bagAt = now;
            ItemStack s = found; found = ItemStack.EMPTY;
            if (NucleusConfig.I.debug) System.out.println("[sadecebar_drills] a new scatha pet in the bag, without a line in the chat");
            show(new ScathaPet(rank(s), null, 0));
        }
    }
    /** What was swung or used last. Pets, bows and wands kill a moment after the click, and many change to another thing at once. */
    private static void hand(Minecraft mc, long now) {
        var p = mc.player;
        boolean swing = p.swinging && (!swung || p.swingTime <= 1), use = p.isUsingItem() || mc.gui.screen() == null && (mc.options.keyUse.isDown() || mc.options.keyAttack.isDown());
        swung = p.swinging;
        if ((swing || use) && !p.getMainHandItem().isEmpty()) { ItemStack s = p.getMainHandItem(); if (s != tool && !ItemStack.isSameItemSameComponents(s, tool)) tool = s.copy(); toolAt = now; }
    }
    /** The thing of the last hit, or what is in the hand now. */
    static ItemStack tool(long now) {
        var p = Minecraft.getInstance().player;
        return !tool.isEmpty() && now - toolAt < HIT ? tool : p == null ? ItemStack.EMPTY : p.getMainHandItem().copy();
    }
    /** Another mod wants to say something about a drop: look at once, not at the end of the tick. */
    private static void fresh() {
        Minecraft mc = Minecraft.getInstance();
        if (have >= 0 && on() && mc.isSameThread() && mc.player != null && mc.level == level && mc.gui.screen() == null && NucleusChat.hollows()) bag(mc, System.currentTimeMillis());
    }
    private static void bag(Minecraft mc, long now) {
        var p = mc.player;
        int n = 0; ItemStack one = ItemStack.EMPTY; int[] each = new int[5];
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            String id = SkyblockItems.idOf(s);
            if (id != null && id.startsWith("SCATHA;")) { n += s.getCount(); int r = rank(s); if (r >= 0 && (each[r] += s.getCount()) > EACH[r] || one.isEmpty()) one = s; } // the new one, when there are others
        }
        System.arraycopy(each, 0, EACH, 0, 5);
        int more = have < 0 || warm < 60 || quiet > 0 ? 0 : n - have; // moving things around in a menu is not a drop
        have = n;
        if (more > 0) {
            if (owed > 0) { owed = Math.max(0, owed - more); if (more == 1 && last != null && now - since < 8000) { last.rank = rank(one); last.sure = true; } } // the item knows its rarity
            else if (now - wormAt < WORM && now - since > 5000) { newAt = since = now; found = one.copy(); secret = NucleusConfig.I.surprise; } // the line can come in a moment, until then nothing tells it
        }
    }
    private static int rank(ItemStack s) { String id = SkyblockItems.idOf(s); int r = id == null ? -1 : Integer.parseInt(id.substring(id.indexOf(';') + 1)); return r > 4 ? 4 : r; }

    static void reset() { keepNext = false; have = -1; owed = 0; newAt = bagAt = wormAt = lineAt = 0; line = ""; found = ItemStack.EMPTY; example = null; tool = ItemStack.EMPTY; told(); }

    // ---- an example: only the scene and the card, nothing in the chat (wish of the player)

    /** again = out of the hall of fame, it knows what was in the hand */
    private record Example(ScathaPet pet, boolean scene, boolean again) {}
    private static Example example;
    private static long exampleAt;
    /** scene = with its cutscene, also when that is switched off */
    static void example(int rank, boolean scene) { example = new Example(new ScathaPet(rank, "168", 57), scene, false); exampleAt = System.currentTimeMillis(); }
    /** Once more a pet out of the hall of fame, with what the player had in the hand then. */
    static void replay(ScathaHall.Pet p) { ScathaPet x = new ScathaPet(0, p.magic(), p.kills()); x.tool = ScathaHall.tool(p); example = new Example(x, true, true); exampleAt = System.currentTimeMillis(); }
    private static void example(Minecraft mc, long now) {
        if (example == null) return;
        if (mc.level == null) { example = null; return; }
        Cinema.scathaSoon(example.scene()); // outside of the Crystal Hollows nothing of it is there yet
        if (now - exampleAt < 9000 && !Cinema.scathaReady(example.scene())) return;
        Example e = example; example = null;
        told();
        if (!e.again()) e.pet().tool = tool(now);
        show(e.pet(), e.scene(), true, false);
    }
}
