package dev.sadecebar.drills.forge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** What gets saved: one block per account + SkyBlock profile, so Ironman and normal lists never mix. */
public final class ForgeState {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Target {
        public String id;
        public int amount = 1;
        /** row path -> true (checked by hand) or false (unchecked by hand). No entry = the auto count decides. */
        public Map<String, Boolean> marks = new LinkedHashMap<>();
        /** Parts start closed; these are the ones the player opened. "collapsed" only knows whether the goal itself is closed. */
        public Set<String> opened = new TreeSet<>(), collapsed = new TreeSet<>();
        public Target() {}
        public Target(String id, int amount) { this.id = id; this.amount = amount; }
    }

    /** Contents of one menu the player opened. */
    public static final class Stored {
        public long seen;
        public Map<String, Long> items = new LinkedHashMap<>();
    }

    /** An item that is in a forge slot. end = when it is done, total = the longest time it was seen with (milliseconds, 0 = not known). */
    public static final class Busy {
        public int slot;
        public String id;
        public long count = 1, end, total;
        public Busy() {}
        public Busy(int slot, String id, long count, long end) { this.slot = slot; this.id = id; this.count = count; this.end = end; }
    }

    public static final class Profile {
        public List<Target> targets = new ArrayList<>();
        public boolean totals = false;
        public double scroll = 0;
        /** Open forge slots (0 = not seen yet), what is in them, and the Quick Forge perk in percent (-1 = not seen yet). */
        public int slots = 0;
        public List<Busy> busy = new ArrayList<>();
        public double quickForge = -1;
        /** When the player last looked at the forge slots (milliseconds, 0 = never). */
        public long forgeSeen = 0;
        /** "sacks", "ender:1", "backpack:3" -> what was in there */
        public Map<String, Stored> storage = new LinkedHashMap<>();

        void repair() {
            if (targets == null) targets = new ArrayList<>();
            if (storage == null) storage = new LinkedHashMap<>();
            if (busy == null) busy = new ArrayList<>();
            busy.removeIf(b -> b == null || b.id == null);
            targets.removeIf(t -> t == null || t.id == null);
            for (Target t : targets) {
                if (t.marks == null) t.marks = new LinkedHashMap<>();
                if (t.collapsed == null) t.collapsed = new TreeSet<>();
                if (t.opened == null) t.opened = new TreeSet<>();
                t.collapsed.removeIf(c -> !c.isEmpty()); // parts are closed anyway now
                t.amount = Math.max(1, Math.min(ForgeTodo.MAX_AMOUNT, t.amount));
            }
            storage.values().removeIf(s -> s == null || s.items == null);
        }
    }

    public int version = 1;
    public Map<String, Profile> profiles = new LinkedHashMap<>();

    public Profile profile(String key) { return profiles.computeIfAbsent(key, k -> new Profile()); }

    public String toJson() { return GSON.toJson(this); }

    public static ForgeState load(Path file) {
        if (!Files.exists(file)) return new ForgeState();
        try {
            ForgeState s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), ForgeState.class);
            if (s != null && s.profiles != null) {
                s.profiles.values().removeIf(p -> p == null);
                s.profiles.values().forEach(Profile::repair);
                return s;
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] forge list could not be read: " + t); }
        // keep the unreadable file instead of overwriting it
        try { Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Throwable ignored) { }
        return new ForgeState();
    }

    /** Writes to a second file first, so a crash while saving cannot destroy the list. */
    public static synchronized void write(Path file, String json) {
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] forge list save failed: " + t); }
    }
}
