package be.imgn.mtg.oracle.mana;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.CostChange;
import java.util.List;

/**
 * A mana cost: the mana symbols to pay.
 *
 * @param symbols the symbols, in printed order
 */
@Rule("202.1")
public record ManaCost(List<ManaSymbol> symbols) implements CostChange {
    public ManaCost {
        symbols = List.copyOf(symbols);
    }
}
