package dev.sadecebar.drills.nucleus;

import java.util.HashMap;
import java.util.Map;

/**
 * Remembers which special drops the mod knows about already, so the same one never gets a second cutscene.
 * The server writes its own line ("ALLOY! [MVP+] Name just found a Divan's Alloy!") sometimes more than half a minute after the loot.
 * That line is not a second drop: a real second one has its own loot lines. It stays known when the player changes the world or the server.
 */
final class Already {
    private Already() {}
    /** milliseconds: so long a line or an item in the bag is still about the same drop; so long after a line its loot can still come */
    private static final long SAME = 600_000, LOOT = 60_000;
    private static final Map<String, Long> KNOWN = new HashMap<>(), ALONE = new HashMap<>();

    static void add(String id) { KNOWN.put(id, System.currentTimeMillis()); }
    static boolean has(String id) { Long t = KNOWN.get(id); return t != null && System.currentTimeMillis() - t < SAME; }

    /** Only the line told about it, its loot never came. */
    static void alone(String id) { add(id); ALONE.put(id, System.currentTimeMillis()); }
    /** Now its loot came after all: has the line shown it already? */
    static boolean shownAlone(String id) { Long t = ALONE.remove(id); return t != null && System.currentTimeMillis() - t < LOOT; }
}
