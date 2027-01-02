package be.imgn.mtg.engine.play;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectId;
import java.util.List;
import java.util.Map;

/**
 * What happened while a cost was paid.
 *
 * @param moved the objects that moved to a public zone, with the objects that they became
 * @param sacrificed what was sacrificed
 * @param x the value of X that the cost was paid with
 */
@Rule({"400.7j", "608.2k"})
record Paid(Map<ObjectId, ObjectId> moved, List<ObjectId> sacrificed, int x) {
    Paid {
        moved = mapCopy(moved);
        sacrificed = List.copyOf(sacrificed);
    }
}
