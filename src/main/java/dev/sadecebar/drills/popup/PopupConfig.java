package dev.sadecebar.drills.popup;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Local settings file only. */
public final class PopupConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-drop-popup.json");
    public static PopupConfig I = new PopupConfig();

    public boolean enabled = true;
    public double scale = 1.0;       // size of the pop-up
    public int ticks = 60;           // how long it stays
    public int sound = 1;             // 0 off, 1 totem, 2 level-up, 3 challenge complete
    public int volume = 8;            // 1..10
    public boolean tilted = true;     // tilt the item so its depth shows
    public boolean showName = true;
    public Set<String> disabled = new HashSet<>();
    public boolean pristine = true;   // a gemstone flies out of the block when Pristine gives some
    public boolean pristineOnlyGold = false; // only when it was a lot at once
    public double pristineGold = 1.5; // gold from so many times the usual amount
    public double pristineSize = 1;   // 0.5..2
    public double pristineSeconds = 1.2; // how long one stays
    public double pristineFar = 1;    // how far from the crosshair they fly, 0.5..2

    // forge to-do list
    public boolean forgeEnabled = true;
    public boolean forgeMinimized = false;
    public double quickForge = 0;     // Quick Forge perk in percent, only used until it was read from the game
    public boolean forgeTips = true;    // "forge next" lines under the list
    public boolean forgeDebug = false;  // show and log the title of every menu
    public List<String> forgeTitles = defaultForgeTitles();

    // shard planner
    public boolean shardEnabled = true;    // list beside the Hunting Box, Attribute and Fusion menus
    public boolean shardMinimized = false;

    // accessory helper
    public boolean accessoryEnabled = true;  // list beside the Accessory Bag
    public boolean accessoryMinimized = false;
    public boolean accessoryDots = true;     // small R and E in the bag
    public boolean accessoryReady = true;    // a line in the chat when everything for one is there, or when the NPC who sells it is back
    public boolean accessoryLog = false;     // write down what the bag shows, to a file on this computer

    public boolean shardDebug = true;   // write the texts of the menus to a file on this computer

    /** Menu titles that count as "the forge" (a title has to start with one of these). */
    public static List<String> defaultForgeTitles() { return new ArrayList<>(List.of("The Forge", "Select Process", "Confirm Process")); }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                PopupConfig c = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), PopupConfig.class);
                if (c != null) { I = c; if (I.disabled == null) I.disabled = new HashSet<>(); if (I.forgeTitles == null) I.forgeTitles = defaultForgeTitles(); }
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] config read failed, using defaults: " + t); }
    }

    public static void save() {
        try { Files.writeString(FILE, GSON.toJson(I), StandardCharsets.UTF_8); }
        catch (Throwable t) { System.err.println("[sadecebar_drills] config save failed: " + t); }
    }
}
