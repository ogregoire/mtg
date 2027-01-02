package be.imgn.mtg.products;

import be.imgn.mtg.carddata.PrintData;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A display box: the packs of one product that the factory fills one after the other, so that each continues on every
 * run where the pack before it stopped. The packs leave the box in another order, which is fixed with the box: the
 * cards of a pack then say nothing about the next pack, except that it is another pack of the box.
 *
 * @param product the code of the kind of booster
 * @param packs the packs in the order in which they were filled, each with its cards in the order of the pack
 * @param order the order in which the packs leave the box: the indexes of the packs, from 0, each once
 */
public record BoosterBox(String product, List<List<PrintData>> packs, List<Integer> order) {
    /**
     * Creates the box.
     *
     * @throws IllegalArgumentException if the order does not name every pack once
     */
    public BoosterBox {
        packs = packs.stream().map(List::copyOf).toList();
        order = List.copyOf(order);
        if (!order.stream()
                .sorted()
                .toList()
                .equals(IntStream.range(0, packs.size()).boxed().toList())) {
            throw new IllegalArgumentException(
                    "The order of a box of %d packs must name each pack once: %s".formatted(packs.size(), order));
        }
    }

    /**
     * Returns the packs as they leave the box.
     *
     * @return the packs, in the order in which they are handed out
     */
    public List<List<PrintData>> handedOut() {
        return order.stream().map(packs::get).toList();
    }
}
