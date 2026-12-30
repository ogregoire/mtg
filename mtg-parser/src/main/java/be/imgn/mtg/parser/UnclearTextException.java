package be.imgn.mtg.parser;

/** Text that follows the grammar, but in which a word can refer to nothing, or to several things. */
final class UnclearTextException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    UnclearTextException(String message) {
        super(message);
    }
}
