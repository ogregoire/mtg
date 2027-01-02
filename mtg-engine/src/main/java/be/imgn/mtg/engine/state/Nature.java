package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;

/** What an object is, apart from where it is. */
@Rule("109.1")
public sealed interface Nature {
    /**
     * Returns whether this is a token.
     *
     * @return whether it is one
     */
    @Rule("111.1")
    default boolean isToken() {
        return this instanceof Token || this instanceof TokenCopy;
    }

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

    /**
     * A token that was created as a copy of an object.
     *
     * @param values the copiable values of that object when the token was created, which are those of the token
     */
    @Rule({"111.3", "707.2", "707.2b"})
    record TokenCopy(Characteristics values) implements Nature {
        public TokenCopy {
            requireNonNull(values, "values");
        }
    }

    /**
     * A copy of a card that an effect created to be cast. It is not a card and not a token, and it ceases to exist in
     * any zone but the stack and the battlefield.
     *
     * @param values the copiable values of the card when the copy was created, which are those of the copy
     */
    @Rule({"707.2", "707.10a", "707.12"})
    record CardCopy(Characteristics values) implements Nature {
        public CardCopy {
            requireNonNull(values, "values");
        }
    }

    /**
     * An activated or triggered ability on the stack.
     *
     * @param source the object that the ability comes from
     * @param condition what must still be true when it resolves
     * @param instructions what it does
     * @param inherited the targets of the spell or ability that created it, if it is a delayed triggered ability
     * @param kind whether it was activated or triggered
     */
    @Rule({"113.7a", "405.4", "603.4", "603.7c"})
    record StackAbility(
            ObjectId source, Condition condition, Instructions instructions, List<List<Subject>> inherited, Kind kind)
            implements Nature {
        public StackAbility {
            requireNonNull(kind, "kind");
            inherited = inherited.stream().map(List::copyOf).toList();
            requireNonNull(source, "source");
            requireNonNull(condition, "condition");
            requireNonNull(instructions, "instructions");
        }

        /** How an ability came to be on the stack. */
        @Rule({"602.2a", "603.3"})
        public enum Kind {
            /** A player activated it. */
            ACTIVATED,
            /** It triggered. */
            TRIGGERED
        }
    }
}
