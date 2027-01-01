package dev.sadecebar.drills.track;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.SkyblockItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The things that can be found in the Glacite Tunnels and the mineshafts. Everything else is not counted. */
final class TrackItems {
    private TrackItems() {}

    /** This many of an item become one of another. */
    record Made(String from, int many) {}
    private static final Map<String, Made> MADE = new HashMap<>();
    private static final Map<String, Double> NPC = new HashMap<>();
    private static final Pattern BOOK = Pattern.compile("\\((.+) ([IVX]+)\\)"), SHARD = Pattern.compile("^(.+) Shards?$");
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private static ForgeData data;

    static ForgeData data() {
        if (data != null) return data;
        ForgeData d = new ForgeData();
        try (Reader r = new InputStreamReader(TrackItems.class.getResourceAsStream("/assets/sadecebar_drills/track_items.json"), StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            ForgeData.readItems(o, d);
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("items").entrySet()) {
                JsonObject i = e.getValue().getAsJsonObject();
                if (i.has("k")) MADE.put(e.getKey(), new Made(i.get("b").getAsString(), i.get("k").getAsInt()));
                if (i.has("npc")) NPC.put(e.getKey(), i.get("npc").getAsDouble());
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] track_items failed to load: " + t); }
        also();
        return data = d;
    }

    /** Only for their price: what a run through the Crystal Nucleus gives. The tracker does not count these. */
    private static final java.util.Set<String> ALSO = new java.util.HashSet<>();
    private static void also() {
        try (Reader r = new InputStreamReader(TrackItems.class.getResourceAsStream("/assets/sadecebar_drills/nucleus_items.json"), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, JsonElement> e : JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("items").entrySet()) {
                ALSO.add(e.getKey());
                JsonObject i = e.getValue().getAsJsonObject();
                if (i.has("npc")) NPC.putIfAbsent(e.getKey(), i.get("npc").getAsDouble());
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] prices of nucleus_items failed to load: " + t); }
    }
    /** Everything that needs a price. */
    static java.util.Set<String> priced() { java.util.Set<String> s = new java.util.HashSet<>(data().items.keySet()); s.addAll(ALSO); return s; }

    static boolean known(String id) { return id != null && data().item(id) != null; }
    static Made made(String id) { data(); return MADE.get(id); }
    /** What an NPC pays. 0 = no NPC buys it. */
    static double npc(String id) { data(); return NPC.getOrDefault(id, 0.0); }
    static boolean gem(String id) { return id.endsWith("_GEM"); }

    /** "Flawed Onyx Gemstone", also with a sign in front and with color codes. null = nothing that is counted here. */
    static String byName(String name) {
        String id = data().idForName(name);
        if (id != null) return id;
        String s = ForgeData.strip(name).trim();
        Matcher m = BOOK.matcher(s);
        if (s.startsWith("Enchanted Book") && m.find()) for (int i = 0; i < ROMAN.length; i++) if (ROMAN[i].equals(m.group(2))) { id = m.group(1).toUpperCase(Locale.ROOT).replace(' ', '_') + ";" + (i + 1); return known(id) ? id : null; }
        m = SHARD.matcher(s);
        if (m.find()) { id = "SHARD_" + m.group(1).toUpperCase(Locale.ROOT).replace(' ', '_'); if (known(id)) return id; }
        return null;
    }

    /** The same ids for a real item. A book is what is written in it. */
    static String of(ItemStack st) {
        String id = SkyblockItems.idOf(st);
        if (id == null) return null;
        if (id.equals("ENCHANTED_BOOK")) {
            var e = st.get(DataComponents.CUSTOM_DATA).copyTag().getCompoundOrEmpty("enchantments");
            if (e.keySet().size() != 1) return null;
            String k = e.keySet().iterator().next();
            id = k.toUpperCase(Locale.ROOT) + ";" + e.getIntOr(k, 0);
        }
        return known(id) ? id : null;
    }

    static ItemStack icon(String id) { return SkyblockItems.stack(data(), id); }
    static String name(String id) {
        int b = id.indexOf(';');
        if (b > 0) { // a book is known by its enchantment: "Ice Cold I"
            StringBuilder n = new StringBuilder();
            for (String w : id.substring(0, b).split("_")) n.append(w.charAt(0)).append(w.substring(1).toLowerCase(Locale.ROOT)).append(' ');
            int l = Integer.parseInt(id.substring(b + 1));
            return n + (l >= 1 && l <= ROMAN.length ? ROMAN[l - 1] : String.valueOf(l));
        }
        ForgeData.ItemInfo i = data().item(id);
        return i == null ? id : i.plainName.replaceAll("[^\\x20-\\x7e]", "").trim();
    }

    /** The color of its rarity, as a color code. */
    static String color(String id) {
        ForgeData.ItemInfo i = data().item(id);
        return i == null || i.name.length() < 2 || i.name.charAt(0) != '\u00a7' ? "\u00a7f" : i.name.substring(0, 2);
    }

    /** Only the tunnels and the mineshafts give these. */
    static boolean onlyHere(String id) {
        for (String s : new String[]{"GLACITE", "UMBER", "TUNGSTEN", "ONYX", "AQUAMARINE", "CITRINE", "PERIDOT", "SUSPICIOUS_SCRAP", "LITTLEFOOT"}) if (id.contains(s)) return true;
        return false;
    }

    /** The name of an item at the bazaar. */
    static String bazaar(String id) { return id.contains(";") ? "ENCHANTMENT_" + id.replace(';', '_') : id.replace('-', ':'); }
}
