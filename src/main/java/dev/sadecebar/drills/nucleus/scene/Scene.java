package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.systems.CommandEncoder;
import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.Glow;
import dev.sadecebar.drills.nucleus.stage.Shot;
import dev.sadecebar.drills.nucleus.stage.Stage;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** One animation. Everything comes from the time alone. */
public abstract class Scene implements AutoCloseable {
    public final Stage stage;
    public final Actor actor;
    public final Shot shot = new Shot();
    protected final Geo g = new Geo(40000), light = new Geo(40000);
    private final Geo under = new Geo(40000);
    protected final Glow glow = new Glow(light);
    protected final List<Stage.Draw> things = new ArrayList<>();
    protected CommandEncoder encoder;
    /** 0..1.5: camera shake of the player's settings; calm = no white flashes; low = fewer sparks */
    public double shakeSetting = 1;
    public boolean calm, low;
    private double calmAt = -9;
    private boolean eased;
    /** how far from the camera a title stands: nearer when the ground is near */
    protected double titleDist = 2;

    protected Scene(Stage stage, Actor actor) { this.stage = stage; this.actor = actor; }

    public abstract double from();
    public abstract double until();
    protected abstract void frame(double t);
    /** 0..1: how fast things pass by here. The less flashing mode holds back the bright light in these parts. */
    protected double fast(double t) { return 0; }
    /** 0..1, 1 between a and b, soft at both ends inside of them */
    protected static double part(double t, double a, double b, double edge) { return dev.sadecebar.drills.nucleus.stage.K.soft(Math.min(t - a, b - t) / edge); }
    /** Makes everything that never moves. Slow, but it can run on any thread; has to be done before the first picture. */
    public abstract void build();
    private final List<Stage.Draw> own = java.util.Collections.synchronizedList(new ArrayList<>());
    protected Stage.Draw still(Geo what, boolean shadow) { Stage.Draw d = stage.still(what, null, null, shadow); own.add(d); return d; }
    /** true = all of it has reached the graphics card */
    public boolean there() { synchronized (own) { for (Stage.Draw d : own) if (!d.there()) return false; } return true; }

    public final void draw(CommandEncoder e, double t, com.mojang.blaze3d.textures.GpuTextureView out) {
        encoder = e;
        g.clear(); light.clear(); things.clear(); shot.reset();
        shot.time = t;
        frame(t);
        if (calm) { double f = fast(t); shot.ruby = 1; shot.rubyDim = 0; shot.rubyShare = 0.8; if (f > 0.01) shot.top = 0.3 / f; }
        boolean ease = calm || shot.ease > 0; // how much of the new light counts: by time, not by pictures. Nothing to remember = all of it
        if (ease) shot.calm = !eased || t < calmAt || t - calmAt > 0.5 ? 1 : Math.max(1e-4, 1 - Math.exp((calmAt - t) / Math.max(1e-4, calm ? 0.60 : 0.12 * shot.ease)));
        eased = ease; calmAt = t;
        if (!g.empty()) things.add(stage.moving(e, g, null, null, true));
        if (shot.water) { // the same once more, upside down
            if (!g.empty()) things.add(stage.moving(e, under.clear().mirror(g, shot.waterLevel), null, null, false));
            light.mirror(light, shot.waterLevel);
        }
        stage.render(e, shot, things, light.empty() ? null : stage.moving(e, light, null, null, false), out);
    }

    /** Has to be called when the camera is fixed and before anything glows. */
    protected void lens() {
        Vector3f d = new Vector3f(shot.look).sub(shot.cam).normalize(), r = new Vector3f(d).cross(0, 1, 0).normalize(), u = new Vector3f(r).cross(d);
        glow.look(shot.cam, r, u);
    }
    protected void camera(double x, double y, double z, double lx, double ly, double lz, double lens) { shot.cam.set(x, y, z); shot.look.set(lx, ly, lz); shot.lens = lens; }
    /** strength 1 = hard hit */
    protected void shake(double t, double strength, double speed) {
        double s = strength * strength * shakeSetting * (calm ? 0.35 : 1);
        if (s <= 0) return;
        float dist = shot.cam.distance(shot.look);
        shot.cam.add((float) (n(t, speed, 1) * s * 0.16), (float) (n(t, speed, 2) * s * 0.2), (float) (n(t, speed, 3) * s * 0.10));
        shot.look.add((float) (n(t, speed, 4) * s * 0.035 * dist), (float) (n(t, speed, 5) * s * 0.045 * dist), (float) (n(t, speed, 6) * s * 0.02 * dist));
        shot.roll += n(t, speed, 7) * s * 3.2;
    }
    private static double n(double t, double speed, int k) { return dev.sadecebar.drills.nucleus.stage.K.wave(t * speed + k * 37.7, k); }

    @Override public void close() { synchronized (own) { for (Stage.Draw d : own) stage.drop(d); own.clear(); } g.close(); light.close(); under.close(); }
}
