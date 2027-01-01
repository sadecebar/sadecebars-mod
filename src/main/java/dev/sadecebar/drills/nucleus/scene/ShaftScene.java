package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.stage.*;

import org.joml.Vector3f;

/** What the scenes of the frozen corpses share: the tunnel of ice, the hall of the Vanguard, their cold light, snow, wind and breath. */
abstract class ShaftScene extends Scene {
    protected Hall hall;
    protected Stage.Draw place;
    /** blocks and heads with the pictures of the game, new in every picture */
    protected final Geo blocks = new Geo(6000);
    protected double snowFrom;

    ShaftScene(Stage stage, Actor actor) { super(stage, actor); }
    @Override public void close() { blocks.close(); super.close(); }

    // ---- the place, its light and its weather

    protected static double tunnel(double z) { return 3.4 * Math.sin((z - 20) / 7.6) * K.soft(z, 20, 30); }
    /** which way it goes there, as the turn of somebody who walks to the hall */
    protected static double way(double z) { return 180 + Math.toDegrees(Math.atan(tunnel(z - 0.5) - tunnel(z + 0.5))); }
    /** Snow in the air takes away the view: bluish and thick. */
    protected void cold(double k) { shot.fog.set(0.017f, 0.026f, 0.042f); shot.fogStart = 4; shot.fogThick = (0.7 + 0.8 * k) / 34; }
    /** cold = how much of the cold light of the place is there */
    protected void air(double cold) {
        shot.bump = 0; shot.corners = 0.5;
        shot.sky.set(0.150f, 0.158f, 0.172f).mul((float) cold); shot.ground.set(0.118f, 0.126f, 0.140f).mul((float) cold);
        shot.fog.set(0.0060f, 0.0095f, 0.0155f).mul((float) Math.max(0.12, cold)); shot.fogStart = 9; shot.fogThick = 1 / 58.0; shot.fogFall = 0; shot.fogFloor = 0;
        shot.air = 0; shot.vignette = 0.55; shot.contrast = 0.22; shot.bloom = 0.06; shot.grain = 0.015; shot.color = 1.05; shot.exposure = 1.15; shot.goldIdle = 0.0014 * cold;
    }
    protected void beam(double power, double glowing) {
        shot.key(2.2, 60, 1.6, 140, 0xDCEBFF, 1700 * power); shot.shadowTo(0.3, 0, 4.0, 19); shot.keySoft = 2.2; shot.keyOutside = 0; shot.keyBias = 0.10;
        for (int i = 0; i < 7; i++) { double a = i * 2.4, d = 1.5 * Math.sqrt(i / 7.0); glow.line(7, 1.15 + d * Math.sin(a), 27.5, 2.9 + d * Math.cos(a), 0.4 + 1.6 * d * Math.sin(a), -1.5, 3.9 + 1.6 * d * Math.cos(a), 2.3 + 0.3 * (i % 3), 0xCFE6FF, 0.040 * glowing, 1.0, i / 7.0); }
    }
    /** snow that hangs still in the air */
    protected void snow(double t, int n, int rgb, double alpha) {
        for (int i = 0; i < n; i++) { double a = K.rnd(i, 1) * 6.283, d = 15 * Math.sqrt(K.rnd(i, 2)), y = 24 * K.rnd(i, 3) - 0.10 * (t - snowFrom); glow.dot(0, d * Math.sin(a) + 0.05 * Math.sin(t + i), y, d * Math.cos(a), 0.045, rgb, alpha, 1.5, 0); }
    }
    /** Snow that the wind drives through the hall: long streaks near the camera, small ones far away, and veils that creep over the floor. power 0..1 */
    protected void storm(double t, double power, double wx, double wy, double wz) {
        double fast = Math.sqrt(wx * wx + wy * wy + wz * wz); int n = (int) ((low ? 600 : 1700) * power);
        for (int i = 0; i < n; i++) {
            double deep = i % 3 == 0 ? 5 : 15, x = box(K.rnd(i, 71) * 2 * deep + wx * t * (0.8 + 0.5 * K.rnd(i, 74)), shot.cam.x, deep), y = box(K.rnd(i, 72) * 2 * deep + wy * t, shot.cam.y, deep), z = box(K.rnd(i, 73) * 2 * deep + wz * t * (0.8 + 0.5 * K.rnd(i, 74)), shot.cam.z, deep);
            x += 0.25 * Math.sin(t * 2.3 + i); y += 0.18 * Math.sin(t * 3.1 + i * 1.7);
            if (y < 0.05 || Math.hypot(x, z) > 17.4) continue;
            double d = Math.sqrt((x - shot.cam.x) * (x - shot.cam.x) + (y - shot.cam.y) * (y - shot.cam.y) + (z - shot.cam.z) * (z - shot.cam.z)); if (d < 0.7) continue;
            flake(x, y, z, wx, wy, wz, i, 0.95 * K.cut((d - 0.7) / 1.5));
        }
        for (int i = 0; i < 70 * power; i++) { double x = box(K.rnd(i, 75) * 30 + wx * 0.7 * t, 0, 15), z = box(K.rnd(i, 76) * 30 + wz * 0.7 * t, 2, 15), e = Math.hypot(x, z); if (e > 16.5) continue; veil(x, 0.15 + 0.5 * K.rnd(i, 77), z, wx, wz, fast, i, power); }
    }
    /** The same in the tunnel, where the wind comes from the hall. */
    protected void draught(double t, double power, double a, double b) {
        for (int i = 0; i < 620 * power; i++) {
            double z = a + (K.rnd(i, 71) * (b - a) + 6.5 * t * (0.7 + 0.6 * K.rnd(i, 74))) % (b - a), x = tunnel(z) + 3.6 * (K.rnd(i, 72) - 0.5) + 0.12 * Math.sin(t * 3 + i), y = 0.1 + 3.0 * K.rnd(i, 73) + 0.10 * Math.sin(t * 4 + i * 1.7), d = Math.abs(z - shot.cam.z); if (d < 0.5) continue;
            double way = (tunnel(z + 0.5) - tunnel(z - 0.5)) * 6.5; flake(x, y, z, way + 0.6 * Math.sin(i), -0.5, 6.5, i, 0.95 * K.cut((d - 0.5) / 1.2));
        }
        for (int i = 0; i < 22 * power; i++) { double z = a + (K.rnd(i, 75) * (b - a) + 4.5 * t) % (b - a); veil(tunnel(z) + 3 * (K.rnd(i, 76) - 0.5), 0.2 + 0.5 * K.rnd(i, 77), z, 0, 5, 5, i, power * 0.8); }
    }
    protected static double box(double v, double mid, double half) { double q = (v - mid + half) % (2 * half); return (q < 0 ? q + 2 * half : q) + mid - half; }
    protected void flake(double x, double y, double z, double wx, double wy, double wz, int i, double alpha) {
        double l = 0.016 + 0.018 * K.rnd(i, 78), s = 0.009 + 0.013 * K.rnd(i, 79);
        if (i % 4 == 0) glow.dot(0, x, y, z, s * 1.5, 0xF0F7FF, alpha * 0.9, 1.3, 0); else glow.line(0, x, y, z, x + wx * l, y + wy * l, z + wz * l, s, 0xDCEBFF, alpha * 0.8, 1.1, 0);
    }
    protected void veil(double x, double y, double z, double wx, double wz, double fast, int i, double power) { double l = 2.6 + 2.4 * K.rnd(i, 80); power *= K.cut((Math.sqrt((x - shot.cam.x) * (x - shot.cam.x) + (z - shot.cam.z) * (z - shot.cam.z)) - 1.5) / 2); glow.line(7, x - wx / fast * l / 2, y, z - wz / fast * l / 2, x + wx / fast * l / 2, y + 0.15, z + wz / fast * l / 2, 0.28 + 0.4 * K.rnd(i, 81), 0xCFE2FA, 0.070 * power, 1, K.rnd(i, 82)); }
    protected void breath(double x, double y, double z, double dx, double dy, double dz, double size, double alpha) {
        for (int i = 0; i < 16; i++) { double k = i / 15.0; glow.dot(4, x + dx * k + 0.10 * size * (K.rnd(i, 1) - 0.5) * (1 + 3 * k), y + dy * k + 0.10 * size * (K.rnd(i, 2) - 0.3) * (1 + 3 * k), z + dz * k + 0.10 * size * (K.rnd(i, 3) - 0.5), size * (0.05 + 0.15 * k), 0xD6E8FF, alpha * (1 - 0.8 * k), 1.0, K.rnd(i, 4)); }
    }

    /** The cold light at the end of the tunnel. It stands still, so your shadow walks over the walls and over the frozen faces. */
    protected void daylight(double k) { shot.key(tunnel(30.5), 2.75, 30.5, 26, 0xC4DCFF, 20 * k); shot.shadowTo(tunnel(38), 0.8, 38, 100); shot.keySoft = 2.5; shot.keyOutside = 0.10; shot.keyBias = 0.03; }
    /** breath in the cold, one cloud every two seconds */
    protected void puff(double t, double x, double y, double z, double dx, double dy, double dz) { double q = (t + 0.6) % 2.0; if (q < 1.3) breath(x, y, z, dx * (0.4 + 0.8 * q), dy * (0.4 + 0.8 * q), dz * (0.4 + 0.8 * q), 0.6 + 0.6 * q, 0.13 * Math.sin(Math.PI * q / 1.3)); }
}
