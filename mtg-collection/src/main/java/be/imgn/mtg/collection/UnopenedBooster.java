package be.imgn.mtg.collection;

import java.util.Optional;

/**
 * A booster that a player owns and has not opened. Its cards were fixed when its box was cut, and nobody sees them
 * before it is opened.
 *
 * @param id the number that identifies it among all boosters
 * @param product the code of the kind of booster
 * @param place the box that it comes from and its place in it; none for a booster from before the boxes, whose cards
 *     are decided when it is opened
 */
public record UnopenedBooster(long id, String product, Optional<BoxPlace> place) {
    /**
     * Creates a booster that comes from no box.
     *
     * @param id the number that identifies it among all boosters
     * @param product the code of the kind of booster
     */
    public UnopenedBooster(long id, String product) {
        this(id, product, Optional.empty());
    }
}
