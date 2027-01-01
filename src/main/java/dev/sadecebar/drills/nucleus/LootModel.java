package dev.sadecebar.drills.nucleus;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sadecebar.drills.forge.SkyblockItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** The real model of one item, as the game itself draws it, and how big it really is. */
final class LootModel {
    final ItemStackRenderState state = new ItemStackRenderState();
    /** middle and longer side of what can be seen of it, in blocks */
    float x, y, z, size, deep = 1;

    private LootModel() {}

    /** Something that is not an item but stands between them: its shape is drawn with the same light. */
    interface Shape { void draw(PoseStack p, SubmitNodeCollector to); }
    private Shape shape;
    /** size = the side that is drawn as large as the size of the thing */
    static LootModel of(Shape shape, float size) { LootModel m = new LootModel(); m.shape = shape; m.size = size; return m; }
    void submit(PoseStack p, SubmitNodeCollector to) {
        if (shape != null) shape.draw(p, to);
        else state.submit(p, to, 0xF000F0, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
    }

    /** null = there is no picture of this item here, then its name is shown. */
    static LootModel of(ItemStack stack) {
        try {
            if (stack == null || stack.isEmpty()) return null;
            var head = stack.get(DataComponents.PROFILE);
            if (stack.is(Items.PLAYER_HEAD) ? head == null || !loaded(face(stack)) : stack.is(Items.PAPER) && plain(stack) || stack.is(Items.BARRIER)) return null;
            LootModel m = new LootModel();
            Minecraft mc = Minecraft.getInstance();
            mc.getItemModelResolver().updateForTopItem(m.state, stack, ItemDisplayContext.NONE, mc.level, null, 0);
            return !m.state.isEmpty() && m.measure() ? m : null;
        } catch (RuntimeException e) { NucleusChat.problem("reading the model of " + stack, e); return null; }
    }

    /** Paper with nothing of its own is what an item gets when the resource pack of the server is missing. */
    private static boolean plain(ItemStack s) { var m = s.get(DataComponents.ITEM_MODEL); return m == null || m.getPath().equals("paper"); }

    private static CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> face(ItemStack s) { var who = s.get(DataComponents.PROFILE); return who == null ? null : Minecraft.getInstance().playerSkinRenderCache().lookup(who); }
    private static boolean loaded(CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> f) {
        return f != null && f.isDone() && !f.isCompletedExceptionally() && f.join().map(i -> i.playerSkin().body() instanceof ClientAsset.DownloadedTexture).orElse(false);
    }
    /** Heads get their picture from the game's own texture server. Asked for early, so it is there when it is needed. */
    static void warm(int from) { for (String id : Loot.heads(from)) try { face(Loot.stack(id)); } catch (RuntimeException ignored) { } }

    private boolean measure() {
        float[] all = {9, 9, 9, -9, -9, -9}, rim = all.clone();
        boolean[] other = {false};
        // the game is asked to draw the item into this listener; it only looks where the corners are
        SubmitNodeCollector[] self = {null};
        self[0] = (SubmitNodeCollector) Proxy.newProxyInstance(LootModel.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, (p, method, a) -> {
            if (method.getName().equals("order")) return self[0];
            if (method.getDeclaringClass() == Object.class) return method.getName().equals("equals") ? p == a[0] : method.getName().equals("hashCode") ? 1 : "measure";
            if (!method.getName().equals("submitItem")) { other[0] = true; return null; }
            PoseStack ps = (PoseStack) a[0];
            for (Object q : (List<?>) a[6]) if (q instanceof BakedQuad b) for (int i = 0; i < 4; i++) {
                Vector3f v = ps.last().pose().transformPosition(new Vector3f(b.position(i)));
                add(all, v);
                if (b.direction().getAxis() != Direction.Axis.Z) add(rim, v);
            }
            return null;
        });
        state.submit(new PoseStack(), self[0], 0xF000F0, 0, 0);
        float[] b = all;
        if (other[0] || all[3] < all[0]) { AABB m = state.getModelBoundingBox(); b = new float[]{(float) m.minX, (float) m.minY, (float) m.minZ, (float) m.maxX, (float) m.maxY, (float) m.maxZ}; }
        else if (all[5] - all[2] < 0.1f) { if (rim[3] > rim[0]) b = rim; deep = 3f; } // a flat picture: the game cuts it out one pixel thick, here it is a real block of three
        x = (b[0] + b[3]) / 2; y = (b[1] + b[4]) / 2; z = (b[2] + b[5]) / 2;
        size = Math.max(b[3] - b[0], b[4] - b[1]);
        if (deep == 1) { float d = b[5] - b[2]; size = Math.max(size, Math.max((b[3] - b[0]) * 0.8f + d * 0.6f, (b[4] - b[1]) * 0.95f + d * 0.31f)); } // a cube is wider when it is turned
        return size > 0.01f && size < 20;
    }
    private static void add(float[] b, Vector3f v) { b[0] = Math.min(b[0], v.x); b[1] = Math.min(b[1], v.y); b[2] = Math.min(b[2], v.z); b[3] = Math.max(b[3], v.x); b[4] = Math.max(b[4], v.y); b[5] = Math.max(b[5], v.z); }
}
