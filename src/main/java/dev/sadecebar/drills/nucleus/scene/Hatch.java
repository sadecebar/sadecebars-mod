package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.K;

/** How the egg hatches: it shakes and cracks, rests, shakes and cracks more, rests, and the third time it does not stop until it bursts. The times are those of the scene. The same for both pets. */
final class Hatch {
    private Hatch() {}
    /** when something inside knocks, how hard, and how far the cracks have run then */
    static final double[] KNOCKS = {5.20, 5.44, 5.70, 6.70, 6.90, 7.12, 7.36, 8.20, 8.40, 8.58, 8.74, 8.88, 9.01, 9.13, 9.24, 9.33};
    static final double[] STRONG = {0.40, 0.45, 0.55, 0.55, 0.62, 0.68, 0.75, 0.72, 0.76, 0.80, 0.84, 0.88, 0.91, 0.94, 0.97, 1.00};
    static final double[] CRACKS = {0.10, 0.17, 0.26, 0.34, 0.41, 0.48, 0.56, 0.62, 0.68, 0.74, 0.80, 0.85, 0.90, 0.94, 0.97, 1.00};

    /** the trembling between the knocks, 0..1 */
    static double power(double t) { return 0.30 * K.soft(t, 5.10, 5.35) * (1 - K.soft(t, 5.80, 6.15)) + 0.48 * K.soft(t, 6.55, 6.85) * (1 - K.soft(t, 7.45, 7.80)) + K.soft(t, 8.05, WhenDragon.BURST); }
    /** how strong the last knock still is, 0..1 */
    static double knock(double t) { double k = 0; for (int i = 0; i < KNOCKS.length; i++) k = Math.max(k, K.hit(t, KNOCKS[i], 0.08) * STRONG[i]); return k; }
    /** to the side and up, in blocks, and degrees */
    static double x(double t) { return 0.034 * power(t) * K.wave(t * 26, 41) + 0.045 * swing(t); }
    static double y(double t) { return 0.022 * power(t) * K.wave(t * 29, 42) + 0.050 * knock(t); }
    static double tilt(double t) { return 2.0 * power(t) * K.wave(t * 24, 43) + 14 * swing(t); }
    private static double swing(double t) { double k = 0; for (int i = 0; i < KNOCKS.length; i++) if (t >= KNOCKS[i]) k += (i % 2 == 0 ? 1 : -1) * STRONG[i] * Math.exp(-(t - KNOCKS[i]) / 0.10) * Math.cos((t - KNOCKS[i]) * 28); return k; }
    /** 0..1: how far the cracks have run, a bit further with every knock */
    static double cracks(double t) { double k = 0; for (int i = 0; i < KNOCKS.length; i++) k = K.mix(k, CRACKS[i], K.out(K.go(t, KNOCKS[i], KNOCKS[i] + 0.12))); return k; }
}
