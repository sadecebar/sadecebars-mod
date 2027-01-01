package dev.sadecebar.drills.popup;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;

/**
 * Shows the pop-up for an item. Uses the installed Scatha-Pro pop-up renderer (the same animation as its pet-drop pop-up),
 * and falls back to the game's own totem animation if Scatha-Pro is not there. Display only.
 */
public final class PopupShow {
    private PopupShow() {}

    public static final String[] SOUND_NAMES = {"Off", "Wither death", "Challenge done", "Totem", "Level up"};
    public static final String[] SOUND_HELP = {"Pop-ups stay silent", "Same as Scatha-Pro", "Same as Skyblocker", "Same as the totem", "Short and quiet"};

    public static void playSound(Minecraft mc) {
        try {
            PopupConfig c = PopupConfig.I;
            net.minecraft.sounds.SoundEvent e = switch (c.sound) {
                case 1 -> net.minecraft.sounds.SoundEvents.WITHER_DEATH;
                case 2 -> net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
                case 3 -> net.minecraft.sounds.SoundEvents.TOTEM_USE;
                case 4 -> net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP;
                default -> null;
            };
            if (e != null) mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(e, c.sound == 1 ? 0.8f : 1.0f, Math.max(1, Math.min(10, c.volume)) / 10f));
        } catch (Throwable ignored) { }
    }

    public static void show(Minecraft mc, ItemStack stack) { show(mc, stack, null); }

    /** drop = the entry of the drop list, for its name and rarity color; null = use the name of the item itself. */
    public static void show(Minecraft mc, ItemStack stack, DropList.Drop drop) {
        if (stack.isEmpty()) return;
        playSound(mc);
        String name = drop != null ? drop.name : dev.sadecebar.drills.forge.ForgeData.strip(stack.getHoverName().getString()).trim();
        int color = drop != null ? drop.color() : 0xFFFFFF;
        ItemStack one = stack.copy();
        one.setCount(1);
        try {
            Class<?> sp = Class.forName("namelessju.scathapro.ScathaPro");
            Object inst = sp.getMethod("instance").invoke(null);
            Object renderer = sp.getField("itemPopupRenderer").get(inst);
            Method popup = renderer.getClass().getMethod("popup", ItemStack.class, int.class, boolean.class, boolean.class);
            popup.invoke(renderer, one, Math.max(20, PopupConfig.I.ticks), PopupConfig.I.tilted, false);
            PopupName.show(name, color, Math.max(20, PopupConfig.I.ticks));
            return;
        } catch (Throwable ignored) {
            // Scatha-Pro missing or changed: use the vanilla totem pop-up instead
        }
        try { mc.gameRenderer.displayItemActivation(one); PopupName.show(name, color, 40); } catch (Throwable ignored) { }
    }
}
