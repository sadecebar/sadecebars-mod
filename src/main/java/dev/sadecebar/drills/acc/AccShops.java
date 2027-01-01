package dev.sadecebar.drills.acc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Accessories that an NPC sells: what they cost, when the NPC is there, and how much of a currency the player has.
 * The prices come from the NotEnoughUpdates-REPO, see {@link AccImport}; times and requirements are in acc_shops.json, checked against the wiki.
 * Times are only used when the game's own date agrees with them. What nobody can know (Zodd, the Carnival) stays unknown.
 */
public final class AccShops {
    /** What one costs, by item id. need: what the shop requires, or empty. */
    public record Offer(String npc, Map<String, Long> in, String need) {}

    public enum State { ALWAYS, HERE, AWAY, UNKNOWN }
    /** HERE: since from, until to. AWAY: comes at from. id is another one for every visit. text: when it is there, for one without known times. */
    public record Visit(State state, long from, long to, String text) {
        public String id() { return state == State.ALWAYS ? "0" : state == State.HERE ? Long.toString(from / 60_000) : ""; }
        public boolean open() { return state == State.ALWAYS || state == State.HERE; }
    }
    static final Visit ALWAYS = new Visit(State.ALWAYS, 0, Long.MAX_VALUE, "");

    /** A currency that is no item. */
    record Money(String name, Pattern line, Pattern menu, String hint) {}
    private record Npc(String when, int month, int day, int days, int year, String text) {}

    private static final Map<String, Money> MONEY = new LinkedHashMap<>();
    private static final Map<String, Npc> NPCS = new LinkedHashMap<>();
    static final Map<String, String> NEEDS = new LinkedHashMap<>();
    /** Offers the repo does not have. */
    static JsonObject extra = new JsonObject(), extraItems = new JsonObject();

    static final String COINS = "SKYBLOCK_COIN", BANK = "BANK", PESTS = "SKYBLOCK_PEST";
    private static final String NUMBER = "([\\d,]+(?:\\.\\d+)?[kKmMbB]?)";

    static {
        try (Reader r = AccData.open("acc_shops.json")) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("money").entrySet()) {
                JsonObject m = e.getValue().getAsJsonObject();
                String read = str(m, "read");
                MONEY.put(e.getKey(), new Money(str(m, "name"), read.isEmpty() ? null : Pattern.compile("^\\W*(?:" + read + "): " + NUMBER), m.has("menu") ? Pattern.compile(str(m, "menu")) : Pattern.compile("^Your (?:" + str(m, "name") + "): " + NUMBER), str(m, "hint")));
            }
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("npcs").entrySet()) {
                JsonObject n = e.getValue().getAsJsonObject();
                NPCS.put(e.getKey(), new Npc(str(n, "when"), num(n, "month"), num(n, "day"), num(n, "days"), num(n, "year"), str(n, "text")));
            }
            o.getAsJsonObject("needs").entrySet().forEach(e -> NEEDS.put(e.getKey(), e.getValue().getAsString()));
            extra = o.getAsJsonObject("shops");
            extraItems = o.getAsJsonObject("items");
        } catch (Throwable t) { System.err.println("[sadecebar_drills] shop times not used: " + t); }
    }
    private static String str(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsString() : ""; }
    private static int num(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsInt() : 0; }

    private AccShops() {}

    // ---------------------------------------------------------------- the calendar of SkyBlock

    private static final long START = 1_560_275_700_000L, DAY = 1_200_000L, MONTH = 31 * DAY, YEAR = 12 * MONTH;
    /** Hypixel's own time, for what goes by the months of the real world. */
    private static final ZoneId ZONE = ZoneId.of("America/New_York");
    private static final List<String> SEASONS = List.of("Early Spring", "Spring", "Late Spring", "Early Summer", "Summer", "Late Summer", "Early Autumn", "Autumn", "Late Autumn", "Early Winter", "Winter", "Late Winter");
    private static final Pattern DATE = Pattern.compile("^\\W*((?:Early |Late )?(?:Spring|Summer|Autumn|Winter)) (\\d{1,2})(?:st|nd|rd|th)\\b");

    static LongSupplier clock = System::currentTimeMillis;
    /** False when the date beside the screen is another one than the calculated one (wrong clock of the PC, or Hypixel changed it). */
    private static boolean right = true;

    static long now() { return clock.getAsLong(); }

    /** @return true when this line is the date of the game; then it is known whether the calculated one is right */
    static boolean date(String line, long now) {
        Matcher m = DATE.matcher(line);
        if (!m.find()) return false;
        long game = SEASONS.indexOf(m.group(1)) * 31L + Integer.parseInt(m.group(2)) - 1, mine = Math.floorMod(now - START, YEAR) / DAY;
        long off = Math.floorMod(game - mine, 372L);
        right = off <= 1 || off == 371;
        return true;
    }

    /** The next time a day of the calendar begins, or the last one when it is less than length ago. */
    private static long day(int month, int day, long length, long now) {
        long from = START + Math.floorDiv(now - START, YEAR) * YEAR + (month - 1) * MONTH + (day - 1) * DAY;
        while (from + length <= now) from += YEAR;
        while (from - YEAR + length > now) from -= YEAR;
        return from;
    }

    /** The Grand Feast goes on until the next election of a mayor is over. */
    static long feastEnd(long now) { return day(3, 27, 0, now + 1); }

    /** feast: until when the Grand Feast is on, as far as the chat said it, or 0. */
    static Visit visit(String npc, long now, long feast) {
        Npc n = NPCS.get(npc);
        if (n == null) return ALWAYS;
        ZonedDateTime real = Instant.ofEpochMilli(now).atZone(ZONE);
        switch (n.when) {
            case "season" -> { return right ? visit(day(n.month, n.day, n.days * DAY, now), n.days * DAY, now, n.text) : unknown(n); }
            case "year" -> {
                if (!right) return unknown(n);
                long y = Math.floorDiv(now - START, YEAR) + 1;
                while (Math.floorMod(y - n.year, 12) != 0) y++;
                return visit(START + (y - 1) * YEAR, YEAR, now, n.text);
            }
            case "bingo" -> { // the first days of every real month
                ZonedDateTime from = real.toLocalDate().withDayOfMonth(1).atStartOfDay(ZONE);
                if (real.getDayOfMonth() > n.days) from = from.plusMonths(1);
                return visit(from.toInstant().toEpochMilli(), from.plusDays(n.days).toInstant().toEpochMilli() - from.toInstant().toEpochMilli(), now, n.text);
            }
            case "december" -> {
                ZonedDateTime from = real.toLocalDate().withDayOfMonth(1).withMonth(12).atStartOfDay(ZONE);
                return visit(from.toInstant().toEpochMilli(), from.plusMonths(1).toInstant().toEpochMilli() - from.toInstant().toEpochMilli(), now, n.text);
            }
            case "feast" -> { return feast > now && feast - now <= YEAR ? new Visit(State.HERE, feast - YEAR, feast, n.text) : unknown(n); }
            default -> { return unknown(n); }
        }
    }
    static Map<String, Visit> visits(long now, long feast) {
        Map<String, Visit> l = new LinkedHashMap<>();
        for (String npc : NPCS.keySet()) l.put(npc, visit(npc, now, feast));
        return l;
    }
    /** Another one as soon as somebody comes or goes. */
    static String key(Map<String, Visit> visits) { StringBuilder b = new StringBuilder(); visits.values().forEach(v -> b.append(v.state.ordinal()).append(v.from / 60_000).append(',')); return b.toString(); }
    private static Visit visit(long from, long length, long now, String text) { return new Visit(now >= from ? State.HERE : State.AWAY, from, from + length, text); }
    private static Visit unknown(Npc n) { return new Visit(State.UNKNOWN, 0, 0, n.text); }

    /** Like "4d 3h", "2h 31m" or "5m". */
    static String span(long ms) {
        long m = Math.max(1, ms / 60_000), h = m / 60, d = h / 24;
        return d > 0 ? d + "d" + (h % 24 > 0 ? " " + h % 24 + "h" : "") : h > 0 ? h + "h" + (m % 60 > 0 ? " " + m % 60 + "m" : "") : m + "m";
    }

    // ---------------------------------------------------------------- what the player has

    static boolean money(String id) { return MONEY.containsKey(id); }
    static String name(String id) { return MONEY.get(id).name; }
    /** How the mod gets to know the amount. */
    static String hint(String id) { return MONEY.get(id).hint; }

    /** One line beside the screen or in the player list. @return the currency that changed, or null */
    static String line(Map<String, Long> has, String line) {
        if (line.indexOf(':') < 0) return null;
        for (Map.Entry<String, Money> e : MONEY.entrySet()) {
            Matcher m = e.getValue().line == null ? null : e.getValue().line.matcher(line);
            if (m != null && m.find()) return put(has, e.getKey(), m.group(1));
        }
        return null;
    }

    /** The name or a line of something in an open menu, like "Your Kernels: 8". */
    static String menu(Map<String, Long> has, String line) {
        if (!line.startsWith("Your ") && !line.startsWith("Vacuum Bag") && !line.endsWith(" Chocolate")) return null; // most lines have nothing to do with this
        for (Map.Entry<String, Money> e : MONEY.entrySet()) {
            Matcher m = e.getValue().menu.matcher(line);
            if (m.find()) return put(has, e.getKey(), m.group(1));
        }
        return null;
    }
    private static String put(Map<String, Long> has, String id, String number) { long n = amount(number); return Long.valueOf(n).equals(has.put(id, n)) ? null : id; }

    /** "6.4M" is somewhere around that, so it counts as the least it can be. */
    static long amount(String s) {
        String t = s.replace(",", "").toLowerCase(java.util.Locale.ROOT);
        double f = t.endsWith("k") ? 1e3 : t.endsWith("m") ? 1e6 : t.endsWith("b") ? 1e9 : 1;
        if (f == 1) return (long) Double.parseDouble(t);
        t = t.substring(0, t.length() - 1);
        int digits = t.indexOf('.') < 0 ? 0 : t.length() - t.indexOf('.') - 1;
        return Math.max(0, Math.round((Double.parseDouble(t) - 0.5 / Math.pow(10, digits)) * f));
    }

    /** What can be spent, for the plan. Coins in steps of a thousand, or it would be another plan every second. */
    static void add(Map<String, Long> have, Map<String, Long> money) {
        money.forEach((id, n) -> { if (!id.equals(BANK) && !id.equals(COINS)) have.put(id, n); });
        Long purse = money.get(COINS), bank = money.get(BANK);
        if (purse == null && bank == null) return;
        long all = (purse == null ? 0 : purse) + (bank == null ? 0 : bank);
        have.put(COINS, all < 10_000 ? all : all - all % 1000);
    }
}
