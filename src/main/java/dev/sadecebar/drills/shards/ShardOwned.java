package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.shards.ShardData.Recipe;
import dev.sadecebar.drills.shards.ShardTree.Node;
import dev.sadecebar.drills.shards.ShardTree.Way;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Puts owned shards into the trees: first where the shard itself is needed, then with other fusions that use up spare shards.
 * Ported from SkyShards (invCalculationService.ts, MIT License, Copyright (c) 2026 Campion). Different here: all targets
 * share one stock and the needs of every target count, so a shard another target needs is never spare.
 */
final class ShardOwned {
    /** A shard of a maxed attribute costs next to nothing, but cheaper ones still go first. */
    private static final double FREE = 0.02;

    private final ShardSolver s;
    private final ShardData data;
    private final Map<Integer, Double> stock, demand = new HashMap<>();
    /** Shards of maxed attributes: nothing to save them for. */
    private final Set<Integer> free;
    private final Map<Node, Node> done = new IdentityHashMap<>();
    private final double[] exclusive;

    /** stock is used up while the trees are changed. */
    ShardOwned(ShardSolver s, Map<Integer, Double> stock, Set<Integer> free, List<Node> trees) {
        this.s = s; this.data = s.data; this.stock = stock; this.free = free;
        exclusive = s.exclusive();
        for (Node t : trees) demand(t);
    }

    private void demand(Node n) {
        if (n.way != Way.SPLIT) demand.merge(n.shard, n.quantity, Double::sum);
        if (n.start != null) demand(n.start);
        for (Node p : n.parts) demand(p);
    }

    Node use(Node tree, boolean otherFusions) { return merge(process(tree, otherFusions, Set.of())); }

    private double have(int shard) { return stock.getOrDefault(shard, 0.0); }
    private int fuse(int shard) { return data.shards.get(shard).fuse; }

    /** path: what is being made further up. It is never taken from the stock for its own parts, that would only go in circles. */
    private Node process(Node n, boolean others, Set<Integer> path) {
        if (n.way == Way.SPLIT) {
            Node c = new Node(n.shard, Way.SPLIT);
            c.quantity = n.quantity;
            c.parts = new ArrayList<>();
            for (Node p : n.parts) c.parts.add(process(p, others, path));
            return c;
        }
        if (n.way == Way.OWNED) return n;
        if (n.way != Way.HUNT && done.containsKey(n)) return done.get(n);
        double owned = path.contains(n.shard) ? 0 : have(n.shard);
        if (owned >= n.quantity) {
            stock.put(n.shard, owned - n.quantity);
            return remember(n, ShardTree.end(n.shard, Way.OWNED, n.quantity));
        }
        if (owned > 0) {
            double rest = n.quantity - owned;
            Node mine = ShardTree.end(n.shard, Way.OWNED, owned);
            stock.put(n.shard, 0.0);
            if (n.way == Way.HUNT) return split(List.of(mine, ShardTree.end(n.shard, Way.HUNT, rest)));
            Node made = n.copy();
            ShardTree.assign(data, made, rest, s.crocodile);
            return remember(n, split(List.of(mine, process(made, others, path))));
        }
        if (n.way == Way.HUNT) return n;
        if (others && n.way == Way.FUSE) {
            Node other = otherFusions(n, path);
            if (other != null) return remember(n, other);
        }
        parts(n, others, path);
        return remember(n, n);
    }

    private Node remember(Node n, Node result) { if (n.way != Way.HUNT) done.put(n, result); return result; }

    static Node split(List<Node> parts) {
        Node c = new Node(parts.get(0).shard, Way.SPLIT);
        c.parts = new ArrayList<>(parts);
        for (Node p : parts) c.quantity += p.quantity;
        return c;
    }

    private void parts(Node n, boolean others, Set<Integer> path) {
        if (n.start != null) n.start = process(n.start, others, path);
        for (int i = 0; i < n.parts.size(); i++) n.parts.set(i, process(n.parts.get(i), others, path));
    }

    /** One way to fuse part of what is needed out of spare shards. */
    private record Other(Recipe recipe, double amount, double crafts, double cost) {}

    /** Takes the best other fusion again and again until none saves time; the rest stays on the normal one. Null = none helped. */
    private Node otherFusions(Node n, Set<Integer> path) {
        if (path.contains(n.shard) || data.recipes[n.shard].length <= 1 || s.pinned.containsKey(n.shard)) return null;
        Set<Integer> below = new HashSet<>(path);
        below.add(n.shard);
        double left = n.quantity;
        List<Node> found = new ArrayList<>();
        while (left > 0) {
            Map<Integer, Double> spare = spare();
            Other best = null;
            for (Recipe r : data.recipes[n.shard]) {
                if (r.same(n.recipe)) continue;
                Other o = look(r, n, left, spare, path);
                if (o != null && (best == null || o.cost < best.cost)) best = o;
            }
            if (best == null || best.crafts <= 0) break;
            double made = Math.min(left, Math.floor(ShardSolver.snap(best.crafts * best.amount)));
            if (made <= 0) break;
            Node part = new Node(n.shard, Way.FUSE);
            part.recipe = best.recipe; part.quantity = made; part.crafts = best.crafts;
            part.parts = new ArrayList<>(List.of(ShardTree.build(s, best.recipe.a(), best.crafts * fuse(best.recipe.a())), ShardTree.build(s, best.recipe.b(), best.crafts * fuse(best.recipe.b()))));
            parts(part, true, below);
            found.add(part);
            left -= made;
        }
        if (found.isEmpty()) return null;
        if (left > 0) {
            ShardTree.assign(data, n, left, s.crocodile);
            parts(n, true, below);
            found.add(n);
        }
        return found.size() == 1 ? found.get(0) : split(found);
    }

    /** Only what is left after every target has its share. Shards that are hard to replace stay untouched, unless their attribute is maxed. */
    private Map<Integer, Double> spare() {
        Map<Integer, Double> m = new HashMap<>();
        stock.forEach((i, n) -> {
            double needed = demand.getOrDefault(i, 0.0);
            m.put(i, !free.contains(i) && exclusive[i] > 0 && needed == 0 ? 0 : Math.max(0, n - needed));
        });
        return m;
    }

    private Other look(Recipe r, Node n, double left, Map<Integer, Double> spare, Set<Integer> path) {
        int[] in = {r.a(), r.b()};
        for (int i : in) if (i == n.shard || path.contains(i)) return null;
        boolean[] both = new boolean[2]; // also part of the normal fusion, so it is used up either way
        double[] fair = new double[2], value = new double[2];
        boolean any = false;
        double crafts = Double.POSITIVE_INFINITY;
        for (int k = 0; k < 2; k++) {
            int i = in[k];
            both[k] = i == n.recipe.a() || i == n.recipe.b();
            double extra = spare.getOrDefault(i, 0.0), needed = demand.getOrDefault(i, 0.0);
            fair[k] = both[k] ? have(i) : extra;
            any |= fair[k] >= fuse(i);
            value[k] = both[k] || free.contains(i) ? 1 : extra + needed > 0 ? extra / (extra + needed) : 0;
            if (!both[k] && extra >= fuse(i)) crafts = Math.min(crafts, Math.floor(extra / fuse(i)));
        }
        if (!any || Double.isInfinite(crafts) || crafts <= 0) return null;
        double amount = s.amount(r);
        crafts = Math.min(crafts, ShardSolver.crafts(left, amount));
        double quantity = Math.min(left, crafts * amount), normalCrafts = ShardSolver.crafts(quantity, s.amount(n.recipe));
        double normal = cost(n.recipe, new double[]{have(n.recipe.a()), have(n.recipe.b())}, normalCrafts, null, null);
        double other = cost(r, fair, crafts, value, both);
        return other >= normal ? null : new Other(r, amount, crafts, other);
    }

    /** Hours for one, where owned shards only cost something if they are hard to replace. */
    private double cost(Recipe r, double[] owned, double crafts, double[] value, boolean[] both) {
        double[] cost = new double[2], lost = new double[2];
        for (int k = 0; k < 2; k++) {
            int i = k == 0 ? r.a() : r.b(), f = fuse(i);
            double base = ShardTree.price(s.cost[i]) * f;
            if (owned[k] < f) { cost[k] = base; continue; }
            double covered = crafts > 0 ? Math.min(1, owned[k] / (f * crafts)) : 1;
            cost[k] = (1 - covered * (value == null ? 1 : value[k])) * base;
            if (value == null || both[k]) continue;
            if (free.contains(i)) lost[k] = base * FREE; else if (exclusive[i] > 0) lost[k] = base * exclusive[i];
        }
        return (cost[0] + cost[1] + (lost[0] + lost[1]) + s.penalty) / s.amount(r);
    }

    // ---------------------------------------------------------------- tidy up: the same source next to each other becomes one

    static Node merge(Node n) {
        if (n.way == Way.SPLIT) {
            List<Node> l = new ArrayList<>();
            for (Node p : n.parts) {
                Node m = merge(p);
                for (Node x : m.way == Way.SPLIT ? m.parts : List.of(m)) {
                    Node last = l.isEmpty() ? null : l.get(l.size() - 1);
                    if (last != null && last.shard == x.shard && last.way == x.way && (x.way != Way.FUSE || x.recipe.same(last.recipe)) && x.way != Way.LOOP) l.set(l.size() - 1, join(last, x));
                    else l.add(x);
                }
            }
            return l.size() == 1 ? l.get(0) : split(l);
        }
        if (n.way != Way.FUSE && n.way != Way.LOOP) return n;
        Node c = new Node(n.shard, n.way);
        c.quantity = n.quantity; c.crafts = n.crafts; c.recipe = n.recipe; c.steps = n.steps;
        c.start = n.start == null ? null : merge(n.start);
        c.parts = new ArrayList<>();
        for (Node p : n.parts) c.parts.add(merge(p));
        return c;
    }

    private static Node join(Node a, Node b) {
        Node n = new Node(a.shard, a.way);
        n.quantity = a.quantity + b.quantity;
        if (a.way != Way.FUSE) return n;
        n.crafts = a.crafts + b.crafts;
        n.recipe = a.recipe;
        n.parts = new ArrayList<>();
        for (int i = 0; i < 2; i++) n.parts.add(merge(split(List.of(a.parts.get(i), b.parts.get(i)))));
        return n;
    }
}
