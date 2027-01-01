package dev.sadecebar.drills.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read only: where the container is drawn and which slot the mouse is on. */
@Mixin(value = AbstractContainerScreen.class, remap = false)
public interface ContainerScreenAccessor {
    @Accessor(value = "leftPos", remap = false) int sadecebar$left();
    @Accessor(value = "topPos", remap = false) int sadecebar$top();
    @Accessor(value = "imageWidth", remap = false) int sadecebar$width();
    @Accessor(value = "hoveredSlot", remap = false) Slot sadecebar$hovered();
}
