package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Pose;
import dev.sadecebar.drills.nucleus.stage.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static dev.sadecebar.drills.nucleus.scene.WhenJade.*;

/** JADE DYE: a cave loses its color, one drop of jade falls into still water, brings everything back and flows up over you. All times are in WhenJade. */
public final class JadeScene extends Scene {
    private static final int JADE = Cave.JADE, CLOTH = 0x00D69A, LIGHT = 0x5FE0AC, SUN = 0xF2F5FF;
    private static final double S = Cave.STAND, DX = Cave.TX, DZ = Cave.TZ;
    private final Stage.Draw[] cave = new Stage.Draw[4];
    private final Pose pose = new Pose();
    private final ItemStackRenderState prize = new ItemStackRenderState();
    private final ItemStack dye;
    private CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> face;
    private int real; // 0 = not asked yet, 1 = the real item, 2 = the plain block
    private final Vector3f v = new Vector3f();

    /** dye = the real item, or empty: then a plain block in the right color takes its place */
    public JadeScene(Stage stage, Actor actor, ItemStack dye) {
        super(stage, actor);
        actor.dress(jade(Items.LEATHER_HELMET, EquipmentSlot.HEAD), jade(Items.LEATHER_CHESTPLATE, EquipmentSlot.CHEST), jade(Items.LEATHER_LEGGINGS, EquipmentSlot.LEGS), jade(Items.LEATHER_BOOTS, EquipmentSlot.FEET));
        actor.fill(leather(Items.LEATHER_HELMET), leather(Items.LEATHER_CHESTPLATE), leather(Items.LEATHER_LEGGINGS), leather(Items.LEATHER_BOOTS)); // a dye needs something to color
        this.dye = dye;
        var who = dye.get(DataComponents.PROFILE);
        if (who != null) face = Minecraft.getInstance().playerSkinRenderCache().lookup(who); // starts loading now, needed 13 seconds later
    }
    @Override public void build() {
        Geo b = new Geo(400000), m = new Geo(400000);
        b.clear(); Cave.rocks(b); cave[0] = still(b, true); cave[1] = still(m.clear().mirror(b, 0), false);
        b.clear(); Cave.stones(b); cave[2] = still(b, true); cave[3] = still(m.clear().mirror(b, 0), false);
        b.close(); m.close();
    }
    /** plain leather, a little lighter than in the game because the cave is dark */
    private static ItemStack leather(Item i) { ItemStack s = new ItemStack(i); s.set(DataComponents.DYED_COLOR, new DyedItemColor(0xD89464)); return s; }
    private static ItemStack jade(Item i, EquipmentSlot slot) {
        ItemStack s = new ItemStack(i); s.set(DataComponents.DYED_COLOR, new DyedItemColor(CLOTH));
        s.set(DataComponents.EQUIPPABLE, Equippable.builder(slot).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("sadecebar_drills", "jade"))).build());
        return s;
    }
    /** Is the real item ready to be drawn? Decided once, so it never changes while you look at it. */
    private boolean ready() {
        if (real == 0) {
            real = 2;
            try {
                boolean ok = !dye.isEmpty();
                if (ok && face != null) ok = face.isDone() && !face.isCompletedExceptionally() && face.join().map(f -> f.playerSkin().body() instanceof ClientAsset.DownloadedTexture).orElse(false);
                if (ok) { Minecraft.getInstance().getItemModelResolver().updateForTopItem(prize, dye, ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0); real = 1; }
            } catch (RuntimeException e) { real = 2; }
        }
        return real == 1;
    }

    @Override protected double fast(double t) { return part(t, 5.3, 9.0, 0.6); }
    @Override public double from() { return 0; }
    @Override public double until() { return END; }

    @Override protected void frame(double t) {
        shot.water = true; shot.waterLevel = 0; shot.waterWaves = 0.045; shot.waterSmall = 0.06; shot.waterColor.set(0.004f, 0.009f, 0.012f);
        for (Stage.Draw d : cave) things.add(d);
        ink(t);
        if (t < LOSS) alone(t); else if (t < TIP) gray(t); else if (t < LEGS) drop(t); else if (t < BLOOM) flow(t); else if (t < HERO) bloom(t); else hero(t);
        if (t < 0.5) shot.fadeAmount = 1 - K.soft(t / 0.5);
        if (t > OUT) shot.alpha = 1 - K.soft(t, OUT, END);
    }

    // ---- what the color does
    private static double ring(double t) { double q = t - LAND; return q <= 0 ? 0 : 2.5 * (1 - Math.exp(-2.6 * q)) + 2.05 * q + 9 * K.soft(t, BLOOM - 0.1, BLOOM + 0.8); }
    private static double drained(double t) { return K.mix(12.6, -2.2, Math.pow(K.go(t, DRAIN, LOSS + 0.15), 1.25)); }
    private void ink(double t) {
        if (t < DRAIN || t > BLOOM + 1.4) return;
        shot.ink = true; shot.inkAt.set((float) DX, 0, (float) DZ); shot.inkRadius = ring(t); shot.inkHeight = drained(t); shot.inkStreaks = 1.6 * K.cut((drained(t) + 2.2) / 3);
    }
    /** how alive a place in the cave is: 0 gray, 1 like in the beginning */
    private static double life(double t, double x, double y, double z) {
        double gone = K.soft((y + 1.4 - drained(t)) / 1.8), d = Math.sqrt((x - DX) * (x - DX) + y * y + (z - DZ) * (z - DZ)), back = K.soft((ring(t) - d + 0.4) / 1.6);
        return Math.max(1 - gone, back);
    }
    /** crystals and their light. They shrink a little without color and open far when everything blooms. */
    private void crystals(double t, double power, int lights) {
        double gray = K.soft(t, LOSS - 1.2, TIP);
        for (int i = 0; i < Cave.CLUSTERS.length; i++) {
            double[] c = Cave.CLUSTERS[i];
            double l = life(t, c[0], c[1], c[2]), d = Math.hypot(c[0] - DX, c[2] - DZ), open = K.back(K.go(t, BLOOM + 0.02 * d, BLOOM + 0.75 + 0.02 * d), 1.6);
            double grow = K.mix(1, K.mix(0.70, 1, l), t < LAND ? gray : 1) + 0.42 * open, own = (0.017 + 0.063 * l + 0.060 * open) * c[8];
            Cave.cluster(g, c, i, grow, own);
            double up = c[5] > 0 ? -1 : 1, px = c[0] + c[3] * 0.9 * c[6], py = c[1] + up * 0.9 * c[6], pz = c[2] + c[4] * 0.9 * c[6];
            if (i < lights) shot.light(px + (c[0] > 0 ? -0.6 : 0.6), py + 0.5 * up, pz + (c[2] > 0 ? -0.7 : 0.7), 8.5, (int) c[7], power * (2.2 + 7.5 * l + 6 * open) * c[8]);
            glow.dot(1, px, py, pz, 1.9 * c[6], (int) c[7], (0.005 + 0.052 * l + 0.10 * open), 0.8, 0);
        }
        double hl = life(t, DX, Cave.TY + 1, DZ);
        Cave.heart(g, 0.035 + 0.055 * hl, Cave.CLEAR);
        // new crystals of jade at the shore
        g.colored = true;
        for (int i = 0; i < 11; i++) {
            double k = K.go(t, BLOOM + 0.05 + 0.045 * i, BLOOM + 0.75 + 0.045 * i);
            if (k <= 0) break;
            double a = Math.toRadians(142 + 256 * i / 10.0 + 9 * K.rnd(i, 301)), x = Math.cos(a), z = Math.sin(a), r = Cave.shore(x, z) - 0.25;
            Cave.cluster(g, new double[]{x * r, 0.35, z * r, -x * 0.35, -z * 0.35, -1, 0.42 + 0.30 * K.rnd(i, 300), JADE, 1}, 40 + i, K.back(k, 1.9), 0.075);
        }
        g.colored = false;
    }
    private void room(double sun, double air) {
        shot.sky.set(0.030f, 0.038f, 0.056f); shot.ground.set(0.016f, 0.017f, 0.024f); shot.fog.set(0.010f, 0.014f, 0.022f);
        shot.fogThick = 0.012; shot.fogFall = 0.05; shot.fogStart = 6; shot.air = air * 0.42;
        shot.key(Cave.HX - 2.6, 19.5, Cave.HZ - 2.2, 44, SUN, 1500 * sun); shot.shadowTo(0.15, 0, 0.35, 40); shot.keySoft = 4; shot.keyOutside = 0;
        shot.vignette = 0.46; shot.contrast = 0.34; shot.bloom = 0.035; shot.grain = 0.022; shot.color = 1.08;
    }
    private void motes(double t, int n, double size, double alpha) {
        for (int i = 0; i < (low ? n / 3 : n); i++) {
            double x = K.rnd(i, 200, -5.5, 5.5) + 0.35 * K.wave(t * 0.25 + i, 1), z = K.rnd(i, 201, -5.5, 5.0) + 0.35 * K.wave(t * 0.25 + i, 2), y = 0.2 + frac(K.rnd(i, 202) + t * K.rnd(i, 203, 0.006, 0.02)) * 5.5;
            double near = K.cut((Math.sqrt((x - shot.cam.x) * (x - shot.cam.x) + (y - shot.cam.y) * (y - shot.cam.y) + (z - shot.cam.z) * (z - shot.cam.z)) - 1.0) / 1.2);
            if (near > 0) glow.dot(0, x, y, z, size * K.rnd(i, 204, 0.5, 1.4), 0xDDE8FF, near * alpha * (0.35 + 0.65 * Math.abs(K.wave(t * 0.8 + i * 3, 3))), 3, 0);
        }
    }
    private static double frac(double x) { return x - Math.floor(x); }
    private void ripple(double t, double t0, double x, double z, double power, double speed) { double q = t - t0; if (q > 0 && q < 5 && shot.ripples.size() < 6) shot.ripples.add(new dev.sadecebar.drills.nucleus.stage.Shot.Ripple(x, z, speed * q, power * Math.exp(-q * 1.1) * K.cut(q / 0.05))); }

    private void stand(double t) {
        pose.set(new Pose()); pose.y = S;
        double b = Math.sin(t * 1.9);
        pose.rArm = 3 + b; pose.lArm = -2 - b; pose.rOut = 6 + 0.8 * b; pose.lOut = 6 + 0.8 * b; pose.rElbow = pose.lElbow = 9; pose.rLeg = 2.5; pose.lLeg = -3; pose.rLegOut = pose.lLegOut = 2.5; pose.headX = 0.6 * b;
        actor.items = false;
    }
    private void figure(double line, double gray, double light) {
        shot.line = true; shot.lineAt = line; shot.lineGray = gray; shot.lineLight = light; shot.lineWide = 0.055; shot.lineColor.set(0.03f, 1.05f, 0.50f);
        actor.begin();
        if (line < 90) actor.put(pose, 1);
        if (line > -1) actor.put(pose, 2);
    }
    private void figureDone() { actor.end(encoder, stage, things, 0); }

    // ---- the shots
    /** The cave in all its colors, then the color runs down the walls like water. */
    private void alone(double t) {
        double k = t / LOSS, e = K.soft(k);
        stand(t); pose.turn = -8; pose.headX += -13 + 8 * K.soft(t, 2.2, 3.0); pose.headY = 6;
        figure(-9, 1000, 0); figureDone();
        camera(K.mix(3.0, 2.35, e), K.mix(1.05, 0.80, e), K.mix(5.5, 4.9, e), K.mix(0.2, 0.05, e), K.mix(2.15, 1.95, e), -0.6, 68);
        lens();
        room(1, 0.016);
        crystals(t, 1, 12);
        shot.light(2.2, 2.4, 3.2, 7, 0xE6EEFF, 1.6);
        shot.rim(-0.5, 0.8, -0.8, SUN, 0.8);
        shot.exposure = 1.05;
        motes(t, 120, 0.012, 0.5);
        ripple(t, 0.55, -1.6, 2.4, 0.5, 0.8);
    }
    /** Everything is gray, you too. One drop of water, and you look up. */
    private void gray(double t) {
        double k = (t - LOSS) / (TIP - LOSS), up = K.soft(t, LOSS + 0.25, LOSS + 0.85) * (1 - K.soft(t, TICK + 0.05, TICK + 0.6)), look = K.soft(t, TICK + 0.15, TICK + 0.7);
        stand(t);
        pose.rArm += 16 * up; pose.lArm += 20 * up; pose.rElbow += 62 * up; pose.lElbow += 56 * up; pose.rTurn = 14 * up; pose.lTurn = 14 * up; pose.headX += 18 * up - 26 * look + 5; pose.headY = 5 * look; pose.lean = 3 * up;
        figure(-9, K.mix(2.45, -0.15, K.go(t, LOSS + 0.10, GONE)), 0); figureDone();
        double a = Math.toRadians(K.mix(64, 24, K.inOut(0.12 + 0.76 * k) )), r = K.mix(2.95, 2.65, k);
        camera(Math.sin(a) * r, K.mix(1.30, 1.42, k), Math.cos(a) * r, 0, K.mix(1.38, 1.46, k), 0, 42);
        lens();
        room(0.6, 0.02);
        crystals(t, 1, 12);
        shot.contrast = 0.46;
        shot.light(Math.sin(a) * 2.4 + 0.8, 2.3, Math.cos(a) * 2.4, 6, 0xF0F4FF, 1.35 - 0.55 * look);
        shot.bloom = 0.024;
        shot.rim(-Math.sin(a) - 0.4, 0.8, -Math.cos(a), SUN, 0.8);
        shot.exposure = 1.0; shot.focus = r; shot.blur = 0.55;
        motes(t, 120, 0.010, 0.4);
        double fall = TICK - 0.42;
        if (t > fall && t < TICK) { double q = (t - fall) / 0.42; g.push().at(0.95, 2.6 * (1 - q * q), 1.35); Cave.drop(g, 0.022, 0.8, 0.03, shot.cam.x, shot.cam.z); g.pop(); }
        ripple(t, TICK, 0.95, 1.35, 1.0, 0.9); ripple(t, TICK + 0.22, 0.95, 1.35, 0.6, 0.9);
    }
    /** height of the drop, its size */
    private static double height(double t) {
        double swell = K.soft(t, TIP + 0.1, FALL), a = Cave.TY - 0.02 - 0.12 * swell;
        if (t < FALL) return a;
        return K.mix(a, 0.34, K.mix(K.soft(K.go(t, FALL, LAND - 0.20)), K.go(t, FALL, LAND - 0.20), 0.15)) - 0.33 * Math.pow(K.go(t, LAND - 0.20, LAND), 2);
    }
    private static double line(double t) {
        double[] at = {BOOTS, LEGS, CHEST, HELM, BLOOM}, up = {-0.02, 0.36, 0.76, 1.43, 1.98};
        double h = up[0];
        for (int i = 0; i < 4; i++) h += (up[i + 1] - up[i]) * K.inOut(K.go(t, at[i] + (i == 0 ? 0.05 : 0), at[i] + 0.88));
        return S + h;
    }
    /** One drop of jade: the only color in the world. It falls slowly, meets its mirror picture, and the color comes back. */
    private void drop(double t) {
        double y = height(t), q = t - LAND, fall = K.go(t, FALL, LAND), near = K.soft(t, FALL + 0.25, LAND - 0.1), after = K.soft(q / 1.5), ln = t < BOOTS ? -9 : line(t);
        stand(t);
        double see = Math.toDegrees(Math.atan2(y - 1.85, DZ)); // the eyes follow the drop
        pose.headX = q < 0 ? K.cut((see + 90) / 180) * 0 - Math.max(-34, Math.min(62, see)) : K.mix(36, 30, after); pose.lean = 2 * near;
        pose.rArm = 4 + 10 * after; pose.lArm = 2 + 12 * after; pose.rOut += 8 * after; pose.lOut += 8 * after;
        figure(ln, -9, 1.0 * K.cut((t - BOOTS) / 0.2)); figureDone();
        // the camera falls with it, then it slowly draws back over the water
        double cx = K.mix(0.42, 0.62, near), cz = DZ + K.mix(1.05, 1.75, near), cy = Math.max(0.30, y + K.mix(0.10, 0.26, near));
        camera(K.mix(cx, 1.45, after), K.mix(cy, 0.95, after), K.mix(cz, 4.45, after), K.mix(DX, 0, after), K.mix(y + K.mix(0.05, 0.10, near), 0.72, after), K.mix(DZ - 0.1, 0.35, K.soft(q / 1.0)), K.mix(K.mix(30, 44, near), 50, after));
        if (q >= 0) shake(t, 0.42 * K.hit(t, LAND, 0.22), 16);
        lens();
        room(K.mix(K.mix(0.75, 0.32, K.soft(t, FALL, FALL + 0.5)), 0.9, after), 0.016); // soft while the camera falls, so nothing white flies past
        crystals(t, 1, 11);
        shot.contrast = 0.46;
        shot.light(shot.cam.x + 0.8, shot.cam.y + 1.0, shot.cam.z - 0.4, 6, 0xF0F4FF, 0.55);
        shot.rim(-0.5, 0.8, -0.8, SUN, 0.8);
        shot.exposure = 1.0; shot.focus = shot.cam.distance(v.set((float) DX, (float) Math.max(0, y), (float) DZ)); shot.blur = K.mix(0.70, 0.35, after);
        motes(t, 120, 0.010, 0.4);
        if (q < 0) {
            double size = 0.080 * K.mix(0.35, 1, K.soft(t, TIP + 0.1, FALL)), long_ = 0.55 + 0.45 * K.hit(t, FALL, 0.25) + 0.25 * Math.sin(Math.PI * fall);
            g.colored = glow.always = true;
            g.push().at(DX, y, DZ); Cave.drop(g, size, long_, 0.075, shot.cam.x - DX, shot.cam.z - DZ); g.pop();
            glow.dot(1, DX, y + 0.03, DZ, 0.30, JADE, 0.11, 1.0, 0);
            g.colored = glow.always = false;
            shot.light(DX + 0.05, y + 0.05, DZ + 0.12, 2.6, JADE, 0.9);
        } else { land(t, q); }
        for (int i = 0; i < 3; i++) ripple(t, LAND + 0.26 * i, DX, DZ, 1.5 - 0.35 * i, 1.35);
    }
    /** The crown of water, the ring that runs out, and the jade that flows to your feet. */
    private void land(double t, double q) {
        g.colored = glow.always = true;
        // crown: one thin wall of jade that stands up, opens and sinks back
        int n = 54, lobes = 9; double ck = K.go(q, 0, 0.66), ch = 0.30 * 4 * ck * (1 - ck) * (1.15 - 0.3 * ck), cr = 0.09 + 0.40 * K.out(q / 0.62);
        if (ck < 1 && ch > 0.004) {
            double[] px = new double[4], pz = new double[4], py = new double[4], qx = new double[4], qy = new double[4], qz = new double[4];
            for (int i = 0; i <= n; i++) {
                double a = i * Math.PI * 2 / n, lobe = 0.5 + 0.5 * Math.cos(a * lobes + 0.7 * Math.sin(a * 2)), h = ch * (0.50 + 0.50 * lobe * lobe + 0.10 * Math.sin(a * 3 + 1));
                for (int k = 0; k < 4; k++) { double u = k / 3.0, rr = cr * (0.80 + 0.34 * Math.pow(u, 1.7)); qx[k] = DX + Math.cos(a) * rr; qz[k] = DZ + Math.sin(a) * rr; qy[k] = h * u; }
                if (i > 0) for (int k = 0; k < 3; k++) {
                    g.paint(Props.CRYSTAL, 0xFF000000 | JADE, 0.010 + 0.050 * Math.pow((k + 1) / 3.0, 2), 0.3);
                    double[] A = {px[k], py[k], pz[k]}, B = {qx[k], qy[k], qz[k]}, C = {qx[k + 1], qy[k + 1], qz[k + 1]}, D = {px[k + 1], py[k + 1], pz[k + 1]};
                    g.face(B, A, D, C); g.face(A, B, C, D);
                }
                System.arraycopy(qx, 0, px, 0, 4); System.arraycopy(qy, 0, py, 0, 4); System.arraycopy(qz, 0, pz, 0, 4);
            }
        }
        for (int i = 0; i < 22; i++) { // round drops that leave the tips of the crown
            double a = (i % 9 + 0.12 * K.rnd(i, 222)) * Math.PI * 2 / 9, t0 = 0.10 + 0.16 * K.rnd(i, 223), tt = q - t0, vv = K.rnd(i, 224, 0.35, 0.85), up = K.rnd(i, 225, 1.0, 1.9), y = 0.16 + up * tt - 2.5 * tt * tt, r0 = 0.20 + vv * tt, s = K.rnd(i, 226, 0.010, 0.024) * K.cut(tt / 0.06);
            if (tt < 0 || y < 0) continue;
            g.push().at(DX + Math.cos(a) * r0, y, DZ + Math.sin(a) * r0); Cave.drop(g, s, 0.12, 0.07, shot.cam.x - DX, shot.cam.z - DZ); g.pop();
        }
        double jet = K.go(q, 0.40, 1.08), jh = 0.62 * 4 * jet * (1 - jet); // then a thin column rises out of the middle and lets one drop go
        if (jet > 0 && jet < 1) {
            int m = 14; for (int k = 0; k < m; k++) { double u = k / (double) m, u1 = (k + 1.0) / m, w0 = 0.050 * Math.pow(1 - u, 1.6) + 0.013, w1 = 0.050 * Math.pow(1 - u1, 1.6) + 0.013;
                for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6, b = a + Math.PI / 6; g.paint(Props.CRYSTAL, 0xFF000000 | JADE, 0.018 + 0.030 * u, 0.3);
                    g.face(new double[]{DX + Math.cos(b) * w0, jh * u, DZ + Math.sin(b) * w0}, new double[]{DX + Math.cos(a) * w0, jh * u, DZ + Math.sin(a) * w0}, new double[]{DX + Math.cos(a) * w1, jh * u1, DZ + Math.sin(a) * w1}, new double[]{DX + Math.cos(b) * w1, jh * u1, DZ + Math.sin(b) * w1}); } }
            g.push().at(DX, jh + 0.035 + 0.10 * jet, DZ); Cave.drop(g, 0.040, 0.15, 0.07, shot.cam.x - DX, shot.cam.z - DZ); g.pop();
        }
        double r = ring(t);
        double pass = (r - Math.hypot(shot.cam.x - DX, shot.cam.z - DZ)) / 0.6, under = 1 - 0.75 * Math.exp(-pass * pass); // softer while it runs under the camera
        glow.line(DX, 0.015, DZ, r, 0.016 + 0.03 * q, JADE, 0.60 * under * Math.exp(-q * 0.6) * K.cut(q / 0.12), 0.9); glow.line(DX, 0.012, DZ, r * 0.985, 0.12 + 0.10 * q, JADE, 0.10 * under * Math.exp(-q * 0.8) * K.cut(q / 0.25), 0.8);
        glow.dot(1, DX, 0.05, DZ, 0.7 + 0.8 * K.out(q / 0.6), JADE, 0.05 * Math.exp(-q * 2.2), 1.2, 0);
        shot.light(DX, 0.45, DZ, 4, JADE, 1.1 * Math.exp(-q * 1.3) + 0.25);
        // liquid jade over water and stone, as flat pixels
        double go = K.soft(q, 0.12, 0.62), away = K.go(t, BOOTS + 0.3, BOOTS + 1.1), px = 1 / 24.0;
        for (int i = -9; i < 9; i++) for (int j = 0; j < 42; j++) {
            double x = (i + 0.5) * px, z = DZ - (j + 0.5) * px, u = (j + 0.5) / 42, w = 0.055 + 0.05 * Math.sin(u * 7 + 1.5 * Math.sin(u * 3)) + 0.20 * Math.max(0, u - 0.72) + 0.12 * Math.max(0, 0.15 - u) / 0.15, bend = 0.09 * Math.sin(u * 5.2);
            if (u > go * 1.04 || u < away || Math.abs(x - bend) > w * (0.8 + 0.4 * K.rnd(i * 57 + j, 226))) continue;
            double y = level(z), before = level(z + px);
            g.paint(Props.CRYSTAL, 0xFF000000 | JADE, 0.040 + 0.05 * K.cut(1 - (go - u) / 0.12) + 0.02 * K.rnd(i * 57 + j, 227), 0.35); g.box(x - px / 2, before < y ? before : y, z - px / 2, x + px / 2, y + 0.022, z + px / 2, 62);
        }
        g.colored = glow.always = false;
    }
    /** height of the stone on the way of the jade */
    private static double level(double z) { return z < 0.95 ? S : z < 1.13 ? S / 2 : 0.004; }
    /** Jade flows up over you, piece by piece. Behind you the cave comes back to life. */
    private void flow(double t) {
        double k = (t - LEGS) / (BLOOM - LEGS), ln = line(t), chest = K.soft(t, CHEST - 0.1, CHEST + 0.9), helm = K.soft(t, HELM, HELM + 0.9), moving = 0;
        for (double a : new double[]{LEGS, CHEST, HELM}) moving = Math.max(moving, Math.sin(Math.PI * K.go(t, a - 0.02, a + 0.95)));
        stand(t);
        pose.headX = K.mix(K.mix(32, 18, chest), -8, helm); pose.headY = 10 * chest * (1 - helm); pose.lean = K.mix(2, -4, helm); pose.reach = 0.6 * helm;
        pose.rArm = K.mix(12, 24, chest) - 12 * helm; pose.lArm = K.mix(10, 20, chest) - 10 * helm; pose.rOut = 14 + 12 * chest; pose.lOut = 14 + 12 * chest; pose.rElbow = 10 + 22 * chest - 14 * helm; pose.lElbow = 10 + 18 * chest - 12 * helm;
        figure(ln, -9, 0.35 + 0.95 * moving); figureDone();
        double a = Math.toRadians(K.mix(30, -34, K.soft(0.08 + 0.84 * k))), r = K.mix(3.15, 2.45, K.soft(k)), at = K.mix(1.10, 1.70, K.soft(k * 1.02));
        camera(Math.sin(a) * r, at + K.mix(0.10, 0.12, k), Math.cos(a) * r, 0, at, 0, K.mix(44, 41, k));
        lens();
        room(0.95, 0.015);
        crystals(t, 1, 11);
        shot.light(Math.sin(a) * 2.2 + Math.cos(a) * 1.2, at + 1.0, Math.cos(a) * 2.2 - Math.sin(a) * 1.2, 6, 0xFFFFFF, 2.0);
        shot.light(Math.sin(a) * 0.7, ln, Math.cos(a) * 0.7, 2.2, JADE, 0.7 * moving);
        shot.rim(-Math.sin(a) - 0.3, 0.8, -Math.cos(a), SUN, 0.8);
        shot.exposure = 1.0; shot.focus = r; shot.blur = 0.32; shot.bloom = 0.022; shot.contrast = 0.44; shot.fogThick = 0.004; shot.air *= 0.5;
        motes(t, 120, 0.010, 0.45);
        spin(t, ln, moving);
        ripple(t, LEGS - 0.7, DX, DZ, 1.2, 1.35);
    }
    /** small drops of jade that circle up around you */
    private void spin(double t, double ln, double power) {
        if (power < 0.02) return;
        g.colored = glow.always = true;
        for (int i = 0; i < (low ? 24 : 64); i++) {
            double u = frac(K.rnd(i, 240) + t * 0.55), a = K.rnd(i, 241, 0, 6.283) + t * K.rnd(i, 242, 2.2, 3.4), r = 0.40 + 0.26 * K.rnd(i, 243) + 0.10 * u, y = ln - 0.24 + 0.46 * u, s = K.rnd(i, 244, 0.008, 0.021) * Math.sin(Math.PI * u) * power;
            if (s < 0.002) continue;
            g.paint(Props.CRYSTAL, 0xFF000000 | JADE, 0.085, 0.3); g.push().at(Math.cos(a) * r, y, Math.sin(a) * r).turn(0, Math.toDegrees(-a), 0); g.cube(0, 0, 0, s, s * 1.5, s); g.pop();
        }
        g.colored = glow.always = false;
    }
    /** The top: everything blooms at once. */
    private void bloom(double t) {
        double q = t - BLOOM, k = q / (HERO - BLOOM), e = K.out(k * 0.9), wide = K.back(K.go(q, 0, 0.7), 1.2);
        stand(t);
        pose.rArm = 8 * wide; pose.lArm = 8 * wide; pose.rOut = 8 + 58 * wide; pose.lOut = 8 + 58 * wide; pose.rElbow = pose.lElbow = 12 - 8 * wide; pose.headX = -4 - 14 * wide; pose.lean = -5 * wide; pose.reach = 0.8 * wide;
        figure(99, -9, 0); figureDone();
        camera(K.mix(1.35, 2.05, e), K.mix(0.95, 0.80, e), K.mix(3.3, 4.55, e), 0, K.mix(1.60, 1.95, e), -0.4, K.mix(56, 68, e));
        lens();
        room(1.0 + 0.9 * K.soft(q / 0.6), 0.012);
        crystals(t, 1, 12);
        shot.light(1.6, 2.6, 2.4, 7, 0xFFFFFF, 4.2);
        shot.rim(-0.5, 0.8, -0.8, SUN, 0.9);
        shot.exposure = 1.05;
        motes(t, 160, 0.013, 0.7);
        ripple(t, BLOOM, 0, 0, 1.6, 2.2); ripple(t, BLOOM + 0.3, 0, 0, 1.1, 2.2);
        glow.always = true;
        for (int i = 0; i < (low ? 40 : 130); i++) { // light that rises out of the water
            double a = K.rnd(i, 260, 0, 6.283), r = 1.4 + 4.0 * Math.sqrt(K.rnd(i, 261)), y = (q - K.rnd(i, 262, 0, 0.5)) * K.rnd(i, 263, 0.6, 1.8);
            if (y > 0) glow.dot(0, Math.cos(a) * r, y, Math.sin(a) * r, K.rnd(i, 264, 0.010, 0.026), i % 3 == 0 ? (int) Cave.CLUSTERS[i % 12][7] : LIGHT, K.cut(y * 3) * (1 - 0.5 * k), 5, 0);
        }
        glow.always = false;
    }
    /** You in jade, the dye above your open hand. */
    private void hero(double t) {
        double q = t - HERO, k = q / (END - HERO), turn = K.out(q / 0.9), rise = K.out(K.go(q, 0.1, 0.9));
        stand(t);
        pose.turn = K.mix(-48, -6, turn); pose.headY = K.mix(-14, 2, turn) + 9 * Math.sin(Math.PI * K.go(q, 0.7, 2.2)); pose.headX = 2 + 5 * Math.sin(Math.PI * K.go(q, 0.7, 2.2));
        pose.rArm = K.mix(20, 34, rise); pose.rElbow = K.mix(20, 34, rise); pose.rTurn = 0; pose.rOut = K.mix(9, 58, rise);
        figure(99, -9, 0);
        Vector3f h = new Vector3f(actor.hand(0)); h.x -= 0.07f * (float) rise;
        double y = h.y + K.mix(0.10, 0.36, rise) + 0.018 * Math.sin(t * 1.7), size = 0.38 * K.back(K.go(q, 0.05, 0.75), 1.1), spin = 18 + q * 20;
        camera(K.mix(0.05, -0.10, K.soft(k)), K.mix(1.62, 1.55, k), K.mix(3.15, 2.90, K.soft(k)), K.mix(-0.14, -0.24, K.soft(k)), K.mix(1.30, 1.27, K.soft(k)), 0, 42);
        if (size > 0.01) {
            if (ready()) {
                PoseStack ps = new PoseStack(); ps.translate(h.x, y, h.z + 0.04); ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(180 + spin)).rotateX((float) Math.toRadians(-6)));
                ps.scale((float) (size * 2), (float) (size * 2), (float) (size * 2)); ps.translate(0, 0.25, 0);
                actor.item(prize, ps);
            } else { g.paint(Props.CRYSTAL, 0xFF000000 | JADE, 0.03, 0.2); g.push().at(h.x, y, h.z + 0.04).turn(-6, spin, 0); g.cube(0, 0, 0, size / 2); g.pop(); }
        }
        figureDone();
        lens();
        room(0.8, 0.008);
        crystals(t, 0.45, 9);
        // neutral light, so the color is the true color
        double soft = K.mix(1, 0.50, K.soft(t, TITLE - 0.1, TITLE + 0.2)); // the lights of the title shine on you too
        shot.light(1.0, 2.3, 2.9, 7, 0xFFFFFF, 1.9 * soft); shot.light(-1.4, 1.5, 2.9, 7, 0xFFFFFF, 1.25 * soft); shot.light(0.3, 0.6, 2.4, 5, 0xFFFFFF, 0.4 * soft);
        shot.rim(-0.4, 0.8, -0.8, SUN, 0.8);
        shot.exposure = 1.0; shot.focus = 2.6; shot.blur = 0.5; shot.bloom = 0.014; shot.color = 1.02; shot.contrast = 0.22; shot.fogThick = 0.004;
        motes(t, 120, 0.010, 0.5);
        for (int i = 0; i < 26; i++) { double a = i * 2.399 + t * 0.5, r = 0.30 + 0.22 * K.rnd(i, 280), u = frac(K.rnd(i, 281) + t * 0.12); glow.dot(0, h.x + Math.cos(a) * r, y - 0.35 + 0.8 * u, h.z + Math.sin(a) * r, 0.007, LIGHT, 0.8 * Math.sin(Math.PI * u) * rise, 5, 0); }
        ripple(t, LAST, 0.75, 1.5, 0.9, 0.9);
        if (t >= TITLE - 0.09) Letters.title(this, "JADE DYE", t - TITLE, Props.CRYSTAL, 0x86F5C6, 0x1CC68A, 0.34, 0.050, 0.25, LIGHT, 0.66, 0.372);
        shot.foot = 0.86 * K.soft(t, TITLE - 0.35, TITLE + 0.15); shot.footNear = 2.12; shot.footHigh = 0.44;
    }
}
