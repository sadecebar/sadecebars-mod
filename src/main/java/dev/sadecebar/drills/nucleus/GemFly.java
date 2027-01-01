package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.popup.InSkyblock;
import dev.sadecebar.drills.popup.PopupConfig;
import dev.sadecebar.drills.track.TrackFeature;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every time Pristine gives gemstones, one of them flies out of the block with its amount, and is gone a moment later.
 * Reads the line of the server and draws, nothing else: the line itself stays in the chat as it is.
 * All sizes are pixels of the screen, u = one pixel on a 1080p screen.
 */
public final class GemFly {
    private GemFly() {}
    private static final int MOST = 6, GOLD = 0xFFAA00;
    /** "PRISTINE! You found (sign) Flawed Jade Gemstone x15!" The sign is a picture letter of the server's resource pack. */
    private static final Pattern LINE = Pattern.compile("PRISTINE! You found (?:\\S+ )?(Rough|Flawed|Fine|Flawless|Perfect) ([A-Z][a-z]+) Gemstone x([\\d,]{1,11})!");
    private static final double[] WAY = {-1, 1, -0.45, 0.6, -0.8, 0.25}; // where the next one goes, left and right in turn, so they do not cover each other

    private static final class Gem {
        final String id, amount; final int color; final boolean big; final double way, born, life;
        LootModel model; boolean asked;
        Gem(String id, String amount, int color, boolean big, double way, double born) { this.id = id; this.amount = amount; this.color = color; this.big = big; this.way = way; this.born = born; life = seconds() * (big ? 1.3 : 1); } // a lot at once stays a little longer
    }
    private static final Deque<Gem> FLYING = new ArrayDeque<>();
    private static final Deque<Integer> USUAL = new ArrayDeque<>(); // the last amounts
    private static final List<Object[]> SOON = new ArrayList<>();   // an example from the menu: line, second
    private static int next, problems;
    /** Only for tests: gives the time instead of the real clock. */
    public static DoubleSupplier testClock;
    /** Only for tests: what the last picture had, one word for every gem. */
    public static String seen = "";

    static void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register(Identifier.fromNamespaceAndPath("sadecebar_drills", "read_first"), (message, overlay) -> { // before other mods change the text
            if (!overlay && PopupConfig.I.pristine && !NucleusChat.byMod(message)) try { line(message.getString()); } catch (Throwable t) { NucleusChat.problem("reading a pristine line", t); }
            return true; // never stops a message
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("sadecebar_drills", "pristine"), (g, delta) -> {
            if (FLYING.isEmpty()) return;
            try { draw(g, time()); } catch (Throwable t) { fail(t); }
        });
    }

    // the settings, never out of their range when somebody changed the file
    private static double in(double v, double least, double most, double usual) { return v >= least && v <= most ? v : Double.isNaN(v) ? usual : Math.max(least, Math.min(most, v)); }
    static double seconds() { return in(PopupConfig.I.pristineSeconds, 0.5, 3, 1.2); }
    static double size() { return in(PopupConfig.I.pristineSize, 0.5, 2, 1); }
    static double far() { return in(PopupConfig.I.pristineFar, 0.5, 2, 1); }
    static double gold() { return in(PopupConfig.I.pristineGold, 1.5, 4, 1.5); }

    static double time() { return testClock != null ? testClock.getAsDouble() : System.nanoTime() / 1e9; }
    static boolean busy() { return !FLYING.isEmpty(); }
    static void fail(Throwable t) { problems++; NucleusChat.problem("drawing a gemstone", t); stop(); }
    private static void stop() { FLYING.clear(); SOON.clear(); seen = ""; }

    private static void line(String text) {
        if (text.indexOf("PRISTINE!") < 0 || !InSkyblock.now()) return;
        start(ForgeData.strip(text).trim(), true);
    }
    /** real = counts for what is usual */
    private static void start(String text, boolean real) {
        Matcher m = LINE.matcher(text);
        if (problems >= 3 || !m.matches()) return; // the whole line has to fit, so nobody can write it in the chat
        String gem = m.group(2).toUpperCase(Locale.ROOT), digits = m.group(3).replace(",", "");
        if (digits.isEmpty()) return;
        int n = (int) Math.min(Integer.MAX_VALUE, Long.parseLong(digits));
        boolean big = big(n, USUAL);
        if (real) { USUAL.addLast(n); if (USUAL.size() > 30) USUAL.removeFirst(); }
        if (PopupConfig.I.pristineOnlyGold && !big) return;
        if (FLYING.size() >= MOST) FLYING.removeFirst();
        FLYING.addLast(new Gem(m.group(1).toUpperCase(Locale.ROOT) + "_" + gem + "_GEM", "+" + String.format(Locale.ROOT, "%,d", n), big ? GOLD : color(gem), big, WAY[next++ % WAY.length], time()));
    }

    /** Clearly more than the player usually gets, for example from two or three blocks at once. Everybody has another usual amount. */
    static boolean big(int n, Iterable<Integer> before) { return n >= from(before); }
    /** The smallest amount that is gold. */
    private static int from(Iterable<Integer> before) { return (int) Math.ceil(gold() * usual(before) - 1e-6); }
    public static int goldFrom() { return from(USUAL); }
    private static int usual(Iterable<Integer> before) {
        List<Integer> l = new ArrayList<>();
        before.forEach(l::add);
        while (l.size() < 3) l.add(15); // nothing is known yet
        l.sort(null);
        return Math.max(1, l.get(l.size() / 2));
    }

    /** The color the server writes this gemstone in, dark ones a little lighter. */
    private static int color(String gem) {
        return switch (gem) {
            case "RUBY" -> 0xFF5555; case "AMBER" -> 0xFFB52E; case "TOPAZ" -> 0xFFFF55; case "JADE" -> 0x55FF55; case "SAPPHIRE" -> 0x55FFFF; case "AMETHYST" -> 0xD07BFF;
            case "JASPER" -> 0xFF7BFF; case "ONYX" -> 0xA8A8B4; case "AQUAMARINE" -> 0x6FA8FF; case "CITRINE" -> 0xE8954A; case "PERIDOT" -> 0x7FD45A; default -> 0xFFFFFF;
        };
    }

    /** For the button in the menu: some of them after each other, with the amounts this player gets. Returns how many seconds that takes. */
    public static double example() {
        SOON.clear();
        int n = usual(USUAL), many = Math.max(from(USUAL), n * 3);
        boolean gold = PopupConfig.I.pristineOnlyGold;
        String[] all = {"Ruby", "Jade", "Sapphire", "Topaz", "Amethyst"};
        double t = time() + 0.15, end = 0;
        for (int i = 0; i < all.length; i++) {
            if (gold && i % 2 == 0) continue; // two golden ones are enough
            boolean big = gold || i == 3;
            SOON.add(new Object[]{"PRISTINE! You found Flawed " + all[i] + " Gemstone x" + (big ? many : n) + "!", t});
            end = Math.max(end, t + seconds() * (big ? 1.3 : 1));
            t += 0.55;
        }
        return end - time();
    }

    /** Also when nothing is drawn (hidden HUD). */
    static void tick(Minecraft mc) {
        if (mc.level == null) { stop(); return; }
        double now = time();
        for (Iterator<Object[]> i = SOON.iterator(); i.hasNext(); ) { Object[] o = i.next(); if (now >= (double) o[1]) { i.remove(); start((String) o[0], false); } }
        FLYING.removeIf(g -> now - g.born > g.life);
        if (FLYING.isEmpty()) seen = "";
    }

    // ---------------------------------------------------------------- drawing

    private static double cut(double x) { return Math.max(0, Math.min(1, x)); }
    private static double soft(double x) { x = cut(x); return x * x * (3 - 2 * x); }
    private static double out(double x) { x = 1 - cut(x); return 1 - x * x * x; }
    /** goes a little too far and comes back */
    private static double pop(double x) { x = cut(x) - 1; return x * x * (2.9 * x + 1.9) + 1; }

    private static void draw(GuiGraphicsExtractor g, double now) {
        seen = "";
        if (NucleusShow.inScene() || LootShow.busy() || ScathaCard.busy()) return; // the big moments have the screen for themselves
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight(), gui = mc.getWindow().getGuiScale();
        if (w < 100 || h < 100) return;
        double u = Math.min(h / 1080.0, w / 1500.0), far = far(), big = size(), s = u * big; // s = the same for everything that gets bigger with the gem
        List<LootPicture.Thing> things = new ArrayList<>();
        List<double[]> at = new ArrayList<>();
        List<Gem> gems = new ArrayList<>();
        for (Gem e : FLYING) {
            double t = now - e.born, r = t / e.life;
            if (r < 0 || r >= 1) continue;
            double x = w / 2.0 + e.way * (63 + 198 * out(t / 0.7)) * far * u, y = h / 2.0 + (-27 - 153 * out(t / 0.45) + 117 * r * r) * far * u, leave = soft((r - 0.72) / 0.28);
            x = Math.min(x, w - 8 * u - left(e, s) - mc.font.width("\u00a7l" + e.amount) * dots(e, s)); // the number never leaves the screen
            double size = (e.big ? 88 : 66) * s * pop(t / 0.22) * (1 - leave);
            if (!e.asked) { e.asked = true; e.model = LootModel.of(TrackFeature.icon(e.id)); }
            if (e.model != null) things.add(new LootPicture.Thing(e.model, x, y, size, Math.toDegrees(4 * t + e.way), 14, 0));
            at.add(new double[]{x, y, t, 1 - leave}); gems.add(e);
        }
        if (gems.isEmpty()) return;

        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui); // from here on pixels of the screen
        try { for (int i = 0; i < gems.size(); i++) if (gems.get(i).big) sparks(g, at.get(i), s); } finally { g.pose().popMatrix(); }

        // always the same part of the screen (it only depends on the settings), so the picture behind it can be used again
        double wide = 261 * far * u + 69 * s, high = 180 * far * u + 80 * s;
        if (!things.isEmpty()) mc.gameRenderer.gameRenderState().guiRenderState.addPicturesInPictureState(new LootPicture.State((int) Math.floor((w / 2.0 - wide) / gui), (int) Math.floor((h / 2.0 - high) / gui),
                (int) Math.ceil((w / 2.0 + wide) / gui), (int) Math.ceil((h / 2.0 + 60 * s) / gui), things, u, 1, NucleusConfig.I.quality == 0 ? 1 : 2));

        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui);
        try {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < gems.size(); i++) {
                Gem e = gems.get(i);
                double[] p = at.get(i);
                int dots = dots(e, s);
                String n = "\u00a7l" + e.amount;
                LootShow.text(g, mc.font, n, p[0] + left(e, s) + mc.font.width(n) * dots / 2.0, p[1] - 4 * dots, dots, e.color, (float) (soft(p[2] / 0.10) * p[3]));
                b.append(b.isEmpty() ? "" : " ").append(e.id).append(e.amount).append(e.big ? "!" : "").append(e.model == null ? "?" : "");
            }
            seen = b.toString();
        } finally { g.pose().popMatrix(); }
    }

    private static int dots(Gem e, double s) { return Math.max(1, (int) Math.round((e.big ? 5.6 : 4.4) * s)); }
    /** from the middle of the gem to its number */
    private static double left(Gem e, double s) { return e.asked && e.model == null ? 0 : (e.big ? 62 : 48) * s; }

    /** A ring of small golden squares around a lot at once. */
    private static void sparks(GuiGraphicsExtractor g, double[] p, double u) {
        double t = p[2], far = (46 + 210 * out(t / 0.5) * 0.45) * u, half = Math.max(1, 4.5 * u);
        int a = (int) Math.round(255 * (1 - t / 0.5));
        if (a < 4) return;
        for (int i = 0; i < 9; i++) {
            double k = i * Math.PI * 2 / 9, x = p[0] + Math.cos(k) * far, y = p[1] + Math.sin(k) * far;
            g.fill((int) Math.round(x - half), (int) Math.round(y - half), (int) Math.round(x + half), (int) Math.round(y + half), a << 24 | GOLD);
        }
    }
}
