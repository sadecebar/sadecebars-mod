package dev.sadecebar.drills.nucleus.scene;

/** Times of the Scatha pet scene in seconds. 0 = the last hit has landed. The sounds use the same numbers. */
public final class WhenScatha {
    private WhenScatha() {}
    /** the time stands still, then it runs backwards: ten pieces, one click each; the worm slides back into the wall; the hole closes */
    public static final double CLICK = 0.50, STEP = 0.085, SLIDE = 1.42, SHUT = 2.00;
    /** something is coming: three times, each time nearer. The words, and you turn around */
    public static final double[] SQUELCH = {2.45, 3.20, 3.90};
    public static final double TURN = 2.95, TURNED = 4.20;
    /** the wall behind you explodes, it roars, you are thrown back against the end of the tunnel */
    public static final double WALL = 4.50, ROAR = 4.95, THROWN = 5.10, BACK = 5.55;
    /** slow: it rises over you, you lift the drill, the crack in its armor, you look at the drill and let it fall */
    public static final double SLOW = 5.95, LIFT = 6.45, RISEN = 7.05, CRACK = 7.35, LOOK = 8.55, DROP = 9.20, CLANG = 9.62;
    public static final double[] BEATS = {6.25, 7.10, 7.95, 8.80, 9.90, 10.70, 11.45};
    /** the gem on your open hand, the head comes near, the mouth opens around it, and then nothing */
    public static final double GEM = 9.95, NEAR = 10.55, MOUTH = 11.45, BITE = 12.10;
    /** it eats; the light comes back; it tilts its head; your hand on it */
    public static final double[] CHEW = {13.27, 13.59, 13.87};
    public static final double LIGHT = 13.66, TILT = 14.20, TOUCH = 14.85, PURR = 14.95;
    /** the light runs through it, piece by piece; the crack closes; five gems grow out of it (a Scatha is blind, it has no eyes) */
    public static final double BOOM = 16.10, SEG = 16.22, SEGSTEP = 0.11, HEAL = 17.10, GEMS = 17.50, GEMSTEP = 0.10;
    /** up on its back, through the stone, out into the giant cave */
    public static final double JUMP = 18.40, RIDE = 18.60, OUT = 20.90, SHRINK = 22.30;
    /** small now: one round, against your head, then it stays before you; the words */
    public static final double LEDGE = 22.55, BUMP = 24.05, SIT = 24.75, TITLE = 25.10, END = 28.30, FADE = 0.50;
}
