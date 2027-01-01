package dev.sadecebar.drills.forge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks Hypixel's public election page (no key, nothing about the player is sent) whether the mayor or minister
 * has the "Molten Forge" perk. Only while the forge or its settings are open, at most every half hour.
 */
public final class Mayor {
    private static final String URL = "https://api.hypixel.net/v2/resources/skyblock/election";
    private static final Pattern PERCENT = Pattern.compile("(\\d+(?:\\.\\d+)?)%");

    /** mayor = who rules; holder = who has Molten Forge, or null; percent = how much faster forging is */
    public record Result(String mayor, String holder, double percent) {
        public String text() { return holder == null ? "No forge bonus right now" : holder + " has Molten Forge: " + ForgeTodo.trim(percent) + "% faster"; }
    }

    public static volatile Result now;
    private static volatile long next;
    private static volatile boolean asking;

    private Mayor() {}

    public static void check(Executor worker, Runnable changed) {
        if (asking || System.currentTimeMillis() < next) return;
        asking = true;
        worker.execute(() -> {
            try {
                Result r = parse(RepoImport.text(URL));
                next = System.currentTimeMillis() + 30 * 60_000L;
                boolean other = !r.equals(now);
                now = r;
                if (other) changed.run();
            } catch (Throwable t) {
                next = System.currentTimeMillis() + 5 * 60_000L;
                System.err.println("[sadecebar_drills] mayor could not be read: " + t);
            }
            asking = false;
        });
    }

    public static Result parse(String json) {
        JsonObject m = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("mayor");
        String mayor = m.get("name").getAsString();
        if (m.has("perks")) for (JsonElement e : m.getAsJsonArray("perks")) {
            double p = percent(e.getAsJsonObject());
            if (p > 0) return new Result(mayor, mayor, p);
        }
        if (m.has("minister") && m.get("minister").isJsonObject()) {
            JsonObject mi = m.getAsJsonObject("minister");
            double p = mi.has("perk") ? percent(mi.getAsJsonObject("perk")) : 0;
            if (p > 0) return new Result(mayor, mi.get("name").getAsString(), p);
        }
        return new Result(mayor, null, 0);
    }

    private static double percent(JsonObject perk) {
        if (!perk.get("name").getAsString().equals("Molten Forge")) return 0;
        Matcher m = PERCENT.matcher(perk.has("description") ? ForgeData.strip(perk.get("description").getAsString()) : "");
        double p = m.find() ? Double.parseDouble(m.group(1)) : 25;
        return p > 0 && p < 100 ? p : 25;
    }
}
