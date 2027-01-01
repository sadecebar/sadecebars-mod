package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.ScathaDrops;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The alert, the pop-up and the firework of Scatha-Pro for a pet drop. It has counted the drop before that, so its numbers stay right. Without Scatha-Pro, or when it has changed, nothing happens here. */
@Pseudo
@Mixin(targets = "namelessju.scathapro.miscellaneous.data.ScathaPetDrop", remap = false)
public class ScathaProMixin {
    @Inject(method = "playEffects", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void sadecebar$wait(CallbackInfo ci) { if (ScathaDrops.stops()) ci.cancel(); }
}
