package dev.sadecebar.drills.track;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.sadecebar.drills.forge.ForgeState;
import dev.sadecebar.drills.forge.RepoImport;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

/** The prices of the bazaar, from Hypixel's public page: no key, and nothing about the player is sent. Only asked in the Glacite Tunnels, in a mineshaft and in the Crystal Hollows, every ten minutes. */
final class TrackPrices {
    private static final String URL = "https://api.hypixel.net/v2/skyblock/bazaar";
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sadecebar-tracker-prices.json");
    private static final long EVERY = 10 * 60_000L, AGAIN = 2 * 60_000L;

    /** now = what selling at once gives. offer = what a sell offer gives, and what buying at once costs. */
    record Price(double now, double offer) {}

    private static volatile Map<String, Price> prices = Map.of();
    private static volatile boolean asking;
    private static volatile long next;
    /** Changes with every new list. */
    static volatile int version;
    /** Only for tests: read from here, never from the internet. */
    static volatile Path testFile;

    private TrackPrices() {}

    static void load(Executor worker) {
        worker.execute(() -> {
            try {
                if (!Files.exists(FILE)) return;
                Map<String, Price> m = new Gson().fromJson(Files.readString(FILE, StandardCharsets.UTF_8), new TypeToken<Map<String, Price>>() {}.getType());
                if (m != null && prices.isEmpty()) { m.values().removeIf(p -> p == null); prices = Map.copyOf(m); version++; }
            } catch (Throwable t) { System.err.println("[sadecebar_drills] old bazaar prices could not be read: " + t); }
        });
    }

    static void check(Executor worker) {
        if (asking || System.currentTimeMillis() < next) return;
        asking = true;
        worker.execute(() -> {
            try {
                Set<String> wanted = new HashSet<>();
                for (String id : TrackItems.priced()) wanted.add(TrackItems.bazaar(id));
                Map<String, Price> m = read(new StringReader(testFile != null ? Files.readString(testFile, StandardCharsets.UTF_8) : RepoImport.text(URL)), wanted);
                if (m.isEmpty()) throw new IllegalStateException("no prices in the answer");
                prices = Map.copyOf(m);
                version++;
                next = System.currentTimeMillis() + EVERY;
                ForgeState.write(FILE, new Gson().toJson(m));
            } catch (Throwable t) {
                next = System.currentTimeMillis() + AGAIN;
                System.err.println("[sadecebar_drills] bazaar prices could not be read: " + t);
            }
            asking = false;
        });
    }

    /** The answer has all orders of over two thousand items, so it is read piece by piece. */
    static Map<String, Price> read(Reader text, Set<String> wanted) throws java.io.IOException {
        Map<String, Price> m = new HashMap<>();
        try (JsonReader r = new JsonReader(text)) {
            r.beginObject();
            while (r.hasNext()) {
                if (!r.nextName().equals("products")) { r.skipValue(); continue; }
                r.beginObject();
                while (r.hasNext()) {
                    String id = r.nextName();
                    if (!wanted.contains(id)) { r.skipValue(); continue; }
                    double now = 0, offer = 0;
                    r.beginObject();
                    while (r.hasNext()) {
                        if (!r.nextName().equals("quick_status")) { r.skipValue(); continue; }
                        r.beginObject();
                        while (r.hasNext()) {
                            String k = r.nextName();
                            if (r.peek() != JsonToken.NUMBER) r.skipValue();
                            else if (k.equals("sellPrice")) now = r.nextDouble();
                            else if (k.equals("buyPrice")) offer = r.nextDouble();
                            else r.skipValue();
                        }
                        r.endObject();
                    }
                    r.endObject();
                    m.put(id, new Price(now, offer));
                }
                r.endObject();
            }
            r.endObject();
        }
        return m;
    }

    /** What one of it is worth, the way the player chose it. 0 = nobody buys it there. */
    static double worth(String id) { return TrackData.I.prices == 2 ? TrackItems.npc(id) : of(id, TrackData.I.prices == 1); }
    static boolean any() { return !prices.isEmpty(); }
    /** 0 = not at the bazaar */
    static double of(String id, boolean offer) {
        Price p = prices.get(TrackItems.bazaar(id));
        if (p == null) return 0;
        return offer ? p.offer() > 0 ? p.offer() : p.now() : p.now() > 0 ? p.now() : p.offer();
    }
}
