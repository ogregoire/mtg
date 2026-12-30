package be.imgn.mtg.engine.support;

/** The engine does not implement an element of the model. */
public final class UnsupportedElementException extends RuntimeException {
    private static final long serialVersionUID = 1;

    /**
     * Creates the exception.
     *
     * @param element the element that is not implemented
     */
    public UnsupportedElementException(Object element) {
        super("the engine does not implement %s: %s"
                .formatted(element.getClass().getName(), element));
    }
}
