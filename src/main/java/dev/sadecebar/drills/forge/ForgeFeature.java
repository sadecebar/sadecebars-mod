package dev.sadecebar.drills.forge;

import dev.sadecebar.drills.mixin.ContainerScreenAccessor;
import dev.sadecebar.drills.popup.PopupConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Forge to-do list. Display only: it reads what is on screen and draws a panel. It never clicks a slot,
 * moves an item, starts a forge or sends anything to the server.
 */
public final class ForgeFeature {
    public static final ForgeFeature I = new ForgeFeature();
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir();
    private static final Path STATE_FILE = CONFIG.resolve("sadecebar-forge-todo.json"), DATA_FILE = CONFIG.resolve("sadecebar-forge-data.json");
    private static final Path DEBUG_FILE = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("sadecebar-forge-debug.log");

    /** File and network work happens here, never on the game thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "sadecebar-forge"); t.setDaemon(true); return t; });

    private ForgeState state;
    private ForgeTodo todo;
    private ForgePanel panel;
    private String profileKey = "";
    private Map<String, Long> inventory = new HashMap<>();
    int collapseVersion;
    private KeyMapping addKey;

    private int ticks, dirtyFor = -1, awayFor, sinceRecount;
    private volatile boolean updating;
    private volatile String status;
    private long statusUntil;
    private final Set<String> logged = new HashSet<>();
    private int debugIn = -1;
    private boolean looking; // The Forge is open right now

    private ForgeFeature() {}

    public ForgeTodo todo() { return todo; }
    public Map<String, Long> inventory() { return inventory; }
    public ForgePanel panel() { return panel; }

    // ---------------------------------------------------------------- start

    public void init() {
        state = ForgeState.load(STATE_FILE);
        todo = new ForgeTodo(ForgeData.current, new ForgeState.Profile());
        speed();
        addKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.sadecebar_drills.forge_add", 89, KeyMapping.Category.MISC)); // Y
        worker.execute(() -> {
            ForgeData.load(DATA_FILE);
            Minecraft.getInstance().execute(() -> todo.setData(ForgeData.current));
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> { if (screen instanceof AbstractContainerScreen<?> s) attach(mc, s); });
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> { if (!overlay) onChat(msg); });
        ClientReceiveMessageEvents.GAME_CANCELED.register((msg, overlay) -> { if (!overlay) onChat(msg); }); // hidden by another mod, still true
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> stop());
        System.out.println("[sadecebar_drills] forge to-do list ready");
    }

    private void attach(Minecraft mc, AbstractContainerScreen<?> s) {
        if (panel == null) panel = new ForgePanel(this);
        if (!PopupConfig.I.forgeEnabled) { panel.hidden(); return; }
        useProfile(mc);
        recount(mc);
        debugIn = PopupConfig.I.forgeDebug ? 10 : -1;
        ScreenMouseEvents.allowMouseClick(s).register((sc, e) -> !(PopupConfig.I.forgeDebug && clickDebug(s, e.x(), e.y())));
        panel.attach(s, () -> isForge(s), e -> addKey.matches(e) && addHovered(s), this::fail);
        ScreenEvents.afterForeground(s).register((sc, g, mx, my, d) -> {
            try { if (PopupConfig.I.forgeDebug) drawDebug(g, s, mx, my); } catch (Throwable t) { fail("draw", t); }
        });
    }

    /** The key that puts the thing under the mouse on a list. */
    public boolean isAddKey(net.minecraft.client.input.KeyEvent e) { return addKey.matches(e); }

    private boolean failed;
    private void fail(String what, Throwable t) {
        if (failed) return;
        failed = true; // once is enough for the log
        System.err.println("[sadecebar_drills] forge panel problem in " + what);
        t.printStackTrace();
    }

    // ---------------------------------------------------------------- which menu is this

    public static String title(Screen s) { return ForgeData.strip(s.getTitle().getString()).trim(); }

    static boolean isForge(Screen s) {
        if (!PopupConfig.I.forgeEnabled) return false;
        String t = title(s);
        for (String known : PopupConfig.I.forgeTitles) if (!known.isEmpty() && t.startsWith(known)) return true;
        return false;
    }

    // ---------------------------------------------------------------- every tick (cheap; the tree only updates on changes)

    public void tick(Minecraft mc) {
        if (panel == null) panel = new ForgePanel(this);
        ticks++;
        if (++sinceRecount >= 600) { sinceRecount = 0; if (!todo.profile().busy.isEmpty()) todo.recompute(); } // the forge clocks run on
        if (dirtyFor >= 0 && --dirtyFor < 0) save();
        boolean list = PopupConfig.I.forgeEnabled; // without the list the forge itself is still remembered, for the page "My forge"
        if (!list) panel.hidden();
        if (looking && !lookingAtForge(mc)) { looking = false; dirty(); } // saves the time of the last look, once per visit
        if (mc.player == null) {
            if (!SkyblockProfile.name().equals(SkyblockProfile.UNKNOWN)) SkyblockProfile.reset();
            panel.hidden();
            return;
        }
        if (ticks % 40 == 0) { SkyblockProfile.readTab(mc); useProfile(mc); }
        Screen sc = mc.gui.screen();
        boolean forge = sc instanceof AbstractContainerScreen<?> && isForge(sc);
        if (!forge) { panel.hidden(); if (++awayFor == 40) panel.closePicker(); } else awayFor = 0;
        if (!(sc instanceof AbstractContainerScreen<?> s)) return;
        if (debugIn > 0 && --debugIn == 0) logMenu(mc, s);
        if (ticks % 5 != 0) return;
        String store = OwnedItems.storageKey(title(s));
        boolean theForge = lookingAtForge(mc);
        if (list && store != null) {
            if (OwnedItems.remember(state.profile(profileKey), store, s.getMenu(), mc.player.getInventory())) { recountAll(); dirty(); }
        } else if (forge || theForge) {
            if (forge) { recount(mc); askMayor(); }
            if (theForge) {
                looking = true;
                if (ForgeMenus.readSlots(todo.profile(), s.getMenu(), mc.player.getInventory(), System.currentTimeMillis())) { recountAll(); dirty(); }
            }
        } else if (title(s).startsWith("Heart of the Mountain")) {
            double q = ForgeMenus.readQuickForge(s.getMenu(), mc.player.getInventory());
            if (q >= 0 && q != todo.profile().quickForge) { todo.profile().quickForge = q; speed(); dirty(); }
        }
    }

    private static boolean lookingAtForge(Minecraft mc) { return mc.gui.screen() instanceof AbstractContainerScreen<?> s && title(s).equals("The Forge"); }

    /** Quick Forge as read from the game, or the value from the settings until then. */
    public double quickForge() { return todo.profile().quickForge >= 0 ? todo.profile().quickForge : PopupConfig.I.quickForge; }

    public void speed() {
        todo.setQuickForge(quickForge());
        todo.setMayor(Mayor.now == null ? 0 : Mayor.now.percent());
    }

    public void askMayor() { Mayor.check(worker, () -> Minecraft.getInstance().execute(this::speed)); }

    private void useProfile(Minecraft mc) {
        String key = SkyblockProfile.key(mc);
        if (key.equals(profileKey)) return;
        profileKey = key;
        panel.clearToast();
        panel.closePicker();
        todo.setProfile(state.profile(key));
        speed();
        recountAll();
    }

    private void recount(Minecraft mc) {
        Map<String, Long> now = OwnedItems.inventory(mc);
        if (now.equals(inventory)) return;
        inventory = now;
        recountAll();
    }

    private void recountAll() { todo.setOwned(OwnedItems.all(inventory, todo.profile())); }

    private void onChat(Component msg) {
        try {
            if (todo == null) return;
            String plain = ForgeData.strip(msg.getString());
            SkyblockProfile.onChat(plain);
            if (panel != null && Minecraft.getInstance().player != null) useProfile(Minecraft.getInstance()); // switch at once, before anything is stored
            if (PopupConfig.I.forgeEnabled && plain.startsWith("[Sacks]") && !profileKey.isEmpty() && OwnedItems.onSackMessage(state.profile(profileKey), msg)) { recountAll(); dirty(); }
        } catch (Throwable t) { fail("chat", t); }
    }

    // ---------------------------------------------------------------- adding

    public void addTarget(String id) {
        ForgeState.Target t = todo.add(id, 1);
        panel.toast("Added " + todo.data().plainName(id) + (t.amount > 1 ? " (now " + t.amount + ")" : ""), null);
        dirty();
    }

    private boolean addHovered(AbstractContainerScreen<?> s) {
        Slot slot = ((ContainerScreenAccessor) s).sadecebar$hovered();
        if (slot == null || !slot.hasItem()) return false;
        String id = SkyblockItems.idOf(slot.getItem());
        if (id == null || !todo.data().recipes.containsKey(id)) id = todo.data().idForName(slot.getItem().getHoverName().getString()); // menu icons may have no id
        if (id != null && todo.data().recipes.containsKey(id)) addTarget(id);
        else panel.toast("That item has no forge recipe", null);
        return true;
    }

    // ---------------------------------------------------------------- saving

    /** Something worth saving changed; written about a second later, all changes at once. */
    public void dirty() { if (dirtyFor < 0) dirtyFor = 20; }

    private void save() {
        dirtyFor = -1;
        String json = state.toJson(); // copied here, written on the worker
        worker.execute(() -> ForgeState.write(STATE_FILE, json));
    }

    private void stop() {
        try {
            if (dirtyFor >= 0 || looking) save();
            worker.shutdown();
            worker.awaitTermination(3, TimeUnit.SECONDS);
        } catch (Throwable t) { fail("stop", t); }
    }

    // ---------------------------------------------------------------- new recipe data

    public String updateStatus() {
        if (!updating && status != null && System.currentTimeMillis() > statusUntil) status = null;
        return status;
    }

    public void updateData() {
        if (updating) return;
        updating = true;
        status = "Checking...";
        worker.execute(() -> {
            String end;
            try {
                RepoImport.Latest v = RepoImport.latest();
                if (v.sha().equals(ForgeData.current.commit)) end = "Up to date";
                else {
                    status = "Downloading...";
                    String json = RepoImport.download(v, s -> status = s);
                    ForgeData d = ForgeData.parse(new java.io.StringReader(json)); // must be readable before it replaces anything
                    ForgeState.write(DATA_FILE, json);
                    int before = ForgeData.current.recipes.size();
                    Minecraft.getInstance().execute(() -> { ForgeData.current = d; todo.setData(d); recountAll(); });
                    end = d.recipes.size() + " recipes" + (d.recipes.size() != before ? " (" + (d.recipes.size() > before ? "+" : "") + (d.recipes.size() - before) + ")" : "");
                }
            } catch (Throwable t) {
                System.err.println("[sadecebar_drills] recipe update failed: " + t);
                end = "Update failed";
            }
            status = end;
            statusUntil = System.currentTimeMillis() + 6000;
            updating = false;
        });
    }

    // ---------------------------------------------------------------- debug: find out the real menu titles

    private static String escaped(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (c < 0x20 || c > 0x7e) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
        return b.toString();
    }

    private String debugLabel(Screen s) { return isForge(s) ? "[forge menu: YES - click to change]" : "[forge menu: NO - click to change]"; }

    private void drawDebug(GuiGraphicsExtractor g, Screen s, int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        String a = "Title: \"" + escaped(title(s)) + "\"", b = debugLabel(s);
        int w = Math.max(mc.font.width(a), mc.font.width(b)) + 8;
        g.fill(2, 2, 2 + w, 26, 0xE0000000);
        g.text(mc.font, a, 6, 5, 0xFFFFFFFF, false);
        g.text(mc.font, b, 6, 15, isForge(s) ? 0xFF55FF55 : 0xFFFFAA00, false);
    }

    private boolean clickDebug(Screen s, double x, double y) {
        int w = Minecraft.getInstance().font.width(debugLabel(s)) + 8;
        if (x < 2 || y < 14 || x > 2 + w || y > 26) return false;
        String t = title(s);
        if (isForge(s)) PopupConfig.I.forgeTitles.removeIf(t::startsWith); else if (!t.isEmpty()) PopupConfig.I.forgeTitles.add(t);
        PopupConfig.save();
        return true;
    }

    private void logMenu(Minecraft mc, AbstractContainerScreen<?> s) {
        String t = title(s);
        if (!logged.add(t)) return;
        StringBuilder b = new StringBuilder(LocalDateTime.now().withNano(0) + "  title: \"" + escaped(t) + "\"  forge menu: " + isForge(s) + "  slots: " + s.getMenu().slots.size() + "\n");
        for (Slot sl : s.getMenu().slots) if (sl.container != mc.player.getInventory() && sl.hasItem())
            b.append("    slot ").append(sl.index).append(": ").append(escaped(ForgeData.strip(sl.getItem().getHoverName().getString()))).append("  id=").append(SkyblockItems.idOf(sl.getItem())).append('\n');
        System.out.println("[sadecebar_drills] menu title: \"" + escaped(t) + "\" forge=" + isForge(s));
        worker.execute(() -> {
            try { Files.writeString(DEBUG_FILE, b, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
            catch (Throwable e) { System.err.println("[sadecebar_drills] debug log failed: " + e); }
        });
    }
}
