package be.imgn.mtg.oracle.value;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;
import java.util.Set;

/** Something that is either true or false in the game. */
public sealed interface Condition {
    /**
     * Returns a condition that is never true, as in "can't attack" without "unless".
     *
     * @return the condition
     */
    static Condition never() {
        return new Not(new Always());
    }

    /** No condition. */
    record Always() implements Condition {}

    /**
     * A comparison of two amounts.
     *
     * @param left the first amount
     * @param comparison how to compare them
     * @param right the second amount
     */
    record Compare(Amount left, Comparison comparison, Amount right) implements Condition {
        public Compare {
            requireNonNull(left, "left");
            requireNonNull(comparison, "comparison");
            requireNonNull(right, "right");
        }
    }

    /**
     * An object matches a filter.
     *
     * @param object the object
     * @param filter what it must match
     */
    @Rule("109.2")
    record Matches(Selection.OfObjects object, ObjectFilter filter) implements Condition {
        public Matches {
            requireNonNull(object, "object");
            requireNonNull(filter, "filter");
        }
    }

    /**
     * A condition is not true, as in "unless its controller pays {3}".
     *
     * @param condition the condition
     */
    @Rule("118.12a")
    record Unless(Condition condition) implements Condition {
        public Unless {
            requireNonNull(condition, "condition");
        }
    }

    /**
     * A player pays a cost that the player is free to pay or not. It is true once the player paid.
     *
     * @param player who may pay, or the players that may, of whom the first that pays is enough
     * @param cost what to pay
     */
    @Rule({"118.12", "118.12a"})
    record Pays(Selection.OfPlayers player, Cost cost) implements Condition {
        public Pays {
            requireNonNull(player, "player");
            requireNonNull(cost, "cost");
        }
    }

    /**
     * There is at least one object of a kind, as in "you control a creature".
     *
     * @param objects the objects
     */
    @Rule("608.2h")
    record Exists(Objects objects) implements Condition {
        public Exists {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * It is the turn of a certain player.
     *
     * @param player whose turn
     */
    @Rule("500.1")
    record DuringTurnOf(Selection.OfPlayers player) implements Condition {
        public DuringTurnOf {
            requireNonNull(player, "player");
        }
    }

    /**
     * A part of the turn of a certain player.
     *
     * @param parts the parts of the turn
     * @param player whose turn
     */
    @Rule("500.1")
    record During(Set<TurnPart> parts, Selection.OfPlayers player) implements Condition {
        public During {
            parts = setCopy(parts);
            requireNonNull(player, "player");
        }
    }

    /**
     * The opposite of a condition.
     *
     * @param condition the condition
     */
    record Not(Condition condition) implements Condition {
        public Not {
            requireNonNull(condition, "condition");
        }
    }

    /**
     * Several conditions together.
     *
     * @param conditions the conditions
     */
    record AllOf(List<Condition> conditions) implements Condition {
        public AllOf {
            conditions = List.copyOf(conditions);
        }
    }

    /**
     * Every coin of the last flips came up with the same side.
     *
     * @param side the side
     */
    @Rule("705.2")
    record AllFlipped(CoinSide side) implements Condition {
        public AllFlipped {
            requireNonNull(side, "side");
        }
    }
}
