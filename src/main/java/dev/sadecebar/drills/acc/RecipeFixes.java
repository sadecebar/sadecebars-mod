package dev.sadecebar.drills.acc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Recipes that Hypixel changed while the NotEnoughUpdates-REPO still has the old way, and wrong orders of tiers, checked against the wiki.
 * A correction only counts as long as the data has exactly the old recipe: as soon as the repo has a new one, that is used.
 * It works on the copy in the mod and on downloaded data alike, so an update cannot bring an old recipe back.
 */
public final class RecipeFixes {
    private static final String FILE = "/assets/sadecebar_drills/recipe_fixes.json";
    private static JsonObject fixes;

    private RecipeFixes() {}

    private static synchronized JsonObject fixes() {
        if (fixes != null) return fixes;
        JsonObject o = new JsonObject();
        try (Reader r = new InputStreamReader(RecipeFixes.class.getResourceAsStream(FILE), StandardCharsets.UTF_8)) {
            o = JsonParser.parseReader(r).getAsJsonObject();
        } catch (Throwable t) { System.err.println("[sadecebar_drills] recipe corrections not used: " + t); }
        return fixes = o;
    }

    /** root: the data of the accessories, before it is read. Returns how many recipes were corrected. */
    public static int accessories(JsonObject root) { return accessories(root, fixes()); }
    public static int accessories(JsonObject root, JsonObject fixes) {
        int n = 0;
        JsonObject items = root.getAsJsonObject("items");
        if (fixes.has("accessories")) for (Map.Entry<String, JsonElement> e : fixes.getAsJsonObject("accessories").entrySet()) {
            JsonObject f = e.getValue().getAsJsonObject(), o = items.getAsJsonObject(e.getKey());
            if (o == null) continue;
            if (f.has("r") && (o.has("r") ? o.get("r") : new JsonArray()).equals(f.get("old"))) { o.add("r", f.get("r").deepCopy()); n++; }
            if (f.has("q") && (o.has("q") ? o.get("q").getAsString() : "").equals(f.get("oldq").getAsString())) o.addProperty("q", f.get("q").getAsString());
        }
        if (n > 0) parts(items, fixes);
        return n;
    }

    /** The order of the tiers. A correction is used as a whole or not at all, "" stands for: nothing comes after it. */
    static int tiers(JsonObject root) { return tiers(root, fixes()); }
    public static int tiers(JsonObject root, JsonObject fixes) {
        int n = 0;
        JsonObject next = root.getAsJsonObject("next");
        if (fixes.has("next")) for (JsonElement e : fixes.getAsJsonArray("next")) {
            JsonObject old = e.getAsJsonObject().getAsJsonObject("old"), now = e.getAsJsonObject().getAsJsonObject("new");
            if (!old.keySet().stream().allMatch(k -> (next.has(k) ? next.get(k).getAsString() : "").equals(old.get(k).getAsString()))) continue;
            for (String k : now.keySet()) if (now.get(k).getAsString().isEmpty()) next.remove(k); else next.add(k, now.get(k));
            n++;
        }
        return n;
    }

    /** Name and picture of things the old recipes did not need. */
    private static void parts(JsonObject items, JsonObject fixes) {
        if (fixes.has("items")) for (Map.Entry<String, JsonElement> e : fixes.getAsJsonObject("items").entrySet()) {
            if (items.has(e.getKey())) continue;
            JsonObject o = e.getValue().getAsJsonObject().deepCopy();
            o.addProperty("part", 1); // not an accessory itself
            items.add(e.getKey(), o);
        }
    }
}
