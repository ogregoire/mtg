package be.imgn.mtg.products;

import be.imgn.mtg.carddata.PrintData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Fills packs one after the other, as one line of the factory does: it remembers where it is on every run, and which
 * cards of the sheets without a known order it has not used yet. It lives as long as the cutting of one box.
 */
final class Collation {
    private final BoosterProduct product;
    private final RandomGenerator random;

    /** The next slot of each run, by the name of the run. A run starts at a place chosen at random. */
    private final Map<String, Integer> positions = new HashMap<>();

    /** What is left of each sheet without a known order, by its name, in the order in which it is used. */
    private final Map<String, List<PrintData>> piles = new HashMap<>();

    Collation(BoosterProduct product, RandomGenerator random) {
        this.product = product;
        this.random = random;
    }

    /** Fills the next pack. */
    List<PrintData> pack() {
        var foilSlot = foilSlot();
        var pack = new ArrayList<PrintData>();
        for (var slot : product.slots()) {
            var variant = variant(slot);
            var hasFoil = foilSlot.filter(slot::equals).isPresent();
            for (var take : hasFoil ? variant.takesWithFoil() : variant.takes()) {
                pack.addAll(take(take));
            }
        }
        foilSlot.flatMap(PackSlot::foil)
                .ifPresent(foil -> pack.add(foil(product.unordered(foil.sheet()).orElseThrow())));
        return pack;
    }

    /** Decides whether the pack has a foil, and of which slot. */
    private Optional<PackSlot> foilSlot() {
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

    private PackVariant variant(PackSlot slot) {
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

    private List<PrintData> take(Take take) {
        if (take.count() == 0) {
            return List.of();
        }
        var found = product.run(take.from());
        if (found.isPresent()) {
            var run = found.orElseThrow();
            var slots = run.slots().size();
            var start = positions.computeIfAbsent(run.name(), name -> random.nextInt(slots));
            positions.put(run.name(), (start + take.count()) % slots);
            return run.cut(start, take.count());
        }
        return different(product.unordered(take.from()).orElseThrow(), take.count());
    }

    /**
     * Takes different cards from a sheet without a known order: the next ones of its pile, which holds every copy of
     * the sheet in an order chosen at random. No copy comes again before the pile is used up; then a new pile starts.
     */
    private List<PrintData> different(PrintSheet.Unordered sheet, int count) {
        var pile = piles.computeIfAbsent(sheet.name(), name -> new ArrayList<>());
        var taken = new ArrayList<PrintData>();
        var cards = new HashSet<UUID>();
        var shuffles = 0;
        while (taken.size() < count) {
            var next = pile.stream()
                    .filter(print -> !cards.contains(print.oracleId()))
                    .findFirst();
            if (next.isPresent()) {
                pile.remove(next.orElseThrow());
                taken.add(next.orElseThrow());
                cards.add(next.orElseThrow().oracleId());
            } else if (shuffles++ == 0) {
                pile.addAll(shuffled(sheet));
            } else {
                throw new IllegalStateException(
                        "The sheet %s has fewer than %d different cards".formatted(sheet.name(), count));
            }
        }
        return taken;
    }

    /** Returns every copy of a sheet, in an order chosen at random. */
    private List<PrintData> shuffled(PrintSheet.Unordered sheet) {
        var copies = new ArrayList<PrintData>();
        sheet.copies().forEach((print, count) -> {
            for (var copy = 0; copy < count; copy++) {
                copies.add(print);
            }
        });
        for (var last = copies.size() - 1; last > 0; last--) {
            Collections.swap(copies, last, random.nextInt(last + 1));
        }
        return copies;
    }

    /** Takes one foil: any copy of its sheet, each with the same chance, whatever the packs before hold. */
    private PrintData foil(PrintSheet.Unordered sheet) {
        var roll = random.nextInt(
                sheet.copies().values().stream().mapToInt(count -> count).sum());
        for (var entry : sheet.copies().entrySet()) {
            if (roll < entry.getValue()) {
                return entry.getKey();
            }
            roll -= entry.getValue();
        }
        throw new IllegalStateException("The copies of the sheet changed");
    }
}
