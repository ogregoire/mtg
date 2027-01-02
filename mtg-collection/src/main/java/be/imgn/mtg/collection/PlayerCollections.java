package be.imgn.mtg.collection;

import be.imgn.gaia.core.collect.Multiset;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import be.imgn.mtg.products.BoosterProduct;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * What players do with their collections: acquire boosters, open them, and look at the cards of their inventory. It
 * keeps nothing itself: everything is in the store.
 */
public final class PlayerCollections {
    private final CollectionStore store;
    private final BoosterCatalog catalog;
    private final BoosterOpener opener;
    private final RandomGenerator random;

    /**
     * Creates the service.
     *
     * @param store where the collections are
     * @param catalog the boosters that exist
     * @param opener what decides the cards of a booster
     * @param random where the chance comes from
     */
    public PlayerCollections(
            CollectionStore store, BoosterCatalog catalog, BoosterOpener opener, RandomGenerator random) {
        this.store = store;
        this.catalog = catalog;
        this.opener = opener;
        this.random = random;
    }

    /**
     * Gives a player a new booster, for nothing: the next pack of the display box of the product, which all players
     * share, in the order that was fixed at random when the box was cut. Players who acquire boosters one after the
     * other get different packs of the same box. When the box has no pack left, a new one is cut. The cards of the pack
     * were fixed when its box was cut, and stay hidden until the booster is opened.
     *
     * @param player the player
     * @param product the code of the kind of booster, whatever the case
     * @return the booster, unopened
     * @throws IllegalArgumentException if there is no such kind of booster
     * @throws CollectionException if it cannot be stored
     */
    public UnopenedBooster acquire(PlayerId player, String product) {
        var found = catalog.product(product);
        return store.take(
                player,
                found.code(),
                () -> opener.box(found, random).handedOut().stream()
                        .map(pack -> pack.stream().map(PrintData::id).toList())
                        .toList());
    }

    /**
     * Returns the display box that the next booster of a product comes from.
     *
     * @param product the code of the kind of booster, whatever the case
     * @return the box that was started last, which may have no pack left; none if no box was ever started
     * @throws IllegalArgumentException if there is no such kind of booster
     * @throws CollectionException if it cannot be read
     */
    public Optional<BoxSupply> supply(String product) {
        return store.supply(catalog.product(product).code());
    }

    /**
     * Lists the boosters that a player has not opened.
     *
     * @param player the player
     * @return the boosters, the oldest first
     * @throws CollectionException if they cannot be read
     */
    public List<UnopenedBooster> unopened(PlayerId player) {
        return store.unopened(player);
    }

    /**
     * Opens a booster of a player: removes it, and puts its cards in the inventory. The cards are those that were
     * sealed in the pack when its box was cut: whoever opens it, and whenever, finds the same cards. If anything fails,
     * the booster stays unopened and the inventory unchanged.
     *
     * <p>A booster from before the boxes has no sealed cards: they are decided now, as a pack taken at random from the
     * whole production.
     *
     * @param player the player
     * @param booster the number of the booster
     * @return the booster with its cards, in the order of the pack
     * @throws CollectionException if the player has no such booster, if the product no longer has one of its cards, or
     *     if the collection cannot be written
     */
    public OpenedBooster open(PlayerId player, long booster) {
        var cards = new ArrayList<PrintData>();
        var opened = store.open(player, booster, (unopened, inside) -> {
            var product = catalog.product(unopened.product());
            cards.clear();
            cards.addAll(
                    unopened.place().isPresent() ? prints(unopened, product, inside) : opener.open(product, random));
            return cards.stream().map(PrintData::id).toList();
        });
        return new OpenedBooster(opened, cards);
    }

    /** Finds the prints of the cards of a pack on the sheets of its product. */
    private static List<PrintData> prints(UnopenedBooster booster, BoosterProduct product, List<PrintId> inside) {
        var known = new HashMap<PrintId, PrintData>();
        product.sheets().forEach(sheet -> sheet.content().elementSet().forEach(print -> known.put(print.id(), print)));
        var prints = new ArrayList<PrintData>();
        for (var id : inside) {
            var print = known.get(id);
            if (print == null) {
                throw new CollectionException(("The booster %d holds the print %s, which is no longer on the sheets of"
                                + " %s. It stays unopened.")
                        .formatted(booster.id(), id, product.code()));
            }
            prints.add(print);
        }
        if (prints.isEmpty()) {
            throw new CollectionException(
                    "The cards of the booster %d are missing. It stays unopened.".formatted(booster.id()));
        }
        return prints;
    }

    /**
     * Returns the inventory of a player.
     *
     * @param player the player
     * @return a multiset of the prints that the player has, by their identifiers
     * @throws CollectionException if it cannot be read
     */
    public Multiset<PrintId> inventory(PlayerId player) {
        return store.inventory(player);
    }
}
