package dev.sadecebar.drills.nucleus;

import java.util.List;

/** The drops with an own scene, in the order they are shown when there is more than one. */
public enum Special {
    QUICK_CLAW("PET_ITEM_QUICK_CLAW", "Quick Claw", 0xFFA028), JADE_DYE("DYE_JADE", "Jade Dye", 0x00A86B), DIVANS_ALLOY("DIVAN_ALLOY", "Divan's Alloy", 0xFFC74A),
    /** The same scene for both, only its end tells which one it is. */
    DRAGON_EPIC("ENDER_DRAGON;3", "Ender Dragon", 0xC64BFF), DRAGON_LEGENDARY("ENDER_DRAGON;4", "Ender Dragon", 0xFFAA00),
    SHATTERED_LOCKET("SHATTERED_PENDANT", "Shattered Locket", 0xFFAA00), FROSTBITTEN_DYE("DYE_FROSTBITTEN", "Frostbitten Dye", 0x09D8EB),
    /** From a worm in the Crystal Hollows. It starts at once. */
    SCATHA("SCATHA;0", "Scatha Pet", 0xC9CCF2);

    /** From a Crystal Nucleus run, from a dragon in the Dragon's Nest, and from a Frozen Corpse. */
    public static final List<Special> NUCLEUS = List.of(QUICK_CLAW, JADE_DYE, DIVANS_ALLOY), DRAGON = List.of(DRAGON_EPIC, DRAGON_LEGENDARY), CORPSE = List.of(SHATTERED_LOCKET, FROSTBITTEN_DYE);

    public final String id, title;
    public final int color;

    Special(String id, String title, int color) { this.id = id; this.title = title; this.color = color; }

    public boolean dragon() { return DRAGON.contains(this); }
    public boolean corpse() { return CORPSE.contains(this); }

    /** By its name in the loot lines of a Crystal Nucleus run. */
    public static Special of(String name) {
        for (Special s : NUCLEUS) if (s.title.equalsIgnoreCase(name)) return s;
        return null;
    }
    /** By its id in the loot of a Frozen Corpse. */
    static Special ofCorpse(String id) {
        for (Special s : CORPSE) if (s.id.equals(id)) return s;
        return null;
    }
}
