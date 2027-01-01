package dev.sadecebar.drills.shards;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.forge.ForgeState;
import dev.sadecebar.drills.forge.RepoImport;
import dev.sadecebar.drills.forge.SkyblockProfile;
import dev.sadecebar.drills.mixin.ContainerScreenAccessor;
import dev.sadecebar.drills.popup.InSkyblock;
import dev.sadecebar.drills.popup.PopupConfig;
import dev.sadecebar.drills.shards.ShardData.Shard;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Shard planner. Display only: it works out what to hunt and fuse from what is on screen. It never clicks, fuses,
 * moves an item or sends anything to the server.
 */
public final class ShardFeature {
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir();
    private static final Path STATE_FILE = CONFIG.resolve("sadecebar-shards.json"), DATA_FILE = CONFIG.resolve("sadecebar-shard-data.json");
    private static final Path DEBUG_FILE = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("sadecebar-shard-debug.log");
    public static final ShardFeature I = new ShardFeature(); // after the paths, it needs them
    private static final int GOLD = 0xFFAA00, GREY = 0xAAAAAA, GREEN = 0x55FF55, RED = 0xFF5555;

    /** Files, downloads and all calculations happen here, never on the game thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "sadecebar-shards"); t.setDaemon(true); return t; });
    public final ShardRecorder recorder = new ShardRecorder(DEBUG_FILE, worker);

    private final ShardMenus menus = new ShardMenus();

    private ShardState state = new ShardState();
    private ShardPanel panel;
    /** Newest finished plan of the profile that is being played, or null. */
    private ShardPlan plan;
    private Inputs planned;
    private boolean planning;
    int ticks;
    private int dirtyFor = -1;
    private boolean failed;
    private volatile boolean updating;
    private volatile String status;
    private long statusUntil;

    private ShardFeature() {}

    public void init() {
        state = ShardState.load(STATE_FILE);
        worker.execute(() -> ShardData.load(DATA_FILE));
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof AbstractContainerScreen<?> s)) return;
            if (panel == null) panel = new ShardPanel(this);
            panel.attach(s, () -> here(s), e -> ForgeFeature.I.isAddKey(e) && addHovered(s), this::fail);
            ScreenEvents.afterForeground(s).register((sc, g, mx, my, d) -> { try { recorder.draw(g); } catch (Throwable t) { fail("draw", t); } });
        });
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> { if (!overlay) onChat(msg); });
        ClientReceiveMessageEvents.GAME_CANCELED.register((msg, overlay) -> { if (!overlay) onChat(msg); }); // hidden by another mod, still true
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> stop());
        System.out.println("[sadecebar_drills] shard planner ready");
    }

    public void tick(Minecraft mc) {
        try {
            if (dirtyFor >= 0 && --dirtyFor < 0) save();
            ticks++;
            if (mc.player == null) { if (!SkyblockProfile.name().equals(SkyblockProfile.UNKNOWN)) SkyblockProfile.reset(); if (panel != null) panel.hidden(); return; }
            if (ticks % 40 == 0) SkyblockProfile.readTab(mc);
            recorder.tick(mc);
            if (!InSkyblock.now()) return;
            ShardData d = ShardData.current;
            if (ticks % 40 == 0 && ShardMenus.readTab(mc, profile())) dirty();
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) { if (panel != null) panel.hidden(); return; }
            if (ticks % 5 == 0 && menus.read(d, profile(), ForgeFeature.title(s), s.getMenu(), mc.player.getInventory(), System.currentTimeMillis())) dirty();
            if (here(s)) think();
        } catch (Throwable t) { fail("tick", t); }
    }

    private void onChat(Component msg) {
        try { SkyblockProfile.onChat(ForgeData.strip(msg.getString())); recorder.onChat(msg); } catch (Throwable t) { fail("chat", t); }
    }

    private void fail(String what, Throwable t) {
        if (failed) return;
        failed = true; // once is enough for the log
        System.err.println("[sadecebar_drills] shard planner problem in " + what);
        t.printStackTrace();
    }

    /** Saved settings of the SkyBlock profile that is being played. */
    public ShardState.Profile profile() { return state.profile(SkyblockProfile.key(Minecraft.getInstance())); }

    public ShardPanel panel() { return panel; }
    public ShardPlan plan() { return plan; }
    /** Whether a new plan is being worked out. */
    public boolean thinking() { return planning; }

    /** The menus the list belongs to. */
    private boolean here(AbstractContainerScreen<?> s) { return PopupConfig.I.shardEnabled && InSkyblock.now() && ShardMenus.here(ShardData.current, ForgeFeature.title(s)); }

    private boolean addHovered(AbstractContainerScreen<?> s) {
        Slot slot = ((ContainerScreenAccessor) s).sadecebar$hovered();
        Shard x = slot == null ? null : ShardMenus.shard(ShardData.current, slot.getItem());
        if (x == null) return false;
        add(x, false);
        return true;
    }

    /** amount: a fixed number instead of a level. */
    public void add(Shard s, boolean amount) {
        ShardState.Profile p = profile();
        if (!amount && (p.maxed(s) || !s.syphon)) { panel.toast(s.name + (s.syphon ? " is already maxed" : " cannot be syphoned"), () -> add(s, true)); return; }
        ShardState.Target t = p.target(s.id);
        boolean there = t != null;
        if (!there) p.targets.add(t = new ShardState.Target(s.id));
        if (amount) t.amount = there ? t.amount + 1 : 1;
        panel.toast(there && !amount ? s.name + " is already on the list" : "Added " + s.name, null);
        dirty();
    }

    // ---------------------------------------------------------------- calculation

    /** Everything the plan depends on. Copied, because the worker reads it. */
    private record Inputs(ShardData data, String profile, ShardStats stats, List<ShardPlan.Goal> goals, Map<String, Integer> owned, List<String> maxed) {}

    /** Works out a new plan when something changed since the last one. */
    private void think() {
        ShardData d = ShardData.current;
        if (d == null || planning) return;
        ShardState.Profile p = profile();
        List<ShardPlan.Goal> goals = new java.util.ArrayList<>();
        for (ShardState.Target t : p.targets) goals.add(new ShardPlan.Goal(t.shard, p.need(d, t)));
        Map<String, Integer> owned = new java.util.TreeMap<>(p.owned);
        p.extra.forEach((k, n) -> owned.merge(k, n, Integer::sum));
        List<String> maxed = p.toMax.entrySet().stream().filter(e -> e.getValue() == 0).map(Map.Entry::getKey).toList();
        Inputs now = new Inputs(d, SkyblockProfile.key(Minecraft.getInstance()), p.stats(d), goals, owned, maxed);
        if (now.equals(planned)) return;
        if (planned != null && !planned.profile.equals(now.profile)) plan = null; // the list of another profile
        planned = now;
        planning = true;
        worker.execute(() -> {
            ShardPlan r = null;
            try { r = new ShardPlan(solver(d, now.stats), goals, owned, maxed); } catch (Throwable t) { fail("plan", t); }
            ShardPlan done = r;
            Minecraft.getInstance().execute(() -> { planning = false; if (done != null) plan = done; });
        });
    }

    private ShardSolver solver; // only used on the worker
    /** Costs a few milliseconds when the stats or the data changed, otherwise the last one is used again. */
    private ShardSolver solver(ShardData d, ShardStats s) {
        if (solver == null || solver.data != d || !solver.stats.equals(s)) solver = new ShardSolver(d, s, Map.of());
        return solver;
    }

    /** /sadecebar shards 64 Hideoncave */
    public LiteralArgumentBuilder<FabricClientCommandSource> command() {
        return ClientCommands.literal("shards").then(ClientCommands.argument("amount", IntegerArgumentType.integer(1, 9999)).then(ClientCommands.argument("shard", StringArgumentType.greedyString())
                .suggests((c, b) -> {
                    ShardData d = ShardData.current;
                    String typed = b.getRemaining().toLowerCase(Locale.ROOT);
                    if (d != null) for (Shard s : d.shards) if (s.name.toLowerCase(Locale.ROOT).contains(typed)) b.suggest(s.name);
                    return b.buildFuture();
                })
                .executes(c -> { print(c.getSource(), IntegerArgumentType.getInteger(c, "amount"), StringArgumentType.getString(c, "shard")); return 1; })));
    }

    /** Writes a plan to the own chat, only visible to the player. */
    private void print(FabricClientCommandSource to, int amount, String name) {
        ShardData d = ShardData.current;
        Shard s = d == null ? null : d.byName(name);
        if (s == null) { to.sendFeedback(Component.literal(d == null ? "Shard data is still loading" : "No shard is called \"" + name + "\"").withColor(RED)); return; }
        ShardStats stats = profile().stats(d);
        worker.execute(() -> {
            ShardPlan p;
            try { p = new ShardPlan(solver(d, stats), List.of(new ShardPlan.Goal(s.id, amount)), Map.of(), List.of()); }
            catch (Throwable t) { fail("plan", t); return; }
            Minecraft.getInstance().execute(() -> {
                to.sendFeedback(Component.literal(amount + "x " + s.name + ": " + (p.impossible.isEmpty() ? "about " + ShardPlan.time(p.hours) : "no known way")).withColor(GOLD)
                        .append(Component.literal("  (Hunting Fortune " + Num.trim(stats.fortune) + ")").withColor(GREY)));
                for (Shard x : p.impossible) to.sendFeedback(Component.literal("  " + x.name + ": " + (x.fusionData ? "cannot be hunted or fused with these settings" : "No fusion data yet")).withColor(RED));
                for (ShardPlan.Hunt h : p.hunts) to.sendFeedback(Component.literal("  Hunt " + h.left() + "x " + h.shard().name).withColor(GREEN)
                        .append(Component.literal("  " + Num.trim(h.perHour()) + " per hour, " + ShardPlan.time(h.hours()) + (h.shard().howToHunt.isEmpty() ? "" : "  " + h.shard().howToHunt.get(0))).withColor(GREY)));
                for (ShardPlan.Fuse f : p.fuses) to.sendFeedback(Component.literal("  Fuse " + p.text(f)).withColor(0x55FFFF).append(Component.literal("  repeat " + f.crafts() + " times").withColor(GREY)));
            });
        });
    }
    private static final class Num { static String trim(double v) { return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.2f", v); } }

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
            if (dirtyFor >= 0) save();
            worker.shutdown();
            worker.awaitTermination(3, TimeUnit.SECONDS);
        } catch (Throwable t) { fail("stop", t); }
    }

    // ---------------------------------------------------------------- new data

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
                RepoImport.Latest sky = RepoImport.latest(ShardImport.REPO), neu = RepoImport.latest();
                ShardData old = ShardData.current;
                if (old != null && sky.sha().equals(old.commit) && neu.sha().equals(old.neuCommit)) end = "Up to date";
                else {
                    status = "Downloading...";
                    String json = ShardImport.download(sky, neu, s -> status = s);
                    ShardData d = ShardData.parse(new java.io.StringReader(json)); // must be readable before it replaces anything
                    ForgeState.write(DATA_FILE, json);
                    ShardData.current = d;
                    int more = old == null ? 0 : d.shards.size() - old.shards.size();
                    end = "Updated" + (more > 0 ? ", " + more + " new" : "");
                }
            } catch (Throwable t) {
                System.err.println("[sadecebar_drills] shard data update failed: " + t);
                end = "Update failed";
            }
            status = end;
            statusUntil = System.currentTimeMillis() + 6000;
            updating = false;
        });
    }
}
