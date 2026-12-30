package be.imgn.mtg.engine.support;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import java.util.Map;

/**
 * The implementations of the elements of one family of the model, by the simple name of the element.
 *
 * @param <H> the type of the implementations
 */
public final class Handlers<H> {
    private final Map<String, H> handlers;

    /**
     * Creates the implementations of a family.
     *
     * @param handlers the implementations, by the simple name of the element
     */
    public Handlers(Map<String, H> handlers) {
        this.handlers = mapCopy(handlers);
    }

    /**
     * Returns the implementation of an element.
     *
     * @param element the element of the model
     * @return its implementation
     * @throws UnsupportedElementException if there is none
     */
    public H of(Object element) {
        var type = element instanceof Enum<?> constant ? constant.getDeclaringClass() : element.getClass();
        var handler = handlers.get(type.getSimpleName());
        if (handler == null) {
            throw new UnsupportedElementException(element);
        }
        return handler;
    }
}
