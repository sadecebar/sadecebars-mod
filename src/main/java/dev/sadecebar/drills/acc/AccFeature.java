package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.acc.AccBag.Cell;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.forge.ForgeState;
import dev.sadecebar.drills.forge.OwnedItems;
import dev.sadecebar.drills.forge.RepoImport;
import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.forge.SkyblockProfile;
import dev.sadecebar.drills.nucleus.NucleusFeature;
import dev.sadecebar.drills.popup.InSkyblock;
import dev.sadecebar.drills.popup.PopupConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** The helper beside the Accessory Bag: what is missing, what has a higher tier, what can be improved. Display only: no clicks, no commands, no packets. */
public final class AccFeature {
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir();
    private static final Path STATE_FILE = CONFIG.resolve("sadecebar-accessories.json"), DATA_FILE = CONFIG.resolve("sadecebar-accessory-data.json");
    public static final AccFeature I = new AccFeature(); // after the paths, it needs them
    /** Files, downloads and all calculations happen here, never on the game thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "sadecebar-accessories"); t.setDaemon(true); return t; });
    private final AccLog log = new AccLog(worker);
    private final AccReady ready = new AccReady();

    private AccState state = new AccState();
    private AccPanel panel;
    private AccPlan plan;
    private String planFor;
    private boolean planning, broken;
    private int ticks, dirtyFor = -1, still;
    private long last;
    /** Place in the open menu -> the line it shows. */
    private Map<Integer, String> places = Map.of();
    private int version;
    private volatile boolean updating;
    private volatile String status;
    /** The world the player is in, and for how many seconds. */
    private Object world;
    private int inWorld;
    private long statusUntil;
    /** Whose currencies were read last, and for how many seconds nothing is read: right after a switch the old numbers are still there. */
    private AccState.Profile moneyOf;
    private int moneyWait;

    private AccFeature() {}

    public void init() {
        state = AccState.load(STATE_FILE);
        worker.execute(() -> AccData.load(DATA_FILE));
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof AbstractContainerScreen<?> s)) return;
            last = 0; places = Map.of();
            if (panel == null) panel = new AccPanel(this);
            panel.attach(s, () -> here(s), e -> false, (what, t) -> fail(t));
        });
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> { if (!overlay) hear(msg); });
        ClientReceiveMessageEvents.GAME_CANCELED.register((msg, overlay) -> { if (!overlay) hear(msg); }); // hidden by another mod, still true
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> stop());
    }

    private void fail(Throwable t) { if (broken) return; broken = true; System.err.println("[sadecebar_drills] accessory problem: " + t); t.printStackTrace(); }

    static String title(Screen s) { return ForgeData.strip(s.getTitle().getString()).trim(); }
    /** Only the bag itself, not the other menus with accessories. */
    private boolean here(Screen s) { return !broken && PopupConfig.I.accessoryEnabled && InSkyblock.now() && AccLog.page(title(s)) != null; }

    public AccState.Profile profile() { return state.profile(SkyblockProfile.key(Minecraft.getInstance())); }
    public AccPlan plan() { return plan; }
    public AccPanel panel() { return panel; }
    Map<Integer, String> places() { return places; }
    /** How many pages are in the log, for the menu of the mod. */
    public String logged() { return log.pagesOf() == 0 ? "Open your bag to record it" : log.isFull() ? "The file is full" : log.read().size() + " of " + log.pagesOf() + " pages recorded"; }

    public void tick(Minecraft mc) {
        try {
            if (dirtyFor >= 0 && --dirtyFor < 0) save();
            ticks++;
            if (broken || mc.player == null || mc.level == null) return;
            if (ticks % 20 == 0) announce(mc);
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !InSkyblock.now()) return;
            String title = title(s);
            if (PopupConfig.I.accessoryLog && AccLog.isMenu(title)) log.look(mc, s, title);
            if (PopupConfig.I.accessoryEnabled && AccLevels.isMenu(title)) {
                if (settled(mc, s, 0) && profile().levels.look(title, cells(mc, s))) dirty();
                return;
            }
            if (PopupConfig.I.accessoryEnabled && ticks % 10 == 0) money(mc, s, title);
            if (!here(s)) return;
            look(mc, s, AccLog.page(title));
            if (ticks % 5 == 0) think();
        } catch (Throwable t) { fail(t); }
    }

    // ---------------------------------------------------------------- reading

    /** The server sends the items one after the other, so a page counts when nothing changed for a moment. True once for every look of it. */
    private boolean settled(Minecraft mc, AbstractContainerScreen<?> s, int more) {
        long hash = (title(s).hashCode() * 31L + more) * 31 + SkyblockProfile.name().hashCode();
        for (Slot sl : s.getMenu().slots) if (sl.container != mc.player.getInventory() && sl.hasItem()) hash = (hash * 31 + sl.index) * 31 + ItemStack.hashItemAndComponents(sl.getItem());
        still = hash == last ? still + 1 : 0;
        last = hash;
        return still == 3;
    }

    private static List<Cell> cells(Minecraft mc, AbstractContainerScreen<?> s) {
        List<Cell> cells = new ArrayList<>();
        for (Slot sl : s.getMenu().slots) {
            if (sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
            Cell c = cell(sl.index, sl.getItem());
            if (!c.name().isEmpty()) cells.add(c); // no pane
        }
        return cells;
    }

    private void look(Minecraft mc, AbstractContainerScreen<?> s, int[] page) {
        AccData d = AccData.current;
        if (d == null || !settled(mc, s, System.identityHashCode(d))) return;
        List<Cell> cells = cells(mc, s);
        Map<Integer, String> at = new HashMap<>();
        for (Cell c : cells) if (!c.id().isEmpty() || c.item().equals("gray_dye")) at.put(c.slot(), AccBag.line(d, c.id(), c.name()));
        places = at;
        if (profile().bag.look(d, page[0], page[1], cells)) dirty();
    }

    /** The chat says it when a collection, a slayer or the mountain reaches a new level. */
    private void hear(Component msg) {
        try {
            if (broken || !PopupConfig.I.accessoryEnabled || !InSkyblock.now()) return;
            if (ForgeData.strip(msg.getString()).trim().startsWith("GRAND FEAST! The event has started!")) { long end = AccShops.feastEnd(AccShops.now()); if (state.feast != end) { state.feast = end; dirty(); } }
            for (String l : ForgeData.strip(msg.getString()).split("\n")) if (AccLevels.maybe(l) && profile().levels.hear(l)) dirty();
        } catch (Throwable t) { fail(t); }
    }

    /** Beside the screen and in the player list: the date and the currencies. Once per second. */
    private void money(Minecraft mc) {
        if (SkyblockProfile.name().equals(SkyblockProfile.UNKNOWN)) return;
        AccState.Profile p = profile();
        if (moneyOf != p) { moneyWait = moneyOf == null ? 0 : 10; moneyOf = p; }
        if (moneyWait > 0) { moneyWait--; return; }
        boolean more = false;
        for (String l : beside(mc)) if (!AccShops.date(l, AccShops.now())) more |= keep(AccShops.line(p.money, l));
        for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
            String id = SkyblockItems.idOf(st);
            ItemLore l = id == null || !id.contains("VACUUM") ? null : st.get(DataComponents.LORE);
            if (l != null) for (Component c : l.lines()) more |= keep(AccShops.menu(p.money, ForgeData.strip(c.getString()).trim()));
        }
        if (more) later();
    }
    /** The coins change all the time and are read again after every start, so they are no reason to write the file. */
    private static boolean keep(String id) { return id != null && !id.equals(AccShops.COINS) && !id.equals(AccShops.BANK); }

    /** Some menus say how much of their currency the player has. */
    private void money(Minecraft mc, AbstractContainerScreen<?> s, String title) {
        AccState.Profile p = profile();
        if (moneyOf != p || moneyWait > 0) return;
        boolean more = false, factory = title.equals("Chocolate Factory");
        for (Slot sl : s.getMenu().slots) {
            if (sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
            if (factory) more |= keep(AccShops.menu(p.money, ForgeData.strip(sl.getItem().getHoverName().getString()).trim()));
            ItemLore l = sl.getItem().get(DataComponents.LORE);
            if (l != null) for (Component c : l.lines()) { String x = ForgeData.strip(c.getString()).trim(); if (x.startsWith("Your ")) more |= keep(AccShops.menu(p.money, x)); }
        }
        if (more) later();
    }

    private static List<String> beside(Minecraft mc) {
        List<String> l = new ArrayList<>();
        var b = mc.level.getScoreboard();
        var o = b.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (o != null) for (PlayerScoreEntry e : b.listPlayerScores(o)) if (!e.isHidden()) l.add(plain(PlayerTeam.formatNameForTeam(b.getPlayersTeam(e.owner()), e.ownerName())));
        if (mc.getConnection() != null) for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) if (i.getTabListDisplayName() != null) l.add(plain(i.getTabListDisplayName()));
        return l;
    }
    /** The game puts a picture in the middle of a line, also in the middle of a number. */
    private static String plain(Component c) { return ForgeData.strip(c.getString()).replaceAll("[^\\x20-\\x7e]", "").trim(); }

    static Cell cell(int slot, ItemStack st) {
        CustomData data = st.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        List<String> lore = new ArrayList<>();
        ItemLore l = st.get(DataComponents.LORE);
        if (l != null) for (Component c : l.lines()) lore.add(ForgeData.strip(c.getString()));
        int color = 0xFFFFFF;
        for (Component c : st.getHoverName().toFlatList()) if (c.getStyle().getColor() != null && !c.getString().isBlank()) { color = c.getStyle().getColor().getValue(); break; }
        return new Cell(slot, BuiltInRegistries.ITEM.getKey(st.getItem()).getPath(), tag.getString("id").orElse(""), AccBag.plain(st.getHoverName().getString()), String.format("%06X", color), lore, tag.getInt("rarity_upgrades").orElse(0) > 0, tag.contains("talisman_enrichment"));
    }

    // ---------------------------------------------------------------- calculation

    /** Works out a new plan on the worker when something changed since the last one. */
    private void think() {
        AccData d = AccData.current;
        if (d == null || planning || ForgeFeature.I.todo() == null) return;
        if (profile().bag.rename(d)) dirty();
        Map<String, Long> have = new java.util.TreeMap<>();
        ForgeState.Profile stored = ForgeFeature.I.todo().profile();
        OwnedItems.all(OwnedItems.inventory(Minecraft.getInstance()), stored).forEach((id, n) -> { long all = 0; for (long x : n) all += x; have.put(id, all); });
        AccShops.add(have, profile().money);
        Map<String, AccShops.Visit> visits = AccShops.visits(AccShops.now(), state.feast);
        String now = SkyblockProfile.key(Minecraft.getInstance()) + "|" + System.identityHashCode(d) + "|" + version + "|" + have.hashCode() + "|" + AccShops.key(visits);
        if (now.equals(planFor)) return;
        if (planFor != null && !planFor.split("\\|")[0].equals(now.split("\\|")[0])) plan = null; // the bag of another profile
        planFor = now;
        planning = true;
        AccBag copy = profile().bag.copy();
        AccLevels levels = profile().levels.copy();
        worker.execute(() -> {
            AccPlan r = null;
            try { r = new AccPlan(d, copy, have, levels, visits); } catch (Throwable t) { fail(t); }
            AccPlan done = r;
            Minecraft.getInstance().execute(() -> { planning = false; if (done != null && now.equals(planFor)) plan = done; });
        });
    }

    /** Once per second, also without the bag: did something just become possible? */
    private void announce(Minecraft mc) {
        if (world != mc.level) { world = mc.level; inWorld = 0; ready.calm(); }
        if (!PopupConfig.I.accessoryEnabled || !InSkyblock.now() || ++inWorld < 5) return;
        money(mc);
        if (!PopupConfig.I.accessoryReady || AccData.current == null || profile().bag.read.isEmpty()) return;
        think();
        if (planning || plan == null) return; // the next look has it
        List<AccReady.Craft> l = ready.look(plan, profile(), NucleusFeature.quiet());
        if (l.isEmpty()) return;
        dirty();
        for (Component line : AccReady.lines(l, OwnedItems.inventory(mc), ForgeFeature.I.todo().profile(), profile(), AccShops.now())) mc.gui.hud.getChat().addClientSystemMessage(line);
    }

    // ---------------------------------------------------------------- saving

    /** Something worth saving changed; written about a second later, all changes at once. */
    public void dirty() { version++; if (dirtyFor < 0 || dirtyFor > 20) dirtyFor = 20; }
    /** The same for what changes often: written after a minute, or when the game closes. */
    private void later() { version++; if (dirtyFor < 0) dirtyFor = 1200; }

    private void save() {
        dirtyFor = -1;
        String json = state.toJson(); // copied here, written on the worker
        worker.execute(() -> ForgeState.write(STATE_FILE, json));
    }

    private void stop() {
        try {
            if (dirtyFor >= 0) save();
            worker.shutdown();
            worker.awaitTermination(3, TimeUnit.SECONDS);
        } catch (Throwable t) { fail(t); }
    }

    // ---------------------------------------------------------------- new data

    public String updateStatus() {
        if (!updating && status != null && System.currentTimeMillis() > statusUntil) status = null;
        return status;
    }

    /** Only when the player presses the button. */
    public void updateData() {
        if (updating) return;
        updating = true;
        status = "Checking...";
        worker.execute(() -> {
            String end;
            try {
                RepoImport.Latest v = RepoImport.latest();
                AccData old = AccData.current;
                if (old != null && v.sha().equals(old.commit)) end = "Up to date";
                else {
                    status = "Downloading...";
                    String json = AccImport.build(RepoImport.files(v, s -> status = s), v);
                    AccData d = AccData.parse(new java.io.StringReader(json), old != null ? old.rules : AccData.rules()); // must be readable before it replaces anything
                    ForgeState.write(DATA_FILE, json);
                    AccData.current = d;
                    int more = old == null ? 0 : d.all.size() - old.all.size();
                    end = "Updated" + (more > 0 ? ", " + more + " new" : "");
                }
            } catch (Throwable t) {
                System.err.println("[sadecebar_drills] accessory data update failed: " + t);
                end = "Update failed";
            }
            status = end;
            statusUntil = System.currentTimeMillis() + 6000;
            updating = false;
        });
    }
}
