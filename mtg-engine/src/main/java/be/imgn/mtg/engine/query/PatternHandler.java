package be.imgn.mtg.engine.query;

import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.oracle.event.EventPattern;

/** Decides whether an event matches one type of pattern. */
@FunctionalInterface
public interface PatternHandler {
    /**
     * Interprets an element.
     *
     * @param element the element of the model
     * @param event the event
     * @param context what it refers to
     * @return whether the event matches
     */
    boolean matches(EventPattern element, GameEvent event, Context context);

    /**
     * Creates an implementation for one type of element.
     *
     * @param <E> the type of element
     * @param type the type of element
     * @param typed the implementation
     * @return the implementation, for any element of that type
     */
    static <E extends EventPattern> PatternHandler of(Class<E> type, Typed<E> typed) {
        return (element, event, context) -> typed.matches(type.cast(element), event, context);
    }

    /**
     * An implementation for one type of element.
     *
     * @param <E> the type of element
     */
    @FunctionalInterface
    interface Typed<E> {
        /**
         * Interprets an element.
         *
         * @param element the element of the model
         * @param event the event
         * @param context what it refers to
         * @return whether the event matches
         */
        boolean matches(E element, GameEvent event, Context context);
    }
}
