package dev.sadecebar.drills.track;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Decides what is really new. The same item can be seen up to three times: in the loot lines of a corpse, in the inventory and in the message about the sacks.
 * So everything new waits a moment, and what is known from somewhere else already is taken off. Only numbers in and out, no game classes.
 */
final class TrackCount {
    /** Milliseconds: a new item waits so long for the loot lines it may belong to; the sacks tell about an item so long after it came. */
    static final long WAIT = 3000, SACKS = 45_000, CORPSE = 60_000;

    /** One thing to write down. corpse = the type when it is the loot of a corpse, else null. sack = out of a message about the sacks. */
    record Entry(long at, String corpse, boolean sack, Map<String, Long> items, long powder) {}
    private static final class Known {
        final String id; long n; final long until;
        Known(String id, long n, long until) { this.id = id; this.n = n; this.until = until; }
    }

    private final Function<String, TrackItems.Made> recipe;
    private final Predicate<String> gem;
    private final Deque<Entry> waiting = new ArrayDeque<>();
    private final List<Known> known = new ArrayList<>();

    TrackCount(Function<String, TrackItems.Made> recipe, Predicate<String> gem) { this.recipe = recipe; this.gem = gem; }

    /**
     * So many of these are no profit: bought, crafted, taken out of a sack, or written down already. They come soon, or came into the inventory a moment ago.
     * The sacks always tell later about them, so what a message about the sacks has told before is something else.
     */
    void known(String id, long n, long now, long forMs) {
        for (Entry e : waiting) {
            if (n <= 0) return;
            long have = e.corpse == null && !e.sack && now - e.at <= WAIT ? e.items.getOrDefault(id, 0L) : 0;
            if (have <= 0) continue;
            long take = Math.min(have, n);
            e.items.put(id, have - take);
            n -= take;
        }
        if (n > 0) known.add(new Known(id, n, now + forMs));
    }

    /** What is left of n after everything that is known already. */
    private long fresh(String id, long n, long now) {
        for (Iterator<Known> i = known.iterator(); i.hasNext(); ) {
            Known k = i.next();
            if (now > k.until) { i.remove(); continue; }
            if (n <= 0 || !k.id.equals(id)) continue;
            long take = Math.min(k.n, n);
            n -= take;
            if ((k.n -= take) == 0) i.remove();
        }
        return n;
    }

    private void add(Map<String, Long> m, boolean sack, long now) { m.values().removeIf(v -> v == 0); if (!m.isEmpty()) waiting.add(new Entry(now, null, sack, m, 0)); }

    /** New in the inventory, and not out of a menu. */
    Map<String, Long> came(Map<String, Long> items, long now) {
        Map<String, Long> m = new HashMap<>();
        items.forEach((id, n) -> { long f = fresh(id, n, now); if (f > 0) m.put(id, f); });
        add(m, false, now);
        return m;
    }

    /** Gone from the inventory: into a sack, thrown away, or put together by a compactor. When it turns up again it is not new. */
    void gone(String id, long n, long now) { known.add(new Known(id, n, now + SACKS)); }

    /**
     * One message about the sacks. What was taken out is no loss. Only when the sack itself has made something bigger of it, both sides count:
     * 576 Hard Stone less and one Enchanted Hard Stone more. Gems are only put together by the player: then neither side counts.
     * What the player has crafted is known from the chat: it is no profit, and what it was made of stays counted as it was mined.
     */
    Map<String, Long> sacks(Map<String, Long> more, Map<String, Long> less, long now) {
        Map<String, Long> m = new HashMap<>(), crafted = new HashMap<>();
        more.forEach((id, n) -> { long f = fresh(id, n, now); if (f > 0) m.put(id, f); crafted.put(id, n - f); });
        for (String id : List.copyOf(m.keySet())) {
            TrackItems.Made r = recipe.apply(id);
            long used = r == null ? 0 : less.getOrDefault(r.from(), 0L), made = r == null || used % r.many() != 0 ? 0 : used / r.many();
            made = Math.max(0, made - crafted.get(id)); // these are off already
            if (made == 0 || made > m.get(id)) continue;
            if (gem.test(id)) m.merge(id, -made, Long::sum);
            else m.merge(r.from(), -made * r.many(), Long::sum);
        }
        add(m, true, now);
        return m;
    }

    /** The loot lines of a corpse. The things themselves come into the inventory or the sacks as well. */
    void corpse(String type, Map<String, Long> items, long powder, long now) {
        items.forEach((id, n) -> known(id, n, now, CORPSE));
        waiting.add(new Entry(now, type, false, new HashMap<>(items), powder));
    }

    /** What is sure by now. hold = something is still a surprise on the screen, then nothing may be told. */
    List<Entry> ready(long now, boolean hold) {
        List<Entry> l = new ArrayList<>();
        if (hold) return l;
        waiting.removeIf(e -> (e.corpse != null || now - e.at > WAIT) && l.add(e));
        return l;
    }
    boolean waits() { return !waiting.isEmpty(); }
}
