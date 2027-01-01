package dev.sadecebar.drills.acc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

/** What gets saved: one block per account and SkyBlock profile, so an ironman and a normal profile never mix. */
public final class AccState {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public static final class Profile {
        public AccBag bag = new AccBag();
        public AccLevels levels = new AccLevels();
        /** The open tab: 0 missing, 1 upgrades, 2 improve. */
        public int tab;
        /** Order of the first two tabs, and which badge the third one shows (0 all, 1 recomb, 2 enrichment). */
        public int missingSort, upgradeSort, improveFilter;
        /** Only this rarity, or empty for all. */
        public String rarity = "";
        /** Lines on top of the list, and steps that were checked by hand (id of the accessory). */
        public TreeSet<String> pinned = new TreeSet<>(), checked = new TreeSet<>();
        public double scroll;
        /** What was said in the chat already (id of the accessory), so it is said once. */
        public TreeSet<String> told = new TreeSet<>();
        /** How much of every currency the player has, as the game showed it last. */
        public java.util.TreeMap<String, Long> money = new java.util.TreeMap<>();
        void repair() {
            if (bag == null) bag = new AccBag();
            bag.repair();
            if (levels == null) levels = new AccLevels();
            levels.repair();
            if (rarity == null) rarity = "";
            if (pinned == null) pinned = new TreeSet<>();
            if (checked == null) checked = new TreeSet<>();
            if (told == null) told = new TreeSet<>();
            if (money == null) money = new java.util.TreeMap<>();
            money.values().removeIf(n -> n == null);
            tab = Math.floorMod(tab, 3);
        }
    }

    public int version = 1;
    /** Until when the Grand Feast is on, or 0. */
    public long feast;
    public Map<String, Profile> profiles = new LinkedHashMap<>();

    public Profile profile(String key) { return profiles.computeIfAbsent(key, k -> new Profile()); }
    public String toJson() { return GSON.toJson(this); }

    public static AccState load(Path file) {
        if (!Files.exists(file)) return new AccState();
        try {
            AccState s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), AccState.class);
            if (s != null && s.profiles != null) {
                s.profiles.values().removeIf(p -> p == null);
                s.profiles.values().forEach(Profile::repair);
                return s;
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] accessory list could not be read: " + t); }
        // keep the unreadable file instead of overwriting it
        try { Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Throwable ignored) { }
        return new AccState();
    }
}
