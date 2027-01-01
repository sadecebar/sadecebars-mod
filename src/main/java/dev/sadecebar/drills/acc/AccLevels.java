package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.acc.AccBag.Cell;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How far the player is with the collections, slayers, the Heart of the Mountain and the Bingo Rank.
 * Only what the game itself has shown counts: its menus when the player opens them, and its lines in the chat. Everything else stays unknown.
 */
public final class AccLevels {
    /** NONE: nothing is required. */
    public enum State { NONE, MET, NOT_MET, UNKNOWN }
    /** What a recipe requires, like "Clay Ball VII", and what the player has. has = -1 when that is not known. */
    public record Check(String text, State state, int has) {
        static final Check NONE = new Check("", State.NONE, -1);
        /** Like "you have V", for a requirement that is not met. */
        public String own() { return "you have " + (has <= 0 ? "none" : text.matches(".*\\d") ? "" + has : roman(has)); }
    }

    private static final String MOUNTAIN = "HotM", BINGO = "Bingo Rank";
    private static final Pattern NEED = Pattern.compile("^(.+) ([IVXL]+|\\d+)$");
    // the game's own sentences in the Accessory Bag
    private static final Pattern BY_COLLECTION = Pattern.compile("unlocked from (?:the )?(.+?)(?: Rift)? Collection ([IVXL]+)\\b"), BY_SLAYER = Pattern.compile("(?:from|reaching) (?:the )?(\\w+) Slayer (?:Level )?([IVXL]+|\\d+)\\b"), BY_MOUNTAIN = Pattern.compile("Heart of the Mountain Tier ([IVXL]+|\\d+)\\b"), BY_OTHER = Pattern.compile("(?:Recipe|Upgrade) unlocked (?:from |in |by |at |after |upon |with )?(?:the )?([^.]+)");
    // menus
    private static final Pattern MENU = Pattern.compile("(?:\\(\\d+/\\d+\\) )?\\w+ Collections|.+ Collection|Heart of the Mountain|Revenant Horror|Tarantula Broodfather|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend|Bingo.*");
    private static final Pattern PROGRESS = Pattern.compile("^Progress to (.+) ([IVXL]+):"), SLAYER = Pattern.compile("^(\\w+) Slayer LVL$"), SLAYER_NOW = Pattern.compile("^Current LVL: (\\d+)$"), TIER = Pattern.compile("^Tier (\\d+)$"), RANK = Pattern.compile("^Bingo Rank: .*?(None|[IVXL]+|\\d+)$");
    // chat; some mods put "(2)" behind a line that came twice
    private static final Pattern LEVEL_UP = Pattern.compile("^\\s*COLLECTION LEVEL UP (.+?) (?:[IVXL]+\u279c)?([IVXL]+)$"), UNLOCKED = Pattern.compile("^\\s*COLLECTION UNLOCKED!? (.+)$"),
            SLAYER_END = Pattern.compile("^\\s+(\\w+) Slayer LVL (\\d+) - (?:Next LVL in .+|LVL MAXED OUT!)$"), SLAYER_UP = Pattern.compile("^\\s+LVL UP! \u279c (\\w+) Slayer LVL (\\d+)!$"),
            MOUNTAIN_UP = Pattern.compile("^\\s*HEART OF THE MOUNTAIN TIER (\\d+)$"), RANK_UP = Pattern.compile("^You purchased .{0,3}Bingo Rank ([IVXL]+)!$");

    /** "Clay Ball" -> 6 */
    public Map<String, Integer> at = new LinkedHashMap<>();
    /** The menu of the mountain does not show all tiers at once, so it can be more than what stands in {@link #at}. */
    public TreeSet<String> atLeast = new TreeSet<>();

    void repair() {
        if (at == null) at = new LinkedHashMap<>();
        if (atLeast == null) atLeast = new TreeSet<>();
        at.values().removeIf(n -> n == null);
    }
    AccLevels copy() { AccLevels l = new AccLevels(); l.at.putAll(at); l.atLeast.addAll(atLeast); return l; }

    // ---------------------------------------------------------------- what is required

    /** The requirement in a sentence of the game, written like in the data ("Clay Ball VII", "Zombie Slayer 7", "HotM 8"). What stands there when it is something else, empty when it names nothing. */
    static String needed(String sentence) {
        Matcher m = BY_SLAYER.matcher(sentence);
        if (m.find()) return m.group(1) + " Slayer " + number(m.group(2));
        m = BY_MOUNTAIN.matcher(sentence);
        if (m.find()) return MOUNTAIN + " " + number(m.group(1));
        m = BY_COLLECTION.matcher(sentence);
        if (m.find()) return m.group(1) + " " + m.group(2);
        m = BY_OTHER.matcher(sentence);
        return m.find() ? m.group(1).trim() : "";
    }

    public Check check(String need) {
        if (need.isEmpty()) return Check.NONE;
        Matcher m = NEED.matcher(need);
        Integer has = m.matches() ? at.get(key(m.group(1))) : null;
        if (has == null) return new Check(need, State.UNKNOWN, -1);
        if (has >= number(m.group(2))) return new Check(need, State.MET, has);
        return new Check(need, atLeast.contains(key(m.group(1))) ? State.UNKNOWN : State.NOT_MET, has);
    }

    private static final String NEVER = "This mod cannot check that one";
    static boolean canCheck(String need, AccData.Rules rules) { return !hint(need, rules).equals(NEVER); }
    /** How the mod gets to know it, for a requirement that is not known yet. */
    static String hint(String need, AccData.Rules rules) {
        Matcher m = NEED.matcher(need);
        String what = m.matches() ? key(m.group(1)) : need;
        if (what.equals(MOUNTAIN)) return "Open your Heart of the Mountain and scroll to its top once";
        if (what.equals(BINGO)) return "Open the Bingo menu once";
        if (what.endsWith(" Slayer")) return "Open " + switch (what.replace(" Slayer", "")) { case "Zombie" -> "Revenant Horror"; case "Spider" -> "Tarantula Broodfather"; case "Wolf" -> "Sven Packmaster"; case "Enderman" -> "Voidgloom Seraph"; case "Blaze" -> "Inferno Demonlord"; case "Vampire" -> "Riftstalker Bloodfiend"; default -> "it"; } + " in the Slayer menu once";
        String c = rules.category(what);
        return c == null ? NEVER : "Open your " + c + " Collections once";
    }

    // ---------------------------------------------------------------- where it is known from

    static boolean isMenu(String title) { return MENU.matcher(title).matches(); }

    /** Reads one complete menu. @return true when something new is known */
    boolean look(String title, List<Cell> cells) {
        String before = "" + at + atLeast;
        if (title.equals("Heart of the Mountain")) mountain(cells);
        else if (title.endsWith(" Collection")) { // the page of one collection, it stands on top
            for (Cell c : cells) if (c.slot() == 4 && c.lore().stream().anyMatch(l -> l.startsWith("Total Collected:"))) named(c.name(), title.substring(0, title.length() - 11));
        } else for (Cell c : cells) {
            if (title.endsWith(" Collections")) collection(c);
            else if (title.startsWith("Bingo")) { for (String l : c.lore()) { Matcher m = RANK.matcher(l.trim()); if (m.find()) at.put(BINGO, m.group(1).equals("None") ? 0 : number(m.group(1))); } }
            else if (c.name().equals("Boss Leveling Rewards")) slayer(c);
        }
        return !before.equals("" + at + atLeast);
    }

    private void collection(Cell c) {
        for (String l : c.lore()) {
            Matcher m = PROGRESS.matcher(l);
            if (m.find()) { at.put(key(m.group(1)), number(m.group(2)) - 1); return; }
            if (l.contains("COLLECTION MAXED OUT")) { Matcher n = NEED.matcher(c.name()); if (n.matches()) at.put(key(n.group(1)), number(n.group(2))); return; }
            if (l.startsWith("You haven't found this item yet")) { at.put(key(c.name()), 0); return; }
        }
    }
    private void named(String name, String collection) {
        if (name.equals(collection)) { at.put(key(collection), 0); return; }
        Matcher m = NEED.matcher(name);
        if (m.matches() && m.group(1).equals(collection)) at.put(key(collection), number(m.group(2)));
    }
    private void slayer(Cell c) {
        String who = null;
        for (String l : c.lore()) {
            Matcher m = SLAYER.matcher(l.trim());
            if (m.find()) who = m.group(1);
            m = SLAYER_NOW.matcher(l.trim());
            if (m.find() && who != null) at.put(who + " Slayer", number(m.group(1)));
        }
    }
    private void mountain(List<Cell> cells) {
        int most = 0;
        TreeSet<Integer> closed = new TreeSet<>();
        for (Cell c : cells) {
            Matcher m = TIER.matcher(c.name());
            if (!m.matches()) continue;
            int t = number(m.group(1));
            if (c.lore().stream().anyMatch(l -> l.startsWith("You have unlocked this tier"))) most = Math.max(most, t); else closed.add(t);
        }
        if (closed.contains(most + 1)) { at.put(MOUNTAIN, most); atLeast.remove(MOUNTAIN); } // the next one is closed, so it is exactly this one
        else if (most > at.getOrDefault(MOUNTAIN, 0)) { at.put(MOUNTAIN, most); atLeast.add(MOUNTAIN); }
    }

    /** Cheap look at a chat line first, most of them have nothing to do with this. */
    static boolean maybe(String line) { return line.contains("COLLECTION ") || line.contains(" LVL ") || line.contains("HEART OF THE MOUNTAIN") || line.contains("Bingo Rank"); }

    /** One line of the chat, without colors. @return true when something new is known */
    boolean hear(String line) {
        String before = "" + at + atLeast, s = line.replaceFirst(" \\(\\d+\\)$", "").stripTrailing();
        Matcher m = LEVEL_UP.matcher(s);
        if (m.matches()) at.put(key(m.group(1)), number(m.group(2)));
        else if ((m = UNLOCKED.matcher(s)).matches()) at.putIfAbsent(key(m.group(1)), 0);
        else if ((m = SLAYER_END.matcher(s)).matches() || (m = SLAYER_UP.matcher(s)).matches()) at.put(m.group(1) + " Slayer", number(m.group(2)));
        else if ((m = MOUNTAIN_UP.matcher(s)).matches()) { at.put(MOUNTAIN, number(m.group(1))); atLeast.remove(MOUNTAIN); }
        else if ((m = RANK_UP.matcher(s)).matches()) at.put(BINGO, number(m.group(1)));
        return !before.equals("" + at + atLeast);
    }

    // ---------------------------------------------------------------- numbers

    /** The game writes both names for this one. */
    private static String key(String name) { return name.trim().equals("Redstone") ? "Redstone Dust" : name.trim(); }

    static int number(String s) {
        if (Character.isDigit(s.charAt(0))) return Integer.parseInt(s);
        int n = 0;
        for (int i = 0; i < s.length(); i++) { int v = value(s.charAt(i)); n += i + 1 < s.length() && value(s.charAt(i + 1)) > v ? -v : v; }
        return n;
    }
    private static int value(char c) { return switch (c) { case 'I' -> 1; case 'V' -> 5; case 'X' -> 10; default -> 50; }; }
    static String roman(int n) {
        StringBuilder b = new StringBuilder();
        int[] v = {50, 40, 10, 9, 5, 4, 1};
        String[] s = {"L", "XL", "X", "IX", "V", "IV", "I"};
        for (int i = 0; i < v.length; i++) for (; n >= v[i]; n -= v[i]) b.append(s[i]);
        return b.toString();
    }
}
