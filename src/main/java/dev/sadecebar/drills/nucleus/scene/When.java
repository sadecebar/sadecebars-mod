package dev.sadecebar.drills.nucleus.scene;

/** The whole timing of Divan's Alloy in one table, in seconds. The picture uses it, and nucleus/snd/alloy.py reads the same numbers out of this file for the sound. */
final class When {
    private When() {}
    /** The music beats every 0.35 seconds: the forge, the mold, the hammer, both hits, the last climb and the BOOM lie on it. */
    static final double
            LIGHT = 0.45,   // the lamp starts to burn
            STEP = 0.90,    // first step, then one step every PACE seconds
            PACE = 0.62,
            HALL = 3.20,    // cut: the two stone dwarfs
            WALL = 5.40,    // cut: the hand
            HAND = 5.90,    // it touches the stone
            CRACK1 = 6.05, CRACK2 = 6.50, CRACK3 = 6.84, // the gold line starts, runs, runs fast
            OPEN = 7.05,    // cut: the wall opens
            FORGE = 8.80,   // cut: the forge. The short version starts here
            TIP = 8.90,     // the crucible starts to tip
            POUR = 9.50,    // gold comes over the lip
            CLOSE = 10.55,  // cut: the mold
            STOP = 11.25,   // last gold leaves the lip
            PRESS = 11.95,  // cut: under the hammer
            DROP = 12.30,   // the last drop lands
            HIT1 = 13.00,
            TWO = 13.70,    // cut
            HIT2 = 14.40,
            HIGH = 15.10,   // cut: the hammer goes up, higher than ever
            BLACK = 16.35,  // nothing
            BOOM = 16.85,   // the third and last press
            SHOW = 17.90,   // cut: the hammer lifts
            HERO = 19.50,   // cut: you hold it
            TITLE = 21.05,
            SHINE = 22.10,  // one soft light runs over the bar
            OUT = 22.90, END = 23.50;
}
