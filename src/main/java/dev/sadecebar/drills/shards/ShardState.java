package dev.sadecebar.drills.shards;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.sadecebar.drills.shards.ShardData.Shard;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** What the shard planner saves: one block per account + SkyBlock profile. */
public final class ShardState {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** A wanted shard: up to a level of its attribute, or a fixed amount when that is more than 0. */
    public static final class Target {
        public String shard = "";
        public int level = 10, amount;
        Target() {}
        Target(String shard) { this.shard = shard; }
    }

    public static final class Profile {
        /** Hunting Fortune, -1 = not known. Read from the stats menu, or set by hand. */
        public double fortune = -1;
        /** When it was read, 0 = never or changed by hand since. */
        public long fortuneSeen;
        /** 0 = not known */
        public int huntingLevel;
        // the game cannot tell these
        public boolean noWoodenBait, noChameleon;
        public int kuudraTier;

        /** Shards in the Hunting Box. */
        public Map<String, Integer> owned = new TreeMap<>();
        public long boxSeen;
        /** Shards still to syphon until level 10; a shard that is not in here was not read yet. */
        public Map<String, Integer> toMax = new TreeMap<>();
        /** Attributes the player switched off. */
        public Set<String> off = new TreeSet<>();
        public long attributesSeen;
        public int attributes, attributePages;
        public Set<Integer> pagesRead = new TreeSet<>();

        public List<Target> targets = new ArrayList<>();
        /** Checked off by hand: this many more than the Hunting Box shows. */
        public Map<String, Integer> extra = new TreeMap<>();
        /** Fusions checked off by hand, with how often they were on the list then. */
        public Map<String, Integer> fused = new TreeMap<>();
        public boolean fuseView, extraView, byPlace;
        /** Order in the picker: 0 fastest, 1 fewest left, 2 name */
        public int order;
        public double scroll;

        /** @return true if the amount is different from before */
        boolean own(String id, int n) {
            int old = owned.getOrDefault(id, 0);
            if (old == n) return false;
            if (n == 0) owned.remove(id); else owned.put(id, n);
            if (n > old) extra.computeIfPresent(id, (k, e) -> e > n - old ? e - (n - old) : null); // what was checked off by hand has arrived
            return true;
        }

        public int owned(Shard s) { return owned.getOrDefault(s.id, 0) + extra.getOrDefault(s.id, 0); }
        public boolean known(Shard s) { return toMax.containsKey(s.id); }
        public boolean maxed(Shard s) { return toMax.getOrDefault(s.id, 1) == 0; }
        /** Shards already used for the attribute. */
        public int used(ShardData d, Shard s) { return Math.max(0, d.total(s.rarity, 10) - toMax.getOrDefault(s.id, d.total(s.rarity, 10))); }
        public int level(ShardData d, Shard s) {
            int used = used(d, s), l = 0;
            while (l < 10 && d.total(s.rarity, l + 1) <= used) l++;
            return l;
        }
        /** Shards this target still needs, owned ones included. */
        public int need(ShardData d, Target t) {
            Shard s = d.get(t.shard);
            return s == null ? 0 : t.amount > 0 ? t.amount : ShardPlan.need(d, s, Math.max(1, Math.min(10, t.level)), used(d, s));
        }
        public Target target(String shard) { for (Target t : targets) if (t.shard.equals(shard)) return t; return null; }
        /** Pages of the Attribute Menu that were not opened yet. */
        public int pagesLeft() { return attributePages == 0 ? -1 : attributes > 0 && toMax.size() >= attributes - 3 ? 0 : Math.max(0, attributePages - pagesRead.size()); }

        public ShardStats stats() { return stats(null); }
        public ShardStats stats(ShardData d) {
            ShardStats s = new ShardStats();
            s.fortune = Math.max(0, fortune);
            s.noWoodenBait = noWoodenBait;
            s.noChameleon = noChameleon;
            s.kuudraTier = Math.max(0, Math.min(5, kuudraTier));
            if (d == null) return s;
            s.newt = active(d, "Newt"); s.salamander = active(d, "Salamander"); s.lizardKing = active(d, "Lizard King"); s.leviathan = active(d, "Leviathan");
            s.python = active(d, "Python"); s.kingCobra = active(d, "King Cobra"); s.seaSerpent = active(d, "Sea Serpent"); s.tiamat = active(d, "Tiamat"); s.crocodile = active(d, "Crocodile");
            return s;
        }
        private int active(ShardData d, String name) { Shard s = d.byName(name); return s == null || off.contains(s.id) ? 0 : level(d, s); }

        /** Files written by hand or by an older version can have holes. */
        void repair() {
            if (owned == null) owned = new TreeMap<>(); if (toMax == null) toMax = new TreeMap<>(); if (extra == null) extra = new TreeMap<>(); if (fused == null) fused = new TreeMap<>();
            if (off == null) off = new TreeSet<>(); if (pagesRead == null) pagesRead = new TreeSet<>(); if (targets == null) targets = new ArrayList<>();
            for (Map<String, Integer> m : List.of(owned, toMax, extra, fused)) m.values().removeIf(v -> v == null || v < 0);
            Set<String> seen = new HashSet<>();
            targets.removeIf(t -> t == null || t.shard == null || !seen.add(t.shard));
        }
    }

    public int version = 1;
    public Map<String, Profile> profiles = new LinkedHashMap<>();

    public Profile profile(String key) { return profiles.computeIfAbsent(key, k -> new Profile()); }
    public String toJson() { return GSON.toJson(this); }

    public static ShardState load(Path file) {
        if (!Files.exists(file)) return new ShardState();
        try {
            ShardState s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), ShardState.class);
            if (s != null && s.profiles != null) { s.profiles.values().removeIf(p -> p == null); s.profiles.values().forEach(Profile::repair); return s; }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] shard list could not be read: " + t); }
        try { Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Throwable ignored) { } // kept, not overwritten
        return new ShardState();
    }
}
