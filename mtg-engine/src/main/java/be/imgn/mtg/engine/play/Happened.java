package be.imgn.mtg.engine.play;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.select.Zone;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The result of actions.
 *
 * @param anything whether anything happened
 * @param moved the objects that moved to a public zone, with the objects that they became
 * @param zones the zone that each object, as it was before, moved to
 * @param created the tokens that were created
 */
@Rule("400.7j")
record Happened(boolean anything, Map<ObjectId, ObjectId> moved, Map<ObjectId, Zone> zones, List<ObjectId> created) {
    private static final Set<Zone> HIDDEN = Set.of(Zone.HAND, Zone.LIBRARY);

    Happened {
        moved = mapCopy(moved);
        zones = mapCopy(zones);
        created = List.copyOf(created);
    }

    static Happened of(boolean anything, Collection<GameEvent> events) {
        var zones = new LinkedHashMap<ObjectId, Zone>();
        var created = new ArrayList<ObjectId>();
        for (var event : events) {
            if (event instanceof GameEvent.ZoneChange change) {
                if (change.before().isEmpty()) {
                    change.after().map(ObjectView::id).ifPresent(created::add);
                }
                change.before()
                        .ifPresent(before -> change.after()
                                .ifPresent(after ->
                                        zones.put(before.id(), after.object().zone())));
            }
        }
        return new Happened(anything, moves(events), zones, created);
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
