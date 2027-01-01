package dev.sadecebar.drills.acc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sadecebar.drills.forge.ForgeData;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Every accessory with its line, its next tier and its recipe. The numbers come from the NotEnoughUpdates-REPO, see {@link AccImport}; what is not in there is in acc_rules.json. */
public final class AccData {
    private static final String FOLDER = "/assets/sadecebar_drills/";
    private static final Pattern POWER = Pattern.compile("Accessory Power: \\+([\\d,]+)");

    public enum Rarity {
        COMMON, UNCOMMON, RARE, EPIC, LEGENDARY, MYTHIC, SPECIAL;
        /** One step higher, like with a Recombobulator. */
        Rarity up() { return this == SPECIAL || this == MYTHIC ? this : values()[ordinal() + 1]; }
        /** Out of a line like "UNCOMMON DUNGEON ACCESSORY", or null. */
        static Rarity of(String line) {
            if (line.contains("SPECIAL")) return SPECIAL;
            for (Rarity r : new Rarity[]{UNCOMMON, COMMON, RARE, EPIC, LEGENDARY, MYTHIC}) if (line.contains(r.name())) return r;
            return null;
        }
    }

    /** type: crafting or forge */
    public record Recipe(String type, Map<String, Integer> in, long seconds) {}

    public static final class Acc {
        public final String id, name;
        public final Rarity rarity;
        /** Its Accessory Power without a Recombobulator. */
        public final int power;
        /** Like "Sugar Cane V", or empty when the data has none. */
        public final String need;
        public final List<Recipe> recipes;
        /** The next tier, or null. */
        public Acc next;
        /** All with the same line are the same accessory in another tier or color. */
        public String line;
        public int tier;
        Acc(String id, String name, Rarity rarity, int power, String need, List<Recipe> recipes) { this.id = id; this.name = name; this.rarity = rarity; this.power = power; this.need = need; this.recipes = recipes; }
        @Override public String toString() { return id; }
    }

    /** What the repo does not know. */
    public static final class Rules {
        final List<String> stages = new ArrayList<>();
        final Map<Rarity, Integer> power = new HashMap<>();
        final Map<String, List<String>> same = new LinkedHashMap<>();
        final Set<String> confirmed = new HashSet<>(), noRecomb = new HashSet<>();
        /** In which of the Collections menus a collection is. */
        final Map<String, String> category = new HashMap<>();
        String category(String collection) { return category.get(collection); }
        int bits;
        static Rules read(Reader in) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            Rules r = new Rules();
            for (JsonElement e : o.getAsJsonArray("stages")) r.stages.add(e.getAsString());
            o.getAsJsonObject("power").entrySet().forEach(e -> r.power.put(Rarity.valueOf(e.getKey()), e.getValue().getAsInt()));
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("sameThing").entrySet()) { List<String> l = new ArrayList<>(); e.getValue().getAsJsonArray().forEach(x -> l.add(x.getAsString())); r.same.put(e.getKey(), l); }
            o.getAsJsonArray("confirmedLines").forEach(e -> r.confirmed.add(e.getAsString()));
            o.getAsJsonArray("noRecomb").forEach(e -> r.noRecomb.add(e.getAsString()));
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("collections").entrySet()) e.getValue().getAsJsonArray().forEach(x -> r.category.put(x.getAsString(), e.getKey()));
            r.bits = o.get("enrichmentBits").getAsInt();
            return r;
        }
    }

    public static volatile AccData current;

    public final Rules rules;
    public final Map<String, Acc> all = new TreeMap<>();
    /** Pictures and texts, also of the things that are needed for the recipes. */
    public final ForgeData items = new ForgeData();
    /** Tiers that are only known out of a recipe: "A>B". Those the player did not confirm yet are not used. */
    public final List<String> byRecipe = new ArrayList<>(), unconfirmed = new ArrayList<>();
    private final Map<String, Acc> byName = new HashMap<>();
    /** What an NPC sells, by the id of the accessory. */
    public final Map<String, AccShops.Offer> offers = new TreeMap<>();
    public String date = "", commit = "";

    private AccData(Rules rules) { this.rules = rules; }

    public Acc get(String id) { return id == null ? null : all.get(id); }
    public Acc named(String name) { return byName.get(key(name)); }
    /** What it costs at an NPC, or null when it is made or found another way. Of one that comes in several colors the cheapest. */
    public AccShops.Offer offer(Acc a) {
        if (a == null || !a.recipes.isEmpty()) return null;
        if (!a.line.startsWith("=")) return offers.get(a.id);
        AccShops.Offer best = null;
        for (Acc x : all.values()) {
            AccShops.Offer o = x.line.equals(a.line) ? offers.get(x.id) : null;
            if (o != null && o.in().size() == 1 && (best == null || o.in().values().iterator().next() < best.in().values().iterator().next())) best = o;
        }
        return best;
    }
    /** Works for names the data does not have as well: those are a line of their own. */
    public String lineOf(String name) {
        for (String same : rules.same.keySet()) if (key(same).equals(key(name))) return "=" + same;
        Acc a = named(name);
        return a != null ? a.line : "?" + key(name);
    }
    static String key(String name) { return ForgeData.strip(name).replaceAll("[^A-Za-z0-9' ]", "").replaceAll(" +", " ").trim().toLowerCase(Locale.ROOT); }

    /** The power of this accessory, one rarity higher when it is recombobulated. */
    public int power(Acc a, boolean recomb) { return recomb && a.rarity != null ? raised(a.power, a.rarity) : a.power; }
    /** Some have more than the others of their rarity (Hegemony Artifact: twice as much), and keep that. */
    int raised(int power, Rarity r) {
        int now = rules.power.get(r), then = rules.power.get(r.up());
        return now > 0 && power > now && power % now == 0 ? power / now * then : power + then - now;
    }

    public static AccData parse(Reader in, Rules rules) {
        JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
        RecipeFixes.accessories(root);
        RecipeFixes.tiers(root);
        shops(root);
        AccData d = new AccData(rules);
        d.date = root.has("date") ? root.get("date").getAsString() : "";
        d.commit = root.has("commit") ? root.get("commit").getAsString() : "";
        ForgeData.readItems(root, d.items);
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("items").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            if (o.has("part")) continue;
            ForgeData.ItemInfo i = d.items.item(e.getKey());
            Rarity r = i.lore.isEmpty() ? null : Rarity.of(ForgeData.strip(i.lore.getLast()));
            int power = r == null ? 0 : rules.power.get(r);
            for (String l : i.lore) { Matcher m = POWER.matcher(ForgeData.strip(l)); if (m.find()) power = Integer.parseInt(m.group(1).replace(",", "")); }
            List<Recipe> recipes = new ArrayList<>();
            if (o.has("r")) for (JsonElement x : o.getAsJsonArray("r")) {
                JsonObject q = x.getAsJsonObject();
                if (q.get("t").getAsString().equals("trade")) continue; // in data that was downloaded before 5.20.0: villagers of Stranded, nobody else has them
                Map<String, Integer> parts = new LinkedHashMap<>();
                q.getAsJsonObject("i").entrySet().forEach(p -> parts.put(p.getKey(), p.getValue().getAsInt()));
                recipes.add(new Recipe(q.get("t").getAsString(), Collections.unmodifiableMap(parts), q.has("d") ? q.get("d").getAsLong() : 0));
            }
            d.all.put(e.getKey(), new Acc(e.getKey(), i.plainName, r, power, o.has("q") ? o.get("q").getAsString() : "", recipes));
        }
        if (d.all.size() < 100) throw new IllegalStateException("only " + d.all.size() + " accessories in the data");
        d.connect(root.getAsJsonObject("next"));
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("shops").entrySet()) {
            if (!d.all.containsKey(e.getKey())) continue;
            JsonObject o = e.getValue().getAsJsonObject();
            Map<String, Long> cost = new LinkedHashMap<>();
            o.getAsJsonObject("i").entrySet().forEach(p -> cost.put(p.getKey(), p.getValue().getAsLong()));
            d.offers.put(e.getKey(), new AccShops.Offer(o.get("n").getAsString(), Collections.unmodifiableMap(cost), AccShops.NEEDS.getOrDefault(e.getKey(), "")));
        }
        return d;
    }

    /** Data that was downloaded before 5.22.0 has no shops: then those in the mod are used. What the repo never has comes on top. */
    private static void shops(JsonObject root) {
        if (!root.has("shops")) try (Reader r = open("acc_data.json")) {
            JsonObject own = JsonParser.parseReader(r).getAsJsonObject();
            root.add("shops", own.get("shops"));
            for (Map.Entry<String, JsonElement> e : own.getAsJsonObject("shops").entrySet()) for (String id : e.getValue().getAsJsonObject().getAsJsonObject("i").keySet())
                if (own.getAsJsonObject("items").has(id)) part(root, id, own.getAsJsonObject("items").getAsJsonObject(id));
        } catch (java.io.IOException e) { root.add("shops", new JsonObject()); }
        JsonObject shops = root.getAsJsonObject("shops");
        for (Map.Entry<String, JsonElement> e : AccShops.extra.entrySet()) if (!shops.has(e.getKey())) shops.add(e.getKey(), e.getValue());
        for (Map.Entry<String, JsonElement> e : AccShops.extraItems.entrySet()) part(root, e.getKey(), e.getValue().getAsJsonObject());
    }
    private static void part(JsonObject root, String id, JsonObject item) {
        JsonObject items = root.getAsJsonObject("items");
        if (items.has(id)) return;
        JsonObject o = item.deepCopy();
        o.addProperty("part", 1);
        items.add(id, o);
    }

    private String same(String id) { for (Map.Entry<String, List<String>> e : rules.same.entrySet()) for (String p : e.getValue()) if (id.startsWith(p)) return e.getKey(); return null; }

    private void connect(JsonObject table) {
        Set<Acc> reached = new HashSet<>();
        for (Map.Entry<String, JsonElement> e : table.entrySet()) {
            Acc a = all.get(e.getKey()), b = all.get(e.getValue().getAsString());
            if (a == null || b == null || a == b || same(a.id) != null) continue; // colors of one thing are no tiers
            a.next = b;
            reached.add(b);
        }
        // the table does not have all: what needs A is the next tier of A
        List<Acc[]> found = new ArrayList<>();
        for (Acc b : all.values()) if (!reached.contains(b)) for (Recipe r : b.recipes) for (String id : r.in.keySet()) {
            Acc a = all.get(id);
            if (a != null && a != b && a.next == null && !table.has(a.id) && same(a.id) == null) found.add(new Acc[]{a, b});
        }
        for (Acc[] p : found) {
            String s = p[0].id + ">" + p[1].id;
            byRecipe.add(s);
            if (!rules.confirmed.contains(s)) { unconfirmed.add(s); continue; }
            p[0].next = p[1];
            reached.add(p[1]);
        }
        for (Acc a : all.values()) {
            String same = same(a.id);
            if (same != null) a.line = "=" + same;
            else if (!reached.contains(a)) { int t = 0; for (Acc x = a; x != null && x.line == null; x = x.next) { x.line = a.id; x.tier = t++; } }
        }
        // two that can be changed into each other (Dante's Talisman and Ring) are the same thing, not two tiers
        for (Acc a : all.values()) for (Acc x = a; x != null && x.line == null; ) { x.line = a.id; Acc n = x.next; x.next = null; x = n; }
        for (Acc a : all.values()) byName.putIfAbsent(key(a.name), a);
        for (Acc a : all.values()) if (a.line.startsWith("=")) byName.putIfAbsent(key(a.line), a);
        if (!unconfirmed.isEmpty()) System.out.println("[sadecebar_drills] accessory tiers out of recipes that nobody checked yet, not used: " + unconfirmed);
    }

    /** The copy in the mod, or the downloaded one when that is newer. Not on the game thread. */
    public static void load(Path downloaded) {
        AccData best = null;
        try {
            Rules rules = rules();
            try (Reader r = open("acc_data.json")) { best = parse(r, rules); }
            if (downloaded != null && Files.exists(downloaded)) try (Reader r = Files.newBufferedReader(downloaded, StandardCharsets.UTF_8)) {
                AccData d = parse(r, rules);
                if (d.date.compareTo(best.date) >= 0) best = d;
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] accessory data problem: " + t); }
        if (best != null) current = best;
    }
    static Rules rules() throws java.io.IOException { try (Reader r = open("acc_rules.json")) { return Rules.read(r); } }
    static Reader open(String name) { return new InputStreamReader(AccData.class.getResourceAsStream(FOLDER + name), StandardCharsets.UTF_8); }
}
