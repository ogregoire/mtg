package be.imgn.mtg.gui;

import be.imgn.mtg.collection.OpenedBooster;
import be.imgn.mtg.collection.UnopenedBooster;
import java.util.List;
import java.util.Optional;

/**
 * Everything that the window of a player shows at one moment.
 *
 * @param products the kinds of booster that the player can get; none while the card database cannot be read
 * @param unopened the boosters that the player has not opened, the oldest first
 * @param opened the last booster that was opened in this window, with its cards in the order of the pack
 * @param inventory the prints that the player has, by set and collector number
 * @param cards how many cards the player has, counting every copy
 * @param problem what went wrong with the last action, in plain words
 */
public record ScreenState(
        List<Product> products,
        List<UnopenedBooster> unopened,
        Optional<OpenedBooster> opened,
        List<InventoryLine> inventory,
        int cards,
        Optional<String> problem) {
    /** What is shown before anything is read. */
    static final ScreenState EMPTY =
            new ScreenState(List.of(), List.of(), Optional.empty(), List.of(), 0, Optional.empty());

    /** Creates the state. */
    public ScreenState {
        products = List.copyOf(products);
        unopened = List.copyOf(unopened);
        inventory = List.copyOf(inventory);
    }

    /**
     * Returns the total of the inventory.
     *
     * @return the number of cards and of different prints, as a sentence
     */
    public String total() {
        return "%d cards, %d different prints".formatted(cards, inventory.size());
    }

    ScreenState withProducts(List<Product> products) {
        return new ScreenState(products, unopened, opened, inventory, cards, problem);
    }

    ScreenState withUnopened(List<UnopenedBooster> unopened) {
        return new ScreenState(products, unopened, opened, inventory, cards, problem);
    }

    ScreenState withOpened(OpenedBooster opened) {
        return new ScreenState(products, unopened, Optional.of(opened), inventory, cards, problem);
    }

    ScreenState withInventory(List<InventoryLine> inventory, int cards) {
        return new ScreenState(products, unopened, opened, inventory, cards, problem);
    }

    ScreenState withProblem(Optional<String> problem) {
        return new ScreenState(products, unopened, opened, inventory, cards, problem);
    }
}
