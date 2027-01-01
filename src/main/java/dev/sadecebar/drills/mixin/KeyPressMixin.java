package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.NucleusSkip;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Any key shows the skip button of a cutscene. Only listens, the key goes on to the game. */
@Mixin(value = KeyboardHandler.class, remap = false)
public class KeyPressMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), remap = false)
    private void sadecebar$key(long window, int action, KeyEvent event, CallbackInfo ci) { if (action == 1) try { NucleusSkip.key(event); } catch (Throwable ignored) { } }
}
