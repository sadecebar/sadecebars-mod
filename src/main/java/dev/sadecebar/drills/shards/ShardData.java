package dev.sadecebar.drills.shards;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sadecebar.drills.forge.ForgeData;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * All attribute shards, their fusions and how fast they can be hunted. Nothing is hardcoded here: fusions and
 * rates come from SkyShards (MIT, Copyright (c) 2026 Campion), items and level tables from the
 * NotEnoughUpdates-REPO (MIT, Copyright (c) 2020 Moulberry), see {@link ShardImport}.
 */
public final class ShardData {
    public static final String BUNDLED = "/assets/sadecebar_drills/shard_data.json";

    public enum Rarity {
        COMMON, UNCOMMON, RARE, EPIC, LEGENDARY;
        public static Rarity of(String s) {
            try { return valueOf(s.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return COMMON; }
        }
    }

    public static final class Shard {
        /** Place in {@link #shards}; the solver works with these numbers. */
        public int index;
        /** id: "R73", name: "Hideyho", attribute: "Elusive Fortune", item: the item in the NotEnoughUpdates data, bazaar: "SHARD_HIDEYHO" */
        public String id, name, attribute, item, bazaar, family, type;
        public Rarity rarity;
        public int fuse, hunting;
        /** Shards per hour before Hunting Fortune, 0 = cannot be hunted. */
        public double rate;
        /** False when SkyShards does not know this shard yet: there are no fusions for it, and none are made up. */
        public boolean fusionData, noFortune, woodenBait, blackHole, blackHoleSpeed, syphon = true;
        public List<String> howToHunt = new ArrayList<>();
    }

    /** amount: how many come out of one fusion. reptile: the Crocodile attribute can double it. */
    public record Recipe(int a, int b, int amount, boolean reptile) {
        /** Same shards in any order, same result. */
        public boolean same(Recipe r) {
            return r != null && amount == r.amount && reptile == r.reptile && (a == r.a && b == r.b || a == r.b && b == r.a);
        }
    }

    public final List<Shard> shards = new ArrayList<>();
    /** By the index of the shard that comes out. */
    public Recipe[][] recipes = {};
    /** Shards needed for each level 1 to 10. */
    public final Map<Rarity, int[]> levels = new HashMap<>();
    /** Pictures and lore, by item name. */
    public final ForgeData items = new ForgeData();
    private final Map<String, Shard> byId = new HashMap<>(), byName = new HashMap<>(), byItem = new HashMap<>();
    private final java.util.Set<String> attributes = new java.util.HashSet<>();
    public String commit = "", neuCommit = "", date = "";
    public int recipeCount;

    /** The data in use, or null until it was read. Swapped as a whole. */
    public static volatile ShardData current;

    public Shard get(String id) { return byId.get(id); }
    /** Exact name, with or without the word "Shard" at the end. */
    public Shard byName(String name) {
        String n = ForgeData.strip(name).trim().toLowerCase(Locale.ROOT);
        Shard s = byName.get(n);
        return s != null || !n.endsWith(" shard") ? s : byName.get(n.substring(0, n.length() - 6));
    }
    public boolean isAttribute(String name) { return attributes.contains(name); }
    public Shard byItem(String item) { return byItem.get(item); }

    /** Shards needed from level 0 to this level. */
    public int total(Rarity r, int level) {
        int n = 0;
        int[] l = levels.get(r);
        for (int i = 0; l != null && i < level && i < l.length; i++) n += l[i];
        return n;
    }

    public static ShardData parse(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        ShardData d = new ShardData();
        d.commit = str(root, "commit");
        d.neuCommit = str(root, "neuCommit");
        d.date = str(root, "date");
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("levels").entrySet()) {
            JsonArray a = e.getValue().getAsJsonArray();
            int[] l = new int[a.size()];
            for (int i = 0; i < l.length; i++) l[i] = a.get(i).getAsInt();
            d.levels.put(Rarity.of(e.getKey()), l);
        }
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("shards").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            Shard s = new Shard();
            s.index = d.shards.size();
            s.id = e.getKey();
            s.name = str(o, "n"); s.attribute = str(o, "a"); s.item = str(o, "i"); s.bazaar = str(o, "b"); s.family = str(o, "f"); s.type = str(o, "t");
            s.rarity = Rarity.of(str(o, "r"));
            s.fuse = o.get("u").getAsInt();
            s.hunting = o.has("q") ? o.get("q").getAsInt() : 0;
            s.rate = o.has("p") ? o.get("p").getAsDouble() : 0;
            s.fusionData = !o.has("x");
            String flags = str(o, "s");
            s.noFortune = flags.contains("n"); s.woodenBait = flags.contains("w"); s.blackHole = flags.contains("b"); s.blackHoleSpeed = flags.contains("B");
            s.blackHole |= s.blackHoleSpeed;
            s.syphon = !flags.contains("-");
            if (o.has("h")) for (JsonElement h : o.getAsJsonArray("h")) s.howToHunt.add(h.getAsString());
            d.shards.add(s);
            d.byId.put(s.id, s);
            d.attributes.add(s.attribute);
            d.byName.putIfAbsent(s.name.toLowerCase(Locale.ROOT), s);
            if (!s.item.isEmpty()) d.byItem.put(s.item, s);
        }
        d.recipes = new Recipe[d.shards.size()][];
        java.util.Arrays.fill(d.recipes, new Recipe[0]);
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("recipes").entrySet()) {
            Shard out = d.byId.get(e.getKey());
            if (out == null) continue;
            List<Recipe> l = new ArrayList<>();
            for (Map.Entry<String, JsonElement> n : e.getValue().getAsJsonObject().entrySet()) {
                int amount = Integer.parseInt(n.getKey());
                String[] in = n.getValue().getAsString().split(" ");
                for (int i = 0; i + 1 < in.length; i += 2) {
                    Shard a = d.byId.get(in[i]), b = d.byId.get(in[i + 1]);
                    if (a == null || b == null) throw new IllegalStateException("unknown shard in a fusion of " + out.id);
                    l.add(new Recipe(a.index, b.index, amount, a.family.contains("Reptile") || b.family.contains("Reptile")));
                }
            }
            d.recipes[out.index] = l.toArray(new Recipe[0]);
            d.recipeCount += l.size();
        }
        if (root.has("items")) ForgeData.readItems(root, d.items);
        if (d.recipeCount == 0 || d.levels.size() < Rarity.values().length) throw new IllegalStateException("shard data is not complete");
        return d;
    }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }

    /** Uses the bundled copy, or the downloaded one when that is newer. Slow, not for the game thread. */
    public static void load(Path downloaded) {
        ShardData best = null;
        try (InputStream in = ShardData.class.getResourceAsStream(BUNDLED)) {
            if (in != null) best = parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Throwable t) { System.err.println("[sadecebar_drills] bundled shard data failed to load: " + t); }
        try {
            if (downloaded != null && Files.exists(downloaded)) {
                try (Reader r = Files.newBufferedReader(downloaded, StandardCharsets.UTF_8)) {
                    ShardData d = parse(r);
                    if (best == null || d.date.compareTo(best.date) >= 0) best = d;
                }
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] downloaded shard data ignored: " + t); }
        if (best != null) current = best;
    }
}
