package be.imgn.mtg.engine.query;

import be.imgn.mtg.oracle.value.Condition;

/** Decides whether one type of condition is true. */
@FunctionalInterface
public interface ConditionHandler {
    /**
     * Interprets an element.
     *
     * @param element the element of the model
     * @param context what it refers to
     * @return whether it is true
     */
    boolean holds(Condition element, Context context);

    /**
     * Creates an implementation for one type of element.
     *
     * @param <E> the type of element
     * @param type the type of element
     * @param typed the implementation
     * @return the implementation, for any element of that type
     */
    static <E extends Condition> ConditionHandler of(Class<E> type, Typed<E> typed) {
        return (element, context) -> typed.holds(type.cast(element), context);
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
         * @param context what it refers to
         * @return whether it is true
         */
        boolean holds(E element, Context context);
    }
}
