package dev.sadecebar.drills.popup;

import dev.sadecebar.drills.ui.ModIcon;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** A small button in the Game Menu (Esc) that opens the menu of the mod. Only there in Hypixel SkyBlock. It looks for a free spot, so it never covers buttons of other mods. */
final class PauseButton extends Button {
    private static final int SIZE = 20, GAP = 4;
    private static final Component NAME = Component.literal("Sadecebar's Mod");

    private PauseButton(int x, int y, PauseScreen screen) {
        super(x, y, SIZE, SIZE, NAME, b -> Minecraft.getInstance().gui.setScreen(InSkyblock.menu(screen)), DEFAULT_NARRATION);
        setTooltip(Tooltip.create(NAME));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        extractDefaultSprite(g);
        ModIcon.draw(g, getX() + 2, getY() + 2);
    }

    static void init() {
        Identifier last = Identifier.fromNamespaceAndPath("sadecebar_drills", "after_other_buttons");
        ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, last); // other mods add their buttons first
        ScreenEvents.AFTER_INIT.register(last, (mc, screen, w, h) -> {
            try {
                if (!(screen instanceof PauseScreen p) || !p.showsPauseMenu() || !InSkyblock.now()) return;
                List<AbstractWidget> all = Screens.getWidgets(screen);
                int[] at = spot(all, w, h);
                if (at != null) all.add(new PauseButton(at[0], at[1], p));
            } catch (Throwable ignored) { }
        });
    }

    /** Beside the row with Advancements if that is free, otherwise beside another row, otherwise the bottom left corner. */
    private static int[] spot(List<AbstractWidget> all, int w, int h) {
        AbstractWidget wide = null, adv = null;
        String advName = Component.translatable("gui.advancements").getString();
        for (AbstractWidget a : all) {
            if (!a.visible || a.getHeight() != SIZE) continue;
            if (wide == null || a.getWidth() > wide.getWidth()) wide = a;
            if (a.getMessage().getString().equals(advName)) adv = a;
        }
        List<int[]> spots = new ArrayList<>();
        if (wide != null) {
            int left = wide.getX(), right = left + wide.getWidth();
            TreeSet<Integer> rows = new TreeSet<>();
            for (AbstractWidget a : all) if (a.visible && a.getHeight() == SIZE && a.getX() >= left && a.getX() + a.getWidth() <= right) rows.add(a.getY());
            List<Integer> order = new ArrayList<>(rows);
            if (adv != null && order.remove((Integer) adv.getY())) order.add(0, adv.getY());
            for (int y : order) spots.add(new int[]{right + GAP, y});
            for (int y : order) spots.add(new int[]{left - GAP - SIZE, y});
        }
        spots.add(new int[]{GAP, h - GAP - SIZE});
        for (int[] s : spots) if (free(all, s[0], s[1], w, h)) return s;
        return null;
    }

    private static boolean free(List<AbstractWidget> all, int x, int y, int w, int h) {
        if (x < 2 || y < 2 || x + SIZE > w - 2 || y + SIZE > h - 2) return false;
        for (AbstractWidget a : all)
            if (a.visible && x < a.getX() + a.getWidth() + 2 && a.getX() < x + SIZE + 2 && y < a.getY() + a.getHeight() + 2 && a.getY() < y + SIZE + 2) return false;
        return true;
    }
}
