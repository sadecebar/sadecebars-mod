package dev.sadecebar.drills.nucleus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The hall of fame of the dragon pets: a small file on this computer. It listens to the lines of a dragon fight that everybody can read in the chat. */
public final class DragonHall {
    private DragonHall() {}
    /** eyes = Summoning Eyes of the player in this fight, position = place in the damage list (0 = not known), after = dragons since the pet before, this one counted */
    public record Pet(String date, boolean legendary, String dragon, int eyes, int position, int after) {}
    private static final class Data { int since; List<Pet> pets = new ArrayList<>(); }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-dragon-pets.json");
    private static final Pattern PLACE = Pattern.compile("^Your Damage: .*\\(Position #(\\d{1,3})\\).*$"), PLACED = Pattern.compile("^\\W*You placed a Summoning Eye!.*$");
    private static Data data;
    private static int placed, eyes, position;
    private static boolean counted = true;
    private static String dragon = "";
    private static Pet fresh; // not told before the reveal is over
    private static boolean broken;

    private static Data data() {
        if (data == null) {
            data = new Data();
            try { if (Files.exists(FILE)) { Data d = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Data.class); if (d != null && d.pets != null) { d.pets.removeIf(java.util.Objects::isNull); data = d; } } }
            catch (Throwable t) { broken = true; NucleusChat.problem("reading the hall of fame", t); } // then the file is left as it is
        }
        return data;
    }
    private static void save() {
        if (broken) return;
        try {
            Path part = FILE.resolveSibling(FILE.getFileName() + ".new");
            Files.writeString(part, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(part, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Throwable t) { NucleusChat.problem("saving the hall of fame", t); }
    }

    /** Every line of the chat while the player is in The End. */
    static void line(String text) {
        String t = text.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", "").strip();
        if (PLACED.matcher(t).matches()) { placed++; return; }
        if (t.startsWith("You recovered a Summoning Eye!")) { placed = Math.max(0, placed - 1); return; }
        if (counted) return;
        Matcher m = PLACE.matcher(t);
        if (!m.matches()) return;
        position = Integer.parseInt(m.group(1));
        counted = true; // took part in this fight
        data().since++;
        save();
    }
    static void spawned() { eyes = placed; placed = 0; }
    static void down(String type) { dragon = type; position = 0; counted = false; }
    static void left() { placed = eyes = 0; counted = true; }

    /** The pet of this dragon. Kept at once, shown in the menu when the reveal is over. */
    static void pet(boolean legendary) {
        Data d = data();
        d.pets.add(fresh = new Pet(LocalDate.now().toString(), legendary, dragon, eyes, position, Math.max(1, d.since)));
        d.since = 0;
        save();
    }

    /** Newest first. */
    public static List<Pet> pets() {
        List<Pet> l = new ArrayList<>(data().pets);
        if (fresh != null && DragonDrops.untold()) l.remove(fresh);
        return l.reversed();
    }
    /** -1 = there is something that must not be told yet */
    public static int since() { return fresh != null && DragonDrops.untold() ? -1 : data().since; }
    /** Only for tests. */
    static void forget() { data = null; fresh = null; broken = false; left(); }
}
