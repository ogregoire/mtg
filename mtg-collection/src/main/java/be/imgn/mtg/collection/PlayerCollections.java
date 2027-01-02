package be.imgn.mtg.collection;

import be.imgn.gaia.core.collect.Multiset;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import java.util.ArrayList;
import java.util.List;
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
     * Gives a player a new booster, for nothing.
     *
     * @param player the player
     * @param product the code of the kind of booster, whatever the case
     * @return the booster, unopened
     * @throws IllegalArgumentException if there is no such kind of booster
     * @throws CollectionException if it cannot be stored
     */
    public UnopenedBooster acquire(PlayerId player, String product) {
        return store.add(player, catalog.product(product).code());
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
     * Opens a booster of a player: decides its cards, removes it, and puts the cards in the inventory. If anything
     * fails, the booster stays unopened and the inventory unchanged.
     *
     * @param player the player
     * @param booster the number of the booster
     * @return the booster with its cards, in the order of the pack
     * @throws CollectionException if the player has no such booster, or if the collection cannot be written
     */
    public OpenedBooster open(PlayerId player, long booster) {
        var cards = new ArrayList<PrintData>();
        var opened = store.open(player, booster, unopened -> {
            cards.clear();
            cards.addAll(opener.open(catalog.product(unopened.product()), random));
            return cards.stream().map(PrintData::id).toList();
        });
        return new OpenedBooster(opened, cards);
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
