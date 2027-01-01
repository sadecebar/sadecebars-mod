package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.ForgeData;

import java.lang.reflect.Method;

/** Big titles of another mod about new loot wait until it is no surprise any more. Then they come and stay as long as always. Everything else that mod writes is left alone. */
public final class OtherTitles {
    private static final long LONGEST = 60_000;
    private static Method text, stop, start;
    private static boolean broken;
    private static Object held;
    private static long since;
    /** Only for tests. */
    public static int waited;

    private OtherTitles() {}

    /** Right before the title is drawn. true = not now. */
    public static boolean waits(Object title) {
        if (broken) return false;
        try {
            if (!NucleusConfig.I.surprise || !NucleusFeature.secret()) return false;
            if (text == null) { Class<?> c = title.getClass(); stop = c.getMethod("stop"); start = c.getMethod("start"); text = c.getMethod("getTitleText"); }
            if (!(text.invoke(title) instanceof String s) || !ForgeData.strip(s).trim().startsWith("+ ") && !(ScathaDrops.secret() && ScathaDrops.tells(ForgeData.strip(s)))) return false;
            long now = System.currentTimeMillis();
            if (held != title) { held = title; since = now; }
            if (now - since > LONGEST) return false;
            stop.invoke(title); start.invoke(title); // its time begins again
            waited++;
            return true;
        } catch (Throwable t) { broken = true; NucleusChat.problem("a title of another mod", t); return false; }
    }
}
