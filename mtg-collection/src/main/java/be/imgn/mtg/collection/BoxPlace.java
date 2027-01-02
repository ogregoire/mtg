package be.imgn.mtg.collection;

/**
 * Where a booster comes from: a display box, and when it left that box.
 *
 * @param box the number that identifies the box among all boxes
 * @param pack the place of the pack among those that the box hands out, from 1: the first booster taken from the box is
 *     1. It is not where the pack was cut from the runs: a box hands its packs out in an order chosen at random
 */
public record BoxPlace(long box, int pack) {
    /**
     * Creates the place.
     *
     * @throws IllegalArgumentException if the place of the pack is not positive
     */
    public BoxPlace {
        if (pack < 1) {
            throw new IllegalArgumentException("The packs of a box are counted from 1: " + pack);
        }
    }
}
