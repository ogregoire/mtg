package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;

/** The card types. */
@Rule("205.2a")
public enum CardType {
    /** Artifact. */
    ARTIFACT,
    /** Battle. */
    BATTLE,
    /** Conspiracy. */
    CONSPIRACY,
    /** Creature. */
    CREATURE,
    /** Dungeon. */
    DUNGEON,
    /** Enchantment. */
    ENCHANTMENT,
    /** Instant. */
    INSTANT,
    /** Kindred. */
    KINDRED,
    /** Land. */
    LAND,
    /** Phenomenon. */
    PHENOMENON,
    /** Plane. */
    PLANE,
    /** Planeswalker. */
    PLANESWALKER,
    /** Scheme. */
    SCHEME,
    /** Sorcery. */
    SORCERY,
    /** Vanguard. */
    VANGUARD
}
