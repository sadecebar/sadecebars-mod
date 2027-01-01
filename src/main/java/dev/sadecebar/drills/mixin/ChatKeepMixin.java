package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.NucleusChat;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The loot lines of a Crystal Nucleus run wait until the animation is over. */
@Mixin(value = ChatComponent.class, remap = false, priority = 500)
public class ChatKeepMixin {
    @Inject(method = "addServerSystemMessage", at = @At("HEAD"), cancellable = true, remap = false)
    private void sadecebar$server(Component text, CallbackInfo ci) { try { if (NucleusChat.keep(text, true)) ci.cancel(); } catch (Throwable ignored) { } }

    @Inject(method = "addClientSystemMessage", at = @At("HEAD"), cancellable = true, remap = false)
    private void sadecebar$client(Component text, CallbackInfo ci) { try { if (NucleusChat.keep(text, false)) ci.cancel(); } catch (Throwable ignored) { } }
}
