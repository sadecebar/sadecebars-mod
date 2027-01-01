package dev.sadecebar.drills.nucleus.scene;

/** Times of the Ender Dragon pet scene in seconds. 0 = the "???" has sucked everything in and it is black. The sounds use the same numbers. */
public final class WhenDragon {
    private WhenDragon() {}
    /** dark with one deep breath, then the nest */
    public static final double LIGHT = 0.50;
    /** you have reached the altar, the camera goes on to the egg and is there; the glass over it fills with light */
    public static final double ALTAR = 3.20, THERE = 5.30, BEAM = 3.90;
    /** the egg cracks in three steps, see {@link Hatch}, and bursts */
    public static final double BURST = 9.40;
    /** everything stands still */
    public static final double STILL = 9.70;
    /** THE EYES OPEN. Up to KNOWN nothing depends on epic or legendary */
    public static final double OPEN = 10.40, KNOWN = 10.70;
    /** epic: the wave of light, the way around you, the words */
    public static final double E_WAVE = KNOWN, E_FLY = 12.40, E_LAND = 14.20, E_NAME = 13.85, E_TITLE = 14.50, E_END = 16.75;
    /** legendary: the purple breaks, the golden wave, the way around you, the words */
    public static final double G_BREAK = 11.10, G_WAVE = 11.50, G_FLY = 13.70, G_LAND = 15.50, G_NAME = 15.15, G_TITLE = 15.80, G_END = 18.35;
    /** the picture goes at the end */
    public static final double OUT = 0.50;
}
