package dev.sadecebar.drills.nucleus.stage;

/** Curves and fixed random numbers. Everything in a scene is worked out from the time alone, so any moment can be drawn at any time. */
public final class K {
    private K() {}
    public static double cut(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
    /** 0 before a, 1 after b */
    public static double go(double t, double a, double b) { return cut((t - a) / (b - a)); }
    public static double soft(double x) { x = cut(x); return x * x * (3 - 2 * x); }
    public static double soft(double t, double a, double b) { return soft(go(t, a, b)); }
    public static double out(double x) { x = 1 - cut(x); return 1 - x * x * x; }
    public static double out5(double x) { x = 1 - cut(x); return 1 - x * x * x * x * x; }
    public static double in(double x) { x = cut(x); return x * x * x; }
    /** starts and stops very gently */
    public static double inOut2(double x) { x = cut(x); return x * x * x * (x * (6 * x - 15) + 10); }
    public static double inOut(double x) { x = cut(x); return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2; }
    /** goes a little too far and comes back */
    public static double back(double x, double much) { x = cut(x) - 1; return x * x * ((much + 1) * x + much) + 1; }
    public static double mix(double a, double b, double k) { return a + (b - a) * k; }
    /** quick up at t0, then dies away */
    public static double hit(double t, double t0, double fade) { return t < t0 ? 0 : Math.exp(-(t - t0) / fade); }
    public static double rnd(int i, int k) { int h = i * 374761393 + k * 668265263; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000; }
    public static double rnd(int i, int k, double a, double b) { return a + (b - a) * rnd(i, k); }
    /** smooth noise -1..1 */
    public static double wave(double t, int k) { int i = (int) Math.floor(t); double f = t - i; f = f * f * f * (f * (f * 6 - 15) + 10); return mix(rnd(i, k), rnd(i + 1, k), f) * 2 - 1; }
    public static int mixColor(int a, int b, double k) { k = cut(k); int r = 0; for (int s = 0; s < 24; s += 8) r |= (int) Math.round(mix(a >> s & 255, b >> s & 255, k)) << s; return r; }
}
