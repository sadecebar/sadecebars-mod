package dev.sadecebar.drills.nucleus;

import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;

/**
 * Decides what the player sees after a run, one thing after the other.
 * <pre>
 * a normal run:        the drops -> the chat gets its lines back
 * a Scatha pet:        its cutscene at once -> its card -> the chat gets its lines back
 * a Frozen Corpse:     its loot rolls, the best thing is the "???" and opens; the next corpse waits until this one has been shown
 * with a special drop: the drops without it, like a normal run -> one second later the cutscene -> all drops -> the chat gets its lines back
 * </pre>
 * Nothing of the mod tells which special drop it is before its cutscene has shown it.
 * Whatever goes wrong or stops it, the chat always gets its lines back.
 */
public final class NucleusShow {
    private NucleusShow() {}

    /** The place where the cutscenes connect. */
    public interface Cutscene {
        /** Called once, one second after the drops have appeared. true = the cutscene plays {@link Loot#play} now and calls {@link #over()} when everything has ended, also when it broke. */
        boolean begin(Loot loot);
        /** Ends at once (a short fade is fine). Can be called at any time, and does not call {@link #over()}. */
        void stop();
        /** Skips the cutscene that plays now or comes next. true = another one of this run goes on by itself, false = nothing is left, {@link #stop()} follows. */
        default boolean skip() { return false; }
        /** After begin: has a picture of it been on the screen? */
        default boolean seen() { return true; }
        /** After begin: do the drops still stand on the screen? Asked for every picture. */
        default boolean holdsDrops() { return false; }
        /** The drops of this run have just appeared, a few seconds later its cutscene will be asked for. */
        default void soon(Loot loot) {}
        /** Moves drop number i while it still stands there, in pixels of the screen. */
        default void tremble(int i, double[] xy) {}
    }
    public static Cutscene cutscene;

    enum Phase { NOTHING, DROPS, SCENE, LIST }
    /** Answer to the question if the cutscene takes the screen now. */
    enum Turn { YES, NO, WAIT }

    /** No cutscene is longer, all three together take 55 s. After this time something is wrong. */
    static long LONGEST = 70_000;
    /** seconds: the wheel of the "???" stops */
    public static final double LANDS = Reels.HIDDEN;
    /** So long a cutscene waits for the player to close a menu. */
    static long PATIENCE = 60_000;

    private static Phase phase = Phase.NOTHING;
    private static Loot now;
    private static final Deque<Loot> next = new ArrayDeque<>();
    /** Runs whose cutscene could not begin because a menu was open. */
    private record Later(Loot loot, long since) {}
    private static final Deque<Later> later = new ArrayDeque<>();
    private static final EnumMap<Special, Long> played = new EnumMap<>(Special.class);
    private static long began, ticked;
    private static boolean ended, broken, triedScene, seen;
    private static Runnable after;

    /** Where the "???" stands on the screen now, in pixels of the window: left, top, right, bottom. null = there is none. */
    public static double[] card() { return LootShow.card(); }
    /** A copy of the picture of the drops as they stand there now, and where it is. null = there is none. Who asks has to close it. */
    public static com.mojang.blaze3d.textures.GpuTexture picture(double[] place) { return LootPicture.copy(place); }

    static Phase phase() { return phase; }
    /** What is shown now comes from a Frozen Corpse, not from an example. */
    static boolean ofCorpse() { return now != null && now.corpse != null && !now.test; }
    static boolean inScene() { return phase == Phase.SCENE; }
    /** What is shown now is a Scatha pet. */
    static boolean ofScatha() { return now != null && now.pet != null; }
    /** Its cutscene has not begun, because a menu is open. */
    static boolean scathaWaits() { for (Later l : later) if (l.loot().pet != null) return true; return false; }
    /** A cutscene of such loot plays now or still has to come, or the list after it is on the screen. Then another world or server ends nothing. */
    static boolean lives(java.util.function.Predicate<Loot> of) {
        if ((phase == Phase.SCENE || phase == Phase.LIST && triedScene || phase == Phase.DROPS && !triedScene && wanted(now)) && of.test(now)) return true;
        for (Later x : later) if (of.test(x.loot())) return true;
        for (Loot x : next) if (wanted(x) && of.test(x)) return true;
        return false;
    }

    /** false = nothing is shown for this loot */
    static boolean start(Loot l) {
        if (now != null && now.test && !l.test) { cancel(); after = null; for (Later x : List.copyOf(later)) if (x.loot().test) { later.remove(x); shown(x.loot()); } for (Loot x : List.copyOf(next)) if (x.test) { next.remove(x); shown(x); } } // real drops go before an example
        if ((l.corpse != null || now != null && now.corpse != null) && (phase != Phase.NOTHING || !next.isEmpty())) { next.add(l); return true; } // the loot of two corpses is never mixed: one after the other
        if (phase == Phase.SCENE || phase == Phase.DROPS && !triedScene && wanted(now)) { if (next.size() < 5) next.add(l); return true; } // a cutscene is never lost because of the next run
        return begin(l);
    }

    /** This loot has been on the screen, or never will be. */
    private static void shown(Loot l) {
        if (l == null || l.whenShown == null) return;
        Runnable r = l.whenShown;
        l.whenShown = null;
        try { r.run(); } catch (Throwable t) { NucleusChat.problem("ending a loot", t); }
    }

    /** The list with everything, or the card of a Scatha pet. */
    private static boolean put(Loot l) { return l.pet != null ? ScathaCard.start(l, seen) : LootShow.start(l, true); }
    private static void clear() { LootShow.stop(); ScathaCard.stop(); }

    private static boolean begin(Loot l) {
        clear();
        if (now != l) shown(now);
        now = l; phase = Phase.NOTHING; ended = broken = triedScene = seen = false;
        if (drops(l) && !l.known) try {
            if (LootShow.start(l, false)) {
                phase = Phase.DROPS;
                if (!LootShow.rolls() || !MysterySound.roll(LootShow.shown().mystery())) NucleusSound.drops(LootShow.shown());
                if (wanted(l)) cutscene.soon(l);
                return true;
            }
        } catch (Throwable t) { clear(); phase = Phase.NOTHING; NucleusChat.problem("starting", t); }
        // nothing to show before it: the cutscene at once
        boolean had = wanted(l);
        switch (turn(l)) {
            case YES -> { return true; }
            case WAIT -> { keepForLater(l); now = null; return true; } // the chat waits too
            case NO -> { }
        }
        if (drops(l) && (had || l.known)) try { // the cutscene did not come, so nobody has seen it yet
            if (put(l)) { phase = Phase.LIST; if (l.pet == null) NucleusSound.drops(l); return true; }
        } catch (Throwable t) { clear(); phase = Phase.NOTHING; NucleusChat.problem("starting", t); }
        now = null;
        return false;
    }

    private static boolean drops(Loot l) { return l.pet != null ? NucleusConfig.I.scatha || l.test : l.corpse != null ? NucleusConfig.I.corpse || l.test : l.dragon ? NucleusConfig.I.dragonDrops : NucleusConfig.I.popup; }
    /** What the screen may show of this run before its cutscene. */
    static Loot before(Loot l) { return l.corpse != null && NucleusConfig.I.corpseRoll ? l.veiled() : wanted(l) ? l.before() : l; }
    /** The cutscene of this drop began after this time (or plays now). */
    static boolean played(Special s, long since) { Long t = played.get(s); return t != null && t >= since; }
    private static boolean wanted(Loot l) { return cutscene != null && l != null && !l.play.isEmpty(); }
    /** Nothing may start over a menu. */
    private static boolean free(Minecraft mc) { return mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null && !mc.player.isDeadOrDying(); }

    /** Asked by the drops after one second, and again as long as the answer is WAIT. */
    static Turn turn(Loot l) {
        if (!wanted(l)) return Turn.NO;
        if (!free(Minecraft.getInstance())) return Turn.WAIT;
        triedScene = true;
        boolean yes = false;
        ended = false;
        try { yes = cutscene.begin(l); } catch (Throwable t) { NucleusChat.problem("starting the cutscene", t); try { cutscene.stop(); } catch (Throwable ignored) { } }
        if (!yes) return Turn.NO;
        phase = Phase.SCENE;
        if (!l.test) for (Special s : l.play) played.put(s, System.currentTimeMillis());
        began = ticked = System.currentTimeMillis();
        NucleusGuard.begin(Minecraft.getInstance());
        return Turn.YES;
    }

    private static void keepForLater(Loot l) { if (later.size() < 5) later.add(new Later(l, System.currentTimeMillis())); }

    /** The cutscene still shows the drops of the start. */
    static boolean holding() { if (phase != Phase.SCENE || ended || cutscene == null) return false; try { return cutscene.holdsDrops(); } catch (Throwable t) { sceneProblem(t); return false; } }
    static void tremble(int i, double[] xy) { if (phase == Phase.SCENE && cutscene != null) try { cutscene.tremble(i, xy); } catch (Throwable t) { sceneProblem(t); } }
    private static void sceneProblem(Throwable t) { NucleusChat.problem("the start of the cutscene", t); ended = true; try { cutscene.stop(); } catch (Throwable ignored) { } }

    /** From the cutscene: everything has been shown, or something in it broke. Can be called from everywhere and more than once. */
    public static void over() { ended = true; }

    /** From the drops: their time is up. */
    static void dropsOver() {
        if (phase == Phase.DROPS && !triedScene && wanted(now)) keepForLater(now); // a menu was open the whole time
        done();
    }
    /** From the drops: they can not be drawn. Handled with the next tick, because this comes out of the middle of a picture. */
    static void dropsBroken() { broken = true; }

    /** Another special drop became known while the drops of its run stand on the screen: its cutscene comes, and until then nothing changes. */
    static boolean add(Loot l, Special s) {
        if (l != now || phase != Phase.DROPS || triedScene) return false;
        l.add(s);
        l.sort();
        LootShow.changed();
        return true;
    }

    /** There are cutscenes at all. */
    static boolean scenes() { return cutscene != null; }
    /** It got something with a cutscene while it stands on the screen: the scene gets ready now, and a "???" comes when there is none yet. */
    static void soon(Loot l) {
        if (l != now || phase != Phase.DROPS || !wanted(l)) return;
        LootShow.hide();
        cutscene.soon(l);
    }

    /** Is it on the screen now? Then it is drawn again with what became known since. */
    static boolean changed(Loot l) {
        if (l != now || phase != Phase.DROPS && phase != Phase.LIST) return false;
        LootShow.refresh(phase == Phase.LIST);
        return true;
    }
    /** Its cutscene still has to come, or plays now. */
    static boolean waitsFor(Loot l) { return l == now && (phase == Phase.SCENE || phase == Phase.DROPS && !triedScene && wanted(l)) || next.contains(l) || later.stream().anyMatch(x -> x.loot() == l); }

    /** Something of it may not be seen yet: its "???" is closed, or its cutscene still has to come or plays now. */
    static boolean secret(Loot l) { return waitsFor(l) || l == now && phase == Phase.DROPS && LootShow.closed(); }

    static void tick(Minecraft mc) {
        if (broken) {
            broken = false;
            if (phase == Phase.DROPS && !triedScene && turn(now) == Turn.YES) return;
            if (phase == Phase.DROPS || phase == Phase.LIST) done();
        }
        boolean skipped = NucleusSkip.tick(mc);
        if (phase == Phase.SCENE) {
            long clock = System.currentTimeMillis();
            if (mc.isPaused()) began += clock - ticked; // alone in a world with the pause menu the cutscene waits too
            ticked = clock;
            NucleusGuard.Reason why = ended ? null : NucleusGuard.look(mc);
            if (ended) list(false);
            else if (why != null) stopScene(why);
            else if (skipped) skip();
            else if (clock - began > LONGEST) { NucleusChat.problem("waiting for the end of the cutscene", new IllegalStateException("too long")); stopScene(NucleusGuard.Reason.TOO_LONG); }
        }
        if (!later.isEmpty() && System.currentTimeMillis() - later.peek().since() > PATIENCE) {
            Loot l = later.poll().loot();
            if (later.isEmpty() && next.isEmpty() && phase != Phase.SCENE) NucleusChat.showOver(); // the menu stays open: no cutscene any more, the chat is complete now
            if (phase == Phase.NOTHING) { now = l; triedScene = seen = false; list(true); } else shown(l);
        }
        if (phase == Phase.NOTHING && !later.isEmpty() && free(mc)) { Loot l = later.poll().loot(); if (begin(l)) NucleusChat.showing(); else { shown(l); done(); } }
    }

    /** The player was hurt in a cutscene, or came into another world: it goes on, but the skip button shows up, and after an example no menu opens by itself. */
    static void hurt() { after = null; NucleusSkip.hurt(); }

    /** The skip button is full. With more cutscenes in this run only this one is left out. */
    private static void skip() {
        boolean more = false;
        try { more = cutscene.skip(); } catch (Throwable t) { NucleusChat.problem("skipping the cutscene", t); }
        if (!more) stopScene(NucleusGuard.Reason.SKIP);
    }

    /** Ends the cutscene now: the chat is complete at once, and the drops can be seen for their usual time. */
    static void stopScene(NucleusGuard.Reason why) {
        if (phase != Phase.SCENE) return;
        if (NucleusConfig.I.debug) System.out.println("[sadecebar_drills] nucleus cutscene stopped: " + why);
        if (why.gone) { stop(); return; }
        try { cutscene.stop(); } catch (Throwable t) { NucleusChat.problem("stopping the cutscene", t); }
        if (why != NucleusGuard.Reason.SKIP) after = null; // no menu pops up while something is going on
        if (next.isEmpty() && later.isEmpty()) NucleusChat.showOver(); // with another run behind it the chat still has something to keep
        list(false);
    }

    /** After the cutscene: everything the run gave. Not when that was only the thing the cutscene has just shown (alsoOne = also then). */
    private static void list(boolean alsoOne) {
        phase = Phase.NOTHING;
        ended = false;
        if (triedScene && now != null && now.pet != null) try { seen = cutscene.seen(); } catch (Throwable t) { NucleusChat.problem("ending the cutscene", t); }
        clear();
        if (now != null && drops(now) && (alsoOne || now.pet != null || now.entries.size() > 1)) try {
            if (put(now)) { phase = Phase.LIST; return; }
        } catch (Throwable t) { clear(); NucleusChat.problem("showing the list", t); }
        done();
    }

    /** One run has been shown completely. */
    private static void done() {
        phase = Phase.NOTHING;
        Loot was = now;
        now = null;
        shown(was);
        while (!next.isEmpty()) { Loot l = next.poll(); if (begin(l)) { NucleusChat.showing(); return; } shown(l); }
        if (!later.isEmpty()) return; // the cutscene still has to come, the chat waits for it
        NucleusChat.showOver();
        Runnable r = after;
        after = null;
        if (r != null) try { r.run(); } catch (Throwable t) { NucleusChat.problem("going back to the menu", t); }
    }

    private static void cancel() {
        if (phase == Phase.SCENE && cutscene != null) try { cutscene.stop(); } catch (Throwable t) { NucleusChat.problem("stopping the cutscene", t); }
        clear();
        phase = Phase.NOTHING;
        Loot was = now;
        now = null;
        shown(was);
    }

    /** Ends everything: left the server, or another world while no cutscene is there. */
    static void stop() {
        boolean was = phase != Phase.NOTHING || !later.isEmpty();
        cancel();
        List<Loot> rest = new ArrayList<>(next);
        for (Later l : later) rest.add(l.loot());
        next.clear();
        later.clear();
        for (Loot l : rest) shown(l);
        after = null; ended = broken = false;
        if (was) NucleusChat.showOver();
    }

    /** An example. whenDone runs when it has ended by itself or was skipped. false = real drops are on the screen right now. */
    static boolean test(Loot l, Runnable whenDone) {
        if (phase != Phase.NOTHING && now != null && !now.test || later.stream().anyMatch(x -> !x.loot().test)) return false;
        stop();
        l.test = true;
        boolean shown = start(l);
        if (shown) after = whenDone; else if (whenDone != null) whenDone.run();
        return shown;
    }
}
