package be.imgn.mtg.products;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Opens boosters: decides which cards a pack holds, as the factory does when it cuts the sheets and fills the packs,
 * one pack or a whole display box. It keeps nothing: all the chance comes from the generator that the caller gives, so
 * that the same generator gives the same pack.
 */
public final class BoosterOpener {
    /** After how many packs with a repeated card it gives up: the sheets are then wrong, not the luck. */
    private static final int ATTEMPTS = 1000;

    /** Creates the opener. */
    public BoosterOpener() {}

    /**
     * Opens a booster that comes from no box: a pack taken at random from the whole production, cut from a place chosen
     * at random on each run.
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
            var pack = new Collation(product, random).pack();
            if (hasNoRepeatedCard(pack)) {
                return pack;
            }
        }
        throw new IllegalStateException(
                "The sheets of %s give no pack without a repeated card".formatted(product.code()));
    }

    /**
     * Fills a display box: as many packs as a box of the product holds, cut one after the other. The box starts at a
     * place chosen at random on each run, and each pack continues on each run where the pack before it stopped, going
     * back to the first card after the last. Cards that follow each other on a run are therefore in packs that follow
     * each other, and a card comes again only after the whole run. From a sheet without a known order, no copy comes
     * again before every copy was used. Which way each part of a pack is filled, and its foil, are decided for each
     * pack. The order in which the packs leave the box is chosen at random too, each order with the same chance.
     *
     * <p>Should a pack repeat a card among those that are not foils, the whole box is cut again.
     *
     * @param product the kind of booster
     * @param random where the chance comes from
     * @return the box, with its packs in the order in which they were filled and the order in which they leave it
     * @throws IllegalStateException if the sheets of the product cannot give a box without a repeated card in a pack
     */
    public BoosterBox box(BoosterProduct product, RandomGenerator random) {
        for (var attempt = 0; attempt < ATTEMPTS; attempt++) {
            var collation = new Collation(product, random);
            var packs =
                    Stream.generate(collation::pack).limit(product.boxSize()).toList();
            if (packs.stream().allMatch(BoosterOpener::hasNoRepeatedCard)) {
                return new BoosterBox(product.code(), packs, shuffled(packs.size(), random));
            }
        }
        throw new IllegalStateException(
                "The sheets of %s give no box without a repeated card in a pack".formatted(product.code()));
    }

    private static boolean hasNoRepeatedCard(List<PrintData> pack) {
        var cards = new HashSet<UUID>();
        return pack.stream()
                .filter(print -> print.finish() == Finish.NONFOIL)
                .allMatch(print -> cards.add(print.oracleId()));
    }

    /** Returns the numbers from 0 in an order chosen at random. */
    private static List<Integer> shuffled(int count, RandomGenerator random) {
        var order = new ArrayList<>(IntStream.range(0, count).boxed().toList());
        for (var last = count - 1; last > 0; last--) {
            Collections.swap(order, last, random.nextInt(last + 1));
        }
        return order;
    }
}
