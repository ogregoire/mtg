package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;

/** What a token is as it is created: what the effect says of it, or a copy of another object. */
@Rule({"111.3", "707.2"})
public sealed interface CreatedToken permits TokenDefinition, CreatedToken.CopyOf {
    /**
     * A copy of an object, as in "a token that's a copy of the exiled card": the token has the copiable values of that
     * object, as they are when the token is created.
     *
     * @param original the object that is copied
     */
    @Rule({"707.2", "707.5"})
    record CopyOf(Selection.OfObjects original) implements CreatedToken {
        public CopyOf {
            requireNonNull(original, "original");
        }
    }
}
