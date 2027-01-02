package be.imgn.mtg.gui;

import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.collection.CollectionException;
import be.imgn.mtg.collection.PlayerCollections;
import be.imgn.mtg.collection.PlayerId;
import be.imgn.mtg.products.BoosterCatalog;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;

/**
 * What the window of a player shows and does, without anything of JavaFX: the player gets a booster, opens it, and sees
 * the inventory. Every action returns the new state of the window, and nothing goes wrong with an exception: the state
 * says in plain words what the problem is.
 *
 * <p>The boosters and the inventory are in the collections, not here: the screen only remembers what it shows, which is
 * the last booster that was opened in it. Its actions can be called from any thread, one at a time.
 */
public final class CollectionScreen {
    private final PlayerCollections collections;
    private final BoosterCatalog catalog;
    private final PrintSource prints;
    private final PlayerId player;
    private ScreenState state = ScreenState.EMPTY;

    /**
     * Creates the screen of a player, which shows nothing until {@link #refresh} is called.
     *
     * @param collections what the players own
     * @param catalog the boosters that exist
     * @param prints where the prints come from
     * @param player the player
     */
    public CollectionScreen(
            PlayerCollections collections, BoosterCatalog catalog, PrintSource prints, PlayerId player) {
        this.collections = collections;
        this.catalog = catalog;
        this.prints = prints;
        this.player = player;
    }

    /**
     * Returns the player of this screen.
     *
     * @return the player
     */
    public PlayerId player() {
        return player;
    }

    /**
     * Returns what the window shows now.
     *
     * @return the state after the last action
     */
    public synchronized ScreenState state() {
        return state;
    }

    /**
     * Reads the boosters and the inventory of the player again.
     *
     * @return the new state
     */
    public synchronized ScreenState refresh() {
        return attempt(() -> {});
    }

    /**
     * Gives the player a new booster, which stays unopened.
     *
     * @param product the code of the kind of booster
     * @return the new state
     */
    public synchronized ScreenState acquire(String product) {
        return attempt(() -> collections.acquire(player, product));
    }

    /**
     * Opens a booster of the player, and puts its cards in the inventory.
     *
     * @param booster the number of the booster
     * @return the new state, with the cards of the booster
     */
    public synchronized ScreenState open(long booster) {
        return attempt(() -> state = state.withOpened(collections.open(player, booster)));
    }

    /** Does something, reads everything again, and turns what goes wrong into the problem of the state. */
    private ScreenState attempt(Runnable action) {
        state = state.withProblem(Optional.empty());
        try {
            action.run();
            read();
        } catch (CollectionException | IllegalStateException | IllegalArgumentException e) {
            state = state.withProblem(Optional.of(String.valueOf(e.getMessage())));
        } catch (UncheckedIOException e) {
            var cause = e.getCause();
            state = state.withProblem(Optional.of(
                    cause instanceof NoSuchFileException
                            ? "There is no card database yet. Run ./mtg db sync first, then start this window again."
                            : "The card database cannot be read: " + (cause == null ? e : cause).getMessage()));
        }
        return state;
    }

    /** Reads what only needs the collection first, so that it is shown even without a card database. */
    private void read() {
        state = state.withUnopened(collections.unopened(player));
        var inventory = collections.inventory(player);
        state = state.withInventory(state.inventory(), inventory.size());
        if (state.products().isEmpty()) {
            state = state.withProducts(catalog.codes().stream()
                    .map(code -> new Product(code, catalog.product(code).name()))
                    .toList());
        }
        var lines = new ArrayList<InventoryLine>();
        var unknown = 0;
        for (var entry : inventory.entrySet()) {
            var print = prints.print(entry.element());
            if (print.isPresent()) {
                lines.add(new InventoryLine(entry.count(), print.orElseThrow()));
            } else {
                unknown++;
            }
        }
        lines.sort(Comparator.comparing(InventoryLine::print, PrintData.ORDER));
        state = state.withInventory(lines, inventory.size());
        if (unknown > 0) {
            state = state.withProblem(Optional.of(
                    "The card database does not know %d of the prints of the inventory, which are not shown."
                                    .formatted(unknown)
                            + " Run ./mtg db sync."));
        }
    }
}
