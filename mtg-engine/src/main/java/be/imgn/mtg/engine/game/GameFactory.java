package be.imgn.mtg.engine.game;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.oracle.card.CardDefinition;
import java.util.List;

/** Creates games. */
public interface GameFactory {
    /**
     * Starts a game: the players draw their opening hands and take mulligans, and the first turn begins.
     *
     * @param decks the deck of each player, in turn order; the first player takes the first turn
     * @param seed decides everything random in the game
     * @param decisions makes the decisions of the players
     * @return the game, in the first upkeep
     * @throws IllegalArgumentException if there are fewer than two decks
     */
    @Rule({"100.1", "103.1", "103.3", "103.8"})
    Game start(List<List<CardDefinition>> decks, long seed, Decisions decisions);

    /**
     * Continues a game from any state. The active player gets priority.
     *
     * @param state the state, which the game changes from now on
     * @param decisions makes the decisions of the players
     * @return the game
     */
    @Rule("117.5")
    Game resume(GameState state, Decisions decisions);
}
