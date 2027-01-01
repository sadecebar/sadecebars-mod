package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.OtherTitles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SkyHanni writes "+ Refined Tungsten (2.8M)" in big letters while the loot still rolls. It has to wait until then. Without SkyHanni, or when it has changed, nothing happens here. */
@Pseudo
@Mixin(targets = "at.hannibal2.skyhanni.data.title.TitleContext", remap = false)
public class OtherTitleMixin {
    @Inject(method = {"tryRenderGlobalTitle", "tryRenderInventoryTitle"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void sadecebar$wait(CallbackInfo ci) { if (OtherTitles.waits(this)) ci.cancel(); }
}
