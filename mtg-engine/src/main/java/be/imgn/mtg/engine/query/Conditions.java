package be.imgn.mtg.engine.query;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.GuessOutcome;

/** When each condition is true. */
final class Conditions {
    private Conditions() {}

    @Provides
    @Rule("604.1")
    @IntoMap(value = ConditionHandler.class, key = "Always")
    static ConditionHandler always() {
        return ConditionHandler.of(Condition.Always.class, (condition, context) -> true);
    }

    @Provides
    @Rule("107.1")
    @IntoMap(value = ConditionHandler.class, key = "Compare")
    static ConditionHandler compare() {
        return ConditionHandler.of(
                Condition.Compare.class,
                (condition, context) -> Queries.compare(
                        context.queries().count(condition.left(), context),
                        condition.comparison(),
                        context.queries().count(condition.right(), context)));
    }

    @Provides
    @Rule("608.2h")
    @IntoMap(value = ConditionHandler.class, key = "Matches")
    static ConditionHandler matches() {
        return ConditionHandler.of(
                Condition.Matches.class,
                (condition, context) -> context.queries().objects(condition.object(), context).stream()
                        .anyMatch(object -> context.queries().matches(condition.filter(), object, context)));
    }

    @Provides
    @Rule("500.1")
    @IntoMap(value = ConditionHandler.class, key = "During")
    static ConditionHandler during() {
        return ConditionHandler.of(Condition.During.class, (condition, context) -> {
            var turn = context.board().state().turn();
            var now = switch (condition.part()) {
                case TurnPeriod.Step step -> turn.part() == step.step();
                case TurnPeriod.Phase phase -> turn.part().phase() == phase.phase();
                case TurnPeriod.MainPhase _ ->
                    turn.part() == TurnPart.PRECOMBAT_MAIN || turn.part() == TurnPart.POSTCOMBAT_MAIN;
            };
            return now && context.queries().players(condition.player(), context).contains(turn.activePlayer());
        });
    }

    /**
     * The step or phase is going on. An effect of a resolved spell or ability that is about the next one ends with it,
     * so this can only be the next one.
     */
    @Provides
    @Rule({"500.1", "611.2a"})
    @IntoMap(value = ConditionHandler.class, key = "DuringNext")
    static ConditionHandler duringNext() {
        return ConditionHandler.of(
                Condition.DuringNext.class,
                (condition, context) ->
                        context.queries().holds(new Condition.During(condition.part(), condition.player()), context));
    }

    @Provides
    @Rule("500.1")
    @IntoMap(value = ConditionHandler.class, key = "DuringTurnOf")
    static ConditionHandler duringTurnOf() {
        return ConditionHandler.of(
                Condition.DuringTurnOf.class,
                (condition, context) -> context.queries()
                        .players(condition.player(), context)
                        .contains(context.board().state().turn().activePlayer()));
    }

    @Provides
    @Rule("608.2h")
    @IntoMap(value = ConditionHandler.class, key = "Exists")
    static ConditionHandler exists() {
        return ConditionHandler.of(
                Condition.Exists.class,
                (condition, context) -> context.queries().count(new Amount.Count(condition.objects()), context) > 0);
    }

    /** With no object of the description, all of them match. */
    @Provides
    @Rule({"109.2", "608.2h"})
    @IntoMap(value = ConditionHandler.class, key = "AllMatch")
    static ConditionHandler allMatch() {
        return ConditionHandler.of(
                Condition.AllMatch.class,
                (condition, context) ->
                        context.queries().objects(new Selection.Every(condition.objects()), context).stream()
                                .allMatch(object -> context.queries().matches(condition.filter(), object, context)));
    }

    @Provides
    @Rule({"202.3", "608.2c"})
    @IntoMap(value = ConditionHandler.class, key = "Tied")
    static ConditionHandler tied() {
        return ConditionHandler.of(
                Condition.Tied.class,
                (condition, context) -> Queries.tied(condition, context).size() > 1);
    }

    @Provides
    @Rule("118.12a")
    @IntoMap(value = ConditionHandler.class, key = "Unless")
    static ConditionHandler unless() {
        return ConditionHandler.of(
                Condition.Unless.class,
                (condition, context) -> !context.queries().holds(condition.condition(), context));
    }

    /** A payment is something that a player does, so it is only a condition where instructions are followed. */
    @Provides
    @Rule("118.12")
    @IntoMap(value = ConditionHandler.class, key = "Pays")
    static ConditionHandler pays() {
        return ConditionHandler.of(Condition.Pays.class, (condition, _) -> {
            throw new UnsupportedElementException(condition);
        });
    }

    /** A cost that a player must pay is paid where instructions are followed, as one that a player may pay. */
    @Provides
    @Rule("118.12")
    @IntoMap(value = ConditionHandler.class, key = "MustPay")
    static ConditionHandler mustPay() {
        return ConditionHandler.of(Condition.MustPay.class, (condition, _) -> {
            throw new UnsupportedElementException(condition);
        });
    }

    /** A permanent knows who cast the spell that it was, and from where. A card is only ever in its owner's hand. */
    @Provides
    @Rule({"400.7d", "601.2a"})
    @IntoMap(value = ConditionHandler.class, key = "Cast")
    static ConditionHandler cast() {
        return ConditionHandler.of(Condition.Cast.class, (condition, context) -> {
            var objects = context.queries().objects(condition.object(), context);
            var casters = context.queries().players(condition.player(), context);
            var owners = context.queries().players(condition.from().player(), context);
            return !objects.isEmpty()
                    && objects.stream().allMatch(object -> {
                        var memory = object.object().announcement().memory();
                        return memory.get(Memory.CAST_BY)
                                        .filter(casters::contains)
                                        .isPresent()
                                && memory.get(Memory.CAST_FROM)
                                        .filter(condition.from().zone()::equals)
                                        .isPresent()
                                && owners.contains(object.object().owner());
                    });
        });
    }

    @Provides
    @Rule("608.2i")
    @IntoMap(value = ConditionHandler.class, key = "Happened")
    static ConditionHandler happened() {
        return ConditionHandler.of(
                Condition.Happened.class,
                (condition, context) -> context.queries()
                        .history(condition.period(), context)
                        .anyMatch(event -> context.queries().matches(condition.event(), event, context)));
    }

    @Provides
    @Rule("604.1")
    @IntoMap(value = ConditionHandler.class, key = "AllOf")
    static ConditionHandler allOf() {
        return ConditionHandler.of(
                Condition.AllOf.class,
                (condition, context) -> condition.conditions().stream()
                        .allMatch(part -> context.queries().holds(part, context)));
    }

    @Provides
    @Rule("705.2")
    @IntoMap(value = ConditionHandler.class, key = "AllFlipped")
    static ConditionHandler allFlipped() {
        return ConditionHandler.of(
                Condition.AllFlipped.class,
                (condition, context) -> context.frame().memory().get(Memory.COINS).stream()
                        .allMatch(coin -> coin.side() == condition.side()));
    }

    /** A creature is equipped while an Equipment is attached to it. */
    @Provides
    @Rule("301.5a")
    @IntoMap(value = ConditionHandler.class, key = "IsEquipped")
    static ConditionHandler isEquipped() {
        return ConditionHandler.of(Condition.IsEquipped.class, (condition, context) -> {
            var objects = context.queries().subjects(condition.object(), context);
            return !objects.isEmpty()
                    && objects.stream()
                            .allMatch(object -> context.board().objects().stream()
                                    .anyMatch(equipment -> equipment.object().isPermanent()
                                            && equipment
                                                    .characteristics()
                                                    .types()
                                                    .subtypes()
                                                    .contains(ArtifactType.EQUIPMENT)
                                            && equipment
                                                    .object()
                                                    .status()
                                                    .attachedTo()
                                                    .filter(object::equals)
                                                    .isPresent()));
        });
    }

    @Provides
    @Rule("608.2c")
    @IntoMap(value = ConditionHandler.class, key = "AnyOf")
    static ConditionHandler anyOf() {
        return ConditionHandler.of(
                Condition.AnyOf.class,
                (condition, context) -> condition.conditions().stream()
                        .anyMatch(part -> context.queries().holds(part, context)));
    }

    @Provides
    @Rule("705.2")
    @IntoMap(value = ConditionHandler.class, key = "LostFlip")
    static ConditionHandler lostFlip() {
        return ConditionHandler.of(Condition.LostFlip.class, (condition, context) -> {
            var players = context.queries().players(condition.player(), context);
            return context.frame().memory().get(Memory.FLIPS).stream()
                    .anyMatch(coin -> players.contains(coin.player())
                            && coin.won().filter(won -> !won).isPresent());
        });
    }

    /** A choice is something that a player makes, so it is only a condition where instructions are followed. */
    @Provides
    @Rule("608.2d")
    @IntoMap(value = ConditionHandler.class, key = "ChoosesToStop")
    static ConditionHandler choosesToStop() {
        return ConditionHandler.of(Condition.ChoosesToStop.class, (condition, _) -> {
            throw new UnsupportedElementException(condition);
        });
    }

    /** A player who did not guess guessed neither right nor wrong. */
    @Provides
    @Rule("608.2c")
    @IntoMap(value = ConditionHandler.class, key = "Guessed")
    static ConditionHandler guessed() {
        return ConditionHandler.of(Condition.Guessed.class, (condition, context) -> {
            var guesses = context.frame().memory().get(Memory.GUESSES);
            var players = context.queries().players(condition.player(), context);
            return !players.isEmpty()
                    && players.stream()
                            .allMatch(player -> guesses.containsKey(player)
                                    && guesses.get(player) == (condition.outcome() == GuessOutcome.RIGHT));
        });
    }

    /**
     * The game remembers only how many cards each player had in hand as the turn began, so this is all that can be
     * asked about that moment.
     */
    @Provides
    @Rule({"500.1", "608.2i"})
    @IntoMap(value = ConditionHandler.class, key = "AtBeginningOfTurn")
    static ConditionHandler atBeginningOfTurn() {
        return ConditionHandler.of(
                Condition.AtBeginningOfTurn.class, (condition, context) -> heldThen(condition.condition(), context));
    }

    @Rule({"500.1", "608.2i"})
    private static boolean heldThen(Condition condition, Context context) {
        var cards = new ObjectFilter.Any();
        return switch (condition) {
            case Condition.Unless(var negated) -> !heldThen(negated, context);
            case Condition.Exists(Objects(PlayerZone.Hand(var player), var filter))
            when filter.equals(cards) -> cardsThen(player, context) > 0;
            case Condition.Compare(
                    Amount.Count(Objects(PlayerZone.Hand(var player), var filter)),
                    var comparison,
                    Amount.Fixed(var value))
            when filter.equals(cards) -> Queries.compare(cardsThen(player, context), comparison, value);
            default -> throw new UnsupportedElementException(condition);
        };
    }

    @Rule("402.1")
    private static int cardsThen(Selection.OfPlayers players, Context context) {
        return context.queries().players(players, context).stream()
                .mapToInt(player -> context.board().state().cardsInHandAsTurnBegan(player))
                .sum();
    }
}
