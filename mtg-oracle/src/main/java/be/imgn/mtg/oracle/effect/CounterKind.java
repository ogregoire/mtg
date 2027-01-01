package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;

/** A kind of counter. */
@Rule("122.1")
public sealed interface CounterKind {
    /**
     * A counter that changes power and toughness.
     *
     * @param power what it adds to power
     * @param toughness what it adds to toughness
     */
    @Rule("122.1a")
    record PowerToughness(int power, int toughness) implements CounterKind {}

    /**
     * A counter that gives a keyword ability.
     *
     * @param keyword the keyword
     */
    @Rule("122.1b")
    record Keyword(KeywordAbility.Simple keyword) implements CounterKind {
        public Keyword {
            requireNonNull(keyword, "keyword");
        }
    }

    /** Counters whose meaning comes from the rules or from the abilities that use them. */
    @Rule("122.1")
    enum Marker implements CounterKind {
        /** Loyalty. */
        @Rule("122.1e")
        LOYALTY,
        /** Defense. */
        @Rule("122.1g")
        DEFENSE,
        /** Charge. */
        CHARGE,
        /** Fate. */
        FATE,
        /** Flood. */
        FLOOD
    }

    /** A counter of any kind, for a card that names none, as in "remove a counter from a permanent you control". */
    @Rule("122.1")
    record AnyKind() implements CounterKind {}
}
