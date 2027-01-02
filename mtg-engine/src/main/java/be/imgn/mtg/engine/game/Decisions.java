package be.imgn.mtg.engine.game;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.card.Named;
import java.util.List;
import java.util.Map;

/**
 * Makes the decisions of the players. The engine asks only when there is something to decide, and it checks every
 * answer.
 *
 * <p>Each question names the player whom the rules or an object allow or tell to decide. While another player controls
 * that player, the controller makes the decision, with the resources of the controlled player only:
 * {@code board.state().decider(player)} says who answers.
 */
@Rule({"724.5", "724.5a"})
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
     * Tells what is chosen when a player has to choose all of the options, so that there is nothing to decide.
     *
     * @param <T> the type of the options
     * @param choice the choice, of which every option is chosen
     */
    default <T> void noChoice(Choice<T> choice) {}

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

    /**
     * Chooses the name of a card, which must exist in the Oracle card reference.
     *
     * @param player who chooses
     * @param board what the game looks like
     * @return the name
     */
    @Rule("201.4")
    Named name(PlayerId player, Board board);

    /**
     * Divides something, such as damage, among targets. Each of them gets at least 1.
     *
     * @param player who divides
     * @param total how much there is to divide
     * @param among the targets
     * @param board what the game looks like
     * @return how much each target gets
     */
    @Rule("601.2d")
    Map<Subject, Integer> divide(PlayerId player, int total, List<Subject> among, Board board);
}
