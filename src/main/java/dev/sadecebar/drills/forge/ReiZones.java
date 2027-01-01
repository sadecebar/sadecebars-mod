package dev.sadecebar.drills.forge;

import dev.sadecebar.drills.shards.ShardFeature;
import dev.sadecebar.drills.ui.SidePanel;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.List;

/** Only loaded when Roughly Enough Items is installed: keeps its item list out of the panels of this mod. */
public class ReiZones implements REIClientPlugin {
    @Override
    public void registerExclusionZones(ExclusionZones zones) {
        zones.register(AbstractContainerScreen.class, screen -> {
            for (SidePanel p : new SidePanel[]{ForgeFeature.I.panel(), ShardFeature.I.panel(), dev.sadecebar.drills.acc.AccFeature.I.panel()}) {
                int[] b = p == null ? null : p.bounds();
                if (b != null) return List.of(new Rectangle(b[0], b[1], b[2], b[3]));
            }
            return List.of();
        });
    }
}
