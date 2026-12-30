package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.ManaType;
import java.util.Map;

/**
 * A player at one moment.
 *
 * @param life the life total
 * @param mana the mana in the mana pool
 * @param landsPlayed how many lands the player played this turn
 * @param drewFromEmptyLibrary whether the player tried to draw from an empty library since state-based actions were
 *     last checked
 */
@Rule({"119.1", "106.4", "305.2a", "704.5b"})
public record PlayerState(int life, Map<ManaType, Integer> mana, int landsPlayed, boolean drewFromEmptyLibrary) {
    public PlayerState {
        mana = mapCopy(mana);
    }

    /**
     * Returns this player with another life total.
     *
     * @param newLife the life total
     * @return the changed player
     */
    public PlayerState withLife(int newLife) {
        return new PlayerState(newLife, mana, landsPlayed, drewFromEmptyLibrary);
    }

    /**
     * Returns this player with other mana.
     *
     * @param newMana the mana in the mana pool
     * @return the changed player
     */
    public PlayerState withMana(Map<ManaType, Integer> newMana) {
        return new PlayerState(life, newMana, landsPlayed, drewFromEmptyLibrary);
    }

    /**
     * Returns this player with another number of lands played this turn.
     *
     * @param newLandsPlayed the number of lands
     * @return the changed player
     */
    public PlayerState withLandsPlayed(int newLandsPlayed) {
        return new PlayerState(life, mana, newLandsPlayed, drewFromEmptyLibrary);
    }

    /**
     * Returns this player, after an attempt to draw from an empty library or not.
     *
     * @param newDrew whether there was such an attempt
     * @return the changed player
     */
    public PlayerState withDrewFromEmptyLibrary(boolean newDrew) {
        return new PlayerState(life, mana, landsPlayed, newDrew);
    }
}
