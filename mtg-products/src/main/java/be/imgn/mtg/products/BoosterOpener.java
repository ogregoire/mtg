package be.imgn.mtg.products;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Opens boosters: decides which cards a pack holds, as the factory does when it cuts the sheets and fills the packs. It
 * keeps nothing: all the chance comes from the generator that the caller gives, so that the same generator gives the
 * same pack.
 */
public final class BoosterOpener {
    /** After how many packs with a repeated card it gives up: the sheets are then wrong, not the luck. */
    private static final int ATTEMPTS = 1000;

    /** Creates the opener. */
    public BoosterOpener() {}

    /**
     * Opens a booster.
     *
     * <p>No card is twice among the cards that are not foils. The runs of a real product make that sure: the copies of
     * a card are further apart than what a pack takes. Should a pack still repeat a card, the whole pack is cut again,
     * so that every pack without a repeated card keeps its share.
     *
     * @param product the kind of booster
     * @param random where the chance comes from
     * @return the cards, in the order of the pack, with the foil last if there is one
     * @throws IllegalStateException if the sheets of the product cannot give a pack without a repeated card
     */
    public List<PrintData> open(BoosterProduct product, RandomGenerator random) {
        for (var attempt = 0; attempt < ATTEMPTS; attempt++) {
            var pack = cut(product, random);
            if (hasNoRepeatedCard(pack)) {
                return pack;
            }
        }
        throw new IllegalStateException(
                "The sheets of %s give no pack without a repeated card".formatted(product.code()));
    }

    private static boolean hasNoRepeatedCard(List<PrintData> pack) {
        var cards = new HashSet<UUID>();
        return pack.stream()
                .filter(print -> print.finish() == Finish.NONFOIL)
                .allMatch(print -> cards.add(print.oracleId()));
    }

    private static List<PrintData> cut(BoosterProduct product, RandomGenerator random) {
        var foilSlot = foilSlot(product, random);
        var pack = new ArrayList<PrintData>();
        for (var slot : product.slots()) {
            var variant = variant(slot, random);
            var hasFoil = foilSlot.filter(slot::equals).isPresent();
            for (var take : hasFoil ? variant.takesWithFoil() : variant.takes()) {
                pack.addAll(take(product, take, random));
            }
        }
        foilSlot.flatMap(PackSlot::foil)
                .ifPresent(foil -> pack.addAll(take(product, new Take(foil.sheet(), 1), random)));
        return pack;
    }

    /** Decides whether the pack has a foil, and of which slot. */
    private static Optional<PackSlot> foilSlot(BoosterProduct product, RandomGenerator random) {
        var chance = product.foilChance();
        var total = product.foilWeight();
        if (total == 0 || random.nextInt(chance.denominator()) >= chance.numerator()) {
            return Optional.empty();
        }
        var roll = random.nextInt(total);
        for (var slot : product.slots()) {
            var weight = slot.foil().map(PackSlot.Foil::weight).orElse(0);
            if (roll < weight) {
                return Optional.of(slot);
            }
            roll -= weight;
        }
        throw new IllegalStateException("The weights of the foils changed");
    }

    private static PackVariant variant(PackSlot slot, RandomGenerator random) {
        var total = slot.variants().stream().mapToInt(PackVariant::weight).sum();
        var roll = random.nextInt(total);
        for (var variant : slot.variants()) {
            if (roll < variant.weight()) {
                return variant;
            }
            roll -= variant.weight();
        }
        throw new IllegalStateException("The weights of the variants changed");
    }

    private static List<PrintData> take(BoosterProduct product, Take take, RandomGenerator random) {
        if (take.count() == 0) {
            return List.of();
        }
        var run = product.run(take.from());
        if (run.isPresent()) {
            var slots = run.orElseThrow().slots().size();
            return run.orElseThrow().cut(random.nextInt(slots), take.count());
        }
        return different(product.unordered(take.from()).orElseThrow(), take.count(), random);
    }

    /** Takes different cards from a sheet without a known order, each with the chance that its copies give it. */
    private static List<PrintData> different(PrintSheet.Unordered sheet, int count, RandomGenerator random) {
        var taken = new ArrayList<PrintData>();
        var cards = new HashSet<UUID>();
        while (taken.size() < count) {
            var total = sheet.copies().entrySet().stream()
                    .filter(entry -> !cards.contains(entry.getKey().oracleId()))
                    .mapToInt(entry -> entry.getValue())
                    .sum();
            if (total == 0) {
                throw new IllegalStateException(
                        "The sheet %s has fewer than %d different cards".formatted(sheet.name(), count));
            }
            var roll = random.nextInt(total);
            for (var entry : sheet.copies().entrySet()) {
                if (cards.contains(entry.getKey().oracleId())) {
                    continue;
                }
                if (roll < entry.getValue()) {
                    taken.add(entry.getKey());
                    cards.add(entry.getKey().oracleId());
                    break;
                }
                roll -= entry.getValue();
            }
        }
        return taken;
    }
}
