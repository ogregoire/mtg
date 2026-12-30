package be.imgn.mtg.engine.layer;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.ObjectId;
import java.util.List;
import java.util.Map;

/**
 * One continuous effect, ready to be applied in one layer.
 *
 * @param key identifies the effect while the layers are applied
 * @param timestamp its timestamp
 * @param defining whether it comes from a characteristic-defining ability
 * @param locked whether nothing can change what it does any more
 * @param changes what it changes about each object
 */
record Application(Key key, long timestamp, boolean defining, boolean locked, Map<ObjectId, List<Change>> changes) {
    Application {
        changes = mapCopy(changes);
    }

    Board applyTo(Board board) {
        return board.with(changes.keySet(), view -> {
            var changed = view;
            for (var change : changes.getOrDefault(view.id(), List.of())) {
                changed = change.apply(changed);
            }
            return changed;
        });
    }

    /** Returns whether this effect applies to the same objects as another version of it, and does the same to them. */
    boolean doesTheSameAs(Application other) {
        return changes.equals(other.changes);
    }

    /**
     * Identifies an effect.
     *
     * @param origin the object or the resolved effect that it comes from
     * @param part the ability or the kind of counter
     * @param ordinal tells several instances of the same ability apart
     */
    record Key(Object origin, Object part, int ordinal) {}
}
