package dev.sadecebar.drills.popup;

import dev.sadecebar.drills.forge.ForgeData;
import dev.sadecebar.drills.forge.ForgeFeature;
import dev.sadecebar.drills.forge.MyForge;
import dev.sadecebar.drills.forge.OwnedItems;
import dev.sadecebar.drills.forge.SkyblockItems;
import dev.sadecebar.drills.ui.ForgeScene;
import dev.sadecebar.drills.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The page "My forge": the smith with the item that is done next, and beside him every forge slot with its clock.
 * It shows what was in The Forge when the player last opened it. Nothing here can be clicked, collecting happens in the real forge.
 */
final class MyForgePage {
    private static final String[] NOTE = {"This page only remembers. Collect in the real forge.", "Only remembers. Collect in the real forge.", "Collect in the real forge"};
    private static final String ABOUT = "Then you see here what is in every forge slot and how long it still takes, wherever you are.";

    private MyForge forge;
    private int cx, cw, top, bottom, scale;
    private boolean bubble;
    private List<FormattedCharSequence> words = List.of();

    /** Reads the forge and decides what there is room for. Comes before everything else in a frame. */
    void begin(Ui ui, int cx, int cw, int top, int bottom) {
        this.cx = cx; this.cw = cw; this.top = top; this.bottom = bottom - 12; // the last line is the note
        forge = new MyForge(ForgeFeature.I.todo(), System.currentTimeMillis());
        int h = this.bottom - top;
        scale = h < 60 ? 0 : cw >= 300 ? 2 : cw >= 220 ? 1 : 0; // whole numbers only, 0 = no room for the smith
        words = scale < 2 ? List.of() : ui.font.split(Component.literal(forge.speech()), ForgeScene.W * scale - 14);
        bubble = scale == 2 && h - ForgeScene.HAMMER_TOP * scale >= words.size() * 10 + 14;
    }

    /** The line under the title. Without a speech bubble it says what the smith would say. */
    String help(Ui ui, int room) {
        if (bubble || !forge.opened) return "What you are forging, and for how long";
        return ui.font.width(forge.speech()) <= room ? forge.speech() : forge.brief();
    }

    /** When the forge was open the last time, as long as there is room for it. */
    String seen(Ui ui, int room) {
        if (forge.seen <= 0) return "";
        String ago = OwnedItems.ago(forge.seen);
        for (String s : new String[]{"Last look at your forge: " + ago, "Last look: " + ago, ago}) if (ui.font.width(s) <= room) return s;
        return "";
    }

    void draw(Ui ui) {
        int lx = cx;
        if (scale > 0) {
            int h = Math.min(bottom - top, ForgeScene.H * scale + 2), w = ForgeScene.W * scale + 2;
            smith(ui, h);
            Ui.frame(ui.g, cx, top, w, h, Ui.LINE);
            if (bubble) bubble(ui, w);
            lx = cx + w + 10;
        }
        if (forge.opened) slots(ui, lx);
        else {
            int y = top + 2, room = cx + cw - lx;
            if (bubble) { ui.text("Not seen yet", lx, y, Ui.GOLD); y += 14; }
            else y = wrapped(ui, forge.speech() + ".", lx, y, room, Ui.TEXT) + 4;
            wrapped(ui, ABOUT, lx, y, room, Ui.MUTED);
        }
        String note = NOTE[NOTE.length - 1];
        for (int i = NOTE.length - 1; i >= 0; i--) if (ui.font.width(NOTE[i]) <= cw) note = NOTE[i];
        ui.text(ui.fit(note, cw), cx, bottom + 3, Ui.MUTED);
    }

    /** @return where the next line would begin */
    private int wrapped(Ui ui, String text, int x, int y, int room, int color) {
        for (FormattedCharSequence l : ui.font.split(Component.literal(text), room)) if (y + 9 <= bottom) { ui.g.text(ui.font, l, x, y, color, false); y += 11; }
        return y;
    }

    // ---------------------------------------------------------------- the smith

    private void smith(Ui ui, int h) {
        long t = forge.now % (3L * ForgeScene.ROUND);
        // something is ready and something is still in the fire: he is happy for a moment, then he goes on
        boolean happy = forge.ready > 0 && (forge.next == null || t < ForgeScene.ROUND);
        ForgeScene.Mood mood = happy ? ForgeScene.Mood.READY : forge.next != null ? ForgeScene.Mood.FORGING : ForgeScene.Mood.RESTING;
        MyForge.Slot on = happy ? forge.first : forge.next;
        ForgeScene.draw(ui.g, cx + 1, top + 1, h - 2, scale, mood, on == null ? ItemStack.EMPTY : SkyblockItems.stack(on.id()), forge.now);
        if (!happy) return;
        int mid = cx + 1 + 30 * scale, y = top + h - 1 - 45 * scale;
        String s = "Ready!";
        ui.g.text(ui.font, s, Math.max(cx + 3, mid - ui.font.width(s) / 2), y, Ui.GREEN, true);
    }

    /** What he says, in a box above him with a small tail that points to his head. */
    private void bubble(Ui ui, int w) {
        int bx = cx + 4, by = top + 4, bw = w - 8, bh = words.size() * 10 + 7, tail = cx + 1 + ForgeScene.HEAD_X * scale;
        Ui.box(ui.g, bx, by, bw, bh, Ui.PANEL, Ui.FRAME);
        for (int i = 0; i < 3; i++) { // two GUI pixels per step, like the pixels of the smith
            int half = 2 * (2 - i), y = by + bh - 1 + 2 * i;
            ui.g.fill(tail - half - 1, y, tail + half + 1, y + 2, Ui.FRAME);
            if (half > 0) ui.g.fill(tail - half + 1, y, tail + half - 1, y + 2, Ui.PANEL);
        }
        for (int i = 0; i < words.size(); i++) ui.g.text(ui.font, words.get(i), bx + 5, by + 5 + i * 10, Ui.TEXT, false);
    }

    // ---------------------------------------------------------------- the slots

    private void slots(Ui ui, int lx) {
        int rh = Math.min(28, (bottom - top) / Math.max(5, forge.slots.size())), right = cx + cw, tx = lx + 21;
        boolean tall = rh >= 23; // room for a second line: the rest of a long name and the time on the clock
        for (int i = 0; i < forge.slots.size(); i++) {
            MyForge.Slot s = forge.slots.get(i);
            int ry = top + i * rh, y = ry + Math.max(0, (rh - (tall ? 22 : 12)) / 2), line = y + (tall ? 20 : 10);
            if (s.free()) {
                int mid = (ry + line) / 2;
                ForgeScene.smallAnvil(ui.g, lx + 2, mid - 4);
                ui.text("Empty", tx, mid - 4, Ui.FAINT);
                ui.g.fill(lx, line, right, line + 1, 0x6027436E);
                continue;
            }
            ItemStack st = SkyblockItems.stack(s.id());
            if (rh >= 16) ui.g.item(st, lx, tall ? y + 1 : ry + (rh - 18) / 2);
            String time = s.ready() ? "Ready" : MyForge.left(s.left()), name = (s.count() > 1 ? s.count() + "x " : "") + s.name(), rest = "", clock = tall ? forge.clock(s) : "";
            int room = right - tx - ui.font.width(time) - 6, wide = right - tx, color = color(s.id());
            if (tall && ui.font.width(name) > room) { // a long name goes on in the second line
                String first = ui.font.getSplitter().splitLines(name, room, Style.EMPTY).get(0).getString().trim();
                rest = name.substring(first.length()).trim();
                name = first;
                if (ui.font.width(rest) + ui.font.width(clock) + 8 > wide) clock = ""; // the tooltip has it too
            }
            ui.textRight(time, right, y, s.ready() ? Ui.GREEN : s == forge.next ? Ui.GOLD : Ui.TEXT);
            ui.text(ui.fit(name, room), tx, y, color);
            ui.text(ui.fit(rest, wide), tx, y + 10, color);
            ui.textRight(clock, right, y + 10, Ui.FAINT);
            // the line under a slot is its progress bar; it is only full when the item is done
            int from = tall ? lx : tx, all = right - from, full = s.ready() ? all : Math.min(all - 1, (int) Math.round(all * s.done()));
            ui.g.fill(from, line, right, line + 2, Ui.RAISE);
            ui.g.fill(from, line, from + full, line + 2, s.ready() ? 0xFF3FA653 : Ui.GOLD);
            if (ui.over(lx, ry, right - lx, rh)) tooltip(ui, s, st);
        }
    }

    private void tooltip(Ui ui, MyForge.Slot s, ItemStack st) {
        List<Component> tip = new ArrayList<>(st.isEmpty() ? List.of(Component.literal(s.name())) : Screen.getTooltipFromItem(Minecraft.getInstance(), st));
        tip.add(1, Component.literal("Forge slot " + s.number()).withColor(Ui.MUTED & 0xFFFFFF));
        tip.add(2, Component.literal(s.ready() ? "Ready " + forge.clock(s) : "Done " + forge.clock(s) + ", in " + MyForge.left(s.left())).withColor((s.ready() ? Ui.GREEN : Ui.GOLD) & 0xFFFFFF));
        tip.add(3, Component.empty());
        ui.g.setTooltipForNextFrame(ui.font, tip, Optional.empty(), ui.mx, ui.my);
    }

    private static int color(String id) {
        ForgeData.ItemInfo i = ForgeData.current.item(id);
        return i == null ? Ui.TEXT : Ui.rarity(i.name);
    }
}
