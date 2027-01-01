package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.shards.ShardData.Recipe;
import dev.sadecebar.drills.shards.ShardData.Shard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The cheapest way (in hours) to get one of every shard. Ported from SkyShards (fusionMath.ts, shardData.ts and
 * minCostSolver.ts, MIT License, Copyright (c) 2026 Campion); the order of the calculations is kept, so the results are the same.
 */
public final class ShardSolver {
    private static final double KRAKEN_DOWNTIME = 25, TOLERANCE = 1e-10, PINNED_LOOP = 1e10;
    private static final String KRAKEN = "L15", SHINYFISH = "L23", CHAMELEON = "L4";
    private static final double[] KUUDRA_SECONDS = {0, 60, 60, 60, 60, 100}, KUUDRA_SHARDS = {0, 1, 1, 1, 1.25, 1.5};

    public final ShardData data;
    public final ShardStats stats;
    /** Fusions the player picked: shard index -> recipe, or null for hunting it. */
    public final Map<Integer, Recipe> pinned;
    public final double crocodile, penalty;
    /** My shards per hour, and the cost of one shard in hours (infinite = no way to get it). */
    public final double[] rate, cost;
    /** The best fusion, or null = hunt it. */
    public final Recipe[] choice;
    /** Fusions that need each other's results. Only possible with Crocodile or pinned fusions. */
    public final List<int[]> loops;
    private double[] exclusive;
    private ShardSolver plain;

    public ShardSolver(ShardData data, ShardStats stats, Map<Integer, Recipe> pinned) {
        this.data = data;
        this.stats = stats.clone();
        this.pinned = new HashMap<>(pinned);
        crocodile = 1 + 2 * stats.crocodile / 100.0;
        penalty = stats.fuseSeconds / 3600;
        rate = rates(data, stats);
        cost = new double[rate.length];
        choice = new Recipe[rate.length];
        solve();
        loops = stats.crocodile > 0 || !pinned.isEmpty() ? findLoops() : List.of();
    }

    /** The same rates, but as if there was no Crocodile and nothing pinned. */
    private ShardSolver(ShardSolver from) {
        data = from.data; stats = from.stats; pinned = Map.of(); crocodile = 1; penalty = from.penalty; rate = from.rate;
        cost = new double[rate.length];
        choice = new Recipe[rate.length];
        solve();
        loops = List.of();
    }
    ShardSolver withoutCrocodile() { return plain == null ? plain = new ShardSolver(this) : plain; }

    // ---------------------------------------------------------------- rates

    static double[] rates(ShardData data, ShardStats p) {
        double tiamat = 1 + 5 * p.tiamat / 100.0, serpent = 1 + 2 * p.seaSerpent / 100.0 * tiamat;
        double python = 5 * p.python / 100.0 * serpent, cobra = p.kingCobra / 100.0 * serpent;
        double[] all = new double[data.shards.size()];
        for (Shard s : data.shards) {
            double r = s.rate;
            if (s.id.equals(KRAKEN) && r == 0 && p.kuudraTier > 0 && p.kuudraTier < KUUDRA_SECONDS.length)
                r = KUUDRA_SHARDS[p.kuudraTier] * (3600 / (KUUDRA_SECONDS[p.kuudraTier] + KRAKEN_DOWNTIME));
            if (r > 0) {
                if (p.noWoodenBait && s.woodenBait) r *= s.id.equals(SHINYFISH) ? 0.1 : 0.05;
                if (!s.noFortune) {
                    double fortune = p.fortune + switch (s.rarity) {
                        case COMMON -> 2 * p.newt; case UNCOMMON -> 2 * p.salamander; case RARE -> p.lizardKing; case EPIC -> p.leviathan; case LEGENDARY -> 0;
                    };
                    if (s.blackHole) {
                        if (s.blackHoleSpeed) r *= 1 + python;
                        fortune *= 1 + cobra;
                    }
                    r = r * (1 + fortune / 100);
                }
            }
            all[s.index] = p.noChameleon && s.id.equals(CHAMELEON) ? 0 : r;
        }
        return all;
    }

    public double hunt(int shard) { return rate[shard] <= 0 ? Double.POSITIVE_INFINITY : 1 / rate[shard]; }

    /** How many come out of one fusion on average. */
    public double amount(Recipe r) { return r.reptile() ? r.amount() * crocodile : r.amount(); }

    /** Hours for one shard out of this fusion. */
    public double cost(Recipe r) { return (cost[r.a()] * data.shards.get(r.a()).fuse + cost[r.b()] * data.shards.get(r.b()).fuse + penalty) / amount(r); }

    /** Removes the tiny errors of decimal numbers, so 10.000000000000002 fusions are 10. */
    static double snap(double v) {
        if (Double.isInfinite(v) || Double.isNaN(v)) return v;
        double r = Math.floor(v + 0.5);
        return Math.abs(v - r) <= 1e-12 * Math.max(1, Math.abs(v)) ? r : v;
    }
    static double crafts(double quantity, double amount) { return Math.ceil(snap(quantity / amount)); }

    // ---------------------------------------------------------------- the cheapest way

    /** Starts with hunting, then looks at every fusion again whenever one of its parts got cheaper, until nothing changes. */
    private void solve() {
        int n = rate.length;
        for (int i = 0; i < n; i++) cost[i] = hunt(i);
        pinned.forEach((i, r) -> { if (r != null) choice[i] = r; });
        if (!pinned.isEmpty()) for (int[] loop : findLoops()) { // a pinned loop without any other way in still needs a price to start with
            boolean all = true;
            for (int i : loop) all &= cost[i] == Double.POSITIVE_INFINITY || cost[i] == 0;
            if (all) for (int i : loop) cost[i] = PINNED_LOOP;
        }
        int[][] usedFor = usedFor(data);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        boolean[] waiting = new boolean[n];
        for (int i = 0; i < n; i++) { queue.add(i); waiting[i] = true; }
        while (!queue.isEmpty()) {
            int out = queue.poll();
            waiting[out] = false;
            double before = cost[out], best = before;
            Recipe old = choice[out], pick = old;
            boolean change;
            if (pinned.containsKey(out)) {
                pick = pinned.get(out);
                best = pick == null ? hunt(out) : cost(pick);
                change = pick == null ? Math.abs(best - before) > TOLERANCE : best < before - TOLERANCE || !pick.same(old);
            } else {
                for (Recipe r : data.recipes[out]) {
                    double c = cost(r);
                    if (c < best - TOLERANCE) { best = c; pick = r; }
                }
                change = best < before - TOLERANCE || pick != old;
            }
            if (!change) continue;
            cost[out] = best;
            choice[out] = pick;
            for (int d : usedFor[out]) if (!waiting[d]) { waiting[d] = true; queue.add(d); }
        }
    }

    private static ShardData usedForData;
    private static int[][] usedForCache;
    /** For every shard: what it can be fused into. */
    private static synchronized int[][] usedFor(ShardData data) {
        if (data == usedForData) return usedForCache;
        int n = data.shards.size();
        List<List<Integer>> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(new ArrayList<>());
        int[] last = new int[n];
        java.util.Arrays.fill(last, -1);
        for (int out = 0; out < n; out++) for (Recipe r : data.recipes[out]) {
            if (last[r.a()] != out) { last[r.a()] = out; l.get(r.a()).add(out); }
            if (last[r.b()] != out) { last[r.b()] = out; l.get(r.b()).add(out); }
        }
        int[][] a = new int[n][];
        for (int i = 0; i < n; i++) a[i] = l.get(i).stream().mapToInt(Integer::intValue).toArray();
        usedForData = data;
        return usedForCache = a;
    }

    // ---------------------------------------------------------------- loops (Tarjan)

    private List<int[]> findLoops() {
        List<int[]> found = new ArrayList<>();
        int[] index = new int[choice.length], low = new int[choice.length], next = {1};
        boolean[] on = new boolean[choice.length];
        ArrayDeque<Integer> stack = new ArrayDeque<>();
        for (int i = 0; i < choice.length; i++) if (choice[i] != null && index[i] == 0) connect(i, index, low, next, on, stack, found);
        return found;
    }

    private void connect(int v, int[] index, int[] low, int[] next, boolean[] on, ArrayDeque<Integer> stack, List<int[]> found) {
        index[v] = low[v] = next[0]++;
        stack.push(v);
        on[v] = true;
        for (int w : new int[]{choice[v].a(), choice[v].b()}) {
            if (choice[w] == null) continue;
            if (index[w] == 0) { connect(w, index, low, next, on, stack, found); low[v] = Math.min(low[v], low[w]); }
            else if (on[w]) low[v] = Math.min(low[v], index[w]);
        }
        if (low[v] != index[v]) return;
        List<Integer> group = new ArrayList<>();
        int m;
        do { m = stack.pop(); on[m] = false; group.add(m); } while (m != v);
        if (group.size() > 1 || choice[v].a() == v || choice[v].b() == v) found.add(group.stream().mapToInt(Integer::intValue).toArray());
    }

    // ---------------------------------------------------------------- how hard a shard is to replace

    /** 0 to 1: high when a shard is part of nearly every fusion for something valuable. Such shards are not used up lightly. */
    synchronized double[] exclusive() {
        if (exclusive != null) return exclusive;
        int n = cost.length;
        double[] score = new double[n];
        double top = 0;
        for (double c : cost) if (!Double.isInfinite(c)) top = Math.max(top, c);
        if (top == 0) top = 1;
        for (int out = 0; out < n; out++) {
            if (data.recipes[out].length == 0 || cost[out] <= 0 || Double.isInfinite(cost[out])) continue;
            Map<Integer, List<Recipe>> byAmount = new java.util.LinkedHashMap<>(); // another amount is another kind of fusion
            for (Recipe r : data.recipes[out]) byAmount.computeIfAbsent(r.amount(), k -> new ArrayList<>()).add(r);
            for (Map.Entry<Integer, List<Recipe>> e : byAmount.entrySet()) {
                double weight = cost[out] / top * Math.sqrt(e.getKey());
                int[] uses = new int[n];
                for (Recipe r : e.getValue()) { uses[r.a()]++; if (r.b() != r.a()) uses[r.b()]++; }
                for (int i = 0; i < n; i++) {
                    double part = (double) uses[i] / e.getValue().size();
                    if (uses[i] > 0 && part >= 0.8) score[i] = Math.max(score[i], (part - 0.8) / 0.2 * weight);
                }
            }
        }
        for (int i = 0; i < n; i++) score[i] = Math.min(1, Math.max(0, score[i]));
        return exclusive = score;
    }
}
