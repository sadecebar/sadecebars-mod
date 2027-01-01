package dev.sadecebar.drills.forge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Turns the NotEnoughUpdates-REPO item files into the small file this mod uses: every "forge" recipe and the
 * items those recipes mention. Plain GET requests to GitHub, only when the user presses the button.
 */
public final class RepoImport {
    public static final String REPO = "NotEnoughUpdates/NotEnoughUpdates-REPO";
    public static final String CREDIT = "NotEnoughUpdates-REPO, MIT License, Copyright (c) 2020 Moulberry";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final long MAX_ENTRY = 4L << 20, MAX_TOTAL = 400L << 20;

    private static final Pattern MODEL = Pattern.compile("ItemModel:\"([^\"]+)\"");
    private static final Pattern SKULL = Pattern.compile("textures:\\[0:\\{[^}]*?Value:\"([^\"]+)\"");
    private static final Pattern COLOR = Pattern.compile("[{,]color:(\\d+)");
    private static final Pattern PET = Pattern.compile("petInfo:\"((?:\\\\.|[^\"\\\\])*)\"");

    private RepoImport() {}

    public record Latest(String sha, String date) {}

    public static HttpRequest get(String url, int seconds) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(seconds)).header("User-Agent", "minecraft-forge-recipe-list").GET().build();
    }

    public static HttpClient client() {
        return HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
    }

    /** Text of a small public page. Must not run on the game thread. */
    public static String text(String url) throws IOException, InterruptedException {
        try (HttpClient c = client()) {
            HttpResponse<String> r = c.send(get(url, 15), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) throw new IOException("answer " + r.statusCode());
            return r.body();
        }
    }

    public static Latest latest() throws IOException, InterruptedException { return latest(REPO); }

    /** Newest commit of a public GitHub project. */
    public static Latest latest(String repo) throws IOException, InterruptedException {
        try (HttpClient c = client()) {
            HttpResponse<String> r = c.send(get("https://api.github.com/repos/" + repo + "/commits/master", 20), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) throw new IOException("GitHub answered " + r.statusCode());
            JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
            return new Latest(o.get("sha").getAsString(), o.getAsJsonObject("commit").getAsJsonObject("committer").get("date").getAsString());
        }
    }

    /** Downloads one commit and returns the finished data file as text. Must not run on the game thread. */
    public static String download(Latest v, Consumer<String> status) throws IOException, InterruptedException { return build(files(v, status), v); }

    /** All item files of one commit, by internal name. */
    public static Map<String, String> files(Latest v, Consumer<String> status) throws IOException, InterruptedException {
        if (!v.sha().matches("[0-9a-f]{40}")) throw new IOException("unexpected commit id");
        try (HttpClient c = client()) {
            HttpResponse<InputStream> r = c.send(get("https://codeload.github.com/" + REPO + "/zip/" + v.sha(), 120), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = r.body()) {
                if (r.statusCode() != 200) throw new IOException("GitHub answered " + r.statusCode());
                return readZip(body, status);
            }
        }
    }

    /** The shard list of the repo is read as well, under this name. */
    public static final String SHARDS = "constants/attribute_shards";
    /** And the file with the tiers of the accessories. */
    public static final String MISC = "constants/misc";

    public static Map<String, String> readZip(InputStream in, Consumer<String> status) throws IOException {
        Map<String, String> files = new HashMap<>();
        long total = 0;
        try (ZipInputStream z = new ZipInputStream(in)) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String[] p = e.getName().split("/");
                String extra = e.getName().endsWith("/" + SHARDS + ".json") ? SHARDS : e.getName().endsWith("/" + MISC + ".json") ? MISC : null;
                if (e.isDirectory() || p.length != 3 || !p[2].endsWith(".json") || !p[1].equals("items") && extra == null) continue;
                byte[] b = z.readNBytes((int) MAX_ENTRY);
                total += b.length;
                if (total > MAX_TOTAL) throw new IOException("download is larger than expected");
                files.put(extra != null ? extra : p[2].substring(0, p[2].length() - 5), new String(b, StandardCharsets.UTF_8));
                if (files.size() % 500 == 0) status.accept("Reading items: " + files.size());
            }
        }
        return files;
    }

    /** files: internal name -> item json */
    static String build(Map<String, String> files, Latest v) throws IOException {
        Map<String, JsonObject> recipes = new TreeMap<>();
        Set<String> used = new LinkedHashSet<>();
        for (Map.Entry<String, String> f : files.entrySet()) {
            if (!f.getValue().contains("\"forge\"")) continue;
            JsonObject item;
            try { item = JsonParser.parseString(f.getValue()).getAsJsonObject(); } catch (RuntimeException broken) { continue; }
            if (!item.has("recipes") || !item.get("recipes").isJsonArray()) continue;
            for (JsonElement e : item.getAsJsonArray("recipes")) {
                try {
                    JsonObject r = e.getAsJsonObject();
                    if (!r.has("type") || !"forge".equals(r.get("type").getAsString())) continue;
                    String out = r.has("overrideOutputId") ? r.get("overrideOutputId").getAsString() : f.getKey();
                    JsonObject in = new JsonObject();
                    for (JsonElement i : r.getAsJsonArray("inputs")) {
                        String s = i.getAsString();
                        int c = s.lastIndexOf(':');
                        String id = c < 0 ? s : s.substring(0, c);
                        double n = c < 0 ? 1 : Double.parseDouble(s.substring(c + 1));
                        in.addProperty(id, (in.has(id) ? in.get(id).getAsDouble() : 0) + n);
                    }
                    JsonObject o = new JsonObject();
                    o.addProperty("o", out);
                    o.addProperty("c", r.has("count") ? r.get("count").getAsDouble() : 1);
                    o.addProperty("d", r.has("duration") ? r.get("duration").getAsLong() : 0);
                    o.add("i", in);
                    if (recipes.putIfAbsent(out, o) == null) { used.add(out); used.addAll(in.keySet()); }
                } catch (RuntimeException oneBadRecipe) {
                    System.err.println("[sadecebar_drills] skipped a forge recipe in " + f.getKey() + ": " + oneBadRecipe);
                }
            }
        }
        if (recipes.isEmpty()) throw new IOException("no forge recipes found, keeping the old data");
        JsonObject items = new JsonObject();
        for (String id : new java.util.TreeSet<>(used)) {
            String text = files.get(id);
            if (text == null) continue; // coins, or an item the repo does not have
            try { items.add(id, slim(JsonParser.parseString(text).getAsJsonObject())); } catch (RuntimeException broken) { /* row still shows, by id */ }
        }
        JsonObject root = new JsonObject();
        root.addProperty("source", "https://github.com/" + REPO);
        root.addProperty("license", CREDIT);
        root.addProperty("commit", v.sha());
        root.addProperty("date", v.date());
        JsonArray list = new JsonArray();
        recipes.values().forEach(list::add);
        root.add("recipes", list);
        root.add("items", items);
        return GSON.toJson(root);
    }

    public static JsonObject slim(JsonObject o) {
        String nbt = o.has("nbttag") ? o.get("nbttag").getAsString() : "";
        JsonObject r = new JsonObject();
        r.addProperty("i", o.get("itemid").getAsString());
        if (o.has("damage") && o.get("damage").getAsInt() != 0) r.addProperty("d", o.get("damage").getAsInt());
        r.addProperty("n", o.get("displayname").getAsString());
        if (o.has("lore")) r.add("l", o.get("lore"));
        Matcher m = MODEL.matcher(nbt);
        if (m.find()) r.addProperty("m", m.group(1));
        m = SKULL.matcher(nbt);
        if (m.find()) r.addProperty("s", m.group(1));
        m = COLOR.matcher(nbt);
        if (m.find()) r.addProperty("c", Integer.parseInt(m.group(1)));
        m = PET.matcher(nbt);
        if (m.find()) r.addProperty("p", m.group(1).replace("\\\"", "\"").replace("\\\\", "\\"));
        if (nbt.contains("ench:[")) r.addProperty("g", 1);
        return r;
    }
}
