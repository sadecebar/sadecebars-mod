package dev.sadecebar.drills.nucleus.scene;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Geo;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Nest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Quaternionf;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** A frozen explorer who sits on the floor and leans on something: an armor stand of the game in dyed armor. The colors are those of the real armor of each corpse, the heads come from the game's own texture server. */
public final class Corpse {
    /** Which armor it wears. face = the head it has as helmet, block = the helmet if it is a block, or as long as the head is not there; none of both = a helmet of leather */
    public enum Kind {
        LAPIS(0x0000FF, null, "minecraft:sea_lantern"), UMBER(0xC83200, null, null),
        TUNGSTEN(0xCCE5FF, "a95280a7b21b06e3887f165c8ca7a03bfac96378acd96cdf5944bcd08a0b6587", "minecraft:polished_diorite"),
        VANGUARD(0x3588FF, "9bb8687e73c84e310d1bc0231b842dad1f93001b6d9ba3329e3c8a685b535623", "minecraft:light_blue_concrete");
        final int color; final String face, block;
        Kind(int color, String face, String block) { this.color = color; this.face = face; this.block = block; }
    }
    private static Identifier picture(String s) { return Identifier.withDefaultNamespace("textures/entity/" + s + ".png"); }
    private static final RenderType WOOD = RenderTypes.entityCutout(picture("armorstand/armorstand")), ARMOR = RenderTypes.entityCutout(picture("equipment/humanoid/leather")), LEGS = RenderTypes.entityCutout(picture("equipment/humanoid_leggings/leather"));
    private final Map<Kind, Head> heads = new EnumMap<>(Kind.class);
    private final ModelPart body, helmet, chest, legs, feet;
    /** degrees: head down, to the side, tilt; body back; arms up and out; legs apart */
    public double headX = 24,  headY = 8, headZ = -7, back = 10, rArm = -34, rOut = 32, lArm = -18, lOut = 12, apart = 17;

    /** without the helmet that is a block */
    public boolean bare;

    /** where its hands are, after put: right, left */
    public final org.joml.Vector3f rHand = new org.joml.Vector3f(), lHand = new org.joml.Vector3f();

    /** Asks for the pictures of the heads, so make it early. */
    public Corpse() {
        var set = Minecraft.getInstance().getEntityModels();
        body = set.bakeLayer(ModelLayers.ARMOR_STAND);
        helmet = set.bakeLayer(ModelLayers.ARMOR_STAND_ARMOR.head()); chest = set.bakeLayer(ModelLayers.ARMOR_STAND_ARMOR.chest()); legs = set.bakeLayer(ModelLayers.ARMOR_STAND_ARMOR.legs()); feet = set.bakeLayer(ModelLayers.ARMOR_STAND_ARMOR.feet());
        body.getChild("base_plate").visible = false;
        for (Kind k : Kind.values()) if (k.face != null) {
            String t = Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + k.face + "\"}}}").getBytes(StandardCharsets.UTF_8));
            ItemStack s = new ItemStack(Items.PLAYER_HEAD);
            s.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.nameUUIDFromBytes(k.face.getBytes(StandardCharsets.UTF_8)), "", new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", t))))));
            heads.put(k, new Head(s));
        }
    }
    /** all heads have come */
    public boolean ready() { for (Head h : heads.values()) if (h.picture() == null) return false; return true; }
    /** How the Vanguard sits: the head hangs far down, one arm lies out to the side. */
    public Corpse vanguard() { headX = 34; headY = -6; headZ = 9; back = 8; rArm = -28; rOut = 74; lArm = -14; lOut = 16; apart = 25; return this; }

    private void pose(ModelPart m) {
        turn(m, "body", 0, 0, 0); for (String s : new String[]{"right_body_stick", "left_body_stick", "shoulder_stick"}) turn(m, s, 0, 0, 0);
        turn(m, "head", headX, -headY, -headZ);
        turn(m, "right_arm", rArm, 0, rOut); turn(m, "left_arm", lArm, 0, -lOut); turn(m, "right_leg", -90 + back, apart, 0); turn(m, "left_leg", -88 + back, -apart, 0);
    }
    private static void turn(ModelPart m, String name, double x, double y, double z) { if (m.hasChild(name)) m.getChild(name).setRotation((float) Math.toRadians(x), (float) Math.toRadians(y), (float) Math.toRadians(z)); }

    /** Between actor.begin and actor.end. x, y, z = the floor under it, turn 0 looks to +z. own = light of its own. A helmet that is a block goes into blocks, see Nest.atlas. */
    public void put(Actor actor, Geo blocks, double x, double y, double z, double turn, Kind kind, double own) {
        PoseStack ps = new PoseStack();
        ps.translate(x, y + 0.13, z); ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(turn))); ps.mulPose(new Quaternionf().rotationX((float) Math.toRadians(-back)));
        Head head = heads.get(kind); boolean done = false;
        if (head != null) {
            ps.pushPose(); ps.translate(0, 0.73, 0); ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(headY)).rotateX((float) Math.toRadians(headX)).rotateZ((float) Math.toRadians(headZ))); ps.translate(0, 0.28, 0);
            done = head.draw(actor, ps, 0.594); ps.popPose();
        }
        if (!done && kind.block != null && !bare) {
            blocks.push(); blocks.m.mul(ps.last().pose()); blocks.at(0, 0.73, 0).turn(headX, headY, headZ).scale(0.60).at(-0.5, -0.02, -0.5);
            Nest.model(blocks, Nest.block(kind.block), null, null, own, 1); blocks.pop();
        }
        ps.mulPose(new Quaternionf().rotationY((float) Math.PI)); ps.scale(-1, -1, 1); ps.translate(0, -0.75, 0); // the models of the game stand on their head, the hip is at y = 12 pixels
        int c = 0xFF000000 | K.mixColor(kind.color, 0xFFFFFF, 0.13); // the light of the stage makes colors deeper than the game does
        own += 0.010;
        body.getChild("head").visible = kind.block == null; // under the open helmet of leather
        pose(body); actor.model(body, ps, WOOD, 0xFFFFFFFF, own, 0);
        ps.pushPose(); body.getChild("right_arm").translateAndRotate(ps); ps.last().pose().transformPosition(-1 / 16f, 9.5f / 16f, 0, rHand); ps.popPose();
        ps.pushPose(); body.getChild("left_arm").translateAndRotate(ps); ps.last().pose().transformPosition(1 / 16f, 9.5f / 16f, 0, lHand); ps.popPose();
        if (kind.block == null) { pose(helmet); actor.model(helmet, ps, ARMOR, c, own, 0); }
        pose(chest); actor.model(chest, ps, ARMOR, c, own, 0);
        pose(legs); actor.model(legs, ps, LEGS, c, own, 0);
        pose(feet); actor.model(feet, ps, ARMOR, c, own, 0);
    }
}
