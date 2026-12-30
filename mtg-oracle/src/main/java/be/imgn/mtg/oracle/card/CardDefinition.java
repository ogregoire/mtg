package be.imgn.mtg.oracle.card;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * A complete card, as the engine needs it.
 *
 * @param layout the faces of the card and their arrangement
 */
@Rule("108.1")
public record CardDefinition(Layout layout) {
    public CardDefinition {
        requireNonNull(layout, "layout");
    }
}
