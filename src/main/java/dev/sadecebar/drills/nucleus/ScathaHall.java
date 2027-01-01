package dev.sadecebar.drills.nucleus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.sadecebar.drills.forge.SkyblockItems;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The hall of fame of the Scatha pets: a small file on this computer. */
public final class ScathaHall {
    private ScathaHall() {}
    /** kills = it came with this Scatha since the pet before, 0 = nobody has said it; magic = "108" or null; tool = what has beaten it: an item id of SkyBlock, "minecraft:...", or empty */
    public record Pet(String date, int kills, String magic, String tool) {}
    private static final class Data { List<Pet> pets = new ArrayList<>(); }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-scatha-pets.json");
    private static Data data;
    private static ScathaPet newest; // may still learn something
    private static Pet kept;         // how it stands in the file
    private static boolean broken;

    private static Data data() {
        if (data == null) {
            data = new Data();
            try { if (Files.exists(FILE)) { Data d = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Data.class); if (d != null && d.pets != null) { d.pets.removeIf(Objects::isNull); data = d; } } }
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

    /** A real drop. Kept at once, shown in the menu when it is no secret any more. */
    static void add(ScathaPet p) {
        try {
            newest = p;
            data().pets.add(kept = new Pet(LocalDate.now().toString(), p.kills, p.magic, id(p.tool)));
            save();
        } catch (Throwable t) { NucleusChat.problem("keeping a scatha pet", t); }
    }
    /** The number of Scathas or the Magic Find of the newest one became known. */
    static void look() {
        if (newest == null || kept == null || newest.kills == kept.kills() && Objects.equals(newest.magic, kept.magic())) return;
        int i = data().pets.lastIndexOf(kept);
        if (i < 0) return;
        data().pets.set(i, kept = new Pet(kept.date(), newest.kills, newest.magic, kept.tool()));
        save();
    }

    /** Newest first. */
    public static List<Pet> pets() {
        List<Pet> l = new ArrayList<>(data().pets);
        if (kept != null && ScathaDrops.secret()) l.remove(l.lastIndexOf(kept));
        return l.reversed();
    }

    private static String id(ItemStack s) {
        if (s == null || s.isEmpty()) return "";
        String id = SkyblockItems.idOf(s);
        return id != null && !id.isEmpty() ? id : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }
    static ItemStack tool(Pet p) {
        String id = p.tool() == null ? "" : p.tool();
        try { return id.isEmpty() ? ItemStack.EMPTY : id.startsWith("minecraft:") ? new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))) : Loot.stack(id); }
        catch (RuntimeException e) { return ItemStack.EMPTY; }
    }
    /** Only for tests. */
    static void forget() { data = null; newest = null; kept = null; broken = false; }
}
