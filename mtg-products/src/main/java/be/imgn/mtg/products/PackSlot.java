package be.imgn.mtg.products;

import java.util.List;
import java.util.Optional;

/**
 * A part of a pack that holds cards of one kind, such as its commons.
 *
 * @param name the kind of cards
 * @param variants the ways to fill it, of which one is chosen for each pack by its weight
 * @param foil the foil that can take the place of one of its cards, if this kind has foils
 */
public record PackSlot(String name, List<PackVariant> variants, Optional<Foil> foil) {
    /**
     * Creates the slot.
     *
     * @throws IllegalArgumentException if it has no variant, or if its variants have different sizes
     */
    public PackSlot {
        variants = List.copyOf(variants);
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("The slot " + name + " has no variant");
        }
        var size = variants.getFirst().size();
        for (var variant : variants) {
            var withFoil = PackVariant.size(variant.takesWithFoil());
            if (variant.size() != size || (foil.isPresent() && withFoil != size - 1)) {
                throw new IllegalArgumentException(
                        "Every variant of the slot %s must give %d cards, and one fewer with a foil"
                                .formatted(name, size));
            }
        }
    }

    /**
     * Returns how many cards the slot holds, the foil included.
     *
     * @return the number of cards
     */
    public int size() {
        return variants.getFirst().size();
    }

    /**
     * The foil of a slot.
     *
     * @param sheet the name of the sheet of the foils, whose order is not known
     * @param weight how often the foil of a pack is of this slot, compared with the other slots
     */
    public record Foil(String sheet, int weight) {
        public Foil {
            if (weight < 1) {
                throw new IllegalArgumentException("The weight of a foil must be positive: " + weight);
            }
        }
    }
}
