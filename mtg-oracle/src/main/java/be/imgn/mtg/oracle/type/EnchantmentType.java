package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The enchantment types. */
@Rule("205.3h")
public enum EnchantmentType implements Subtype {
    /** Aura. */
    AURA,
    /** Background. */
    BACKGROUND,
    /** Cartouche. */
    CARTOUCHE,
    /** Case. */
    CASE,
    /** Class. */
    CLASS,
    /** Curse. */
    CURSE,
    /** Plan. */
    PLAN,
    /** Role. */
    ROLE,
    /** Room. */
    ROOM,
    /** Rune. */
    RUNE,
    /** Saga. */
    SAGA,
    /** Shard. */
    SHARD,
    /** Shrine. */
    SHRINE;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.ENCHANTMENT);
    }
}
