package dev.sadecebar.drills.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Cosmetic only: moves the user resource pack "Sadecebar's 3D Drills" to the end of the selected-pack list
 * (= highest priority), above the Hypixel server pack, so the 3D drill item models take effect.
 * Same technique other mods use to rank a pack on top. No game state is read or changed.
 */
@Mixin(targets = "net.minecraft.server.packs.repository.PackRepository", remap = false)
public abstract class PackRepositoryMixin {
    /** Pack file shown in the pack screen as file/<name>.zip */
    private static final String PREFIX = "file/Sadecebar's SkyBlock 3D";
    private static final String PREFIX_OLD = "file/Sadecebar's 3D Drills";


    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "openAllSelected", at = @At("RETURN"), cancellable = true, remap = false)
    private void sadecebar$drillsPackOnTop(CallbackInfoReturnable cir) {
        try {
            Object ret = cir.getReturnValue();
            if (!(ret instanceof List)) return;
            List list = (List) ret;
            Method packId = Class.forName("net.minecraft.server.packs.PackResources").getMethod("packId");
            List mine = new ArrayList();
            List others = new ArrayList();
            for (Object o : list) {
                Object id = packId.invoke(o);
                if (id instanceof String && (((String) id).startsWith(PREFIX) || ((String) id).startsWith(PREFIX_OLD))) mine.add(o); else others.add(o);
            }
            if (mine.isEmpty()) return;
            List all = new ArrayList(others);
            all.addAll(mine);
            if (!all.equals(list)) cir.setReturnValue(List.copyOf(all));
        } catch (Throwable ignored) {
            // never break pack loading
        }
    }
}
