package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.ScathaDrops;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skyblocker and CaribouStonks show a rare drop like a used totem. While the pet is still a surprise that would tell it. */
@Mixin(value = GameRenderer.class, remap = false)
public class DropEffectMixin {
    @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void sadecebar$wait(ItemStack item, CallbackInfo ci) { try { if (ScathaDrops.stops()) ci.cancel(); } catch (Throwable ignored) { } }
}
