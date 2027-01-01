package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.NucleusChat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Other mods write into the chat this way. After that their line looks like one of the server, so it is remembered here who wrote it. Nothing is changed. */
@Mixin(value = LocalPlayer.class, remap = false)
public class ModLineMixin {
    @Inject(method = "sendSystemMessage", at = @At("HEAD"), remap = false)
    private void sadecebar$begin(Component text, CallbackInfo ci) { NucleusChat.modLine(text); }

    @Inject(method = "sendSystemMessage", at = @At("RETURN"), remap = false)
    private void sadecebar$end(Component text, CallbackInfo ci) { NucleusChat.modLine(null); }
}
