package dev.sadecebar.drills.acc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.RepoImport;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Turns the item files of the NotEnoughUpdates-REPO (MIT) into the one small file with every accessory, its recipe and its next tier. */
public final class AccImport {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final String[] GRID = {"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"};

    private AccImport() {}

    public static String build(Map<String, String> files, RepoImport.Latest v) throws IOException {
        JsonObject table;
        try { table = JsonParser.parseString(files.get(RepoImport.MISC)).getAsJsonObject().getAsJsonObject("talisman_upgrades"); }
        catch (RuntimeException e) { throw new IOException("no table of accessory tiers, keeping the old data"); }
        TreeSet<String> listed = new TreeSet<>();
        for (Map.Entry<String, JsonElement> e : table.entrySet()) { listed.add(e.getKey()); for (JsonElement x : e.getValue().getAsJsonArray()) listed.add(x.getAsString()); }
        Map<String, JsonObject> all = new TreeMap<>();
        for (Map.Entry<String, String> f : files.entrySet()) {
            if (f.getKey().contains("/") || !listed.contains(f.getKey()) && !f.getValue().contains("ACCESSORY")) continue;
            try {
                JsonObject o = JsonParser.parseString(f.getValue()).getAsJsonObject();
                if (listed.contains(f.getKey()) || accessory(o)) all.put(f.getKey(), o);
            } catch (RuntimeException broken) { System.err.println("[sadecebar_drills] skipped an accessory: " + f.getKey()); }
        }
        if (all.size() < 100) throw new IOException("only " + all.size() + " accessories found, keeping the old data");
        JsonObject items = new JsonObject();
        TreeSet<String> parts = new TreeSet<>();
        for (Map.Entry<String, JsonObject> e : all.entrySet()) {
            JsonObject o = e.getValue(), s = RepoImport.slim(o);
            JsonArray recipes = recipes(o);
            for (JsonElement r : recipes) parts.addAll(r.getAsJsonObject().getAsJsonObject("i").keySet());
            if (!recipes.isEmpty()) s.add("r", recipes);
            String need = o.has("crafttext") ? ForgeData.strip(o.get("crafttext").getAsString()).replaceFirst("^Requires: ", "").trim() : "";
            if (!need.isEmpty()) s.addProperty("q", need);
            if (o.has("slayer_req")) s.addProperty("z", o.get("slayer_req").getAsString());
            items.add(e.getKey(), s);
        }
        JsonObject shops = shops(files, all.keySet());
        for (Map.Entry<String, JsonElement> s : shops.entrySet()) parts.addAll(s.getValue().getAsJsonObject().getAsJsonObject("i").keySet());
        for (String id : parts) {
            if (items.has(id) || files.get(id) == null) continue; // coins, or an item the repo does not have
            try { JsonObject s = RepoImport.slim(JsonParser.parseString(files.get(id)).getAsJsonObject()); s.remove("l"); s.addProperty("part", 1); items.add(id, s); } catch (RuntimeException broken) { /* the row still shows, by id */ }
        }
        JsonObject next = new JsonObject();
        for (Map.Entry<String, JsonElement> e : table.entrySet()) if (all.containsKey(e.getKey()) && !e.getValue().getAsJsonArray().isEmpty()) next.add(e.getKey(), e.getValue().getAsJsonArray().get(0));
        JsonObject root = new JsonObject();
        root.addProperty("source", "https://github.com/" + RepoImport.REPO);
        root.addProperty("license", RepoImport.CREDIT);
        root.addProperty("commit", v.sha());
        root.addProperty("date", v.date());
        root.add("next", next);
        root.add("shops", shops);
        root.add("items", items);
        return GSON.toJson(root);
    }

    /** Accessory -> who sells it and for what. The repo has this in the files of the NPCs. */
    private static JsonObject shops(Map<String, String> files, java.util.Set<String> accessories) {
        TreeMap<String, JsonObject> found = new TreeMap<>();
        for (String file : new TreeSet<>(files.keySet())) {
            if (file.contains("/") || !files.get(file).contains("\"npc_shop\"")) continue;
            try {
                JsonObject o = JsonParser.parseString(files.get(file)).getAsJsonObject();
                String npc = ForgeData.strip(o.get("displayname").getAsString()).replaceFirst(" \\((?:Rift )?NPC\\)$", "").trim();
                for (JsonElement e : o.getAsJsonArray("recipes")) {
                    JsonObject r = e.getAsJsonObject();
                    if (!r.has("type") || !r.get("type").getAsString().equals("npc_shop")) continue;
                    String made = r.get("result").getAsString().split(":")[0];
                    if (!accessories.contains(made)) continue;
                    TreeMap<String, Integer> in = new TreeMap<>();
                    for (JsonElement c : r.getAsJsonArray("cost")) put(in, c.getAsString());
                    if (in.isEmpty()) continue;
                    JsonObject x = new JsonObject(), i = new JsonObject();
                    in.forEach(i::addProperty);
                    x.addProperty("n", npc.equals("Bingo") ? "Bingo Shop" : npc);
                    x.add("i", i);
                    found.putIfAbsent(made, x);
                }
            } catch (RuntimeException broken) { System.err.println("[sadecebar_drills] skipped a shop: " + file); }
        }
        JsonObject out = new JsonObject();
        found.forEach(out::add);
        return out;
    }

    private static boolean accessory(JsonObject o) {
        JsonArray l = o.getAsJsonArray("lore");
        return l != null && !l.isEmpty() && l.get(l.size() - 1).getAsString().contains("ACCESSORY");
    }

    private static JsonArray recipes(JsonObject o) {
        JsonArray out = new JsonArray();
        if (o.has("recipe")) add(out, "crafting", o.getAsJsonObject("recipe"));
        if (o.has("recipes")) for (JsonElement e : o.getAsJsonArray("recipes")) {
            JsonObject r = e.getAsJsonObject();
            if (r.has("type")) add(out, r.get("type").getAsString(), r);
        }
        return out;
    }

    private static void add(JsonArray out, String type, JsonObject r) {
        TreeMap<String, Integer> in = new TreeMap<>();
        switch (type) {
            case "crafting" -> { for (String k : GRID) if (r.has(k)) put(in, r.get(k).getAsString()); }
            case "forge" -> { for (JsonElement i : r.getAsJsonArray("inputs")) put(in, i.getAsString()); }
            default -> { return; } // "trade" as well: those are the villagers of Stranded, another game mode
        }
        if (in.isEmpty()) return;
        JsonObject x = new JsonObject(), i = new JsonObject();
        in.forEach(i::addProperty);
        x.addProperty("t", type);
        x.add("i", i);
        if (type.equals("forge") && r.has("duration")) x.addProperty("d", r.get("duration").getAsLong());
        out.add(x);
    }

    private static void put(TreeMap<String, Integer> in, String s) {
        if (s.isBlank()) return;
        int c = s.lastIndexOf(':');
        in.merge(c < 0 ? s : s.substring(0, c), c < 0 ? 1 : (int) Math.round(Double.parseDouble(s.substring(c + 1))), Integer::sum);
    }
}
