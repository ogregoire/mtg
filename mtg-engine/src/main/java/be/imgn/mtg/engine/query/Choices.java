package be.imgn.mtg.engine.query;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.List;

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
