package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Nest;
import dev.sadecebar.drills.nucleus.stage.Pose;
import dev.sadecebar.drills.nucleus.stage.Stage;
import dev.sadecebar.drills.nucleus.stage.Voxels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import static dev.sadecebar.drills.nucleus.scene.WhenDragon.*;

/**
 * ENDER DRAGON: in the Dragon's Nest that comes ready-made with the mod, always the same; only you are put into it. You walk up to the altar, the camera goes past you to the egg, the egg shakes and cracks
 * three times, each time more, it bursts, a black shape rises and opens its eyes. If it is epic or legendary is asked for the first time at KNOWN, there is nothing before that could give it away.
 */
public final class DragonScene extends Scene {
    private static final int COLD = 0xD8F4FF, EYE_LIGHT = 0x5CF0C8, PURPLE = 0xB43CFF, PINK = 0xF07CF5, GOLD = 0xFFAE1E, HONEY = 0xFFE3A0;
    private static final Identifier SKY = Identifier.withDefaultNamespace("textures/environment/end_sky.png");
    private static final RenderType CRYSTAL = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png"));
    private final BooleanSupplier rarity;
    private Boolean known;
    private Nest nest;
    private Stage.Draw near, distant;
    private final Geo blocks = new Geo(4000), skies = new Geo(64), glass = new Geo(9000);
    private double[] glassWhen;
    private final PetShape pet;
    private final Pose pose = new Pose();
    private final ModelPart crystal = EndCrystalModel.createBodyLayer().bakeRoot();
    private final Voxels egg = Egg.cubes();
    private final double[] crack = new double[16 * 16 * 16];
    /** where you start and STOP on the way to the altar, how high the egg stands, where the pet rises to */
    private static final double FROM = 10.6, STOP = 5.0, LAST = 6.4, EGG_Y = Nest.EGG, PET_Y = EGG_Y + 1.45;

    /** legendary = asked once, when the eyes are open */
    public DragonScene(Stage stage, Actor actor, ItemStack head, BooleanSupplier legendary) {
        super(stage, actor);
        rarity = legendary; pet = new PetShape(head); titleDist = 1.3;
    }

    @Override public void build() {
        nest = new Nest();
        Geo b = new Geo(280000);
        nest.put(b, 0);
        for (Nest.Frame f : nest.frames) { b.push().at(f.x(), 0, f.z()).turn(0, f.turn(), 0).at(-0.5, 0, -0.5); int c = b.corners(); Nest.model(b, nest.frame, null, "eye", 0, 1); for (; c < b.corners(); c++) b.finished(c, 0xB4A6B8); b.pop(); }
        near = stage.still(b, Nest.atlas(), Nest.sharp(), true); mine.add(near);
        b.clear(); nest.put(b, 1);
        distant = stage.still(b, Nest.atlas(), Nest.sharp(), false); mine.add(distant);
        b.close();
        nest.put(glass, 2);
        glassWhen = new double[glass.corners()];
        for (int i = 0; i < glassWhen.length; i++) { double x = glass.x(i), y = glass.y(i), z = glass.z(i); boolean beam = Math.abs(x) < 1.01 && Math.abs(z) < 1.01; glassWhen[i] = beam ? -1 - Math.max(0, y) : Math.sqrt(x * x + y * y + z * z); }
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) crack[(y * 16 + z) * 16 + x] = Egg.crack(x, y, z);
    }
    private final List<Stage.Draw> mine = java.util.Collections.synchronizedList(new ArrayList<>());
    @Override public boolean there() { synchronized (mine) { for (Stage.Draw d : mine) if (!d.there()) return false; } return super.there(); }
    @Override public void close() { synchronized (mine) { for (Stage.Draw d : mine) stage.drop(d); mine.clear(); } blocks.close(); skies.close(); glass.close(); super.close(); }

    @Override public double from() { return 0; }
    @Override public double until() { return known == null || known ? G_END : E_END; }
    private boolean gold(double t) { if (t < KNOWN) return false; if (known == null) known = rarity.getAsBoolean(); return known; }

    // ---- where the camera stands: angle (0 = from the steps), how far from the middle, how high
    private static double c3(double[] c) { return Math.hypot(c[0], c[2]); }
    private static double[] spot(double angle, double far, double y) { double a = Math.toRadians(angle); return new double[]{Math.sin(a) * far, y, Math.cos(a) * far}; }
    private static double foot(double z) { return Nest.way(z); }
    private static final double SIDE = 16;

    // ---- the picture
    @Override protected double fast(double t) { return part(t, BURST - 0.05, OPEN + 0.05, 0.08); }
    @Override protected void frame(double t) {
        pet.ready(); if (t > BURST - 0.1) pet.decide();
        things.add(near); things.add(distant);
        boolean gold = gold(t);
        double wave = gold ? G_WAVE : E_WAVE, fly = gold ? G_FLY : E_FLY;
        blocks.clear();
        if (t < BURST) hatch(t); else if (t < KNOWN) shape(t); else if (t < fly) reveal(t, gold, wave); else beside(t, gold);
        if (!blocks.empty()) things.add(stage.moving(encoder, blocks, Nest.atlas(), Nest.sharp(), true));
        shine(t, gold, wave); sky(t, gold, wave);
        if (t < LIGHT + 0.55) { shot.fade = 0; shot.fadeAmount = 1 - K.soft(t, LIGHT, LIGHT + 0.55); }
        double end = gold ? G_END : E_END; if (t > KNOWN && t > end - OUT) shot.alpha = 1 - K.soft(t, end - OUT, end);
    }

    private static float c(int rgb, int s) { return (float) Math.pow((rgb >> s & 255) / 255.0, 2.2); }
    /** The light and the air of the End as the game has it. */
    private void end(double t) {
        shot.bump = 0; shot.corners = 0.35;
        shot.sky.set(0.235f, 0.215f, 0.245f); shot.ground.set(0.150f, 0.132f, 0.160f);
        shot.fog.set(0.0115f, 0.0065f, 0.0165f);
        shot.fogStart = 16; shot.fogThick = 1 / 62.0; shot.fogFall = 0; shot.fogFloor = 0;
        shot.air = 0; shot.vignette = 0.42; shot.contrast = 0.20; shot.bloom = 0.035; shot.grain = 0.015; shot.color = 1.08; shot.exposure = 1.0;
        shot.key(9, 62, 16, 140, 0xE9DFFF, 900); shot.shadowTo(0, 0, 1, 34); shot.keySoft = 2.0; shot.keyOutside = 1; shot.keyBias = 0.12;
        glow.always = false;
    }
    /** the sky picture of the game around everything; gold runs over it with the wave */
    private void sky(double t, boolean gold, double wave) {
        if (Minecraft.getInstance().level == null) return;
        double k = gold ? K.soft(t, wave + 0.10, wave + 1.30) : 0, p = !gold && t > wave ? K.soft(t, wave, wave + 0.4) * (0.35 + 0.65 * K.hit(t, wave + 0.4, 0.9)) : 0;
        int rgb = K.mixColor(K.mixColor(0x282828, 0x4A2A6A, p), 0xC8842C, k);
        Nest.sky(skies, 110, rgb, 1 / 16.0);
        skies.shift(shot.cam.x, shot.cam.y, shot.cam.z); // it moves with the camera
        things.add(stage.moving(encoder, skies, Minecraft.getInstance().getTextureManager().getTexture(SKY).getTextureView(), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST), false));
        if (k > 0) { shot.fog.lerp(new Vector3f(0.26f, 0.105f, 0.018f), (float) (0.9 * k)); shot.fogThick *= 1 - 0.45 * k; }
        if (p > 0) shot.fog.lerp(new Vector3f(0.075f, 0.022f, 0.13f), (float) (0.8 * p));
    }
    /** The glass of the place: always a faint light in it. The beam over the altar fills with light when you are at the altar, the crystals when the wave of the reveal reaches them. */
    private void shine(double t, boolean gold, double wave) {
        double rise = 60 * K.in(K.go(t, BEAM, BEAM + 1.10)), after = t > KNOWN ? 1 : 0, fall = 1 - 0.75 * K.soft(t, Hatch.KNOCKS[7], BURST);
        int color = gold ? 0xFFB22E : 0xA636FF, beam = K.mixColor(0x7C2FD0, 0xB45CFF, 0.5);
        for (int i = 0; i < glassWhen.length; i++) {
            double w = glassWhen[i], own; int rgb;
            if (w < 0) { // the beam and the floor under the egg
                double y = -1 - w, on = K.soft((rise - y) / 3) * fall, edge = Math.exp(-Math.pow((rise - y) / 2.2, 2)) * (rise > 0 && rise < 60 ? 1 : 0);
                rgb = beam; own = (y < 2 ? 0.020 : 0.010) + (y < 2 ? 0.012 : 0.030) * on + 0.20 * edge;
                if (after > 0) { double q = t - wave, k = K.soft(q / 0.2 - y / 60); rgb = K.mixColor(rgb, color, k); own = K.mix(own, 0.10 + 0.25 * K.hit(q, 0, 0.4), k); }
            } else {
                double q = after > 0 ? t - wave - w / speed(gold) : -1, k = K.soft(q / 0.12);
                rgb = k > 0 ? K.mixColor(0x8A35DC, color, k) : 0x8A35DC; own = 0.011 + k * ((gold ? 0.060 : 0.085) + 0.22 * K.hit(q, 0, 0.35));
            }
            glass.glow(i, rgb, own);
        }
        things.add(stage.moving(encoder, glass, Nest.atlas(), Nest.sharp(), false));
        if (rise > 0 && t < BURST) { double y = Math.min(rise, 60); glow.line(2, 0, EGG_Y + 0.6, 0, 0, y, 0, 1.3, 0xB45CFF, 0.20 * fall, 1.3, 0); glow.line(2, 0, EGG_Y + 0.6, 0, 0, y, 0, 0.35, 0xE6C8FF, 0.28 * fall, 2.0, 0); if (rise < 60) glow.dot(1, 0, y, 0, 2.4, 0xD8A8FF, 0.45, 1.5, 0); }
    }
    /** purple dust that floats up, square like in the game. still = how long it has stood still */
    private void motes(double t, double x0, double y0, double z0, double wide, int n, double power) {
        for (int i = 0; i < (low ? n / 3 : n); i++) {
            double u = K.rnd(i, 710) + t * K.rnd(i, 711, 0.05, 0.16), f = u - Math.floor(u), y = y0 + 4.2 * f, x = x0 + wide * K.rnd(i, 712, -1, 1) + 0.25 * Math.sin(t * 0.9 + i), z = z0 + wide * K.rnd(i, 713, -1, 1) + 0.25 * Math.cos(t * 0.7 + 2 * i);
            glow.dot(0, x, y, z, K.rnd(i, 714, 0.014, 0.036), K.mixColor(0xC24CFF, 0x7A2AD8, K.rnd(i, 715)), power * Math.sin(Math.PI * f), 2.6, 0);
        }
    }
    /** the eyes in the frames: always there, a quiet light */
    private void eyes(double t, double level) {
        for (int i = 0; i < nest.frames.size(); i++) {
            Nest.Frame f = nest.frames.get(i); double on = level * (0.42 + 0.06 * Math.sin(t * 1.3 + i * 0.8)), y = 1.02;
            blocks.push().at(f.x(), 0, f.z()).turn(0, f.turn(), 0).at(-0.5, 0, -0.5); Nest.model(blocks, nest.frame, "eye", null, 0.045 * on, 0.35 + 0.65 * on); blocks.pop();
            glow.dot(1, f.x(), y, f.z(), 0.62, EYE_LIGHT, 0.17 * on, 1.2, 0);
            shot.light(f.x(), y + 0.35, f.z(), 2.6, EYE_LIGHT, 0.50 * on);
        }
    }
    /** the egg on the altar, open = how far the cracks have run */
    private void shell(double t, double open) {
        double tilt = Hatch.tilt(t), dx = Hatch.x(t), dy = Hatch.y(t), breath = 1 + 0.18 * Math.sin(t * 5.2);
        egg.part = open <= 0 ? null : (x, y, z) -> crack[(y * 16 + z) * 16 + x] > open;
        g.push().at(dx, EGG_Y + dy, 0).turn(0, 0, tilt).at(-0.5, 0, -0.5).normals(); egg.draw(g, 1 / 16.0); g.pop();
        if (open > 0) { // white light inside, always white
            g.push().at(dx, EGG_Y + dy + 0.03, 0).turn(0, 0, tilt).normals(); g.paint(0, 0xFFF4F8FF, (0.22 + 0.62 * open) * breath, 0);
            g.box(-0.36, 0.04, -0.36, 0.36, 0.62, 0.36); g.box(-0.29, 0, -0.29, 0.29, 0.77, 0.29); g.box(-0.22, 0.7, -0.22, 0.22, 0.84, 0.22); g.pop();
        }
    }
    private void you(double x, double z, double turn) { pose.x = x; pose.z = z; pose.y = foot(z); pose.turn = turn; }
    /** you stand in front of the altar and look at it */
    private void wait(double t) { double b = Math.sin(t * 1.9); pose.set(new Pose()); you(0, STOP, 180); pose.rArm = 4 + b; pose.lArm = 2 - b; pose.rOut = pose.lOut = 7; pose.rElbow = pose.lElbow = 11; pose.rLegOut = pose.lLegOut = 4; pose.headX = 4; pose.lean = 1.5; }

    /** the light of the place steps back for something that shines */
    private void dim(double k) { float f = (float) (1 - k); shot.sky.mul(f); shot.ground.mul(f); shot.keyColor.mul(f); }

    // ---- 1: one long shot: you walk to the altar, the camera goes past you to the egg, and the egg hatches
    private void hatch(double t) {
        double all = FROM - STOP, k = K.go(t, 0.1, ALTAR + 0.25), z = K.mix(FROM, STOP, k), f = foot(z);
        if (k < 1) { pose.set(new Pose()); pose.walk(k * Math.max(2, Math.round(all / 0.95)), 0.82, 1 - 0.5 * K.soft(k, 0.92, 1)); you(0, z, 180); pose.headX = -3; } else wait(t);
        actor.begin(); actor.put(pose, 0); actor.end(encoder, stage, things, Double.NaN);
        double open = Hatch.cracks(t), kn = Hatch.knock(t), e = K.soft(t, LIGHT, ALTAR), near = K.inOut2(K.go(t, ALTAR - 0.7, THERE)), in = K.go(t, ALTAR, BURST);
        double wx = K.mix(1.75, 1.50, e), wy = f + K.mix(0.95, 1.15, e), wz = z + K.mix(2.7, 2.3, e); double[] c = spot(K.mix(33, 25, in), K.mix(2.75, 1.80, in), EGG_Y + K.mix(0.98, 0.74, in));
        camera(K.mix(wx, c[0], near), K.mix(wy, c[1], near), K.mix(wz, c[2], near), K.mix(K.mix(0.80, 0.55, e), 0, near), K.mix(f + K.mix(1.85, 2.00, e), EGG_Y + 0.47, near), K.mix(z - 3, 0, near), K.mix(60, 50, near));
        shake(t, 0.40 * kn * kn + 0.22 * Hatch.power(t) * near, 14);
        lens(); end(t); dim(near * (0.60 + 0.16 * open)); shell(t, open); eyes(t, 1 - near * (0.45 + 0.25 * open));
        double dark = 1 - near; // the egg stands dark before a faint light
        glow.dot(1, 0, EGG_Y + 0.55, -0.9, 1.9, 0x9A4CFF, 0.10 + 0.24 * dark, 1.3, 0); glow.line(2, 0, EGG_Y + 1.2, -0.9, 0, EGG_Y + 9, -0.9, 0.9, 0x9A4CFF, 0.10 * dark, 1.2, 0);
        if (open > 0) { // white light comes out of the cracks, more each time
            double bx = -c[0] / c3(c) * 0.75, bz = -c[2] / c3(c) * 0.75; // behind the egg, so that the egg stays dark
            glow.dot(1, bx, EGG_Y + 0.42, bz, 1.0 + 0.7 * open, 0xF2F6FF, 0.20 * open + 0.22 * kn * open, 1.4, 0);
            glow.rays(bx, EGG_Y + 0.45, bz, 1.1 + 2.0 * open, 12, t * 0.25, 0xF2F6FF, 0.30 * open * open + 0.12 * kn * open, 1.3, 77);
            for (int i = 0; i < 4; i++) { double a = i * Math.PI / 2 + 0.7; shot.light(Math.cos(a) * 0.95, EGG_Y + 0.5, Math.sin(a) * 0.95, 2.7, 0xF2F6FF, 0.55 * open + 0.45 * kn * (0.3 + 0.7 * open)); }
            for (int i = 0; i < (low ? 30 : 110); i++) { // small pieces jump off with every knock
                int n = i % Hatch.KNOCKS.length; double u = t - Hatch.KNOCKS[n] - 0.05 * K.rnd(i, 740); if (u < 0 || u > 0.7 || K.rnd(i, 746) > 0.35 + 0.65 * Hatch.STRONG[n]) continue;
                double a = K.rnd(i, 741, 0, 6.283), sp = K.rnd(i, 742, 0.5, 1.8), r = 0.42 + sp * u, y = EGG_Y + K.rnd(i, 743, 0.3, 0.9) + K.rnd(i, 744, 0.5, 1.8) * u - 4 * u * u, s = K.rnd(i, 745, 0.010, 0.030);
                g.paint(Egg.TILE, 0xFFFFFFFF, 0, 0); g.push().at(Math.cos(a) * r, y, Math.sin(a) * r).turn(300 * u * i % 360, 420 * u, 30 * i).normals(); g.cube(0, 0, 0, s * (1 - K.soft(u, 0.5, 0.7))); g.pop();
            }
            for (int i = 0; i < (low ? 16 : 60); i++) { int n = i % Hatch.KNOCKS.length; double u = (t - Hatch.KNOCKS[n]) / K.rnd(i, 750, 0.4, 0.9); if (u < 0 || u > 1) continue; double a = K.rnd(i, 751, 0, 6.283), r = 0.40 + 0.9 * u * K.rnd(i, 752); glow.dot(0, Math.cos(a) * r, EGG_Y + K.rnd(i, 753, 0.3, 0.9) + 0.6 * u, Math.sin(a) * r, 0.013, 0xF4F8FF, (1 - u) * Hatch.STRONG[n], 4, 0); }
        }
        motes(t, 0, K.mix(f - 0.6, 0, near), K.mix(z - 2, 0, near), K.mix(6.5, 3.5, near), 120, 0.9 - 0.3 * open);
        shot.focus = K.mix(4.5, shot.cam.distance(0, (float) EGG_Y + 0.5f, 0.3f), near); shot.blur = K.mix(0.10, 0.42, near);
        double w = K.go(t, BURST - 0.06, BURST); if (w > 0) { shot.fade = calm ? 0x9AA0AA : 0xF4F7FF; shot.fadeAmount = w * (calm ? 0.35 : 0.9); }
    }

    // ---- 5: only its black shape
    private double petTurn(double t) { return SIDE + 20 - 6 * K.soft(t, BURST, OPEN); }
    private void head(Geo g, double x, double y, double z, double turn, double down, double tilt, double size, double light, double open, double burn, double gold) { g.push().at(x, y, z).turn(0, turn, 0).turn(down, 0, tilt).scale(size); pet.draw(g, light, open, burn, gold); g.pop(); }
    /** the time of all that flies: it stops at STILL and goes on with the reveal */
    private static double flying(double t) { double q = Math.min(t, STILL) - BURST, stop = STILL - BURST; return t <= STILL ? 0.16 * K.out(q / stop) * 2.2 : 0.352 + 0.02 * (Math.min(t, KNOWN) - STILL); }
    private void burst(double q, double alpha) {
        for (int i = 0; i < (low ? 50 : 170); i++) {
            double a = K.rnd(i, 750, 0, 6.283), sp = K.rnd(i, 751, 1.5, 9.5), h = K.rnd(i, 752, 0.5, 7.5), drag = (1 - Math.exp(-1.2 * q)) / 1.2, x = Math.cos(a) * sp * drag, z = Math.sin(a) * sp * drag, y = EGG_Y + 0.45 + h * drag - 4.0 * q * q, s = K.rnd(i, 753, 0.018, 0.070) * alpha; if (y < 0.05 || s < 0.004) continue;
            g.paint(Egg.TILE, 0xFF606060, 0, 0); g.push().at(x, y, z).turn(q * 700 * K.rnd(i, 754), q * 600 * K.rnd(i, 755), 40 * i).normals(); g.cube(0, 0, 0, s); g.pop();
        }
    }
    private void shape(double t) {
        double q = t - BURST, rise = K.out(K.go(t, BURST - 0.03, STILL)), open = K.soft(t, OPEN, OPEN + 0.09), dark = K.soft(t, OPEN - 0.05, OPEN + 0.06), still = K.soft(t, STILL - 0.08, STILL);
        double y = K.mix(EGG_Y + 0.45, PET_Y, rise), size = K.mix(0.30, 0.62, K.back(rise, 0.8));
        shapeCam(t);
        shake(t, 0.75 * K.hit(q, 0, 0.13) + 0.25 * K.hit(t, OPEN, 0.10), 16);
        lens(); end(t); dim(0.80 + 0.14 * dark); shot.vignette = 0.5 + 0.2 * dark;
        head(g, 0, y, 0, petTurn(t), -4, 0, size, 0, open, 0.62 + 0.45 * K.hit(t, OPEN, 0.08), 0);
        wait(t); pose.headX = -16; pose.lArm = 55; pose.lElbow = 75; pose.lOut = 14; pose.lean = -6; actor.begin(); actor.put(pose, 0); actor.end(encoder, stage, things, Double.NaN);
        burst(flying(t), 1);
        double li = (1 - dark) * (0.62 + 0.38 * K.hit(q, 0.02, 0.25)); // the white light behind it. It goes out when the eyes open
        double bx = -0.55, bz = -1.2;
        glow.dot(1, bx, y + 0.05, bz, 2.6 + 1.4 * K.hit(q, 0, 0.2), 0xF4F8FF, 0.95 * li, 1.7, 0); glow.dot(1, bx, y, bz - 0.4, 6.5, 0xDCE6FF, 0.40 * li, 1.0, 0);
        glow.rays(bx, y, bz, 6.0, 22, 0.35 * Math.min(t, STILL), 0xF4F8FF, 0.30 * li, 1.3, 78); glow.line(2, 0, EGG_Y, -1.0, 0, EGG_Y + 40, -1.0, 1.2, 0xEAF1FF, 0.30 * li, 1.2, 0);
        shot.light(bx, y, bz, 13, 0xF4F8FF, 9 * li);
        // white sparks that hang in the air
        double f = flying(t); for (int i = 0; i < (low ? 40 : 130); i++) { double a = K.rnd(i, 760, 0, 6.283), e = K.rnd(i, 761, -0.4, 1.3), sp = K.rnd(i, 762, 1.0, 8.0) * f; glow.dot(0, Math.cos(a) * Math.cos(e) * sp, EGG_Y + 0.6 + Math.sin(e) * sp + 0.3 * f, Math.sin(a) * Math.cos(e) * sp, K.rnd(i, 763, 0.008, 0.024), 0xF4F8FF, 0.9 * (1 - 0.75 * dark), 3.5, 0); }
        if (open > 0) eyeGlow(t, y, size, PURPLE, open * (0.8 + 0.8 * K.hit(t, OPEN, 0.10)));
        shot.focus = 2.4; shot.blur = 0.25 * (1 - dark);
        double w = 1 - K.soft(q, 0.0, 0.20); if (w > 0) { shot.fade = calm ? 0x9AA0AA : 0xF4F7FF; shot.fadeAmount = w * (calm ? 0.35 : 0.9); }
        double freeze = still * (1 - dark); shot.color *= 1 - 0.25 * freeze;
    }
    private void shapeCam(double t) { double e = K.soft(t, BURST, KNOWN); double[] c = spot(SIDE + K.mix(3, -2, e), K.mix(2.95, 2.55, e), EGG_Y + 0.95); camera(c[0], c[1], c[2], 0, PET_Y - 0.02, 0, 46); }
    /** what falls from the eyes and the mouth into the air */
    private void eyeGlow(double t, double y, double size, int rgb, double k) {
        double a = Math.toRadians(petTurn(t)), fx = Math.sin(a), fz = Math.cos(a), sx = Math.cos(a), sz = -Math.sin(a), h = size * 0.5;
        glow.dot(1, fx * (h + 0.10), y - 0.02, fz * (h + 0.10), 0.62 * size / 0.62, rgb, 0.30 * k, 1.2, 0);
        glow.dot(1, sx * (h + 0.05) + fx * h * 0.6, y + 0.36 * h, sz * (h + 0.05) + fz * h * 0.6, 0.26, rgb, 0.40 * k, 1.2, 0);
        shot.light(fx * (h + 0.7), y, fz * (h + 0.7), 5, rgb, 1.6 * k); shot.light(sx * (h + 0.5), y + 0.2, sz * (h + 0.5), 3, rgb, 0.5 * k);
    }

    // ---- 6: now it is known
    /** how fast the wave of light runs over the place, blocks in a second */
    private static double speed(boolean gold) { return gold ? 40 : 34; }
    private void reveal(double t, boolean gold, double wave) {
        double q = t - wave, go = K.out5(q / 1.25), open = 1; int color = gold ? GOLD : PURPLE, bright = gold ? HONEY : 0xEBC4FF;
        double turned = gold ? K.soft(t, G_BREAK, G_BREAK + 0.05) : 0, pop = gold ? K.hit(t, G_BREAK, 0.10) : 0;
        double y = PET_Y + (q > 0 ? 0.9 * K.soft(q / 0.6) : 0) + 0.05 * Math.sin(t * 5), size = 0.62 * (1 + 0.12 * pop + 0.35 * K.soft(q / 0.4));
        // the camera is thrown back, for gold far over the island
        shapeCam(Math.min(t, KNOWN)); double cx = shot.cam.x, cy = shot.cam.y, cz = shot.cam.z, tx = gold ? 3.4 : 2.4, ty = gold ? 7.6 : 3.6, tz = gold ? 26 : 15;
        if (q > 0) { double slow = 0.09 * K.soft(q / 2.4); camera(K.mix(cx, tx, go * (1 + slow)), K.mix(cy, ty, go) + 0.6 * slow, K.mix(cz, tz, go * (1 + slow)), 0, K.mix(PET_Y, PET_Y + (gold ? 8.5 : 1.6), go), 0, K.mix(46, gold ? 74 : 62, go)); }
        else if (gold) { double in = K.soft(t, KNOWN, G_WAVE); shot.cam.lerp(new Vector3f(0, (float) PET_Y, 0), (float) (0.10 * in)); }
        shake(t, (gold ? 1.0 : 0.85) * K.hit(q, 0, 0.30) + 0.35 * pop + (q > 0 ? 0.28 * K.hit(q, 0, gold ? 1.2 : 0.7) : 0.10 * turned), 17);
        lens(); end(t); double lit = q <= 0 ? 0 : K.soft(q / 0.35); dim(K.mix(0.94, gold ? 0.62 : 0.60, lit)); shot.vignette = K.mix(0.7, 0.36, lit); shot.bloom = 0.045;
        double flash = K.hit(q, 0, 0.22);
        head(g, 0, y, 0, petTurn(t) + 40 * K.soft(q / 1.2), -4 - 12 * lit, 0, size, lit, open, 0.62 + 0.5 * pop + 0.3 * flash, turned);
        wait(t); double back = lit; pose.headX = -16 - 8 * back; pose.lArm = 55 + 20 * back; pose.lElbow = 75; pose.lOut = 14; pose.lean = -6 - 6 * back; pose.rLeg = -18 * back; pose.rKnee = 10 * back; actor.begin(); actor.put(pose, 0); crystals(t, gold, wave); actor.end(encoder, stage, things, Double.NaN);
        burst(0.36 + Math.max(0, q) * 0.6, 1 - K.soft(q, 0.9, 1.7));
        if (q <= 0) eyeGlow(t, y, size, K.mixColor(PURPLE, GOLD, turned), 0.8 + 1.2 * pop);
        if (gold && t >= G_BREAK) shards(t - G_BREAK, y);
        if (q > 0) {
            glow.dot(1, 0, y, 0, 1.6 + 3.5 * flash, bright, 0.35 + 0.5 * flash, 1.6, 0); glow.dot(1, 0, y, -0.3, 7 * (1 + flash), color, 0.20 + 0.25 * flash, 1.0, 0);
            glow.rays(0, y, -0.2, gold ? 11 : 7, gold ? 22 : 16, q * 0.3, color, (gold ? 0.30 : 0.22) * (0.5 + 0.5 * flash), 1.3, 91);
            shot.light(0, y, 0, 18, color, 16 * (0.45 + 0.55 * flash)); shot.light(0, y + 6, 2, 34, color, (gold ? 34 : 22) * lit);
            shot.shock.set(0, 0, 0); shot.shockAll = true; shot.shockRadius = 0.8 + speed(gold) * Math.min(q, gold ? 1.5 : 1.0); shot.shockWide = 1.1 + (gold ? 3.4 : 1.8) * q; float s = (float) ((gold ? 9 : 7) * (1 - K.soft(q, gold ? 1.1 : 0.7, gold ? 1.7 : 1.15))); shot.shockColor.set(c(color, 16) * s, c(color, 8) * s, c(color, 0) * s);
            double r = shot.shockRadius; glow.ring(0, 0.4, 0, r, color, 0.55 * (1 - K.soft(q, 0.8, 1.6)), 1.6); glow.line(0, 0.5, 0, r, 0.22, bright, 0.7 * (1 - K.soft(q, 0.7, 1.5)), 2.2);
            shot.bendX = 0.5; shot.bendY = 0.5; shot.bendRadius = 0.05 + 1.1 * K.go(q, 0, 0.5); shot.bendPower = 0.035 * (1 - K.soft(q, 0.1, 0.5));
            sparks(q, y, color, bright, gold ? 260 : 170, gold ? 13 : 9);
            if (gold) beams(t, wave); else lightning(q);
            motes(t, 0, 0, 0, 14, 140, 0.7 * (gold ? 1 - lit : 1));
        }
        shot.focus = K.mix(2.4, 14, go); shot.blur = 0.06;
        double w = q < 0 ? 0 : 1 - K.soft(q, 0.0, 0.22); if (w > 0) { shot.fade = calm ? color : K.mixColor(color, 0xFFFFFF, 0.5); shot.fadeAmount = w * (calm ? 0.22 : 0.72); }
    }
    /** purple pieces that fly off when the gold breaks through */
    private void shards(double q, double y) {
        if (q > 1.1) return;
        for (int i = 0; i < (low ? 40 : 120); i++) { double a = K.rnd(i, 770, 0, 6.283), e = K.rnd(i, 771, -1.2, 1.4), sp = K.rnd(i, 772, 1.5, 6), r = 0.32 + sp * (1 - Math.exp(-3 * q)) / 3, x = Math.cos(a) * Math.cos(e) * r, yy = y + Math.sin(e) * r - 1.6 * q * q, z = Math.sin(a) * Math.cos(e) * r, s = K.rnd(i, 773, 0.010, 0.040) * (1 - K.soft(q, 0.5, 1.1)); g.paint(0, 0xFF000000 | K.mixColor(PURPLE, PINK, K.rnd(i, 774)), 0.35, 0); g.push().at(x, yy, z).turn(q * 900 * K.rnd(i, 775), q * 700, 50 * i).normals(); g.box(-s, -s, -s * 0.25, s, s, s * 0.25); g.pop(); }
        double f = K.hit(q, 0, 0.12); glow.dot(1, 0, y, 0.1, 1.7, GOLD, 0.8 * f, 1.8, 0); glow.rays(0, y, 0, 2.6, 16, q, HONEY, 0.5 * f, 1.6, 92); shot.light(0, y + 0.1, 1.0, 7, GOLD, 5 * f);
    }
    private void sparks(double q, double y, int color, int bright, int n, double fast) {
        for (int i = 0; i < (low ? n / 3 : n); i++) { double a = K.rnd(i, 780, 0, 6.283), e = Math.asin(K.rnd(i, 781, -0.35, 1)), sp = K.rnd(i, 782, 0.25, 1) * fast, drag = (1 - Math.exp(-1.7 * q)) / 1.7, life = K.rnd(i, 783, 0.8, 2.6), r = sp * drag; if (q > life) continue; glow.dot(0, Math.cos(a) * Math.cos(e) * r, y + Math.sin(e) * r - 0.9 * q * q, Math.sin(a) * Math.cos(e) * r, K.rnd(i, 784, 0.02, 0.055), i % 4 == 0 ? 0xFFFFFF : i % 3 == 0 ? bright : color, 1 - q / life, 4.5, 0); }
    }
    /** every pillar throws a beam into the sky when the wave reaches it */
    private void beams(double t, double wave) {
        for (Vector3f p : nest.spires) {
            double q = t - wave - 0.10 - Math.hypot(p.x, p.z) / speed(true), k = K.out(q / 0.16), f = K.hit(q, 0, 0.35); if (q <= 0) continue;
            glow.line(2, p.x, p.y - 0.5, p.z, p.x, p.y + 95 * k, p.z, 1.9 + 1.6 * f, GOLD, 0.42 + 0.3 * f, 1.5, 0); glow.line(2, p.x, p.y - 0.5, p.z, p.x, p.y + 95 * k, p.z, 0.55 + 0.4 * f, 0xFFF3D0, 0.75, 2.6, 0);
            glow.dot(1, p.x, p.y + 0.5, p.z, 4.5 + 4 * f, GOLD, 0.45 + 0.4 * f, 1.3, 0); if (shot.lights.size() < 14) shot.light(p.x, p.y + 2, p.z, 22, GOLD, 26 * (0.6 + 0.6 * f));
        }
    }
    private void crystals(double t, boolean gold, double wave) {
        int n = 0;
        for (Vector3f p : nest.spires) {
            double q = t - wave - Math.hypot(p.x, p.z) / speed(gold), on = K.soft(q / 0.15); if (q <= 0 || n++ > 12) continue; int c = gold ? HONEY : PINK;
            PoseStack ps = new PoseStack(); ps.translate(p.x, p.y + 1.55 + 0.25 * Math.sin(t * 2 + n), p.z); ps.mulPose(new Quaternionf().rotationY((float) (t * 2.2 + n)).rotateX(0.95f)); float s = (float) (2.0 * K.back(K.cut(q / 0.25), 1.2)); ps.scale(s, s, s);
            try { ModelPart outer = crystal.getChild("outer_glass"); actor.model(outer, ps, CRYSTAL, 0xFF000000 | K.mixColor(0xFFFFFF, c, 0.6), 0.16 * on, 0); } catch (RuntimeException ignored) { }
            double f = K.hit(q, 0, 0.3); glow.dot(1, p.x, p.y + 1.6, p.z, 2.6 + 2 * f, gold ? GOLD : PURPLE, 0.45 * on + 0.4 * f, 1.4, 0); if (!gold && shot.lights.size() < 14) shot.light(p.x, p.y + 1.5, p.z, 15, PURPLE, 14 * on + 12 * f);
        }
    }
    /** purple lightning from the sky, never more than three times in a second */
    private static final double[] STRIKES = {0.02, 0.60, 1.15};
    private void lightning(double q) {
        for (int s = 0; s < STRIKES.length; s++) {
            double u = q - STRIKES[s], f = K.hit(u, 0, 0.13) * (calm ? 0.35 : 1); if (u < 0 || f < 0.03) continue;
            for (int b = 0; b < 3; b++) {
                int id = 10 * s + b; double x, y, z; Vector3f p = nest.spires.isEmpty() ? null : nest.spires.get((s * 3 + b * 2) % nest.spires.size());
                if (p != null && p.length() < 60) { x = p.x; y = p.y + 1.5; z = p.z; } else { double a = K.rnd(id, 790, 0, 6.283), r = K.rnd(id, 791, 14, 28); x = Math.sin(a) * r; z = Math.cos(a) * r; y = 1; }
                double px = x + K.rnd(id, 792, -9, 9), py = y + 46, pz = z + K.rnd(id, 793, -9, 9); int n = 16;
                for (int i = 1; i <= n; i++) { double k = i / (double) n, w = 2.6 * Math.sin(Math.PI * k), nx = K.mix(px, x, i == n ? 1 : k * 0.45) + K.rnd(i + 40 * id, 794, -w, w), ny = K.mix(y + 46, y, k), nz = K.mix(pz, z, i == n ? 1 : k * 0.45) + K.rnd(i + 40 * id, 795, -w, w); glow.line(2, px, py, pz, nx, ny, nz, 0.50, PURPLE, 0.55 * f, 1.8, 0); glow.line(2, px, py, pz, nx, ny, nz, 0.13, 0xF6E4FF, f, 4.5, 0); px = nx; py = ny; pz = nz; }
                glow.dot(1, x, y, z, 5, PURPLE, 0.6 * f, 1.6, 0); if (shot.lights.size() < 15) shot.light(x, y + 2, z, 24, PURPLE, 40 * f);
            }
        }
    }

    // ---- 7: it flies around you and stays
    private void beside(double t, boolean gold) {
        double fly = gold ? G_FLY : E_FLY, land = gold ? G_LAND : E_LAND, name = gold ? G_NAME : E_NAME, title = gold ? G_TITLE : E_TITLE, wave = gold ? G_WAVE : E_WAVE, q = t - fly, k = K.go(t, fly, land), f = foot(LAST); int color = gold ? GOLD : PURPLE, bright = gold ? HONEY : 0xEBC4FF;
        double[] p = around(k, f), n = around(Math.min(1, k + 0.02), f); double rest = K.soft(k, 0.86, 1), bob = 0.05 * Math.sin(t * 2.6) * rest;
        double way = Math.toDegrees(Math.atan2(n[0] - p[0], n[2] - p[2])), turn = K.mix(way, way > 0 ? 180 + 26 : -180 + 26, rest);
        // the way it came, a band of light
        double px = p[0], py = p[1], pz = p[2]; int m = low ? 20 : 44;
        for (int i = 1; i <= m; i++) { double kk = k - 0.34 * i / m; if (kk < 0) break; double[] a = around(kk, f); double w = (1 - i / (double) m) * (1 - 0.9 * rest); glow.line(2, px, py, pz, a[0], a[1], a[2], 0.20 * w, color, 0.10 * w, 1.0, 0); glow.line(2, px, py, pz, a[0], a[1], a[2], 0.045 * w, bright, 0.55 * w, 2.4, 0); px = a[0]; py = a[1]; pz = a[2]; }
        for (int i = 0; i < (low ? 30 : 90); i++) { double born = K.rnd(i, 800), age = (k - born) * (land - fly); if (age < 0 || age > 0.7) continue; double[] a = around(born, f); double u = age / 0.7; glow.dot(0, a[0] + K.rnd(i, 801, -0.3, 0.3) * u, a[1] + K.rnd(i, 802, -0.3, 0.2) * u, a[2] + K.rnd(i, 803, -0.3, 0.3) * u, 0.014, i % 3 == 0 ? 0xFFFFFF : color, 1 - u, 4.5, 0); }
        double follow = Math.toDegrees(Math.atan2(p[0], -(p[2] - LAST))); // you look after it
        double glad = K.soft(t, title - 0.12, title + 0.12);
        pose.set(new Pose()); you(0, LAST, 180); double b = Math.sin(t * 2.0); pose.headY = K.mix(Math.max(-55, Math.min(55, k < 0.75 ? -follow : 40)), 14, K.soft(t, land, land + 0.5)); pose.headX = -8 + 6 * rest; pose.rArm = 5 + b + 4 * glad; pose.lArm = 4 - b; pose.lOut = 9; pose.rOut = 9 + 5 * glad; pose.rElbow = 14; pose.lElbow = 12; pose.rLegOut = pose.lLegOut = 6; pose.lean = -1.5; pose.twist = 5 * Math.sin(k * 6.283);
        actor.begin(); actor.put(pose, 0); actor.end(encoder, stage, things, Double.NaN);
        double in = K.soft(q / 3.2);
        camera(K.mix(-0.50, -0.28, in), f + K.mix(1.18, 1.28, in), LAST - K.mix(3.4, 2.95, in), 0.16, f + 1.36, LAST + 0.2, 47);
        shake(t, 0.42 * K.hit(t, title, 0.13) + 0.16 * K.hit(t, land, 0.10), 15);
        lens(); end(t); dim(gold ? 0.35 : 0.50); shot.vignette = 0.42; shot.bloom = 0.040;
        head(g, p[0], p[1] + bob, p[2], turn, 13 * rest, 12 * Math.sin(k * 6.283 * 1.2) * (1 - rest), K.mix(0.50, 0.56, rest), 1, 1, K.mix(0.16, 0.045, rest), gold ? 1 - 0.85 * rest : 0); // at the end it looks as it does in the game
        glow.dot(1, p[0], p[1] + bob, p[2] + 0.35, 0.95, color, 0.20, 1.1, 0); shot.light(p[0] * 0.75, p[1] + 0.05, p[2] - 0.9, 3.0, color, 0.5); shot.light(p[0] * 0.9, p[1] + 0.7, p[2] - 0.9, 2.6, 0xFFF2F8, 0.9);
        shot.light(-1.7, f + 2.3, LAST - 2.0, 5.5, 0xF2EEFF, 2.4); shot.light(0, f + 2.4, LAST + 2.2, 7, color, 6); shot.light(1.8, f + 0.8, LAST - 1.2, 4, color, 0.8); shot.rim(0.1, 0.5, 1, color, 2.4);
        // what is still going on behind you
        double late = t - wave;
        for (Vector3f v : nest.spires) { if (gold) { glow.line(2, v.x, v.y - 0.5, v.z, v.x, v.y + 95, v.z, 1.7, GOLD, 0.36, 1.4, 0); glow.line(2, v.x, v.y - 0.5, v.z, v.x, v.y + 95, v.z, 0.5, 0xFFF3D0, 0.6, 2.2, 0); } glow.dot(1, v.x, v.y + 1.5, v.z, 3, color, 0.45, 1.3, 0); }
        if (gold) { glow.dot(1, 0, f + 5, 40, 34, 0xFFB648, 0.30, 0.8, 0); for (int i = 0; i < (low ? 24 : 80); i++) { double u = K.rnd(i, 810) + late * K.rnd(i, 811, 0.10, 0.22), h = u - Math.floor(u); glow.dot(0, K.rnd(i, 812, -5, 5), f + 4.6 - 4.8 * h, LAST + K.rnd(i, 813, -1.0, 7), K.rnd(i, 814, 0.010, 0.026), i % 3 == 0 ? 0xFFF3D0 : GOLD, Math.sin(Math.PI * h) * 0.9, 3.6, 0); } }
        else motes(t, 0, f, LAST + 3, 5, 130, 1.0);
        double lit = K.hit(t, land, 0.35); glow.ring(p[0], f + 0.04, p[2], 0.2 + 1.5 * K.out((t - land) / 0.5), color, t > land ? 0.5 * (1 - K.go(t, land, land + 0.6)) : 0, 1.4); if (t > land) glow.dot(1, p[0], p[1], p[2], 1.4, bright, 0.4 * lit, 1.3, 0);
        shot.focus = 3.1; shot.blur = 0.18;
        if (t >= title - 0.09) {
            if (gold) Letters.title(this, "LEGENDARY", t - title, Props.GOLD, 0xFFFFFF, 0xFFB648, 0.45, 0.075, 0.70, GOLD, 0.62, 0.335);
            else Letters.title(this, "EPIC", t - title, Props.CRYSTAL, 0xF3D2FF, 0xA02CFF, 0.34, 0.085, 0.25, PURPLE, 0.30, 0.335);
        }
        shot.foot = 0.90 * K.soft(t, name - 0.3, name + 0.2); shot.footNear = 1.46; shot.footHigh = 0.46;
        Letters.small(this, "ENDER DRAGON", Double.NaN, 0.185, 0.060, 0xFFFFFF, 0.20, K.back(K.go(t, name - 0.05, name + 0.14), 1.5));
        double cut = 1 - K.soft(q, 0.0, 0.16); if (cut > 0) { shot.fade = K.mixColor(0, color, 0.5); shot.fadeAmount = cut * 0.5; }
    }
    /** from the front around your back to your side, slowly. 0..1 */
    private double[] around(double k, double f) {
        double e = 1 - Math.pow(1 - k, 1.7), a = Math.toRadians(K.mix(-160, 268 - 160, e)), r = K.mix(2.1, 1.02, K.soft(k * 1.1)), y = f + K.mix(2.0, 1.62, K.soft(k)) + 0.22 * Math.sin(k * 6.283) * (1 - k); // the last place is on the right of the picture, beside your shoulder
        return new double[]{Math.sin(a) * r, y, LAST + Math.cos(a) * r * 0.9};
    }
}
