package be.imgn.mtg.engine.game;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.List;

/**
 * A choice that a player must make.
 *
 * @param <T> the type of the options
 * @param player whose choice it is; who makes it is {@code board.state().decider(player)}
 * @param question what the choice is about
 * @param minimum the least number of options to choose
 * @param maximum the greatest number of options to choose
 * @param options the options, all of which are legal
 * @param board the game at this moment
 */
public record Choice<T>(PlayerId player, Question question, int minimum, int maximum, List<T> options, Board board) {
    public Choice {
        requireNonNull(player, "player");
        requireNonNull(question, "question");
        options = List.copyOf(options);
        requireNonNull(board, "board");
    }
}
