package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.shards.ShardData.Recipe;
import dev.sadecebar.drills.shards.ShardData.Shard;
import dev.sadecebar.drills.shards.ShardTree.Node;
import dev.sadecebar.drills.shards.ShardTree.Way;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The whole plan for all targets: what to hunt, what to fuse in which order, and how long it takes. Never changes after it was made. */
public final class ShardPlan {
    /** need: how many shards are wanted, own ones included. */
    public record Goal(String shard, int need) {}
    /** tree: how the missing ones are made, null when nothing is missing. */
    public record Target(Shard shard, int need, int have, Node tree, double hours) {
        public int missing() { return Math.max(0, need - have); }
    }
    public record Hunt(Shard shard, int have, int need, double perHour, double hours) {
        public int left() { return Math.max(0, need - have); }
    }
    /** crafts: how often. made: how many come out. loop: one of several fusions that feed each other and are done in turns. */
    public record Fuse(Recipe recipe, Shard out, int crafts, int made, boolean loop) {}

    /** Shards out of the Hunting Box that go into fusions. */
    public record Use(Shard shard, int count) {}

    public final List<Target> targets = new ArrayList<>();
    /** Slowest first. */
    public final List<Hunt> hunts = new ArrayList<>();
    /** In the order they have to be done. */
    public final List<Fuse> fuses = new ArrayList<>();
    public final List<Use> uses = new ArrayList<>();
    /** Needed, but there is no known way to get them. */
    public final List<Shard> impossible = new ArrayList<>();
    /** Without the impossible ones. */
    public double hours, fuseHours;
    public final ShardSolver solver;
    private final ShardData data;

    /**
     * owned: shard id -> amount in the Hunting Box. maxed: shards whose attribute is at level 10.
     * Slow the first time for a set of stats, not for the game thread.
     */
    public ShardPlan(ShardSolver solver, List<Goal> goals, Map<String, Integer> owned, Collection<String> maxed) {
        this.solver = solver;
        data = solver.data;
        Map<Integer, Double> stock = new LinkedHashMap<>();
        owned.forEach((id, n) -> { Shard s = data.get(id); if (s != null && n > 0) stock.merge(s.index, (double) n, Double::sum); });
        Set<Integer> free = new HashSet<>();
        for (String id : maxed) if (data.get(id) != null) free.add(data.get(id).index);

        // every target keeps its own shards first, so no other target can use them up
        Map<Shard, int[]> wanted = new LinkedHashMap<>();
        for (Goal g : goals) if (data.get(g.shard) != null) wanted.computeIfAbsent(data.get(g.shard), k -> new int[2])[0] += Math.max(0, g.need);
        wanted.forEach((s, n) -> {
            n[1] = (int) Math.min(n[0], stock.getOrDefault(s.index, 0.0));
            if (n[1] > 0) stock.merge(s.index, (double) -n[1], Double::sum);
        });

        // using other fusions is a clever guess and can be worse in the end, so both ways are worked out
        List<Node> best = null;
        double bestHours = 0;
        for (boolean others : new boolean[]{true, false}) {
            List<Node> trees = new ArrayList<>();
            wanted.forEach((s, n) -> trees.add(n[0] > n[1] ? ShardTree.build(solver, s.index, n[0] - n[1]) : null));
            ShardOwned use = new ShardOwned(solver, new LinkedHashMap<>(stock), free, trees.stream().filter(t -> t != null).toList());
            double h = 0;
            for (int i = 0; i < trees.size(); i++) if (trees.get(i) != null) {
                trees.set(i, use.use(trees.get(i), others));
                h += ShardTree.hours(solver, trees.get(i));
            }
            if (best == null || h < bestHours) { best = trees; bestHours = h; }
        }
        int k = 0;
        for (Map.Entry<Shard, int[]> e : wanted.entrySet()) {
            Node t = best.get(k++);
            targets.add(new Target(e.getKey(), e.getValue()[0], e.getValue()[1], t, t == null ? 0 : ShardTree.hours(solver, t)));
        }
        lists();
    }

    /** One fusion of one tree, with the fusions that wait for its result. */
    private static final class Job {
        final Kind kind;
        final double crafts;
        final List<Job> next = new ArrayList<>();
        int waits;
        Job(Kind kind, double crafts) { this.kind = kind; this.crafts = crafts; }
    }
    /** The same fusion in several places becomes one step. a is the smaller number, so the order of the two parts does not matter. */
    private record Kind(int out, int a, int b, int amount, boolean loop) {
        static Kind of(int out, Recipe r, boolean loop) { return new Kind(out, Math.min(r.a(), r.b()), Math.max(r.a(), r.b()), r.amount(), loop); }
    }

    /** One hunting list and one list of fusions out of all trees. */
    private void lists() {
        Map<Integer, double[]> ends = new LinkedHashMap<>(); // {hunt, owned}
        Map<Kind, List<Job>> jobs = new LinkedHashMap<>();
        Map<Kind, Recipe> recipes = new HashMap<>();
        for (Target t : targets) if (t.tree != null) walk(t.tree, null, ends, jobs, recipes);
        ends.forEach((i, n) -> { if (n[1] > 0) uses.add(new Use(data.shards.get(i), (int) Math.ceil(n[1]))); });
        uses.sort(Comparator.comparingInt((Use u) -> -u.count).thenComparing(u -> u.shard.name));
        for (Target t : targets) {
            if (t.have > 0) ends.computeIfAbsent(t.shard.index, i -> new double[2])[1] += t.have;
        }
        ends.forEach((i, n) -> {
            Shard s = data.shards.get(i);
            if (n[0] <= 0 && solver.choice[i] != null) return; // fully owned and normally fused: nothing to hunt
            double h = n[0] <= 0 ? 0 : n[0] * solver.hunt(i);
            if (Double.isInfinite(h)) { impossible.add(s); return; }
            hunts.add(new Hunt(s, (int) n[1], (int) (n[0] + n[1]), solver.rate[i], h));
            hours += h;
        });
        hunts.sort(Comparator.comparingDouble((Hunt h) -> -h.hours).thenComparing(h -> h.shard.name));

        double crafts = 0;
        while (!jobs.isEmpty()) {
            // a step comes when all its parts are there; if that is true for no step, one is done in two rounds
            Kind pick = null;
            long most = 0;
            for (Map.Entry<Kind, List<Job>> e : jobs.entrySet()) {
                long ready = e.getValue().stream().filter(j -> j.waits == 0).count();
                if (ready == e.getValue().size()) { pick = e.getKey(); break; }
                if (ready > most) { most = ready; pick = e.getKey(); }
            }
            if (pick == null) break; // cannot happen, a tree always has an end
            double c = 0;
            for (Job j : List.copyOf(jobs.get(pick))) if (j.waits == 0) {
                c += j.crafts;
                for (Job n : j.next) n.waits--;
                jobs.get(pick).remove(j);
            }
            if (jobs.get(pick).isEmpty()) jobs.remove(pick);
            if (c <= 0) continue;
            Recipe r = recipes.get(pick);
            crafts += c;
            fuses.add(new Fuse(r, data.shards.get(pick.out), (int) c, (int) Math.floor(ShardSolver.snap(c * solver.amount(r))), pick.loop));
        }
        fuseHours = crafts * solver.penalty;
        hours += fuseHours;
    }

    /** Collects what a tree needs, parts first. before: the fusion this one is a part of. */
    private static void walk(Node n, List<Job> before, Map<Integer, double[]> ends, Map<Kind, List<Job>> jobs, Map<Kind, Recipe> recipes) {
        if (n.way == Way.HUNT || n.way == Way.OWNED) { ends.computeIfAbsent(n.shard, i -> new double[2])[n.way == Way.HUNT ? 0 : 1] += n.quantity; return; }
        List<Job> mine = new ArrayList<>();
        if (n.way == Way.FUSE) mine.add(job(n.shard, n.recipe, n.crafts, false, recipes));
        if (n.way == Way.LOOP) for (ShardTree.Step s : n.steps) mine.add(job(s.out(), s.recipe(), n.crafts / n.steps.size(), true, recipes));
        for (Job j : mine) if (before != null) for (Job b : before) { j.next.add(b); b.waits++; }
        if (n.start != null) walk(n.start, mine, ends, jobs, recipes);
        for (Node p : n.parts) walk(p, n.way == Way.SPLIT ? before : mine, ends, jobs, recipes);
        for (Job j : mine) jobs.computeIfAbsent(j.kind, k -> new ArrayList<>()).add(j);
    }

    private static Job job(int out, Recipe r, double crafts, boolean loop, Map<Kind, Recipe> recipes) {
        Kind k = Kind.of(out, r, loop);
        recipes.putIfAbsent(k, r);
        return new Job(k, crafts);
    }

    // ---------------------------------------------------------------- small helpers for all views

    /** "2h 54m", "8m", "25s" */
    public static String time(double hours) {
        if (Double.isInfinite(hours) || Double.isNaN(hours)) return "?";
        long s = Math.round(hours * 3600);
        if (s < 60) return s + "s";
        long m = Math.round(s / 60.0);
        return m < 60 ? m + "m" : m < 1440 ? m / 60 + "h" + (m % 60 == 0 ? "" : " " + m % 60 + "m") : m / 1440 + "d" + (m % 1440 / 60 == 0 ? "" : " " + m % 1440 / 60 + "h");
    }

    /** "5x Howling Spirit + 5x Hideonleaf -> 2x Hideoncave" */
    public String text(Fuse f) {
        Shard a = data.shards.get(f.recipe.a()), b = data.shards.get(f.recipe.b());
        return a.fuse + "x " + a.name + " + " + b.fuse + "x " + b.name + " -> " + f.recipe.amount() + "x " + f.out.name;
    }

    /** Shards still needed for an attribute: the whole way to this level, without what was already used. Owned ones are not taken off here. */
    public static int need(ShardData d, Shard s, int level, int used) { return Math.max(0, d.total(s.rarity, level) - used); }
}
