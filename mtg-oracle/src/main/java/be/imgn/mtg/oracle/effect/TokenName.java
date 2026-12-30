package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.card.Named;

/** The name of a token. */
@Rule("111.4")
public sealed interface TokenName {
    /**
     * A name that the effect gives.
     *
     * @param name the name
     */
    @Rule("111.4")
    record Explicit(Named name) implements TokenName {
        public Explicit {
            requireNonNull(name, "name");
        }
    }

    /** The subtypes, followed by "Token". */
    @Rule("111.4")
    record FromSubtypes() implements TokenName {}
}
