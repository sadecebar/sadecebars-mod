package dev.sadecebar.drills.nucleus.scene;

/** The whole timing of the Jade Dye in one table, in seconds. The picture uses it, and nucleus/snd/jade.py reads the same numbers for the sound. One beat is half a second. */
final class WhenJade {
    private WhenJade() {}
    static final double
            DRAIN = 1.20,   // the color starts to run down the walls
            LOSS = 3.10,    // cut: you, closer
            GONE = 4.00,    // you have lost your color too
            TICK = 4.50,    // one drop of water
            TIP = 5.50,     // cut: the tip of the great crystal. The short version starts here
            FALL = 6.20,    // the jade drop lets go
            LAND = 7.50,    // it meets its own mirror picture
            BOOTS = 8.00, LEGS = 9.00, CHEST = 10.00, HELM = 11.00, // LEGS is also a cut
            BLOOM = 12.00,  // cut: the whole cave
            HERO = 13.50,   // cut: you in jade
            TITLE = 14.25,
            LAST = 15.50,   // one drop of water, like at the start
            OUT = 15.90, END = 16.50;
}
