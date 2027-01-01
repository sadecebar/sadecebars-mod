package dev.sadecebar.drills.shards;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.RepoImport;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the public files of SkyShards and the NotEnoughUpdates-REPO into the one file this mod uses. Plain GET
 * requests to GitHub, only when the player presses the button. Nothing about the player is sent.
 */
public final class ShardImport {
    public static final String REPO = "Campionnn/SkyShards";
    public static final String CREDIT = "SkyShards, MIT License, Copyright (c) 2026 Campion";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final String[] FILES = {"public/fusion-data.json", "public/rates.json", "src/desc.json", "src/constants/shards.ts"};
    private static final Pattern HUNTING = Pattern.compile("Requires Hunting Skill (\\d+)");

    private ShardImport() {}

    /** Must not run on the game thread. */
    public static String download(RepoImport.Latest sky, RepoImport.Latest neu, Consumer<String> status) throws IOException, InterruptedException {
        if (!sky.sha().matches("[0-9a-f]{40}")) throw new IOException("unexpected commit id");
        Map<String, String> files = new HashMap<>();
        for (int i = 0; i < FILES.length; i++) {
            status.accept("Reading fusions: " + (i + 1) + " of " + FILES.length);
            files.put(FILES[i], RepoImport.text("https://raw.githubusercontent.com/" + REPO + "/" + sky.sha() + "/" + FILES[i]));
        }
        return build(files, RepoImport.files(neu, status), sky, neu);
    }

    /** sky: path -> text, neu: internal name -> item json */
    static String build(Map<String, String> sky, Map<String, String> neu, RepoImport.Latest skyAt, RepoImport.Latest neuAt) throws IOException {
        JsonObject fusion = JsonParser.parseString(sky.get(FILES[0])).getAsJsonObject(), rates = JsonParser.parseString(sky.get(FILES[1])).getAsJsonObject(), desc = JsonParser.parseString(sky.get(FILES[2])).getAsJsonObject();
        String constants = sky.get(FILES[3]);
        Set<String> noFortune = ids(constants, "NO_FORTUNE_SHARDS"), bait = ids(constants, "WOODEN_BAIT_SHARDS");
        Map<String, Boolean> hole = new HashMap<>();
        Matcher h = Pattern.compile("([A-Z]\\d+): (true|false)").matcher(block(constants, "BLACK_HOLE_SHARD", '{', '}'));
        while (h.find()) hole.put(h.group(1), h.group(2).equals("true"));
        if (noFortune.isEmpty() || bait.isEmpty() || hole.isEmpty()) throw new IOException("the lists of special shards look different now, keeping the old data");

        JsonObject repo = JsonParser.parseString(neu.get(RepoImport.SHARDS)).getAsJsonObject();
        Set<String> notUsable = new HashSet<>();
        if (repo.has("unconsumable_attributes")) repo.getAsJsonArray("unconsumable_attributes").forEach(e -> notUsable.add(e.getAsString()));
        Map<String, JsonObject> known = new TreeMap<>();
        for (JsonElement e : repo.getAsJsonArray("attributes")) known.put(e.getAsJsonObject().get("shardId").getAsString(), e.getAsJsonObject());

        JsonObject shards = new JsonObject(), items = new JsonObject(), all = fusion.getAsJsonObject("shards");
        Set<String> order = new java.util.LinkedHashSet<>(all.keySet());
        order.addAll(known.keySet()); // shards SkyShards does not have yet come last
        for (String id : order) {
            JsonObject s = all.getAsJsonObject(id), n = known.get(id), o = new JsonObject(), about = desc.getAsJsonObject(id);
            String item = n == null ? "" : n.get("internalName").getAsString(), text = neu.get(item);
            String bazaar = s != null ? s.get("internal_id").getAsString() : n.get("bazaarName").getAsString();
            o.addProperty("n", s != null ? s.get("name").getAsString() : n.get("displayName").getAsString());
            o.addProperty("a", n != null ? n.get("abilityName").getAsString() : about != null ? about.get("title").getAsString() : "");
            o.addProperty("r", (s != null ? s.get("rarity") : n.get("rarity")).getAsString().toLowerCase(Locale.ROOT));
            o.addProperty("f", s != null ? s.get("family").getAsString() : families(n));
            o.addProperty("t", s != null ? s.get("type").getAsString() : n.get("alignment").getAsString());
            o.addProperty("u", s != null ? s.get("fuse_amount").getAsInt() : 0);
            o.addProperty("b", bazaar);
            if (!item.isEmpty()) o.addProperty("i", item);
            if (s == null) o.addProperty("x", 1);
            if (rates.has(id) && rates.get(id).getAsDouble() > 0) o.add("p", rates.get(id));
            String flags = (noFortune.contains(id) ? "n" : "") + (bait.contains(id) ? "w" : "") + (hole.containsKey(id) ? hole.get(id) ? "B" : "b" : "") + (notUsable.contains(bazaar) ? "-" : "");
            if (!flags.isEmpty()) o.addProperty("s", flags);
            if (about != null && about.has("how_to_hunt")) {
                JsonArray lines = new JsonArray();
                for (JsonElement line : about.getAsJsonArray("how_to_hunt")) {
                    StringBuilder b = new StringBuilder();
                    for (JsonElement part : line.getAsJsonArray()) if (part.getAsJsonObject().has("t")) b.append(part.getAsJsonObject().get("t").getAsString());
                    String t = b.toString().replaceAll("[\\ue000-\\uf8ff]", "").replaceAll("\\s+", " ").trim().replaceFirst("^- ", "").replace(". (", " (").replaceFirst("\\.$", ""); // symbols of Hypixel's own font are left out
                    if (!t.isEmpty()) lines.add(t);
                }
                if (!lines.isEmpty()) o.add("h", lines);
            }
            if (text != null) {
                JsonObject slim = RepoImport.slim(JsonParser.parseString(text).getAsJsonObject());
                items.add(item, slim);
                if (slim.has("l")) for (JsonElement l : slim.getAsJsonArray("l")) {
                    Matcher m = HUNTING.matcher(ForgeData.strip(l.getAsString()));
                    if (m.find()) o.addProperty("q", Integer.parseInt(m.group(1)));
                }
            }
            shards.add(id, o);
        }

        JsonObject recipes = new JsonObject(), from = fusion.getAsJsonObject("recipes");
        for (String out : from.keySet()) {
            JsonObject amounts = new JsonObject();
            for (Map.Entry<String, JsonElement> e : new TreeMap<>(from.getAsJsonObject(out).asMap()).entrySet()) {
                StringBuilder b = new StringBuilder();
                for (JsonElement pair : e.getValue().getAsJsonArray()) {
                    JsonArray p = pair.getAsJsonArray();
                    b.append(b.isEmpty() ? "" : " ").append(p.get(0).getAsString()).append(' ').append(p.get(1).getAsString());
                }
                amounts.addProperty(e.getKey(), b.toString());
            }
            recipes.add(out, amounts);
        }

        JsonObject root = new JsonObject();
        root.addProperty("source", "https://github.com/" + REPO + " and https://github.com/" + RepoImport.REPO);
        root.addProperty("license", CREDIT + "; " + RepoImport.CREDIT);
        root.addProperty("commit", skyAt.sha());
        root.addProperty("neuCommit", neuAt.sha());
        root.addProperty("date", skyAt.date().compareTo(neuAt.date()) > 0 ? skyAt.date() : neuAt.date());
        root.add("levels", repo.getAsJsonObject("attribute_levelling"));
        root.add("shards", shards);
        root.add("recipes", recipes);
        root.add("items", items);
        return GSON.toJson(root);
    }

    private static String families(JsonObject n) {
        StringBuilder b = new StringBuilder();
        if (n.has("family")) for (JsonElement f : n.getAsJsonArray("family")) b.append(b.isEmpty() ? "" : " and ").append(f.getAsString());
        return b.isEmpty() ? "" : b + " Family";
    }

    /** The part between the brackets after "name =". */
    private static String block(String text, String name, char open, char close) {
        int at = text.indexOf("const " + name), a = at < 0 ? -1 : text.indexOf(open, text.indexOf('=', at)), b = a < 0 ? -1 : text.indexOf(close, a);
        return b < 0 ? "" : text.substring(a + 1, b);
    }

    private static Set<String> ids(String text, String name) {
        Set<String> l = new HashSet<>();
        Matcher m = Pattern.compile("\"([A-Z]\\d+)\"").matcher(block(text, name, '[', ']'));
        while (m.find()) l.add(m.group(1));
        return l;
    }
}
