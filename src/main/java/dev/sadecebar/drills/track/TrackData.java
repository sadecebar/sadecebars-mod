package dev.sadecebar.drills.track;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** What was found, per account and SkyBlock profile, and the settings of the tracker. A file on this computer, nothing else. */
public final class TrackData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-tracker.json");
    public static TrackData I = new TrackData();

    /** One session, or everything since the beginning. */
    static final class Sum {
        Map<String, Long> items = new LinkedHashMap<>(), keys = new LinkedHashMap<>();
        Map<String, Integer> corpses = new LinkedHashMap<>();
        long powder, shafts, ms;

        void add(TrackCount.Entry e) {
            e.items().forEach((id, n) -> items.merge(id, n, Long::sum));
            items.values().removeIf(n -> n == 0);
            powder += e.powder();
            if (e.corpse() == null) return;
            corpses.merge(e.corpse(), 1, Integer::sum);
            String key = key(e.corpse());
            if (key != null) keys.merge(key, 1L, Long::sum);
        }
        boolean empty() { return items.isEmpty() && keys.isEmpty() && corpses.isEmpty() && powder == 0; }
        private void repair() {
            if (items == null) items = new LinkedHashMap<>();
            if (keys == null) keys = new LinkedHashMap<>();
            if (corpses == null) corpses = new LinkedHashMap<>();
            items.values().removeIf(n -> n == null); keys.values().removeIf(n -> n == null); corpses.values().removeIf(n -> n == null);
        }
    }
    /** The key that opens this corpse. A Lapis corpse needs none. */
    static String key(String corpse) { return switch (corpse) { case "UMBER" -> "UMBER_KEY"; case "TUNGSTEN" -> "TUNGSTEN_KEY"; case "VANGUARD" -> "SKELETON_KEY"; default -> null; }; }

    static final class Profile {
        Sum session = new Sum(), total = new Sum();
        boolean ironman;                // finds its keys, so they cost nothing
        private void repair() { if (session == null) session = new Sum(); if (total == null) total = new Sum(); session.repair(); total.repair(); }
    }

    public boolean enabled = true;
    public boolean showTotal = false;   // else the session
    public boolean window = false;      // on a dark see-through background, else only text
    public int rows = 8;                // so many items, the rest becomes one line
    public int prices = 0;              // 0 = bazaar, selling at once, 1 = bazaar, with a sell offer, 2 = what an NPC pays
    public int afk = 30;                // seconds without doing anything until the time stops
    public double atX = -1, atY = -1;   // own place of its corner, 0..1 of the screen, -1 = the usual place
    public double size = 1.0;
    public boolean log = true;          // writes down what was counted and why, to check it
    Map<String, Profile> profiles = new LinkedHashMap<>();

    Profile profile(String key) { return profiles.computeIfAbsent(key, k -> new Profile()); }
    String json() { return GSON.toJson(this); }

    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            TrackData d = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), TrackData.class);
            if (d == null) return;
            if (d.profiles == null) d.profiles = new LinkedHashMap<>();
            d.profiles.values().removeIf(p -> p == null);
            d.profiles.values().forEach(Profile::repair);
            d.rows = Math.max(3, Math.min(15, d.rows)); d.afk = Math.max(10, Math.min(300, d.afk)); d.prices = Math.max(0, Math.min(2, d.prices)); d.size = Math.max(0.5, Math.min(2, d.size));
            I = d;
        } catch (Throwable t) {
            System.err.println("[sadecebar_drills] tracker file could not be read: " + t);
            try { Files.copy(FILE, FILE.resolveSibling("sadecebar-tracker-broken.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING); } catch (Throwable ignored) { } // the numbers of many hours are not simply written over
        }
    }
}
