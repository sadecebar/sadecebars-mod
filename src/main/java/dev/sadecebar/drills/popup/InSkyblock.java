package dev.sadecebar.drills.popup;

import dev.sadecebar.drills.forge.ForgeData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

import java.util.Locale;

/** Is the player in Hypixel SkyBlock right now? The menu only opens there. Looks only at what the game already knows, asks the server nothing. */
public final class InSkyblock {
    private static final long KEEP = 10_000; // the scoreboard is gone for a few seconds while changing islands
    private static Connection seenOn; // the connection SkyBlock was last seen on
    private static long seenAt;

    private InSkyblock() {}

    public static boolean now() {
        look(Minecraft.getInstance());
        return seenOn != null && System.currentTimeMillis() - seenAt < KEEP;
    }

    /** The menu, or outside SkyBlock a small screen that says where it opens. */
    public static Screen menu(Screen parent) { return now() ? new HubScreen(parent) : new JoinFirstScreen(parent); }

    /** Every tick, so it is known when SkyBlock was last seen. */
    static void look(Minecraft mc) {
        ClientPacketListener c = mc.getConnection(); // also null for a moment while changing islands
        if (seenOn != null && (!seenOn.isConnected() || c != null && c.getConnection() != seenOn)) seenOn = null; // left the server
        if (c == null || mc.level == null) return;
        Objective side = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        String title = side == null ? "" : ForgeData.strip(side.getDisplayName().getString()).trim();
        if (title.isEmpty()) return;
        ServerData server = c.getServerData();
        if (skyblock(title) && hypixel(server == null ? null : server.ip, c.serverBrand())) { seenOn = c.getConnection(); seenAt = System.currentTimeMillis(); }
        else seenOn = null; // the scoreboard of another game
    }

    static boolean skyblock(String title) { return ForgeData.strip(title).toUpperCase(Locale.ROOT).contains("SKYBLOCK"); }

    /** By address, or by what the server calls itself for players who join through another address. */
    static boolean hypixel(String address, String brand) {
        if (brand != null && brand.toLowerCase(Locale.ROOT).contains("hypixel")) return true;
        return address != null && address.trim().toLowerCase(Locale.ROOT).matches("(.+\\.)?hypixel\\.(net|io)\\.?(:\\d*)?");
    }
}
