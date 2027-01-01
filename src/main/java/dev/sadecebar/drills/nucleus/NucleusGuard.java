package dev.sadecebar.drills.nucleus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Looks after the player while a cutscene covers the screen. Nothing ends it, only skipping (wish of the player): no damage, teleport, menu, chat, death,
 * worm or cold, and not even another server. It plays on behind all of them. After damage, in dangerous cold and in another world the skip button shows up by itself.
 * Only who has left the server altogether has nothing to see any more.
 */
final class NucleusGuard {
    private NucleusGuard() {}

    /** gone = there is no world any more in which the drops could be shown */
    enum Reason { SKIP(false), LEFT(true), TOO_LONG(false); final boolean gone; Reason(boolean gone) { this.gone = gone; } }

    private static Object level;
    private static LocalPlayer who;
    private static int hurt, slot, slotKept;
    private static float health, most;
    private static boolean freezing;

    static void begin(Minecraft mc) {
        level = mc.level; who = mc.player;
        NucleusSkip.begin();
        if (who == null) return;
        slot = who.getInventory().getSelectedSlot();
        slotKept = 20;
        freezing = false;
        remember();
    }

    private static void remember() {
        hurt = who.hurtTime; health = who.getHealth(); most = who.getMaxHealth();
        int s = who.getInventory().getSelectedSlot();
        slotKept = s == slot ? slotKept + 1 : 0;
        slot = s;
    }

    /** null = it goes on */
    static Reason look(Minecraft mc) {
        if (mc.level == null || mc.player == null) return left(mc) ? Reason.LEFT : null; // between two servers there is no world for a moment
        if (mc.level != level) { level = mc.level; NucleusShow.hurt(); }
        if (mc.player != who) { who = mc.player; remember(); return null; } // a new body, after death or in another world
        // the hearts also change when another item in the hand gives more health, that is not damage
        if (who.hurtTime > hurt || who.getHealth() < health - 1 && who.getMaxHealth() == most && slotKept > 10) NucleusShow.hurt();
        remember();
        if (NucleusShow.ofCorpse() && mc.player.tickCount % 10 == 0) { boolean cold = cold(mc) >= COLD; if (cold && !freezing) NucleusShow.hurt(); freezing = cold; }
        return null;
    }
    /** Not between two servers, but in a menu of the game outside of every world. */
    static boolean left(Minecraft mc) {
        var s = mc.gui.screen();
        return s instanceof net.minecraft.client.gui.screens.TitleScreen || s instanceof net.minecraft.client.gui.screens.DisconnectedScreen || s instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
    }

    /** At 100 one freezes to death. */
    private static final int COLD = 80;
    private static final java.util.regex.Pattern LINE = java.util.regex.Pattern.compile("Cold: -?(\\d{1,3})");
    /** How cold the player is, from the line of the scoreboard. 0 = there is none. */
    static int cold(Minecraft mc) {
        try {
            var b = mc.level.getScoreboard();
            var o = b.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
            if (o == null) return 0;
            for (var e : b.listPlayerScores(o)) {
                var m = LINE.matcher(net.minecraft.world.scores.PlayerTeam.formatNameForTeam(b.getPlayersTeam(e.owner()), e.ownerName()).getString().replaceAll("\u00a7.", ""));
                if (m.find()) return Integer.parseInt(m.group(1));
            }
        } catch (RuntimeException ignored) { }
        return 0;
    }
}
