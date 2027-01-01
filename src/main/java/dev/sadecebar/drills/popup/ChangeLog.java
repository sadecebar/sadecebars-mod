package dev.sadecebar.drills.popup;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** What changed in each version, newest first. The text is in changelog.json; a new version only needs new lines there. */
public final class ChangeLog {
    public record Version(String name, String date, List<String> changes) {}

    private static List<Version> all;

    private ChangeLog() {}

    public static List<Version> all() {
        if (all == null) {
            try (Reader r = new InputStreamReader(ChangeLog.class.getResourceAsStream("/assets/sadecebar_drills/changelog.json"), StandardCharsets.UTF_8)) {
                all = read(r);
            } catch (Throwable t) { all = List.of(); }
        }
        return all;
    }

    /** Leaves out what it cannot read; nothing readable gives an empty list. */
    public static List<Version> read(Reader r) {
        List<Version> l = new ArrayList<>();
        try {
            for (JsonElement e : new Gson().fromJson(r, JsonArray.class)) {
                try {
                    JsonObject o = e.getAsJsonObject();
                    List<String> changes = new ArrayList<>();
                    for (JsonElement c : o.getAsJsonArray("changes")) changes.add(c.getAsString());
                    l.add(new Version(o.get("version").getAsString(), o.has("date") ? o.get("date").getAsString() : "", changes));
                } catch (RuntimeException ignored) { }
            }
        } catch (Throwable t) { System.err.println("[sadecebar_drills] change log could not be read: " + t); }
        return l;
    }
}
