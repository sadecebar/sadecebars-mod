package dev.sadecebar.drills.nucleus;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Knows the line of a Scatha pet:
 * <pre>
 * RARE DROP! Scatha Pet (+108 Magic Find)       since the 0.28 update, seen by the player on 2026-12-18
 * PET DROP! Scatha (+168 Magic Find)            before it
 * PET DROP! LEGENDARY Scatha (+168.5)           with a word for the rarity, as some mods and older lines have it
 * </pre>
 * Only a line that begins like this counts. What somebody else writes or drops always has a name in front.
 */
final class ScathaReader {
    private ScathaReader() {}
    /** rank: 0 common .. 4 legendary, -1 = the line does not say it. magic = "108" or null */
    record Found(int rank, String magic) {}

    static final List<String> RANKS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY");
    private static final String END = "(?: \\(\\+?([\\d,.]*\\d)%?[^()]*\\))?(?: \\(\\d+\\))?", WORD = "(?:(COMMON|UNCOMMON|RARE|EPIC|LEGENDARY) )?(?:\\[Lvl 1] )?";
    private static final Pattern OLD = Pattern.compile("^PET DROP! " + WORD + "Scatha(?: Pet)?" + END + "$"), NEW = Pattern.compile("^(?:VERY |CRAZY |INSANE )?(?:RARE )?DROP! " + WORD + "\\(?Scatha Pet\\)?" + END + "$");
    private static final Pattern STREAK = Pattern.compile("Scatha pet dropped after an? ([\\d,]{1,9}) ");
    private static final int[] COLORS = {0xFFFFFF, 0x55FF55, 0x5555FF, 0xAA00AA, 0xFFAA00};

    static String plain(String s) { return s.replaceAll("(?i)\u00a7[0-9A-FK-ORX]", "").strip(); }

    /** null = this is not a Scatha pet of the player */
    static Found pet(Component message) {
        String t = plain(message.getString());
        if (!t.contains("Scatha")) return null;
        Matcher m = OLD.matcher(t);
        if (!m.matches() && !(m = NEW.matcher(t)).matches()) return null;
        return new Found(m.group(1) != null ? RANKS.indexOf(m.group(1)) : color(message), m.group(2));
    }
    /** A line about a pet drop, but of a kind this class does not know. */
    static boolean strange(String plain) { return !plain.contains(":") && (plain.startsWith("PET DROP!") || plain.contains("DROP!") && plain.contains("Scatha")) && !plain.contains("Shard"); }

    /** How many Scathas it took, out of the line of Scatha-Pro: "Scatha pet dropped after a 32 Scatha kills dry streak" means the 33rd. 0 = not such a line */
    static int kills(String plain) { Matcher m = STREAK.matcher(plain); return m.find() ? Integer.parseInt(m.group(1).replace(",", "")) + 1 : 0; }

    /** The rarity by the color of the word Scatha, whether it is written as a color code or as a style. */
    private static int color(Component message) {
        StringBuilder text = new StringBuilder();
        List<Integer> colors = new java.util.ArrayList<>();
        message.visit((style, part) -> {
            int own = style.getColor() == null ? -1 : style.getColor().getValue(), now = own;
            for (int i = 0; i < part.length(); i++) {
                char c = part.charAt(i);
                if (c == '\u00a7' && i + 1 < part.length()) {
                    var f = net.minecraft.ChatFormatting.getByCode(Character.toLowerCase(part.charAt(++i)));
                    var k = f == null ? null : net.minecraft.network.chat.TextColor.fromLegacyFormat(f);
                    if (k != null) now = k.getValue(); else if (f == net.minecraft.ChatFormatting.RESET) now = own;
                    continue;
                }
                text.append(c); colors.add(now);
            }
            return Optional.empty();
        }, Style.EMPTY);
        int at = text.indexOf("Scatha");
        if (at >= 0) for (int i = 0; i < COLORS.length; i++) if (colors.get(at) == COLORS[i]) return i;
        return -1;
    }
}
