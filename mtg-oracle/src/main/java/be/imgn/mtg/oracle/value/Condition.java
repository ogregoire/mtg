package be.imgn.mtg.oracle.value;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;

/** Something that is either true or false in the game. */
public sealed interface Condition {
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
     * @param player who may pay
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
     * A step or a phase of the turn of a certain player.
     *
     * @param part the step or the phase
     * @param player whose turn
     */
    @Rule("500.1")
    record During(TurnPeriod part, Selection.OfPlayers player) implements Condition {
        public During {
            requireNonNull(part, "part");
            requireNonNull(player, "player");
        }
    }

    /**
     * The next step or phase of a kind in a turn of a certain player, after the effect that says so begins: "during
     * target player's next untap step".
     *
     * @param part the step or the phase
     * @param player whose turn
     */
    @Rule({"500.1", "611.2a"})
    record DuringNext(TurnPeriod part, Selection.OfPlayers player) implements Condition {
        public DuringNext {
            requireNonNull(part, "part");
            requireNonNull(player, "player");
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

    /**
     * An object is equipped: at least one Equipment is attached to it.
     *
     * @param object the object
     */
    @Rule("301.5a")
    record IsEquipped(Selection.OfObjects object) implements Condition {
        public IsEquipped {
            requireNonNull(object, "object");
        }
    }

    /**
     * Something happened at least once in a period, as in "an opponent was dealt damage this turn".
     *
     * @param event what happened
     * @param period when
     */
    @Rule("608.2i")
    record Happened(EventPattern event, Period period) implements Condition {
        public Happened {
            requireNonNull(event, "event");
            requireNonNull(period, "period");
        }
    }

    /**
     * At least one of several conditions is true. They are checked in order, up to the first one that is true.
     *
     * @param conditions the conditions
     */
    @Rule("608.2c")
    record AnyOf(List<Condition> conditions) implements Condition {
        public AnyOf {
            conditions = List.copyOf(conditions);
        }
    }

    /**
     * Something was true as the current turn began, as in "you had no cards in hand at the beginning of this turn".
     *
     * @param condition what was true then
     */
    @Rule({"500.1", "608.2i"})
    record AtBeginningOfTurn(Condition condition) implements Condition {
        public AtBeginningOfTurn {
            requireNonNull(condition, "condition");
        }
    }

    /**
     * A player lost a coin flip while these instructions were followed: "if you lose the flip", "until you lose a
     * flip".
     *
     * @param player the player
     */
    @Rule("705.2")
    record LostFlip(Selection.OfPlayers player) implements Condition {
        public LostFlip {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player pays a cost that the instructions tell the player to pay, as in "Sacrifice another artifact. If you
     * can't, …". The player pays it if able. It is true once the player started to pay, and "if you can't" is
     * {@link Unless} around it.
     *
     * @param player who must pay
     * @param cost what to pay
     */
    @Rule({"118.3", "118.12"})
    record MustPay(Selection.OfPlayers player, Cost cost) implements Condition {
        public MustPay {
            requireNonNull(player, "player");
            requireNonNull(cost, "cost");
        }
    }

    /**
     * A player chooses to stop a process that is repeated, as in "until you … choose to stop flipping". The player is
     * asked each time.
     *
     * @param player the player
     */
    @Rule("608.2d")
    record ChoosesToStop(Selection.OfPlayers player) implements Condition {
        public ChoosesToStop {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player guessed right, or guessed wrong, the last time that these instructions made that player guess.
     *
     * @param player the player
     * @param outcome how the player guessed
     */
    @Rule("608.2c")
    record Guessed(Selection.OfPlayers player, GuessOutcome outcome) implements Condition {
        public Guessed {
            requireNonNull(player, "player");
            requireNonNull(outcome, "outcome");
        }
    }

    /**
     * A player cast the spell that an object was, or that became that permanent, from a zone: "if you cast it from your
     * hand".
     *
     * @param player who cast it
     * @param object the spell, or the permanent that it became
     * @param from the zone that it was cast from
     */
    @Rule({"400.7d", "601.2a"})
    record Cast(Selection.OfPlayers player, Selection.OfObjects object, PlayerZone from) implements Condition {
        public Cast {
            requireNonNull(player, "player");
            requireNonNull(object, "object");
            requireNonNull(from, "from");
        }
    }

    /**
     * Every object of a description is of a kind, as in "all lands on the battlefield are Islands". It is true when
     * there is no such object.
     *
     * @param objects the objects
     * @param filter what each of them must match
     */
    @Rule({"109.2", "608.2h"})
    record AllMatch(Objects objects, ObjectFilter filter) implements Condition {
        public AllMatch {
            requireNonNull(objects, "objects");
            requireNonNull(filter, "filter");
        }
    }

    /**
     * Two or more of the cards are tied for an end of the range of a characteristic, as in "two or more players' cards
     * are tied for greatest". Its negation is "the tie is broken". Inside the instructions that depend on it,
     * {@link Selection.TiedPlayers} are the players whose cards they are.
     *
     * @param extreme which end
     * @param stat the characteristic that is compared
     * @param cards the cards that are compared
     */
    @Rule({"202.3", "608.2c"})
    record Tied(Extreme extreme, Stat stat, Selection.OfObjects cards) implements Condition {
        public Tied {
            requireNonNull(extreme, "extreme");
            requireNonNull(stat, "stat");
            requireNonNull(cards, "cards");
        }
    }
}
