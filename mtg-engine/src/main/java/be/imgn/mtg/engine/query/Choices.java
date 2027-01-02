package be.imgn.mtg.engine.query;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import java.util.List;
import java.util.function.Supplier;

/** Makes the choices that an effect asks for while it is applied. */
@Rule("608.2d")
@FunctionalInterface
public interface Choices {
    /** For everything that asks for no choices, such as static abilities and conditions. */
    Choices NONE = (chooser, minimum, maximum, among) -> {
        throw new IllegalStateException("no choice can be made here");
    };

    /**
     * Lets a player choose objects.
     *
     * @param chooser who chooses
     * @param minimum the least number of objects
     * @param maximum the greatest number of objects
     * @param among the objects to choose from
     * @return the chosen objects
     */
    List<ObjectView> choose(PlayerId chooser, int minimum, int maximum, List<ObjectView> among);

    /**
     * Lets a player choose one player.
     *
     * @param chooser who chooses
     * @param among the players to choose from
     * @return the chosen player
     * @throws IllegalStateException where no choice can be made
     */
    @Rule("608.2d")
    default PlayerId choosePlayer(PlayerId chooser, List<PlayerId> among) {
        throw new IllegalStateException("no player can be chosen here");
    }

    /**
     * Returns what a subject that is not a target refers to. While instructions are followed, it is what it was the
     * first time; anywhere else it is what it is now.
     *
     * @param index the position of the subject
     * @param now what it refers to now
     * @return the objects and players
     */
    default List<Subject> fix(int index, Supplier<List<Subject>> now) {
        return now.get();
    }

    /**
     * Returns whether a player can choose an object, because the effect can do something with it.
     *
     * @param chooser the player
     * @param object the object
     * @return whether it is possible
     */
    default boolean isPossible(PlayerId chooser, ObjectView object) {
        return true;
    }
}
