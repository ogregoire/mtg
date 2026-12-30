package be.imgn.mtg.engine.testing;

/** A part of something that a player divides. */
public final class Portion {
    private final Reference recipient;
    private final int amount;

    Portion(Reference recipient, int amount) {
        this.recipient = recipient;
        this.amount = amount;
    }

    Reference recipient() {
        return recipient;
    }

    int amount() {
        return amount;
    }

    @Override
    public String toString() {
        return amount + " to " + recipient;
    }
}
