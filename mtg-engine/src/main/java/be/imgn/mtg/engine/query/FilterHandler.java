package be.imgn.mtg.engine.query;

import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.select.ObjectFilter;

/** Decides whether an object matches one type of filter. */
@FunctionalInterface
public interface FilterHandler {
    /**
     * Interprets an element.
     *
     * @param element the element of the model
     * @param object the object
     * @param context what it refers to
     * @return whether the object matches
     */
    boolean matches(ObjectFilter element, ObjectView object, Context context);

    /**
     * Creates an implementation for one type of element.
     *
     * @param <E> the type of element
     * @param type the type of element
     * @param typed the implementation
     * @return the implementation, for any element of that type
     */
    static <E extends ObjectFilter> FilterHandler of(Class<E> type, Typed<E> typed) {
        return (element, object, context) -> typed.matches(type.cast(element), object, context);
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
         * @param object the object
         * @param context what it refers to
         * @return whether the object matches
         */
        boolean matches(E element, ObjectView object, Context context);
    }
}
