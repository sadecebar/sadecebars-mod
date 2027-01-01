package dev.sadecebar.drills.nucleus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the loot block of a Crystal Nucleus run or of a Frozen Corpse line by line. Only text in, only answers out, no game classes.
 * <pre>
 * line of ▬ / title / REWARDS / items, each with spaces in front / line of ▬
 * </pre>
 * Other mods may put a counter like "(2)" or "[x2]" behind a line or on a line of its own, and lines of other people can come in between.
 */
public final class LootReader {
    public record Item(String name, int count, String raw) {}
    /** hold = this message belongs to the block. giveBack = what was held so far turned out to be something else. done = the block is complete. */
    public record Answer(boolean hold, boolean giveBack, List<Item> done) {
        static final Answer PASS = new Answer(false, false, null), HOLD = new Answer(true, false, null);
    }

    private enum State { NOTHING, FRAME, TITLE, ITEMS }

    static final long FRAME_WAIT = 500, BLOCK_WAIT = 2500; // milliseconds
    private static final String REWARDS = "REWARDS";
    private static final Pattern NUCLEUS = Pattern.compile("CRYSTAL NUCLEUS LOOT BUNDLE"), CORPSE = Pattern.compile("(LAPIS|TUNGSTEN|UMBER|VANGUARD) CORPSE LOOT!"), BONUS = Pattern.compile("^ +\\+\\d+ bonus drop");
    private static final Pattern FRAME = Pattern.compile("\u25ac{30,}"), AGAIN = Pattern.compile("(?:\\s*[(\\[]\\s*[x\u00d7]?\\d+[x\u00d7]?\\s*[)\\]])+$"), COUNT = Pattern.compile("^(.+?) x([\\d,]{1,9})$");

    private final Pattern title;
    private final boolean corpse;
    private String kind = "";
    private final List<String> strange = new ArrayList<>();
    public LootReader() { this(false); }
    /** corpse = the loot of a Frozen Corpse in a mineshaft, else a run of the Crystal Nucleus. */
    public LootReader(boolean corpse) { this.corpse = corpse; title = corpse ? CORPSE : NUCLEUS; }
    /** Of a corpse: LAPIS, TUNGSTEN, UMBER or VANGUARD. */
    public String kind() { return kind; }
    /** Lines in the middle of the last block that are neither an item nor anything else known. */
    public List<String> strange() { return strange; }

    private State state = State.NOTHING;
    private long last;
    private final Map<String, Item> items = new LinkedHashMap<>();

    /** In the middle of a loot block. */
    boolean items() { return state == State.TITLE || state == State.ITEMS; }
    public boolean busy() { return state != State.NOTHING; }

    /** One chat message of the server, as it came in. */
    public Answer line(String message, long now) {
        Answer late = tick(now);
        String text = message.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", "");
        boolean hold = false, giveBack = late.giveBack();
        List<Item> done = late.done();
        for (String part : text.split("\n", -1)) {
            String s = part.trim(), plain = AGAIN.matcher(s).replaceFirst("").trim();
            boolean frame = FRAME.matcher(plain).matches(), filler = plain.isEmpty();
            switch (state) {
                case NOTHING -> {
                    if (frame) { state = State.FRAME; hold = true; }
                    else if (title(plain)) hold = true;
                }
                case FRAME -> {
                    if (title(plain)) hold = true;
                    else if (frame) { giveBack = true; hold = true; }
                    else if (hold || filler && !s.isEmpty()) hold = true; // rest of the same message, or the "(2)" of a chat mod
                    else { state = State.NOTHING; giveBack = true; }
                }
                case TITLE -> {
                    if (plain.equals(REWARDS)) { state = State.ITEMS; hold = true; }
                    else if (frame) { state = State.NOTHING; giveBack = true; hold = false; }
                    else if (filler) hold = true;
                    else if (corpse && item(part)) { state = State.ITEMS; hold = true; add(plain, part); }
                    else if (corpse) hold = other(part);
                }
                case ITEMS -> {
                    if (frame) { state = State.NOTHING; hold = true; if (!items.isEmpty()) done = List.copyOf(items.values()); else giveBack = true; }
                    else if (filler) hold = true;
                    else if (item(part)) { hold = true; add(plain, part); }
                    else if (corpse) hold = other(part);
                }
            }
        }
        if (hold) last = now;
        return hold || giveBack || done != null ? new Answer(hold, giveBack, done) : Answer.PASS;
    }

    private boolean title(String plain) {
        Matcher m = title.matcher(plain);
        if (!m.matches()) return false;
        kind = corpse ? m.group(1) : "";
        state = State.TITLE;
        items.clear(); strange.clear();
        return true;
    }
    /** "  +1 bonus drop!" or a line that nobody knows yet: with spaces in front it belongs to the corpse. */
    private boolean other(String part) {
        if (!BONUS.matcher(part).find() && strange.size() < 20) strange.add(part);
        return part.startsWith("  ");
    }
    /** The things of a corpse have exactly four spaces in front. Other lines of the game that are set in the middle have more. */
    private boolean item(String part) { return corpse ? part.startsWith("    ") && part.length() > 4 && part.charAt(4) != ' ' : part.startsWith("  "); }

    /** Also without a new line: a block that never ends must not keep the chat. */
    public Answer tick(long now) {
        if (state == State.NOTHING || now - last <= (state == State.FRAME ? FRAME_WAIT : BLOCK_WAIT)) return Answer.PASS;
        boolean some = state == State.ITEMS && !items.isEmpty();
        state = State.NOTHING;
        return some ? new Answer(false, false, List.copyOf(items.values())) : new Answer(false, true, null);
    }

    public void reset() { state = State.NOTHING; items.clear(); }

    private void add(String s, String raw) {
        s = clean(s);
        if (s.startsWith("+") || !corpse && s.contains("Powder")) return; // experience is not an item, and in the Hollows powder is not either
        int n = 1;
        Matcher m = COUNT.matcher(s);
        if (m.matches()) { s = m.group(1); n = Integer.parseInt(m.group(2).replace(",", "")); }
        String name = name(s);
        if (name.isEmpty()) return;
        Item old = items.get(name);
        items.put(name, new Item(name, n + (old == null ? 0 : old.count()), old == null ? raw : old.raw()));
    }

    /** Without the little gemstone pictures of the resource pack font. */
    static String clean(String s) { return s.replaceAll("[\\p{Co}\\p{Cn}]", "").replaceAll("\\s+", " ").trim(); }

    /** The name of an item and nothing else, also without the counter of a chat mod: "Enchanted Book (Lapidary I) (2)" is "Enchanted Book (Lapidary I)". */
    static String name(String s) { return AGAIN.matcher(clean(s)).replaceFirst("").replaceFirst("^[^\\p{L}\\p{N}]+(?=\\p{L})", "").trim(); } // older chat has a sign like \u2602 in front of a gem

    // ---- "ALLOY! [MVP+] Name just found a Divan's Alloy!", "WOW! [MVP+] Name found Jade Dye!", "RARE DROP! Quick Claw (+100 Magic Find)"

    private static final Pattern FOUND = Pattern.compile("^[A-Z][A-Z ]{1,20}! (?:\\[[^\\]]{1,12}] )?(\\w{1,16}) (?:just )?(?:found|lootshared|dropped|got|obtained|received) (?:an? |the )?(.+?)(?: #[\\d,]+)?!.*$"),
        DROP = Pattern.compile("^(?:[A-Z]{2,12} ){0,4}DROP! \\(?(.+?)\\)?(?: x\\d+)?(?: \\(.*\\))?!?$");

    /** The item, only when the line is about this player. Lines that other people repeat have a name in front and never match. */
    public static String foundBy(String message, String me) {
        if (me == null || me.isEmpty()) return null;
        for (String l : message.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", "").split("\n")) {
            Matcher m = FOUND.matcher(l.trim());
            if (m.matches() && (m.group(1).equals(me) || m.group(1).equalsIgnoreCase("you"))) return name(m.group(2));
            m = DROP.matcher(l.trim());
            if (m.matches()) return name(m.group(1));
        }
        return null;
    }

    static List<String> names(List<Item> l) { List<String> r = new ArrayList<>(); for (Item i : l) r.add(i.name() + " x" + i.count()); return r; }
}
