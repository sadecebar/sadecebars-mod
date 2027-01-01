package dev.sadecebar.drills.nucleus;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** After the reveal: a thin beam of light over loot that still lies on the ground, so nothing is forgotten. Only drawn on this screen, and gone as soon as the loot is gone. */
final class LootBeam {
    private LootBeam() {}
    private static final long LONG = 60_000; // milliseconds
    private static final int HIGH = 24;
    private static final Map<UUID, Integer> LEFT = new HashMap<>(); // the thing in the world and its color
    private static Object level;
    private static long since;
    private static boolean begun; // not before the reveal and its list are over, so they do not disturb it
    private static int problems;

    static void init() { LevelRenderEvents.COLLECT_SUBMITS.register(c -> { if (!LEFT.isEmpty()) try { draw(c); } catch (Throwable t) { LEFT.clear(); if (problems++ == 0) NucleusChat.problem("drawing the beams", t); } }); }

    static void start(Map<UUID, Integer> loot) { LEFT.clear(); if (!NucleusConfig.I.dragonBeams || problems > 0) return; LEFT.putAll(loot); level = Minecraft.getInstance().level; since = System.currentTimeMillis(); begun = false; }
    static void stop() { LEFT.clear(); }
    static int count() { return LEFT.size(); }

    private static void draw(LevelRenderContext c) {
        Minecraft mc = Minecraft.getInstance();
        if (!begun) { since = System.currentTimeMillis(); if (mc.level == level && (LootShow.busy() || NucleusShow.inScene())) return; begun = true; }
        long now = System.currentTimeMillis() - since;
        if (mc.level == null || mc.level != level || now > LONG) { LEFT.clear(); return; }
        Vec3 cam = c.levelState().cameraRenderState.pos;
        List<double[]> done = new ArrayList<>();
        float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), turn = Math.floorMod(mc.level.getGameTime(), 40) + part;
        double in = Math.min(1, now / 600.0), out = Math.min(1, (LONG - now) / 1500.0), wide = in * out;
        for (Entity e : mc.level.entitiesForRendering()) {
            Integer color = LEFT.get(e.getUUID());
            if (color == null || e.isRemoved()) continue;
            boolean twice = false;
            for (double[] p : done) if (Math.hypot(p[0] - e.getX(), p[1] - e.getZ()) < 0.6) { twice = true; break; } // its name and its picture are two things at one place
            if (twice) continue;
            done.add(new double[]{e.getX(), e.getZ()});
            var m = c.poseStack();
            m.pushPose();
            try {
                m.translate(e.getX() - cam.x - 0.5, e.getY() - cam.y, e.getZ() - cam.z - 0.5); // the beam stands in the middle of a block
                BeaconRenderer.submitBeaconBeam(m, c.submitNodeCollector(), BeaconRenderer.BEAM_LOCATION, 1, turn, 0, HIGH, 0xFF000000 | color, (float) (0.05 * wide), (float) (0.085 * wide));
            } finally { m.popPose(); }
        }
    }
}
