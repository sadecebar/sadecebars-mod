package dev.sadecebar.drills.nucleus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Settings of the loot reveal. A file on this computer, nothing else. */
public final class NucleusConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-nucleus.json");
    public static NucleusConfig I = new NucleusConfig();

    public boolean enabled = true;
    public boolean surprise = true;     // hold the loot lines of the chat until the animation is over
    public boolean popup = true;        // the short one after a normal run
    public boolean claw = true, jade = true, alloy = true;
    public boolean dragonDrops = true;  // the drops of a dragon in the Dragon's Nest
    public boolean dragon = true;       // the cutscene of the Ender Dragon pet, the same switch for epic and legendary
    public boolean dragonBeams = true;  // a beam of light over loot of a dragon that still lies there after the reveal
    public boolean corpse = true;       // the loot of a Frozen Corpse in a Glacite Mineshaft
    public boolean locket = true;       // the cutscene of the Shattered Locket
    public boolean frost = true;        // the cutscene of the Frostbitten Dye
    public boolean scatha = true;       // the Scatha pet: hold everything that tells it, and show it
    public boolean scathaScene = true;  // its cutscene, before its card
    public boolean corpseRoll = true;   // its loot rolls and the best thing hides behind the "???"; false = the plain list at once
    public boolean nucleusProfit = true; // what a run is worth, below its drops
    public boolean corpseProfit = true; // what it is worth, below it
    public double corpseSeconds = 3.0;  // how long it stays, 2..6
    public boolean recorder = true;     // writes down what a dragon or a corpse gives and how it looks there, for building the reveals
    public double size = 1.0;           // of the drops on the screen
    public double seconds = 5.5;        // how long they stay, 3..6
    public int layout = 0;              // 0 = loose group above the crosshair, 1 = cluster at the right side
    public double atX = -1, atY = -1;   // own place of their middle, 0..1 of the screen, -1 = the usual place
    public int dropSound = 0;           // which of the sounds in NucleusSound
    public int dropVolume = 6;          // 0..10, only for the drops, quiet because it plays after every run
    public int volume = 7;              // 0..10
    public int shake = 10;              // 0..10
    public boolean calm = false;        // less flashing
    public int quality = 1;             // 0 low, 1 auto (high, and low when the computer is too slow for it), 2 high
    public boolean debug = false;

    public boolean wants(Special s) { return switch (s) { case QUICK_CLAW -> claw; case JADE_DYE -> jade; case DIVANS_ALLOY -> alloy; case DRAGON_EPIC, DRAGON_LEGENDARY -> dragon; case SHATTERED_LOCKET -> locket; case FROSTBITTEN_DYE -> frost; case SCATHA -> scathaScene; }; }
    public void want(Special s, boolean on) { switch (s) { case QUICK_CLAW -> claw = on; case JADE_DYE -> jade = on; case DIVANS_ALLOY -> alloy = on; case DRAGON_EPIC, DRAGON_LEGENDARY -> dragon = on; case SHATTERED_LOCKET -> locket = on; case FROSTBITTEN_DYE -> frost = on; case SCATHA -> scathaScene = on; } }
    /** The ear hears loudness in steps, so a straight line would sound wrong. */
    public float gain() { double v = Math.max(0, Math.min(10, volume)) / 10.0; return (float) (v * v); }

    /** The volume of the drops, the same way as {@link #gain}. */
    public float dropGain() { double v = Math.max(0, Math.min(10, dropVolume)) / 10.0; return (float) (v * v); }

    public static void load() {
        try {
            if (Files.exists(FILE)) { NucleusConfig c = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), NucleusConfig.class); if (c != null) I = c; }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] nucleus config read failed, using defaults: " + t); }
    }

    public static void save() {
        try { Files.writeString(FILE, GSON.toJson(I), StandardCharsets.UTF_8); }
        catch (Throwable t) { System.err.println("[sadecebar_drills] nucleus config save failed: " + t); }
    }
}
