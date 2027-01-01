package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.NucleusSkip;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same for the buttons of the mouse. */
@Mixin(value = MouseHandler.class, remap = false)
public class MousePressMixin {
    @Inject(method = "onButton", at = @At("HEAD"), remap = false)
    private void sadecebar$button(long window, MouseButtonInfo button, int action, CallbackInfo ci) { if (action == 1) try { NucleusSkip.mouse(button.button()); } catch (Throwable ignored) { } }
}
