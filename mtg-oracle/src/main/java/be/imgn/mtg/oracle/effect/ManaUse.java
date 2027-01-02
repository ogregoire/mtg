package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;

/** What mana is spent on, when an effect says how a player may or must spend it. */
@Rule({"601.2h", "609.4b"})
public sealed interface ManaUse {
    /** The X of the cost of the object with the ability, as in "spend only black mana on X". */
    @Rule("107.3a")
    record X() implements ManaUse {}

    /**
     * The activation costs of abilities, as in "to pay the activation costs of this creature's abilities".
     *
     * @param sources the objects whose abilities these are
     */
    @Rule({"602.1a", "602.1e"})
    record ActivationCosts(ObjectFilter sources) implements ManaUse {
        public ActivationCosts {
            requireNonNull(sources, "sources");
        }
    }
}
