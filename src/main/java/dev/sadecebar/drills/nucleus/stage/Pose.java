package dev.sadecebar.drills.nucleus.stage;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Where the figure stands and how. Angles in degrees. Forward is +z, arms: 0 hang down, 90 point forward, 180 up. */
public final class Pose {
    public double x, y, z, turn;                    // place of the feet, turn 0 = looks to +z, 90 = looks to -x
    public double headX, headY, headZ;              // down, to the left, tilt
    public double lean, twist, tilt;                // upper body: forward, to the left, to the side
    public double rArm, rOut, rTurn, rElbow, lArm, lOut, lTurn, lElbow;
    public double rLeg, rLegOut, rKnee, lLeg, lLegOut, lKnee;
    public double reach;                            // shoulders pulled up, in pixels
    public double hip;                              // body lower by this much (blocks)

    public Pose set(Pose o) { x = o.x; y = o.y; z = o.z; turn = o.turn; headX = o.headX; headY = o.headY; headZ = o.headZ; lean = o.lean; twist = o.twist; tilt = o.tilt; rArm = o.rArm; rOut = o.rOut; rTurn = o.rTurn; rElbow = o.rElbow; lArm = o.lArm; lOut = o.lOut; lTurn = o.lTurn; lElbow = o.lElbow; rLeg = o.rLeg; rLegOut = o.rLegOut; rKnee = o.rKnee; lLeg = o.lLeg; lLegOut = o.lLegOut; lKnee = o.lKnee; hip = o.hip; reach = o.reach; return this; }
    /** Everything except the place goes k of the way to o. */
    public Pose mix(Pose o, double k) {
        headX += (o.headX - headX) * k; headY += (o.headY - headY) * k; headZ += (o.headZ - headZ) * k; lean += (o.lean - lean) * k; twist += (o.twist - twist) * k; tilt += (o.tilt - tilt) * k;
        rArm += (o.rArm - rArm) * k; rOut += (o.rOut - rOut) * k; rTurn += (o.rTurn - rTurn) * k; rElbow += (o.rElbow - rElbow) * k; lArm += (o.lArm - lArm) * k; lOut += (o.lOut - lOut) * k; lTurn += (o.lTurn - lTurn) * k; lElbow += (o.lElbow - lElbow) * k;
        rLeg += (o.rLeg - rLeg) * k; rLegOut += (o.rLegOut - rLegOut) * k; rKnee += (o.rKnee - rKnee) * k; lLeg += (o.lLeg - lLeg) * k; lLegOut += (o.lLegOut - lLegOut) * k; lKnee += (o.lKnee - lKnee) * k; hip += (o.hip - hip) * k; reach += (o.reach - reach) * k;
        return this;
    }

    private static float rad(double d) { return (float) Math.toRadians(d); }

    void write() {
        Quaternionf up = new Quaternionf().rotationZYX(rad(tilt), rad(-twist), rad(lean));
        part(0, 0, 0, 0, up, headX, -headY, headZ);
        part(1, 0, 0, 0, up, 0, 0, 0);
        part(2, -5 - 0.12 * reach, 2 - reach, 0, up, -rArm, -rTurn, rOut);
        part(3, 5 + 0.12 * reach, 2 - reach, 0, up, -lArm, lTurn, -lOut);
        Quaternionf none = new Quaternionf();
        part(4, -1.9, 12, 0, none, -rLeg, 0, rLegOut);
        part(5, 1.9, 12, 0, none, -lLeg, 0, -lLegOut);
    }
    /** The upper body turns around the hip, 12 pixels below the neck. */
    private static void part(int i, double px, double py, double pz, Quaternionf up, double rx, double ry, double rz) {
        Vector3f p = new Vector3f((float) px, (float) py - 12, (float) pz);
        up.transform(p);
        Quaternionf q = new Quaternionf(up).mul(new Quaternionf().rotationZYX(rad(rz), rad(ry), rad(rx)));
        Vector3f a = q.getEulerAnglesZYX(new Vector3f());
        float[] o = StagePose.PARTS;
        i *= 6;
        o[i] = p.x; o[i + 1] = p.y + 12; o[i + 2] = p.z; o[i + 3] = a.x; o[i + 4] = a.y; o[i + 5] = a.z;
    }

    /** A walk with bending knees. step counts steps, every whole number a foot comes down. */
    public Pose walk(double step, double wide, double strength) {
        double a = step * Math.PI, s = Math.cos(a), k = strength;
        rLeg = s * 27 * wide * k; lLeg = -s * 27 * wide * k;
        double up = Math.sin(a); // the leg that swings forward is lifted
        rKnee = k * (8 + 42 * Math.max(0, -up)); lKnee = k * (8 + 42 * Math.max(0, up));
        rLeg += k * 14 * Math.max(0, -up); lLeg += k * 14 * Math.max(0, up);
        hip = k * 0.045 * (s * s);
        rArm = -s * 24 * k; lArm = s * 24 * k; rElbow = lElbow = 14 + 10 * k; rOut = lOut = 4;
        twist = -s * 5 * k; tilt = Math.sin(a) * 1.5 * k; lean = 3 * k;
        return this;
    }
}
