package be.imgn.mtg.engine.testing;

/** A player tried to choose something that exists but that the rules do not allow. */
final class NotPossibleError extends AssertionError {
    private static final long serialVersionUID = 1;

    NotPossibleError(String message) {
        super(message);
    }
}
