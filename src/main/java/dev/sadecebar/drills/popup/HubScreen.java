package dev.sadecebar.drills.popup;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.forge.MyForge;
import dev.sadecebar.drills.shards.ShardData;
import dev.sadecebar.drills.shards.ShardFeature;
import dev.sadecebar.drills.shards.ShardState;
import dev.sadecebar.drills.forge.Mayor;
import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.ui.Ui;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The menu of Sadecebar's Mod: one window with Drop Pop-up (settings and which drops), Forge (your forge and its settings), Shards and Cutscenes (Nucleus, Dragon, Corpses and what is the same for all three). Open it with /sadecebar, /sbmod, the button in the Game Menu or Mod Menu, but only in Hypixel SkyBlock ({@link InSkyblock#menu}). */
public class HubScreen extends Screen {
    /** What can be open: the pages of Drop Pop-up (settings, which drops, Pristine), the settings of Forge, Shards, the tracker of the Glacite Tunnels, What's new, My forge, and in Cutscenes: a Nucleus run, a dragon, the pets it gave, a Frozen Corpse, and the settings for all of them. */
    public static final int SETTINGS = 0, DROPS = 1, FORGE = 2, SHARDS = 3, NEWS = 4, MY_FORGE = 5, NUCLEUS = 6, SCENES = 7, DRAGON = 8, HALL = 9, CORPSE = 10, TRACKER = 11, SCATHA = 12, SCATHA_HALL = 13, ACCESSORIES = 14, PRISTINE = 15;
    /** The way the Tab key goes. */
    private static final int[] ORDER = {SETTINGS, DROPS, PRISTINE, MY_FORGE, FORGE, SHARDS, ACCESSORIES, TRACKER, NUCLEUS, DRAGON, HALL, CORPSE, SCATHA, SCATHA_HALL, SCENES, NEWS};
    private static final String VERSION = FabricLoader.getInstance().getModContainer("sadecebar_drills").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
    private static final String[] RARITIES = {"MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON", "SPECIAL"};
    private static final int SLOT = 22;
    private static int tab; // reopens where you left it

    private final Screen parent;
    private final Ui ui = new Ui();
    private final MyForgePage myForge = new MyForgePage();
    private EditBox search;
    private String query = "";
    private double scroll, scrollTo, newsTo;
    private DropList.Drop shown;
    private long previewUntil;

    // window, and the part of it right of the tabs
    private int x, y, w, h, side, cx, cw, top, bottom;
    private int rowH = 27;
    private boolean broken;

    private boolean forgeReady;
    private long looked; // when forgeReady was worked out, 0 = not yet

    public HubScreen(Screen parent) {
        super(Component.literal("Sadecebar's Mod"));
        this.parent = parent;
        ui.glideFrom("rise", 10);
    }

    @Override
    protected void init() {
        search = new EditBox(font, 0, 0, 100, 10, Component.literal("Search drops"));
        search.setBordered(false);
        search.setMaxLength(30);
        search.setValue(query);
        search.setResponder(s -> { query = s; scrollTo = scroll = 0; });
    }

    // ---------------------------------------------------------------- frame

    private boolean previewing() { return System.currentTimeMillis() < previewUntil; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (previewing()) return; // the pop-up plays behind the menu, so get out of its way
        super.extractBackground(g, mx, my, partial);
        g.fill(0, 0, width, height, 0x59030A14);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (broken) return;
        try { frame(g, mx, my, partial); }
        catch (Throwable t) { // close the menu, never the game
            broken = true;
            System.err.println("[sadecebar_drills] menu problem, it closes now");
            t.printStackTrace();
        }
    }

    /** Closes by itself after leaving SkyBlock. */
    @Override
    public void tick() { if (broken || !InSkyblock.now()) onClose(); }

    private void frame(GuiGraphicsExtractor g, int mx, int my, float partial) {
        ui.begin(g, font, mx, my);
        if (previewing()) { ui.glideFrom("rise", 10); return; }

        w = Math.min(468, width - 12);
        h = Math.min(292, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2 + Math.round(ui.glide("rise", 0));
        boolean slim = w < 408; // little room: tabs show only their icon
        side = slim ? 32 : 120; // room for "Glacite Tunnels"
        cx = x + side + 12;
        cw = w - side - 24;
        boolean popups = tab == SETTINGS || tab == DROPS || tab == PRISTINE, forge = tab == FORGE || tab == MY_FORGE, scenes = tab == NUCLEUS || tab == DRAGON || tab == HALL || tab == CORPSE || tab == SCATHA || tab == SCATHA_HALL || tab == SCENES;
        top = y + (popups || forge || scenes ? 59 : 42);
        bottom = y + h - 12;
        if (tab == MY_FORGE) myForge.begin(ui, cx, cw, top, bottom);

        Ui.window(g, x, y, w, h);
        g.fill(x + side, y + 8, x + side + 1, y + h - 8, Ui.LINE);
        tabs(slim);

        int slots = ForgeFeature.I.todo().profile().slots;
        ui.text(popups ? "Drop Pop-up" : forge ? "Forge" : tab == SHARDS ? "Shards" : tab == ACCESSORIES ? "Accessories" : tab == TRACKER ? "Glacite Tunnels" : scenes ? "Cutscenes" : "What's new", cx, y + 12, Ui.GOLD);
        String help = tab == PRISTINE ? "A gem flies out when Pristine triggers" : popups ? "Big pop-up when you get a rare drop" : tab == MY_FORGE ? myForge.help(ui, cw - 16) : tab == FORGE ? "To-do list beside the forge menus" + (slots > 0 ? ", " + slots + " slots open" : "") : tab == TRACKER ? "Your profit from mining, mobs and corpses" : tab == ACCESSORIES ? "List beside your Accessory Bag" : tab == SHARDS ? "To-do list beside your shard menus" : tab == NUCLEUS ? "Everything a Crystal Nucleus run gave" : tab == SCENES ? "The same for Nucleus, Dragon and Corpses" : tab == HALL ? "Every Ender Dragon pet you got" : tab == CORPSE ? "Loot of the Glacite Mineshafts" : tab == SCATHA ? "The rarest thing a worm can leave" : tab == SCATHA_HALL ? "Every Scatha pet you got" : tab == DRAGON ? "Your loot from the Dragon's Nest" : "Changes in the latest versions";
        ui.text(ui.fit(help, cw - 16), cx, y + 23, Ui.MUTED);
        g.fill(cx, top - 6, cx + cw, top - 5, Ui.LINE);
        if (popups) pages(new String[]{"Settings", "Which drops", "Pristine"}, new int[]{SETTINGS, DROPS, PRISTINE}, null, null, gemIcon());
        if (forge) pages(new String[]{"My forge", "Settings"}, new int[]{MY_FORGE, FORGE});
        if (scenes) pages(new String[]{"Nucleus", "Dragon", "Corpses", "Scatha", "Settings"}, new int[]{NUCLEUS, DRAGON, CORPSE, SCATHA, SCENES}, SkyblockItems.plain(Items.AMETHYST_CLUSTER), SkyblockItems.plain(Items.ENDER_EYE), SkyblockItems.plain(Items.PACKED_ICE), dev.sadecebar.drills.nucleus.Loot.stack("SCATHA;0"));
        boolean o = ui.area(cx + cw - 11, y + 9, 13, 13, this::onClose, null);
        ui.text("x", cx + cw - 7, y + 11, o ? Ui.TEXT : Ui.MUTED);

        switch (tab) {
            case SETTINGS -> popups();
            case DROPS -> drops(partial);
            case PRISTINE -> pristine();
            case MY_FORGE -> myForge.draw(ui);
            case FORGE -> forge();
            case SHARDS -> shards();
            case ACCESSORIES -> accessories();
            case TRACKER -> tracker();
            case NUCLEUS -> nucleus();
            case SCENES -> scenes();
            case DRAGON -> dragon();
            case HALL -> hall();
            case CORPSE -> corpse();
            case SCATHA -> scatha();
            case SCATHA_HALL -> scathaHall();
            default -> news();
        }
    }

    /**
     * Drop Pop-up has three pages: how a pop-up looks, which drops get one, and the gemstones of Pristine. Forge has two: your forge and the settings of the list.
     * Cutscenes has one for each place where the loot comes from, with its icon when there is room, and one for what is the same for all.
     */
    private void pages(String[] names, int[] opens, ItemStack... icons) {
        int pics = 0;
        for (ItemStack i : icons) if (i != null) pics++;
        int px = cx, py = top - 22, all = pics * 14 - 4, now = tab == HALL ? DRAGON : tab == SCATHA_HALL ? SCATHA : tab;
        for (String n : names) all += font.width(n) + 20;
        boolean tight = all - pics * 14 > cw && pics > 0; // a very small screen: only the open one has its name beside the picture
        for (int i = 0; i < names.length; i++) {
            int k = opens[i], pic = i < icons.length && icons[i] != null && (all <= cw || tight) ? 14 : 0, pad = tight ? 8 : 16; boolean named = !tight || pic == 0 || k == now;
            int pw = (named ? font.width(names[i]) : -2) + pad + pic;
            boolean o = ui.area(px, py, pw, 16, () -> open(k), null);
            if (o && k != now) ui.g.fill(px, py + 1, px + pw, py + 16, 0x501F3B66);
            if (pic > 0) small(icons[i], px + (tight ? 4 : 5), py + 1);
            if (named) ui.textMid(names[i], px + pic, pw - pic, py + 4, k == now || o ? Ui.TEXT : Ui.MUTED);
            if (k == now) ui.g.fill(px, py + 15, px + pw, py + 17, Ui.GOLD);
            px += pw + 4;
        }
        String right = tab == MY_FORGE ? myForge.seen(ui, cx + cw - px - 6) : tab != SETTINGS && tab != DROPS ? "" : onCount() + " of " + DropList.ALL.size() + " drops on";
        if (px + 2 + font.width(right) > cx + cw) return; // a very small screen
        ui.textRight(right, cx + cw, py + 4, tab == MY_FORGE ? Ui.MUTED : Ui.FAINT);
    }

    /** An item three quarters as big as usual. */
    private void small(ItemStack s, int ix, int iy) {
        var p = ui.g.pose();
        p.pushMatrix();
        p.translate(ix, iy);
        p.scale(0.75f, 0.75f);
        ui.g.item(s, 0, 0);
        p.popMatrix();
    }

    /** The Verdant shard, a player head like all shards in the game. */
    private static final String SHARD_ICON = "ATTRIBUTE_SHARD_FOREST_FISHING;1";

    private void tabs(boolean slim) {
        int bx = x + 6, bw = side - 11;
        dev.sadecebar.drills.ui.ModIcon.draw(ui.g, slim ? x + 9 : bx + 5, y + 12);
        if (!slim) {
            ui.text("Sadecebar's", bx + 26, y + 12, Ui.TEXT);
            ui.text("Mod " + VERSION, bx + 26, y + 22, Ui.MUTED);
        }
        ItemStack[] icons = {SkyblockItems.plain(Items.TOTEM_OF_UNDYING), SkyblockItems.plain(Items.LAVA_BUCKET), SkyblockItems.stack(SHARD_ICON), accessoryIcon(), SkyblockItems.plain(Items.DIAMOND_PICKAXE), SkyblockItems.plain(Items.SPYGLASS), SkyblockItems.plain(Items.WRITABLE_BOOK)};
        String[] names = {"Drop Pop-up", "Forge", "Shards", "Accessories", "Glacite Tunnels", "Cutscenes", "What's new"};
        int[] opens = {SETTINGS, MY_FORGE, SHARDS, ACCESSORIES, TRACKER, NUCLEUS, NEWS};
        int gap = Math.min(25, (h - 29 - 42) / 6);
        int[] at = {42, 42 + gap, 42 + 2 * gap, 42 + 3 * gap, 42 + 4 * gap, 42 + 5 * gap, h - 29}; // What's new sits at the bottom
        int now = switch (tab) { case SETTINGS, DROPS, PRISTINE -> 0; case FORGE, MY_FORGE -> 1; case SHARDS -> 2; case ACCESSORIES -> 3; case TRACKER -> 4; case NUCLEUS, SCENES, DRAGON, HALL, CORPSE, SCATHA, SCATHA_HALL -> 5; default -> 6; };
        int my = y + Math.round(ui.glide("tab", at[now]));
        ui.g.fill(bx, my, bx + bw, my + 23, Ui.RAISE);
        ui.g.fill(bx, my, bx + 2, my + 23, Ui.GOLD);
        for (int i = 0; i < names.length; i++) {
            int k = opens[i], ty = y + at[i];
            boolean o = ui.area(bx, ty, bw, 23, () -> open(k), null);
            if (o && i != now) ui.g.fill(bx, ty, bx + bw, ty + 23, 0x501F3B66);
            ui.g.item(icons[i], bx + 5, ty + 3);
            if (!slim) ui.text(names[i], bx + 26, ty + 8, i == now ? Ui.TEXT : o ? Ui.TEXT : Ui.MUTED);
            if (k != MY_FORGE || !forgeReady()) continue;
            if (slim) Ui.smallMark(ui.g, bx + 15, ty + 2);
            else Ui.mark(ui.g, bx + bw - Ui.MARK_W - 6, ty + 6);
        }
    }

    /** Is something in the forge ready, as far as the mod knows? The clocks run on while the menu is open, so it looks again every second. */
    private boolean forgeReady() {
        long now = System.currentTimeMillis();
        if (looked != 0 && Math.abs(now - looked) < 1000) return forgeReady;
        looked = now;
        try {
            MyForge f = new MyForge(ForgeFeature.I.todo(), now);
            forgeReady = f.opened && f.ready > 0;
        } catch (Throwable t) { forgeReady = false; } // no mark then, the menu itself goes on
        return forgeReady;
    }

    private void open(int t) { tab = t; sure = 0; search.setFocused(false); }

    /** The next page in {@link #ORDER}, or the one before. */
    private void step(int by) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == tab) { open(ORDER[Math.floorMod(i + by, ORDER.length)]); return; }
    }

    private static ItemStack icon(String id, net.minecraft.world.item.Item other) {
        return SkyblockItems.known(id) ? SkyblockItems.stack(id) : SkyblockItems.plain(other);
    }

    /** Label, one line of help, and a thin line under it. The control goes to the right. */
    private void row(int ry, String label, String help, int control) {
        ui.text(ui.fit(label, cw - control), cx, ry + 4, Ui.TEXT);
        ui.text(ui.fit(help, cw - control - 8), cx, ry + 14, Ui.FAINT);
        if (rowH > 24) ui.g.fill(cx, ry + rowH - 1, cx + cw, ry + rowH, 0x6027436E);
    }

    // ---------------------------------------------------------------- pop-ups

    private void popups() {
        PopupConfig c = PopupConfig.I;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2);
        rowH = Math.max(22, Math.min(27, (bottom - top - Ui.BUTTON_H - 4) / 6)); // a little closer together on a small screen
        row(ry, "Show pop-ups", "Big animation with sound", 56);
        ui.toggle("popups", r, ry + 7, c.enabled, true, () -> { c.enabled = !c.enabled; PopupConfig.save(); });

        row(ry += rowH, "Style", c.tilted ? "Turned, so you see its depth" : "Seen from the front", wide);
        ui.choice(r - wide, ry + 5, wide, new String[]{"Tilted", "Flat"}, c.tilted ? 0 : 1, i -> { c.tilted = i == 0; PopupConfig.save(); });

        row(ry += rowH, "Item name", "Its name in big letters", 56);
        ui.toggle("name", r, ry + 7, c.showName, true, () -> { c.showName = !c.showName; PopupConfig.save(); });

        row(ry += rowH, "Length", "How long it stays", wide);
        ui.slider(r - wide, ry + 7, wide, String.format(Locale.ROOT, "%.1f s", c.ticks / 20.0), (c.ticks - 20) / 140.0, 10 / 140.0,
                p -> c.ticks = 20 + (int) Math.round(p * 14) * 10, PopupConfig::save);

        int sound = Math.floorMod(c.sound, PopupShow.SOUND_NAMES.length);
        row(ry += rowH, "Sound", PopupShow.SOUND_HELP[sound], wide);
        ui.picker(r - wide, ry + 5, wide, PopupShow.SOUND_NAMES[sound], () -> sound(sound - 1), () -> sound(sound + 1));

        row(ry += rowH, "Volume", "Let go to hear it", wide);
        ui.slider(r - wide, ry + 7, wide, c.volume + " / 10", (c.volume - 1) / 9.0, 1 / 9.0,
                p -> c.volume = 1 + (int) Math.round(p * 9), () -> { PopupConfig.save(); PopupShow.playSound(Minecraft.getInstance()); });

        ui.button(r - wide, bottom - Ui.BUTTON_H, wide, "Test pop-up", true, () -> {
            List<DropList.Drop> on = DropList.ALL.stream().filter(d -> !c.disabled.contains(d.id)).toList();
            preview(on.isEmpty() ? null : on.get((int) (Math.random() * on.size())));
        });
        ui.text(ui.fit("Plays a random drop", cw - wide - 8), cx, bottom - 12, Ui.FAINT);
    }

    /** The gemstones that fly out of a block. */
    private void pristine() {
        PopupConfig c = PopupConfig.I;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2), room = bottom - top - Ui.BUTTON_H - 4;
        if (room >= 6 * 22 + 28) { // what this is, when there is room for it
            ui.text(ui.fit("While you mine, Pristine can give you better gemstones.", cw), cx, ry + 2, Ui.MUTED);
            ui.text(ui.fit("Then a 3D gem flies out and shows how many you got.", cw), cx, ry + 13, Ui.MUTED);
            ry += 28; room -= 28;
        }
        rowH = Math.max(22, Math.min(27, room / 6));
        row(ry, "Flying gems", "Your chat messages stay too", 56);
        ui.toggle("pristine", r, ry + 7, c.pristine, true, () -> { c.pristine = !c.pristine; PopupConfig.save(); });

        row(ry += rowH, "Show", c.pristineOnlyGold ? "Only when you get a lot" : "Every time Pristine triggers", wide);
        ui.choice(r - wide, ry + 5, wide, new String[]{"All", "Only gold"}, c.pristineOnlyGold ? 1 : 0, i -> { c.pristineOnlyGold = i == 1; PopupConfig.save(); });

        row(ry += rowH, "Gold gems", "When you get " + dev.sadecebar.drills.nucleus.GemFly.goldFrom() + " or more", wide);
        ui.slider(r - wide, ry + 7, wide, String.format(Locale.ROOT, "%.1fx", c.pristineGold), (c.pristineGold - 1.5) / 2.5, 0.5 / 2.5,
                p -> c.pristineGold = 1.5 + Math.round(p * 5) / 2.0, PopupConfig::save);

        row(ry += rowH, "Size", "How big a gem is", wide);
        ui.slider(r - wide, ry + 7, wide, Math.round(c.pristineSize * 100) + "%", (c.pristineSize - 0.5) / 1.5, 0.1 / 1.5,
                p -> c.pristineSize = (5 + Math.round(p * 15)) / 10.0, PopupConfig::save);

        row(ry += rowH, "Length", "How long a gem stays", wide);
        ui.slider(r - wide, ry + 7, wide, String.format(Locale.ROOT, "%.1f s", c.pristineSeconds), (c.pristineSeconds - 0.5) / 2.5, 0.1 / 2.5,
                p -> c.pristineSeconds = (5 + Math.round(p * 25)) / 10.0, PopupConfig::save);

        row(ry += rowH, "Distance", "How far from your crosshair", wide);
        ui.slider(r - wide, ry + 7, wide, Math.round(c.pristineFar * 100) + "%", (c.pristineFar - 0.5) / 1.5, 0.1 / 1.5,
                p -> c.pristineFar = (5 + Math.round(p * 15)) / 10.0, PopupConfig::save);

        ui.button(r - wide, bottom - Ui.BUTTON_H, wide, "Test gems", true, () -> {
            if (Minecraft.getInstance().level == null) return;
            previewUntil = System.currentTimeMillis() + (long) (dev.sadecebar.drills.nucleus.GemFly.example() * 1000) + 100;
        });
        ui.text(ui.fit("Try it with your settings", cw - wide - 8), cx, bottom - 12, Ui.FAINT);
    }
    private static ItemStack gemIcon() { return dev.sadecebar.drills.track.TrackFeature.icon("FLAWED_JASPER_GEM"); }

    private void sound(int to) {
        PopupConfig.I.sound = Math.floorMod(to, PopupShow.SOUND_NAMES.length);
        PopupConfig.save();
        PopupShow.playSound(Minecraft.getInstance());
    }

    /** Hides the menu while the pop-up plays, then it comes back by itself (or on a click). */
    private void preview(DropList.Drop d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { PopupShow.playSound(mc); return; } // there is no world to show it in
        previewUntil = System.currentTimeMillis() + Math.max(20, PopupConfig.I.ticks) * 50L + 200;
        PopupShow.show(mc, d == null ? SkyblockItems.plain(Items.NETHER_STAR) : icon(d), d);
    }

    // ---------------------------------------------------------------- drops

    private static ItemStack icon(DropList.Drop d) { return icon(d.id, Items.ENCHANTED_BOOK); }

    private int onCount() {
        int n = 0;
        for (DropList.Drop d : DropList.ALL) if (!PopupConfig.I.disabled.contains(d.id)) n++;
        return n;
    }

    private Map<String, List<DropList.Drop>> groups() {
        String q = query.toLowerCase(Locale.ROOT).trim();
        Map<String, List<DropList.Drop>> m = new LinkedHashMap<>();
        for (String r : RARITIES) for (DropList.Drop d : DropList.ALL)
            if (d.rarity.equals(r) && (d.name.toLowerCase(Locale.ROOT).contains(q) || d.sources.toLowerCase(Locale.ROOT).contains(q))) m.computeIfAbsent(r, k -> new ArrayList<>()).add(d);
        return m;
    }

    private static void set(List<DropList.Drop> drops, boolean on) {
        for (DropList.Drop d : drops) if (on) PopupConfig.I.disabled.remove(d.id); else PopupConfig.I.disabled.add(d.id);
        PopupConfig.save();
    }

    private void drops(float partial) {
        Map<String, List<DropList.Drop>> groups = groups();
        List<DropList.Drop> all = groups.values().stream().flatMap(List::stream).toList();
        int bw = 46, sw = cw - 2 * bw - 8;
        boolean typing = search.isFocused();
        boolean so = ui.area(cx, top, sw, Ui.BUTTON_H, () -> search.setFocused(true), () -> { search.setValue(""); search.setFocused(true); });
        if (so) ui.cursor(CursorTypes.IBEAM);
        Ui.box(ui.g, cx, top, sw, Ui.BUTTON_H, Ui.PANEL, typing ? Ui.GOLD : so ? Ui.FRAME : Ui.LINE);
        search.setX(cx + 6); search.setY(top + 4); search.setWidth(sw - 12);
        search.extractRenderState(ui.g, ui.mx, ui.my, partial);
        if (query.isEmpty()) ui.text(ui.fit("Search a drop or a boss", sw - 16), cx + (typing ? 10 : 6), top + 4, Ui.FAINT);
        ui.button(cx + cw - 2 * bw - 4, top, bw, "All on", false, () -> set(all, true));
        ui.button(cx + cw - bw, top, bw, "All off", false, () -> set(all, false));

        // grid of slots, like an inventory
        int gt = top + Ui.BUTTON_H + 5, gh = bottom - 33 - gt, cols = Math.max(1, (cw - 6) / SLOT), content = 0;
        for (List<DropList.Drop> l : groups.values()) content += 15 + (l.size() + cols - 1) / cols * SLOT + 4;
        scrollTo = Math.max(0, Math.min(scrollTo, content - gh));
        scroll = ui.glide("scroll", (float) scrollTo);
        ui.clip(cx, gt, cw, gh);
        DropList.Drop hovered = null;
        int gy = gt - (int) Math.round(scroll);
        for (Map.Entry<String, List<DropList.Drop>> e : groups.entrySet()) {
            List<DropList.Drop> l = e.getValue();
            int color = 0xFF000000 | l.get(0).color();
            long on = l.stream().filter(d -> !PopupConfig.I.disabled.contains(d.id)).count();
            String name = e.getKey().charAt(0) + e.getKey().substring(1).toLowerCase(Locale.ROOT), count = on + " / " + l.size();
            ui.text(name, cx, gy + 3, color);
            ui.text(count, cx + font.width(name) + 6, gy + 3, Ui.FAINT);
            int lx = cx + font.width(name) + font.width(count) + 14;
            ui.g.fill(lx, gy + 7, cx + cw - 36, gy + 8, 0x6027436E);
            ui.toggle(e.getKey(), cx + cw - 6, gy + 1, on == l.size(), false, () -> set(l, on != l.size()));
            gy += 15;
            for (int i = 0; i < l.size(); i++) {
                int sx = cx + i % cols * SLOT, sy = gy + i / cols * SLOT;
                if (sy + SLOT <= gt || sy >= gt + gh) continue;
                if (slot(l.get(i), sx, sy, color)) hovered = l.get(i);
            }
            gy += (l.size() + cols - 1) / cols * SLOT + 4;
        }
        if (groups.isEmpty()) ui.text("No drop found", cx, gt + 4, Ui.MUTED);
        ui.unclip();
        ui.scrollbar(cx + cw - 3, gt, gh, content, scroll, v -> { scrollTo = v; ui.glideFrom("scroll", (float) v); });
        if (hovered != null) shown = hovered;
        details(hovered);
    }

    private boolean slot(DropList.Drop d, int sx, int sy, int color) {
        boolean on = !PopupConfig.I.disabled.contains(d.id);
        boolean o = ui.area(sx, sy, 20, 20, () -> set(List.of(d), !on), () -> preview(d));
        Ui.box(ui.g, sx, sy, 20, 20, on ? Ui.RAISE : Ui.PANEL, o ? 0xFFFFFFFF : on ? color : 0xFF1B2F50);
        if (on) ui.g.fill(sx + 1, sy + 1, sx + 19, sy + 19, color & 0x2EFFFFFF);
        ui.g.item(icon(d), sx + 2, sy + 2);
        if (!on) ui.g.fill(sx + 1, sy + 1, sx + 19, sy + 19, 0xBE0C1C34);
        return o;
    }

    /** The bar under the grid: everything about the drop under the mouse. */
    private void details(DropList.Drop hovered) {
        int dy = bottom - 28;
        Ui.box(ui.g, cx, dy, cw, 28, Ui.PANEL, Ui.LINE);
        if (hovered == null) {
            ui.text(ui.fit("Click a drop to turn it on or off", cw - 16), cx + 8, dy + 5, Ui.MUTED);
            ui.text(ui.fit("Right-click plays its pop-up", cw - 16), cx + 8, dy + 16, Ui.FAINT);
            return;
        }
        boolean on = !PopupConfig.I.disabled.contains(hovered.id);
        ui.g.item(icon(hovered), cx + 6, dy + 6);
        String state = on ? "On" : "Off";
        int right = cx + cw - 8, room = right - (cx + 28) - Math.max(font.width(hovered.odds), font.width(state)) - 8;
        ui.text(ui.fit(hovered.name, room), cx + 28, dy + 5, 0xFF000000 | hovered.color());
        ui.textRight(hovered.odds, right, dy + 5, Ui.TEXT);
        ui.text(ui.fit(hovered.sources, room), cx + 28, dy + 16, Ui.FAINT);
        ui.textRight(state, right, dy + 16, on ? Ui.GREEN : Ui.MUTED);
    }

    // ---------------------------------------------------------------- forge

    private void forge() {
        PopupConfig c = PopupConfig.I;
        ForgeData d = ForgeData.current;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2), bw = 64;
        rowH = Math.max(20, Math.min(27, (bottom - top - 12) / 6));
        row(ry, "Show the list", "Opens to the right of the forge", 56);
        ui.toggle("forge", r, ry + 7, c.forgeEnabled, true, () -> { c.forgeEnabled = !c.forgeEnabled; PopupConfig.save(); });

        row(ry += rowH, "Tips", "What you could forge next", 56);
        ui.toggle("tips", r, ry + 7, c.forgeTips, true, () -> { c.forgeTips = !c.forgeTips; PopupConfig.save(); });

        double q = ForgeFeature.I.quickForge();
        String percent = (q == Math.rint(q) ? String.valueOf((int) q) : String.valueOf(q)) + "%";
        if (ForgeFeature.I.todo().profile().quickForge >= 0) {
            row(ry += rowH, "Quick Forge", "Read from your Heart of the Mountain", 56);
            ui.textRight(percent, r, ry + 9, q > 0 ? Ui.GREEN : Ui.MUTED);
        } else {
            row(ry += rowH, "Quick Forge", "Open /hotm once to read it", wide);
            ui.slider(r - wide, ry + 7, wide, percent, q / 30, 0.5 / 30, p -> { c.quickForge = Math.round(p * 60) / 2.0; ForgeFeature.I.speed(); }, PopupConfig::save);
        }

        ForgeFeature.I.askMayor();
        Mayor.Result m = Mayor.now;
        row(ry += rowH, "Mayor", m == null ? "Checking..." : m.text(), 72);
        if (m != null) ui.textRight(ui.fit(m.mayor(), 68), r, ry + 9, m.holder() != null ? Ui.GREEN : Ui.MUTED);

        String st = ForgeFeature.I.updateStatus();
        row(ry += rowH, "Recipes", st != null ? st : d.recipes.size() + " recipes from " + (d.date.length() >= 10 ? d.date.substring(0, 10) : "?"), bw);
        ui.button(r - bw, ry + 5, bw, "Update", false, ForgeFeature.I::updateData);

        boolean own = !c.forgeTitles.equals(PopupConfig.defaultForgeTitles());
        row(ry += rowH, "Show menu titles", own ? "Forge menus: " + String.join(", ", c.forgeTitles) : "If the list is missing in a menu", own ? 108 : 56);
        ui.toggle("titles", r, ry + 7, c.forgeDebug, true, () -> { c.forgeDebug = !c.forgeDebug; PopupConfig.save(); });
        if (own) ui.button(r - 104, ry + 5, 48, "Reset", false, () -> { c.forgeTitles = PopupConfig.defaultForgeTitles(); PopupConfig.save(); });

        ui.text(ui.fit("Recipes: NotEnoughUpdates-REPO (MIT License)", cw), cx, bottom - 9, Ui.FAINT);
    }

    // ---------------------------------------------------------------- shards

    private static final String[] RECORD_HELP = {
            "Saves the text of your shard and Hunting menus to a file on your PC, so the planner can be taught to read them.",
            "Nothing is sent anywhere.", "Chests, backpacks and player chat are skipped.", "You can turn it off here."};

    private void shards() {
        PopupConfig c = PopupConfig.I;
        ShardFeature f = ShardFeature.I;
        ShardState.Profile p = f.profile();
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2), bw = 64;
        rowH = Math.max(22, Math.min(27, (bottom - top - 12 - 66) / 6)); // the last row has its explanation below it
        row(ry, "Show the list", "Pick shards to max, see what to hunt and fuse", 56);
        ui.toggle("shardpanel", r, ry + 7, c.shardEnabled, true, () -> { c.shardEnabled = !c.shardEnabled; PopupConfig.save(); });

        int fortune = (int) Math.round(Math.max(0, p.fortune));
        row(ry += rowH, "Hunting Fortune", p.fortuneSeen > 0 ? "Read from your stats " + dev.sadecebar.drills.forge.OwnedItems.ago(p.fortuneSeen) : p.fortune < 0 ? "Open Stats & Equipment to read it" : "Set by hand", wide);
        ui.slider(r - wide, ry + 7, wide, String.valueOf(fortune), Math.min(1, fortune / 300.0), 1 / 300.0, v -> { p.fortune = Math.round(v * 300); p.fortuneSeen = 0; }, f::dirty);

        row(ry += rowH, "Exclude wooden bait", "Slower shard rates without it", 56);
        ui.toggle("bait", r, ry + 7, p.noWoodenBait, true, () -> { p.noWoodenBait = !p.noWoodenBait; f.dirty(); });

        row(ry += rowH, "Exclude Chameleon", "Never use it in fusions", 56);
        ui.toggle("chameleon", r, ry + 7, p.noChameleon, true, () -> { p.noChameleon = !p.noChameleon; f.dirty(); });

        row(ry += rowH, "Kuudra", "Highest tier you do", wide);
        ui.picker(r - wide, ry + 5, wide, p.kuudraTier == 0 ? "None" : "Tier " + p.kuudraTier, () -> { p.kuudraTier = Math.floorMod(p.kuudraTier - 1, 6); f.dirty(); }, () -> { p.kuudraTier = (p.kuudraTier + 1) % 6; f.dirty(); });

        ShardData d = ShardData.current;
        String st = f.updateStatus();
        row(ry += rowH, "Shard data", st != null ? st : d == null ? "Loading..." : d.shards.size() + " shards from " + (d.date.length() >= 10 ? d.date.substring(0, 10) : "?"), bw);
        ui.button(r - bw, ry + 5, bw, "Update", false, f::updateData);

        ui.text("Record menu texts", cx, (ry += rowH) + 4, Ui.TEXT);
        ui.text(ui.fit(c.shardDebug ? f.recorder.status() : "Off, nothing is saved", cw - 64), cx, ry + 14, c.shardDebug && f.recorder.found() ? Ui.GREEN : Ui.FAINT);
        ui.toggle("sharddebug", r, ry + 7, c.shardDebug, true, () -> { c.shardDebug = !c.shardDebug; PopupConfig.save(); });
        int room = (bottom - 12 - (ry + 27)) / 10;
        List<net.minecraft.util.FormattedCharSequence> about = List.of();
        for (int n = RECORD_HELP.length; n > 0; n--) { // whole sentences only, as many as there is room for
            about = font.split(Component.literal(String.join(" ", java.util.Arrays.copyOf(RECORD_HELP, n))), cw);
            if (about.size() <= room) break;
        }
        if (about.size() > room) about = font.split(Component.literal("Saves the text of your shard menus on your PC. Nothing is sent anywhere."), cw);
        for (int i = 0; i < Math.min(room, about.size()); i++) ui.g.text(font, about.get(i), cx, ry + 27 + i * 10, Ui.MUTED, false);

        ui.text(ui.fit("Data: SkyShards, NotEnoughUpdates-REPO (MIT)", cw), cx, bottom - 9, Ui.FAINT);
    }

    // ---------------------------------------------------------------- accessories

    private static ItemStack accessoryIcon() {
        dev.sadecebar.drills.acc.AccData d = dev.sadecebar.drills.acc.AccData.current;
        return d == null ? SkyblockItems.plain(Items.BUNDLE) : SkyblockItems.stack(d.items, "SPEED_ARTIFACT");
    }

    private void accessories() {
        PopupConfig c = PopupConfig.I;
        dev.sadecebar.drills.acc.AccFeature f = dev.sadecebar.drills.acc.AccFeature.I;
        dev.sadecebar.drills.acc.AccBag b = f.profile().bag;
        int r = cx + cw, ry = top, bw = 64;
        rowH = Math.max(20, Math.min(27, (bottom - top - 12) / 6));
        row(ry, "Show the list", "What is missing, what you can upgrade and improve", 56);
        ui.toggle("accpanel", r, ry + 7, c.accessoryEnabled, true, () -> { c.accessoryEnabled = !c.accessoryEnabled; PopupConfig.save(); });

        row(ry += rowH, "Letters in the bag", "R: Recombobulator missing, E: Enrichment missing", 56);
        ui.toggle("accdots", r, ry + 7, c.accessoryDots, true, () -> { c.accessoryDots = !c.accessoryDots; PopupConfig.save(); });

        row(ry += rowH, "Tell me when I can craft or buy one", "In the chat, also when a special NPC is back", 56);
        ui.toggle("accready", r, ry + 7, c.accessoryReady, true, () -> { c.accessoryReady = !c.accessoryReady; PopupConfig.save(); });

        row(ry += rowH, "Your bag", b.pages == 0 ? "Open your Accessory Bag to read it" : b.complete ? b.own.size() + " of " + (b.own.size() + b.gone.size()) + " owned, " + b.power + " Accessory Power" : "Pages read: " + b.read.size() + "/" + b.pages, 0);

        dev.sadecebar.drills.acc.AccData d = dev.sadecebar.drills.acc.AccData.current;
        String st = f.updateStatus();
        row(ry += rowH, "Accessory data", st != null ? st : d == null ? "Loading..." : d.all.size() + " accessories from " + (d.date.length() >= 10 ? d.date.substring(0, 10) : "?"), bw);
        ui.button(r - bw, ry + 5, bw, "Update", false, f::updateData);

        row(ry += rowH, "Record the bag", c.accessoryLog ? f.logged() : "Off, nothing is saved", 56);
        ui.toggle("acclog", r, ry + 7, c.accessoryLog, true, () -> { c.accessoryLog = !c.accessoryLog; PopupConfig.save(); });

        ui.text(ui.fit("Data: NotEnoughUpdates-REPO (MIT)", cw), cx, bottom - 9, Ui.FAINT);
    }

    // ---------------------------------------------------------------- cutscenes: crystal nucleus

    /** The Quick Claw cutscene knows how the pets of the player look. */
    private final boolean petsSeen = java.nio.file.Files.exists(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("sadecebar-nucleus-pets.json"));

    private void nucleus() {
        dev.sadecebar.drills.nucleus.NucleusFeature.soon(0);
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        Runnable save = dev.sadecebar.drills.nucleus.NucleusConfig::save;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2);
        rowH = Math.max(20, Math.min(27, (bottom - top - 2) / 8));
        row(ry, "Show the drops", "Real models when a run ends", 56);
        ui.toggle("nucleus", r, ry + 7, c.popup, true, () -> { c.popup = !c.popup; save.run(); });

        for (var s : dev.sadecebar.drills.nucleus.Special.NUCLEUS) {
            row(ry += rowH, s.title + " cutscene", !c.wants(s) ? "Only the drops" : s == dev.sadecebar.drills.nucleus.Special.QUICK_CLAW && !petsSeen ? "Open /pets once to show your pet" : "Plays after the drops", 104);
            ui.button(r - 104, ry + 5, 44, "Test", false, () -> test(s));
            ui.toggle("scene " + s, r, ry + 7, c.wants(s), true, () -> { c.want(s, !c.wants(s)); save.run(); });
        }
        row(ry += rowH, "Profit", "What the run is worth, under the drops", 44);
        ui.toggle("nucleusProfit", r, ry + 7, c.nucleusProfit, true, () -> { c.nucleusProfit = !c.nucleusProfit; save.run(); });

        time(ry += rowH, wide, "How long the drops stay");
        later(ry += rowH, "Chat shows them after the drops");

        row(ry += rowH, "Test the drops", "An example run", wide);
        ui.button(r - wide, ry + 5, wide, "Test", true, () -> {
            if (minecraft.level == null) { dev.sadecebar.drills.nucleus.NucleusFeature.sound(); return; }
            previewUntil = System.currentTimeMillis() + (long) (c.seconds * 1000) + 100;
            dev.sadecebar.drills.nucleus.NucleusFeature.test();
        });
    }

    /** The drops of a run and those of a dragon stay equally long. */
    private void time(int ry, int wide, String help) {
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        row(ry, "Time", help, wide);
        ui.slider(cx + cw - wide, ry + 7, wide, String.format(Locale.ROOT, "%.1f s", c.seconds), (c.seconds - 3) / 3, 0.5 / 3, p -> c.seconds = 3 + Math.round(p * 6) / 2.0, dev.sadecebar.drills.nucleus.NucleusConfig::save);
    }

    /** One switch for a run and a corpse. */
    private void later(int ry, String help) {
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        row(ry, "Loot lines later", help, 56);
        ui.toggle("lootchat", cx + cw, ry + 7, c.surprise, true, () -> { c.surprise = !c.surprise; dev.sadecebar.drills.nucleus.NucleusConfig.save(); });
    }

    // ---------------------------------------------------------------- tracker

    private long sure; // until then the question stands there
    private void tracker() {
        var c = dev.sadecebar.drills.track.TrackData.I;
        var f = dev.sadecebar.drills.track.TrackFeature.I;
        Runnable save = () -> f.changed(20);
        int r = cx + cw, ry = top, wide = Math.min(150, cw / 2);
        rowH = Math.max(20, Math.min(27, (bottom - top - 2) / 8));
        row(ry, "Show the tracker", "In the tunnels and mineshafts", 56);
        ui.toggle("tracker", r, ry + 7, c.enabled, true, () -> { c.enabled = !c.enabled; save.run(); });

        row(ry += rowH, "Style", c.window ? "On a see-through background" : "Only text", wide);
        ui.choice(r - wide, ry + 5, wide, new String[]{"Text", "Window"}, c.window ? 1 : 0, i -> { c.window = i == 1; save.run(); });

        row(ry += rowH, "Show", "Or click it in your inventory", wide);
        ui.choice(r - wide, ry + 5, wide, new String[]{"Session", "Total"}, c.showTotal ? 1 : 0, i -> f.show(i == 1));

        row(ry += rowH, "Items in the list", "The rest becomes one line", wide);
        ui.slider(r - wide, ry + 7, wide, c.rows + " items", (c.rows - 3) / 12.0, 1 / 12.0, p -> c.rows = 3 + (int) Math.round(p * 12), save);

        row(ry += rowH, "Prices", c.prices == 2 ? "What an NPC pays" : c.prices == 1 ? "Bazaar, sell offer" : "Bazaar, sell instantly", wide);
        ui.choice(r - wide, ry + 5, wide, wide < 150 ? new String[]{"Bz", "Offer", "NPC"} : new String[]{"Bz sell", "Bz offer", "NPC sell"}, c.prices, i -> { c.prices = i; save.run(); });

        row(ry += rowH, "Stop when AFK", "The time stops after this", wide);
        ui.slider(r - wide, ry + 7, wide, c.afk + " s", (c.afk - 10) / 110.0, 10 / 110.0, p -> c.afk = 10 + (int) Math.round(p * 11) * 10, save);

        boolean own = c.atX >= 0 || c.size != 1;
        row(ry += rowH, "Place and size", (c.atX >= 0 ? "Your own place, " : "The usual place, ") + Math.round(c.size * 100) + "%", own ? wide : wide / 2 + 2);
        if (own) ui.button(r - wide, ry + 5, wide / 2 - 2, "Reset", false, () -> { c.atX = c.atY = -1; c.size = 1; save.run(); });
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Change", false, () -> { if (minecraft.level != null) minecraft.gui.setScreen(new dev.sadecebar.drills.track.TrackPlace(this)); });

        long now = System.currentTimeMillis();
        boolean asked = now < sure;
        int bw = wide / 2 + 16; // the No stands where the first click was, so a click too many does nothing
        java.util.function.BooleanSupplier late = () -> sure - System.currentTimeMillis() <= 9_500; // a double click is still the first one
        row(ry += rowH, asked ? "Are you sure?" : "Start again from zero", asked ? "Session and total will be gone" : "Session and total", asked ? wide : bw + 4);
        if (asked) ui.button(r - wide, ry + 5, wide - bw - 4, "Yes", false, () -> { if (late.getAsBoolean()) { sure = 0; f.resetTotal(); } });
        ui.button(r - bw, ry + 5, bw, asked ? "No" : "Reset all", false, () -> { if (System.currentTimeMillis() >= sure) sure = System.currentTimeMillis() + 10_000; else if (late.getAsBoolean()) sure = 0; });

        if (bottom - (ry + rowH) >= 10) ui.text(ui.fit("Needs the [Sacks] messages in your chat", cw), cx, bottom - 8, Ui.FAINT);
    }

    // ---------------------------------------------------------------- cutscenes: the same for all

    private void scenes() {
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        Runnable save = dev.sadecebar.drills.nucleus.NucleusConfig::save;
        int r = cx + cw, ry = top, wide = Math.min(150, cw / 2);
        rowH = Math.max(19, Math.min(27, (bottom - top) / 8));
        row(ry, "Shape", c.layout == 0 ? "Loose, above the crosshair" : "In rows, at the right side", wide);
        ui.choice(r - wide, ry + 5, wide, new String[]{"Group", "Side"}, c.layout == 0 ? 0 : 1, i -> { c.layout = i; c.atX = c.atY = -1; save.run(); });

        boolean own = c.atX >= 0 || c.size != 1;
        row(ry += rowH, "Place and size", (c.atX >= 0 ? "Your own place, " : "The usual place, ") + Math.round(c.size * 100) + "%", own ? wide : wide / 2 + 2);
        if (own) ui.button(r - wide, ry + 5, wide / 2 - 2, "Reset", false, () -> { c.atX = c.atY = -1; c.size = 1; save.run(); });
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Change", false, () -> { if (minecraft.level != null) minecraft.gui.setScreen(new dev.sadecebar.drills.nucleus.LootPlace(this)); });

        Runnable hear = () -> { save.run(); dev.sadecebar.drills.nucleus.NucleusFeature.sound(); };
        int sounds = dev.sadecebar.drills.nucleus.NucleusSound.count();
        row(ry += rowH, "Drop sound", dev.sadecebar.drills.nucleus.NucleusSound.help(), wide);
        ui.picker(r - wide, ry + 5, wide, dev.sadecebar.drills.nucleus.NucleusSound.name(), () -> { c.dropSound = Math.floorMod(c.dropSound - 1, sounds); hear.run(); }, () -> { c.dropSound = Math.floorMod(c.dropSound + 1, sounds); hear.run(); });

        row(ry += rowH, "Drop volume", "Let go to hear it", wide);
        ui.slider(r - wide, ry + 7, wide, c.dropVolume == 0 ? "Off" : c.dropVolume + " / 10", c.dropVolume / 10.0, 0.1, p -> c.dropVolume = (int) Math.round(p * 10), hear);

        row(ry += rowH, "Cutscene volume", "Only for the cutscenes", wide);
        ui.slider(r - wide, ry + 7, wide, c.volume == 0 ? "Off" : c.volume + " / 10", c.volume / 10.0, 0.1, p -> c.volume = (int) Math.round(p * 10), save);

        row(ry += rowH, "Cutscene quality", c.quality == 1 ? "Low when your PC needs it" : c.quality == 0 ? "Less glow, faster" : "Always the best picture", wide);
        ui.choice(r - wide, ry + 5, wide, new String[]{"Auto", "High", "Low"}, c.quality == 1 ? 0 : c.quality == 0 ? 2 : 1, i -> { c.quality = i == 0 ? 1 : i == 1 ? 2 : 0; save.run(); });

        row(ry += rowH, "Less flashing", "Cutscenes have fast light changes", 56);
        ui.toggle("calm", r, ry + 7, c.calm, true, () -> { c.calm = !c.calm; save.run(); });

        row(ry += rowH, "Skip key", "Any key shows the skip button", wide);
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Change", false, () -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(this, minecraft.options)));
        ui.textRight(ui.fit(dev.sadecebar.drills.nucleus.NucleusFeature.skipKey().getString(), wide / 2 - 8), r - wide / 2 - 6, ry + 9, Ui.TEXT);
    }

    // ---------------------------------------------------------------- cutscenes: dragon

    private void dragon() {
        dev.sadecebar.drills.nucleus.NucleusFeature.soon(1);
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        Runnable save = dev.sadecebar.drills.nucleus.NucleusConfig::save;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2);
        rowH = Math.max(20, Math.min(27, (bottom - top - 12) / 7));
        boolean later = dev.sadecebar.drills.nucleus.NucleusFeature.dragonsLater(); // this version only records real dragons
        row(ry, "Show the drops", later ? "Real dragons: after your recording" : "Real models when a dragon dies", 56);
        ui.toggle("dragondrops", r, ry + 7, c.dragonDrops, true, () -> { c.dragonDrops = !c.dragonDrops; save.run(); });

        row(ry += rowH, "Dragon pet cutscene", c.dragon ? "The end shows: Epic or Legendary?" : "Only the drops", 56);
        ui.toggle("dragonpet", r, ry + 7, c.dragon, true, () -> { c.dragon = !c.dragon; save.run(); });

        row(ry += rowH, "Test the cutscene", "Two endings", wide);
        ui.button(r - wide, ry + 5, wide / 2 - 2, "Epic", false, () -> test(dev.sadecebar.drills.nucleus.Special.DRAGON_EPIC));
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Legendary", false, () -> test(dev.sadecebar.drills.nucleus.Special.DRAGON_LEGENDARY));

        row(ry += rowH, "Light beams", "Over loot you have not picked up", 56);
        ui.toggle("dragonbeams", r, ry + 7, c.dragonBeams, true, () -> { c.dragonBeams = !c.dragonBeams; save.run(); });

        int pets = dev.sadecebar.drills.nucleus.DragonHall.pets().size();
        row(ry += rowH, "Hall of Fame", pets == 0 ? "No dragon pet yet" : pets == 1 ? "1 dragon pet" : pets + " dragon pets", wide / 2 + 2);
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Open", false, () -> open(HALL));

        time(ry += rowH, wide, "Same as Nucleus");

        row(ry += rowH, "Test the drops", "An example dragon", wide);
        ui.button(r - wide, ry + 5, wide, "Test", true, () -> {
            if (minecraft.level == null) return;
            previewUntil = System.currentTimeMillis() + (long) (c.seconds * 1000) + 100;
            dev.sadecebar.drills.nucleus.NucleusFeature.testDragon();
        });

        if (bottom - (ry + rowH) >= 10) ui.text(ui.fit(later ? "Record 3 dragons first: " + dev.sadecebar.drills.nucleus.NucleusFeature.dragonsRecorded() : "Stay near the loot so the mod can see it", cw), cx, bottom - 8, Ui.FAINT);
    }

    // ---------------------------------------------------------------- cutscenes: frozen corpses

    private void corpse() {
        dev.sadecebar.drills.nucleus.NucleusFeature.soon(2);
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        Runnable save = dev.sadecebar.drills.nucleus.NucleusConfig::save;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2);
        rowH = Math.max(20, Math.min(27, (bottom - top - 2) / 8));
        row(ry, "Show the loot", c.corpseRoll ? "It rolls, good loot is a \"???\"" : "The plain list, at once", 104);
        ui.button(r - 104, ry + 5, 44, c.corpseRoll ? "Rolls" : "Plain", false, () -> { c.corpseRoll = !c.corpseRoll; save.run(); });
        ui.toggle("corpse", r, ry + 7, c.corpse, true, () -> { c.corpse = !c.corpse; save.run(); });

        row(ry += rowH, "Shattered Locket cutscene", c.locket ? "Comes out of the \"???\"" : "Only the loot", 104);
        ui.button(r - 104, ry + 5, 44, "Test", false, () -> testCorpse(0));
        ui.toggle("locket", r, ry + 7, c.locket, true, () -> { c.locket = !c.locket; save.run(); });

        row(ry += rowH, "Frostbitten Dye cutscene", c.frost ? "Comes out of the \"???\"" : "Only the loot", 104);
        ui.button(r - 104, ry + 5, 44, "Test", false, () -> testCorpse(-1));
        ui.toggle("frost", r, ry + 7, c.frost, true, () -> { c.frost = !c.frost; save.run(); });

        row(ry += rowH, "Profit", "What it is worth, under the loot", 44);
        ui.toggle("corpseProfit", r, ry + 7, c.corpseProfit, true, () -> { c.corpseProfit = !c.corpseProfit; save.run(); });

        row(ry += rowH, "Time", "How long the loot stays", wide);
        ui.slider(r - wide, ry + 7, wide, String.format(Locale.ROOT, "%.1f s", c.corpseSeconds), (c.corpseSeconds - 2) / 4, 0.5 / 4, p -> c.corpseSeconds = 2 + Math.round(p * 8) / 2.0, save);
        later(ry += rowH, "Chat shows them after the loot");

        row(ry += rowH, "Test the loot", "With example lines in the chat", wide);
        ui.button(r - wide, ry + 5, wide / 2 - 2, "One", true, () -> testCorpse(1));
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Two fast", false, () -> testCorpse(2));

        ry += rowH;
        ui.text("Recorder", cx, ry + 4, Ui.TEXT);
        ui.text(ui.fit(c.recorder ? dev.sadecebar.drills.nucleus.NucleusFeature.corpsesRecorded() : "Off, nothing is saved", cw - 64), cx, ry + 14, c.recorder && dev.sadecebar.drills.nucleus.NucleusFeature.corpsesFound() ? Ui.GREEN : Ui.FAINT);
        ui.toggle("recorder", r, ry + 7, c.recorder, true, () -> { c.recorder = !c.recorder; save.run(); });

        if (bottom - (ry + rowH) >= 10) ui.text(ui.fit("It stays on this PC. Used to build the cutscenes.", cw), cx, bottom - 8, Ui.FAINT);
    }
    // ---------------------------------------------------------------- cutscenes: the scatha pet

    private void scatha() {
        dev.sadecebar.drills.nucleus.NucleusFeature.soon(0);
        var c = dev.sadecebar.drills.nucleus.NucleusConfig.I;
        Runnable save = dev.sadecebar.drills.nucleus.NucleusConfig::save;
        int r = cx + cw, ry = top, wide = Math.min(136, cw / 2);
        rowH = Math.max(20, Math.min(27, (bottom - top - 12) / 7));
        row(ry, "Show the Scatha pet", c.scatha ? "Right when it drops" : "Nothing, only the chat", 56);
        ui.toggle("scatha", r, ry + 7, c.scatha, true, () -> { c.scatha = !c.scatha; save.run(); });

        row(ry += rowH, "Cutscene", c.scathaScene ? "Starts with your last hit, then its card" : "Only its card", 56);
        ui.toggle("scathaScene", r, ry + 7, c.scathaScene, c.scatha, () -> { c.scathaScene = !c.scathaScene; save.run(); });

        row(ry += rowH, "Camera shake", "The same for all cutscenes", wide);
        ui.slider(r - wide, ry + 7, wide, c.shake == 0 ? "Off" : c.shake + " / 10", c.shake / 10.0, 0.1, p -> c.shake = (int) Math.round(p * 10), save);

        later(ry += rowH, "Nothing tells it before");

        int pets = dev.sadecebar.drills.nucleus.ScathaHall.pets().size();
        row(ry += rowH, "Hall of Fame", pets == 0 ? "No Scatha pet yet" : pets == 1 ? "1 Scatha pet" : pets + " Scatha pets", wide / 2 + 2);
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Open", false, () -> open(SCATHA_HALL));

        row(ry += rowH, "Test it", "An example drop", wide);
        ui.button(r - wide, ry + 5, wide / 2 - 2, "Cutscene", true, () -> away(() -> dev.sadecebar.drills.nucleus.NucleusFeature.testScatha(true)));
        ui.button(r - wide / 2 + 2, ry + 5, wide / 2 - 2, "Card", false, () -> away(() -> dev.sadecebar.drills.nucleus.NucleusFeature.testScatha(false)));

        if (bottom - (ry + rowH) >= 10) ui.text(ui.fit("Nothing stops it, only holding the skip key", cw), cx, bottom - 8, Ui.FAINT);
    }
    /** The menu gets out of the way. */
    private void away(Runnable then) {
        if (minecraft.level == null) return;
        PopupConfig.save();
        minecraft.gui.setScreen(null);
        then.run();
    }

    /** The Scatha pets the player got, newest first, each with a button that plays its cutscene again. */
    private void scathaHall() {
        dev.sadecebar.drills.nucleus.NucleusFeature.soon(0);
        var pets = dev.sadecebar.drills.nucleus.ScathaHall.pets();
        ui.text(pets.isEmpty() ? "" : ui.fit(pets.size() == 1 ? "1 Scatha pet" : pets.size() + " Scatha pets", cw - 60), cx, top + 4, Ui.TEXT);
        ui.button(cx + cw - 52, top, 52, "Back", false, () -> open(SCATHA));
        int ry = top + Ui.BUTTON_H + 6, high = 30, room = Math.max(1, (bottom - 10 - ry) / high);
        if (pets.isEmpty()) { ui.text(ui.fit("No Scatha pet yet. It will stand here.", cw), cx, ry + 6, Ui.MUTED); return; }
        for (int i = 0; i < Math.min(room, pets.size()); i++, ry += high) {
            var p = pets.get(i);
            ui.g.fill(cx, ry, cx + cw, ry + high - 3, Ui.RAISE);
            ui.g.fill(cx, ry, cx + 2, ry + high - 3, 0xFFC9CCF2);
            ui.g.item(dev.sadecebar.drills.nucleus.Loot.stack("SCATHA;0"), cx + 8, ry + 5);
            ui.button(cx + cw - 58, ry + 5, 52, "Replay", false, () -> away(() -> dev.sadecebar.drills.nucleus.NucleusFeature.replayScatha(p)));
            String day = String.valueOf(p.date()), facts = (p.kills() > 0 ? String.format(Locale.ROOT, "%,d", p.kills()) + (p.kills() == 1 ? " Scatha" : " Scathas") : "") + (p.kills() > 0 && p.magic() != null ? ", " : "") + (p.magic() != null ? "+" + p.magic() + " Magic Find" : "");
            int right = cx + cw - 64;
            ui.textRight(day, right, ry + 5, Ui.MUTED);
            ui.text(ui.fit("Scatha Pet", right - cx - 36 - font.width(day)), cx + 30, ry + 5, Ui.TEXT);
            ui.text(ui.fit(facts, right - cx - 30), cx + 30, ry + 15, Ui.MUTED);
        }
        if (pets.size() > room) ui.text(ui.fit("and " + (pets.size() - room) + " more", cw), cx, bottom - 8, Ui.FAINT);
    }

    /** The menu gets out of the way, so the loot and the chat can be seen. 0 = the locket, -1 = the dye */
    private void testCorpse(int many) {
        if (minecraft.level == null) return;
        PopupConfig.save();
        minecraft.gui.setScreen(null);
        if (many == 0) dev.sadecebar.drills.nucleus.NucleusFeature.testLocket(); else if (many < 0) dev.sadecebar.drills.nucleus.NucleusFeature.testDye(); else dev.sadecebar.drills.nucleus.NucleusFeature.testCorpse(many);
    }

    /** The dragon pets the player got, newest first. */
    private void hall() {
        int since = dev.sadecebar.drills.nucleus.DragonHall.since();
        var pets = dev.sadecebar.drills.nucleus.DragonHall.pets();
        ui.text(since < 0 ? "" : ui.fit(since == 1 ? "1 dragon since the last pet" : since + " dragons since " + (pets.isEmpty() ? "you started" : "the last pet"), cw - 60), cx, top + 4, Ui.TEXT);
        ui.button(cx + cw - 52, top, 52, "Back", false, () -> open(DRAGON));
        int ry = top + Ui.BUTTON_H + 6, high = 30, room = Math.max(1, (bottom - 10 - ry) / high);
        if (pets.isEmpty()) { ui.text(ui.fit("No dragon pet yet. It will stand here.", cw), cx, ry + 6, Ui.MUTED); return; }
        for (int i = 0; i < Math.min(room, pets.size()); i++, ry += high) {
            var p = pets.get(i);
            ui.g.fill(cx, ry, cx + cw, ry + high - 3, Ui.RAISE);
            ui.g.fill(cx, ry, cx + 2, ry + high - 3, p.legendary() ? 0xFFFFAA00 : 0xFFAA00AA);
            ui.g.item(dev.sadecebar.drills.nucleus.Loot.stack(p.legendary() ? "ENDER_DRAGON;4" : "ENDER_DRAGON;3"), cx + 8, ry + 5);
            String day = String.valueOf(p.date()), after = p.after() + (p.after() == 1 ? " dragon" : " dragons");
            ui.textRight(day, cx + cw - 6, ry + 5, Ui.MUTED); ui.textRight(after, cx + cw - 6, ry + 15, Ui.FAINT);
            int free = cw - 36 - Math.max(font.width(day), font.width(after)) - 10;
            ui.text(ui.fit(p.legendary() ? "Legendary Ender Dragon" : "Epic Ender Dragon", free), cx + 30, ry + 5, p.legendary() ? 0xFFFFAA00 : 0xFFD070E8);
            String from = p.dragon() == null || p.dragon().isEmpty() ? "" : p.dragon().charAt(0) + p.dragon().substring(1).toLowerCase(Locale.ROOT) + " Dragon";
            ui.text(ui.fit(from + (p.eyes() > 0 ? ", " + p.eyes() + (p.eyes() == 1 ? " eye" : " eyes") : "") + (p.position() > 0 ? ", damage #" + p.position() : ""), free), cx + 30, ry + 15, Ui.MUTED);
        }
        if (pets.size() > room) ui.text(ui.fit("and " + (pets.size() - room) + " more", cw), cx, bottom - 8, Ui.FAINT);
    }

    /** Nothing plays over a menu, so this one closes and comes back afterwards. */
    private void test(dev.sadecebar.drills.nucleus.Special s) {
        if (minecraft.level == null) return;
        PopupConfig.save();
        minecraft.gui.setScreen(null);
        dev.sadecebar.drills.nucleus.NucleusFeature.test(() -> { Minecraft mc = Minecraft.getInstance(); if (mc.gui.screen() == null && mc.level != null && InSkyblock.now()) mc.gui.setScreen(new HubScreen(parent)); }, s);
    }

    // ---------------------------------------------------------------- what's new

    private void news() {
        List<ChangeLog.Version> all = ChangeLog.all();
        if (all.isEmpty()) { ui.text("No change log found", cx, top + 4, Ui.MUTED); return; }
        int room = cw - 10 - 8, gh = bottom - top, content = -8;
        List<List<String>> lines = new ArrayList<>(); // a change that is too long goes on in the next line, which starts with a space
        for (ChangeLog.Version v : all) {
            List<String> l = new ArrayList<>();
            for (String c : v.changes()) {
                boolean more = false;
                for (var part : font.getSplitter().splitLines(c, room, Style.EMPTY)) { l.add((more ? " " : "") + part.getString().trim()); more = true; }
            }
            lines.add(l);
            content += 16 + l.size() * 11 + 8;
        }
        newsTo = Math.max(0, Math.min(newsTo, content - gh));
        float at = ui.glide("news", (float) newsTo);
        ui.clip(cx, top, cw, gh);
        int ny = top - Math.round(at), right = cx + cw - 10;
        for (int i = 0; i < all.size(); i++) {
            ChangeLog.Version v = all.get(i);
            int lx = cx + font.width(v.name()) + 6;
            ui.text(v.name(), cx, ny + 3, Ui.GOLD);
            if (v.name().equals(VERSION)) { ui.text("installed", lx, ny + 3, Ui.FAINT); lx += font.width("installed") + 6; }
            ui.textRight(v.date(), right, ny + 3, Ui.FAINT);
            ui.g.fill(lx + 2, ny + 7, right - (v.date().isEmpty() ? 0 : font.width(v.date()) + 8), ny + 8, 0x6027436E);
            ny += 16;
            for (String l : lines.get(i)) {
                boolean more = l.startsWith(" ");
                if (!more) ui.g.fill(cx + 1, ny + 3, cx + 3, ny + 5, Ui.EDGE);
                ui.text(more ? l.substring(1) : l, cx + 8, ny, Ui.TEXT);
                ny += 11;
            }
            ny += 8;
        }
        ui.unclip();
        ui.scrollbar(cx + cw - 3, top, gh, content, at, v -> { newsTo = v; ui.glideFrom("news", (float) v); });
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (previewing()) { previewUntil = 0; return true; }
        search.setFocused(false);
        return ui.press(e.x(), e.y(), e.button()) || super.mouseClicked(e, dbl);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { return ui.drag(e.x(), e.y()) || super.mouseDragged(e, dx, dy); }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) { return ui.release() || super.mouseReleased(e); }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (ui.wheel(mx, my, sy)) return true;
        if (tab == DROPS) scrollTo -= sy * SLOT * 2;
        if (tab == NEWS) newsTo -= sy * 33;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (previewing()) { previewUntil = 0; return true; }
        if (tab == DROPS && search.isFocused()) {
            if (e.isEscape()) { search.setFocused(false); return true; }
            if (e.key() != 258) { search.keyPressed(e); return true; }
        }
        if (e.key() == 258) { step(e.hasShiftDown() ? -1 : 1); Ui.click(); return true; } // Tab
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (tab != DROPS || previewing()) return super.charTyped(e);
        search.setFocused(true); // just start typing to search
        return search.charTyped(e);
    }

    @Override
    public void onClose() { PopupConfig.save(); Minecraft.getInstance().gui.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
