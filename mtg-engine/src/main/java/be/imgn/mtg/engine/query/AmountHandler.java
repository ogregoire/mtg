package be.imgn.mtg.engine.query;

import be.imgn.mtg.oracle.value.Amount;

/** Determines the value of one type of amount. */
@FunctionalInterface
public interface AmountHandler {
    /**
     * Interprets an element.
     *
     * @param element the element of the model
     * @param context what it refers to
     * @return the value, which can be negative
     */
    int count(Amount element, Context context);

    /**
     * Creates an implementation for one type of element.
     *
     * @param <E> the type of element
     * @param type the type of element
     * @param typed the implementation
     * @return the implementation, for any element of that type
     */
    static <E extends Amount> AmountHandler of(Class<E> type, Typed<E> typed) {
        return (element, context) -> typed.count(type.cast(element), context);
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
         * @return the value, which can be negative
         */
        int count(E element, Context context);
    }
}
