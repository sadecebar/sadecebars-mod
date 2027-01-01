package dev.sadecebar.drills.acc;

import dev.sadecebar.drills.acc.AccData.Acc;
import dev.sadecebar.drills.acc.AccLevels.Check;
import dev.sadecebar.drills.acc.AccLevels.State;
import dev.sadecebar.drills.acc.AccPlan.Need;
import dev.sadecebar.drills.acc.AccPlan.Status;
import dev.sadecebar.drills.forge.ForgeState;
import dev.sadecebar.drills.forge.OwnedItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Says once in the chat, only on this screen, that everything for an accessory is there: to craft it, or to buy it from an NPC that is there right now. */
final class AccReady {
    /** Looks after each other (one per second) in which it has to be ready: items come one after the other, and a new profile brings other items. */
    static final int SURE = 3;
    /** Seconds after which it may be said again when something was gone in between, so moving things around does not say it twice. */
    static final int FORGET = 600;
    private static final int NAMES = 4;

    /** now = the tier the player has already, or null. offer = what an NPC wants for it, or null when it is crafted. */
    record Craft(Acc made, Acc now, int gain, List<Need> needs, Check requires, boolean sure, AccShops.Offer offer, AccShops.Visit visit) {
        /** Behind "@" stands the visit of the NPC, so it is said again the next time the NPC comes. */
        String base() { return offer == null ? made.id : made.id + "@" + visit.id(); }
        /** "?" in front: said, but at that time nobody knew about the requirement. */
        String key() { return sure ? base() : "?" + base(); }
        String verb() { return offer != null ? "You can buy " : made.recipes.getFirst().type().equals("forge") ? "You can forge " : "You can craft "; }
    }
    private static Craft craft(AccPlan plan, Acc made, Acc now, int gain, List<Need> needs, Check requires, Status s) {
        AccShops.Offer o = plan.offer(made);
        return new Craft(made, now, gain, needs, requires, s == Status.READY, o, o == null ? null : plan.visit(o));
    }

    private AccState.Profile of;
    private final Map<String, Integer> seen = new HashMap<>(), gone = new HashMap<>();

    static boolean all(Status s) { return s == Status.READY || s == Status.UNSURE; }

    static List<Craft> crafts(AccPlan plan) {
        Map<String, Craft> l = new LinkedHashMap<>();
        for (AccPlan.Missing m : plan.missing) if (all(m.status())) l.put(m.acc().id, craft(plan, m.acc(), null, m.power(), m.needs(), m.requires(), m.status()));
        for (AccPlan.Upgrade u : plan.upgrades) if (all(u.status())) l.put(u.next().id, craft(plan, u.next(), u.now(), u.gain(), u.needs(), u.requires(), u.status()));
        return List.copyOf(l.values());
    }

    /** Another world: what was seen a moment ago says nothing about now. */
    void calm() { seen.clear(); }

    /** Once per second. speak = false: something hides the chat or has to stay a surprise, so it waits. @return what to say now, or an empty list */
    List<Craft> look(AccPlan plan, AccState.Profile p, boolean speak) {
        if (of != p) { of = p; seen.clear(); gone.clear(); }
        List<Craft> now = crafts(plan), say = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (Craft c : now) {
            keys.add(c.key());
            gone.remove(c.key());
            if (p.told.contains(c.key()) || !c.sure() && p.told.contains(c.base())) continue;
            if (seen.merge(c.key(), 1, Integer::sum) >= SURE && speak) say.add(c);
        }
        seen.keySet().retainAll(keys);
        // what was said and is not there any more: crafted, or a part of it was used
        for (String k : List.copyOf(p.told)) {
            if (keys.contains(k)) continue;
            if (k.contains("@") && still(k, plan)) { gone.remove(k); continue; }
            if (gone.merge(k, 1, Integer::sum) >= FORGET) { gone.remove(k); p.told.remove(k); }
        }
        for (Craft c : say) { p.told.add(c.key()); if (c.sure()) p.told.remove("?" + c.base()); seen.remove(c.key()); }
        return say;
    }

    /** For what an NPC sells: the coins going up and down is no reason to say it again. Only when the player still does not have it and the NPC comes the next time. */
    private static boolean still(String key, AccPlan plan) {
        int at = key.indexOf('@');
        String id = key.substring(key.startsWith("?") || key.startsWith("=") ? 1 : 0, at), visit = key.substring(at + 1);
        if (key.startsWith("=")) { AccShops.Visit v = plan.visits.get(id); return v != null && v.id().equals(visit); }
        boolean wanted = plan.missing.stream().anyMatch(m -> m.acc() != null && m.acc().id.equals(id)) || plan.upgrades.stream().anyMatch(u -> u.next().id.equals(id));
        return wanted && (visit.equals("0") || plan.visits.values().stream().anyMatch(v -> v.id().equals(visit)));
    }

    // ---------------------------------------------------------------- the text

    /** One line for all that is always possible, and one for every NPC that is only there for some time. */
    static List<Component> lines(List<Craft> l, Map<String, Long> inventory, ForgeState.Profile stored, AccState.Profile p, long now) {
        List<Component> out = new ArrayList<>();
        List<Craft> rest = new ArrayList<>();
        Map<String, List<Craft>> guests = new LinkedHashMap<>();
        for (Craft c : l) if (c.offer() != null && c.visit().state() == AccShops.State.HERE) guests.computeIfAbsent(c.offer().npc(), k -> new ArrayList<>()).add(c); else rest.add(c);
        if (!rest.isEmpty()) out.add(what(start(), rest, inventory, stored, p));
        guests.forEach((npc, c) -> {
            AccShops.Visit v = c.getFirst().visit();
            String left = AccShops.span(v.to() - now) + " left";
            boolean first = p.told.add("=" + npc + "@" + v.id()); // the first line of this visit says that the NPC is back
            MutableComponent t = start();
            if (first) t.append(Component.literal(npc).withStyle(ChatFormatting.YELLOW)).append(white(" is back (" + left + "). "));
            what(t, c, inventory, stored, p);
            out.add(first ? t : t.append(Component.literal(" (" + npc + ", " + left + ")").withStyle(ChatFormatting.GRAY)));
        });
        return out;
    }
    private static MutableComponent start() { return Component.literal("Sadecebar's Mod: ").withStyle(ChatFormatting.GOLD); }

    private static Component what(MutableComponent t, List<Craft> l, Map<String, Long> inventory, ForgeState.Profile stored, AccState.Profile p) {
        if (l.size() == 1) {
            Craft c = l.getFirst();
            t.append(white(c.sure() ? c.verb() : "You have everything for ")).append(named(c.made(), hover(c, inventory, stored, p)));
            return t.append(c.sure() ? white("!") : Component.literal(" (needs " + c.requires().text() + ")").withStyle(ChatFormatting.GRAY));
        }
        t.append(white((l.stream().allMatch(c -> c.offer() != null && c.sure()) ? "You can buy " : "You have everything for ") + l.size() + " accessories: "));
        int show = l.size() <= NAMES + 1 ? l.size() : NAMES;
        for (int i = 0; i < show; i++) t.append(named(l.get(i).made(), hover(l.get(i), inventory, stored, p))).append(white(i < show - 1 ? ", " : ""));
        return show < l.size() ? t.append(white(" and " + (l.size() - show) + " more in your Accessory Bag")) : t;
    }

    private static MutableComponent white(String s) { return Component.literal(s).withStyle(ChatFormatting.WHITE); }
    private static MutableComponent named(Acc a, Component hover) {
        MutableComponent c = Component.literal(a.name).withColor(AccPanel.color(a.rarity) & 0xFFFFFF);
        return hover == null ? c : c.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover)));
    }

    /** What is needed and where it is. */
    private static Component hover(Craft c, Map<String, Long> inventory, ForgeState.Profile stored, AccState.Profile p) {
        MutableComponent t = named(c.made(), null).append(Component.literal("  +" + c.gain() + " Accessory Power").withStyle(ChatFormatting.GREEN));
        if (c.now() != null) t.append("\n").append(Component.literal("\u2714 ").withStyle(ChatFormatting.GREEN)).append(named(c.now(), null));
        for (Need n : c.needs()) {
            if (AccShops.money(n.id())) {
                t.append("\n").append(Component.literal("\u2714 ").withStyle(ChatFormatting.GREEN)).append(white(AccPanel.num(n.need()) + " " + AccPanel.name(n.id())));
                Long purse = p.money.get(AccShops.COINS), bank = p.money.get(AccShops.BANK);
                t.append(Component.literal("  " + (!n.id().equals(AccShops.COINS) ? "you have " + AccPanel.num(n.have()) : (purse == null ? "" : AccPanel.num(purse) + " in your purse") + (purse == null || bank == null ? "" : ", ") + (bank == null ? "" : AccPanel.num(bank) + " in the bank"))).withStyle(ChatFormatting.GRAY));
                continue;
            }
            List<String> where = OwnedItems.places(n.id(), inventory, stored).stream().map(OwnedItems.Place::text).toList();
            t.append("\n").append(Component.literal("\u2714 ").withStyle(ChatFormatting.GREEN)).append(white(n.need() + "x " + AccPanel.name(n.id())));
            if (!where.isEmpty()) t.append(Component.literal("  " + String.join(", ", where)).withStyle(ChatFormatting.GRAY));
        }
        if (c.offer() != null) t.append("\n").append(Component.literal(AccPanel.from(c.offer().npc())).withStyle(ChatFormatting.GRAY));
        if (c.requires().state() == State.MET) t.append("\n").append(Component.literal("\u2714 ").withStyle(ChatFormatting.GREEN)).append(white(c.requires().text()));
        else if (!c.sure()) t.append("\n").append(Component.literal("? " + c.requires().text() + ", not known yet").withStyle(ChatFormatting.YELLOW)).append("\n").append(Component.literal(AccLevels.hint(c.requires().text(), AccData.current.rules)).withStyle(ChatFormatting.GRAY));
        return t;
    }
}
