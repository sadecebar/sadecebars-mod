package dev.sadecebar.drills.nucleus.scene;

/** The whole timing of the Quick Claw in one table, in seconds. The picture uses it, and nucleus/snd/claw.py reads the same numbers for the sound. */
final class WhenClaw {
    private WhenClaw() {}
    static final double
            EYES = 0.70,    // two eyes open in the dark
            BLINK = 1.75,
            NARROW = 2.25,  // they get small: it is going to strike
            RIP = 2.50, RIP2 = 3.15, RIP3 = 3.80, // three claws tear the dark open. The short version starts at RIP
            BURST = 4.25,   // the wall gives way
            RUN = 4.55,     // cut: the tunnel
            SIDE = 6.35,    // cut: beside you
            FRONT = 8.20,   // cut: in front of you
            LEAP = 9.50,    // cut: slow motion
            LAST = 11.00,   // the last slash, short white, cut to the hall
            LAND = 11.50,   // the claw lands in the dust
            TITLE = 12.15,
            PET = 12.70,    // you and the pet look up
            COUNT = 12.70, COUNTED = 13.40, // the bonus counts up
            OUT = 14.00, END = 14.60;
    /** the slashes in the tunnel: each comes sooner than the one before and gives more gems */
    static final double[] SLASH = {5.38, 6.60, 7.35, 7.95, 8.42, 8.80, 9.12};
    static final double[] BREAK = {5.66, 6.66, 7.40, 7.99, 8.45, 8.83, 9.15};
    static final int[] GEMS = {1, 2, 4, 7, 11, 16, 24};
}
