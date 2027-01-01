package dev.sadecebar.drills.nucleus;

/** One Scatha pet that dropped. What is not known yet can come a moment later. */
final class ScathaPet {
    /** 0 common .. 4 legendary */
    int rank;
    /** true = the item or the line said it, false = common, because nothing else drops since the 0.28 update */
    boolean sure;
    /** the number behind the drop, "108", or null */
    String magic;
    /** the pet came with Scatha number so many since the last one, 0 = nobody knows */
    int kills;

    /** what the player has killed it with, or has in the hand; can be empty */
    net.minecraft.world.item.ItemStack tool = net.minecraft.world.item.ItemStack.EMPTY;

    ScathaPet(int rank, String magic, int kills) { sure = rank >= 0; this.rank = Math.max(0, rank); this.magic = magic; this.kills = kills; }
    String id() { return "SCATHA;" + rank; }
}
