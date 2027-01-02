package be.imgn.mtg.engine.game;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.List;
import java.util.Optional;

/** One game. Whenever it does not have an outcome yet, a player has priority and the game waits for their action. */
public interface Game {
    /**
     * Returns the game as it is now.
     *
     * @return all objects, with the state of the game
     */
    Board board();

    /**
     * Returns how the game ended.
     *
     * @return the outcome, or empty if the game goes on
     */
    @Rule({"104.2a", "104.4a"})
    Optional<Outcome> outcome();

    /**
     * Returns who has priority.
     *
     * @return the player, or empty if the game has ended
     */
    @Rule("117.1")
    Optional<PlayerId> priority();

    /**
     * Returns what the player with priority can do now. Whether there are legal targets, and whether the player can pay
     * the costs, shows only when the player does it.
     *
     * @return the possible actions besides conceding, or none if the game has ended
     */
    @Rule("117.1")
    List<PlayerAction> actions();

    /**
     * Lets a player act, and plays on until a player has priority again or the game ends.
     *
     * @param player the player, who must have priority unless they concede. While another player controls them, that
     *     controller decides what they do, except whether they concede: see {@link #decider(PlayerId)}
     * @param action what the player does
     * @throws IllegalActionException if the action, or a decision that it leads to, is illegal; the game is then as it
     *     was before
     * @throws be.imgn.mtg.engine.support.UnsupportedElementException if a rule is needed that is not implemented; the
     *     game is then as it was before
     */
    @Rule({"117.3b", "117.3c", "117.3d", "724.5", "724.6", "734.1"})
    void act(PlayerId player, PlayerAction action);

    /**
     * Returns who makes the choices and decisions of a player: what the player does with priority, and everything that
     * {@link Decisions} is asked for that player. It is the player who controls them during this turn, or else the
     * player. A player who controls another player still decides for themselves too, and nobody but the player decides
     * that the player concedes.
     *
     * @param player the player who has something to decide
     * @return who decides it
     */
    @Rule({"724.5", "724.6", "724.8", "724.9"})
    PlayerId decider(PlayerId player);

    /**
     * Returns whether a player can see the face of a card, or an object in a public zone. While an effect is being
     * followed, this includes the cards that it reveals, or that it lets the player look at. A card that was exiled
     * face down is seen only by the players whom an effect allows, or once allowed, to look at it. A player who
     * controls another player also sees everything that the controlled player can see.
     *
     * @param viewer the player
     * @param object the object
     * @return whether the player can see it
     */
    @Rule({"400.2", "406.3", "701.20a", "701.20e", "724.4"})
    boolean canSee(PlayerId viewer, ObjectId object);
}
