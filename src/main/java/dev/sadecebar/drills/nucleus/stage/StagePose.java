package dev.sadecebar.drills.nucleus.stage;

import net.minecraft.client.model.geom.ModelPart;

/** The hand-made pose for the one figure on the stage. Only touches the figure whose state is set here, and only while it is being read. */
public final class StagePose {
    private StagePose() {}
    public static Object state;
    /** head, body, right arm, left arm, right leg, left leg: x y z and three angles each */
    public static final float[] PARTS = new float[36];

    public static void put(ModelPart p, int i) { i *= 6; p.setPos(PARTS[i], PARTS[i + 1], PARTS[i + 2]); p.setRotation(PARTS[i + 3], PARTS[i + 4], PARTS[i + 5]); }
}
