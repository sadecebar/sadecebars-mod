package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.nucleus.scene.Cinema;
import dev.sadecebar.drills.popup.InSkyblock;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The drops of a dragon in the Dragon's Nest. The chat does not tell them, so this looks at what the game already shows in the world: the names above the loot,
 * the things on the ground and the own bag. It only reads, and it only draws: nothing is sent, picked up or clicked.
 */
public final class DragonDrops {
    private DragonDrops() {}

    private static final long WINDOW = 120_000, HIDDEN = 15_000, UNKNOWN = 8_000; // milliseconds
    private static final int YOUNG = 20; // ticks
    private static final int BEFORE = 60; // ticks: loot can lie there a moment before the chat says that the dragon is dead
    private static final EquipmentSlot[] HOLDS = {EquipmentSlot.HEAD, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private static DragonReader reader;
    private static Object level;
    private static long down;
    private static Loot last;                                    // what was shown of this dragon
    private static final Set<String> shown = new HashSet<>();    // the kinds of things in it
    private static int menu;

    static void init() {
        reader = new DragonReader(Loot.dragonNames());
        LootBeam.init();
        Identifier first = Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first");
        ClientReceiveMessageEvents.ALLOW_GAME.register(first, (message, overlay) -> {
            if (!overlay && !NucleusChat.byMod(message)) try { read(message.getString()); } catch (Throwable t) { NucleusChat.problem("reading", t); }
            return true; // never stops a message
        });
    }

    /** What the player wants to see of a dragon. */
    static boolean scene() { return NucleusConfig.I.dragon && NucleusShow.cutscene != null; }
    static boolean on() { NucleusConfig c = NucleusConfig.I; return live && (c.dragonDrops || c.dragon && NucleusShow.cutscene != null); }
    /** false = real dragons are only recorded. Until a recording has shown which loot on the ground is the own one, a pet of another player could start the cutscene. */
    public static boolean live = false;

    private static void read(String text) {
        boolean over = text.contains("DRAGON DOWN!"), here = !over && text.contains("has spawned!"); // colors can stand between the words, the reader takes them out
        if (NucleusChat.theEnd()) DragonHall.line(text);
        if (!over && !here) return;
        String type = over ? DragonReader.down(text) : DragonReader.spawned(text);
        Minecraft mc = Minecraft.getInstance();
        if (type != null && NucleusChat.theEnd()) { if (here) DragonHall.spawned(); else DragonHall.down(type); }
        if (type == null || !on() || mc.level == null || mc.player == null || !InSkyblock.now() && NucleusChat.testArea == null) return;
        if (scene()) Cinema.dragonSoon(); // the scene gets ready while the fight goes on
        if (here) return;
        reader.begin(type, bag(mc));
        for (Entity e : mc.level.entitiesForRendering()) if (loot(e) && e.tickCount > BEFORE) reader.old(e.getUUID());
        level = mc.level;
        down = System.currentTimeMillis();
        LootBeam.stop();
        last = null;
        shown.clear();
        hide();
        if (NucleusConfig.I.debug) System.out.println("[sadecebar_drills] dragon down: " + type);
    }

    static void tick(Minecraft mc) {
        if (reader == null) return;
        asked.clear();
        if (level != mc.level) { level = mc.level; reader.reset(); shown.clear(); LootBeam.stop(); DragonHall.left(); Cinema.dragonOver(); if (!NucleusShow.lives(l -> l.dragon)) { last = null; unhide(); } return; } // while its cutscene goes on the chat still tells nothing
        if (!reader.busy() || mc.level == null || mc.player == null) { if (hiding) watchHidden(); return; }
        long now = System.currentTimeMillis();
        if (now - down > WINDOW || !on()) { reader.end(); unhide(); return; }
        for (Entity e : mc.level.entitiesForRendering()) if (loot(e)) look(e);
        if (mc.gui.screen() != null) menu = 5; else if (menu > 0) menu--;
        reader.look(menu > 0 ? null : bag(mc), now);
        if (reader.settled(now)) show(reader.loot());
        if (hiding) watchHidden();
    }

    private static boolean loot(Entity e) { return e instanceof ArmorStand || e instanceof ItemEntity || e instanceof Display.TextDisplay || e instanceof Display.ItemDisplay; }

    private static void look(Entity e) {
        UUID id = e.getUUID();
        double x = e.getX(), z = e.getZ();
        Component name = e.getCustomName();
        if (name != null) reader.see(DragonReader.Way.NAME, id, reader.read(pieces(name), x, z));
        switch (e) {
            case ItemEntity i -> reader.see(DragonReader.Way.GROUND, id, thing(i.getItem(), x, z));
            case ArmorStand a -> { for (EquipmentSlot s : HOLDS) { ItemStack st = a.getItemBySlot(s); if (!st.isEmpty()) { reader.see(DragonReader.Way.WORN, id, thing(st, x, z)); break; } } }
            case Display.TextDisplay t -> { var r = t.textRenderState(); if (r != null) reader.see(DragonReader.Way.TEXT, id, reader.read(pieces(r.text()), x, z)); }
            case Display.ItemDisplay d -> { var r = d.itemRenderState(); if (r != null) reader.see(DragonReader.Way.SHOWN, id, thing(r.itemStack(), x, z)); }
            default -> { }
        }
    }

    /** A name with its colors, as it is drawn. */
    private static List<DragonReader.Piece> pieces(Component c) {
        List<DragonReader.Piece> l = new ArrayList<>();
        for (Component p : c.toFlatList()) { var k = p.getStyle().getColor(); l.add(new DragonReader.Piece(p.getString(), k == null ? -1 : k.getValue())); }
        return l;
    }

    private static DragonReader.Thing thing(ItemStack s, double x, double z) {
        if (s.isEmpty()) return null;
        String id = idOf(s);
        if (id != null) return new DragonReader.Thing(id, s.getCount(), x, z);
        DragonReader.Thing t = reader.read(pieces(s.getHoverName()), x, z); // a picture of the item without its data
        return t == null ? null : new DragonReader.Thing(t.id(), Math.max(t.count(), s.getCount()), x, z);
    }

    /** Only for things a dragon gives, else null. */
    private static String idOf(ItemStack s) {
        String id = SkyblockItems.idOf(s);
        if (id == null) return null;
        if (id.equals("ENCHANTED_BOOK") || id.equals("RUNE")) {
            var cd = s.get(DataComponents.CUSTOM_DATA);
            CompoundTag tag = cd == null ? new CompoundTag() : cd.copyTag();
            if (id.equals("RUNE")) id = tag.getCompoundOrEmpty("runes").getInt("DRAGON").orElse(0) > 0 ? "DRAGON_RUNE;1" : null;
            else id = tag.getCompoundOrEmpty("enchantments").getInt("power").orElse(0) == 7 ? "POWER;7" : null;
        }
        return id != null && Loot.dragonGives(id) ? id : null;
    }

    private static Map<String, Integer> bag(Minecraft mc) {
        Map<String, Integer> m = new HashMap<>();
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (s.isEmpty()) continue; String id = idOf(s); if (id != null) m.merge(id, s.getCount(), Integer::sum); }
        return m;
    }

    // ---- showing it

    private static void show(Map<String, Integer> found) {
        NucleusConfig c = NucleusConfig.I;
        Map<String, Integer> all = new HashMap<>(found);
        if (!c.dragonDrops) all.keySet().removeIf(id -> special(id) == null); // only the cutscene
        if (!c.dragonDrops && !c.dragon || all.isEmpty()) return;
        if (last != null && last.updateCounts(all)) NucleusShow.changed(last);
        Map<String, Integer> fresh = new HashMap<>(all);
        fresh.keySet().removeAll(shown);
        if (fresh.isEmpty()) return;
        shown.addAll(fresh.keySet());
        for (String id : fresh.keySet()) if (special(id) != null) DragonHall.pet(special(id) == Special.DRAGON_LEGENDARY);
        if (c.debug) System.out.println("[sadecebar_drills] dragon loot " + fresh);
        if (last == null) { NucleusShow.start(last = Loot.dragon(fresh)); if (last.specials.isEmpty()) Cinema.dragonOver(); return; }
        // some of it was seen later, for example because the player came closer
        List<Special> pets = new ArrayList<>();
        for (String id : fresh.keySet()) if (special(id) != null) pets.add(special(id));
        if (pets.isEmpty()) { if (NucleusShow.changed(last)) { last.addAll(fresh); NucleusShow.changed(last); } else NucleusShow.start(last = Loot.dragon(fresh)); return; }
        for (String id : fresh.keySet()) if (special(id) == null) last.addAll(Map.of(id, fresh.get(id)));
        for (Special s : pets) if (!NucleusShow.add(last, s)) NucleusShow.start(last = last.with(s));
    }
    private static Special special(String id) { for (Special s : Special.DRAGON) if (s.id.equals(id)) return s; return null; }

    // ---- no spoiler: until the reveal is over the loot on the ground is not drawn on this screen. It is always there, it can be picked up, and it always comes back

    private static boolean hiding;
    private static final Set<Object> hidden = new HashSet<>();
    private static final List<double[]> spots = new ArrayList<>();
    private static final Map<UUID, Boolean> asked = new HashMap<>(); // answers of this tick, because every entity is asked for every picture

    private static void hide() { unhide(); hiding = NucleusConfig.I.surprise; }
    private static void unhide() { hiding = false; hidden.clear(); spots.clear(); asked.clear(); }

    /** From the end of the fight until everything has been shown: other parts of the mod and the chat keep quiet about the loot. */
    static boolean secret() { return hiding; }
    /** What came is not told yet. */
    static boolean untold() { return hiding || last != null && NucleusShow.secret(last); }

    /** Asked for every entity before it is drawn. Never more than a short time, and only for the loot of a dragon. */
    public static boolean hides(Entity e) {
        if (!hiding || !loot(e)) return false;
        try { return hidden.contains(e.getUUID()) || asked.computeIfAbsent(e.getUUID(), k -> mine(e)); } catch (RuntimeException x) { return false; }
    }
    /** What a thing in the world is, null = no loot of a dragon. */
    private static DragonReader.Thing what(Entity e) {
        Component n = e.getCustomName();
        DragonReader.Thing t = n == null ? null : reader.read(pieces(n), 0, 0);
        if (t != null) return t;
        return switch (e) {
            case ItemEntity i -> thing(i.getItem(), 0, 0);
            case ArmorStand a -> { DragonReader.Thing y = null; for (EquipmentSlot s : HOLDS) if (y == null) y = thing(a.getItemBySlot(s), 0, 0); yield y; }
            case Display.TextDisplay d -> { var r = d.textRenderState(); yield r == null ? null : reader.read(pieces(r.text()), 0, 0); }
            case Display.ItemDisplay d -> { var r = d.itemRenderState(); yield r == null ? null : thing(r.itemStack(), 0, 0); }
            default -> null;
        };
    }
    private static boolean mine(Entity e) {
        if (reader == null || reader.isOld(e.getUUID())) return false;
        Component n = e.getCustomName();
        boolean yes = what(e) != null;
        if (yes) { hidden.add(e.getUUID()); if (spots.size() < 200) spots.add(new double[]{e.getX(), e.getY(), e.getZ()}); return true; }
        for (double[] p : spots) if (Math.hypot(p[0] - e.getX(), p[2] - e.getZ()) < 0.6 && Math.abs(p[1] - e.getY()) < 3) return true; // the head that belongs to the name
        return n == null && e.tickCount < YOUNG && !(e instanceof Display); // its name can come a moment later
    }

    /** Shows it again as soon as nothing is secret any more, and always after a short time. */
    private static void watchHidden() {
        long since = System.currentTimeMillis() - down;
        boolean shownNow = last != null && !NucleusShow.secret(last);
        if (since > HIDDEN || shownNow || hidden.isEmpty() && last == null && since > UNKNOWN) { beams(); unhide(); }
    }
    /** What still lies there gets a beam of light in the color of its rarity. */
    private static void beams() {
        Minecraft mc = Minecraft.getInstance();
        if (last == null || mc.level == null) return;
        Map<UUID, Integer> left = new HashMap<>();
        for (Entity e : mc.level.entitiesForRendering()) if (hidden.contains(e.getUUID())) {
            DragonReader.Thing t = what(e);
            if (t != null) for (Loot.Entry x : last.entries) if (x.id().equals(t.id())) left.put(e.getUUID(), x.color());
        }
        LootBeam.start(left);
    }
    /** Only for tests. */
    static int hidden() { return hiding ? hidden.size() : 0; }

    // ---- the chat and the pop-ups

    private static Set<String> words;
    /** A line that names something a dragon gives. */
    static boolean tells(String text) {
        String t = text.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("ender dragon") && (t.contains("lvl") || t.contains("drop") || t.contains("pet") || t.contains("found") || t.contains("epic") || t.contains("legendary"))) return true;
        if (words == null) { words = new HashSet<>(Loot.dragonNames().keySet()); words.removeIf(w -> w.contains("pearl") || w.length() < 6); }
        for (String w : words) if (t.contains(w)) return true;
        return false;
    }
    /** May the pop-up of the mod show this now? null = not yet, false = the reveal has shown it. */
    static Boolean popup(String id, long came) {
        if (!on() || !Loot.dragonGives(id)) return true;
        if (hiding) return null;
        return !(shown.contains(id) && Math.abs(came - down) < 90_000);
    }
}
