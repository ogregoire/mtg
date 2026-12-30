package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.Zone;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The complete state of one game. Everything in it is immutable, so a snapshot of it is cheap. */
public final class GameState {
    private final List<PlayerId> players;
    private final Map<ObjectId, GameObject> objects = new LinkedHashMap<>();
    private final Map<ObjectId, ObjectView> lastKnown = new LinkedHashMap<>();
    private final List<ResolvedEffect> effects = new ArrayList<>();
    private final List<PastEvent> history = new ArrayList<>();
    private Turn turn;
    private int lastObject;
    private long lastTimestamp;

    /**
     * Creates the state of a game that is about to start.
     *
     * @param players the players in turn order, of whom the first one takes the first turn
     */
    @Rule("103.8")
    public GameState(List<PlayerId> players) {
        this.players = List.copyOf(players);
        this.turn = new Turn(1, players.getFirst(), TurnPart.UNTAP);
    }

    /**
     * Returns the players who are still in the game.
     *
     * @return the players, in turn order
     */
    public List<PlayerId> players() {
        return players;
    }

    /**
     * Returns where the game is in the course of the turns.
     *
     * @return the turn and its current part
     */
    public Turn turn() {
        return turn;
    }

    /**
     * Moves the game to another moment.
     *
     * @param newTurn the turn and its current part
     */
    public void setTurn(Turn newTurn) {
        turn = newTurn;
    }

    /**
     * Returns all objects.
     *
     * @return the objects, from the oldest to the newest
     */
    public List<GameObject> objects() {
        return List.copyOf(objects.values());
    }

    /**
     * Returns an object that exists.
     *
     * @param id its identifier
     * @return the object, or empty if it ceased to exist
     */
    public Optional<GameObject> object(ObjectId id) {
        return Optional.ofNullable(objects.get(id));
    }

    /**
     * Creates an object.
     *
     * @param nature what it is
     * @param owner its owner
     * @param controller its controller, or its owner if nobody controls it
     * @param zone where it is
     * @return the new object
     */
    @Rule({"400.7", "613.7d"})
    public GameObject create(Nature nature, PlayerId owner, PlayerId controller, Zone zone) {
        lastObject++;
        var object = new GameObject(
                new ObjectId(lastObject),
                nature,
                owner,
                controller,
                zone,
                nextTimestamp(),
                Map.of(),
                0,
                Status.INITIAL);
        objects.put(object.id(), object);
        return object;
    }

    /**
     * Replaces an object by a changed version of itself.
     *
     * @param object the changed object
     * @throws IllegalArgumentException if the object does not exist
     */
    public void update(GameObject object) {
        if (objects.replace(object.id(), object) == null) {
            throw new IllegalArgumentException(object.id() + " does not exist");
        }
    }

    /**
     * Removes an object and remembers how it looked.
     *
     * @param last the object as it last existed
     */
    @Rule("113.7a")
    public void remove(ObjectView last) {
        objects.remove(last.id());
        lastKnown.put(last.id(), last);
    }

    /**
     * Returns the last known information about an object that no longer exists.
     *
     * @param id its identifier
     * @return the object as it last existed, or empty if it still exists
     */
    @Rule("113.7a")
    public Optional<ObjectView> lastKnown(ObjectId id) {
        return Optional.ofNullable(lastKnown.get(id));
    }

    /**
     * Returns the continuous effects that resolved spells and abilities created.
     *
     * @return the effects, from the oldest to the newest
     */
    public List<ResolvedEffect> effects() {
        return List.copyOf(effects);
    }

    /**
     * Starts a continuous effect.
     *
     * @param effect the effect
     */
    public void start(ResolvedEffect effect) {
        effects.add(effect);
    }

    /**
     * Returns everything that happened in the game.
     *
     * @return the events, from the first to the last
     */
    public List<PastEvent> history() {
        return List.copyOf(history);
    }

    /**
     * Records that something happened, during the current turn.
     *
     * @param event the event
     */
    public void record(GameEvent event) {
        history.add(new PastEvent(turn.number(), event));
    }

    /**
     * Returns a timestamp that is later than all others.
     *
     * @return the timestamp
     */
    @Rule("613.7")
    public long nextTimestamp() {
        lastTimestamp++;
        return lastTimestamp;
    }
}
