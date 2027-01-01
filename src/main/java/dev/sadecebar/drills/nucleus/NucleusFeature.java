package dev.sadecebar.drills.nucleus;

import com.mojang.brigadier.CommandDispatcher;
import dev.sadecebar.drills.nucleus.scene.Cinema;
import dev.sadecebar.drills.popup.InSkyblock;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** Ties the parts of the loot reveal together. */
public final class NucleusFeature {
    private NucleusFeature() {}
    private static long looked;
    private static final long[] asked = new long[3]; // the heads of the Nucleus, of dragons, of corpses
    private static boolean started;
    private static boolean scenes, dragons, corpses, scathas, gems, dragonLog, corpseLog;

    public static void init() {
        try { NucleusConfig.load(); LootShow.init(); NucleusChat.init(); started = true; }
        catch (Throwable t) { System.err.println("[sadecebar_drills] nucleus loot failed to start (the rest works): " + t); }
        if (started) try { Cinema.init(); scenes = true; }
        catch (Throwable t) { NucleusShow.cutscene = null; System.err.println("[sadecebar_drills] no cutscenes, only the drops: " + t); }
        if (started) try { DragonDrops.init(); dragons = true; }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no dragon drops (the rest works): " + t); }
        if (started) try { CorpseDrops.init(); corpses = true; }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no corpse loot (the rest works): " + t); }
        if (started) try { ScathaDrops.init(); ScathaCard.init(); scathas = true; }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no scatha pet (the rest works): " + t); }
        if (started) try { GemFly.init(); gems = true; }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no flying gemstones (the rest works): " + t); }
        if (started) try { DragonLog.init(); dragonLog = true; ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> { CorpseLog.stop(); DragonLog.stop(); }); CorpseLog.init(); corpseLog = true; }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no recorder: " + t); }
        if (scenes) try { HudElementRegistry.attachElementAfter(Cinema.PICTURE, Identifier.fromNamespaceAndPath("sadecebar_drills", "nucleus_skip"), (g, delta) -> { SceneHealth.draw(g); NucleusSkip.draw(g); }); }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no skip button: " + t); }
        try { NucleusSkip.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.sadecebar_drills.skip_scene", GLFW.GLFW_KEY_BACKSPACE, KeyMapping.Category.MISC)); }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no key to skip a cutscene: " + t); }
    }

    public static void tick(Minecraft mc) {
        if (!started) return;
        try { LootShow.tick(); } catch (Throwable t) { LootShow.fail("ticking", t); }
        if (scenes) try { Cinema.tick(mc, mc.level != null && NucleusChat.hollows(), mc.level != null && NucleusChat.theEnd(), mc.level != null && NucleusChat.area().contains("Mineshaft")); } catch (Throwable t) { NucleusChat.problem("ticking the cutscenes", t); NucleusShow.over(); }
        if (example != null) try { if (mc.level == null) example = null; example(); } catch (Throwable t) { example = null; NucleusChat.problem("starting an example", t); }
        try { NucleusShow.tick(mc); } catch (Throwable t) { NucleusChat.problem("ticking the show", t); NucleusShow.stop(); }
        if (dragons) try { DragonDrops.tick(mc); } catch (Throwable t) { NucleusChat.problem("looking for dragon drops", t); }
        if (corpses) try { CorpseDrops.tick(mc); } catch (Throwable t) { NucleusChat.problem("looking for corpses", t); }
        if (scathas) try { ScathaCard.tick(); ScathaDrops.tick(mc); } catch (Throwable t) { NucleusChat.problem("looking for a scatha pet", t); ScathaDrops.told(); }
        if (gems) try { GemFly.tick(mc); } catch (Throwable t) { GemFly.fail(t); }
        if (dragonLog) try { DragonLog.tick(mc); } catch (Throwable t) { NucleusChat.problem("writing the dragon log", t); }
        if (corpseLog) try { CorpseLog.tick(mc); } catch (Throwable t) { NucleusChat.problem("writing the corpse log", t); }
        try { NucleusChat.tick(mc); warm(mc); } catch (Throwable t) { NucleusChat.problem("ticking", t); }
    }

    /** In the Crystal Hollows, in the End and in a mineshaft the game is asked for the pictures of the heads, long before one of them can drop. */
    private static void warm(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - looked < 1000 || mc.player == null) return;
        looked = now;
        NucleusConfig c = NucleusConfig.I;
        if ((c.enabled && c.popup || c.scatha) && NucleusChat.hollows()) soon(0);
        if (c.dragonDrops && DragonDrops.live && NucleusChat.theEnd()) soon(1);
        if (c.corpse && NucleusChat.area().contains("Mineshaft")) soon(2);
    }

    /** The page with the Test button is open: its heads are needed soon, also in other places. */
    public static void soon(int from) {
        long now = System.currentTimeMillis();
        if (!started || now - asked[from] <= 240_000) return;
        asked[from] = now;
        try { LootModel.warm(from); } catch (Throwable t) { NucleusChat.problem("loading the heads", t); }
    }

    /** For the tracker: what the tab list says after "Area: ", and whether the loot of a corpse is still a surprise. */
    public static String area() { return NucleusChat.area(); }
    /** Is anything about new loot still a surprise? */
    static boolean secret() { return ScathaDrops.secret() || corpseSecret() || started && NucleusChat.secret() || dragons && DragonDrops.untold(); }
    /** Nothing is hidden and no cutscene plays, so a line in the chat is seen and tells nothing too early. */
    public static boolean quiet() { return !secret() && !NucleusShow.inScene(); }
    public static boolean corpseSecret() { return corpses && CorpseDrops.secret(); }

    /** So many example corpses quickly after each other, with their lines in the chat. */
    public static void testCorpse(int many) { if (corpses) { soon(2); CorpseDrops.example(many); } }
    /** A Vanguard corpse with a Shattered Locket, and its cutscene. */
    public static void testLocket() { if (corpses) { soon(2); CorpseDrops.example(Special.SHATTERED_LOCKET); } }
    /** A Tungsten corpse with a Frostbitten Dye, and its cutscene. */
    public static void testDye() { if (corpses) { soon(2); CorpseDrops.example(Special.FROSTBITTEN_DYE); } }
    /** An example of a Scatha pet: its cutscene and the card, or only the card. */
    public static void testScatha(boolean scene) { if (scathas) { soon(0); ScathaDrops.example(0, scene); } }
    /** One out of the hall of fame, once more. */
    public static void replayScatha(ScathaHall.Pet p) { if (scathas) { soon(0); ScathaDrops.replay(p); } }
    /** For the menu: what the recorder has, every tab only its own. */
    public static String corpsesRecorded() { return corpseLog ? CorpseLog.status() : "Does not work"; }
    public static String dragonsRecorded() { return dragonLog ? DragonLog.status() : "Does not work"; }
    public static boolean corpsesFound() { return corpseLog && CorpseLog.found(); }
    /** Real dragons only get recorded in this version. */
    public static boolean dragonsLater() { return !DragonDrops.live; }

    /** The button in the menu and the tests. */
    public static void sound() { NucleusSound.play(false); }
    public static void test(Special... with) { test(null, with); }
    /** An example run, also with cutscenes that are switched off. */
    public static boolean test(Runnable whenDone, Special... with) {
        for (Special s : with) if (s.corpse()) { if (s == Special.FROSTBITTEN_DYE) testDye(); else testLocket(); return true; }
        for (Special s : with) if (s == Special.SCATHA) { testScatha(true); return true; }
        for (Special s : with) if (s.dragon()) { example(Loot.sampleDragon(with), whenDone); return true; }
        if (NucleusConfig.I.nucleusProfit) dev.sadecebar.drills.track.TrackFeature.I.ready(net.minecraft.client.Minecraft.getInstance());
        return started && NucleusShow.test(Loot.sample(with), whenDone);
    }

    /** An example of a dragon that gave nothing special. */
    public static void testDragon() { example(Loot.sampleDragon(), null); }

    // An example of a dragon has no fight before it in which everything could get ready. So it gets ready first, and the example starts a moment later
    private static Loot example;
    private static Runnable exampleDone;
    private static long exampleSince;
    private static void example(Loot l, Runnable whenDone) { if (!started) return; if (scenes) Cinema.dragonSoon(); example = l; exampleDone = whenDone; exampleSince = System.currentTimeMillis(); }
    private static void example() {
        if (example == null || scenes && System.currentTimeMillis() - exampleSince < 5000 && !Cinema.dragonReady(!example.play.isEmpty())) return;
        Loot l = example; example = null;
        if (!NucleusShow.test(l, exampleDone) || l.play.isEmpty()) Cinema.dragonOver();
    }

    /** The key that skips a cutscene, as the player has set it. */
    public static Component skipKey() { return NucleusSkip.key == null ? Component.literal("none") : NucleusSkip.key.getTranslatedKeyMessage(); }

    /** "/nucleusreveal jadedye": shows it on this screen only, nothing is sent. */
    public static void command(CommandDispatcher<FabricClientCommandSource> d) {
        var c = ClientCommands.literal("nucleusreveal").executes(x -> reveal(x.getSource()));
        c.then(ClientCommands.literal("quickclaw").executes(x -> reveal(x.getSource(), Special.QUICK_CLAW)));
        c.then(ClientCommands.literal("jadedye").executes(x -> reveal(x.getSource(), Special.JADE_DYE)));
        c.then(ClientCommands.literal("alloy").executes(x -> reveal(x.getSource(), Special.DIVANS_ALLOY)));
        c.then(ClientCommands.literal("all").executes(x -> reveal(x.getSource(), Special.NUCLEUS.toArray(Special[]::new))));
        d.register(c);
        var e = ClientCommands.literal("dragonreveal").executes(x -> { if (allowed(x.getSource())) testDragon(); return 1; });
        e.then(ClientCommands.literal("normal").executes(x -> { if (allowed(x.getSource())) testDragon(); return 1; }));
        e.then(ClientCommands.literal("aotd").executes(x -> { if (allowed(x.getSource())) example(Loot.sampleSword(), null); return 1; }));
        e.then(ClientCommands.literal("random").executes(x -> reveal(x.getSource(), new java.util.Random().nextBoolean() ? Special.DRAGON_EPIC : Special.DRAGON_LEGENDARY))); // nothing tells which one it is
        e.then(ClientCommands.literal("epic").executes(x -> reveal(x.getSource(), Special.DRAGON_EPIC)));
        e.then(ClientCommands.literal("legendary").executes(x -> reveal(x.getSource(), Special.DRAGON_LEGENDARY)));
        d.register(e);
        var k = ClientCommands.literal("corpsereveal").executes(x -> { if (allowed(x.getSource())) testCorpse(1); return 1; });
        k.then(ClientCommands.literal("normal").executes(x -> { if (allowed(x.getSource())) testCorpse(1); return 1; }));
        k.then(ClientCommands.literal("two").executes(x -> { if (allowed(x.getSource())) testCorpse(2); return 1; }));
        k.then(ClientCommands.literal("four").executes(x -> { if (allowed(x.getSource())) testCorpse(4); return 1; }));
        k.then(ClientCommands.literal("locket").executes(x -> { if (allowed(x.getSource())) testLocket(); return 1; }));
        k.then(ClientCommands.literal("dye").executes(x -> { if (allowed(x.getSource())) testDye(); return 1; }));
        d.register(k);
        var w = ClientCommands.literal("scathareveal").executes(x -> { if (allowed(x.getSource())) testScatha(true); return 1; });
        w.then(ClientCommands.literal("card").executes(x -> { if (allowed(x.getSource())) testScatha(false); return 1; }));
        d.register(w);
    }
    private static int reveal(FabricClientCommandSource s, Special... with) {
        if (allowed(s)) test(with);
        return 1;
    }
    private static boolean allowed(FabricClientCommandSource s) {
        if (InSkyblock.now()) return true;
        s.sendFeedback(Component.literal("Sadecebar's Mod: ").withStyle(ChatFormatting.GOLD).append(Component.literal("join Hypixel SkyBlock first").withStyle(ChatFormatting.WHITE)));
        return false;
    }
}
