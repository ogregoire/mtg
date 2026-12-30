package be.imgn.mtg.oracle.card;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * A name: the only text in the model.
 *
 * @param name the name, in English
 */
@Rule("201.1")
public record Named(String name) implements NameChoice {
    public Named {
        requireNonNull(name, "name");
        checkArgument(!name.isBlank(), "a name must not be blank");
    }
}
