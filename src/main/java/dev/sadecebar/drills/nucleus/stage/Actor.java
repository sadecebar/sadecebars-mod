package dev.sadecebar.drills.nucleus.stage;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The player as an actor on the stage: own skin, armor and held item, exactly as the game draws them, but lit by the lights of the stage.
 * The game's own renderer is asked to draw into this collector, so what other mods add to a player usually comes along.
 */
public final class Actor implements AutoCloseable {
    private record Look(GpuTextureView view, GpuSampler sampler) {}
    private final Map<RenderType, Look> looks = new LinkedHashMap<>();
    private final Map<GpuTextureView, Geo> geos = new LinkedHashMap<>();
    private final Map<GpuTextureView, GpuSampler> samplers = new LinkedHashMap<>();
    private final Collector collector = new Collector();
    private final CameraRenderState camera = new CameraRenderState();
    private final Matrix4f rightHand = new Matrix4f(), leftHand = new Matrix4f(), head = new Matrix4f();
    private AvatarRenderState state, own, other;
    private ItemStack held = ItemStack.EMPTY, second = ItemStack.EMPTY; // in the main hand and in the other one, when the scene began
    private boolean moved;
    private net.minecraft.client.player.AbstractClientPlayer player;
    private int part;
    private final List<Geo> under = new ArrayList<>();
    private AvatarRenderer<?> renderer;
    private Pose pose;
    public boolean items = true, visible = true;
    /** Seen with the eyes of the player: 0 = the whole figure, 1 = only the arms and what they hold, 2 = everything but the head and what is worn there */
    public int first;
    /** only the things in the hands, and where they fly to (null = they stay in the hand) */
    public boolean itemsOnly;
    public Matrix4f loose;
    /** how big the thing in the hand is, seen from the hand. Only with first > 0 */
    public float itemSize = 1;
    private AvatarRenderState seen; // the own look without what is on the head and the back: it would hang before the eyes

    /** Reads how the player looks right now. Called once when a scene starts. */
    public void read(net.minecraft.client.player.AbstractClientPlayer p) {
        looks.clear();
        player = p;
        renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(p);
        state = own = plain();
        other = null;
        held = p.getMainHandItem().copy(); second = p.getOffhandItem().copy(); moved = false; seen = null;
    }
    /** This thing is in the hand and nothing else, for example what the player had there a moment ago. */
    public void hold(ItemStack s) { if (own == null || s == null) return; held = s.copy(); moved = false; seen = null; hands(own); if (other != null) hands(other); }
    /** nothing in the hand */
    public boolean bare() { return held.isEmpty(); }
    private AvatarRenderState eyes() {
        if (seen != null) return seen;
        AvatarRenderState s = plain(), o = own;
        s.skin = o.skin; s.chestEquipment = o.chestEquipment; s.legsEquipment = o.legsEquipment; s.feetEquipment = o.feetEquipment; s.headEquipment = ItemStack.EMPTY; s.headItem.clear(); s.wornHeadType = null; s.wornHeadProfile = null; s.showCape = false;
        s.mainArm = net.minecraft.world.entity.HumanoidArm.RIGHT; hands(s); return seen = s;
    }
    /** The thing of the main hand goes into the left hand, because the right one has something to do. Who is left-handed has it there anyway. */
    public void left(boolean on) {
        if (own == null || moved == on || player == null || player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT || held.isEmpty()) return;
        moved = on;
        hands(own); if (other != null) hands(other);
    }
    private void hands(AvatarRenderState s) {
        var r = Minecraft.getInstance().getItemModelResolver();
        r.updateForLiving(s.rightHandItemState, moved ? ItemStack.EMPTY : held, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, player);
        r.updateForLiving(s.leftHandItemState, moved ? held : second, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, player);
    }
    /** Puts these clothes on every place where the player wears nothing. */
    public void fill(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        if (own.headEquipment.isEmpty() && own.headItem.isEmpty() && own.wornHeadType == null) own.headEquipment = head;
        if (own.chestEquipment.isEmpty()) own.chestEquipment = chest;
        if (own.legsEquipment.isEmpty()) own.legsEquipment = legs;
        if (own.feetEquipment.isEmpty()) own.feetEquipment = feet;
    }
    /** Only for tests: as if the skin had not come. */
    public static boolean noSkin;
    /** The skin of the player has not been loaded: then nobody sees a wrong face, the figure stands there in full armor with a closed helmet. True when that was needed. */
    public boolean cover() {
        if (own == null || !noSkin && (own.skin.body() instanceof net.minecraft.core.ClientAsset.DownloadedTexture || !hasOwnSkin())) return false;
        own.skin = net.minecraft.world.entity.player.PlayerSkin.insecure(new net.minecraft.core.ClientAsset.ResourceTexture(CLOSED, CLOSED), null, null, own.skin.model());
        own.headItem.clear(); own.wornHeadType = null; own.wornHeadProfile = null;
        own.headEquipment = new ItemStack(net.minecraft.world.item.Items.NETHERITE_HELMET);
        fill(own.headEquipment, new ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE), new ItemStack(net.minecraft.world.item.Items.NETHERITE_LEGGINGS), new ItemStack(net.minecraft.world.item.Items.NETHERITE_BOOTS));
        return true;
    }
    private static final net.minecraft.resources.Identifier CLOSED = net.minecraft.resources.Identifier.fromNamespaceAndPath("sadecebar_drills", "textures/scene_closed.png");
    /** Players who never chose a skin have one of the game, and that is how they look. */
    private boolean hasOwnSkin() {
        try {
            Minecraft mc = Minecraft.getInstance();
            var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(player.getUUID());
            return info != null && mc.services().sessionService().getTextures(info.getProfile()).skin() != null;
        } catch (RuntimeException e) { return false; }
    }
    /** The same figure in these clothes, see put(pose, 2). */
    public void dress(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        AvatarRenderState s = plain();
        s.headItem.clear(); s.wornHeadType = null; s.wornHeadProfile = null;
        s.headEquipment = head; s.chestEquipment = chest; s.legsEquipment = legs; s.feetEquipment = feet;
        other = s;
    }
    /** The same figure with everything it wears in this color, see put(pose, 2). Armor that has no color of its own becomes leather. */
    public void dye(int rgb) {
        AvatarRenderState s = plain(), o = own;
        s.skin = o.skin; s.showHat = o.showHat; s.showJacket = o.showJacket; s.showLeftPants = o.showLeftPants; s.showRightPants = o.showRightPants; s.showLeftSleeve = o.showLeftSleeve; s.showRightSleeve = o.showRightSleeve; s.showCape = o.showCape;
        s.headItem.clear(); s.wornHeadType = null; s.wornHeadProfile = null;
        s.headEquipment = dyed(o.headEquipment, net.minecraft.world.item.Items.LEATHER_HELMET, rgb); s.chestEquipment = dyed(o.chestEquipment, net.minecraft.world.item.Items.LEATHER_CHESTPLATE, rgb);
        s.legsEquipment = dyed(o.legsEquipment, net.minecraft.world.item.Items.LEATHER_LEGGINGS, rgb); s.feetEquipment = dyed(o.feetEquipment, net.minecraft.world.item.Items.LEATHER_BOOTS, rgb);
        other = s; if (moved) hands(s);
    }
    private static ItemStack dyed(ItemStack worn, net.minecraft.world.item.Item leather, int rgb) {
        ItemStack s = worn.is(leather) ? worn.copy() : new ItemStack(leather);
        s.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(rgb)); return s;
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private AvatarRenderState plain() {
        AvatarRenderer r = renderer;
        net.minecraft.client.player.AbstractClientPlayer p = player;
        AvatarRenderState s = (AvatarRenderState) r.createRenderState();
        r.extractRenderState(p, s, 1f);
        s.nameTag = null; s.scoreText = null; s.leashStates = null; s.shadowPieces.clear(); s.outlineColor = 0; s.lightCoords = 0xF000F0; s.displayFireAnimation = false; s.isInvisible = s.isInvisibleToPlayer = false; s.isDiscrete = false;
        s.bodyRot = s.yRot = s.xRot = 0; s.deathTime = 0; s.walkAnimationPos = s.walkAnimationSpeed = 0; s.scale = s.ageScale = 1; s.isUpsideDown = s.isFullyFrozen = s.isInWater = s.isAutoSpinAttack = s.hasRedOverlay = false; s.isBaby = false;
        s.bedOrientation = null; s.pose = net.minecraft.world.entity.Pose.STANDING; s.attackTime = 0; s.swimAmount = 0; s.isCrouching = s.isFallFlying = s.isVisuallySwimming = s.isPassenger = s.isUsingItem = false; s.ticksUsingItem = 0; s.arrowCount = s.stingerCount = 0; s.isSpectator = false;
        return s;
    }
    public boolean ready() { return state != null; }

    /** Draws the figure in this pose into its own lists. */
    public void draw(CommandEncoder e, Stage stage, Pose p, List<Stage.Draw> out) {
        if (!visible || own == null) return;
        begin(); put(p, 0); end(e, stage, out, Double.NaN);
    }
    /** For more than one look or things of the game beside the figure: begin, put and item as often as needed, end. */
    public void begin() { for (Geo g : geos.values()) g.clear(); part = 0; }
    /** What comes now is only drawn on one side of the line of the shot: 1 above, 2 below, 0 = all of it */
    public void side(int part) { this.part = part; }
    /** part 0 = always there, 1 = the own look, drawn above the line of the shot, 2 = the look from dress, below it */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void put(Pose p, int part) {
        if (!visible || own == null) return;
        pose = p;
        state = first > 0 ? eyes() : part == 2 && other != null ? other : own;
        this.part = part;
        PoseStack ps = new PoseStack();
        ps.translate(p.x, p.y - p.hip, p.z);
        ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(-p.turn)));
        p.write();
        StagePose.state = state;
        try { ((AvatarRenderer) renderer).submit(state, ps, collector, camera); } finally { StagePose.state = null; this.part = 0; }
    }
    /** level = height of still water that mirrors, or NaN */
    public void end(CommandEncoder e, Stage stage, List<Stage.Draw> out, double level) {
        int i = 0;
        for (var en : geos.entrySet()) if (!en.getValue().empty()) {
            out.add(stage.moving(e, en.getValue(), en.getKey(), samplers.get(en.getKey()), true));
            if (Double.isNaN(level)) continue;
            if (under.size() <= i) under.add(new Geo(4096));
            Geo m = under.get(i++).clear().mirror(en.getValue(), level);
            out.add(stage.moving(e, m, en.getKey(), samplers.get(en.getKey()), false));
        }
    }

    /** An item of the game standing free in the world, for example the prize. */
    public void item(ItemStackRenderState s, PoseStack ps) { s.submit(ps, collector, 0xF000F0, 0, 0); }

    /** Any figure of the game, for example the dragon. own = how strong its picture shines by itself */
    public void model(net.minecraft.client.model.geom.ModelPart m, PoseStack ps, RenderType t, int color, double own, double metal) {
        if (!collector.begin(t, (float) metal)) return;
        collector.corners.own = (byte) (int) (Math.max(0, Math.min(1, own)) * 255);
        try { m.render(ps, collector.corners, 0xF000F0, 0, color); collector.corners.end(); } finally { collector.corners.own = 0; }
    }

    /** Where the hand is: 0 right, 1 left. Only valid after draw. */
    public Vector3f hand(int side) { return bent(side == 0 ? rightHand : leftHand, side == 0 ? pose.rElbow : pose.lElbow, new Vector3f((side == 0 ? -1 : 1) / 16f, 10 / 16f, 0)); }

    /** The four upper corners of the hat layer. Only valid after draw. */
    public Vector3f[] hat() { Vector3f[] r = new Vector3f[4]; for (int i = 0; i < 4; i++) r[i] = head.transformPosition(new Vector3f(((i & 1) * 2 - 1) * 4.5f / 16, -8.5f / 16, ((i >> 1) * 2 - 1) * 4.5f / 16)); return r; }

    private static Vector3f bent(Matrix4f arm, double elbow, Vector3f v) { fold(v, 4 / 16f, (float) Math.toRadians(-elbow)); return arm.transformPosition(v); }
    /** Bends a limb at y = e: what is below turns around that line, the line itself becomes a clean corner. */
    private static void fold(Vector3f v, float e, float a) {
        float y = v.y - e;
        if (y < -1e-4f) return;
        if (y < 1e-4f) { v.y = e - v.z * (float) Math.tan(a / 2); return; }
        float c = (float) Math.cos(a), s = (float) Math.sin(a), z = v.z;
        v.y = e + y * c - z * s; v.z = y * s + z * c;
    }

    @Override public void close() { for (Geo g : geos.values()) g.close(); for (Geo g : under) g.close(); under.clear(); geos.clear(); looks.clear(); samplers.clear(); }

    private Look look(RenderType t) {
        return looks.computeIfAbsent(t, q -> {
            if (String.valueOf(q).contains("glint")) return new Look(null, null);
            PreparedRenderType p = q.prepare();
            for (var x : p.textures()) if (x.name().equals("Sampler0")) return new Look(x.textureView(), x.sampler());
            return new Look(null, null);
        });
    }

    /** Takes corners from the game, four make a face. */
    private final class Corners implements VertexConsumer {
        Geo to; float metal; byte own;
        Matrix4f limb, back; float joint, angle;
        private final Vector3f[] p = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        private final float[] u = new float[4], v = new float[4];
        private final int[] c = new int[4];
        private int n = -1;

        void begin(Geo g, float metal) { to = g; this.metal = metal; n = -1; limb = null; }
        void limb(Matrix4f m, double joint, double degrees) { limb = m; back = new Matrix4f(m).invert(); this.joint = (float) joint; angle = (float) Math.toRadians(degrees); }
        private void flush() { if (n == 3) { face(); n = -1; } }
        void end() { flush(); }

        @Override public VertexConsumer addVertex(float x, float y, float z) { flush(); n++; p[n].set(x, y, z); c[n] = -1; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { c[n] = a << 24 | r << 16 | g << 8 | b; return this; }
        @Override public VertexConsumer setColor(int argb) { c[n] = argb; return this; }
        @Override public VertexConsumer setUv(float a, float b) { u[n] = a; v[n] = b; return this; }
        @Override public VertexConsumer setUv1(int a, int b) { return this; }
        @Override public VertexConsumer setUv2(int a, int b) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float w) { return this; }

        private void face() {
            if (limb == null || angle == 0) { put(p, u, v); return; }
            for (Vector3f q : p) back.transformPosition(q);
            float lo = 1e9f, hi = -1e9f;
            for (Vector3f q : p) { lo = Math.min(lo, q.y); hi = Math.max(hi, q.y); }
            if (lo < joint - 1e-3f && hi > joint + 1e-3f) { // goes over the joint: cut in two
                int a = Math.abs(p[0].y - p[1].y) > Math.abs(p[1].y - p[2].y) ? 0 : 1; // the edge that runs along the limb
                Vector3f[] top = new Vector3f[4], low = new Vector3f[4];
                float[] tu = new float[4], tv = new float[4], lu = new float[4], lv = new float[4];
                for (int[] pair : new int[][]{{a, a + 1}, {(a + 3) % 4, (a + 2) % 4}}) {
                    int i = pair[0], j = pair[1];
                    float k = (joint - p[i].y) / (p[j].y - p[i].y);
                    Vector3f m = new Vector3f(p[i]).lerp(p[j], k);
                    m.y = joint;
                    float mu = u[i] + (u[j] - u[i]) * k, mv = v[i] + (v[j] - v[i]) * k;
                    boolean firstUp = p[i].y < joint;
                    int up = firstUp ? i : j, dn = firstUp ? j : i;
                    top[up] = new Vector3f(p[up]); tu[up] = u[up]; tv[up] = v[up]; top[dn] = new Vector3f(m); tu[dn] = mu; tv[dn] = mv;
                    low[dn] = new Vector3f(p[dn]); lu[dn] = u[dn]; lv[dn] = v[dn]; low[up] = new Vector3f(m); lu[up] = mu; lv[up] = mv;
                }
                bend(top); bend(low);
                put(top, tu, tv); put(low, lu, lv);
            } else { bend(p); put(p, u, v); }
        }
        private void bend(Vector3f[] q) { for (Vector3f a : q) { fold(a, joint, angle); limb.transformPosition(a); } }
        private final Vector3f e1 = new Vector3f(), e2 = new Vector3f();
        private void put(Vector3f[] q, float[] s, float[] t) {
            e1.set(q[2]).sub(q[0]); e2.set(q[3]).sub(q[1]);
            e1.cross(e2);
            if (e1.lengthSquared() < 1e-14f) return;
            e1.normalize();
            byte m = (byte) (int) (metal * 255);
            for (int i = 0; i < 4; i++) to.raw(q[i].x, q[i].y, q[i].z, e1.x, e1.y, e1.z, s[i], t[i], c[i], (byte) part, own, m, (byte) 255);
        }
    }

    private final class Collector implements SubmitNodeCollector {
        private final Corners corners = new Corners();

        private boolean begin(RenderType t, float metal) {
            Look l = look(t);
            if (l.view == null) return false;
            Geo g = geos.computeIfAbsent(l.view, v -> { Geo n = new Geo(2048); n.clear(); return n; });
            g.hero = true;
            samplers.put(l.view, l.sampler);
            corners.begin(g, metal);
            return true;
        }

        @Override public OrderedSubmitNodeCollector order(int i) { return this; }

        @Override public <S> void submitModel(Model<? super S> model, S s, PoseStack ps, RenderType t, int light, int overlay, int color, TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.CrumblingOverlay crumbling) {
            if (first > 0 && !(model instanceof HumanoidModel<?> && s == state)) { inHand(model, s, ps, t, light, overlay, color, sprite); return; }
            if (t == null || !begin(t, model instanceof PlayerModel ? 0 : 0.22f)) return;
            model.setupAnim(s);
            VertexConsumer to = sprite == null ? corners : sprite.wrap(corners);
            if (model instanceof HumanoidModel<?> h && s == state) {
                ps.pushPose();
                model.root().translateAndRotate(ps);
                ModelPart[] parts = {h.head, h.body, h.rightArm, h.leftArm, h.rightLeg, h.leftLeg};
                double[] joint = {0, 0, 4 / 16.0, 4 / 16.0, 6 / 16.0, 6 / 16.0}, angle = {0, 0, -pose.rElbow, -pose.lElbow, pose.rKnee, pose.lKnee};
                for (int i = 0; i < 6; i++) {
                    ps.pushPose();
                    parts[i].translateAndRotate(ps);
                    Matrix4f m = new Matrix4f(ps.last().pose());
                    ps.popPose();
                    if (i == 0 && model instanceof PlayerModel) head.set(m);
                    if (i == 2 && model instanceof PlayerModel) rightHand.set(m);
                    if (i == 3 && model instanceof PlayerModel) leftHand.set(m);
                    corners.flush();
                    corners.limb = null;
                    if (itemsOnly || first > 0 && i == 0 || first == 1 && (i == 1 || i > 3)) continue;
                    if (i > 1) corners.limb(m, joint[i], angle[i]);
                    parts[i].render(ps, to, light, overlay, color);
                    corners.end();
                }
                ps.popPose();
            } else model.renderToBuffer(ps, to, light, overlay, color);
            corners.end();
        }

        /** Things in the hand that are figures of their own: heads, tridents, shields. Whatever hangs on the player has the look of the player as its state and is left out. */
        private <S> void inHand(Model<? super S> model, S s, PoseStack ps, RenderType t, int light, int overlay, int color, TextureAtlasSprite sprite) {
            if (!items || t == null || s instanceof EntityRenderState || !begin(t, 0.22f)) return;
            Vector3f o = ps.last().pose().getTranslation(new Vector3f()); boolean right = o.distance(rightHand.transformPosition(new Vector3f(0, 10 / 16f, 0))) <= o.distance(leftHand.transformPosition(new Vector3f(0, 10 / 16f, 0)));
            if (itemsOnly && !right) return;
            PoseStack q = new PoseStack(); q.last().pose().set(grip(right)).mul(ps.last().pose()); corners.limb = null;
            model.setupAnim(s); model.renderToBuffer(q, sprite == null ? corners : sprite.wrap(corners), light, overlay, color); corners.end();
        }
        /** from where the game puts a thing in the hand to where it is with this elbow, this size, and on its way through the air */
        private Matrix4f grip(boolean right) {
            Matrix4f arm = right ? rightHand : leftHand; float x = (right ? -1 : 1) / 16f, y = 10 / 16f;
            Matrix4f m = new Matrix4f(arm).translate(0, 4 / 16f, 0).rotateX((float) Math.toRadians(right ? -pose.rElbow : -pose.lElbow)).translate(0, -4 / 16f, 0).translate(x, y, 0).scale(first > 0 ? itemSize : 1).translate(-x, -y, 0).mul(new Matrix4f(arm).invert());
            return loose != null ? new Matrix4f(loose).mul(m) : m;
        }

        @Override public void submitItem(PoseStack ps, ItemDisplayContext where, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads, ItemStackRenderState.FoilType foil) {
            boolean right = where == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left = where == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            if (!items && (right || left) || first > 0 && !right && !left || itemsOnly && !right) return;
            Matrix4f m = first > 0 ? grip(right).mul(ps.last().pose()) : ps.last().pose();
            for (BakedQuad q : quads) {
                var info = q.materialInfo();
                if (!begin(info.itemRenderType(), 0.35f)) continue;
                if (right) corners.limb(rightHand, 4 / 16.0, -pose.rElbow); else if (left) corners.limb(leftHand, 4 / 16.0, -pose.lElbow);
                if (right || left) corners.joint = -1e6f; // everything in the hand moves with the lower arm
                int tint = info.tintIndex() >= 0 && info.tintIndex() < tints.length ? tints[info.tintIndex()] | 0xFF000000 : -1;
                float jointY = 4 / 16f, a = (float) Math.toRadians(right ? -pose.rElbow : -pose.lElbow);
                Matrix4f arm = right ? rightHand : leftHand, back = first == 0 && (right || left) ? new Matrix4f(arm).invert() : null;
                corners.limb = null;
                for (int i = 0; i < 4; i++) {
                    Vector3f v = m.transformPosition(new Vector3f(q.position(i)));
                    if (back != null) { back.transformPosition(v); float y = v.y - jointY, z = v.z, c = (float) Math.cos(a), s = (float) Math.sin(a); v.y = jointY + y * c - z * s; v.z = y * s + z * c; arm.transformPosition(v); }
                    corners.addVertex(v.x, v.y, v.z).setColor(tint).setUv(UVPair.unpackU(q.packedUV(i)), UVPair.unpackV(q.packedUV(i)));
                }
                corners.end();
            }
        }

        @Override public void submitCustomGeometry(PoseStack ps, RenderType t, SubmitNodeCollector.CustomGeometryRenderer r) { if (begin(t, 0)) { r.render(ps.last(), corners); corners.end(); } }
        @Override public void submitShadow(PoseStack ps, float r, List<EntityRenderState.ShadowPiece> l) {}
        @Override public void submitNameTag(PoseStack ps, Vec3 v, int i, Component c, boolean b, int j, CameraRenderState s) {}
        @Override public void submitText(PoseStack ps, float x, float y, FormattedCharSequence s, boolean b, Font.DisplayMode m, int i, int j, int k, int l) {}
        @Override public void submitFlame(PoseStack ps, EntityRenderState s, Quaternionf q) {}
        @Override public void submitLeash(PoseStack ps, EntityRenderState.LeashState s) {}
        @Override public void submitMovingBlock(PoseStack ps, MovingBlockRenderState s, int i) {}
        @Override public void submitBlockModel(PoseStack ps, RenderType t, List<BlockStateModelPart> l, int[] a, int i, int j, int k) {}
        @Override public void submitBreakingBlockModel(PoseStack ps, List<BlockStateModelPart> l, int i) {}
        @Override public void submitShapeOutline(PoseStack ps, VoxelShape s, RenderType t, int i, float f, boolean b) {}
        @Override public void submitQuadParticleGroup(QuadParticleRenderState s) {}
        @Override public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group g, CameraRenderState s, boolean b) {}
    }
}
