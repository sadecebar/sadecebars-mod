package dev.sadecebar.drills.shards;

import java.util.Objects;

/** Everything about the player that changes the calculation. Attribute levels are 0 to 10. */
public final class ShardStats implements Cloneable {
    /** Hunting Fortune as the game shows it, without the bonuses for one rarity. */
    public double fortune;
    public int newt, salamander, lizardKing, leviathan, python, kingCobra, seaSerpent, tiamat, crocodile;
    public boolean noWoodenBait, noChameleon;
    /** 0 = no Kuudra */
    public int kuudraTier;
    /** Seconds one fusion takes. */
    public double fuseSeconds = 0.8;

    @Override public ShardStats clone() { try { return (ShardStats) super.clone(); } catch (CloneNotSupportedException e) { throw new AssertionError(e); } }

    @Override public boolean equals(Object x) {
        return x instanceof ShardStats o && fortune == o.fortune && newt == o.newt && salamander == o.salamander && lizardKing == o.lizardKing && leviathan == o.leviathan && python == o.python
                && kingCobra == o.kingCobra && seaSerpent == o.seaSerpent && tiamat == o.tiamat && crocodile == o.crocodile && noWoodenBait == o.noWoodenBait && noChameleon == o.noChameleon
                && kuudraTier == o.kuudraTier && fuseSeconds == o.fuseSeconds;
    }
    @Override public int hashCode() { return Objects.hash(fortune, newt, salamander, lizardKing, leviathan, python, kingCobra, seaSerpent, tiamat, crocodile, noWoodenBait, noChameleon, kuudraTier, fuseSeconds); }
}
