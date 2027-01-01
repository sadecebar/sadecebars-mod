package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.Glow;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Shot;
import dev.sadecebar.drills.nucleus.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/** The start of every special run. The ordinary drops stand there as always, then they tremble, everything goes silent, one crack, dark.
 * It must not tell what comes: this class does not know which scene follows, and its light, color, place, times and sound are always the same. */
final class Trick implements AutoCloseable {
    /** seconds: the crack jumps open, it is dark, the scene may start */
    static final double CRACK = 0.42, DARK = 0.56, END = 0.78;
    private record Piece(double x0, double y0, double x1, double y1, double from, double to, double wide) {}
    private record Splinter(double[] a, double[] b, double[] c, double[] d, double from, double light) {}
    private final List<Splinter> splinters = new ArrayList<>();
    private final List<Piece> pieces = new ArrayList<>();
    private final Geo light = new Geo(4000);
    private final Glow glow = new Glow(light);
    private final Shot shot = new Shot();

    private static final double AX = 0, AY = 0.13; // where it breaks, a little above the crosshair

    /** One crack away from the middle: corners, and how far each of them is from the middle. */
    private static final class Crack {
        final List<double[]> p = new ArrayList<>(); // x, y, distance
        double[] at(double d) {
            for (int i = 1; i < p.size(); i++) if (p.get(i)[2] >= d) { double[] a = p.get(i - 1), b = p.get(i); double k = (d - a[2]) / (b[2] - a[2]); return new double[]{K.mix(a[0], b[0], k), K.mix(a[1], b[1], k)}; }
            return null;
        }
        double end() { return p.get(p.size() - 1)[2]; }
    }
    private Crack crack(java.util.Random r, double x, double y, double from, double a, double end, double wide) {
        Crack c = new Crack();
        c.p.add(new double[]{x, y, from});
        for (double d = from; d < end; ) {
            double to = Math.min(end, d + (0.10 + 0.32 * r.nextDouble()) * (0.35 + d)), nx = x + Math.cos(a) * (to - d), ny = y + Math.sin(a) * (to - d);
            pieces.add(new Piece(x, y, nx, ny, d, to, wide * (1 - 0.8 * (d + to) / 2 / end)));
            c.p.add(new double[]{nx, ny, to});
            x = nx; y = ny; d = to;
            a += (r.nextDouble() - 0.5) * 0.24;
        }
        return c;
    }
    /** Broken glass: straight sharp lines away from one point in uneven steps, some split in two, and slanted ones between them cut out splinters. A few splinters catch the light. */
    Trick(long seed) {
        java.util.Random r = new java.util.Random(seed);
        int n = 9;
        double[] gap = new double[n]; double sum = 0;
        for (int i = 0; i < n; i++) sum += gap[i] = 0.45 + 1.25 * r.nextDouble();
        List<Crack> all = new ArrayList<>();
        double a = r.nextDouble() * 6.283;
        for (int i = 0; i < n; i++) {
            double end = i % 3 == 0 ? 1.5 : 0.35 + 0.85 * r.nextDouble();
            Crack c = crack(r, AX, AY, 0, a, end, 0.0026);
            all.add(c);
            double step = gap[i] / sum * 6.283;
            if (step > 0.62) { // room for a second one that splits off
                double d = 0.10 + 0.25 * r.nextDouble();
                double[] q = c.at(Math.min(d, end * 0.6));
                Crack f = crack(r, q[0], q[1], Math.min(d, end * 0.6), a + step * (0.40 + 0.2 * r.nextDouble()), Math.min(1.5, 0.45 + 0.9 * r.nextDouble()), 0.0018);
                f.p.addAll(0, c.p.stream().filter(k -> k[2] < Math.min(d, end * 0.6)).toList());
                all.add(f);
            }
            a += step;
        }
        for (int i = 0; i < all.size(); i++) {
            Crack c = all.get(i), q = all.get((i + 1) % all.size());
            double d = 0.028 + 0.03 * r.nextDouble(), e = d;
            double[] pc = null, pq = null;
            while (true) {
                double u = d * (0.82 + 0.40 * r.nextDouble()), w = e * (0.82 + 0.40 * r.nextDouble()); // never at the same distance on both sides, that would be a web
                double[] x = c.at(u), y = q.at(w);
                if (x == null || y == null) break;
                double near = Math.max(u, w), long_ = Math.hypot(x[0] - y[0], x[1] - y[1]);
                if (long_ < 0.55 && r.nextDouble() < (d < 0.12 ? 0.95 : 0.62)) {
                    pieces.add(new Piece(x[0], x[1], y[0], y[1], near + 0.10, near + 0.10 + long_ * 0.9, 0.0011));
                    if (pc != null && r.nextDouble() < 0.34) splinters.add(new Splinter(pc, x, y, pq, near + 0.12, 0.25 + 0.75 * r.nextDouble()));
                    pc = x; pq = y;
                } else pc = pq = null;
                double step = 1.7 + 1.1 * r.nextDouble();
                d *= step; e *= step;
            }
        }
    }

    /** How far the drop number i jumps, in pixels of the screen. high = the height of the window */
    static void tremble(double q, int i, double high, double[] xy) {
        double k = K.in(K.go(q, 0, CRACK)), far = high * 0.0075 * k;
        double hit = K.hit(q, CRACK, 0.10) * high * 0.012;
        xy[0] = K.wave(q * 34 + i * 7.1, 11) * far + K.wave(q * 9 + i * 3.3, 12) * hit;
        xy[1] = K.wave(q * 37 + i * 5.7, 13) * far + K.wave(q * 9 + i * 4.9, 14) * hit;
    }
    /** how black everything is */
    static double dark(double q) { return K.soft(q, CRACK + 0.07, DARK); }

    /** Only the light of the crack, to be laid over the game. */
    void draw(CommandEncoder e, Stage stage, double q, GpuTextureView out) {
        shot.reset();
        shot.seeThrough = true; shot.lens = 50; shot.cam.set(0, 0, 0); shot.look.set(0, 0, -1);
        shot.fogThick = 0; shot.air = 0; shot.vignette = 0; shot.grain = 0; shot.bloom = 0.05;
        light.clear();
        glow.look(shot.cam, new org.joml.Vector3f(1, 0, 0), new org.joml.Vector3f(0, 1, 0));
        double open = K.out(K.go(q, CRACK, CRACK + 0.06)) * 1.60, gone = 1 - K.soft(q, DARK - 0.04, END - 0.06), flash = K.hit(q, CRACK, 0.10);
        for (Piece p : pieces) {
            if (p.from >= open) continue;
            double k = Math.min(1, (open - p.from) / (p.to - p.from)), x1 = K.mix(p.x0, p.x1, k), y1 = K.mix(p.y0, p.y1, k), w = p.wide * (0.85 + 0.4 * flash);
            glow.line(2, p.x0, p.y0, -1, x1, y1, -1, w, 0xE6F0FF, 0.95 * gone, 3.2, 0);
        }
        for (Splinter p : splinters) if (p.from < open) glow.plain(p.a, p.b, p.c, p.d, -1, 0xC8DCF0, 1, p.light * (0.040 + 0.10 * flash) * gone);
        stage.render(e, shot, List.of(), light.empty() ? null : stage.moving(e, light, null, null, false), out);
    }

    @Override public void close() { light.close(); }
}
