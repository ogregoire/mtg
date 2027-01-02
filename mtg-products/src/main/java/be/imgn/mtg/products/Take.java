package be.imgn.mtg.products;

/**
 * A number of cards that a pack takes from one source. From a run they are cards that follow each other, from a
 * position chosen at random: sequential collation. From a sheet without a known order they are different cards, each
 * chosen at random with the chance that its number of copies gives it.
 *
 * @param from the name of a run, or of a sheet without a known order
 * @param count how many cards, which may be none
 */
public record Take(String from, int count) {
    /**
     * Creates the take.
     *
     * @throws IllegalArgumentException if the number is negative
     */
    public Take {
        if (count < 0) {
            throw new IllegalArgumentException("A pack cannot take %d cards from %s".formatted(count, from));
        }
    }
}
