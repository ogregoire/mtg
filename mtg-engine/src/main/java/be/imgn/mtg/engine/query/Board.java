package be.imgn.mtg.engine.query;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/** All objects as they are at one moment, after some or all continuous effects. */
@Rule("613.5")
public final class Board {
    private final GameState state;
    private final Map<ObjectId, ObjectView> views;

    /**
     * Creates a board.
     *
     * @param state the state of the game
     * @param views the objects
     */
    public Board(GameState state, List<ObjectView> views) {
        this.state = state;
        this.views = new LinkedHashMap<>();
        for (var view : views) {
            this.views.put(view.id(), view);
        }
    }

    /**
     * Returns the state that this board was made from.
     *
     * @return the state of the game
     */
    public GameState state() {
        return state;
    }

    /**
     * Returns every object.
     *
     * @return the objects, from the oldest to the newest
     */
    public List<ObjectView> objects() {
        return List.copyOf(views.values());
    }

    /**
     * Returns an object that exists.
     *
     * @param id its identifier
     * @return the object, or empty if it ceased to exist
     */
    public Optional<ObjectView> current(ObjectId id) {
        return Optional.ofNullable(views.get(id));
    }

    /**
     * Returns an object as it is, or as it last existed.
     *
     * @param id its identifier
     * @return the object, or its last known information
     * @throws IllegalArgumentException if there never was such an object
     */
    @Rule({"113.7a", "608.2h"})
    public ObjectView known(ObjectId id) {
        return current(id)
                .or(() -> state.lastKnown(id))
                .orElseThrow(() -> new IllegalArgumentException(id + " never existed"));
    }

    /**
     * Returns this board after changes to some objects.
     *
     * @param ids the objects to change, which must exist
     * @param change what happens to each
     * @return the changed board
     */
    public Board with(Set<ObjectId> ids, UnaryOperator<ObjectView> change) {
        return new Board(
                state,
                views.values().stream()
                        .map(view -> ids.contains(view.id()) ? change.apply(view) : view)
                        .toList());
    }
}
