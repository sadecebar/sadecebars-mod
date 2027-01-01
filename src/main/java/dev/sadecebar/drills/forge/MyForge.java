package dev.sadecebar.drills.forge;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The forge as the player last saw it, with the clocks running on: what the page "My forge" shows.
 * It only reads the saved list, it can not collect or start anything. No Minecraft classes in here.
 */
public final class MyForge {
    public static final int MAX = 7;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH), DAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH), DATE = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    /** One open forge slot. id = null: nothing in it. left = milliseconds until it is done, done = 0 to 1. */
    public record Slot(int number, String id, String name, long count, long end, long left, double done) {
        public boolean free() { return id == null; }
        public boolean ready() { return id != null && left <= 0; }
        public boolean running() { return left > 0; }
    }

    public final List<Slot> slots = new ArrayList<>();
    /** next = the running one that is done first, first = the first one that is ready; null when there is none */
    public Slot next, first;
    public int running, ready;
    /** When The Forge was open the last time, 0 = not known. opened = it was open at least once. */
    public final long seen, now;
    public final boolean opened;

    public MyForge(ForgeTodo todo, long now) {
        ForgeState.Profile p = todo.profile();
        this.now = now;
        seen = p.forgeSeen;
        opened = p.slots > 0;
        boolean[] used = new boolean[MAX + 1];
        for (ForgeState.Busy b : p.busy) {
            if (b.slot < 1 || b.slot > MAX || used[b.slot]) continue; // a file somebody changed by hand
            used[b.slot] = true;
            long left = Math.max(0, b.end - now);
            ForgeData.Recipe r = todo.data().recipes.get(b.id);
            double total = Math.max(Math.max(b.total, left), r == null ? 0 : todo.seconds(r) * 1000);
            Slot s = new Slot(b.slot, b.id, todo.data().plainName(b.id), b.count, b.end, left, left == 0 ? 1 : Math.max(0, Math.min(1, 1 - left / total)));
            slots.add(s);
            if (s.ready()) ready++; else running++;
        }
        for (int i = 1; i <= MAX && slots.size() < Math.min(MAX, p.slots); i++) if (!used[i]) slots.add(new Slot(i, null, "", 0, 0, 0, 0));
        slots.sort(Comparator.comparingInt(Slot::number)); // the same order as in the real forge
        for (Slot s : slots) {
            if (s.running() && (next == null || s.left < next.left)) next = s;
            if (s.ready() && first == null) first = s;
        }
    }

    /** The one line that matters most. */
    public String speech() {
        if (!opened) return "Open The Forge once and it is remembered here";
        String then = next == null ? "" : ", next one in " + left(next.left);
        if (ready > 0) return (ready == 1 ? spoken(first.name) + " is ready" : ready + " items are ready") + then;
        return next == null ? "Nothing in the forge" : spoken(next.name) + " is done in " + left(next.left);
    }

    /** The same in fewer words, for a small window. */
    public String brief() {
        if (ready > 0) return ready + " ready" + (next == null ? "" : ", next one in " + left(next.left));
        return next == null ? speech() : "Next one is done in " + left(next.left);
    }

    /** Without the small picture some names start with, not every font has it. */
    private static String spoken(String name) { return name.replaceAll("[\\ue000-\\uf8ff]", "").trim(); }

    /** "1d 4h", "4h 2m", "12m", and with seconds in the last ten minutes. */
    public static String left(long ms) {
        long s = (ms + 999) / 1000, m = s / 60, h = m / 60, d = h / 24;
        if (d > 0) return h % 24 == 0 ? d + "d" : d + "d " + h % 24 + "h";
        if (h > 0) return m % 60 == 0 ? h + "h" : h + "h " + m % 60 + "m";
        return m >= 10 ? m + "m" : m > 0 ? m + "m " + s % 60 + "s" : s + "s";
    }

    /** The time of the day: "today 18:40", "tomorrow 09:15", "Fri 09:15", "3 Jan 09:15". */
    public static String clock(long at, long now, ZoneId zone) {
        ZonedDateTime t = Instant.ofEpochMilli(at).atZone(zone);
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        long days = ChronoUnit.DAYS.between(today, t.toLocalDate());
        String day = days == 0 ? "today" : days == 1 ? "tomorrow" : days == -1 ? "yesterday" : Math.abs(days) < 7 ? DAY.format(t) : DATE.format(t);
        return day + " " + TIME.format(t);
    }
    public String clock(Slot s) {
        String c = clock(s.end, now, ZoneId.systemDefault());
        return s.ready() ? "since " + c.replace("today ", "") : c;
    }
}
