package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.effect.TokenDefinition;

/** What an object is, apart from where it is. */
@Rule("109.1")
public sealed interface Nature {
    /**
     * A card.
     *
     * @param id the physical card
     * @param definition what is printed on it
     */
    @Rule("108.2")
    record Card(CardId id, CardDefinition definition) implements Nature {
        public Card {
            requireNonNull(id, "id");
            requireNonNull(definition, "definition");
        }
    }

    /**
     * A token.
     *
     * @param definition the characteristics that the effect gave it
     */
    @Rule("111.1")
    record Token(TokenDefinition definition) implements Nature {
        public Token {
            requireNonNull(definition, "definition");
        }
    }
}
