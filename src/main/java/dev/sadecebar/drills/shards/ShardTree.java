package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.shards.ShardData.Recipe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** How one shard is made, down to what has to be hunted. Ported from SkyShards (recipeTree.ts and fusionMath.ts, MIT License, Copyright (c) 2026 Campion). */
public final class ShardTree {
    /** HUNT and OWNED are ends. FUSE has two parts. LOOP is a group of fusions that feed each other. SPLIT is one amount from different sources. */
    public enum Way { HUNT, OWNED, FUSE, LOOP, SPLIT }

    public static final class Node {
        public final int shard;
        public final Way way;
        public double quantity, crafts;
        public Recipe recipe;
        /** FUSE: the two parts. LOOP: what has to come from outside. SPLIT: the sources. */
        public List<Node> parts = List.of();
        /** LOOP only: its fusions, and the first few shards that get it going. */
        public List<Step> steps = List.of();
        public Node start;
        Node(int shard, Way way) { this.shard = shard; this.way = way; }

        Node copy() {
            Node n = new Node(shard, way);
            n.quantity = quantity; n.crafts = crafts; n.recipe = recipe; n.steps = steps;
            n.parts = new ArrayList<>();
            for (Node p : parts) n.parts.add(p.copy());
            n.start = start == null ? null : start.copy();
            return n;
        }
    }
    public record Step(int out, Recipe recipe) {}

    private ShardTree() {}

    static Node end(int shard, Way way, double quantity) { Node n = new Node(shard, way); n.quantity = quantity; return n; }

    static Node build(ShardSolver s, int shard, double quantity) {
        Node n = shape(s, shard, s.loops);
        assign(s.data, n, quantity, s.crocodile);
        return n;
    }

    private static Node shape(ShardSolver s, int shard, List<int[]> loops) {
        for (int[] loop : loops) for (int i : loop) if (i == shard) return loop(s, shard, loop);
        Recipe r = s.choice[shard];
        Node n = new Node(shard, r == null ? Way.HUNT : Way.FUSE);
        if (r == null) return n;
        n.recipe = r;
        n.parts = new ArrayList<>(List.of(shape(s, r.a(), loops), shape(s, r.b(), loops)));
        return n;
    }

    private static Node loop(ShardSolver s, int shard, int[] members) {
        Node n = new Node(shard, Way.LOOP);
        n.steps = new ArrayList<>();
        for (int m : members) if (s.choice[m] != null) n.steps.add(new Step(m, s.choice[m]));
        // the loop starts with its cheapest member, made the normal way
        ShardSolver plain = s.withoutCrocodile();
        int first = shard;
        double cheap = price(plain.cost[shard]);
        Set<Integer> inside = new LinkedHashSet<>(), outside = new LinkedHashSet<>();
        for (Step t : n.steps) {
            inside.add(t.out);
            if (price(plain.cost[t.out]) < cheap) { cheap = price(plain.cost[t.out]); first = t.out; }
        }
        n.start = shape(plain, first, List.of());
        assign(s.data, n.start, s.data.shards.get(first).fuse, 1);
        for (Step t : n.steps) for (int i : new int[]{t.recipe.a(), t.recipe.b()}) if (!inside.contains(i)) outside.add(i);
        n.parts = new ArrayList<>();
        for (int i : outside) n.parts.add(shape(plain, i, List.of()));
        return n;
    }
    static double price(double c) { return c == 0 || Double.isNaN(c) ? Double.POSITIVE_INFINITY : c; }

    /** Fills in the amounts from the top down; fusions are rounded up to whole ones. */
    static void assign(ShardData d, Node n, double quantity, double crocodile) {
        n.quantity = quantity;
        if (n.way == Way.FUSE) {
            n.crafts = ShardSolver.crafts(quantity, amount(n.recipe, crocodile));
            assign(d, n.parts.get(0), n.crafts * d.shards.get(n.recipe.a()).fuse, crocodile);
            assign(d, n.parts.get(1), n.crafts * d.shards.get(n.recipe.b()).fuse, crocodile);
        } else if (n.way == Way.LOOP) {
            Recipe made = null;
            for (Step t : n.steps) if (t.out == n.shard) { made = t.recipe; break; }
            if (made == null) return;
            double out = amount(made, crocodile), eaten = 0;
            Set<Integer> inside = new LinkedHashSet<>();
            for (Step t : n.steps) {
                inside.add(t.out);
                if (t.recipe.a() == n.shard) eaten += d.shards.get(n.shard).fuse;
                if (t.recipe.b() == n.shard) eaten += d.shards.get(n.shard).fuse;
            }
            double net = ShardSolver.snap(out - eaten), crafts = ShardSolver.crafts(quantity, net > 0 ? net : out);
            double laps = Math.ceil(crafts / n.steps.size()); // every fusion of the loop runs equally often
            n.crafts = laps * n.steps.size();
            Map<Integer, Double> perLap = new LinkedHashMap<>();
            for (Step t : n.steps) for (int i : new int[]{t.recipe.a(), t.recipe.b()}) if (!inside.contains(i)) perLap.merge(i, (double) d.shards.get(i).fuse, Double::sum);
            for (Node p : n.parts) assign(d, p, perLap.getOrDefault(p.shard, 0.0) * laps, crocodile);
        }
    }
    static double amount(Recipe r, double crocodile) { return r.reptile() ? r.amount() * crocodile : r.amount(); }

    /** What has to be hunted for these trees (shard -> amount). @return the number of fusions */
    static double collect(Node n, Map<Integer, Double> hunt) {
        double crafts = 0;
        switch (n.way) {
            case HUNT -> hunt.merge(n.shard, n.quantity, Double::sum);
            case OWNED -> { }
            case FUSE, SPLIT -> { crafts = n.way == Way.FUSE ? n.crafts : 0; for (Node p : n.parts) crafts += collect(p, hunt); }
            case LOOP -> { crafts = n.crafts + collect(n.start, hunt); for (Node p : n.parts) crafts += collect(p, hunt); }
        }
        return crafts;
    }

    /** Hours for this tree: hunting plus fusing. */
    static double hours(ShardSolver s, Node n) {
        Map<Integer, Double> hunt = new LinkedHashMap<>();
        double fusing = collect(n, hunt) * s.penalty, h = 0;
        for (Map.Entry<Integer, Double> e : hunt.entrySet()) h += s.hunt(e.getKey()) * e.getValue();
        return h + fusing;
    }
}
