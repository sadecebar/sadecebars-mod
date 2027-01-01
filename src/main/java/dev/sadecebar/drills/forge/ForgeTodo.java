package dev.sadecebar.drills.forge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The to-do list itself: builds the tree, hands out owned items to rows, and handles checking off.
 * No Minecraft classes in here. {@link #recompute()} runs only when something changed, never per frame.
 */
public final class ForgeTodo {
    public static final int MAX_AMOUNT = 9999, MAX_ROWS = 4000;

    /** Where owned items are. Order = the order they are used up in. */
    public enum Source {
        INVENTORY("in inventory"), SACKS("in sacks"), BACKPACK("in backpack"), ENDER("in ender chest");
        public final String text;
        Source(String text) { this.text = text; }
    }
    private static final int SOURCES = Source.values().length;

    public static final class Row {
        public final ForgeState.Target target;
        public final Row parent;
        public final String id, path;
        public final int depth;
        public final ForgeData.Recipe recipe;   // null = collect / craft
        public final List<Row> kids = new ArrayList<>();
        private final double perCraft;
        /** full = when nothing is owned yet; need = after subtracting owned parts above this row */
        public long full, need, have, crafts;
        /** Units of it that are in a forge slot right now. They are not finished, so they do not count as owned. */
        public long coming;
        public final long[] haveBy = new long[SOURCES];
        /** done = finished; implied = finished only because a part above it is finished */
        public boolean done, implied;
        public Boolean mark;

        Row(ForgeState.Target target, Row parent, String id, double perCraft, ForgeData.Recipe recipe) {
            this.target = target; this.parent = parent; this.id = id; this.perCraft = perCraft; this.recipe = recipe;
            this.depth = parent == null ? 0 : parent.depth + 1;
            this.path = parent == null ? "" : parent.path.isEmpty() ? id : parent.path + "/" + id;
        }
        public boolean forge() { return recipe != null; }
        double perCraft() { return Math.max(1e-9, perCraft); }
        /** The goal starts open, its parts start closed. */
        public boolean collapsed() { return parent == null ? target.collapsed.contains("") : !target.opened.contains(path); }
        private boolean inPathAbove(String other) {
            for (Row r = this; r != null; r = r.parent) if (r.id.equals(other)) return true;
            return false;
        }
        void each(Consumer<Row> f) { f.accept(this); for (Row k : kids) k.each(f); }
    }

    public static final class Total {
        public final String id;
        public final boolean forge;
        public long need, have, crafts, coming;
        public final long[] haveBy = new long[SOURCES];
        Total(String id, boolean forge) { this.id = id; this.forge = forge; }
    }

    /** Something useful to forge next. ready = how many can start with what is owned; missing = what is still needed for the rest */
    public static final class Tip {
        public final String id;
        public final Row row;
        public long count, ready;
        public double tail;
        public final Map<String, Long> missing = new LinkedHashMap<>();
        Tip(Row row) { this.id = row.id; this.row = row; }
    }

    private ForgeData data;
    private ForgeState.Profile profile;
    /** id -> amounts per source */
    private Map<String, long[]> owned = new HashMap<>();
    private double quickForge = 0, mayor = 0;

    public List<Row> roots = new ArrayList<>();
    public List<Total> toForge = new ArrayList<>(), toCollect = new ArrayList<>();
    /** forgeSeconds = one after another in one slot; slotSeconds = with every open slot always in use */
    public double forgeSeconds, slotSeconds;
    public List<Tip> tips = new ArrayList<>();
    java.util.function.LongSupplier clock = System::currentTimeMillis;
    public int version;

    public ForgeTodo(ForgeData data, ForgeState.Profile profile) { this.data = data; this.profile = profile; recompute(); }

    public ForgeState.Profile profile() { return profile; }
    public ForgeData data() { return data; }
    public void setData(ForgeData d) { data = d; recompute(); }
    public void setProfile(ForgeState.Profile p) { profile = p; recompute(); }
    public void setOwned(Map<String, long[]> o) { owned = o; recompute(); }
    public void setQuickForge(double percent) { quickForge = Math.max(0, Math.min(100, percent)); recompute(); }
    /** Molten Forge, the perk of mayor Cole, in percent. It comes on top of Quick Forge. */
    public void setMayor(double percent) { mayor = Math.max(0, Math.min(100, percent)); recompute(); }
    public double seconds(ForgeData.Recipe r) { return r.seconds * (100 - quickForge) / 100.0 * (100 - mayor) / 100.0; }
    /** Time for this many crafts with every open slot in use: full rounds, 10 crafts in 7 slots are 2 rounds. */
    public double seconds(ForgeData.Recipe r, long crafts) { return crafts <= 0 ? 0 : (crafts + slots() - 1) / slots() * seconds(r); }
    /** Open forge slots; everyone has two, so that is the guess until the menu was seen. */
    public int slots() { return profile.slots > 0 ? profile.slots : 2; }

    private static long ceil(double v) { return (long) Math.ceil(v - 1e-9); }

    // ---------------------------------------------------------------- building

    private int rows;

    private Row build(ForgeState.Target t, Row parent, String id, double perCraft, long full) {
        // a recipe that (indirectly) needs its own output stops here instead of looping forever
        boolean loop = parent != null && parent.inPathAbove(id);
        Row r = new Row(t, parent, id, perCraft, loop || rows > MAX_ROWS ? null : data.recipes.get(id));
        rows++;
        r.full = full;
        r.mark = t.marks.get(r.path);
        if (r.forge()) {
            long crafts = ceil(full / Math.max(1e-9, r.recipe.count));
            for (Map.Entry<String, Double> i : r.recipe.inputs.entrySet()) r.kids.add(build(t, r, i.getKey(), i.getValue(), ceil(i.getValue() * crafts)));
        }
        return r;
    }

    public void recompute() {
        version++;
        rows = 0;
        List<Row> fresh = new ArrayList<>();
        for (ForgeState.Target t : profile.targets) fresh.add(build(t, null, t.id, 1, t.amount));

        Map<String, long[]> pool = new HashMap<>();
        owned.forEach((k, v) -> pool.put(k, v.clone()));
        // Every owned item is handed to one row only, top to bottom. Checked rows take part in the same order,
        // so checking a row by hand never changes the numbers of the rows around it.
        Map<String, long[]> inForge = new HashMap<>();
        for (ForgeState.Busy b : profile.busy) inForge.computeIfAbsent(b.id, k -> new long[1])[0] += b.count;
        for (Row r : fresh) { r.need = r.full; settle(r, pool, inForge, false); }
        roots = fresh;
        sumUp();
        slotSeconds = ForgePlan.seconds(this, clock.getAsLong());
        tips = ForgePlan.tips(this);
    }

    private static void take(Row r, Map<String, long[]> pool, long want) {
        long[] p = pool.get(r.id);
        if (p == null) return;
        for (int s = 0; s < SOURCES && want > 0; s++) {
            long n = Math.min(p[s], want);
            p[s] -= n; want -= n; r.haveBy[s] += n; r.have += n;
        }
    }

    private void settle(Row r, Map<String, long[]> pool, Map<String, long[]> inForge, boolean aboveDone) {
        if (aboveDone) {
            r.done = r.implied = true;
        } else if (Boolean.TRUE.equals(r.mark)) {
            take(r, pool, r.need);
            r.done = true;
        } else if (Boolean.FALSE.equals(r.mark)) {
            r.done = false;                 // unchecked by hand: the auto count may not finish or fill this row
        } else {
            take(r, pool, r.need);
            r.done = r.have >= r.need;
            long[] c = inForge.get(r.id);
            if (c != null && !r.done) { r.coming = Math.min(c[0], r.need - r.have); c[0] -= r.coming; }
        }
        if (!r.forge()) return;
        r.crafts = r.done ? 0 : ceil((r.need - r.have - r.coming) / Math.max(1e-9, r.recipe.count));
        for (Row k : r.kids) {
            k.need = r.done ? 0 : ceil(k.perCraft * r.crafts);
            settle(k, pool, inForge, r.done);
        }
    }

    private void sumUp() {
        Map<String, Total> all = new LinkedHashMap<>();
        double[] secs = {0};
        for (Row root : roots) root.each(r -> {
            if (r.done) return;
            Total t = all.computeIfAbsent((r.forge() ? "f:" : "c:") + r.id, k -> new Total(r.id, r.forge()));
            t.need += r.need; t.have += r.have; t.crafts += r.crafts; t.coming += r.coming;
            for (int s = 0; s < SOURCES; s++) t.haveBy[s] += r.haveBy[s];
            if (r.forge()) secs[0] += r.crafts * seconds(r.recipe);
        });
        toForge = new ArrayList<>(); toCollect = new ArrayList<>();
        for (Total t : all.values()) (t.forge ? toForge : toCollect).add(t);
        forgeSeconds = secs[0];
    }

    // ---------------------------------------------------------------- targets

    public ForgeState.Target add(String id, int amount) {
        for (ForgeState.Target t : profile.targets) if (t.id.equals(id)) { setAmount(t, t.amount + amount); return t; }
        ForgeState.Target t = new ForgeState.Target(id, Math.max(1, Math.min(MAX_AMOUNT, amount)));
        profile.targets.add(t);
        recompute();
        return t;
    }

    public void setAmount(ForgeState.Target t, int amount) { t.amount = Math.max(1, Math.min(MAX_AMOUNT, amount)); recompute(); }

    public void remove(ForgeState.Target t) { profile.targets.remove(t); recompute(); }

    /** @return how many finished targets were taken off the list */
    public int clearCompleted() {
        List<ForgeState.Target> gone = new ArrayList<>();
        for (Row r : roots) if (r.done) gone.add(r.target);
        profile.targets.removeAll(gone);
        recompute();
        return gone.size();
    }

    public void toggleCollapsed(Row r) { java.util.Set<String> s = r.parent == null ? r.target.collapsed : r.target.opened; if (!s.remove(r.path)) s.add(r.path); }

    /** Opens everything above this row, so it can be seen. */
    public void reveal(Row row) { for (Row r = row.parent; r != null; r = r.parent) if (r.collapsed()) toggleCollapsed(r); }

    // ---------------------------------------------------------------- checking off

    public Row find(ForgeState.Target t, String path) {
        Row[] hit = {null};
        for (Row root : roots) if (root.target == t) root.each(r -> { if (r.path.equals(path)) hit[0] = r; });
        return hit[0];
    }

    public void toggle(Row r) { if (r.done) uncheck(r); else check(r); }

    /** Checks the row and everything below it. */
    public void check(Row r) { r.each(k -> r.target.marks.put(k.path, true)); recompute(); }

    /** Checks every open row of one item (used by the Totals view). */
    public void checkAll(String id) {
        for (Row root : roots) root.each(r -> { if (r.id.equals(id) && !r.done) r.each(k -> r.target.marks.put(k.path, true)); });
        recompute();
    }

    /** Unchecks the row and the parts above it. Rows beside it keep their state. */
    public void uncheck(Row row) {
        ForgeState.Target t = row.target;
        List<String> chain = new ArrayList<>();             // from the target down to this row
        Row top = null;                                      // highest finished part on the way
        for (Row r = row; r != null; r = r.parent) { chain.add(0, r.path); if (r.done) top = r; }
        // rows that were finished through that part stay finished on their own
        if (top != null && top != row) top.each(r -> { if (r.done) t.marks.put(r.path, true); });
        for (String p : chain) t.marks.remove(p);
        recompute();
        // still finished? then the auto count says so, and the manual uncheck has to win over it
        for (String p : chain) {
            Row r = find(t, p);
            if (r != null && r.done) { t.marks.put(p, false); recompute(); }
        }
    }

    /** Forgets a manual check or uncheck on this row, so the auto count decides again. */
    public void backToAuto(Row r) { if (r.target.marks.remove(r.path) != null) recompute(); }

    // ---------------------------------------------------------------- text

    public static String time(double seconds) {
        long m = Math.round(seconds / 60.0);
        if (seconds < 60) return seconds > 0 ? Math.round(seconds) + "s" : "0h";
        long h = m / 60; m %= 60;
        return h == 0 ? m + "m" : m == 0 ? h + "h" : h + "h " + m + "m";
    }

    /** "Forge time: 8h 24m each, 10 in 7 slots = 16h 48m" */
    public String forgeTime(ForgeData.Recipe r, long crafts) {
        String one = "Forge time: " + time(seconds(r));
        return crafts <= 1 ? one : one + " each, " + num(crafts) + " in " + slots() + (slots() == 1 ? " slot = " : " slots = ") + time(seconds(r, crafts));
    }

    public static String trim(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }

    public static String num(long n) { return String.format(java.util.Locale.ROOT, "%,d", n); }
}
