package be.imgn.mtg.products;

import java.util.List;

/**
 * One of the ways in which a slot of a pack is filled. Packs are cut one after the other from runs of different
 * lengths, so that the number of cards from each run changes from pack to pack.
 *
 * @param weight how often this way is used, compared with the other ways of the slot
 * @param takes what the pack takes, in the order of the pack
 * @param takesWithFoil what it takes instead when a foil of this slot is in the pack: one card fewer
 */
public record PackVariant(int weight, List<Take> takes, List<Take> takesWithFoil) {
    /**
     * Creates the variant.
     *
     * @throws IllegalArgumentException if the weight is not positive
     */
    public PackVariant {
        takes = List.copyOf(takes);
        takesWithFoil = List.copyOf(takesWithFoil);
        if (weight < 1) {
            throw new IllegalArgumentException("The weight of a variant must be positive: " + weight);
        }
    }

    /**
     * Returns how many cards the variant gives.
     *
     * @return the number of cards without a foil
     */
    public int size() {
        return size(takes);
    }

    static int size(List<Take> takes) {
        return takes.stream().mapToInt(Take::count).sum();
    }
}
