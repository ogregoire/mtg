package be.imgn.mtg.engine.layer;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.oracle.effect.Modification;
import java.util.List;

/** Determines what one type of modification does. */
@FunctionalInterface
public interface ModificationHandler {
    /**
     * Determines what a modification does, with the current value of every amount.
     *
     * @param modification the modification
     * @param context what it refers to
     * @param origin the effect that it is a part of
     * @return the changes, each in its layer
     */
    List<Change> resolve(Modification modification, Context context, Origin origin);

    /**
     * Creates an implementation for one type of modification.
     *
     * @param <M> the type of modification
     * @param type the type of modification
     * @param typed the implementation
     * @return the implementation, for any modification of that type
     */
    static <M extends Modification> ModificationHandler of(Class<M> type, Typed<M> typed) {
        return (modification, context, origin) -> List.of(typed.resolve(type.cast(modification), context, origin));
    }

    /**
     * Creates an implementation for one type of modification that changes several characteristics.
     *
     * @param <M> the type of modification
     * @param type the type of modification
     * @param typed the implementation
     * @return the implementation, for any modification of that type
     */
    static <M extends Modification> ModificationHandler ofSeveral(Class<M> type, Several<M> typed) {
        return (modification, context, origin) -> typed.resolve(type.cast(modification), context, origin);
    }

    /**
     * An implementation for one type of modification that changes several characteristics.
     *
     * @param <M> the type of modification
     */
    @FunctionalInterface
    interface Several<M> {
        /**
         * Determines what a modification does.
         *
         * @param modification the modification
         * @param context what it refers to
         * @param origin the effect that it is a part of
         * @return the changes, each in its layer
         */
        List<Change> resolve(M modification, Context context, Origin origin);
    }

    /**
     * An implementation for one type of modification.
     *
     * @param <M> the type of modification
     */
    @FunctionalInterface
    interface Typed<M> {
        /**
         * Determines what a modification does.
         *
         * @param modification the modification
         * @param context what it refers to
         * @param origin the effect that it is a part of
         * @return the change
         */
        Change resolve(M modification, Context context, Origin origin);
    }

    /**
     * The effect that a modification is a part of.
     *
     * @param timestamp the timestamp of the effect
     * @param defining whether it comes from a characteristic-defining ability
     */
    @Rule({"613.7", "604.3"})
    record Origin(long timestamp, boolean defining) {}
}
