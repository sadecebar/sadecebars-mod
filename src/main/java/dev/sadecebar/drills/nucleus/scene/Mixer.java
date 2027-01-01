package dev.sadecebar.drills.nucleus.scene;

import com.google.gson.Gson;
import net.minecraft.client.sounds.JOrbisAudioStream;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Puts the sound of a scene together from the player's own game files and one small file with self-made sounds.
 * The numbers beside it say which file is heard when, how fast, how dull, how loud and with how much echo. Runs beside the game, takes about a second or two.
 */
final class Mixer {
    interface Files { InputStream open(String name) throws IOException; }

    // ---- the numbers
    private static final class Plan { int length; double back, ceiling, rumble; float[] limit; int[] silence; List<Group> groups; }
    private static final class Group { float[] curve; List<Event> events; List<Glide> glides; }
    /** f file, p pitch, s first sample, n samples, lo hi filters, off where in it, at where in the track, l r loudness, e echo, env curve */
    private static final class Event { String f; double p, lo, hi; int s, n, off, at; float l, r, e; float[] env; }
    private static final class Glide { String f; int raw, roll, first, at; float l, r, e; float[] speed; List<Band> bands; }
    private static final class Band { double lo, hi; float g; float[] env; }

    private static final int RATE = Track.RATE;
    /** two channels as one row of complex numbers: left = re, right = im */
    record Wave(float[] l, float[] r, int rate) { int length() { return l.length; } }

    private final Files files;
    private final Map<String, Wave> raws = new HashMap<>(), cuts = new HashMap<>();
    private Mixer(Files files) { this.files = files; }

    /** own and echo can be null */
    static short[] mix(InputStream numbers, InputStream own, InputStream echo, Files files) throws IOException {
        Plan p;
        try (var r = new InputStreamReader(numbers, StandardCharsets.UTF_8)) { p = new Gson().fromJson(r, Plan.class); }
        return new Mixer(files).run(p, own == null ? new Wave(new float[0], new float[0], RATE) : read(own), echo == null ? null : read(echo));
    }

    private short[] run(Plan p, Wave own, Wave echo) throws IOException {
        int n = p.length;
        float[] l = new float[n], r = new float[n];
        Room room = echo == null ? null : new Room(echo, (float) p.back);
        for (Group g : p.groups) {
            float[] dl = new float[n], dr = new float[n], wl = new float[n], wr = new float[n];
            for (Event e : g.events) {
                Wave w = cut(e);
                Line env = new Line(e.env);
                int len = Math.min(env.end + 1, Math.min(n - e.at, w.length() - e.off));
                for (int i = 0; i < len; i++) {
                    float k = env.at(i), a = w.l[e.off + i] * k * e.l, b = w.r[e.off + i] * k * e.r;
                    dl[e.at + i] += a; dr[e.at + i] += b; wl[e.at + i] += a * e.e; wr[e.at + i] += b * e.e;
                }
            }
            for (Glide e : g.glides) glide(e, dl, dr, wl, wr);
            if (room != null) room.add(wl, wr, dl, dr);
            Line c = new Line(g.curve);
            for (int i = 0; i < n; i++) { float k = c.at(i); l[i] += dl[i] * k; r[i] += dr[i] * k; }
        }
        raws.clear(); cuts.clear();
        filter(l, r, p.rumble, 0, RATE);
        short[] out = new short[n * 2];
        Line lim = new Line(p.limit);
        float top = (float) p.ceiling;
        for (int i = 0; i < n; i++) {
            float k = lim.at(i);
            if (p.silence != null && i >= p.silence[0] && i < p.silence[1]) { lim.at(i); continue; }
            float a = l[i] * k, b = r[i] * k;
            if (i < own.length()) { a += own.l[i]; b += own.r[i]; }
            out[2 * i] = (short) Math.round(Math.max(-top, Math.min(top, a)) * 32767);
            out[2 * i + 1] = (short) Math.round(Math.max(-top, Math.min(top, b)) * 32767);
        }
        return out;
    }

    // ---- one sound of the game

    /** A stereo row out of an ogg file, 1 = full. */
    static Wave read(InputStream file) throws IOException {
        if (file == null) throw new IOException("a sound file is missing");
        try (JOrbisAudioStream in = new JOrbisAudioStream(new BufferedInputStream(file))) {
            int ch = in.getFormat().getChannels();
            float[][] x = {new float[1 << 16]};
            int[] n = {0};
            while (in.readChunk(f -> { if (n[0] == x[0].length) x[0] = Arrays.copyOf(x[0], n[0] * 2); x[0][n[0]++] = f; })) { }
            int m = n[0] / ch;
            float[] l = new float[m], r = ch == 1 ? l : new float[m];
            for (int i = 0; i < m; i++) { l[i] = x[0][i * ch]; if (ch > 1) r[i] = x[0][i * ch + 1]; }
            return new Wave(l, r, (int) in.getFormat().getSampleRate());
        }
    }
    private Wave raw(String name) throws IOException {
        Wave w = raws.get(name);
        if (w == null) raws.put(name, w = read(files.open(name)));
        return w;
    }

    /** The part of a file that is used, already in its speed and filtered. */
    private Wave cut(Event e) throws IOException {
        String key = e.f + "|" + e.p + "|" + e.s + "|" + e.n + "|" + e.lo + "|" + e.hi;
        Wave w = cuts.get(key);
        if (w != null) return w;
        Wave x = raw(e.f);
        double step = x.rate * e.p / RATE;
        float[] a = x.l, b = x.r;
        if (step > 1.02) { a = a.clone(); b = b.clone(); filter(a, b, 0, -x.rate / 2.0 / step, x.rate); } // no mirror tones when it gets faster
        float[] l = new float[e.n], r = new float[e.n];
        int last = a.length - 1;
        for (int k = 0; k < e.n; k++) { // smooth curve through four points
            double t = (e.s + k) * step;
            int i = Math.min((int) t, last - 1), i0 = Math.max(0, Math.min(last, i - 1)), i1 = Math.max(0, Math.min(last, i)), i2 = Math.min(last, i + 1), i3 = Math.min(last, i + 2);
            float f = (float) (t - i);
            l[k] = a[i1] + 0.5f * f * (a[i2] - a[i0] + f * (2 * a[i0] - 5 * a[i1] + 4 * a[i2] - a[i3] + f * (3 * (a[i1] - a[i2]) + a[i3] - a[i0])));
            r[k] = b[i1] + 0.5f * f * (b[i2] - b[i0] + f * (2 * b[i0] - 5 * b[i1] + 4 * b[i2] - b[i3] + f * (3 * (b[i1] - b[i2]) + b[i3] - b[i0])));
        }
        if (e.lo > 0 || e.hi > 0) filter(l, r, e.lo, e.hi, RATE);
        cuts.put(key, w = new Wave(l, r, RATE));
        return w;
    }

    /** One wind that is played faster and faster, and gets brighter with it. */
    private void glide(Glide e, float[] dl, float[] dr, float[] wl, float[] wr) throws IOException {
        Wave x = raw(e.f);
        if (e.raw == 0 && x.rate != RATE) { Event q = new Event(); q.f = e.f; q.p = 1; q.n = (int) (x.length() * (double) RATE / x.rate); x = cut(q); }
        Line speed = new Line(e.speed);
        int n = speed.end + 1, last = x.length() - 1;
        float[] a = new float[n], b = new float[n];
        double pos = e.first;
        for (int k = 0; k < n; k++) {
            pos += speed.at(k);
            int i = Math.min((int) pos, last - 1);
            float f = (float) Math.min(1, pos - i);
            a[k] = x.l[i] + (x.l[i + 1] - x.l[i]) * f;
            if (e.roll > 0) { int m = last + 1, u = Math.floorMod(i - e.roll, m), v = Math.floorMod(i + 1 - e.roll, m); b[k] = x.l[u] + (x.l[v] - x.l[u]) * f; }
            else b[k] = x.r[i] + (x.r[i + 1] - x.r[i]) * f;
        }
        for (Band q : e.bands) {
            float[] l = a.clone(), r = b.clone();
            filter(l, r, q.lo, q.hi, RATE);
            Line env = new Line(q.env);
            for (int k = 0; k < n && e.at + k < dl.length; k++) {
                float g = env.at(k) * q.g, u = l[k] * g * e.l, v = r[k] * g * e.r;
                dl[e.at + k] += u; dr[e.at + k] += v; wl[e.at + k] += u * e.e; wr[e.at + k] += v * e.e;
            }
        }
    }

    /** A curve made of straight lines: sample, value, sample, value. Has to be asked in rising order. */
    private static final class Line {
        final float[] p; final int end; private int i;
        Line(float[] p) { this.p = p; end = (int) p[p.length - 2]; }
        float at(int x) {
            while (i + 4 <= p.length - 1 && x > p[i + 2]) i += 2;
            if (i + 3 >= p.length || x >= end) return p[p.length - 1];
            return p[i + 1] + (p[i + 3] - p[i + 1]) * (x - p[i]) / (p[i + 2] - p[i]);
        }
    }

    // ---- filters and echo, all with the same fast transform

    /** Takes away what is lower than lo and higher than hi, softly, without moving anything in time. 0 = not at all, hi negative = a hard edge there. */
    private static void filter(float[] l, float[] r, double lo, double hi, int rate) {
        int m = l.length, n = Integer.highestOneBit(m + 4095) << 1;
        Fft t = Fft.of(n);
        float[] a = Arrays.copyOf(l, n), b = Arrays.copyOf(r, n);
        t.run(a, b, false);
        for (int k = 0; k <= n / 2; k++) {
            double f = (double) k * rate / n, g = 1;
            if (lo > 0) { double q = lo / Math.max(f, 1e-3); g /= Math.sqrt(1 + q * q * q * q); }
            if (hi > 0) { double q = f / hi; g /= Math.sqrt(1 + q * q * q * q); }
            if (hi < 0 && f >= -hi) g = 0;
            float z = (float) (g / n);
            a[k] *= z; b[k] *= z;
            if (k > 0 && k < n / 2) { a[n - k] *= z; b[n - k] *= z; }
        }
        t.run(a, b, true);
        System.arraycopy(a, 0, l, 0, m);
        System.arraycopy(b, 0, r, 0, m);
    }

    /** The echo of the place. */
    private static final class Room {
        final int n, block;
        final Fft t;
        final float[] hlr, hli, hrr, hri;
        Room(Wave echo, float gain) {
            n = 1 << 19;
            block = n - echo.length() + 1;
            t = Fft.of(n);
            float[] a = Arrays.copyOf(echo.l, n), b = Arrays.copyOf(echo.r, n);
            t.run(a, b, false);
            hlr = new float[n]; hli = new float[n]; hrr = new float[n]; hri = new float[n];
            for (int k = 0; k < n; k++) { // both sides out of one transform
                int j = n - k & n - 1;
                hlr[k] = (a[k] + a[j]) * 0.5f * gain / n; hli[k] = (b[k] - b[j]) * 0.5f * gain / n;
                hrr[k] = (b[k] + b[j]) * 0.5f * gain / n; hri[k] = (a[j] - a[k]) * 0.5f * gain / n;
            }
        }
        void add(float[] wl, float[] wr, float[] ol, float[] or) {
            float[] a = new float[n], b = new float[n], c = new float[n], d = new float[n];
            for (int at = 0; at < wl.length; at += block) {
                int m = Math.min(block, wl.length - at);
                boolean empty = true;
                for (int i = 0; i < m && empty; i++) empty = wl[at + i] == 0 && wr[at + i] == 0;
                if (empty) continue;
                Arrays.fill(a, 0); Arrays.fill(b, 0);
                System.arraycopy(wl, at, a, 0, m); System.arraycopy(wr, at, b, 0, m);
                t.run(a, b, false);
                for (int k = 0; k < n; k++) {
                    int j = n - k & n - 1;
                    float lr = (a[k] + a[j]) * 0.5f, li = (b[k] - b[j]) * 0.5f, rr = (b[k] + b[j]) * 0.5f, ri = (a[j] - a[k]) * 0.5f;
                    float xr = lr * hlr[k] - li * hli[k], xi = lr * hli[k] + li * hlr[k], yr = rr * hrr[k] - ri * hri[k], yi = rr * hri[k] + ri * hrr[k];
                    c[k] = xr - yi; d[k] = xi + yr;
                }
                t.run(c, d, true);
                for (int i = 0, e = Math.min(n, ol.length - at); i < e; i++) { ol[at + i] += c[i]; or[at + i] += d[i]; }
            }
        }
    }

    /** Fast Fourier transform for lengths that are powers of two. Backwards without dividing by n. */
    private static final class Fft {
        private static Fft last;
        static synchronized Fft of(int n) { return last != null && last.n == n ? last : (last = new Fft(n)); }
        static synchronized void forget() { last = null; }
        final int n;
        private final float[] cos, sin;
        Fft(int n) {
            this.n = n;
            cos = new float[n / 2]; sin = new float[n / 2];
            for (int i = 0; i < n / 2; i++) { cos[i] = (float) Math.cos(2 * Math.PI * i / n); sin[i] = (float) Math.sin(2 * Math.PI * i / n); }
        }
        void run(float[] re, float[] im, boolean back) {
            int bits = 32 - Integer.numberOfTrailingZeros(n);
            for (int i = 0; i < n; i++) { int j = Integer.reverse(i) >>> bits; if (j > i) { float x = re[i]; re[i] = re[j]; re[j] = x; x = im[i]; im[i] = im[j]; im[j] = x; } }
            float s = back ? 1 : -1;
            for (int half = 1; half < n; half <<= 1) {
                int step = n / (2 * half);
                for (int a = 0; a < n; a += 2 * half) for (int k = 0, w = 0; k < half; k++, w += step) {
                    int p = a + k, q = p + half;
                    float c = cos[w], d = sin[w] * s, xr = re[q] * c - im[q] * d, xi = re[q] * d + im[q] * c;
                    re[q] = re[p] - xr; im[q] = im[p] - xi; re[p] += xr; im[p] += xi;
                }
            }
        }
    }
    /** The tables are only needed while something is mixed. */
    static void done() { Fft.forget(); }
}
