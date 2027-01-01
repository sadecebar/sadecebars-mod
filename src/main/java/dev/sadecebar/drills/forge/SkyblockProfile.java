package dev.sadecebar.drills.forge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Which SkyBlock profile is being played. Read from the tab list and from the game's own chat line. */
public final class SkyblockProfile {
    public static final String UNKNOWN = "unknown";
    private static final Pattern CHAT = Pattern.compile("^(?:You are playing on profile|Your profile was changed to): ([A-Za-z]+)");
    private static final Pattern TAB = Pattern.compile("^\\s*Profile: ([A-Za-z]+)");

    private static String name = "";
    private static long chatAt;

    private SkyblockProfile() {}

    public static String name() { return name.isEmpty() ? UNKNOWN : name; }
    public static String key(Minecraft mc) { return mc.getUser().getProfileId() + "/" + name(); }
    public static void reset() { name = ""; chatAt = 0; }

    public static void onChat(String plain) {
        Matcher m = CHAT.matcher(plain.trim());
        if (m.find()) { name = m.group(1); chatAt = System.currentTimeMillis(); }
    }

    public static void readTab(Minecraft mc) {
        // right after a switch the tab list can still show the old profile, the chat line is newer
        if (mc.getConnection() == null || System.currentTimeMillis() - chatAt < 10_000) return;
        for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) {
            Component c = i.getTabListDisplayName();
            if (c == null) continue;
            Matcher m = TAB.matcher(ForgeData.strip(c.getString()));
            if (m.find()) { name = m.group(1); return; }
        }
    }
}
