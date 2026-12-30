package be.imgn.mtg.parser;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.card.CardDefinition;
import java.util.List;

/** What became of the data of a card. */
public sealed interface ParseResult {
    /**
     * All of the card is in the model.
     *
     * @param definition the model
     * @param ignored the words without a function in the rules, which the model leaves out
     */
    @Rule("207.2")
    record Parsed(CardDefinition definition, List<String> ignored) implements ParseResult {
        public Parsed {
            requireNonNull(definition, "definition");
            ignored = List.copyOf(ignored);
        }
    }

    /**
     * A part of the card is not understood.
     *
     * @param face the name of the face
     * @param text the text that failed, from the first place where it did
     * @param reason why it failed
     */
    record Failed(String face, String text, String reason) implements ParseResult {
        public Failed {
            requireNonNull(face, "face");
            requireNonNull(text, "text");
            requireNonNull(reason, "reason");
        }
    }
}
