package dev.sadecebar.drills.nucleus;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * The card of a Scatha pet: the real head of the pet, how many Scathas it took and the Magic Find. It comes when there is no cutscene, after it, and when the cutscene was skipped or broke.
 * All sizes are pixels of the screen, u = one pixel on a 1080p screen.
 */
public final class ScathaCard {
    private ScathaCard() {}
    static final double LENGTH = 7, OUT = 0.45, TOLD = 0.55;
    /** amber, jade, sapphire, amethyst, topaz: what a Scatha has eaten */
    static final int[] GEMS = {0xFF9A2E, 0x1FD080, 0x38AEFF, 0xA060FF, 0xFFD23C};
    private static final int PLATE = 0x0F101D, EDGE = 0x55588A, DARK = 0x26283F, MUTED = 0xA9ADC9;

    private static Loot loot;
    private static LootModel model;
    private static int modelRank, problems;
    private static long began;
    /** Only for tests: gives the time of the picture instead of the real clock. */
    public static java.util.function.DoubleSupplier testClock;
    /** Only for tests: where it stands, left, top, right, bottom, and its words. */
    public static double[] box; public static String words = "";

    static void init() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("sadecebar_drills", "scatha_card"), (g, delta) -> {
            if (loot == null) return;
            try { draw(g, time()); } catch (Throwable t) { fail(t); }
        });
    }

    public static boolean busy() { return loot != null; }
    static double time() { return testClock != null ? testClock.getAsDouble() : (System.nanoTime() - began) / 1e9; }

    /** after = its cutscene has been seen: that had the big sound already, so the card only lands softly */
    static boolean start(Loot l, boolean after) {
        if (problems >= 3) return false;
        loot = l; model = null; box = null; words = "";
        began = System.nanoTime();
        if (after) NucleusSound.play(true); else MysterySound.open(2);
        return true;
    }
    static void stop() { loot = null; model = null; box = null; words = ""; }
    private static void fail(Throwable t) { problems++; NucleusChat.problem("drawing the scatha card", t); if (loot != null) { stop(); NucleusShow.dropsBroken(); } }

    /** Also when nothing is drawn (hidden HUD), so the chat never waits longer. */
    static void tick() {
        if (loot == null) return;
        double t = time();
        if (t >= TOLD) ScathaDrops.told();
        if (t >= LENGTH) { stop(); NucleusShow.dropsOver(); }
    }

    // ---------------------------------------------------------------- drawing

    private static double cut(double x) { return Math.max(0, Math.min(1, x)); }
    private static double soft(double x) { x = cut(x); return x * x * (3 - 2 * x); }
    /** goes a little too far and comes back */
    private static double pop(double x) { x = cut(x) - 1; return x * x * (2.6 * x + 1.6) + 1; }

    private static void draw(GuiGraphicsExtractor g, double t) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight(), gui = mc.getWindow().getGuiScale();
        if (w < 100 || h < 100 || t >= LENGTH) return;
        LootShow.light(mc);
        NucleusConfig c = NucleusConfig.I;
        ScathaPet pet = loot.pet;
        double u = Math.min(h / 1080.0, w / 1500.0) * Math.max(0.5, Math.min(2, c.size));
        int px = Math.max(1, (int) Math.round(3 * u)); // one pixel of the card
        double out = soft((t - (LENGTH - OUT)) / OUT), in = pop(t / 0.28), open = soft((t - 0.10) / 0.24);
        float alpha = (float) (cut(t / 0.12) * (1 - out));
        if (alpha <= 0.01) return;

        // what stands on it
        Font f = mc.font;
        List<String[]> facts = new ArrayList<>();
        if (pet.kills > 0) facts.add(new String[]{String.format(java.util.Locale.ROOT, "%,d", pet.kills), pet.kills == 1 ? "Scatha" : "Scathas"});
        if (pet.magic != null) facts.add(new String[]{"+" + pet.magic, "Magic Find"});
        int big = Math.max(1, (int) Math.round(5 * u)), mid = Math.max(1, (int) Math.round(3 * u)), low = Math.max(1, (int) Math.round(2.4 * u));
        double head = 176 * u, up = 86 * u, wide = Math.max(f.width("SCATHA PET") * big + 78 * u, 400 * u), high = up + 9 * big + 8 * u + px + (facts.isEmpty() ? 26 * u : 9 * mid + 9 * low + 44 * u);
        wide = Math.min(Math.round(wide / 2 / px) * 2 * px, w - 4);
        double all = high + head * 0.62, mx = c.atX >= 0 ? c.atX * w : w / 2.0, top = (c.atY >= 0 ? c.atY * h - all / 2 : h * 0.085) + head * 0.62;
        mx = Math.round(Math.max(wide / 2 + 2, Math.min(w - wide / 2 - 2, mx))); top = Math.round(Math.max(head * 0.62 + 2, Math.min(h - high - 2, top)));
        double hit = Math.exp(-t / 0.09) * 9 * u * c.shake / 10.0; top += hit * Math.sin(t * 71); // one small shake when it lands
        double hx = mx, hy = top + 6 * u + 0.012 * head * Math.sin(t * 2.0);
        box = new double[]{mx - wide / 2, hy - head / 2, mx + wide / 2, top + high};
        words = "SCATHA PET" + (facts.isEmpty() ? "" : "|" + String.join("|", facts.stream().map(x -> x[0] + " " + x[1]).toList()));

        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui); // from here on pixels of the screen
        try {
            // light behind the head, in the colors of the five gemstones
            double glow = soft((t - 0.05) / 0.35) * (1 + (c.calm ? 0 : 0.7 * Math.exp(-Math.max(0, t - 0.05) / 0.22)));
            for (int i = 0; i < 5; i++) { double a = t * 0.35 + i * Math.PI * 2 / 5; LootShow.glow(g, hx + Math.cos(a) * 62 * u, hy + Math.sin(a) * 40 * u - 8 * u, 150 * u, 128 * u, GEMS[i], alpha * 0.34 * glow); }
            plate(g, mx, top, wide * open, high, px, alpha);
            LootShow.glow(g, hx, hy, 118 * u, 104 * u, 0xC9CCF2, alpha * 0.52 * glow);
        } finally { g.pose().popMatrix(); }

        if (model == null || modelRank != pet.rank) { model = LootModel.of(Loot.stack(pet.id())); modelRank = pet.rank; } // its picture may still be on the way
        if (model != null) {
            double r = head * 0.95, turn = -32 + 15 * Math.sin(t * 1.15) - 250 * Math.exp(-t / 0.16);
            mc.gameRenderer.gameRenderState().guiRenderState.addPicturesInPictureState(new LootPicture.State((int) Math.floor((hx - r) / gui), (int) Math.floor((hy - r) / gui), (int) Math.ceil((hx + r) / gui), (int) Math.ceil((hy + r) / gui),
                    List.of(new LootPicture.Thing(model, hx, hy, head * in * (1 - 0.4 * out), turn, 14 + 3 * Math.sin(t * 0.9), 0)), u, alpha, c.quality == 0 ? 1 : 2));
        }

        g.pose().pushMatrix();
        g.pose().scale(1f / gui, 1f / gui);
        try {
            double y = top + up;
            LootShow.text(g, f, "SCATHA PET", mx, y, big, 0xFFFFFF, (float) (alpha * soft((t - 0.24) / 0.14)));
            y += 9 * big + 8 * u;
            // a line of the five gemstones, it runs from the middle to both sides
            double line = Math.min(wide - 60 * u, 250 * u), part = line / 5, run = soft((t - 0.32) / 0.30) * line / 2;
            for (int i = 0; i < 5; i++) {
                double a = Math.max(-run, -line / 2 + i * part), b = Math.min(run, -line / 2 + (i + 1) * part);
                if (b > a) fill(g, mx + a, y, mx + b, y + px, GEMS[i], alpha);
            }
            y += px + 17 * u;
            float later = (float) (alpha * soft((t - TOLD) / 0.25));
            for (int i = 0; i < facts.size(); i++) {
                double x = facts.size() == 1 ? mx : mx + (i == 0 ? -1 : 1) * wide * 0.235;
                LootShow.text(g, f, facts.get(i)[0], x, y, mid, 0xFFFFFF, later);
                LootShow.text(g, f, facts.get(i)[1], x, y + 9 * mid + 5 * u, low, MUTED, later);
            }
            if (facts.size() == 2) fill(g, mx - px / 2.0, y, mx + px / 2.0, y + 9 * mid + 5 * u + 7 * low, EDGE, later * 0.7f);
        } finally { g.pose().popMatrix(); }
    }

    /** A plate like the ones on the back of a Scatha: dark, with an edge and cut corners. */
    private static void plate(GuiGraphicsExtractor g, double mx, double y, double wide, double high, int px, float alpha) {
        if (wide < 6 * px) return;
        double l = Math.round(mx - wide / 2), r = Math.round(mx + wide / 2), b = Math.round(y + high); y = Math.round(y);
        fill(g, l + 2 * px, y + px, r - 2 * px, y + 2 * px, PLATE, alpha * 0.90f); // see-through but not fully, without two layers over each other
        fill(g, l + px, y + 2 * px, r - px, b - 2 * px, PLATE, alpha * 0.90f);
        fill(g, l + 2 * px, b - 2 * px, r - 2 * px, b - px, PLATE, alpha * 0.90f);
        for (int s = 0; s < 2; s++) { double h = s == 0 ? y : b - px; fill(g, l + 2 * px, h, r - 2 * px, h + px, EDGE, alpha); }
        for (int s = 0; s < 2; s++) { double v = s == 0 ? l : r - px; fill(g, v, y + 2 * px, v + px, b - 2 * px, EDGE, alpha); }
        for (int s = 0; s < 4; s++) { double cx = (s & 1) == 0 ? l + px : r - 2 * px, cy = s < 2 ? y + px : b - 2 * px; fill(g, cx, cy, cx + px, cy + px, EDGE, alpha); }
        for (int s = 0; s < 2; s++) { double h = s == 0 ? y + 2 * px : b - 3 * px; fill(g, l + 3 * px, h, r - 3 * px, h + px, DARK, alpha); }
    }
    private static void fill(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int rgb, float alpha) {
        int a = Math.round(alpha * 255);
        if (a > 1) g.fill((int) Math.round(x0), (int) Math.round(y0), (int) Math.round(x1), (int) Math.round(y1), a << 24 | rgb);
    }
}
