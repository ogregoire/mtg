package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;

/** Reads quantities as bounds for a choice. */
final class Quantities {
    private Quantities() {}

    @Rule("107.1c")
    static int minimum(Quantity quantity, Context context) {
        return switch (quantity) {
            case Amount amount -> Math.max(0, context.queries().count(amount, context));
            case Quantity.UpTo _, Quantity.AnyNumber _ -> 0;
            case Quantity.OneOf oneOf -> range(oneOf, context).getFirst();
        };
    }

    @Rule("107.1c")
    static int maximum(Quantity quantity, Context context) {
        return switch (quantity) {
            case Amount _ -> minimum(quantity, context);
            case Quantity.UpTo upTo -> Math.max(0, context.queries().count(upTo.amount(), context));
            case Quantity.AnyNumber _ -> Integer.MAX_VALUE;
            case Quantity.OneOf oneOf -> range(oneOf, context).getLast();
        };
    }

    /** Returns the numbers of a list in order. Only numbers that follow each other are bounds for a choice. */
    @Rule("107.1c")
    private static List<Integer> range(Quantity.OneOf quantity, Context context) {
        var numbers = quantity.amounts().stream()
                .map(amount -> Math.max(0, context.queries().count(amount, context)))
                .sorted()
                .toList();
        for (var i = 1; i < numbers.size(); i++) {
            if (numbers.get(i) != numbers.get(i - 1) + 1) {
                throw new UnsupportedElementException(quantity);
            }
        }
        return numbers;
    }
}
