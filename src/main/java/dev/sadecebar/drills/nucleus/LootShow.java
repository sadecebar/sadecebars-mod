package dev.sadecebar.drills.nucleus;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sadecebar.drills.track.TrackFeature;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * All drops of one run at once on the screen: the real models, turning a little, each with its amount. A few seconds, then it is gone.
 * Only draws. Any error ends it at once, and then the loot lines come into the chat as always.
 */
public final class LootShow {
    private LootShow() {}

    /** seconds: all models grow at the same moment, all go at the same moment */
    static final double IN = 0.25, OUT = 0.40, TAKE_OVER = 1.0;
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath("sadecebar_drills", "loot_glow");

    private static LootModel secret; // the thing in the "???", asked for when it opens
    private static boolean hit;
    private static Loot loot, whole; // what is on the screen, and everything the run gave
    private static LootLayout layout;
    private static List<LootModel> models; // same order as layout.spots, null = only the name
    private static String madeFor;
    private static double seconds;
    private static long began;
    /** Only the loot of a corpse, and not in the list after a cutscene: it rolls first. */
    private static Reels reels;
    private static boolean rolls, shaking;
    /** seconds until the "???" begins to shake */
    private static double lead;
    private static double opens() { return lead + Mystery.OPEN; }
    private static boolean glowMade, handed, placing; // placing = the player is choosing the place, then it stays
    private static boolean leaving; // the cutscene has begun and still shows the drops for its start
    private static double leftAt;
    private static int problems, idle;
    /** Only for tests: gives the time of the picture instead of the real clock. */
    public static DoubleSupplier testClock;

    static void init() {
        PictureInPictureRendererRegistry.register(c -> new LootPicture());
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("sadecebar_drills", "nucleus_loot"), (g, delta) -> {
            if (loot == null) return;
            try { draw(g, time()); } catch (Throwable t) { fail("drawing the loot", t); }
        });
    }

    public static boolean busy() { return loot != null; }
    public static double time() { return testClock != null ? testClock.getAsDouble() : (System.nanoTime() - began) / 1e9; }

    /** A new run takes the place of the one before at once. again = the list after a cutscene, no other one follows. */
    static boolean start(Loot l, boolean again) {
        Loot now = again ? l : l.dragon ? l.veiled() : NucleusShow.before(l);
        if (now.entries.isEmpty() || problems >= 3) return false;
        loot = now; whole = l;
        layout = null; models = null; madeFor = null; placing = leaving = hit = false; handed = again;
        secret = null; reels = null; shaking = false;
        rolls = l.corpse != null && !again && NucleusConfig.I.corpseRoll;
        lead = rolls ? Reels.SHAKES : 0;
        seconds = length(now, again);
        began = System.nanoTime();
        shake(0);
        return true;
    }
    /** So long this loot stays on the screen when nothing takes its place. */
    static double length(Loot l, boolean again) {
        if (l.corpse == null) return Math.max(3, Math.min(6, NucleusConfig.I.seconds)) + (l.mystery() ? Mystery.OPEN - 0.8 : 0);
        double s = CorpseDrops.seconds();
        return again ? Math.max(4.5, s) : !NucleusConfig.I.corpseRoll ? s : l.mystery() ? Reels.SHAKES + Mystery.OPEN + Math.max(1.3, s - 1.2) : Math.max(s, Reels.LAST + 1.2);
    }
    static boolean rolls() { return rolls; }
    private static void shake(double t) { if (!shaking && loot.mystery() && t >= lead) { shaking = true; MysterySound.start(); } }
    static void stop() { worth = null; if (loot != null && loot.mystery()) MysterySound.stop(); hit = false; loot = whole = null; layout = null; models = null; placing = leaving = false; }
    /** One more thing was added to the loot of this run. When it gets a cutscene, nothing on the screen changes. */
    static void changed() {
        if (loot == null) return;
        handed = false; // the cutscene is asked again
        show(NucleusShow.before(whole));
    }
    /** Another amount or one more thing became known while it is on the screen. list = everything may be seen already. */
    static void refresh(boolean list) {
        if (loot == null) return;
        boolean had = loot.mystery();
        loot = (list || handed) && !(whole.corpse != null && closed()) ? whole : NucleusShow.before(whole);
        if (loot.mystery() && loot.secret == null) handed = false; // something with a cutscene is behind it now, so it is asked when the "???" opens
        if (!had && loot.mystery()) seconds = Math.max(seconds, length(loot, false)); // a "???" that came later gets the time to open
        layout = null; models = null; reels = null;
    }
    /** Something with a cutscene came while the loot rolls: it is behind the "???", and nothing else on the screen changes. With only plain things there was none, now it comes. */
    static void hide() {
        if (loot == null || !rolls) return;
        if (loot.mystery()) { if (closed()) { loot.secret = null; handed = false; } return; }
        refresh(false);
    }
    private static void show(Loot l) { if (l.entries.equals(loot.entries)) return; loot = l; layout = null; models = null; }
    /** So many seconds this loot stays on the screen, 0 = it is not there. */
    static double left(Loot l) { return l != null && whole == l ? Math.max(0, seconds - time()) : 0; }
    /** What is on the screen now. */
    public static Loot shown() { return loot; }

    /** For {@link LootPlace}: an example that stays until the place is chosen. Real drops go first. */
    static void place(boolean on) {
        if (!on) { if (placing) stop(); return; }
        if (loot != null && !placing) return;
        if (start(Loot.sample(), true)) placing = true;
    }

    static void fail(String where, Throwable t) {
        problems++;
        NucleusChat.problem(where, t);
        if (loot != null) { stop(); NucleusShow.dropsBroken(); }
    }

    /** Also when nothing is drawn (hidden HUD), so the chat never waits longer. */
    static void tick() {
        idle = loot == null ? idle + 1 : 0;
        if (ScathaCard.busy() || GemFly.busy()) idle = 0;
        if (idle == 40) LootPicture.release(); // two seconds later nothing uses the picture any more
        if (loot == null || placing) return;
        double t = time();
        if (leaving) { if (!NucleusShow.holding() || t - leftAt > 8) stop(); return; }
        boolean dark = loot.mystery();
        shake(t);
        if (dark && loot.secret != null) handed = true; // no cutscene for this one
        if (!handed && t >= (dark ? opens() : TAKE_OVER) && t < seconds - OUT - 0.5) switch (NucleusShow.turn(whole)) {
            case YES -> { handed = leaving = true; leftAt = t; return; }
            case NO -> { handed = true; if (dark) loot.secret = whole.best(); else show(whole); } // no cutscene comes, so everything can be seen
            case WAIT -> { } // a menu is open: ask again
        }
        if (t >= seconds) { stop(); NucleusShow.dropsOver(); }
    }

    // ---------------------------------------------------------------- drawing

    private static double cut(double x) { return Math.max(0, Math.min(1, x)); }
    private static double soft(double x) { x = cut(x); return x * x * (3 - 2 * x); }
    /** goes a little too far and comes back */
    private static double pop(double x) { x = cut(x) - 1; return x * x * (2.6 * x + 1.6) + 1; }

    private static void draw(GuiGraphicsExtractor g, double t) {
        worth = null;
        if (t >= seconds && !placing && !leaving) return;
        if (leaving && !NucleusShow.holding()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow().getWidth() < 100 || mc.getWindow().getHeight() < 100) return; // nothing to see
        prepare(mc);
        shake(t);
        int gui = mc.getWindow().getGuiScale();
        double in = pop(t / IN), out = placing || leaving ? 0 : soft((t - (seconds - OUT)) / OUT), big = in * (1 - 0.55 * out), u = layout.unit;
        float alpha = (float) (cut(t / (IN * 0.6)) * (1 - out));
        if (alpha <= 0.01) return;

        double[][] move = new double[layout.spots.size()][2];
        if (loot.mystery() && loot.secret != null && t > opens()) { // one hit: everything jumps a little
            double q = t - opens(), far = u * (5 + 5 * whole.effect(loot.secret)) * Math.exp(-q / 0.09) * NucleusConfig.I.shake / 10.0;
            for (double[] v : move) { v[0] = far * Math.sin(q * 71); v[1] = far * Math.cos(q * 83); }
        }
        if (leaving) for (int i = 0; i < move.length; i++) { NucleusShow.tremble(i, move[i]); for (int k = 0; k < 2; k++) move[i][k] = Math.max(-30 * u, Math.min(30 * u, move[i][k])); }

        List<LootPicture.Thing> things = new ArrayList<>();
        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui); // from here on pixels of the screen
        try {
        for (int i = 0; i < layout.spots.size(); i++) {
            LootLayout.Spot s = layout.spots.get(i);
            double phase = i * 0.9, x = s.x() + move[i][0], y = s.y() + 0.018 * s.size() * Math.sin(t * 2.1 + phase) + move[i][1];
            LootModel m = models.get(i);
            if (rolls && t < reels.stop(i)) { // still on its wheel
                double high = s.size(), my = s.y() + move[i][1], turn = -30 + 13 * Math.sin(t * 1.25 + phase), tilt = 15 + 3 * Math.sin(t * 0.9 + phase);
                glow(g, x, my, high * 0.86, high * 1.02, 0, alpha * 0.34); glow(g, x, my, high * 0.70, high * 0.80, 0xFFFFFF, alpha * 0.10);
                if (s.kind() == LootLayout.HIDDEN) { double full = (s.bottom() - s.top()) * 0.92; reels.draw(things, i, t, x, my, high * big, turn, tilt, (py, k, a) -> Mystery.roll(things, x, py, full, t - lead, k * big, a)); }
                else reels.draw(things, i, t, x, my, high * big, turn, tilt, (py, k, a) -> { if (m != null) things.add(new LootPicture.Thing(m, x, py, s.size() * k * big, turn, tilt + a, 0)); });
                continue;
            }
            double came = 0; // it has just stopped
            if (rolls) { y += reels.spring(i, t) * s.size(); came = reels.flash(i, t); }
            if (s.kind() == LootLayout.HIDDEN) { hidden(g, mc, s, x, s.y() + move[i][1] + (rolls ? reels.spring(i, t) * s.size() : 0), t, big, alpha, u, things); continue; }
            if (s.kind() == LootLayout.BEST) { glow(g, x, y, s.size() * 1.25 * big, mix(s.entry().color(), 0xFFFFFF, 0.08 + 0.35 * came), alpha * (0.62 + 0.38 * came)); }
            else if (s.kind() == LootLayout.OTHER) glow(g, x, y, s.size() * 1.05 * big, mix(s.entry().color(), 0xFFFFFF, 0.5), alpha * (0.36 + 0.40 * came));
            if (m != null) things.add(new LootPicture.Thing(m, x, y, s.size() * big * (1 + 0.10 * came), -30 + 13 * Math.sin(t * 1.25 + phase) - 95 * (1 - cut(in)), 15 + 3 * Math.sin(t * 0.9 + phase), 0));
        }
        } finally { g.pose().popMatrix(); }
        if (!things.isEmpty()) {
            double pad = (loot.mystery() ? 150 : 40) * u; // room for the pieces
            int x0 = (int) Math.floor((layout.x0 - pad) / gui), y0 = (int) Math.floor((layout.y0 - pad) / gui), x1 = (int) Math.ceil((layout.x1 + pad) / gui), y1 = (int) Math.ceil((layout.y1 + pad) / gui);
            mc.gameRenderer.gameRenderState().guiRenderState.addPicturesInPictureState(new LootPicture.State(x0, y0, x1, y1, things, u, alpha, NucleusConfig.I.quality == 0 ? 1 : 2));
        }
        if (loot.mystery() && loot.secret != null && t > opens()) for (LootLayout.Spot s : layout.spots) if (s.kind() == LootLayout.HIDDEN) opened(g, mc, s, t - opens(), alpha, gui);
        float all = (float) (soft((t - 0.06) / 0.19) * (1 - soft(out * 1.4)));
        if (all <= 0.02) return;
        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui);
        try {
        for (int i = 0; i < layout.spots.size(); i++) {
            LootLayout.Spot s = layout.spots.get(i);
            if (s.kind() == LootLayout.HIDDEN) continue;
            float words = rolls ? (float) (all * soft((t - reels.stop(i)) / 0.14)) : all;
            if (words <= 0.02) continue;
            double x = (s.left() + s.right()) / 2 + move[i][0], dy = move[i][1];
            int color = bright(s.entry().color()), number = s.kind() == LootLayout.FINE || s.kind() == LootLayout.FLAWED ? mix(color, 0xFFFFFF, 0.45) : 0xFFFFFF; // the color tells fine from flawed
            if (models.get(i) == null) { // no picture of it: its name stands there instead
                List<String> l = s.name().isEmpty() ? words(s.entry().name()) : s.name();
                double dots = s.nameDots(), y = s.y() + dy - l.size() * 4.5 * dots;
                for (String w : l) { double d = Math.min(dots, (s.right() - s.left()) / Math.max(1, mc.font.width(w))); text(g, mc.font, w, x, y, d, color, words); y += 9 * dots; }
            } else if (!s.name().isEmpty()) glow(g, x, s.nameY() + dy + s.name().size() * 4.5 * s.nameDots(), (s.right() - s.left()) * 0.68, (s.name().size() * 9 + 9) * s.nameDots() * 0.8, 0, words * 0.6);
            if (models.get(i) != null) for (int k = 0; k < s.name().size(); k++) text(g, mc.font, s.name().get(k), x, s.nameY() + dy + k * 9.0 * s.nameDots(), s.nameDots(), color, words);
            text(g, mc.font, s.amount(), x, s.amountY() + dy, s.amountDots(), number, words);
        }
        if (profits(loot)) profit(g, mc.font, (float) (all * soft((t - told()) / 0.18)));
        } finally { g.pose().popMatrix(); }
    }
    // ---- what it is worth

    private static boolean profits(Loot l) { return l.corpse != null ? NucleusConfig.I.corpseProfit : !l.dragon && NucleusConfig.I.nucleusProfit; }
    /** So much room it needs below the loot, in pixels. */
    private static double room(double u) { return 18 * u + 8 * worthDots(u); }
    private static int worthDots(double u) { return Math.max(1, (int) Math.round(3.0 * u)); }
    /** From this second on nothing is hidden any more, so the number tells no secret. Before a cutscene that is never. */
    private static double told() { return loot.mystery() ? loot.secret == null ? 1e9 : opens() + 0.45 : rolls && reels != null ? reels.end() + 0.12 : 0.3; }
    /** The number, and the rare things nobody can put a price on. null = the prices are not there yet. */
    static List<Object[]> profit() {
        if (!TrackFeature.I.priced()) return null;
        double sum = loot.corpse == null ? 0 : -TrackFeature.I.key(loot.corpse);
        List<Object[]> l = new ArrayList<>();
        for (Loot.Entry e : loot.entries) {
            if (e == Loot.MYSTERY) e = loot.secret;
            if (e == null) continue;
            double w = TrackFeature.worth(e.id(), Math.max(1, e.count()));
            sum += w;
            if (w == 0 && e.id() != null && (CorpseDrops.RARE.contains(e.id()) || special(e.id()))) l.add(new Object[]{" + " + e.name(), bright(e.color())});
        }
        l.add(0, new Object[]{TrackFeature.coins(sum), sum < 0 ? 0xFF5555 : 0xFFAA00});
        l.add(0, new Object[]{"Profit: ", 0xFFFF55});
        return l;
    }
    private static boolean special(String id) { for (Special s : Special.NUCLEUS) if (s.id.equals(id)) return true; return false; }
    private static void profit(GuiGraphicsExtractor g, Font f, float alpha) {
        List<Object[]> l = alpha <= 0.02 ? null : profit();
        if (l == null) return;
        int wide = 0;
        worth = "";
        for (Object[] p : l) { wide += f.width((String) p[0]); worth += p[0]; }
        double dots = Math.min(worthDots(layout.unit), (layout.area.x1() - layout.area.x0()) / wide), y = layout.y1 + 14 * layout.unit;
        double x = Math.max(layout.area.x0(), Math.min(layout.area.x1() - wide * dots, layout.midX - wide * dots / 2));
        for (Object[] p : l) { double w = f.width((String) p[0]) * dots; text(g, f, (String) p[0], x + w / 2, y, dots, (int) p[1], alpha); x += w; }
    }

    /** The "???" and what comes out of it. */
    private static void hidden(GuiGraphicsExtractor g, Minecraft mc, LootLayout.Spot s, double x, double y, double t, double big, float alpha, double u, List<LootPicture.Thing> things) {
        double cy = y, high = (s.bottom() - s.top()) * 0.92, q = t - opens();
        if (q < 0 || loot.secret == null) { Mystery.draw(g, things, x, cy, high, t - lead, big, t / IN < 1 ? pop(t / IN) : 1, alpha); return; }
        Loot.Entry e = loot.secret; int effect = whole.effect(e);
        if (!hit) { hit = true; MysterySound.open(effect); }
        if (secret == null) secret = LootModel.of(e.icon());
        Mystery.burst(g, x, cy, high, q, effect, e.color(), alpha, NucleusConfig.I.calm, NucleusConfig.I.quality == 0, true);
        Mystery.pieces(things, x, cy, high, q, effect, e.color());
        double grow = pop(q / 0.26) * (1 + 0.10 * Math.exp(-q / 0.16)) * big;
        if (secret != null) things.add(new LootPicture.Thing(secret, x, y + 0.018 * s.size() * Math.sin(t * 2.1), s.size() * grow, -30 + 13 * Math.sin(t * 1.25) - 160 * Math.exp(-q / 0.20), 15 + 3 * Math.sin(t * 0.9), 0));
    }
    /** What lies over it: pieces, ring, name and amount. */
    private static void opened(GuiGraphicsExtractor g, Minecraft mc, LootLayout.Spot s, double q, float alpha, int gui) {
        Loot.Entry e = loot.secret; int color = bright(e.color());
        double x = (s.left() + s.right()) / 2, cy = s.y(), high = (s.bottom() - s.top()) * 0.92;
        g.pose().pushMatrix(); g.pose().scale(1f / gui, 1f / gui);
        try {
            Mystery.burst(g, x, cy, high, q, whole.effect(e), e.color(), alpha, NucleusConfig.I.calm, NucleusConfig.I.quality == 0, false);
            float words = (float) (alpha * soft((q - 0.10) / 0.15)); if (words <= 0.02) return;
            List<String> l = LootLayout.nameOf(e, s, mc.font::width); double at = s.nameY();
            glow(g, x, at + l.size() * 4.5 * s.nameDots(), (s.right() - s.left()) * 0.68, (l.size() * 9 + 9) * s.nameDots() * 0.8, 0, words * 0.6);
            for (String w : l) { double d = Math.min(s.nameDots(), (s.right() - s.left()) / Math.max(1, mc.font.width(w))); text(g, mc.font, w, x, at, d, color, words); at += 9.0 * s.nameDots(); }
            text(g, mc.font, "x" + String.format(java.util.Locale.ROOT, "%,d", Math.max(1, e.count())), x, at + 2 * layout.unit, s.amountDots(), 0xFFFFFF, words);
        } finally { g.pose().popMatrix(); }
    }
    private static List<String> words(String n) { return List.of(LootLayout.title(n).split(" ")); }

    /** Letters with a dark edge, so they can be read on everything. x = middle, all in screen pixels. */
    static void text(GuiGraphicsExtractor g, Font f, String s, double x, double y, double dots, int rgb, float alpha) {
        if (alpha <= 0.02) return;
        int a = Math.round(alpha * 255) << 24, dark = Math.round(alpha * alpha * 235) << 24 | mix(rgb, 0, 0.90);
        int x0 = (int) Math.round(x - (f.width(s) - 1) * dots / 2), y0 = (int) Math.round(y);
        double e = Math.max(1, Math.round(dots * (dots < 3 ? 1.0 : 0.67)));
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (i != 0 || k != 0) letters(g, f, s, x0 + i * e, y0 + k * e, dots, dark);
        letters(g, f, s, x0, y0 + 2 * e, dots, Math.round(alpha * alpha * 150) << 24);
        letters(g, f, s, x0, y0, dots, a | rgb);
    }
    private static void letters(GuiGraphicsExtractor g, Font f, String s, double x, double y, double dots, int argb) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y).scale((float) dots, (float) dots);
        try { g.text(f, s, 0, 0, argb, false); } finally { g.pose().popMatrix(); }
    }

    private static void glow(GuiGraphicsExtractor g, double x, double y, double radius, int rgb, double alpha) { glow(g, x, y, radius, radius, rgb, alpha); }
    /** wide, high = from the middle to the edge */
    static void glow(GuiGraphicsExtractor g, double x, double y, double wide, double high, int rgb, double alpha) {
        int a = (int) Math.round(cut(alpha) * 255);
        if (a < 2 || wide < 1 || high < 1) return;
        g.pose().pushMatrix();
        g.pose().translate((float) (x - wide), (float) (y - high)).scale((float) (wide / 32), (float) (high / 32));
        try { g.blit(RenderPipelines.GUI_TEXTURED, GLOW, 0, 0, 0f, 0f, 64, 64, 64, 64, a << 24 | rgb & 0xFFFFFF); } finally { g.pose().popMatrix(); }
    }

    static int mix(int a, int b, double k) { int r = 0; for (int s = 0; s < 24; s += 8) r |= (int) Math.round((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s; return r; }
    /** Dark colors get lighter, so they can be read. */
    static int bright(int c) { return mix(c, 0xFFFFFF, Math.max(0, 218 - (0.3 * (c >> 16 & 255) + 0.59 * (c >> 8 & 255) + 0.11 * (c & 255))) / 255); }

    // ---------------------------------------------------------------- getting ready

    private static void prepare(Minecraft mc) {
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight(), gui = mc.getWindow().getGuiScale();
        NucleusConfig c = NucleusConfig.I;
        String now = w + " " + h + " " + gui + " " + c.layout + " " + c.size + " " + c.atX + " " + c.atY + " " + c.corpseProfit + " " + c.nucleusProfit;
        if (layout == null || !now.equals(madeFor)) {
            layout = plan(loot, c.layout, w, h, gui, sidebar(mc), c.size, c.atX, c.atY);
            madeFor = now;
            if (models != null) models = null;
        }
        if (models == null) {
            models = new ArrayList<>();
            for (LootLayout.Spot s : layout.spots) models.add(s.kind() == LootLayout.HIDDEN ? null : LootModel.of(s.entry().icon()));
            if (rolls) { if (reels == null) reels = new Reels(); reels.plan(layout.spots); }
        }
        light(mc);
    }
    /** The picture behind every glow has to be there before it is drawn. */
    static void light(Minecraft mc) { if (!glowMade) { glowMade = makeGlow(mc); Mystery.makeWhite(mc); } }

    private static boolean makeGlow(Minecraft mc) {
        NativeImage n = new NativeImage(64, 64, false);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) { double r = Math.hypot(x - 31.5, y - 31.5) / 31.5, a = r >= 1 ? 0 : Math.pow(1 - r, 1.7); n.setPixel(x, y, (int) Math.round(a * 255) << 24 | 0xFFFFFF); }
        mc.getTextureManager().register(GLOW, new DynamicTexture(() -> "Sadecebar's Mod glow", n));
        return true;
    }

    /**
     * The part of the screen that may be used: above the crosshair (or right of it), beside the scoreboard, below the boss bars.
     * own = the player has chosen the place, then only the edges of the screen count.
     */
    static LootLayout.Area area(double w, double h, double gui, double sidebar, int style, boolean own) {
        double edge = 0.012 * h, top = Math.min(0.09 * h, 23 * gui);
        if (own) return new LootLayout.Area(edge, edge, w - edge, h - edge);
        double side = sidebar * gui, cross = Math.max(13 * gui, 0.045 * h);
        if (style == LootLayout.CLUSTER) return new LootLayout.Area(w / 2 + Math.max(0.05 * w, cross), top, w - Math.max(0.02 * w, side + edge), h - Math.max(0.12 * h, 62 * gui));
        double half = Math.min(0.36 * w, w / 2 - Math.max(0.02 * w, side + edge));
        return new LootLayout.Area(w / 2 - half, top, w / 2 + half, h / 2 - cross);
    }

    /** How wide the scoreboard at the right side is, in GUI pixels. */
    private static double sidebar(Minecraft mc) {
        try {
            if (mc.level == null) return 0;
            Scoreboard b = mc.level.getScoreboard();
            Objective o = b.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (o == null) return 0;
            int wide = mc.font.width(o.getDisplayName());
            for (PlayerScoreEntry e : b.listPlayerScores(o)) if (!e.isHidden()) {
                PlayerTeam team = b.getPlayersTeam(e.owner());
                int n = mc.font.width(e.formatValue(o.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT)));
                wide = Math.max(wide, mc.font.width(PlayerTeam.formatNameForTeam(team, e.ownerName())) + (n > 0 ? n + mc.font.width(": ") : 0));
            }
            return wide + 6;
        } catch (RuntimeException e) { return 120; }
    }

    /** The usual place. In a very small window there is too little room, then step by step more of the screen: beside the scoreboard, over it, all of it. */
    static LootLayout plan(Loot l, int style, double w, double h, double gui, double sidebar, double size, double atX, double atY) {
        boolean own = atX >= 0;
        double edge = 0.012 * h;
        List<LootLayout.Area> areas = new ArrayList<>(List.of(area(w, h, gui, sidebar, style, own)));
        if (!own) {
            LootLayout.Area a = area(w, h, gui, 0, LootLayout.GROUP, false);
            if (style != LootLayout.GROUP) areas.add(area(w, h, gui, sidebar, LootLayout.GROUP, false));
            areas.add(new LootLayout.Area(edge, a.y0(), w - sidebar * gui - edge, a.y1()));
            areas.add(new LootLayout.Area(edge, edge, w - edge, a.y1()));
            areas.add(new LootLayout.Area(edge, edge, w - edge, h - edge));
        }
        LootLayout best = null;
        for (int i = 0; i < areas.size(); i++) {
            LootLayout.Area a = areas.get(i);
            if (a.wide() < 20 || a.high() < 20) continue;
            LootLayout t;
            try { 
                t = new LootLayout(l, i == 0 ? style : LootLayout.GROUP, a, h, size, atX, atY, w, Minecraft.getInstance().font::width);
                if (profits(l) && t.y1 + room(t.unit) > a.y1()) t = new LootLayout(l, i == 0 ? style : LootLayout.GROUP, new LootLayout.Area(a.x0(), a.y0(), a.x1(), a.y1() - room(t.unit)), h, size, atX, atY, w, Minecraft.getInstance().font::width); // room for the line below it
            } catch (IllegalStateException e) { continue; }
            if (best == null || t.unit > best.unit * 1.15) best = t;
            if (best.unit * 1080 / h >= 0.55 * Math.min(1, size)) break; // large enough to be read
        }
        if (best == null) throw new IllegalStateException("no room for the loot on this screen");
        return best;
    }

    /** The "???" stands there and nobody has seen yet what is in it. */
    static boolean closed() { return loot != null && loot.mystery() && (loot.secret == null || time() < opens() + 0.1); }

    /** The place of the "???", see {@link NucleusShow#card}. */
    static double[] card() {
        if (loot == null || layout == null || !loot.mystery()) return null;
        for (LootLayout.Spot s : layout.spots) if (s.kind() == LootLayout.HIDDEN) { double x = (s.left() + s.right()) / 2, y = s.y(), dot = (s.bottom() - s.top()) * 0.92 / Mystery.FIT, w = dot * Mystery.WIDE / 2, h = dot * Mystery.HIGH / 2; return new double[]{x - w, y - h, x + w, y + h}; }
        return null;
    }

    // for tests
    /** The profit that is on the screen now, or null. */
    public static String worth;
    public static LootLayout layout() { return layout; }
    public static String check() { return layout == null ? "no layout" : layout.problems(layout.area); }
    /** "" = everything is inside the free part and nothing covers something else. Else what is wrong. */
    public static String tryOut(Loot l, int style, int w, int h, int gui, double sidebar, double size, double atX, double atY) {
        LootLayout t = plan(l, style, w, h, gui, sidebar, size, atX, atY);
        if (atX < 0) for (LootLayout.Spot s : t.spots) if (s.left() < w / 2.0 + 8 * gui && s.right() > w / 2.0 - 8 * gui && s.top() < h / 2.0 + 8 * gui && s.bottom() > h / 2.0 - 8 * gui) { onCrosshair++; break; }
        smallest = Math.min(smallest, t.unit * 1080 / h);
        double low = profits(l) ? t.y1 + room(t.unit) : 0;
        if (low > h + 1 || atX < 0 && low > h / 2.0 + 1 && t.y1 < h / 2.0 && Math.abs(t.midX - w / 2.0) < 8 * gui) return "the profit is at " + low;
        return (t.spots.size() == l.entries.size() ? "" : "only " + t.spots.size() + " of " + l.entries.size() + " shown; ") + t.problems(t.area);
    }
    public static double smallest = 9;
    public static int onCrosshair;
    public static int named() { int n = 0; if (models != null) for (LootModel m : models) if (m == null) n++; return n; }
}
