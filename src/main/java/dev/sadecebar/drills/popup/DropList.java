package dev.sadecebar.drills.popup;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The built-in list of drops that get a pop-up. */
public final class DropList {
    public static final class Drop {
        public final String id, name, rarity, odds, sources;
        public Drop(String id, String name, String rarity, String odds, String sources) { this.id = id; this.name = name; this.rarity = rarity; this.odds = odds; this.sources = sources; }
        public int color() {
            return switch (rarity) {
                case "MYTHIC" -> 0xFF55FF;
                case "LEGENDARY" -> 0xFFAA00;
                case "EPIC" -> 0xB04FE0;
                case "RARE" -> 0x6B8CFF;
                case "UNCOMMON" -> 0x55FF55;
                case "SPECIAL" -> 0xFF5555;
                default -> 0xE8E8E8;
            };
        }
    }

    public static final List<Drop> ALL = new ArrayList<>();
    public static final Map<String, Drop> BY_ID = new HashMap<>();
    public static final Map<String, Drop> BY_NAME = new HashMap<>();

    public static void load() {
        try (Reader r = new InputStreamReader(DropList.class.getResourceAsStream("/assets/sadecebar_drills/drops.json"), StandardCharsets.UTF_8)) {
            JsonArray arr = new Gson().fromJson(r, JsonArray.class);
            for (JsonElement e : arr) {
                JsonObject o = e.getAsJsonObject();
                List<String> from = new ArrayList<>();
                if (o.has("s")) for (JsonElement s : o.getAsJsonArray("s")) from.add(s.getAsString());
                Drop d = new Drop(o.get("id").getAsString(), o.get("n").getAsString(), o.get("r").getAsString(), o.get("o").getAsString(), String.join(", ", from));
                ALL.add(d);
                BY_ID.put(d.id, d);
                BY_NAME.put(d.name.toLowerCase(Locale.ROOT), d);
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] drop list failed to load: " + t); }
    }
}
