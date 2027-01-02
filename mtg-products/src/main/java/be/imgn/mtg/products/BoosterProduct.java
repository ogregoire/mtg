package be.imgn.mtg.products;

import be.imgn.gaia.core.math.IntFraction;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A kind of booster: the sheets that its cards are cut from, and what a pack takes from them. It is only data: a
 * {@link BoosterOpener} opens it.
 *
 * <p>A pack holds at most one foil. The foil takes the place of a card of its own slot, and may be the same card as
 * another card of the pack. Cards that are not foils are all different.
 *
 * @param code the code that names the product, in lower case
 * @param name the name shown to a player
 * @param set the code of the set of its cards
 * @param sheets the print sheets
 * @param slots the parts of the pack, in the order of the pack; a foil comes after all of them
 * @param foilChance the chance that a pack holds a foil
 * @param boxSize how many packs a display box holds
 */
public record BoosterProduct(
        String code,
        String name,
        String set,
        List<PrintSheet> sheets,
        List<PackSlot> slots,
        IntFraction foilChance,
        int boxSize) {
    /**
     * Creates the product.
     *
     * @throws IllegalArgumentException if a slot takes cards from a run or a sheet that does not exist, or more than
     *     there are, if the chance of a foil is not between 0 and 1, or if a box holds no pack
     */
    public BoosterProduct {
        sheets = List.copyOf(sheets);
        slots = List.copyOf(slots);
        if (foilChance.signum() < 0 || foilChance.compareTo(IntFraction.ONE) > 0) {
            throw new IllegalArgumentException("The chance of a foil is not between 0 and 1: " + foilChance);
        }
        if (boxSize < 1) {
            throw new IllegalArgumentException("A box holds at least one pack: " + boxSize);
        }
        for (var slot : slots) {
            for (var variant : slot.variants()) {
                check(sheets, variant.takes());
                check(sheets, variant.takesWithFoil());
            }
            if (slot.foil().isPresent()
                    && findUnordered(sheets, slot.foil().orElseThrow().sheet()).isEmpty()) {
                throw new IllegalArgumentException("There is no sheet without an order named "
                        + slot.foil().orElseThrow().sheet());
            }
        }
    }

    private static void check(List<PrintSheet> sheets, List<Take> takes) {
        for (var take : takes) {
            var available = findRun(sheets, take.from())
                    .map(run -> run.slots().size())
                    .or(() -> findUnordered(sheets, take.from())
                            .map(sheet -> sheet.copies().size()))
                    .orElseThrow(() -> new IllegalArgumentException("There is no run or sheet named " + take.from()));
            if (take.count() > available) {
                throw new IllegalArgumentException(
                        "%s has %d cards, fewer than %d".formatted(take.from(), available, take.count()));
            }
        }
    }

    private static Optional<PrintRun> findRun(List<PrintSheet> sheets, String name) {
        return sheets.stream()
                .filter(PrintSheet.Sequenced.class::isInstance)
                .flatMap(sheet -> ((PrintSheet.Sequenced) sheet).runs().stream())
                .filter(run -> run.name().equals(name))
                .findFirst();
    }

    private static Optional<PrintSheet.Unordered> findUnordered(List<PrintSheet> sheets, String name) {
        return sheets.stream()
                .filter(sheet -> sheet.name().equals(name))
                .filter(PrintSheet.Unordered.class::isInstance)
                .map(PrintSheet.Unordered.class::cast)
                .findFirst();
    }

    /**
     * Finds a run.
     *
     * @param name its name
     * @return the run, if a sheet has one with this name
     */
    public Optional<PrintRun> run(String name) {
        return findRun(sheets, name);
    }

    /**
     * Finds a sheet whose order is not known.
     *
     * @param name its name
     * @return the sheet, if there is one with this name
     */
    public Optional<PrintSheet.Unordered> unordered(String name) {
        return findUnordered(sheets, name);
    }

    /**
     * Returns how many cards a pack holds.
     *
     * @return the number of cards
     */
    public int size() {
        return slots.stream().mapToInt(PackSlot::size).sum();
    }

    /**
     * Returns the chance of each foil, as exact fractions that add up to 1.
     *
     * @return the chance that the foil of a pack is of each slot, by the name of the slot, and the chance that a pack
     *     has no foil, under an empty name
     */
    public Map<String, IntFraction> foilChances() {
        var chances = new LinkedHashMap<String, IntFraction>();
        var total = foilWeight();
        chances.put("", total == 0 ? IntFraction.ONE : IntFraction.ONE.minus(foilChance));
        for (var slot : slots) {
            slot.foil()
                    .ifPresent(
                            foil -> chances.put(slot.name(), foilChance.times(IntFraction.of(foil.weight(), total))));
        }
        return chances;
    }

    /** Returns the sum of the weights of the foils of all slots. */
    int foilWeight() {
        return slots.stream()
                .mapToInt(slot -> slot.foil().map(PackSlot.Foil::weight).orElse(0))
                .sum();
    }
}
