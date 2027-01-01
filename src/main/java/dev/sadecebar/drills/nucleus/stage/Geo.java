package dev.sadecebar.drills.nucleus.stage;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/** Collects corners of four-sided faces: place 3f, normal 4 bytes, picture 2f, color 4 bytes, material 4 bytes = 32 bytes. */
public final class Geo implements AutoCloseable {
    public static final int SIZE = 32;
    private ByteBuffer b;
    private int count;
    public final Matrix4fStack m = new Matrix4fStack(24);
    private final Matrix3f nm = new Matrix3f();
    private final Vector3f p = new Vector3f(), n = new Vector3f();
    // the paint for the next faces
    public int color = 0xFFFFFFFF, tile;
    public float own, metal, shade = 1;
    public boolean hero;
    /** keeps its color when the world is gray */
    public boolean colored;

    public Geo(int corners) { b = MemoryUtil.memAlloc(corners * SIZE); }

    public Geo clear() { count = 0; m.clear(); color = 0xFFFFFFFF; tile = 0; own = metal = 0; shade = 1; hero = colored = false; normals(); return this; }
    public int corners() { return count; }
    public boolean empty() { return count == 0; }
    public ByteBuffer data() { b.position(0).limit(count * SIZE); ByteBuffer r = b.slice(); b.limit(b.capacity()); return r.order(java.nio.ByteOrder.nativeOrder()); }
    @Override public void close() { if (b != null) MemoryUtil.memFree(b); b = null; }

    /** After every change of m. */
    public Geo normals() { m.normal(nm); return this; }
    public Geo push() { m.pushMatrix(); return this; }
    public Geo pop() { m.popMatrix(); return normals(); }
    public Geo at(double x, double y, double z) { m.translate((float) x, (float) y, (float) z); return this; }
    public Geo turn(double x, double y, double z) { m.rotateYXZ((float) Math.toRadians(y), (float) Math.toRadians(x), (float) Math.toRadians(z)); return normals(); }
    public Geo scale(double s) { m.scale((float) s); return normals(); }
    public Geo scale(double x, double y, double z) { m.scale((float) x, (float) y, (float) z); return normals(); }
    public Geo paint(int tile, int color, double own, double metal) { this.tile = tile; this.color = color; this.own = (float) own; this.metal = (float) metal; return this; }
    public Geo paint(int tile) { return paint(tile, 0xFFFFFFFF, 0, 0); }

    private static byte unit(double v) { return (byte) (int) Math.round(Math.max(0, Math.min(1, v)) * 255); }
    private static byte sign(float v) { return (byte) Math.round(Math.max(-1, Math.min(1, v)) * 127); }

    /** Adds the mirror picture of o below the water. */
    public Geo mirror(Geo o, double level) {
        for (int i = 0, n = o.count; i < n; i++) {
            int from = (i - i % 4 + 3 - i % 4) * SIZE, to = count++ * SIZE; // other way round, so the front stays the front
            if (to + SIZE > b.capacity()) b = MemoryUtil.memRealloc(b, b.capacity() * 2);
            MemoryUtil.memCopy(MemoryUtil.memAddress(o.b, 0) + from, MemoryUtil.memAddress(b, 0) + to, SIZE);
            b.putFloat(to + 4, (float) (2 * level) - b.getFloat(to + 4)).put(to + 13, (byte) -b.get(to + 13));
        }
        return this;
    }

    /** Moves everything that is already in it. */
    public Geo shift(float x, float y, float z) { for (int i = 0; i < count; i++) { int o = i * SIZE; b.putFloat(o, b.getFloat(o) + x).putFloat(o + 4, b.getFloat(o + 4) + y).putFloat(o + 8, b.getFloat(o + 8) + z); } return this; }
    public float x(int i) { return b.getFloat(i * SIZE); }
    public float y(int i) { return b.getFloat(i * SIZE + 4); }
    public float z(int i) { return b.getFloat(i * SIZE + 8); }
    /** New color and light of its own for one corner. */
    public void glow(int i, int rgb, double own) { int o = i * SIZE; b.put(o + 24, (byte) (rgb >> 16)).put(o + 25, (byte) (rgb >> 8)).put(o + 26, (byte) rgb).put(o + 29, unit(own)); }
    /** This corner belongs to the place with finished light, of this color (see Nest). */
    public void finished(int i, int rgb) { int o = i * SIZE; b.put(o + 24, (byte) (rgb >> 16)).put(o + 25, (byte) (rgb >> 8)).put(o + 26, (byte) rgb).put(o + 28, (byte) 8); }
    /** Gives everything since this corner the same light of its own. */
    public void own(int from, double own) { byte o = unit(own); for (int i = from; i < count; i++) b.put(i * SIZE + 29, o); }

    /** Already in the world. */
    public void raw(float x, float y, float z, float nx, float ny, float nz, float u, float v, int argb, byte m0, byte m1, byte m2, byte m3) {
        int o = count++ * SIZE;
        if (o + SIZE > b.capacity()) b = MemoryUtil.memRealloc(b, b.capacity() * 2);
        b.putFloat(o, x).putFloat(o + 4, y).putFloat(o + 8, z).put(o + 12, sign(nx)).put(o + 13, sign(ny)).put(o + 14, sign(nz)).put(o + 15, (byte) (hero ? 127 : colored ? 64 : 0)).putFloat(o + 16, u).putFloat(o + 20, v);
        b.put(o + 24, (byte) (argb >> 16)).put(o + 25, (byte) (argb >> 8)).put(o + 26, (byte) argb).put(o + 27, (byte) (argb >>> 24)).put(o + 28, m0).put(o + 29, m1).put(o + 30, m2).put(o + 31, m3);
    }

    public void corner(double x, double y, double z, double nx, double ny, double nz, double u, double v, double shade) {
        m.transformPosition((float) x, (float) y, (float) z, p);
        nm.transform((float) nx, (float) ny, (float) nz, n);
        float l = n.length();
        if (l > 0) n.div(l);
        raw(p.x, p.y, p.z, n.x, n.y, n.z, (float) u, (float) v, color, (byte) tile, unit(own), unit(metal), unit(shade * this.shade));
    }

    /** Four corners against the clock, seen from the front. */
    public void face(double[] a, double[] b, double[] c, double[] d) {
        double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = d[0] - a[0], vy = d[1] - a[1], vz = d[2] - a[2];
        double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, l = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-9) { vx = c[0] - a[0]; vy = c[1] - a[1]; vz = c[2] - a[2]; nx = uy * vz - uz * vy; ny = uz * vx - ux * vz; nz = ux * vy - uy * vx; l = Math.max(1e-9, Math.sqrt(nx * nx + ny * ny + nz * nz)); }
        nx /= l; ny /= l; nz /= l;
        double w = Math.sqrt(ux * ux + uy * uy + uz * uz), h = Math.sqrt(vx * vx + vy * vy + vz * vz);
        corner(a[0], a[1], a[2], nx, ny, nz, 0, h, 1); corner(b[0], b[1], b[2], nx, ny, nz, w, h, 1); corner(c[0], c[1], c[2], nx, ny, nz, w, 0, 1); corner(d[0], d[1], d[2], nx, ny, nz, 0, 0, 1);
    }

    /** The picture keeps the size of a block, however big the box is. */
    public void box(double x0, double y0, double z0, double x1, double y1, double z1) { box(x0, y0, z0, x1, y1, z1, 63); }
    /** sides: 1 down, 2 up, 4 north (-z), 8 south, 16 west (-x), 32 east */
    public void box(double x0, double y0, double z0, double x1, double y1, double z1, int sides) {
        if ((sides & 1) != 0) { corner(x0, y0, z0, 0, -1, 0, x0, z0, 1); corner(x1, y0, z0, 0, -1, 0, x1, z0, 1); corner(x1, y0, z1, 0, -1, 0, x1, z1, 1); corner(x0, y0, z1, 0, -1, 0, x0, z1, 1); }
        if ((sides & 2) != 0) { corner(x0, y1, z1, 0, 1, 0, x0, z1, 1); corner(x1, y1, z1, 0, 1, 0, x1, z1, 1); corner(x1, y1, z0, 0, 1, 0, x1, z0, 1); corner(x0, y1, z0, 0, 1, 0, x0, z0, 1); }
        if ((sides & 4) != 0) { corner(x1, y0, z0, 0, 0, -1, -x1, -y0, 1); corner(x0, y0, z0, 0, 0, -1, -x0, -y0, 1); corner(x0, y1, z0, 0, 0, -1, -x0, -y1, 1); corner(x1, y1, z0, 0, 0, -1, -x1, -y1, 1); }
        if ((sides & 8) != 0) { corner(x0, y0, z1, 0, 0, 1, x0, -y0, 1); corner(x1, y0, z1, 0, 0, 1, x1, -y0, 1); corner(x1, y1, z1, 0, 0, 1, x1, -y1, 1); corner(x0, y1, z1, 0, 0, 1, x0, -y1, 1); }
        if ((sides & 16) != 0) { corner(x0, y0, z0, -1, 0, 0, z0, -y0, 1); corner(x0, y0, z1, -1, 0, 0, z1, -y0, 1); corner(x0, y1, z1, -1, 0, 0, z1, -y1, 1); corner(x0, y1, z0, -1, 0, 0, z0, -y1, 1); }
        if ((sides & 32) != 0) { corner(x1, y0, z1, 1, 0, 0, -z1, -y0, 1); corner(x1, y0, z0, 1, 0, 0, -z0, -y0, 1); corner(x1, y1, z0, 1, 0, 0, -z0, -y1, 1); corner(x1, y1, z1, 1, 0, 0, -z1, -y1, 1); }
    }
    /** middle and half sizes */
    public void cube(double x, double y, double z, double hx, double hy, double hz) { box(x - hx, y - hy, z - hz, x + hx, y + hy, z + hz); }
    public void cube(double x, double y, double z, double h) { cube(x, y, z, h, h, h); }
}
