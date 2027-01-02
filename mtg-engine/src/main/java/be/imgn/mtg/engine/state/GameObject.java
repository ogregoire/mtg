package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Maps.mapCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.select.Zone;
import java.util.Map;

/**
 * An object, without the influence of continuous effects.
 *
 * @param id identifies it
 * @param nature what it is
 * @param owner its owner
 * @param controller its controller by default; its owner if it is neither on the battlefield nor on the stack
 * @param zone where it is
 * @param timestamp when it entered that zone, or got a later timestamp
 * @param counters the counters on it
 * @param announcement what was chosen when it was put on the stack
 * @param status its physical state
 */
@Rule({"109.1", "108.4a", "110.2"})
public record GameObject(
        ObjectId id,
        Nature nature,
        PlayerId owner,
        PlayerId controller,
        Zone zone,
        long timestamp,
        Map<CounterKind, Counters> counters,
        Announcement announcement,
        Status status) {
    public GameObject {
        requireNonNull(id, "id");
        requireNonNull(nature, "nature");
        requireNonNull(owner, "owner");
        requireNonNull(controller, "controller");
        requireNonNull(zone, "zone");
        counters = mapCopy(counters);
        requireNonNull(announcement, "announcement");
        requireNonNull(status, "status");
    }

    /**
     * Returns whether this object is a permanent.
     *
     * @return whether it is on the battlefield
     */
    @Rule("403.3")
    public boolean isPermanent() {
        return zone == Zone.BATTLEFIELD;
    }

    /**
     * Returns whether this object is a card in exile that is face down. It is not a status: only permanents have one.
     *
     * @return whether it was exiled face down and not turned face up since
     */
    @Rule({"110.5d", "406.3", "406.3a"})
    public boolean isFaceDown() {
        return zone == Zone.EXILE && announcement.memory().get(Memory.FACE_DOWN);
    }

    /**
     * Returns this object with something else to remember.
     *
     * @param key what to change
     * @param value its new value
     * @param <T> its type
     * @return the changed object
     */
    public <T> GameObject remembering(Memory.Key<T> key, T value) {
        return withAnnouncement(announcement.with(announcement.memory().with(key, value)));
    }

    /**
     * Returns whether this object is a token that left the battlefield. It is not a card, it can't move, and it ceases
     * to exist the next time that state-based actions are checked.
     *
     * @return whether it is a token in another zone than the battlefield
     */
    @Rule({"108.2b", "111.7", "111.8"})
    public boolean isTokenOffBattlefield() {
        return nature.isToken() && !isPermanent();
    }

    /**
     * Returns whether this object only waits to cease to exist: a token that left the battlefield, or a copy of a card
     * that is neither on the stack nor on the battlefield. It is not a card, so nothing that is said of the cards of a
     * zone is said of it.
     *
     * @return whether it is such a token or copy
     */
    @Rule({"108.2", "108.2b", "111.7", "707.10a"})
    public boolean isCeasingToExist() {
        return isTokenOffBattlefield()
                || (nature instanceof Nature.CardCopy && zone != Zone.STACK && zone != Zone.BATTLEFIELD);
    }

    /**
     * Returns this object with other choices.
     *
     * @param newAnnouncement what was chosen
     * @return the changed object
     */
    public GameObject withAnnouncement(Announcement newAnnouncement) {
        return new GameObject(id, nature, owner, controller, zone, timestamp, counters, newAnnouncement, status);
    }

    /**
     * Returns this object with another physical state.
     *
     * @param newStatus the state
     * @return the changed object
     */
    public GameObject withStatus(Status newStatus) {
        return new GameObject(id, nature, owner, controller, zone, timestamp, counters, announcement, newStatus);
    }

    /**
     * Returns this object with other counters.
     *
     * @param newCounters the counters
     * @return the changed object
     */
    public GameObject withCounters(Map<CounterKind, Counters> newCounters) {
        return new GameObject(id, nature, owner, controller, zone, timestamp, newCounters, announcement, status);
    }

    /**
     * Returns this object with a new timestamp.
     *
     * @param newTimestamp the timestamp
     * @return the changed object
     */
    public GameObject withTimestamp(long newTimestamp) {
        return new GameObject(id, nature, owner, controller, zone, newTimestamp, counters, announcement, status);
    }
}
