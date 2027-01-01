package dev.sadecebar.drills.forge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * All forge recipes plus the items they use. Nothing is hardcoded here: the numbers come from the
 * NotEnoughUpdates-REPO (MIT, Copyright (c) 2020 Moulberry), see {@link RepoImport}.
 */
public final class ForgeData {
    public static final String COINS = "SKYBLOCK_COIN";
    public static final String BUNDLED = "/assets/sadecebar_drills/forge_data.json";

    public static final class Recipe {
        public final String output;
        public final double count;
        public final long seconds;
        public final Map<String, Double> inputs;
        Recipe(String output, double count, long seconds, Map<String, Double> inputs) {
            this.output = output; this.count = count; this.seconds = seconds; this.inputs = Collections.unmodifiableMap(inputs);
        }
    }

    public static final class ItemInfo {
        public String id, itemId, name, plainName, model, skull, petInfo;
        public int damage, color = -1;
        public boolean glint;
        public List<String> lore = new ArrayList<>();
    }

    public final Map<String, Recipe> recipes = new LinkedHashMap<>();
    public final Map<String, ItemInfo> items = new HashMap<>();
    private final Map<String, String> idByName = new HashMap<>();
    public String commit = "", date = "";

    /** The data in use. Swapped as a whole, so readers never see half of it. */
    public static volatile ForgeData current = new ForgeData();

    public ItemInfo item(String id) { return items.get(id); }

    public String plainName(String id) {
        if (COINS.equals(id)) return "Coins";
        ItemInfo i = items.get(id);
        return i == null ? id : i.plainName;
    }

    /** Only used where the game gives no id (sack chat messages, a few menu icons). Exact names only. */
    public String idForName(String name) { return idByName.get(normName(name)); }

    public static String strip(String s) { return s == null ? "" : s.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", ""); }

    static String normName(String s) {
        return strip(s).replaceAll("^\\[Lvl \\d+] ", "").replaceAll("[^A-Za-z0-9' \\-]", "").trim().toLowerCase(Locale.ROOT);
    }

    public static ForgeData parse(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        ForgeData d = new ForgeData();
        d.commit = str(root, "commit");
        d.date = str(root, "date");
        for (JsonElement e : root.getAsJsonArray("recipes")) {
            JsonObject o = e.getAsJsonObject();
            Map<String, Double> in = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> i : o.getAsJsonObject("i").entrySet()) in.put(i.getKey(), i.getValue().getAsDouble());
            Recipe r = new Recipe(str(o, "o"), o.get("c").getAsDouble(), o.get("d").getAsLong(), in);
            d.recipes.putIfAbsent(r.output, r);
        }
        readItems(root, d);
        if (d.recipes.isEmpty()) throw new IllegalStateException("no forge recipes in data");
        return d;
    }

    private static ForgeData icons;
    /** Pictures for items that are not forge items: the drop list and the menu. */
    static synchronized ForgeData icons() {
        if (icons != null) return icons;
        ForgeData d = new ForgeData();
        try (Reader r = new InputStreamReader(ForgeData.class.getResourceAsStream("/assets/sadecebar_drills/drop_icons.json"), StandardCharsets.UTF_8)) {
            readItems(JsonParser.parseReader(r).getAsJsonObject(), d);
        } catch (Throwable t) { System.err.println("[sadecebar_drills] drop icons failed to load: " + t); }
        return icons = d;
    }

    public static void readItems(JsonObject root, ForgeData d) {
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("items").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            ItemInfo i = new ItemInfo();
            i.id = e.getKey();
            i.itemId = str(o, "i");
            i.name = str(o, "n").replace("[Lvl {LVL}] ", "");
            i.plainName = strip(i.name);
            i.model = str(o, "m");
            i.skull = str(o, "s");
            i.petInfo = str(o, "p");
            i.damage = o.has("d") ? o.get("d").getAsInt() : 0;
            i.color = o.has("c") ? o.get("c").getAsInt() : -1;
            i.glint = o.has("g");
            JsonArray lore = o.getAsJsonArray("l");
            if (lore != null) for (JsonElement l : lore) i.lore.add(l.getAsString().replaceAll("\\{[A-Z0-9_]+}", "?")); // pet stats depend on the level
            d.items.put(i.id, i);
            d.idByName.putIfAbsent(normName(i.name), i.id);
        }
    }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }

    /** Uses the bundled copy, or the downloaded one when that is newer. Safe to call from any thread. */
    public static void load(Path downloaded) {
        ForgeData best = null;
        try (InputStream in = ForgeData.class.getResourceAsStream(BUNDLED)) {
            if (in != null) best = parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Throwable t) { System.err.println("[sadecebar_drills] bundled forge data failed to load: " + t); }
        try {
            if (downloaded != null && Files.exists(downloaded)) {
                try (Reader r = Files.newBufferedReader(downloaded, StandardCharsets.UTF_8)) {
                    ForgeData d = parse(r);
                    if (best == null || d.date.compareTo(best.date) >= 0) best = d;
                }
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] downloaded forge data ignored: " + t); }
        if (best != null) current = best;
    }
}
