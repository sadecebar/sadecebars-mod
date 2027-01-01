package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.SkyblockItems;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What one run, one dragon or one Frozen Corpse gave, from common to rare, with real icons. Only the one that just ended. */
public final class Loot {
    /** rank: 0 common .. 5 mythic. more = gets the slightly bigger effect. */
    public record Entry(String name, int count, String id, int rank, int color, boolean more, Special special) {
        public ItemStack icon() { return id == null ? SkyblockItems.stack(data(), "?") : SkyblockItems.stack(data(), id); }
    }

    /** Stands where the best thing of a dragon or a corpse is, until it opens. It tells nothing about it. */
    static final Entry MYSTERY = new Entry("???", 1, null, 0, 0xFFFFFF, true, null);
    /** What the MYSTERY in this list is, or null: then a cutscene shows it. */
    Entry secret;
    private static final int[] COLORS = {0xFFFFFF, 0x55FF55, 0x5B7BFF, 0xC64BFF, 0xFFAA00, 0xFF55FF};
    private static final List<String> RANKS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");
    private static ForgeData data;
    private static final java.util.Set<String> DRAGON = new java.util.LinkedHashSet<>(), CORPSE = new java.util.LinkedHashSet<>(); // the ids of all things a dragon or a corpse can give

    public final List<Entry> entries = new ArrayList<>();
    public final EnumSet<Special> specials = EnumSet.noneOf(Special.class);
    /** The special drops whose cutscene the player wants to see. In an example all of them. */
    public final EnumSet<Special> play = EnumSet.noneOf(Special.class);
    /** An example from the menu or the command, not a real run. */
    public boolean test;
    /** From the Dragon's Nest, not from the Crystal Nucleus. */
    boolean dragon;
    /** From a Frozen Corpse of this type: LAPIS, TUNGSTEN, UMBER, VANGUARD, or "" when that is not known. Else null. */
    String corpse;
    /** A Scatha pet: this loot is only that one thing, and it has its own card. */
    ScathaPet pet;
    /** Called once when all of it has been on the screen, or never will be. */
    Runnable whenShown;
    /** The other drops of this run have already been on the screen: the cutscene comes at once. */
    boolean known;

    static ForgeData data() {
        if (data != null) return data;
        ForgeData d = new ForgeData();
        for (String f : new String[]{"nucleus_items", "scatha_items", "dragon_items", "corpse_items"}) try (Reader r = new InputStreamReader(Loot.class.getResourceAsStream("/assets/sadecebar_drills/" + f + ".json"), StandardCharsets.UTF_8)) {
            var o = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
            ForgeData.readItems(o, d);
            if (f.startsWith("dragon") || f.startsWith("corpse")) (f.startsWith("dragon") ? DRAGON : CORPSE).addAll(o.getAsJsonObject("items").keySet());
        } catch (Throwable t) { System.err.println("[sadecebar_drills] " + f + " failed to load: " + t); }
        return data = d;
    }

    static boolean dragonGives(String id) { data(); return DRAGON.contains(id); }
    /** The names above the loot of a dragon, in small letters. The pet is not in it: it has a level in front. */
    static Map<String, String> dragonNames() {
        data();
        Map<String, String> m = new java.util.HashMap<>();
        for (String id : DRAGON) if (!id.startsWith(DragonReader.PET)) m.put(ForgeData.strip(data().item(id).name).trim().toLowerCase(Locale.ROOT), id);
        m.put("enchanted book (power vii)", "POWER;7");
        m.put("end rune", "DRAGON_RUNE;1");
        return m;
    }

    /** the real item of an id, for example a pet: MOLE;4 */
    public static ItemStack stack(String id) { return SkyblockItems.stack(data(), id); }

    /** The items that are drawn as a head: their picture has to be asked for before it is needed. */
    static List<String> heads(int from) { List<String> l = new ArrayList<>(); for (Map.Entry<String, ForgeData.ItemInfo> e : data().items.entrySet()) if (!e.getValue().skull.isEmpty() && (DRAGON.contains(e.getKey()) ? 1 : CORPSE.contains(e.getKey()) ? 2 : 0) == from) l.add(e.getKey()); return l; }

    static boolean corpseGives(String id) { data(); return CORPSE.contains(id); }
    /** The id of a thing in the loot of a corpse, or null. */
    static String corpseId(String name) { String id = idOf(LootReader.name(name)); return id != null && corpseGives(id) ? id : null; }
    /** The names of all things a corpse can give, in small letters. */
    static List<String> corpseNames() { data(); List<String> l = new ArrayList<>(); for (String id : CORPSE) l.add(id.equals("ICE_COLD;1") ? "ice cold i" : LootReader.name(ForgeData.strip(data().item(id).name)).toLowerCase(Locale.ROOT)); return l; }

    /** What a Frozen Corpse gave. more = ids of drops that became known in another way. */
    static Loot corpse(String type, List<LootReader.Item> items, List<String> more) {
        Loot l = new Loot();
        l.corpse = type;
        for (LootReader.Item i : items) l.add(i.name(), i.count());
        for (String id : more) if (!l.has(id)) l.addId(id, 1);
        l.sort();
        return l;
    }
    boolean has(String id) { for (Entry e : entries) if (id.equals(e.id())) return true; return false; }
    void addId(String id) { addId(id, 1); sort(); }
    Loot copy() { Loot l = new Loot(); l.corpse = corpse; l.dragon = dragon; l.test = test; l.entries.addAll(entries); l.specials.addAll(specials); l.play.addAll(play); return l; }

    public static Loot of(List<LootReader.Item> items) {
        Loot l = new Loot();
        for (LootReader.Item i : items) l.add(i.name(), i.count());
        l.sort();
        return l;
    }

    /** The other things of the worm are nothing new, so only the pet is in it. */
    static Loot scatha(ScathaPet pet, boolean scene) {
        Loot l = new Loot();
        l.pet = pet;
        l.known = true; // nothing is shown before it
        l.entries.add(new Entry("Scatha Pet", 1, pet.id(), pet.rank, COLORS[pet.rank], true, null));
        if (scene) l.play.add(Special.SCATHA);
        return l;
    }
    /** What the player has beaten the Scatha with, can be empty. */
    public net.minecraft.world.item.ItemStack tool() { return pet == null ? net.minecraft.world.item.ItemStack.EMPTY : pet.tool; }

    /** What a dragon gave: id and amount. */
    static Loot dragon(Map<String, Integer> things) {
        Loot l = new Loot();
        l.dragon = true;
        l.addAll(things);
        return l;
    }
    void addAll(Map<String, Integer> things) {
        for (Map.Entry<String, Integer> t : things.entrySet()) {
            Special s = null;
            for (Special x : Special.DRAGON) if (x.id.equals(t.getKey())) s = x;
            if (s != null) add(s); else addId(t.getKey(), t.getValue());
        }
        sort();
    }
    private void addId(String id, int count) {
        Special s = corpse == null ? null : Special.ofCorpse(id);
        if (s != null) { add(s); return; }
        ForgeData.ItemInfo info = data().item(id);
        String name = info == null ? id : ForgeData.strip(info.name).replaceAll("^\\W+", "").trim();
        int rank = crystal(id) ? 3 : rank(info, name);
        boolean more = corpse != null ? rank >= 3 : !id.endsWith("_FRAGMENT") && !id.endsWith("ENDER_PEARL") && !id.equals("ESSENCE_DRAGON") && !id.contains("_DRAGON_");
        entries.add(new Entry(name, count, id, rank, color(id, rank), more, null));
    }
    /** Most things have the color of their rarity. */
    private int color(String id, int rank) { return CorpseDrops.DYE.equals(id) ? 0x09D8EB : crystal(id) ? 0xFF5555 : COLORS[rank]; }
    /** The crystals of a corpse are "special", about as good as epic. */
    private boolean crystal(String id) { return corpse != null && id != null && id.endsWith("_CRYSTAL"); }
    /** More of the same became known. true = something changed */
    boolean updateCounts(Map<String, Integer> things) {
        boolean any = false;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int n = e.special() != null || e.id() == null ? 0 : things.getOrDefault(e.id(), 0);
            if (n > e.count()) { entries.set(i, new Entry(e.name(), n, e.id(), e.rank(), e.color(), e.more(), null)); any = true; }
        }
        return any;
    }

    /** One of the drops with a cutscene. */
    void add(Special s) {
        for (Entry e : entries) if (e.special() == s) return;
        specials.add(s);
        if (NucleusConfig.I.wants(s)) play.add(s);
        entries.add(new Entry(s.title, 1, s.id, s == Special.DRAGON_EPIC ? 3 : 4, s.color, true, s));
    }

    /** The same item twice becomes one with both amounts. */
    void add(String text, int count) {
        String name = LootReader.name(text);
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.name().equalsIgnoreCase(name)) { entries.set(i, new Entry(e.name(), e.count() + count, e.id(), e.rank(), e.color(), e.more(), e.special())); return; }
        }
        Special s = corpse != null ? Special.ofCorpse(idOf(name)) : Special.of(name);
        String id = s != null ? s.id : idOf(name);
        ForgeData.ItemInfo info = id == null ? null : data().item(id);
        int rank = s != null ? 4 : crystal(id) ? 3 : rank(info, name);
        if (s != null) { specials.add(s); if (NucleusConfig.I.wants(s)) play.add(s); }
        boolean more = s != null || corpse != null && rank >= 3 || name.startsWith("Flawless ") || name.equals("Divan Fragment") || name.startsWith("Pickonimbus");
        entries.add(new Entry(name, count, id, rank, s != null ? s.color : color(id, rank), more, s));
    }

    /** Without the drops that get a cutscene: what may be seen before it. Nothing in it tells that something is missing. */
    Loot before() {
        if (play.isEmpty()) return this;
        Loot l = new Loot();
        l.test = test; l.dragon = dragon; l.corpse = corpse;
        for (Entry e : entries) if (e.special() == null || !play.contains(e.special())) { l.entries.add(e); if (e.special() != null) l.specials.add(e.special()); }
        return l;
    }

    /** Its best thing, or null when there is nothing to be excited about. */
    Entry best() { return dragon ? DragonOrder.best(this) : corpse != null ? CorpseOrder.best(this) : null; }
    /** 0 small, 1 bigger, 2 biggest */
    int effect(Entry e) { return corpse != null ? CorpseOrder.effect(e) : DragonOrder.effect(e.name()); }

    /** The loot of a dragon or a corpse with its best thing behind the "???". The list looks the same whatever is in there. Without anything good it stays as it is. */
    Loot veiled() {
        Entry b = best();
        if (b == null) return before();
        Loot l = new Loot();
        l.test = test; l.dragon = dragon; l.corpse = corpse;
        for (Entry e : entries) if (e != b && (e.special() == null || !play.contains(e.special()))) l.entries.add(e);
        l.entries.add(MYSTERY);
        l.secret = b.special() != null && play.contains(b.special()) ? null : b;
        return l;
    }
    boolean mystery() { return entries.contains(MYSTERY); }

    /** The same run with one more special drop that became known when the others had been shown. */
    Loot with(Special s) {
        Loot l = new Loot();
        l.known = true; l.dragon = dragon;
        l.entries.addAll(entries);
        l.specials.addAll(specials);
        l.add(s);
        l.sort();
        return l;
    }

    void sort() { entries.sort(Comparator.comparingInt((Entry e) -> (e.special() != null ? 100 + e.special().ordinal() : e.id() != null && CorpseDrops.RARE.contains(e.id()) ? 90 - CorpseDrops.RARE.indexOf(e.id()) : 0) + (e.more() ? 20 : 0) + e.rank())); }

    static String idOf(String name) {
        if (name.startsWith("Enchanted Book")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\((.+) ([IVX]+)\\)").matcher(name);
            int level = m.find() ? List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").indexOf(m.group(2)) + 1 : 0;
            String id = level == 0 ? "" : m.group(1).toUpperCase(Locale.ROOT).replace(' ', '_') + ";" + level;
            return data().item(id) != null ? id : "FORTUNE;4";
        }
        String id = data().idForName(name);
        return id != null ? id : ForgeData.current.idForName(name);
    }

    private static int rank(ForgeData.ItemInfo info, String name) {
        if (name.startsWith("Enchanted Book")) return 2;
        if (name.endsWith(" Essence")) return 1;
        if (info != null) for (String l : info.lore) for (String w : ForgeData.strip(l).split(" ")) { int k = RANKS.indexOf(w); if (k >= 0) return k; }
        return 0;
    }

    /** The same for a dragon: a good fight. */
    public static Loot sampleDragon(Special... with) {
        return sampleDragon(with.length == 0 ? "STRONG_DRAGON_CHESTPLATE" : null, with);
    }
    static Loot sampleSword() { return sampleDragon("ASPECT_OF_THE_DRAGON"); }
    private static Loot sampleDragon(String best, Special... with) {
        Map<String, Integer> m = new java.util.HashMap<>(Map.of("STRONG_FRAGMENT", 14, "ESSENCE_DRAGON", 10, "ENDER_PEARL", 23, "ENCHANTED_ENDER_PEARL", 5));
        if (best != null) m.put(best, 1);
        Loot l = dragon(m);
        for (Special s : with) { l.add(s); l.play.add(s); }
        l.sort();
        return l;
    }

    /** For the test command: a run like the ones the player really had. */
    public static Loot sample(Special... with) {
        for (Special s : with) if (s.dragon()) return sampleDragon(with);
        Loot l = new Loot();
        String gems = "Amber Amethyst Jade Jasper Ruby Sapphire Topaz";
        int[] flawed = {30, 6, 18, 6, 58, 18, 24};
        l.add("Divan Fragment", 1); l.add("Pickonimbus 2000", 2); l.add("Bob-omb", 20);
        for (String g : gems.split(" ")) l.add("Fine " + g + " Gemstone", 1);
        for (int i = 0; i < 7; i++) l.add("Flawed " + gems.split(" ")[i] + " Gemstone", flawed[i]);
        for (Special s : with) { l.add(s.title, 1); l.play.add(s); }
        l.sort();
        return l;
    }
}
