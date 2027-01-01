package dev.sadecebar.drills.nucleus;

/** Which drop of a dragon hides behind the "???": the one that stands highest in a small text file that the player can change. */
final class DragonOrder {
    private DragonOrder() {}
    static final String START = """
            # Your best dragon drop hides behind the "???". The best one stands at the top.
            # Write a part of the name of the item. The number is the size of the effect: 1 small, 2 bigger, 3 biggest.
            # Things that are not in this list (fragments, pearls, essence) are shown at once.
            Ender Dragon = 3
            Dye = 3
            Power VII = 3
            Aspect of the Dragons = 3
            Dragon Horn = 2
            Dragon Claw = 2
            Dragon Chestplate = 1
            Dragon Leggings = 1
            Dragon Scale = 1
            Dragon Helmet = 1
            Dragon Boots = 1
            Travel Scroll = 1
            """;
    private static final OrderFile FILE = new OrderFile("sadecebar-dragon-order.txt", START);
    /** 0 small, 1 bigger, 2 biggest */
    static int effect(String name) { return FILE.effect(name); }

    /** The best thing of this loot, or null when there is nothing to be excited about. */
    static Loot.Entry best(Loot l) {
        Loot.Entry b = null; int at = OrderFile.NOWHERE;
        for (Loot.Entry e : l.entries) { int p = e.special() != null && e.special().dragon() ? -1 : FILE.place(e.name()); if (p < at) { at = p; b = e; } }
        return b;
    }
}
