package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.K;

/** The one shake of everything that is about to open: of the "???" on the screen and of the egg. Two and a half seconds, harder and harder. It never knows what is inside. */
public final class Rattle {
    private Rattle() {}
    /** seconds, and when it knocks */
    public static final double LONG = 2.5;
    public static final double[] KNOCKS = {0.28, 0.72, 1.10, 1.40, 1.65, 1.86, 2.05, 2.21, 2.35, 2.46};

    /** 0..1: how hard it is by now */
    public static double power(double q) { return Math.pow(K.cut(q / LONG), 1.6); }
    /** how strong the last knock still is, 0..1 */
    public static double knock(double q) { double k = 0; for (int i = 0; i < KNOCKS.length; i++) k = Math.max(k, K.hit(q, KNOCKS[i], 0.07) * strong(i)); return k; }
    private static double strong(int i) { return 0.35 + 0.65 * i / (KNOCKS.length - 1); }
    /** to the side and up, as part of its size */
    public static double x(double q) { return q <= 0 || q > LONG ? 0 : 0.045 * power(q) * K.wave(q * 26, 41) + 0.05 * swing(q); }
    public static double y(double q) { return q <= 0 || q > LONG ? 0 : 0.030 * power(q) * K.wave(q * 29, 42) + 0.055 * knock(q); }
    /** degrees */
    public static double tilt(double q) { return q <= 0 || q > LONG ? 0 : 2.4 * power(q) * K.wave(q * 24, 43) + 15 * swing(q); }
    private static double swing(double q) { double k = 0; for (int i = 0; i < KNOCKS.length; i++) if (q >= KNOCKS[i]) k += (i % 2 == 0 ? 1 : -1) * strong(i) * Math.exp(-(q - KNOCKS[i]) / 0.085) * Math.cos((q - KNOCKS[i]) * 30); return k; }
    /** 0..1: how far the cracks have run, a bit further with every knock */
    public static double cracks(double q) { double k = 0; for (double n : KNOCKS) k += K.out(K.go(q, n, n + 0.09)); return k / KNOCKS.length; }
}
