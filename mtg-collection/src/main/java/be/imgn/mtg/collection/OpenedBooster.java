package be.imgn.mtg.collection;

import be.imgn.mtg.carddata.PrintData;
import java.util.List;

/**
 * A booster that was just opened. Its cards are in the inventory of its player.
 *
 * @param booster the booster, which no longer exists
 * @param cards its cards, in the order of the pack
 */
public record OpenedBooster(UnopenedBooster booster, List<PrintData> cards) {
    /** Creates the opened booster. */
    public OpenedBooster {
        cards = List.copyOf(cards);
    }
}
