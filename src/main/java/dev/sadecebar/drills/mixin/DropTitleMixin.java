package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.ScathaDrops;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A big title that names the pet before it has been shown. */
@Mixin(value = Hud.class, remap = false)
public class DropTitleMixin {
    @Inject(method = {"setTitle", "setSubtitle"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void sadecebar$wait(Component text, CallbackInfo ci) { try { if (ScathaDrops.stopsTitle(text)) ci.cancel(); } catch (Throwable ignored) { } }
}
