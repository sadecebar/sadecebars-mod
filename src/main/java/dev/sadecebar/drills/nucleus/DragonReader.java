package dev.sadecebar.drills.nucleus;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds out what a dragon of the Dragon's Nest gave. The server does not write it into the chat, but the loot lies in the world with its name above it.
 * Only names, amounts and places in, only a list out, no game classes.
 * <pre>
 * "SUPERIOR DRAGON DOWN!" in the chat -> names above things, things on the ground, things that came into the bag -> the most that one of these ways shows, never their sum
 * </pre>
 */
public final class DragonReader {
    /** A part of a text in one color, -1 = no color. */
    public record Piece(String text, int color) {}
    /** One thing in the world: what it is, how many, and where. */
    public record Thing(String id, int count, double x, double z) {}
    /** The ways a drop can be seen. The same drop is often seen in more than one. */
    public enum Way { NAME, TEXT, GROUND, SHOWN, WORN, BAG }

    /** Its color did not tell if the pet is epic or legendary. */
    static final String PET = "ENDER_DRAGON", EPIC = PET + ";3", LEGENDARY = PET + ";4";
    static final List<String> TYPES = List.of("PROTECTOR", "OLD", "WISE", "UNSTABLE", "YOUNG", "STRONG", "SUPERIOR", "HOLY");
    /** Other things in the End give them too: they only count next to something that only a dragon gives. */
    private static final Set<String> COMMON = Set.of("ENDER_PEARL", "ENCHANTED_ENDER_PEARL", "DRAGON_RUNE;1");
    static final long QUIET = 1200, LONGEST = 4000; // milliseconds without anything new, and never longer than this
    private static final double NEAR = 24;
    private static final int GOLD = 0xFFAA00, PURPLE = 0xAA00AA;
    private static final int[] CODES = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static final Pattern DOWN = Pattern.compile("^([A-Za-z]{3,12}) DRAGON DOWN![^A-Za-z]*$"), SPAWNED = Pattern.compile("^\\W*The ([A-Za-z]{3,12}) Dragon has spawned!$"), LEVEL = Pattern.compile("^\\[Lvl? ?1\\] Ender Dragon\\W*$"),
            BEHIND = Pattern.compile("^(.+?\\S) ?[x\u00d7]([\\d,]{1,7})$"), BEFORE = Pattern.compile("^([\\d,]{1,7})[x\u00d7] (.+)$");

    private final Map<String, String> names; // name in small letters -> id
    public DragonReader(Map<String, String> names) { this.names = names; }

    /** The kind of dragon that has just died, or null. */
    public static String down(String message) {
        Matcher m = DOWN.matcher(message.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", "").strip());
        return m.matches() ? m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    /** The kind of dragon that has just come, or null. */
    public static String spawned(String message) {
        Matcher m = SPAWNED.matcher(message.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", "").strip());
        return m.matches() ? m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    /** The name above a thing. null = this is not something a dragon gives. */
    public Thing read(List<Piece> text, double x, double z) {
        StringBuilder b = new StringBuilder();
        List<Integer> colors = new ArrayList<>();
        for (Piece p : text) {
            int color = p.color();
            String s = p.text();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '\u00a7' && i + 1 < s.length()) { // an old color code inside of the text
                    int k = Character.digit(s.charAt(++i), 16);
                    if (k >= 0) color = CODES[k]; else if ("rR".indexOf(s.charAt(i)) >= 0) color = p.color();
                    continue;
                }
                b.append(c);
                colors.add(color);
            }
        }
        String s = b.toString();
        if (s.length() > 80) return null;
        String plain = s.strip();
        if (LEVEL.matcher(plain).matches()) {
            int color = colors.get(s.indexOf("Ender Dragon"));
            return new Thing(color == GOLD ? LEGENDARY : color == PURPLE ? EPIC : PET, 1, x, z);
        }
        String name = plain;
        int count = 1;
        Matcher m = BEHIND.matcher(plain);
        if (m.matches()) { name = m.group(1); count = number(m.group(2)); }
        else if ((m = BEFORE.matcher(plain)).matches()) { name = m.group(2); count = number(m.group(1)); }
        String id = idOf(name);
        return id == null || count < 1 ? null : new Thing(id, count, x, z);
    }
    private static int number(String s) { try { return Integer.parseInt(s.replace(",", "")); } catch (NumberFormatException e) { return 0; } }

    public String idOf(String name) {
        String n = name.strip().toLowerCase(Locale.ROOT), id = names.get(n);
        return id != null ? id : names.get(n.replaceAll("^[^a-z0-9]+|[^a-z0-9)]+$", "")); // a sign in front of runes and essence
    }

    // ---- one fight

    private static final class Seen { String id; int most; boolean here; }
    private final Map<Way, Map<Object, Seen>> seen = new EnumMap<>(Way.class);
    private final Map<Way, Map<String, Integer>> total = new EnumMap<>(Way.class);
    private final Set<Object> old = new HashSet<>();
    private final List<double[]> places = new ArrayList<>();
    private Map<String, Integer> bag = Map.of(), bagLast = Map.of();
    private String type = "";
    private boolean busy;
    private long first, changed;
    private Map<String, Integer> was = Map.of();

    public boolean busy() { return busy; }

    /** A dragon died. What was already lying there does not belong to it, and also not what belonged to the last one. */
    public void begin(String type, Map<String, Integer> bag) {
        for (Map<Object, Seen> m : seen.values()) old.addAll(m.keySet());
        clear();
        busy = true;
        this.type = type;
        this.bag = new HashMap<>(bag);
        bagLast = this.bag;
    }
    public void old(Object key) { old.add(key); }
    public boolean isOld(Object key) { return old.contains(key); }
    /** After the time of a fight: nothing more is looked at. */
    public void end() { busy = false; }
    /** Another world. */
    public void reset() { clear(); old.clear(); }
    private void clear() { seen.clear(); total.clear(); places.clear(); bag = bagLast = Map.of(); busy = false; first = changed = 0; was = Map.of(); found.clear(); }

    /** Only a dragon gives it, and it fits to the dragon that died. */
    private boolean fits(String id) {
        if (!TYPES.contains(type)) return true;
        for (String t : TYPES) if (!t.equals(type) && (id.equals(t + "_FRAGMENT") || id.startsWith(t + "_DRAGON_"))) return false;
        return true;
    }

    private record Found(Way way, Object key, Thing thing) {}
    private final List<Found> found = new ArrayList<>();
    /** Everything that can be seen now, one call for each thing, then {@link #look}. */
    public void see(Way way, Object key, Thing t) { if (busy && t != null && !old.contains(key) && fits(t.id())) found.add(new Found(way, key, t)); }

    /** bagNow = what is in the bag now, null = a menu is open: moving things around is not a drop. */
    public void look(Map<String, Integer> bagNow, long now) {
        if (!busy) return;
        for (Found f : found) if (!COMMON.contains(f.thing.id())) place(f.thing);
        found.removeIf(f -> COMMON.contains(f.thing.id()) && places.stream().noneMatch(p -> Math.hypot(p[0] - f.thing.x(), p[1] - f.thing.z()) < NEAR));
        for (Way w : Way.values()) {
            Map<Object, Seen> all = seen.computeIfAbsent(w, k -> new HashMap<>());
            Map<String, Integer> gone = new HashMap<>(), sum = total.computeIfAbsent(w, k -> new LinkedHashMap<>());
            Set<Object> here = new HashSet<>();
            for (Found f : found) if (f.way == w) here.add(f.key);
            for (var e : all.entrySet()) { Seen s = e.getValue(); if (s.here && !here.contains(e.getKey())) gone.merge(s.id, s.most, Integer::sum); s.here = here.contains(e.getKey()); }
            for (Found f : found) if (f.way == w) {
                Seen s = all.get(f.key);
                boolean fresh = s == null;
                if (fresh) { s = new Seen(); s.here = true; s.id = f.thing.id(); all.put(f.key, s); }
                if (!s.id.equals(f.thing.id())) { if (s.id.equals(PET)) { sum.remove(PET); s.id = f.thing.id(); s.most = 0; } else continue; } // its color came a moment later
                int more = f.thing.count() - s.most;
                if (more <= 0) continue;
                s.most = f.thing.count();
                if (!fresh) { int took = Math.min(more, gone.getOrDefault(s.id, 0)); gone.merge(s.id, -took, Integer::sum); more -= took; } // two heaps on the ground became one
                if (more > 0) sum.merge(s.id, more, Integer::sum);
            }
        }
        found.clear();
        bag(bagNow);
        Map<String, Integer> l = loot();
        if (!l.equals(was)) { was = l; changed = now; if (first == 0) first = now; }
    }
    private void place(Thing t) { if (places.size() < 200 && places.stream().noneMatch(p -> Math.hypot(p[0] - t.x(), p[1] - t.z()) < 4)) places.add(new double[]{t.x(), t.z()}); }

    private void bag(Map<String, Integer> now) {
        if (now == null) { menu = true; return; }
        if (menu) { // what the menu changed is the new start
            menu = false;
            Map<String, Integer> base = new HashMap<>(bag);
            Set<String> ids = new HashSet<>(now.keySet()); ids.addAll(bagLast.keySet());
            for (String id : ids) base.merge(id, now.getOrDefault(id, 0) - bagLast.getOrDefault(id, 0), Integer::sum);
            bag = base;
        }
        bagLast = now;
        Map<String, Integer> sum = total.computeIfAbsent(Way.BAG, k -> new LinkedHashMap<>());
        for (var e : now.entrySet()) {
            if (COMMON.contains(e.getKey()) || !fits(e.getKey())) continue; // killing endermen also gives pearls
            int more = e.getValue() - bag.getOrDefault(e.getKey(), 0);
            if (more > sum.getOrDefault(e.getKey(), 0)) sum.put(e.getKey(), more);
        }
    }
    private boolean menu;

    /** What this dragon gave as far as it is known: of all ways the one that shows the most. */
    public Map<String, Integer> loot() {
        Map<String, Integer> r = new LinkedHashMap<>();
        for (Map<String, Integer> m : total.values()) m.forEach((id, n) -> r.merge(id, n, Math::max));
        boolean known = r.containsKey(EPIC) || r.containsKey(LEGENDARY);
        r.remove(PET); // epic or legendary? Never a guess
        if (known) { r.computeIfPresent(EPIC, (k, n) -> 1); r.computeIfPresent(LEGENDARY, (k, n) -> 1); }
        return r;
    }

    /** All of it is probably there now. */
    public boolean settled(long now) { return first != 0 && (now - changed >= QUIET || now - first >= LONGEST); }
}
