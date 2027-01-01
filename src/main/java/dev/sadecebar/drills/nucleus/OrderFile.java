package dev.sadecebar.drills.nucleus;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A small text file with names, the best one at the top, that the player can change. Each line: a part of a name = size of the effect. */
final class OrderFile {
    private record Line(String part, int effect) {}
    private final Path file;
    private final String start, old;
    private List<Line> lines;
    private long read;

    OrderFile(String name, String start) { this(name, start, null); }
    /** old = an explanation from an earlier version that is not true any more. The one of now takes its place, the list of the player stays as it is. */
    OrderFile(String name, String start, String old) { file = FabricLoader.getInstance().getConfigDir().resolve(name); this.start = start; this.old = old; }

    /** Never throws: a file that cannot be read means the usual order. */
    private List<Line> lines() {
        try {
            long now = Files.exists(file) ? Files.getLastModifiedTime(file).toMillis() : 0;
            if (lines != null && now == read && now != 0) return lines;
            if (now == 0) { Files.writeString(file, start, StandardCharsets.UTF_8); now = Files.getLastModifiedTime(file).toMillis(); }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (old != null && text.contains(old)) {
                Files.writeString(file, text = text.replace(old, start.lines().filter(s -> s.startsWith("#")).skip(2).map(s -> s + "\n").collect(java.util.stream.Collectors.joining())), StandardCharsets.UTF_8);
                now = Files.getLastModifiedTime(file).toMillis();
            }
            read = now;
            List<Line> l = parse(text);
            return lines = l.isEmpty() ? parse(start) : l;
        } catch (Exception e) { return lines != null ? lines : (lines = parse(start)); }
    }
    private static List<Line> parse(String text) {
        List<Line> l = new ArrayList<>();
        for (String s : text.split("\n")) {
            s = s.strip(); if (s.isEmpty() || s.startsWith("#") || l.size() >= 200) continue;
            int at = s.lastIndexOf('='), n = 1; String part = at < 0 ? s : s.substring(0, at).strip();
            if (at >= 0) try { n = Math.max(1, Math.min(3, Integer.parseInt(s.substring(at + 1).strip()))); } catch (NumberFormatException ignored) { }
            if (!part.isEmpty()) l.add(new Line(part.toLowerCase(Locale.ROOT), n));
        }
        return l;
    }
    static final int NOWHERE = 9999;
    /** the place in the list, or NOWHERE */
    int place(String name) { List<Line> l = lines(); String n = name.toLowerCase(Locale.ROOT); for (int i = 0; i < l.size(); i++) if (n.contains(l.get(i).part)) return i; return NOWHERE; }
    /** 0 small, 1 bigger, 2 biggest */
    int effect(String name) { int i = place(name); return i == NOWHERE ? 0 : lines().get(i).effect - 1; }
}
