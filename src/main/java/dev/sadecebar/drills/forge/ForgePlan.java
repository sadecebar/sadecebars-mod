package dev.sadecebar.drills.forge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Works out how long the list takes with all forge slots in use, and what is useful to forge next. No Minecraft classes. */
final class ForgePlan {
    private ForgePlan() {}

    private static final class Job {
        final ForgeTodo.Row row;
        final Job parent;
        final List<Job> kids = new ArrayList<>();
        final double secs, tail;    // tail = from starting this until the goal is finished, if nothing has to wait
        long started, made;
        Job(ForgeTodo.Row row, Job parent, double secs) { this.row = row; this.parent = parent; this.secs = secs; this.tail = secs + (parent == null ? 0 : parent.tail); }
        long units() { return row.have + made; }
        /** How many crafts have their forged parts, minus the ones already started. */
        long canStart() {
            long n = row.crafts;
            for (Job k : kids) n = Math.min(n, (long) Math.floor(k.units() / k.row.perCraft() + 1e-9));
            return n - started;
        }
    }
    /** Something finishes: frees slots and/or adds units to a job. */
    private record Event(double at, int slots, Job job, long units) {}

    private static void collect(ForgeTodo t, ForgeTodo.Row r, Job parent, List<Job> out) {
        if (r.done || !r.forge()) return;
        Job j = new Job(r, parent, t.seconds(r.recipe));
        if (parent != null) parent.kids.add(j);
        out.add(j);
        for (ForgeTodo.Row k : r.kids) collect(t, k, j, out);
    }

    /** Seconds until everything is forged when every free slot is filled again at once, longest chain first. */
    static double seconds(ForgeTodo t, long now) {
        List<Job> jobs = new ArrayList<>();
        for (ForgeTodo.Row r : t.roots) collect(t, r, null, jobs);
        if (jobs.isEmpty()) return 0;
        int slots = t.slots(), free = slots;
        PriorityQueue<Event> next = new PriorityQueue<>((a, b) -> Double.compare(a.at, b.at));
        List<ForgeState.Busy> busy = new ArrayList<>(t.profile().busy);
        busy.sort((a, b) -> Long.compare(a.end, b.end));
        Map<Job, Long> waiting = new HashMap<>();
        for (Job j : jobs) if (j.row.coming > 0) waiting.put(j, j.row.coming);
        for (ForgeState.Busy b : busy) {
            double at = Math.max(0, (b.end - now) / 1000.0);
            if (at > 0 && free > 0) { free--; next.add(new Event(at, 1, null, 0)); }
            long n = b.count;
            for (Job j : jobs) {
                long w = j.row.id.equals(b.id) ? waiting.getOrDefault(j, 0L) : 0, u = Math.min(n, w);
                if (u > 0) { waiting.put(j, w - u); n -= u; next.add(new Event(at, 0, j, u)); }
            }
        }
        double work = 0, longest = 0;
        long crafts = 0;
        for (Job j : jobs) { work += j.row.crafts * j.secs; crafts += j.row.crafts; if (j.row.crafts > 0) longest = Math.max(longest, j.tail); }
        double atLeast = Math.max(longest, work / slots);
        if (crafts > 20_000 || crafts * jobs.size() > 3_000_000) return atLeast; // huge amounts: the rest does not matter there

        jobs.sort((a, b) -> Double.compare(b.tail, a.tail));
        double time = 0, end = 0;
        while (true) {
            for (Job j : jobs) {
                if (free <= 0) break;
                long n = Math.min(free, j.canStart());
                if (n <= 0) continue;
                j.started += n;
                free -= (int) n;
                next.add(new Event(time + j.secs, (int) n, j, Math.round(n * j.row.recipe.count)));
            }
            Event e = next.poll();
            if (e == null) break;
            time = e.at;
            while (e != null) {
                free += e.slots;
                if (e.job != null) { e.job.made += e.units; end = Math.max(end, time); }
                e = !next.isEmpty() && next.peek().at <= time + 1e-6 ? next.poll() : null;
            }
        }
        for (Job j : jobs) if (j.started < j.row.crafts) return Math.max(end, atLeast);
        return end;
    }

    static List<ForgeTodo.Tip> tips(ForgeTodo t) {
        List<Job> jobs = new ArrayList<>();
        for (ForgeTodo.Row r : t.roots) collect(t, r, null, jobs);
        Map<String, ForgeTodo.Tip> all = new LinkedHashMap<>();
        for (Job j : jobs) {
            ForgeTodo.Row r = j.row;
            if (r.crafts <= 0) continue;
            long ready = r.crafts;
            boolean partFirst = false;
            Map<String, Long> missing = new LinkedHashMap<>();
            for (ForgeTodo.Row k : r.kids) {
                if (k.done || k.id.equals(ForgeData.COINS)) continue;
                ready = Math.min(ready, (long) Math.floor(k.have / k.perCraft() + 1e-9));
                if (k.forge()) partFirst = true; else missing.put(k.id, k.need - k.have);
            }
            if (ready <= 0 && partFirst) continue; // its parts come first, they get their own tip
            ForgeTodo.Tip tip = all.computeIfAbsent(r.id, k -> new ForgeTodo.Tip(r));
            tip.count += r.crafts; tip.ready += ready;
            tip.tail = Math.max(tip.tail, j.tail);
            missing.forEach((id, n) -> tip.missing.merge(id, n, Long::sum));
        }
        List<ForgeTodo.Tip> l = new ArrayList<>(all.values());
        l.sort((a, b) -> (a.ready > 0) != (b.ready > 0) ? (a.ready > 0 ? -1 : 1) : Double.compare(b.tail, a.tail));
        return l;
    }
}
