package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sadecebar.drills.nucleus.stage.Actor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** A real item with the look of a head: a pet or a prize. Its picture comes from the game's own texture server, so it may be late. Then draw() says no and the scene draws something plain instead, never the default face. */
final class Head {
    private final ItemStack stack;
    private final ItemStackRenderState state = new ItemStackRenderState();
    private CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> face;
    private int real; // 0 = not asked yet, 1 = the real item, 2 = something plain

    Head(ItemStack stack) {
        this.stack = stack;
        var who = stack.get(DataComponents.PROFILE);
        if (who != null) face = Minecraft.getInstance().playerSkinRenderCache().lookup(who); // starts loading now
    }
    /** Decided once, so it never changes while you look at it. */
    boolean ready() {
        if (real == 0) {
            real = 2;
            try {
                boolean ok = !stack.isEmpty();
                if (ok && face != null) ok = face.isDone() && !face.isCompletedExceptionally() && face.join().map(f -> f.playerSkin().body() instanceof ClientAsset.DownloadedTexture).orElse(false);
                if (ok) { Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0); real = 1; }
            } catch (RuntimeException e) { real = 2; }
        }
        return real == 1;
    }
    /** The whole picture of this head (64 x 64), or null as long as it is not there. */
    com.mojang.blaze3d.textures.GpuTextureView picture() {
        if (face == null || !ready()) return null;
        return Minecraft.getInstance().getTextureManager().getTexture(face.join().get().playerSkin().body().texturePath()).getTextureView();
    }
    /** The middle of the head is at 0 of ps, it looks to +z. */
    boolean draw(Actor actor, PoseStack ps, double size) {
        if (!ready()) return false;
        float s = (float) (size * 2);
        ps.pushPose(); ps.scale(s, s, s); ps.translate(0, 0.25, 0); actor.item(state, ps); ps.popPose();
        return true;
    }
    /** x, y, z = the middle, turn 0 looks to +z. Has to be between actor.begin and actor.end. */
    boolean draw(Actor actor, double x, double y, double z, double turn, double down, double tilt, double size) {
        if (!ready()) return false;
        PoseStack ps = new PoseStack();
        ps.translate(x, y, z);
        ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(turn)).rotateX((float) Math.toRadians(down)).rotateZ((float) Math.toRadians(tilt)));
        float s = (float) (size * 2);
        ps.scale(s, s, s);
        ps.translate(0, 0.25, 0);
        actor.item(state, ps);
        return true;
    }
}
