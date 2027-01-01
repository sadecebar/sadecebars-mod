package dev.sadecebar.drills.nucleus.stage;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Everything about one picture that is not geometry: camera, lights, air, look. Set new for every frame. */
public final class Shot {
    public final Vector3f cam = new Vector3f(), look = new Vector3f(0, 0, -1);
    public double lens = 50, roll, time;
    public record Light(double x, double y, double z, double reach, double r, double g, double b) {}
    public final List<Light> lights = new ArrayList<>();
    public final Vector3f sky = new Vector3f(), ground = new Vector3f(), fog = new Vector3f();
    public double bump, corners, fogThick, fogFloor, fogFall, fogStart, air;
    public final Vector3f key = new Vector3f(), keyColor = new Vector3f(), keyAt = new Vector3f();
    public double keyReach, keyLens, keyOutside, keySoft, keyBias;
    public boolean shadow;
    public final Vector3f rim = new Vector3f(), rimDir = new Vector3f(0, 1, 0);
    public double rimPower;
    /** how strong lava and lamps burn */
    public double fire = 1;
    public final Vector3f shock = new Vector3f(), shockColor = new Vector3f();
    public double shockRadius, shockWide;
    /** The light of the gold in a place that knows it (see Hall): its color, how far it has come from the middle (over the floor, then up the walls; below 0 = not at all), the wall it reaches first (degrees, 0 = +z) and how much later the opposite one, how wide its edge is, how much the gold shines before */
    public final Vector3f gold = new Vector3f();
    public double goldFar, goldFirst, goldTurn, goldWide, goldIdle;
    /** Ice that grows: the place is white behind frostZ, the figure (put with part 1 or 2) is ice up to frostY, frostEdge = light of its front. Cracks run out from crackAt, crackFar blocks, in the color crack; iceGlow = how much the ice of the place shines where the gold light has come */
    public boolean frost;
    public double frostZ, frostY, frostEdge, crackFar, iceGlow;
    public final Vector3f crackAt = new Vector3f(), crack = new Vector3f();
    /** the ring runs over high and low ground alike */
    public boolean shockAll;
    public double exposure, bloom, vignette, grain, split, focus, blur, color, contrast;
    public int fade;
    public double fadeAmount, bendX, bendY, bendRadius, bendPower, bars, alpha;
    public boolean seeThrough;
    /** the world without color: down to inkHeight it is gray, inside the ball it is colored again */
    public final Vector3f inkAt = new Vector3f();
    public boolean ink;
    public double inkRadius, inkHeight, inkStreaks, inkLeft;
    /** still water that mirrors: everything has to be drawn a second time below the level, see Geo.mirror */
    public boolean water;
    public double waterLevel, waterWaves, waterClear, waterSmall;
    public final Vector3f waterColor = new Vector3f();
    public record Ripple(double x, double z, double radius, double power) {}
    public final List<Ripple> ripples = new ArrayList<>();
    /** the figure changes its look from below: up to line it is new, above lineGray it has lost its color */
    public boolean line;
    /** dark ground behind a title: how dark, what is nearer than this stays bright, how high on the screen */
    /** less flashing: how far the brightness may go to its new value in this picture, 1 = all the way, 0 = the mode is off */
    public double calm;
    /** softer light for fast parts, 0..1: ease = jumps of the light take a tenth of a second; ruby = strong red gets deeper by rubyDim and has at most rubyShare of the light; top = brightest light, 0 = off */
    public double ease, ruby, rubyDim, rubyShare, top;
    public double foot, footNear = 2.2, footHigh = 0.5;
    public double lineAt, lineGray, lineLight, lineWide;
    public final Vector3f lineColor = new Vector3f();

    /** how far the world runs past while one picture is taken. The figure (a column) and one thing (a ball) stay sharp */
    public final Vector3f move = new Vector3f(), stillAt = new Vector3f();
    public double stillX, stillZ, stillWide, stillRadius;

    public Shot() { reset(); }

    public void reset() {
        lights.clear();
        lens = 50; roll = 0;
        sky.set(0.02f, 0.025f, 0.035f); ground.set(0.012f, 0.01f, 0.01f); fog.set(0.004f, 0.005f, 0.008f);
        bump = 1.1; corners = 0.75; fogThick = 0.03; fogFloor = 0; fogFall = 0.08; fogStart = 0; air = 0.02;
        keyColor.zero(); keyReach = 20; keyLens = 90; keyOutside = 1; keySoft = 3; keyBias = 0.05; shadow = false;
        rim.zero(); rimPower = 0; fire = 1;
        gold.zero(); goldFar = -1; goldFirst = goldTurn = 0; goldWide = 4; goldIdle = 0;
        frost = false; frostZ = 1000; frostY = -1000; frostEdge = crackFar = iceGlow = 0; crack.zero(); crackAt.zero();
        shockAll = false; shockRadius = 0; shockWide = 1; shockColor.zero();
        exposure = 1; bloom = 0.09; vignette = 0.45; grain = 0.03; split = 0; focus = 5; blur = 0; color = 1.05; contrast = 0.15;
        fade = 0; fadeAmount = 0; bendPower = 0; bendRadius = 0; bendX = bendY = 0.5; bars = 0; alpha = 1; seeThrough = false;
        move.zero(); foot = 0; calm = ease = ruby = rubyDim = top = 0; rubyShare = 1; ink = water = line = false; inkRadius = inkLeft = 0; inkHeight = 1000; inkStreaks = 1; waterLevel = 0; waterWaves = 0.05; waterClear = 1; waterSmall = 0.05; waterColor.zero(); ripples.clear(); lineAt = 0; lineGray = 1000; lineLight = 0; lineWide = 0.07; lineColor.zero();
    }

    public void light(double x, double y, double z, double reach, int rgb, double power) {
        if (power <= 0.0005 || lights.size() >= 16) return;
        lights.add(new Light(x, y, z, reach, lin(rgb >> 16) * power, lin(rgb >> 8) * power, lin(rgb) * power));
    }
    public void key(double x, double y, double z, double reach, int rgb, double power) { key.set(x, y, z); keyReach = reach; keyColor.set(lin(rgb >> 16) * power, lin(rgb >> 8) * power, lin(rgb) * power); }
    public void gold(int rgb, double power, double far) { gold.set(lin(rgb >> 16) * power, lin(rgb >> 8) * power, lin(rgb) * power); goldFar = far; }
    public void crack(int rgb, double power) { crack.set(lin(rgb >> 16) * power, lin(rgb >> 8) * power, lin(rgb) * power); }
    public void shadowTo(double x, double y, double z, double lens) { keyAt.set(x, y, z); keyLens = lens; shadow = true; }
    public void rim(double x, double y, double z, int rgb, double power) { rimDir.set(x, y, z).normalize(); rim.set((float) lin(rgb >> 16), (float) lin(rgb >> 8), (float) lin(rgb)); rimPower = power; }

    static double lin(int c) { return Math.pow((c & 255) / 255.0, 2.2); }
}
