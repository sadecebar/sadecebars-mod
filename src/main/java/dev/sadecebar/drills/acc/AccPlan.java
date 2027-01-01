package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.acc.AccBag.Gone;
import dev.sadecebar.drills.acc.AccBag.Own;
import dev.sadecebar.drills.acc.AccData.Acc;
import dev.sadecebar.drills.acc.AccData.Rarity;
import dev.sadecebar.drills.acc.AccData.Recipe;
import dev.sadecebar.drills.acc.AccLevels.Check;
import dev.sadecebar.drills.acc.AccLevels.State;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What is missing, what has a higher tier, and what can still be improved. Only calculates, knows nothing of the screen. */
public final class AccPlan {
    /** READY: all materials are there and the requirement is met. UNSURE: all materials, but nobody knows about the requirement yet. MATERIALS: some are not there. LOCKED: the requirement is not met. FIND: it is not crafted and nobody sells it. AWAY: the player has what it costs, but the NPC is not there, or wants something this mod can never check. */
    public enum Status { READY, UNSURE, AWAY, MATERIALS, LOCKED, FIND }
    public enum Badge { DONE, MISSING, NOT_POSSIBLE, UNKNOWN }

    /** have = -1 for a currency of which nobody knows how much the player has. */
    public record Need(String id, long have, long need) {}
    /** acc = null when the data does not know this accessory; the game's own text is still there. */
    public record Missing(String line, String name, String colored, Acc acc, int power, String stage, String how, Status status, List<Need> needs, Check requires) {}
    /** Not in the bag, but somewhere else. */
    public record Elsewhere(String line, Acc acc) {}
    public record Step(Acc acc, int gain, Check requires) {}
    public record Upgrade(String line, Acc now, boolean recomb, boolean inBag, Acc next, int power, int gain, Status status, List<Need> needs, Check requires, String how, List<Step> way, Badge recombBadge, Badge enrichBadge) {}
    public record Improve(String line, Own own, Badge recomb, int recombGain, Badge enrich) {}

    public final List<Missing> missing = new ArrayList<>();
    public final List<Upgrade> upgrades = new ArrayList<>();
    public final List<Improve> improve = new ArrayList<>();
    public final List<Elsewhere> elsewhere = new ArrayList<>();
    public int power, fromMissing, fromUpgrades, fromRecombs, recombs, enrichments, owned, lines;

    private final AccData d;
    private final AccBag bag;
    private final Map<String, Long> have;
    private final AccLevels levels;
    /** Which of the NPCs that are not always there are there now, or when they come. */
    public final Map<String, AccShops.Visit> visits;

    public AccPlan(AccData d, AccBag bag, Map<String, Long> have, AccLevels levels) { this(d, bag, have, levels, AccShops.visits(AccShops.now(), 0)); }
    /** have: everything the player owns outside of the bag, by id. */
    public AccPlan(AccData d, AccBag bag, Map<String, Long> have, AccLevels levels, Map<String, AccShops.Visit> visits) {
        this.d = d; this.bag = bag; this.have = have; this.levels = levels; this.visits = visits;
        // the best tier of every line that is outside of the bag
        Map<String, Acc> outside = new HashMap<>();
        have.forEach((id, n) -> { Acc a = d.get(id); if (a != null && n > 0) outside.merge(a.line, a, (x, y) -> y.tier > x.tier ? y : x); });

        for (Map.Entry<String, Gone> e : bag.gone.entrySet()) {
            if (outside.containsKey(e.getKey())) continue;
            Gone g = e.getValue();
            Acc a = d.named(g.name);
            List<Need> needs = a == null ? List.of() : needs(a, null);
            Rarity r = a != null ? a.rarity : null;
            int p = a != null ? a.power : 0;
            Check need = requires(g.how, a);
            missing.add(new Missing(e.getKey(), g.name, g.colored, a, p, g.stage, g.how, a == null ? Status.FIND : status(a, needs, need), needs, need));
            fromMissing += p;
        }
        Set<String> seen = new HashSet<>(bag.own.keySet());
        for (Map.Entry<String, Own> e : bag.own.entrySet()) {
            Own o = e.getValue();
            Acc a = d.get(o.id), out = outside.get(e.getKey());
            boolean better = out != null && a != null && out.tier > a.tier;
            if (better) elsewhere.add(new Elsewhere(e.getKey(), out));
            if (a != null) upgrade(e.getKey(), better ? out : a, better ? null : o);
            improve(e.getKey(), o);
        }
        outside.forEach((line, a) -> { if (!seen.contains(line) && bag.gone.containsKey(line)) { elsewhere.add(new Elsewhere(line, a)); upgrade(line, a, null); } });
        power = bag.power >= 0 ? bag.power : bag.own.values().stream().mapToInt(o -> o.power).sum();
        owned = bag.own.size();
        lines = owned + bag.gone.size();
    }

    /** o = how it is in the bag, or null when it is somewhere else (then a Recombobulator on it is not known). */
    private void upgrade(String line, Acc now, Own o) {
        Acc next = now.next;
        if (next == null) return;
        boolean recomb = o != null && o.recomb;
        int before = o != null && o.power > 0 ? o.power : d.power(now, recomb), after = d.power(next, recomb);
        List<Step> way = new ArrayList<>();
        int last = before;
        for (Acc x = next; x != null && way.size() < 40; x = x.next) { int p = d.power(x, recomb); way.add(new Step(x, p - last, levels.check(x.need))); last = p; }
        List<Need> needs = needs(next, now);
        String how = o == null ? "" : o.hint;
        Check need = requires(how.startsWith("Upgrade") ? how : "", next);
        upgrades.add(new Upgrade(line, now, recomb, o != null, next, after, after - before, status(next, needs, need), needs, need, how, way,
                o == null ? Badge.UNKNOWN : recombBadge(o), o == null ? Badge.UNKNOWN : enrichBadge(o)));
        fromUpgrades += after - before;
    }

    private void improve(String line, Own o) {
        Badge r = recombBadge(o), e = enrichBadge(o);
        if (r == Badge.MISSING) { recombs++; fromRecombs += gain(o); }
        if (e == Badge.MISSING) enrichments++;
        if (r == Badge.MISSING || e == Badge.MISSING) improve.add(new Improve(line, o, r, r == Badge.MISSING ? gain(o) : 0, e));
    }
    private int gain(Own o) { return o.rarity == null ? 0 : d.raised(o.power, o.rarity) - o.power; }

    Badge recombBadge(Own o) { return o.recomb ? Badge.DONE : d.rules.noRecomb.contains(o.id) || o.rarity == Rarity.SPECIAL ? Badge.NOT_POSSIBLE : o.rarity == null ? Badge.UNKNOWN : Badge.MISSING; }
    /** The rarity it has now counts, so an epic one with a Recombobulator can have it. */
    Badge enrichBadge(Own o) {
        if (o.enriched) return Badge.DONE;
        if (o.rarity == null) return Badge.UNKNOWN;
        return o.rarity == Rarity.LEGENDARY || o.rarity == Rarity.MYTHIC ? Badge.MISSING : Badge.NOT_POSSIBLE;
    }
    /** The recipe that starts with what the player has. Without anything: not one that needs an accessory of the same line (a Piggy Bank is made of a chest, a broken one is only for repairing it). */
    public Recipe recipe(Acc a, Acc now) {
        if (now != null) for (Recipe r : a.recipes) if (r.in().containsKey(now.id)) return r;
        if (a.recipes.size() > 1) for (Recipe r : a.recipes) if (r.in().keySet().stream().noneMatch(id -> d.get(id) != null && d.get(id).line.equals(a.line))) return r;
        return a.recipes.getFirst();
    }
    /** What an NPC wants for it, or null. */
    public AccShops.Offer offer(Acc a) { return d.offer(a); }
    /** Is the one who sells it there? */
    public AccShops.Visit visit(AccShops.Offer o) { return visits.getOrDefault(o.npc(), AccShops.ALWAYS); }

    /** The parts of that recipe or the price at the NPC, without the accessory the player has already. */
    private List<Need> needs(Acc a, Acc now) {
        AccShops.Offer o = offer(a);
        if (a.recipes.isEmpty() && o == null) return List.of();
        List<Need> l = new ArrayList<>();
        (o != null ? o.in() : recipe(a, now).in()).forEach((id, n) -> { if (now == null || !id.equals(now.id)) l.add(new Need(id, have.getOrDefault(id, AccShops.money(id) ? -1L : 0L), n.longValue())); });
        l.sort(Comparator.comparing((Need n) -> n.have >= n.need).thenComparing(n -> -n.need));
        return l;
    }
    /** The game's own sentence goes before the data. */
    private Check requires(String sentence, Acc made) {
        String s = AccLevels.needed(sentence);
        AccShops.Offer o = offer(made);
        return levels.check(!s.isEmpty() ? s : made == null ? "" : made.need.isEmpty() && o != null ? o.need() : made.need);
    }
    private Status status(Acc made, List<Need> needs, Check need) {
        AccShops.Offer o = offer(made);
        if (made.recipes.isEmpty() && o == null) return Status.FIND;
        if (need.state() == State.NOT_MET) return Status.LOCKED;
        if (!needs.stream().allMatch(n -> n.have >= n.need)) return Status.MATERIALS;
        if (o != null && (!visit(o).open() || need.state() == State.UNKNOWN && !AccLevels.canCheck(need.text(), d.rules))) return Status.AWAY;
        return need.state() == State.UNKNOWN ? Status.UNSURE : Status.READY;
    }

    // ---------------------------------------------------------------- orders

    /** How near it is: ready, then not known, then what the player only has to wait for, then by how much of the materials is there, then what is locked, then what is not crafted. */
    static double near(Status s, List<Need> needs) {
        double all = needs.stream().mapToDouble(n -> Math.clamp((double) n.have / n.need, 0, 1)).average().orElse(1);
        return switch (s) { case READY -> 5; case UNSURE -> 4; case AWAY -> 3.5; case MATERIALS -> 2 + all; case LOCKED -> all; case FIND -> -1; };
    }

    /** Like the game sorts it by Game Stage; what was never seen that way goes by its stage and rarity. */
    public Comparator<String> byStage(Map<String, String> stageOf) {
        return Comparator.comparingInt((String line) -> bag.stageOrder.getOrDefault(line, 1_000_000 + 1000 * stage(stageOf.getOrDefault(line, "")))).thenComparing(line -> line);
    }
    int stage(String s) { int i = d.rules.stages.indexOf(s); return i < 0 ? d.rules.stages.size() : i; }
}
