package dev.sadecebar.drills.nucleus.scene;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.sadecebar.drills.forge.ForgeData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remembers how your own pets look when you open your Pets menu, so the scene can show the right one. Only looks at what is on the screen, clicks nothing. */
final class PetHeads {
    private static final Pattern MENU = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Pets(?: \\(\\d+/\\d+\\))?$");
    static final Pattern NAME = Pattern.compile("^\\[Lvl (\\d{1,3})] (.+?)(?: \\u2726)?$");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-nucleus-pets.json");
    private static final int MOST = 200;
    private static Map<String, String> faces; // name of the pet -> its picture, the way every head item carries it
    private static boolean changed;
    private static int wait;

    private PetHeads() {}

    /** once per tick */
    static void look(Minecraft mc) {
        if (--wait > 0) return;
        wait = 10;
        try {
            if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && MENU.matcher(ForgeData.strip(s.getTitle().getString()).trim()).find()) {
                for (Slot slot : s.getMenu().slots) if (!(slot.container instanceof Inventory)) see(slot.getItem());
            } else if (changed) save();
        } catch (Exception e) { wait = 1200; } // then it stays the way it is
    }
    private static void save() throws java.io.IOException { // first beside it, then in its place: never half a file
        changed = false;
        Path half = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        Files.writeString(half, new Gson().toJson(faces()), StandardCharsets.UTF_8);
        Files.move(half, FILE, StandardCopyOption.REPLACE_EXISTING);
    }
    private static void see(ItemStack i) {
        if (!i.is(Items.PLAYER_HEAD)) return;
        ResolvableProfile who = i.get(DataComponents.PROFILE);
        Matcher m = NAME.matcher(ForgeData.strip(i.getHoverName().getString()).trim());
        if (who == null || !m.find()) return;
        String name = m.group(2).trim(), face = who.partialProfile().properties().get("textures").stream().map(Property::value).findFirst().orElse("");
        if (face.isEmpty() || face.length() > 2000 || name.length() > 60) return;
        var lore = i.get(DataComponents.LORE); // two of the same kind: the one that is out counts
        boolean out = lore != null && lore.lines().stream().anyMatch(l -> l.getString().contains("Click to despawn"));
        Map<String, String> f = faces();
        if (face.equals(f.get(name)) || f.containsKey(name) && !out || f.size() >= MOST && !f.containsKey(name)) return;
        f.put(name, face); changed = true;
    }
    private static Map<String, String> faces() {
        if (faces == null) {
            faces = new TreeMap<>();
            try { if (Files.exists(FILE)) { Map<String, String> m = new Gson().fromJson(Files.readString(FILE), new TypeToken<Map<String, String>>() {}.getType()); if (m != null) m.forEach((k, v) -> { if (k != null && v != null) faces.put(k, v); }); } }
            catch (Exception e) { faces.clear(); } // a broken file is simply written again
        }
        return faces;
    }
    /** empty = never seen */
    static ItemStack head(String name) {
        String face = faces().get(name);
        if (face == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(Items.PLAYER_HEAD);
        s.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.nameUUIDFromBytes(face.getBytes(StandardCharsets.UTF_8)), "", new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", face))))));
        return s;
    }
}
