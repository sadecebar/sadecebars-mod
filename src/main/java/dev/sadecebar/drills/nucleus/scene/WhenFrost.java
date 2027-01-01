package dev.sadecebar.drills.nucleus.scene;

/** Times of the Frostbitten Dye scene in seconds. 0 = the "???" has sucked everything in and it is black. The sounds use the same numbers. */
public final class WhenFrost {
    private WhenFrost() {}
    /** out of the dark: you walk, the lamps behind you go out; you turn around; the last lamp near you; the white wall comes */
    public static final double LIGHT = 0.45, LOOK = 4.80, WALL = 6.10;
    public static final double[] OFF = {0.2, 1.90, 2.90, 3.90}; // the lamps behind you, from far to near
    public static final double LAST_LAMP = 5.50;
    /** you run; it has you; the boots */
    public static final double RUN = 8.10, CAUGHT = 11.60;
    public static final double[] GRAB = {12.00, 12.75};
    /** the ice climbs, in jumps with loud cracks; it closes over your head */
    public static final double CLIMB = 13.50, OVER = 17.40;
    public static final double[] UP = {13.90, 14.80, 15.70, 16.60};
    /** the heart: slower and slower, the last one; then nothing */
    public static final double[] BEATS = {13.70, 14.55, 15.55, 16.75, 18.10, 19.60};
    /** close to the frozen face; the eyes; the cracks */
    public static final double FACE = 21.20, EYES = 22.10;
    public static final double[] CRACK = {22.90, 23.60, 24.10};
    /** you break out; you walk out of the mist, every step dyes one piece; you stand; the dye; the crown; the words; the end */
    public static final double BOOM = 24.60, MIST = 26.90, STAND = 31.60, DYE = 31.90, CROWN = 32.60, TITLE = 33.40, END = 37.20, OUT = 0.60;
    public static final double[] STEP = {27.80, 28.70, 29.60, 30.50};
}
