package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.Special;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/** The finished sounds of the scenes, kept as plain numbers. Everything here is slow and runs beside the game. */
final class Sounds {
    private final Map<Special, short[]> done = new EnumMap<>(Special.class);

    synchronized short[] get(Special s) { return done.get(s); }
    synchronized boolean has(Special s) { return done.containsKey(s); }
    synchronized void forget() { done.clear(); crack = null; small.clear(); quiet = null; }
    private volatile short[] crack;
    /** the one crack of the start, null = not ready */
    short[] crack() { return crack; }
    void makeCrack() {
        if (crack == null) try { crack = Mixer.mix(own("crack.json"), null, null, Sounds::game); }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no sound for the crack: " + t); }
    }

    /** null inside = this scene stays silent */
    void make(Special s) {
        if (has(s)) return;
        short[] r = null;
        try {
            r = switch (s) {
                case QUICK_CLAW -> whole(own("claw.ogg"));
                case JADE_DYE -> Mixer.mix(own("jade.json"), own("jade_own.ogg"), own("jade_echo.ogg"), Sounds::game);
                case DIVANS_ALLOY -> Mixer.mix(own("alloy.json"), own("alloy_own.ogg"), own("alloy_echo.ogg"), Sounds::game);
                case SHATTERED_LOCKET -> part("locket");
                case FROSTBITTEN_DYE -> part("frost");
                case SCATHA -> { // what falls out of the hand is a track of its own
                    short[] all = tunnel("scatha"), thing = tunnel("scatha_item");
                    quiet = java.util.Arrays.copyOfRange(all, FALLS * 2, FALLS * 2 + thing.length);
                    yield join(all, thing, FALLS);
                }
                case DRAGON_EPIC, DRAGON_LEGENDARY -> { // up to the opened eyes both are one and the same track, number for number
                    if (nest == null) nest = part("dragon");
                    yield join(nest, part(s == Special.DRAGON_EPIC ? "dragon_epic" : "dragon_gold"), (int) Math.round(WhenDragon.KNOWN * Track.RATE));
                }
            };
        } catch (Throwable t) { System.err.println("[sadecebar_drills] the sound of " + s + " could not be made, the scene stays silent: " + t); }
        finally { Mixer.done(); }
        synchronized (this) { done.put(s, r); }
    }

    private static final int FALLS = (int) Math.round((WhenScatha.CLANG - 0.05) * Track.RATE);
    private volatile short[] quiet; // the same moment without it
    /** The sound of the Scatha pet for an empty hand: nothing falls, so there is nothing to hear. */
    short[] bare(short[] all) { short[] q = quiet; if (q == null || all == null) return all; short[] r = all.clone(); System.arraycopy(q, 0, r, FALLS * 2, q.length); return r; }
    private static short[] tunnel(String name) throws IOException { return Mixer.mix(own(name + ".json"), own(name + "_own.ogg"), own("scatha_echo.ogg"), Sounds::game); } // narrow stone, a shorter echo
    private short[] nest; // only on the thread that mixes
    private static short[] part(String name) throws IOException { return Mixer.mix(own(name + ".json"), own(name + "_own.ogg"), own("alloy_echo.ogg"), Sounds::game); } // the same hall as the alloy
    /** The second one comes in at this moment, over what still rings of the first one. */
    static short[] join(short[] a, short[] b, int at) {
        short[] r = java.util.Arrays.copyOf(a, Math.max(a.length, at * 2 + b.length));
        for (int i = 0; i < b.length; i++) r[at * 2 + i] = (short) Math.max(-32768, Math.min(32767, r[at * 2 + i] + b[i]));
        return r;
    }

    // ---- the "???" on the screen: its shaking, how it swallows the screen, and the three ways it opens
    static final String ROLL = "roll", LAND = "land", MYSTERY = "mystery", SUCK = "suck", OPEN = "open";
    private final Map<String, short[]> small = new java.util.concurrent.ConcurrentHashMap<>();
    short[] small(String name) { return small.get(name); }
    void makeSmall() {
        for (String n : new String[]{ROLL, LAND, MYSTERY, SUCK, OPEN + 0, OPEN + 1, OPEN + 2}) if (!small.containsKey(n)) try { small.put(n, part(n)); }
        catch (Throwable t) { System.err.println("[sadecebar_drills] no sound " + n + ": " + t); small.put(n, new short[0]); }
        short[] roll = small.get(ROLL), land = small.get(LAND);
        small.put(ROLL_HIDDEN, land.length == 0 ? roll : join(roll, land, (int) Math.round(dev.sadecebar.drills.nucleus.NucleusShow.LANDS * Track.RATE)));
        Mixer.done();
    }
    /** The wheels when the last one stops on the "???". */
    static final String ROLL_HIDDEN = "roll_hidden";
    boolean smallReady() { return small.containsKey(ROLL_HIDDEN); }

    private static InputStream own(String name) { return Sounds.class.getResourceAsStream("/assets/sadecebar_drills/scene/" + name); }
    /** The sound as the game brings it, not as a sound pack changes it: the scene is tuned to it. */
    private static InputStream game(String name) throws IOException {
        var r = Minecraft.getInstance().getVanillaPackResources().getResource(PackType.CLIENT_RESOURCES, Identifier.withDefaultNamespace("sounds/" + name + ".ogg"));
        if (r == null) throw new IOException("the game has no sound " + name);
        return r.get();
    }

    /** A finished stereo file. */
    static short[] whole(InputStream file) throws IOException {
        Mixer.Wave w = Mixer.read(file);
        short[] r = new short[w.length() * 2];
        for (int i = 0; i < w.length(); i++) { r[2 * i] = to16(w.l()[i]); r[2 * i + 1] = to16(w.r()[i]); }
        return r;
    }
    private static short to16(float f) { return (short) Math.max(-32768, Math.min(32767, Math.round(f * 32767))); }
}
