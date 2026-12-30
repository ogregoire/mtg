package be.imgn.mtg.engine.play;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.oracle.select.Zone;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The result of actions.
 *
 * @param anything whether anything happened
 * @param moved the objects that moved to a public zone, with the objects that they became
 */
@Rule("400.7j")
record Happened(boolean anything, Map<ObjectId, ObjectId> moved) {
    private static final Set<Zone> HIDDEN = Set.of(Zone.HAND, Zone.LIBRARY);

    Happened {
        moved = mapCopy(moved);
    }

    /** Returns the objects that events moved to a public zone. */
    @Rule({"400.2", "400.7e", "400.7j"})
    static Map<ObjectId, ObjectId> moves(Collection<GameEvent> events) {
        var moved = new LinkedHashMap<ObjectId, ObjectId>();
        for (var event : events) {
            if (event instanceof GameEvent.ZoneChange change) {
                change.before()
                        .ifPresent(before -> change.after()
                                .filter(after -> !HIDDEN.contains(after.object().zone()))
                                .ifPresent(after -> moved.put(before.id(), after.id())));
            }
        }
        return moved;
    }
}
