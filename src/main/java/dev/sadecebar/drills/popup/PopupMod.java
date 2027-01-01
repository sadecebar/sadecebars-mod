package dev.sadecebar.drills.popup;

import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.shards.ShardFeature;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Pop-up animation for chosen rare drops, and the forge to-do list. Display only: nothing is sent, nothing is clicked. */
public class PopupMod implements ClientModInitializer {
    private static volatile boolean pendingOpen = false;

    private static void openHub(net.minecraft.client.Minecraft mc) {
        if (!(mc.gui.screen() instanceof HubScreen)) mc.gui.setScreen(InSkyblock.menu(mc.gui.screen()));
    }

    /** Opens the menu, or says in the player's own chat why not. */
    private static int command(FabricClientCommandSource s) {
        if (InSkyblock.now()) pendingOpen = true;
        else s.sendFeedback(Component.literal("Sadecebar's Mod: ").withStyle(ChatFormatting.GOLD).append(Component.literal("join Hypixel SkyBlock first").withStyle(ChatFormatting.WHITE)));
        return 1;
    }

    @Override
    public void onInitializeClient() {
        try {
            PopupConfig.load();
            DropList.load();
            PopupName.init();
            PauseButton.init();

            ForgeFeature.I.init();
            ShardFeature.I.init();
            dev.sadecebar.drills.nucleus.NucleusFeature.init();

            ClientTickEvents.END_CLIENT_TICK.register(mc -> {
                try {
                    InSkyblock.look(mc);
                    DropDetector.tick(mc);
                    ForgeFeature.I.tick(mc);
                    ShardFeature.I.tick(mc);
                    if (pendingOpen) { pendingOpen = false; openHub(mc); }
                } catch (Throwable ignored) {}
            });
            ClientTickEvents.END_CLIENT_TICK.register(dev.sadecebar.drills.nucleus.NucleusFeature::tick);
            try {
                dev.sadecebar.drills.track.TrackFeature.I.init();
                ClientTickEvents.END_CLIENT_TICK.register(dev.sadecebar.drills.track.TrackFeature.I::tick);
            } catch (Throwable t) { System.err.println("[sadecebar_drills] no tracker (the rest works): " + t); }
            try {
                dev.sadecebar.drills.acc.AccFeature.I.init();
                ClientTickEvents.END_CLIENT_TICK.register(dev.sadecebar.drills.acc.AccFeature.I::tick);
            } catch (Throwable t) { System.err.println("[sadecebar_drills] no accessory helper (the rest works): " + t); }
            ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
                dispatcher.register(ClientCommands.literal("sadecebar").then(ShardFeature.I.command()).executes(c -> command(c.getSource())));
                if (dispatcher.getRoot().getChild("sbmod") == null) // short name, only if no other mod uses it
                    dispatcher.register(ClientCommands.literal("sbmod").executes(c -> command(c.getSource())));
                dev.sadecebar.drills.nucleus.NucleusFeature.command(dispatcher);
            });
            System.out.println("[sadecebar_drills] Sadecebar's Mod ready, " + DropList.ALL.size() + " drops");
        } catch (Throwable t) {
            System.err.println("[sadecebar_drills] drop pop-up failed to start (game continues normally): " + t);
        }
    }
}
