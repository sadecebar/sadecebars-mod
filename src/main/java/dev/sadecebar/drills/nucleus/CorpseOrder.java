package dev.sadecebar.drills.nucleus;

/**
 * Which thing of a Frozen Corpse hides behind the "???": the one that stands highest in the file of the player, and if none of them is there the rarest one.
 * A Vanguard corpse always has a "???", the others only when there is something good in them.
 */
final class CorpseOrder {
    private CorpseOrder() {}
    private static final OrderFile FILE = new OrderFile("sadecebar-corpse-order.txt", """
            # Your best corpse drop hides behind the "???". The best one stands at the top.
            # Write a part of the name of the item. The number is the size of the effect: 1 small, 2 bigger, 3 biggest.
            # Lapis, Umber and Tungsten corpses have a "???" only for good loot: this list, plates, everything purple or better and the Ice Cold book.
            # A Vanguard corpse always has one: when nothing of this list is in it, its rarest item.
            Frostbitten Dye = 3
            Shattered Locket = 3
            Caged Wisp = 3
            Skeleton Key = 3
            Frozen Scute = 3
            Dead Man's Chestplate = 2
            """, "# When nothing of this list is in a corpse, its rarest item hides behind the \"???\".\n");
    /** Only blue, but worth more than anything purple. The best one first. */
    private static final java.util.List<String> PLATES = java.util.List.of("TUNGSTEN_PLATE", "UMBER_PLATE", "MITHRIL_PLATE");
    /** Blue too, and worth more than the key of the corpse. */
    private static final String BOOK = "ICE_COLD;1";
    static int effect(Loot.Entry e) { return FILE.place(e.name()) != OrderFile.NOWHERE ? FILE.effect(e.name()) : e.rank() >= 4 || plate(e) ? 1 : 0; }
    private static boolean plate(Loot.Entry e) { return e.id() != null && PLATES.contains(e.id()); }
    /** How good it is in a corpse that is not a Vanguard. 0 = nothing to be excited about */
    private static int good(Loot.Entry e) { return plate(e) ? 90 - PLATES.indexOf(e.id()) : e.rank() >= 3 ? 10 * e.rank() : BOOK.equals(e.id()) ? 1 : 0; }

    /** null = there is no "???" */
    static Loot.Entry best(Loot l) {
        Loot.Entry b = null; int at = OrderFile.NOWHERE;
        for (Loot.Entry e : l.entries) { int p = FILE.place(e.name()); if (p < at) { at = p; b = e; } }
        if (b != null) return b;
        if (!"VANGUARD".equals(l.corpse)) {
            for (Loot.Entry e : l.entries) if (good(e) > 0 && (b == null || good(e) >= good(b))) b = e;
            return b;
        }
        for (Loot.Entry e : l.entries) if (e.rank() > 0 && (b == null || e.rank() >= b.rank())) b = e;
        return b;
    }
}
