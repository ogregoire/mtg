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
