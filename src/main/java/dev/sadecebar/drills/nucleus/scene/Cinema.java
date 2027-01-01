package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.sadecebar.drills.nucleus.Loot;
import dev.sadecebar.drills.nucleus.NucleusConfig;
import dev.sadecebar.drills.nucleus.NucleusShow;
import dev.sadecebar.drills.nucleus.Special;
import dev.sadecebar.drills.nucleus.stage.Actor;
import dev.sadecebar.drills.nucleus.stage.Stage;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.joml.Matrix3x2f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plays the scenes over the running game, one after the other. It only draws and sounds: no key, no packet, nothing of the game is stopped.
 * Slow things run on a thread of their own, what has to go to the graphics card goes in small pieces. Any error ends it, and then the drops come as always.
 */
public final class Cinema implements NucleusShow.Cutscene {
    public static final Identifier PICTURE = id("nucleus_scene");
    private static final Cinema I = new Cinema();
    private static boolean started;

    private static Identifier id(String s) { return Identifier.fromNamespaceAndPath("sadecebar_drills", s); }

    public static void init() {
        if (started) return;
        started = true;
        PictureInPictureRendererRegistry.register(c -> new Canvas());
        HudElementRegistry.addLast(PICTURE, (g, delta) -> I.extract(g));
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(id("nucleus_scene"), (ResourceManagerReloadListener) (ResourceManager m) -> I.packsChanged = true);
        NucleusShow.cutscene = I;
    }

    // ---------------------------------------------------------------- what is loaded

    private static final long IDLE = 30_000; // so long after the last look at the Hollows everything is given back
    private ExecutorService side, ears; // one for pictures, one for sounds, so a scene never waits for the sound of another one
    private Stage stage;
    private final Sounds sounds = new Sounds();
    private CompletableFuture<?> pictures;
    /** the scenes whose sound is needed, and those that were already sent to the side thread */
    private final EnumSet<Special> hear = EnumSet.noneOf(Special.class), asked = EnumSet.noneOf(Special.class);
    private boolean loaded, packsChanged, asleep = true;
    private long wanted;
    private int problems;

    private static ExecutorService thread(String name) { return Executors.newSingleThreadExecutor(q -> { Thread t = new Thread(q, name); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY + 1); return t; }); }
    private CompletableFuture<Void> aside(Runnable r) {
        if (side == null) side = thread("Sadecebar's Mod scenes");
        return CompletableFuture.runAsync(r, side);
    }
    private void listen(Runnable r) {
        if (ears == null) ears = thread("Sadecebar's Mod sounds");
        ears.execute(r);
    }

    /** One small step per tick. */
    private void load() {
        if (packsChanged) {
            packsChanged = false;
            forgetEarly();
            if (phase != Phase.OFF) end(); // new packs in the middle of a scene: the drops are shown as always
            if (stage != null) { if (pictures != null) pictures.join(); stage.rest(true); }
            pictures = null; loaded = false;
            sounds.forget(); askedSmall = false;
        }
        asleep = false;
        if (stage == null) stage = new Stage(null, "");
        if (pictures == null) { Stage s = stage; pictures = aside(s.tiles::read); listen(sounds::makeCrack); asked.clear(); }
        if (hearSmall && !askedSmall) { askedSmall = true; listen(sounds::makeSmall); }
        for (Special x : hear) if (asked.add(x)) listen(() -> sounds.make(x));
        if (loaded || !pictures.isDone()) return;
        pictures.join();
        if (stage.step()) { if (!stage.works) { problems = 99; throw new IllegalStateException("the shaders do not work on this graphics card"); } loaded = true; }
    }
    private void sleep() {
        if (asleep || pictures != null && !pictures.isDone()) return;
        asleep = true;
        if (stage != null) stage.rest(false);
        pictures = null; loaded = false;
        hear.clear(); hearSmall = askedSmall = false;
        forgetEarly();
        sounds.forget();
    }

    // ---- the scene of the dragon pet is made while the fight goes on, so nothing has to be loaded when the "???" is about to open

    private boolean hearSmall, askedSmall, fight;
    private Play early;
    /** The loot that rolls right now has this in it: its scene gets ready while the "???" shakes. */
    private Special ahead;
    private long shaft; // the last time a mineshaft or an example of a corpse needed its things

    /** For the examples of a corpse, outside of a mineshaft. */
    public static void corpseSoon(Special scene) { I.shaft = System.currentTimeMillis(); if (scene != null) I.hear.add(scene); }
    public static boolean corpseReady(Special scene) { return I.problems >= 3 || I.sounds.smallReady() && (scene == null || I.loaded && I.sounds.has(scene)); }
    @Override public void soon(Loot loot) {
        if (problems >= 3 || loot.play.isEmpty()) return;
        Special s = loot.play.iterator().next();
        if (s.corpse()) { ahead = s; hear.add(s); wanted = System.currentTimeMillis(); }
    }

    /** A dragon has come: the nest and the player in it are made ready. */
    public static void dragonSoon() { I.fight = true; I.wanted = System.currentTimeMillis(); }
    /** There will be no pet of this dragon any more. */
    public static void dragonOver() { I.fight = false; if (I.phase == Phase.OFF) I.forgetEarly(); }
    /** For the examples: everything is there. */
    public static boolean dragonReady(boolean scene) { return I.problems >= 3 || I.sounds.smallReady() && (!scene || I.early != null && I.loaded && I.early.ready() && I.sounds.has(Special.DRAGON_EPIC) && I.sounds.has(Special.DRAGON_LEGENDARY)); }

    // ---- the scene of the Scatha pet has to start together with the last hit, so in the Crystal Hollows it is always ready

    private long petAt, tunnelAt; // the last time its card, its scene was needed
    private boolean tunnel, noTunnel; // no = it did not work here, then only its card is shown
    private net.minecraft.world.item.ItemStack tool = net.minecraft.world.item.ItemStack.EMPTY;
    /** For the examples, outside of the Crystal Hollows. */
    public static void scathaSoon(boolean scene) { I.petAt = System.currentTimeMillis(); if (scene) I.tunnelAt = I.petAt; }
    public static boolean scathaReady(boolean scene) { return I.problems >= 3 || I.sounds.smallReady() && (!scene || I.noTunnel || I.loaded && I.early != null && I.early.what == Special.SCATHA && I.early.ready() && I.sounds.has(Special.SCATHA)); }

    private void forgetEarly() { ahead = null; Play p = early; early = null; if (p != null) p.close(); }
    private void prepare(Minecraft mc) {
        Special s = ahead != null ? ahead : fight ? null : tunnel && !noTunnel ? Special.SCATHA : null;
        boolean any = s != null || fight;
        if (early != null && (any ? early.what != s : early.what == Special.SCATHA)) { Play p = early; early = null; p.close(); }
        if (!any || !loaded || mc.player == null || mc.level == null) return;
        try { if (early == null) early = s != null ? new Play(s) : new Play(); else early.ready(); }
        catch (Throwable t) {
            if (s != Special.SCATHA) throw t;
            noTunnel = true; // the other scenes have nothing to do with it
            forgetEarly();
            System.err.println("[sadecebar_drills] the cutscene of the Scatha pet does not work here, only its card is shown:");
            t.printStackTrace();
        }
    }
    /** The one that was made during the fight, or a new one. */
    private Play play(Special s) {
        if (early != null && (s.dragon() ? early.what != null : early.what != s)) forgetEarly(); // made for something else
        ahead = null;
        if (!s.dragon() && !s.corpse() && s != Special.SCATHA) return new Play(s);
        Play p = early != null ? early : s.dragon() ? new Play() : new Play(s);
        early = null; fight = false;
        p.what = s;
        return p;
    }

    /** One scene with everything that belongs to it. */
    private final class Play {
        /** of a dragon it is only known when its loot is there */
        Special what;
        final Actor actor = new Actor();
        final Scene scene;
        final CompletableFuture<Void> build;
        Track track;
        long start;
        boolean closed;
        Play(Special s) {
            what = s;
            Minecraft mc = Minecraft.getInstance();
            actor.read(mc.player);
            scene = switch (s) {
                case QUICK_CLAW -> { PetNow p = PetNow.look(); yield new ClawScene(stage, actor, Loot.stack(s.id), p.head(), p.level()); }
                case JADE_DYE -> new JadeScene(stage, actor, Loot.stack(s.id));
                case DIVANS_ALLOY -> new AlloyScene(stage, actor);
                case SHATTERED_LOCKET -> { actor.cover(); yield new LocketScene(stage, actor); }
                case FROSTBITTEN_DYE -> { actor.cover(); yield new FrostScene(stage, actor, Loot.stack(s.id)); }
                case SCATHA -> { actor.hold(tool); actor.cover(); yield new ScathaScene(stage, actor, Loot.stack(s.id)); }
                default -> throw new IllegalStateException();
            };
            build = aside(scene::build);
        }
        /** the dragon pet: which one it is comes later */
        Play() {
            actor.read(Minecraft.getInstance().player); actor.cover();
            scene = new DragonScene(stage, actor, Loot.stack(Special.DRAGON_LEGENDARY.id), () -> what == Special.DRAGON_LEGENDARY); // the head looks the same for both
            build = aside(scene::build);
        }
        boolean ready() { if (!build.isDone()) return false; build.join(); return stage.send(1.5) && scene.there(); }
        void begin() {
            var p = Minecraft.getInstance().player;
            if ((what.dragon() || what.corpse() || what == Special.SCATHA) && p != null) { actor.read(p); if (what == Special.SCATHA) actor.hold(tool); actor.cover(); if (scene instanceof FrostScene f) f.wear(); } // the armor or the thing in the hand may have changed since it was made
            start = clock();
            sound(false);
        }
        private boolean asked;
        /** late = it was not ready when the scene began: then it starts in the middle, where the picture is */
        void sound(boolean late) {
            if (asked || halted != 0 || !sounds.has(what)) return;
            asked = true;
            short[] pcm = sounds.get(what);
            if (what == Special.SCATHA && actor.bare()) pcm = sounds.bare(pcm); // nothing falls out of an empty hand
            if (pcm == null || NucleusConfig.I.gain() <= 0) return;
            Track t = new Track(id("nucleus/" + what.name().toLowerCase(java.util.Locale.ROOT)), pcm);
            if (late) t.zero.set(start);
            if (Minecraft.getInstance().getSoundManager().play(t) != SoundEngine.PlayResult.NOT_STARTED) track = t;
        }
        /** Another world: the game has stopped every sound. This one comes in again where the picture is. */
        void again() {
            Track old = track;
            if (old == null || closed || stopped != 0 || skipped != 0) return;
            Track t = old.again();
            if (Minecraft.getInstance().getSoundManager().play(t) != SoundEngine.PlayResult.NOT_STARTED) { track = t; old.end(); }
        }
        /** The time of the scene. The sound leads; if it does not come, the picture goes alone. */
        double time() {
            long now = clock();
            if (track == null) return (now - start) / 1e9;
            if (track.zero.get() == 0 && now - start > 350_000_000L) track.zero.compareAndSet(0, now);
            long z = track.zero.get();
            return z == 0 ? 0 : (now - z) / 1e9;
        }
        void close() {
            if (closed) return;
            closed = true;
            if (track != null) track.end();
            Runnable all = () -> { scene.close(); actor.close(); };
            if (build.isDone()) all.run(); else build.handle((a, b) -> { Minecraft.getInstance().execute(all); return null; });
        }
    }

    // ---------------------------------------------------------------- what is played

    private enum Phase { OFF, LOADING, TRICK, PLAY, GAP }
    private static final double BLACK = 0.3, FADE = 0.2, PATIENCE = 6, EARS = 2.5, FAST = 1; // so long the start waits for the sound; FAST = the one that belongs to the last hit
    private Phase phase = Phase.OFF;
    private final Deque<Special> queue = new ArrayDeque<>();
    private Play now, next;
    private Trick trick; // the start of a Nucleus scene
    private Suck suck;   // the start of a scene that comes out of the "???"
    private long since, stopped, skipped;
    private Throwable broken;
    private Object world;
    /** 0 low, 1 middle, 2 as in the films. Only goes down, and stays there until the game is closed. */
    private int level = 2;
    private int slow;

    // The pause menu of singleplayer stops the game and its sounds. Then this clock stands still too, so picture and sound go on together.
    private static long lost, halted;
    /** nanoseconds, without the time in the pause menu */
    static synchronized long clock() { long h = halted; return (h != 0 ? h : System.nanoTime()) - lost; }
    private static synchronized void pause(Minecraft mc) {
        boolean p = mc.isPaused() && mc.gui.isPausing(); // the sounds stop when the first becomes true, and go on when the second becomes false
        if (p == (halted != 0)) return;
        if (p) { halted = System.nanoTime(); return; }
        lost += System.nanoTime() - halted;
        halted = 0;
        if (mc.gui.screen() != null) mc.getSoundManager().resume(); // from the pause menu into another menu: the game itself only does this when the last menu closes
    }

    private double passed() { return (clock() - since) / 1e9; }
    private void go(Phase p) { phase = p; since = clock(); }

    @Override public boolean begin(Loot loot) {
        Minecraft mc = Minecraft.getInstance();
        if (phase != Phase.OFF) clean();
        shown = false;
        if (problems >= 3 || loot.play.isEmpty() || mc.player == null || mc.gui.hud.isHidden()) return false;
        boolean direct = loot.play.contains(Special.SCATHA); // no drops before it and no "???", its first picture is the last hit
        if (direct) { if (noTunnel) return false; tool = loot.tool(); }
        queue.clear();
        queue.addAll(EnumSet.copyOf(loot.play));
        hear.addAll(loot.play);
        broken = null; stopped = skipped = 0; slow = 0;
        wanted = System.currentTimeMillis();
        try {
            load();
            Special first = queue.poll();
            next = play(first);
            double[] card = first.dragon() || first.corpse() ? NucleusShow.card() : null;
            if (direct) { } else if (card == null) trick = new Trick(System.nanoTime()); else suck = new Suck(card);
        } catch (Throwable t) { problem(t); clean(); return false; }
        go(Phase.LOADING);
        try { advance(); hush(); } catch (Throwable t) { problem(t); clean(); return false; }
        return true;
    }
    private boolean shown;
    @Override public boolean seen() { return shown; }
    @Override public void stop() {
        if (phase == Phase.OFF || stopped != 0) return;
        if (phase != Phase.PLAY) { clean(); return; }
        stopped = clock();
        if (now.track != null) now.track.fadeOut();
    }
    /** Only the scene that plays now, or that is about to play. */
    @Override public boolean skip() {
        if (phase == Phase.OFF || stopped != 0) return false;
        if (skipped != 0) return true;
        boolean more = !queue.isEmpty() || phase == Phase.PLAY && next != null;
        if (!more) return false;
        try {
            if (phase == Phase.PLAY) {
                if (next == null) next = play(queue.poll());
                skipped = clock();
                if (now.track != null) now.track.fadeOut();
            } else {
                Play p = next;
                next = null;
                p.close();
                next = play(queue.poll());
            }
        } catch (Throwable t) { broken = t; }
        return true;
    }
    @Override public boolean holdsDrops() { return stopped == 0 && (phase == Phase.LOADING || phase == Phase.TRICK && (suck != null ? !suck.has() || passed() < Suck.CRACK : passed() < Trick.DARK)); }
    @Override public void tremble(int i, double[] xy) { if (phase == Phase.TRICK && suck == null) Trick.tremble(passed(), i, Minecraft.getInstance().getWindow().getHeight(), xy); }

    private void problem(Throwable t) {
        problems++;
        System.err.println("[sadecebar_drills] a cutscene ended because of a problem, the drops are shown as always:");
        t.printStackTrace();
    }

    /** Gives everything of the scenes back. */
    private void clean() {
        phase = Phase.OFF;
        queue.clear();
        stopped = skipped = 0;
        for (Play p : new Play[]{now, next}) if (p != null) try { p.close(); } catch (Throwable t) { problem(t); }
        now = next = null;
        if (trick != null) trick.close();
        if (suck != null) suck.close();
        trick = null; suck = null;
        freePicture();
        if (stage != null && early == null) stage.shrink();
        quiet(1);
    }

    /** Where the player is: there everything that could be needed is loaded early. */
    public static void tick(Minecraft mc, boolean inHollows, boolean inEnd, boolean inShaft) { if (inShaft && NucleusConfig.I.corpse) I.shaft = System.currentTimeMillis(); I.ticked(mc, inHollows, inEnd); }

    private void ticked(Minecraft mc, boolean inHollows, boolean inEnd) {
        long t = System.currentTimeMillis();
        boolean moved = mc.level != world && now != null;
        world = mc.level;
        try {
            NucleusConfig c = NucleusConfig.I;
            pause(mc);
            if (c.enabled && c.claw) PetHeads.look(mc);
            boolean run = inHollows && c.enabled && (c.claw || c.jade || c.alloy), dragon = inEnd && (c.dragon || c.dragonDrops), corpse = t - shaft < 2000, pet = inHollows && c.scatha || t - petAt < 2000;
            tunnel = inHollows && c.scatha && c.scathaScene || t - tunnelAt < 2000;
            if (phase != Phase.OFF || run || dragon || corpse || pet) wanted = t;
            if (pet) hearSmall = true;
            if (tunnel) hear.add(Special.SCATHA);
            if (run) hear.addAll(Special.NUCLEUS);
            if (dragon || fight) { hearSmall = true; if (c.dragon || fight) hear.addAll(Special.DRAGON); }
            if (corpse) { hearSmall = true; for (Special s : Special.CORPSE) if (c.wants(s)) hear.add(s); }
            if (problems < 3 && t - wanted < IDLE && mc.level != null) load(); else if (phase == Phase.OFF) sleep();
            if (phase == Phase.OFF) { if (problems < 3) prepare(mc); return; }
            if (broken != null) throw broken;
            if (moved) now.again(); // nothing ends it here: damage, menus, chat, death, F1 and another world or server
            advance();
            if (phase == Phase.TRICK && suck != null && !suck.has() && passed() >= Suck.CRACK - 0.05) suck.take();
            hush();
        } catch (Throwable e) { problem(e); end(); }
    }
    private void end() { boolean tell = stopped == 0; clean(); if (tell) NucleusShow.over(); }

    /** Goes on to the next part when it is time. Called with every tick and every picture. */
    private void advance() {
        if (stopped != 0) { if (clock() - stopped > FADE * 1e9) clean(); return; }
        switch (phase) {
            case LOADING -> {
                boolean direct = trick == null && suck == null;
                if (loaded && next.ready() && (sounds.has(next.what) || passed() > (direct ? FAST : EARS))) { if (direct) play(); else { go(Phase.TRICK); cracked = false; } }
                else if (direct && passed() > FAST * 2) end(); // the moment is over: the card at once
                else if (passed() > PATIENCE) throw new IllegalStateException("it took too long to load " + next.what);
            }
            case TRICK -> {
                if (!cracked && passed() >= (suck != null ? Suck.CRACK : Trick.CRACK) - 0.012) crack();
                if (passed() >= (suck != null ? Suck.END : Trick.END) && next.ready()) play(); else if (passed() > PATIENCE) throw new IllegalStateException("it took too long to load " + next.what);
            }
            case PLAY -> {
                if (next == null && !queue.isEmpty() && now.time() > 1 && Minecraft.getInstance().player != null) next = play(queue.poll()); // the next one gets ready while this one plays
                if (next != null) next.ready();
                now.sound(true);
                if (skipped == 0 ? now.time() < now.scene.until() : clock() - skipped < FADE * 1e9) return;
                now.close();
                now = null;
                skipped = 0;
                if (next == null) end(); else go(Phase.GAP);
            }
            case GAP -> { if (passed() >= BLACK && next.ready()) play(); else if (passed() > PATIENCE) throw new IllegalStateException("it took too long to load " + next.what); }
            case OFF -> { }
        }
    }
    private void play() {
        now = next;
        next = null;
        if (trick != null) { trick.close(); trick = null; }
        if (suck != null) { suck.close(); suck = null; }
        go(Phase.PLAY);
        shown = true;
        now.begin();
    }

    private void crack() {
        cracked = true;
        short[] pcm = suck != null ? sounds.small(Sounds.SUCK) : sounds.crack();
        if (pcm != null && pcm.length > 0 && NucleusConfig.I.gain() > 0) Minecraft.getInstance().getSoundManager().play(new Track(id("nucleus/crack"), pcm));
    }

    // ---- the "???"

    private Track shaking;
    private void small(String name, boolean keep) {
        short[] pcm = sounds.small(name);
        if (pcm == null || pcm.length == 0 || NucleusConfig.I.gain() <= 0) return;
        Track t = new Track(id("nucleus/" + name), pcm);
        if (Minecraft.getInstance().getSoundManager().play(t) != SoundEngine.PlayResult.NOT_STARTED && keep) shaking = t;
    }
    /** true = it begins to shake, false = it is gone */
    public static void mystery(boolean on) { if (I.shaking != null) { I.shaking.end(); I.shaking = null; } if (on) I.small(Sounds.MYSTERY, true); }
    /** The wheels with the loot of a corpse. false = not loaded. */
    public static boolean roll(boolean hidden) { String n = hidden ? Sounds.ROLL_HIDDEN : Sounds.ROLL; if (!I.sounds.smallReady()) return false; I.small(n, false); return true; }
    /** It opens and shows something: 0 small, 1 bigger, 2 biggest. */
    public static void opened(int effect) { I.small(Sounds.OPEN + Math.max(0, Math.min(2, effect)), false); }

    // ---------------------------------------------------------------- the other sounds of the game

    private float hushed = 1;
    private boolean cracked;
    /** They go away while the drops tremble, stay far away during the scene, and come back at its end. */
    private void hush() {
        boolean heard = NucleusConfig.I.gain() > 0 && (now != null ? now.track != null : next == null || sounds.get(next.what) != null); // a silent scene takes no other sound away
        double k = !heard ? 1 : switch (phase) {
            case OFF -> 1;
            case LOADING -> suck != null ? 0 : 1; // everything goes silent at once
            case TRICK -> suck != null ? 0 : 1 - dev.sadecebar.drills.nucleus.stage.K.soft(passed(), 0, Trick.CRACK - 0.05);
            case GAP -> 0.15;
            case PLAY -> stopped != 0 ? 1 : !queue.isEmpty() || next != null ? 0.15 : 0.15 + 0.85 * dev.sadecebar.drills.nucleus.stage.K.soft(now.time(), now.scene.until() - 0.6, now.scene.until());
        };
        quiet((float) k);
    }
    private void quiet(float k) {
        if (k == hushed) return;
        hushed = k;
        var m = Minecraft.getInstance().getSoundManager();
        for (SoundSource s : SoundSource.values()) if (s != SoundSource.MASTER) m.updateCategoryVolume(s, k);
    }

    // ---------------------------------------------------------------- the picture

    private GpuTexture out;
    private GpuTextureView outView;
    private long drawn;
    private double drawnAt = -1;

    private void freePicture() { if (outView != null) outView.close(); if (out != null) out.close(); outView = null; out = null; drawnAt = -1; }

    /** Every picture of the game: decides what is to be seen, and asks for it. */
    private void extract(GuiGraphicsExtractor g) {
        if (phase == Phase.OFF || broken != null) return;
        try {
            pause(Minecraft.getInstance());
            advance();
            if (phase == Phase.OFF || phase == Phase.LOADING) return;
            int w = g.guiWidth(), h = g.guiHeight();
            double black = switch (phase) { case TRICK -> suck != null ? passed() > Suck.DARK ? 1 : 0 : Trick.dark(passed()); case GAP -> 1; case PLAY -> next != null || !queue.isEmpty() ? 1 : 0; default -> 0; };
            if (stopped != 0) black = 0;
            if (black > 0) g.fill(0, 0, w, h, (int) Math.round(black * 255) << 24);
            boolean show = phase == Phase.PLAY || phase == Phase.TRICK && (suck != null ? suck.has() && passed() >= Suck.CRACK - 0.02 && passed() <= Suck.DARK : passed() > Trick.CRACK);
            if (show) Minecraft.getInstance().gameRenderer.gameRenderState().guiRenderState.addPicturesInPictureState(new State(w, h));
        } catch (Throwable t) { broken = t; }
    }

    /** 0..1: how much of the scene can be seen, it fades at its end and when it is stopped */
    private double visible() { return phase != Phase.PLAY ? 0 : stopped != 0 ? Math.max(0, 1 - (clock() - stopped) / 1e9 / FADE) : 1 - dev.sadecebar.drills.nucleus.stage.K.soft(now.time(), now.scene.until() - 0.5, now.scene.until()); }
    /** The same for a scene that covers the hearts of the player, and after which they still have to be seen. */
    public static double covers() { return I.phase == Phase.PLAY && I.broken == null && I.now.what == Special.SCATHA ? I.visible() : 0; }

    /** The whole screen, in GUI pixels. */
    record State(int x1, int y1) implements PictureInPictureRenderState {
        @Override public int x0() { return 0; }
        @Override public int y0() { return 0; }
        @Override public float scale() { return 1; }
        @Override public ScreenRectangle scissorArea() { return null; }
        @Override public ScreenRectangle bounds() { return PictureInPictureRenderState.getBounds(0, 0, x1, y1, null); }
    }

    private static final class Canvas extends PictureInPictureRenderer<State> {
        @Override public Class<State> getRenderStateClass() { return State.class; }
        @Override protected String getTextureLabel() { return "sadecebar cutscene"; }
        @Override protected void renderToTexture(State s, PoseStack p, SubmitNodeCollector c) {}
        @Override public void prepare(State s, GuiRenderState gui, FeatureRenderDispatcher f, int guiScale) {
            if (I.broken != null || I.phase == Phase.OFF) return;
            try { I.paint(s, gui); } catch (Throwable t) { I.broken = t; }
        }
    }

    private void paint(State s, GuiRenderState gui) {
        var win = Minecraft.getInstance().getWindow();
        int w = win.getWidth(), h = win.getHeight();
        if (w < 16 || h < 16) return;
        double k = Math.min(1, Math.min(1440.0 / h, 3440.0 / w)); // more points than that nobody sees in a moving picture
        w = Math.max(16, (int) Math.round(w * k)); h = Math.max(16, (int) Math.round(h * k));
        if (out == null || out.getWidth(0) != w || out.getHeight(0) != h) {
            freePicture();
            out = RenderSystem.getDevice().createTexture("sadecebar cutscene", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
            outView = RenderSystem.getDevice().createTextureView(out);
        }
        long t = System.nanoTime();
        if (drawnAt < 0 || t - drawn > 6_500_000L) { // up to 150 pictures per second are enough
            NucleusConfig c = NucleusConfig.I;
            stage.size(w, h, c.quality == 0 ? 0 : c.quality == 1 ? level : 2);
            var e = RenderSystem.getDevice().createCommandEncoder();
            if (phase == Phase.TRICK && suck != null) suck.draw(e, stage, passed(), c.calm, outView);
            else if (phase == Phase.TRICK) trick.draw(e, stage, passed(), outView);
            else {
                now.scene.calm = c.calm; now.scene.low = c.quality == 0 || c.quality == 1 && level == 0; now.scene.shakeSetting = c.shake / 10.0;
                now.scene.draw(e, drawnAt = Math.max(0, Math.min(now.scene.until(), now.time())), outView);
                if (c.quality == 1) watch();
            }
            drawn = t;
            last = (System.nanoTime() - t) / 1e6;
            pictureCount++;
        }
        long end = stopped != 0 ? stopped : skipped; // after a skip the black below is seen, and then the next scene
        double a = end == 0 ? 1 : Math.max(0, 1 - (clock() - end) / 1e9 / FADE);
        int c = (int) Math.round(a * 255);
        gui.addBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, TextureSetup.singleTexture(outView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                new Matrix3x2f(), 0, 0, s.x1, s.y1, 0, 1, 1, 0, c << 24 | c << 16 | c << 8 | c, null));
    }

    /** Too slow for this graphics card? Then fewer points and a simpler light, after about a quarter of a second. */
    private void watch() {
        double g = stage.gpuMillis;
        if (level == 0 || g <= 0) return;
        slow = Math.max(0, slow + (g > 34 ? 4 : g > (level == 2 ? 16 : 22) ? 1 : -1));
        if (slow >= 24) { level--; slow = 0; }
    }

    // ---------------------------------------------------------------- only for tests
    private static double last;
    private static int pictureCount;
    /** milliseconds of the last picture on the processor, on the graphics card, and how many there were */
    public static double[] cost() { return new double[]{last, I.stage == null ? -1 : I.stage.gpuMillis, pictureCount}; }
    public static String look() { return I.phase + " " + (I.now == null ? "-" : I.now.what + String.format(java.util.Locale.ROOT, " %.3f", I.now.time())) + " level " + I.level + " loaded " + I.loaded + " problems " + I.problems; }
    public static void newPacks() { I.packsChanged = true; }
    public static double trick() { return I.phase == Phase.TRICK ? I.passed() : -1; }
    public static String sounds() {
        StringBuilder b = new StringBuilder();
        for (Special x : Special.values()) { short[] p = I.sounds.get(x); b.append(x).append(I.sounds.has(x) ? p == null ? " silent, " : String.format(java.util.Locale.ROOT, " %.2f s, ", p.length / 2.0 / Track.RATE) : " not ready, "); }
        Track k = I.now == null ? null : I.now.track;
        return b + (k == null ? "no track" : String.format(java.util.Locale.ROOT, "track began %.1f ms after the picture, volume %.2f", k.zero.get() == 0 ? -1 : (k.zero.get() - I.now.start) / 1e6, k.getVolume())) + String.format(java.util.Locale.ROOT, ", other sounds at %.2f", I.hushed);
    }
    public static String early() { return (I.fight ? "fight " : "") + (I.early == null ? "none" : I.early.build.isDone() ? "built" : "building"); }
    public static long memory() { return (I.stage == null ? 0 : I.stage.memory()) + (I.out == null ? 0 : (long) I.out.getWidth(0) * I.out.getHeight(0) * 4); }
}
