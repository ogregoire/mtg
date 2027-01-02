package be.imgn.mtg.carddata;

import java.util.UUID;

/**
 * Identifies a print: one physical version of a card. Scryfall gives one identifier to a card of a set with a collector
 * number, whatever its finish, so the finish is a part of the identity. It never changes, so that an inventory can
 * refer to it.
 *
 * @param scryfallId the identifier that Scryfall gives to the card of this set and number
 * @param finish the finish
 */
public record PrintId(UUID scryfallId, Finish finish) implements Comparable<PrintId> {
    private static final char SEPARATOR = ':';

    /**
     * Reads an identifier from its text.
     *
     * @param text the text that {@link #toString} returns
     * @return the identifier
     * @throws IllegalArgumentException if the text is not an identifier
     */
    public static PrintId parse(String text) {
        var separator = text.indexOf(SEPARATOR);
        if (separator < 0) {
            throw new IllegalArgumentException("Not the identifier of a print: " + text);
        }
        return new PrintId(UUID.fromString(text.substring(0, separator)), Finish.of(text.substring(separator + 1)));
    }

    @Override
    public int compareTo(PrintId other) {
        var byCard = scryfallId.compareTo(other.scryfallId);
        return byCard != 0 ? byCard : finish.compareTo(other.finish);
    }

    /** Returns the text that is stored: the identifier of Scryfall, a colon and the finish. */
    @Override
    public String toString() {
        return scryfallId.toString() + SEPARATOR + finish.code();
    }
}
