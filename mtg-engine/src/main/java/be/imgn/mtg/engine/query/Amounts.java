package be.imgn.mtg.engine.query;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.value.Amount;

/** The value of each amount. */
final class Amounts {
    private Amounts() {}

    @Provides
    @Rule("107.1")
    @IntoMap(value = AmountHandler.class, key = "Fixed")
    static AmountHandler fixed() {
        return AmountHandler.of(Amount.Fixed.class, (amount, context) -> amount.value());
    }

    @Provides
    @Rule("107.3a")
    @IntoMap(value = AmountHandler.class, key = "X")
    static AmountHandler x() {
        return AmountHandler.of(
                Amount.X.class, (amount, context) -> context.frame().x());
    }

    @Provides
    @Rule("608.2h")
    @IntoMap(value = AmountHandler.class, key = "Count")
    static AmountHandler count() {
        return AmountHandler.of(
                Amount.Count.class,
                (amount, context) ->
                        context.queries().members(amount.objects(), context).size());
    }

    @Provides
    @Rule("608.2h")
    @IntoMap(value = AmountHandler.class, key = "StatOf")
    static AmountHandler statOf() {
        return AmountHandler.of(
                Amount.StatOf.class,
                (amount, context) -> context.queries().objects(amount.objects(), context).stream()
                        .mapToInt(object -> Queries.stat(amount.stat(), object).orElse(0))
                        .sum());
    }

    @Provides
    @Rule("608.2h")
    @IntoMap(value = AmountHandler.class, key = "EventAmount")
    static AmountHandler fromEvent() {
        return AmountHandler.of(Amount.EventAmount.class, (amount, context) -> switch (context.event()) {
            case GameEvent.DamageToPermanent damage -> damage.amount();
            case GameEvent.DamageToPlayer damage -> damage.amount();
            case GameEvent.DamageDealt damage -> damage.amount();
            case GameEvent.DamageTaken damage -> damage.amount();
            case GameEvent.DamageTakenByPlayer damage -> damage.amount();
            case GameEvent.LifeGain gain -> gain.amount();
            case GameEvent.LifeLoss loss -> loss.amount();
            default -> throw new UnsupportedElementException(context.event());
        });
    }

    @Provides
    @Rule({"608.2h", "608.2i"})
    @IntoMap(value = AmountHandler.class, key = "Occurrences")
    static AmountHandler occurrences() {
        return AmountHandler.of(Amount.Occurrences.class, (amount, context) -> (int) context.queries()
                .history(amount.period(), context)
                .filter(event -> context.queries().matches(amount.event(), event, context))
                .count());
    }

    @Provides
    @Rule({"122.1", "608.2c"})
    @IntoMap(value = AmountHandler.class, key = "RemovedCounters")
    static AmountHandler removedCounters() {
        return AmountHandler.of(
                Amount.RemovedCounters.class,
                (amount, context) -> context.frame().memory().get(Memory.REMOVED_COUNTERS));
    }

    @Provides
    @Rule("107.1")
    @IntoMap(value = AmountHandler.class, key = "Sum")
    static AmountHandler sum() {
        return AmountHandler.of(
                Amount.Sum.class,
                (amount, context) -> amount.amounts().stream()
                        .mapToInt(part -> context.queries().count(part, context))
                        .sum());
    }

    @Provides
    @Rule("107.1")
    @IntoMap(value = AmountHandler.class, key = "Times")
    static AmountHandler times() {
        return AmountHandler.of(
                Amount.Times.class,
                (amount, context) -> context.queries().count(amount.factor(), context)
                        * context.queries().count(amount.amount(), context));
    }

    @Provides
    @Rule("119.1")
    @IntoMap(value = AmountHandler.class, key = "LifeTotal")
    static AmountHandler lifeTotal() {
        return AmountHandler.of(
                Amount.LifeTotal.class,
                (amount, context) -> context.queries().players(amount.player(), context).stream()
                        .mapToInt(
                                player -> context.board().state().player(player).life())
                        .sum());
    }

    @Provides
    @Rule("107.1a")
    @IntoMap(value = AmountHandler.class, key = "Half")
    static AmountHandler half() {
        return AmountHandler.of(Amount.Half.class, (amount, context) -> {
            var whole = context.queries().count(amount.amount(), context);
            return switch (amount.rounding()) {
                case UP -> Math.ceilDiv(whole, 2);
                case DOWN -> Math.floorDiv(whole, 2);
            };
        });
    }

    @Provides
    @Rule({"122.1", "608.2h"})
    @IntoMap(value = AmountHandler.class, key = "CountersOn")
    static AmountHandler countersOn() {
        return AmountHandler.of(
                Amount.CountersOn.class,
                (amount, context) -> context.queries().objects(amount.objects(), context).stream()
                        .mapToInt(object -> Queries.counters(amount.kind(), object))
                        .sum());
    }

    @Provides
    @Rule("705.2")
    @IntoMap(value = AmountHandler.class, key = "FlipsWon")
    static AmountHandler flipsWon() {
        return AmountHandler.of(Amount.FlipsWon.class, (amount, context) -> {
            var players = context.queries().players(amount.player(), context);
            return (int) context.frame().memory().get(Memory.FLIPS).stream()
                    .filter(coin -> players.contains(coin.player())
                            && coin.won().filter(won -> won).isPresent())
                    .count();
        });
    }

    @Provides
    @Rule("106.4")
    @IntoMap(value = AmountHandler.class, key = "UnspentMana")
    static AmountHandler unspentMana() {
        return AmountHandler.of(
                Amount.UnspentMana.class,
                (amount, context) -> context.queries().players(amount.player(), context).stream()
                        .flatMap(player -> context.board().state().player(player).mana().values().stream())
                        .mapToInt(Integer::intValue)
                        .sum());
    }

    /** Only the additional effect of a prevention effect knows how much damage was prevented. */
    @Provides
    @Rule("615.5")
    @IntoMap(value = AmountHandler.class, key = "PreventedDamage")
    static AmountHandler preventedDamage() {
        return AmountHandler.of(
                Amount.PreventedDamage.class,
                (amount, context) -> context.frame()
                        .memory()
                        .get(Memory.PREVENTED)
                        .orElseThrow(() -> new UnsupportedElementException(amount)));
    }
}
