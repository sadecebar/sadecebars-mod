package dev.sadecebar.drills.nucleus.scene;

/** Times of the Shattered Locket scene in seconds. 0 = the "???" has sucked everything in and it is black. The sounds use the same numbers. */
public final class WhenLocket {
    private WhenLocket() {}
    /** the tunnel comes out of the dark; the light runs over a face; the giant hall; you kneel; the ice in the hand */
    public static final double LIGHT = 0.45, FACE = 4.30, HALL = 6.70, KNEEL = 10.30, CRACK = 12.50;
    /** your hand moves the ice away, every time more; the heart beats between it */
    public static final double[] BRUSH = {13.05, 13.85, 14.60, 15.30, 15.95};
    public static final double SWEEP = 0.34;
    public static final double[] BEATS = {12.75, 13.50, 14.28, 15.00, 15.65};
    /** it is free: only light, nobody sees what it is. The light runs through the hall */
    public static final double OPEN = 16.30, WALLS = 18.10;
    /** one wall after the other */
    public static final double[] WALL = {18.40, 18.90, 19.40, 19.90};
    /** the light reaches the explorers, they turn to golden dust, and all of it flies back to the middle */
    public static final double WAKE = 21.00, GOLD = 22.25, GATHER = 23.65;
    /** and then nothing: dark and silent, one last beat */
    public static final double DARK = 25.35, LAST = 26.30;
    /** THE LOCKET, the only time it is seen; the words; the end */
    public static final double POP = 26.60, TITLE = 27.60, END = 31.40, OUT = 0.60;
}
