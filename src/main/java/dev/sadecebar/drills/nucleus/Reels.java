package dev.sadecebar.drills.nucleus;

import java.util.ArrayList;
import java.util.List;

/**
 * The loot of a Frozen Corpse rolls before it can be seen: every thing stands on a small wheel, and the wheels stop one after the other. The one in the middle stops last, on the "???".
 * Which wheel stops when, and what rolls by, never depends on what is inside.
 */
final class Reels {
    /** seconds: here the wheels stop, some of them together when there are many; the one of the "???"; from here on it shakes, its first knock is the stop of the last other wheel, its second one the stop of its own */
    static final double[] STOPS = {0.70, 0.92, 1.14, 1.36, 1.58};
    static final double LAST = 1.58, HIDDEN = 2.02, SHAKES = 1.30;
    /** how fast it rolls at the end, and how much faster before that: things per second */
    private static final double SLOW = 4.2, FAST = 3.0;
    private static final double STEP = 62, HIGH = 0.66; // degrees from one thing to the next one, how far away from the middle they come and go

    /** What rolls by. The things nearest to the end are always the same, so nothing can be read from them. */
    private static final String[] THINGS = {"SKELETON_KEY", "UMBER_KEY", "FROZEN_SCUTE", "GLACITE_JEWEL", "CAGED_WISP", "FLAWLESS_ONYX_GEM", "GOBLIN_EGG_BLUE", "REFINED_TUNGSTEN", "FLAWLESS_AQUAMARINE_GEM", "SUSPICIOUS_SCRAP", "TUNGSTEN_KEY",
            "FLAWLESS_PERIDOT_GEM", "GLACITE_AMALGAMATION", "GOBLIN_EGG_RED", "FLAWLESS_CITRINE_GEM", "REFINED_UMBER"};
    /** Heads are whole blocks, they would look bigger than everything else. */
    private static final java.util.Set<String> HEADS = java.util.Set.of("FROZEN_SCUTE", "CAGED_WISP");
    private record Passing(LootModel model, double size) {}
    private final List<Passing> things = new ArrayList<>();
    private double[] stops = {};

    /** The models of the things that roll by, those that have a picture. */
    Reels() { for (String id : THINGS) { LootModel m = LootModel.of(Loot.stack(id)); if (m != null) things.add(new Passing(m, HEADS.contains(id) ? 0.72 : 0.92)); } }

    /** From left to right. */
    void plan(List<LootLayout.Spot> spots) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < spots.size(); i++) if (spots.get(i).kind() != LootLayout.HIDDEN) l.add(i);
        l.sort(java.util.Comparator.comparingDouble(i -> spots.get(i).x()));
        stops = new double[spots.size()];
        java.util.Arrays.fill(stops, HIDDEN);
        for (int k = 0; k < l.size(); k++) stops[l.get(k)] = STOPS[l.size() == 1 ? STOPS.length - 1 : (int) Math.round(k * (STOPS.length - 1.0) / (l.size() - 1))];
    }
    /** When all of them stand still. */
    double end() { double e = 0; for (double s : stops) e = Math.max(e, s); return e; }
    double stop(int i) { return i < stops.length ? stops[i] : 0; }

    /** What stands on the wheel at the end: draws it when it comes in. */
    interface Prize { void draw(double y, double size, double tilt); }

    /** Wheel number i at the time t. x y = its middle. */
    void draw(List<LootPicture.Thing> to, int i, double t, double x, double y, double size, double turn, double tilt, Prize prize) {
        double left = stop(i) - t, at = SLOW * left + FAST * left * left; // this many things are still to come
        for (int k = (int) Math.max(0, Math.ceil(at - 90 / STEP)); k <= at + 90 / STEP; k++) {
            double a = Math.toRadians((k - at) * STEP), big = Math.cos(a), dy = Math.sin(a) * HIGH * size; // they come from above and go down
            if (big < 0.06) continue;
            if (k == 0) prize.draw(y - dy, big, Math.toDegrees(-a));
            if (k == 0 || things.isEmpty()) continue;
            Passing p = things.get(k <= 3 ? Math.min(k - 1, things.size() - 1) : Math.floorMod(i * 5 + k, things.size()));
            to.add(new LootPicture.Thing(p.model, x, y - dy, size * p.size * big, turn, tilt - Math.toDegrees(a), 0));
        }
    }
    /** It stops hard and springs a little: how far down it still is, as a part of its size. */
    double spring(int i, double t) { double q = t - stop(i); return q <= 0 || q > 0.6 ? 0 : 0.085 * Math.sin(q * 38) * Math.exp(-q / 0.075); }
    /** 1 when it stops, then less and less */
    double flash(int i, double t) { double q = t - stop(i); return q < 0 ? 0 : Math.exp(-q / 0.16); }
}
