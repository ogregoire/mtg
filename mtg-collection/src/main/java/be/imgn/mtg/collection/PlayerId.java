package be.imgn.mtg.collection;

/**
 * Identifies the player who owns a collection.
 *
 * @param name the name, which is not blank
 */
public record PlayerId(String name) {
    /**
     * Creates the identifier.
     *
     * @throws IllegalArgumentException if the name is blank
     */
    public PlayerId {
        if (name.isBlank()) {
            throw new IllegalArgumentException("A player needs a name");
        }
    }
}
