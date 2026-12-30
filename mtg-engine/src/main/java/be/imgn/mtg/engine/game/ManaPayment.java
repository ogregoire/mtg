package be.imgn.mtg.engine.game;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.ManaType;
import java.util.Map;

/**
 * One way to pay a mana cost.
 *
 * @param mana the mana to spend
 * @param life the life to pay for Phyrexian mana symbols
 */
@Rule({"107.4", "601.2h"})
public record ManaPayment(Map<ManaType, Integer> mana, int life) {
    public ManaPayment {
        mana = mapCopy(mana);
    }
}
