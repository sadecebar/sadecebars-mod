package dev.sadecebar.drills.nucleus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * One quiet sound when the drops appear, taken from the game itself by its name. Never one for every item, no notes.
 * With something rare in it one deep soft sound lies under it.
 */
public final class NucleusSound {
    private NucleusSound() {}
    /** gain makes all of them equally loud */
    private record Pick(String name, String help, String event, float pitch, float gain) {}
    private static final Pick[] PICKS = {
        new Pick("Pop", "Like picking up an item", "entity.item.pickup", 0.6f, 0.55f),
        new Pick("Bundle", "Like emptying a bundle", "item.bundle.drop_contents", 0.9f, 1f),
        new Pick("Leather", "Like putting on leather", "item.armor.equip_leather", 0.8f, 0.7f)};
    private static final Pick DEEP = new Pick("", "", "entity.ender_dragon.flap", 0.6f, 0.32f); // one slow beat of wings, far away
    private static SoundInstance last, under;

    public static int count() { return PICKS.length; }
    private static Pick pick() { return PICKS[Math.floorMod(NucleusConfig.I.dropSound, PICKS.length)]; }
    public static String name() { return pick().name; }
    public static String help() { return pick().help; }

    static void drops(Loot l) {
        boolean rare = false;
        for (Loot.Entry e : l.entries) if (e.special() != null || e.more() && !e.name().startsWith("Pickonimbus")) rare = true; // a Pickonimbus is in more than half of the runs
        play(rare);
    }

    static void play(boolean rare) {
        try {
            var m = Minecraft.getInstance().getSoundManager();
            if (last != null) m.stop(last); // a new run while the old one is still heard
            if (under != null) m.stop(under);
            last = under = null;
            float v = NucleusConfig.I.dropGain();
            if (v <= 0) return;
            m.play(last = sound(pick(), v));
            if (rare) m.play(under = sound(DEEP, v));
        } catch (Throwable t) { NucleusChat.problem("playing a sound", t); }
    }
    private static SoundInstance sound(Pick p, float v) { return SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(p.event)), p.pitch, v * p.gain); }
}
