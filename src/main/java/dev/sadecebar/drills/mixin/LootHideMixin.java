package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.DragonDrops;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The dragon pet on the ground is not drawn until its cutscene has shown it. Only the drawing: it lies there and can be picked up as always. */
@Mixin(value = EntityRenderDispatcher.class, remap = false)
public class LootHideMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void sadecebar$hide(Entity e, Frustum f, double x, double y, double z, CallbackInfoReturnable<Boolean> ci) { try { if (DragonDrops.hides(e)) ci.setReturnValue(false); } catch (Throwable ignored) { } }
}
