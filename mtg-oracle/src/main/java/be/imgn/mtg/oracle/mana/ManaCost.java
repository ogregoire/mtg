package be.imgn.mtg.oracle.mana;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/**
 * A mana cost: the mana symbols to pay.
 *
 * @param symbols the symbols, in printed order
 */
@Rule("202.1")
public record ManaCost(List<ManaSymbol> symbols) {
    public ManaCost {
        symbols = List.copyOf(symbols);
    }
}
