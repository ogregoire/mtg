package be.imgn.mtg.engine.query;

import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;

/** Finds what one type of selection refers to. */
@FunctionalInterface
public interface SelectionHandler {
    /**
     * Interprets an element.
     *
     * @param element the element of the model
     * @param context what it refers to
     * @return the objects and players, without duplicates
     */
    List<Subject> select(Selection element, Context context);

    /**
     * Creates an implementation for one type of element.
     *
     * @param <E> the type of element
     * @param type the type of element
     * @param typed the implementation
     * @return the implementation, for any element of that type
     */
    static <E extends Selection> SelectionHandler of(Class<E> type, Typed<E> typed) {
        return (element, context) -> typed.select(type.cast(element), context);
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
         * @return the objects and players, without duplicates
         */
        List<Subject> select(E element, Context context);
    }
}
