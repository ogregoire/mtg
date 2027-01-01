package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/** Which activated abilities can't be activated. */
@Rule("602.5")
public sealed interface ActivatedAbilities {
    /** What "unless they're" can be said of. */
    sealed interface Excepted extends ActivatedAbilities permits ManaAbilities {}

    /** All of them: the card says only "activated abilities". */
    record Any() implements ActivatedAbilities {}

    /** The mana abilities. */
    @Rule("605.1a")
    record ManaAbilities() implements Excepted {}

    /**
     * All of them except some, as in "unless they're mana abilities".
     *
     * @param abilities the only abilities that can be activated
     */
    record Except(Excepted abilities) implements ActivatedAbilities {
        public Except {
            requireNonNull(abilities, "abilities");
        }
    }
}
