package be.imgn.mtg.collection;

/** The collections cannot be read or written, or a player asked for something that the collection does not allow. */
public final class CollectionException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what went wrong
     */
    public CollectionException(String message) {
        super(message);
    }

    /**
     * Creates the exception.
     *
     * @param message what went wrong
     * @param cause why
     */
    public CollectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
