package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;

/** Reads quantities as bounds for a choice. */
final class Quantities {
    private Quantities() {}

    @Rule("107.1c")
    static int minimum(Quantity quantity, Context context) {
        return switch (quantity) {
            case Amount amount -> Math.max(0, context.queries().count(amount, context));
            case Quantity.UpTo _, Quantity.AnyNumber _ -> 0;
        };
    }

    @Rule("107.1c")
    static int maximum(Quantity quantity, Context context) {
        return switch (quantity) {
            case Amount _ -> minimum(quantity, context);
            case Quantity.UpTo upTo -> Math.max(0, context.queries().count(upTo.amount(), context));
            case Quantity.AnyNumber _ -> Integer.MAX_VALUE;
        };
    }
}
