package dev.sadecebar.drills.shards;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.shards.ShardData.Recipe;
import dev.sadecebar.drills.shards.ShardData.Shard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the extra shards are still good for: fusions out of shards that are maxed, for attributes that are not. Only numbers, nothing is clicked. */
final class ShardExtra {
    /** One pair of extra shards. times: how often it can be fused before one of them runs out or the attribute is maxed. */
    record Way(Recipe recipe, int times) {}
    /** made: how many come out of the best way. left: missing until level 10. each: how long it takes to get one, hours: all of them. */
    record Make(Shard out, Way best, List<Way> other, int made, int left, double each, double hours) {}

    /** Shards nothing needs any more, most of them first. */
    final Map<Shard, Integer> spare = new LinkedHashMap<>();
    /** The hardest to get first, so good shards are not used up for something very easy. */
    final List<Make> makes = new ArrayList<>();

    ShardExtra(ShardData d, ShardState.Profile p, ShardPlan plan) {
        int[] free = new int[d.shards.size()];
        List<Shard> have = new ArrayList<>();
        for (Shard s : d.shards) {
            int n = !p.known(s) ? 0 : p.owned(s) - p.toMax.get(s.id); // what the attribute itself needs is not extra
            for (ShardPlan.Use u : plan.uses) if (u.shard() == s) n -= u.count(); // neither is what the to-do list uses
            for (ShardState.Target t : p.targets) if (t.amount > 0 && t.shard.equals(s.id)) n -= t.amount;
            if (n > 0) { free[s.index] = n; have.add(s); }
        }
        have.sort(Comparator.comparing((Shard s) -> free[s.index] < s.fuse).thenComparing(s -> -free[s.index]));
        for (Shard s : have) spare.put(s, free[s.index]);

        for (Shard out : d.shards) {
            if (!out.syphon || !p.known(out) || out.index >= d.recipes.length || d.recipes[out.index] == null) continue;
            int left = p.toMax.get(out.id) - p.owned(out);
            if (left <= 0) continue;
            List<Way> ways = new ArrayList<>();
            for (Recipe r : d.recipes[out.index]) {
                if (free[r.a()] == 0 || free[r.b()] == 0) continue;
                int a = d.shards.get(r.a()).fuse, b = d.shards.get(r.b()).fuse;
                if (a <= 0 || b <= 0 || r.amount() <= 0) continue;
                int times = Math.min(r.a() == r.b() ? free[r.a()] / (a + b) : Math.min(free[r.a()] / a, free[r.b()] / b), (left + r.amount() - 1) / r.amount());
                if (times > 0) ways.add(new Way(r, times));
            }
            if (ways.isEmpty()) continue;
            // the most of them, then the parts that are the easiest to get again
            ways.sort(Comparator.comparingInt((Way w) -> -Math.min(left, w.times * w.recipe.amount())).thenComparingDouble(w -> parts(plan.solver, w)).thenComparingInt(Way::times));
            Way best = ways.getFirst();
            int made = best.times * best.recipe.amount();
            double one = out.index < plan.solver.cost.length ? plan.solver.cost[out.index] : Double.POSITIVE_INFINITY;
            makes.add(new Make(out, best, List.copyOf(ways.subList(1, ways.size())), made, left, one, one * Math.min(made, left)));
        }
        makes.sort(Comparator.comparingDouble((Make m) -> -m.each).thenComparing(m -> m.out.name));
    }

    private static double parts(ShardSolver s, Way w) {
        Recipe r = w.recipe;
        return w.times * (s.cost[r.a()] * s.data.shards.get(r.a()).fuse + s.cost[r.b()] * s.data.shards.get(r.b()).fuse);
    }

    /** "+0.5 Gemstone Spread for every +29 Cold Resistance ...": what one level of the attribute does. The bonus grows by the same with every level. */
    static String effect(ShardData d, Shard s) {
        ForgeData.ItemInfo i = d.items.item(s.item);
        if (i == null) return "";
        StringBuilder b = new StringBuilder();
        for (int k = 1; k < i.lore.size() && !ForgeData.strip(i.lore.get(k)).isBlank(); k++) b.append(ForgeData.strip(i.lore.get(k))).append(' ');
        String t = b.toString().replaceAll("[^\\x20-\\x7e]", " ").replaceAll(" +", " ").replaceAll(" ([.,])", "$1").trim().replaceFirst("^(Grants|Gain) ", "");
        return t.endsWith(".") ? t.substring(0, t.length() - 1) : t;
    }
}
