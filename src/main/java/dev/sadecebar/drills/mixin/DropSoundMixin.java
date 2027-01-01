package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.ScathaDrops;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scatha-Pro also has a sound for an achievement, and a pet drop unlocks one. Only its sounds, and only while the pet is still a surprise. */
@Mixin(value = SoundManager.class, remap = false)
public class DropSoundMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void sadecebar$wait(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> ci) {
        try { if (ScathaDrops.secret() && sound != null && sound.getClass().getName().startsWith("namelessju.scathapro.") && ScathaDrops.stops()) ci.setReturnValue(SoundEngine.PlayResult.NOT_STARTED); } catch (Throwable ignored) { }
    }
}
