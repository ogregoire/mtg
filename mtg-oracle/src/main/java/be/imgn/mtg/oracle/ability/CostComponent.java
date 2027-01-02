package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import java.util.List;

/** One thing to do to pay a cost. */
@Rule("118.1")
public sealed interface CostComponent {
    /**
     * Mana to pay.
     *
     * @param cost the mana
     */
    @Rule("118.3a")
    record Mana(ManaCost cost) implements CostComponent {
        public Mana {
            requireNonNull(cost, "cost");
        }
    }

    /**
     * Life to pay.
     *
     * @param amount how much
     */
    @Rule("119.4")
    record PayLife(Amount amount) implements CostComponent {
        public PayLife {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Permanents to sacrifice.
     *
     * @param objects the permanents: this one, or others that the player chooses
     */
    @Rule("701.21a")
    record Sacrifice(Selection.OfObjects objects) implements CostComponent {
        public Sacrifice {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Cards to discard.
     *
     * @param objects the cards: this one, or others that the player chooses
     */
    @Rule("701.9a")
    record Discard(Selection.OfObjects objects) implements CostComponent {
        public Discard {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Untapped permanents to tap. The tap symbol means "Tap this permanent". No card says that in words, so a cost that
     * taps {@link Selection.This} always comes from the symbol, which a creature cannot use at once.
     *
     * @param objects the permanents: this one, or others that the player chooses
     */
    @Rule({"107.5", "302.6", "701.26a"})
    record Tap(Selection.OfObjects objects) implements CostComponent {
        public Tap {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * One of several costs, which the player chooses while announcing the spell or ability, as in "{3}, {T} or {R},
     * {T}".
     *
     * @param costs the costs to choose from, in printed order
     */
    @Rule({"601.2b", "602.2b"})
    record Either(List<Cost> costs) implements CostComponent {
        public Either {
            costs = List.copyOf(costs);
        }
    }

    /**
     * Counters to remove from permanents, as in "Remove a +1/+1 counter from this creature".
     *
     * @param objects the permanents: this one, or others that the player chooses
     * @param amount how many from each
     * @param kind the kind of counter
     */
    @Rule({"118.3", "122.1"})
    record RemoveCounters(Selection.OfObjects objects, Removed amount, CounterKind kind) implements CostComponent {
        public RemoveCounters {
            requireNonNull(objects, "objects");
            requireNonNull(amount, "amount");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * A cost as many times as something is counted, as in "{1} for each artifact you control".
     *
     * @param count how many times
     * @param cost the cost each time
     */
    @Rule({"118.1", "608.2h"})
    record ForEach(Amount count, CostComponent cost) implements CostComponent {
        public ForEach {
            requireNonNull(count, "count");
            requireNonNull(cost, "cost");
        }
    }

    /**
     * Cards to exile, as in "Exile the top ten cards of your library".
     *
     * @param objects the cards
     */
    @Rule({"118.3", "701.13a"})
    record Exile(Selection.OfObjects objects) implements CostComponent {
        public Exile {
            requireNonNull(objects, "objects");
        }
    }
}
