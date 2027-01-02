package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;

/** What mana is spent on, when an effect says how a player may spend it. */
@Rule("609.4b")
public sealed interface ManaUse {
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
