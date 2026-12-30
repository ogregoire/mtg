package be.imgn.mtg.engine.game;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import java.util.List;
import java.util.Map;

/**
 * Makes the decisions of the players. The engine asks only when there is something to decide, and it checks every
 * answer.
 */
public interface Decisions {
    /**
     * Chooses among options.
     *
     * @param <T> the type of the options
     * @param choice the choice
     * @return the chosen options, in the order that the player wants if the order matters
     */
    <T> List<T> choose(Choice<T> choice);

    /**
     * Decides whether to do something.
     *
     * @param player who decides
     * @param question what to decide
     * @param board the game at this moment
     * @return whether to do it
     */
    boolean confirm(PlayerId player, Question question, Board board);

    /**
     * Chooses a number, from 0.
     *
     * @param player who chooses
     * @param question what the number is
     * @param board the game at this moment
     * @return the number
     */
    int number(PlayerId player, Question question, Board board);

    /**
     * Declares attackers.
     *
     * @param player the attacking player
     * @param options the creatures that can attack, with what each of them can attack
     * @param board the game at this moment
     * @return the attacking creatures, with what each of them attacks
     */
    @Rule("508.1")
    Map<ObjectId, Subject> attackers(PlayerId player, Map<ObjectId, List<Subject>> options, Board board);

    /**
     * Declares blockers.
     *
     * @param player the defending player
     * @param options the creatures that can block, with the attackers that each of them can block
     * @param board the game at this moment
     * @return the blocking creatures, with the attackers that each of them blocks
     */
    @Rule("509.1")
    Map<ObjectId, List<ObjectId>> blockers(PlayerId player, Map<ObjectId, List<ObjectId>> options, Board board);

    /**
     * Divides the combat damage of a creature.
     *
     * @param player the creature's controller
     * @param creature the creature
     * @param damage how much damage it assigns
     * @param recipients to what it can assign damage
     * @param board the game at this moment
     * @return the damage for each recipient
     */
    @Rule("510.1")
    Map<Subject, Integer> assignDamage(
            PlayerId player, ObjectView creature, int damage, List<Subject> recipients, Board board);
}
