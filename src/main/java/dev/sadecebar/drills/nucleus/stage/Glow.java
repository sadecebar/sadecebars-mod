package dev.sadecebar.drills.nucleus.stage;

import org.joml.Vector3f;

/** Everything that only adds light: sparks, dust, beams, rays, rings. Faces turn to the camera by themselves. */
public final class Glow {
    public final Geo g;
    /** keeps its color when the world is gray */
    public boolean always;
    private final Vector3f cam = new Vector3f(), right = new Vector3f(), up = new Vector3f();

    public Glow(Geo g) { this.g = g; }

    public void look(Vector3f cam, Vector3f right, Vector3f up) { this.cam.set(cam); this.right.set(right); this.up.set(up); }

    static int argb(double a, int rgb) { return (int) Math.round(Math.max(0, Math.min(1, a)) * 255) << 24 | rgb & 0xFFFFFF; }
    private static byte unit(double v) { return (byte) (int) Math.round(Math.max(0, Math.min(1, v)) * 255); }

    private void quad(int kind, double power, double seed, int c, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float u1, float v0, float v1) {
        byte k = (byte) kind, p = unit(power / 16), s = unit(seed), w = (byte) (always ? 255 : 0);
        g.raw(ax, ay, az, 0, 0, 1, u0, v0, c, k, p, s, w); g.raw(bx, by, bz, 0, 0, 1, u1, v0, c, k, p, s, w); g.raw(cx, cy, cz, 0, 0, 1, u1, v1, c, k, p, s, w); g.raw(dx, dy, dz, 0, 0, 1, u0, v1, c, k, p, s, w);
    }

    /** kind 0 square spark, 1 soft ball, 4 dust */
    public void dot(int kind, double x, double y, double z, double size, int rgb, double alpha, double power, double seed) {
        if (alpha <= 0.003 || size <= 0) return;
        float s = (float) size, X = (float) x, Y = (float) y, Z = (float) z, rx = right.x * s, ry = right.y * s, rz = right.z * s, ux = up.x * s, uy = up.y * s, uz = up.z * s;
        quad(kind, power, seed, argb(alpha, rgb), X - rx - ux, Y - ry - uy, Z - rz - uz, X + rx - ux, Y + ry - uy, Z + rz - uz, X + rx + ux, Y + ry + uy, Z + rz + uz, X - rx + ux, Y - ry + uy, Z - rz + uz, -1, 1, -1, 1);
    }

    /** A thin strip between two points that always shows its broad side. kind 0 = streak of a fast spark, 2 = beam */
    public void line(int kind, double x0, double y0, double z0, double x1, double y1, double z1, double wide, int rgb, double alpha, double power, double seed) {
        if (alpha <= 0.003) return;
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, cx = cam.x - (x0 + x1) / 2, cy = cam.y - (y0 + y1) / 2, cz = cam.z - (z0 + z1) / 2;
        double sx = dy * cz - dz * cy, sy = dz * cx - dx * cz, sz = dx * cy - dy * cx, l = Math.sqrt(sx * sx + sy * sy + sz * sz), len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-6) return;
        sx *= wide / l; sy *= wide / l; sz *= wide / l;
        float v1 = kind == 2 ? (float) len : 1, v0 = kind == 2 ? 0 : -1;
        quad(kind, power, seed, argb(alpha, rgb), (float) (x0 - sx), (float) (y0 - sy), (float) (z0 - sz), (float) (x0 + sx), (float) (y0 + sy), (float) (z0 + sz), (float) (x1 + sx), (float) (y1 + sy), (float) (z1 + sz), (float) (x1 - sx), (float) (y1 - sy), (float) (z1 - sz), -1, 1, v0, v1);
    }

    /** An even piece of light with four corners (x, y) at the depth z. */
    public void plain(double[] a, double[] b, double[] c, double[] d, double z, int rgb, double power, double alpha) {
        if (alpha <= 0.003) return;
        float q = (float) z;
        quad(0, power, 0, argb(alpha, rgb), (float) a[0], (float) a[1], q, (float) b[0], (float) b[1], q, (float) c[0], (float) c[1], q, (float) d[0], (float) d[1], q, 0, 0, 0, 0);
    }

    /** A fan of light rays behind something, flat to the camera. */
    public void rays(double x, double y, double z, double size, int n, double turn, int rgb, double alpha, double power, long seed) {
        java.util.Random r = new java.util.Random(seed);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + (r.nextDouble() - 0.5) * 0.5 + turn * (r.nextBoolean() ? 1 : -0.6), w = 0.03 + 0.10 * r.nextDouble(), len = size * (0.45 + 0.75 * r.nextDouble());
            double c0 = Math.cos(a - w), s0 = Math.sin(a - w), c1 = Math.cos(a + w), s1 = Math.sin(a + w);
            float[] p = {(float) (x + (right.x * c0 + up.x * s0) * len), (float) (y + (right.y * c0 + up.y * s0) * len), (float) (z + (right.z * c0 + up.z * s0) * len), (float) (x + (right.x * c1 + up.x * s1) * len), (float) (y + (right.y * c1 + up.y * s1) * len), (float) (z + (right.z * c1 + up.z * s1) * len)};
            quad(3, power, 0, argb(alpha * (0.5 + 0.5 * r.nextDouble()), rgb), (float) x, (float) y, (float) z, (float) x, (float) y, (float) z, p[3], p[4], p[5], p[0], p[1], p[2], -1, 1, 0, 1);
        }
    }

    /** A clear line around x, y, z, always as wide as this (in blocks), whatever the radius is. */
    public void line(double x, double y, double z, double radius, double wide, int rgb, double alpha, double power) {
        float r = (float) (radius / 0.82), X = (float) x, Y = (float) y, Z = (float) z;
        quad(6, power, Math.max(1.0 / 255, Math.min(1, wide / r * 4)), argb(alpha, rgb), X - r, Y, Z + r, X + r, Y, Z + r, X + r, Y, Z - r, X - r, Y, Z - r, -1, 1, -1, 1);
    }

    /** Flat ring on the ground. */
    public void ring(double x, double y, double z, double radius, int rgb, double alpha, double power) {
        float r = (float) (radius / 0.82), X = (float) x, Y = (float) y, Z = (float) z;
        quad(6, power, 0, argb(alpha, rgb), X - r, Y, Z + r, X + r, Y, Z + r, X + r, Y, Z - r, X - r, Y, Z - r, -1, 1, -1, 1);
    }

    /** Box made of light with bright edges, uses the matrix of g. */
    public void ghost(double x0, double y0, double z0, double x1, double y1, double z1, int rgb, double alpha, double power) {
        double[][][] f = {{{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}, {0, 0, 1}}, {{x1, y0, z0}, {x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {0, 0, -1}}, {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}, {0, 1, 0}},
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {0, -1, 0}}, {{x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {1, 0, 0}}, {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}, {-1, 0, 0}}};
        g.tile = 5; g.own = (float) (power / 16); g.metal = 0; g.color = argb(alpha, rgb);
        double[][] uv = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (double[][] q : f) for (int i = 0; i < 4; i++) g.corner(q[i][0], q[i][1], q[i][2], q[4][0], q[4][1], q[4][2], uv[i][0], uv[i][1], 1);
    }
}
