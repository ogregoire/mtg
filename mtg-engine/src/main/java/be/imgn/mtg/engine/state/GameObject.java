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
 * @param x the value chosen for X, or 0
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
        int x,
        Status status) {
    public GameObject {
        requireNonNull(id, "id");
        requireNonNull(nature, "nature");
        requireNonNull(owner, "owner");
        requireNonNull(controller, "controller");
        requireNonNull(zone, "zone");
        counters = mapCopy(counters);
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
     * Returns this object with another physical state.
     *
     * @param newStatus the state
     * @return the changed object
     */
    public GameObject withStatus(Status newStatus) {
        return new GameObject(id, nature, owner, controller, zone, timestamp, counters, x, newStatus);
    }

    /**
     * Returns this object with other counters.
     *
     * @param newCounters the counters
     * @return the changed object
     */
    public GameObject withCounters(Map<CounterKind, Counters> newCounters) {
        return new GameObject(id, nature, owner, controller, zone, timestamp, newCounters, x, status);
    }

    /**
     * Returns this object with a new timestamp.
     *
     * @param newTimestamp the timestamp
     * @return the changed object
     */
    public GameObject withTimestamp(long newTimestamp) {
        return new GameObject(id, nature, owner, controller, zone, newTimestamp, counters, x, status);
    }
}
