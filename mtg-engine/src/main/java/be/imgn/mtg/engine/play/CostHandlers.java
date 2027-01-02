package be.imgn.mtg.engine.play;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Announcement;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** How to pay each component of a cost. */
final class CostHandlers {
    private CostHandlers() {}

    @Provides
    @Rule({"118.3a", "601.2h"})
    @IntoMap(value = CostHandler.class, key = "Mana")
    static CostHandler mana() {
        return CostHandler.of(CostComponent.Mana.class, (component, payment) -> {
            var player = payment.player();
            var pool = payment.state().player(player);
            var x = payment.context().frame().x();
            var options = ManaPayments.options(
                    component.cost(), x, pool, spendableOnX(component.cost(), x, payment), payment.asAnyColor());
            if (options.isEmpty()) {
                throw new IllegalActionException(
                        "%s cannot pay %s with %s".formatted(player, component.cost(), pool.mana()));
            }
            var chosen = payment.asker().chooseOne(player, Question.MANA, options);
            payment.state()
                    .updatePlayer(player, spending -> spending.withMana(ManaPayments.left(spending.mana(), chosen)));
            if (chosen.life() > 0) {
                payment.perform(List.of(new Action.LoseLife(player, chosen.life())));
            }
        });
    }

    /**
     * Returns the types of mana that can be spent on X: all of them, unless the spell says "spend only". A cost that an
     * effect changed no longer shows which part of it is X, so the two together are not supported.
     */
    @Rule({"107.3a", "601.2f", "601.2h"})
    private static Set<ManaType> spendableOnX(ManaCost cost, int x, Payment payment) {
        var board = payment.context().board();
        var only = board.known(payment.context().frame().source()).characteristics().abilities().stream()
                .flatMap(held -> held.meaning().stream())
                .flatMap(ability -> ability instanceof Ability.Static fixed ? fixed.effects().stream() : Stream.empty())
                .flatMap(effect -> effect instanceof Continuous.SpendOnly spend ? Stream.of(spend) : Stream.empty())
                .toList();
        if (only.isEmpty()) {
            return EnumSet.allOf(ManaType.class);
        }
        for (var spend : only) {
            if (!(spend.on() instanceof ManaUse.X)) {
                throw new UnsupportedElementException(spend);
            }
        }
        if (x > 0 && !cost.symbols().contains(ManaSymbol.Special.X)) {
            throw new UnsupportedElementException(only.getFirst());
        }
        var types = EnumSet.allOf(ManaType.class);
        only.forEach(spend -> types.retainAll(spend.mana()));
        return types;
    }

    @Provides
    @Rule({"118.3b", "119.4", "119.4b"})
    @IntoMap(value = CostHandler.class, key = "PayLife")
    static CostHandler payLife() {
        return CostHandler.of(CostComponent.PayLife.class, (component, payment) -> {
            var amount = life(component, payment);
            var life = payment.state().player(payment.player()).life();
            if (!canPay(amount, life)) {
                throw new IllegalActionException(
                        "%s cannot pay %d life with only %d".formatted(payment.player(), amount, life));
            }
            payment.perform(List.of(new Action.LoseLife(payment.player(), amount)));
        });
    }

    @Provides
    @Rule("701.21a")
    @IntoMap(value = CostHandler.class, key = "Sacrifice")
    static CostHandler sacrifice() {
        return CostHandler.of(
                CostComponent.Sacrifice.class,
                (component, payment) ->
                        give(Question.SACRIFICE, component.objects(), component, payment, EffectHandlers::toGraveyard));
    }

    @Provides
    @Rule("701.9a")
    @IntoMap(value = CostHandler.class, key = "Discard")
    static CostHandler discard() {
        return CostHandler.of(
                CostComponent.Discard.class,
                (component, payment) -> give(
                        Question.DISCARD,
                        component.objects(),
                        component,
                        payment,
                        object -> new Action.Discard(object.id())));
    }

    @Provides
    @Rule({"107.5", "701.26a"})
    @IntoMap(value = CostHandler.class, key = "Tap")
    static CostHandler tap() {
        return CostHandler.of(
                CostComponent.Tap.class,
                (component, payment) -> give(
                        Question.TAP, component.objects(), component, payment, object -> new Action.Tap(object.id())));
    }

    /** The player chooses the kind of counter when the cost names none. */
    @Provides
    @Rule({"118.3", "122.1"})
    @IntoMap(value = CostHandler.class, key = "RemoveCounters")
    static CostHandler removeCounters() {
        return CostHandler.of(
                CostComponent.RemoveCounters.class,
                (component, payment) -> give(
                        Question.REMOVE_COUNTERS,
                        component.objects(),
                        component,
                        payment,
                        object -> removal(component, object, payment)));
    }

    /**
     * The cards on top of a library are exiled, and there must be as many as the cost says. The player who pays exiles
     * them.
     */
    @Provides
    @Rule({"118.3", "406.2", "701.13a"})
    @IntoMap(value = CostHandler.class, key = "Exile")
    static CostHandler exile() {
        return CostHandler.of(CostComponent.Exile.class, (component, payment) -> {
            if (!hasCardsToExile(component, payment)) {
                throw new IllegalActionException("%s cannot exile %s".formatted(payment.player(), component.objects()));
            }
            var context = payment.context();
            payment.perform(context.queries().objects(component.objects(), context).stream()
                    .<Action>map(card -> new Action.Move(
                            card.id(),
                            Zone.EXILE,
                            Entry.under(card.object().owner())
                                    .announced(Announcement.NONE.with(
                                            Memory.NONE.with(Memory.EXILED_BY, Optional.of(payment.player()))))))
                    .toList());
        });
    }

    /** Only the top cards of a library are implemented. */
    @Rule("118.3")
    private static boolean hasCardsToExile(CostComponent.Exile component, Payment payment) {
        if (!(component.objects() instanceof Selection.Top top)) {
            throw new UnsupportedElementException(component);
        }
        var context = payment.context();
        return context.queries().objects(top, context).size()
                == Math.max(0, context.queries().count(top.amount(), context));
    }

    @Rule("122.1")
    private static Action removal(CostComponent.RemoveCounters component, ObjectView object, Payment payment) {
        var kind = component.kind() instanceof CounterKind.AnyKind
                ? payment.asker()
                        .chooseOne(
                                payment.player(),
                                Question.COUNTER_KIND,
                                List.copyOf(object.object().counters().keySet()))
                : component.kind();
        var count = switch (component.amount()) {
            case Removed.All _ -> Queries.counters(kind, object);
            case Amount amount -> payment.context().queries().count(amount, payment.context());
        };
        return new Action.RemoveCounters(object.id(), kind, count);
    }

    /** Returns whether a permanent has the counters that a cost removes. All of them can be none. */
    @Rule({"118.3", "122.1"})
    private static boolean hasCounters(CostComponent.RemoveCounters component, ObjectView object, Payment payment) {
        return switch (component.amount()) {
            case Removed.All _
            when component.kind() instanceof CounterKind.AnyKind -> throw new UnsupportedElementException(component);
            case Removed.All _ -> true;
            case Amount amount -> {
                var count = payment.context().queries().count(amount, payment.context());
                if (component.kind() instanceof CounterKind.AnyKind && count != 1) {
                    throw new UnsupportedElementException(component);
                }
                yield Queries.counters(component.kind(), object) >= Math.max(count, 1);
            }
        };
    }

    /** A choice that is still open when the cost is paid, as for a cost that an effect asks for, is made then. */
    @Provides
    @Rule({"118.12", "601.2b", "601.2h"})
    @IntoMap(value = CostHandler.class, key = "Either")
    static CostHandler either() {
        return CostHandler.of(
                CostComponent.Either.class, (component, payment) -> payment.pay(payment.chooseOneOf(component)));
    }

    /** A cost for each of something is that cost as many times as there are such things when it is paid. */
    @Provides
    @Rule({"118.1", "608.2h"})
    @IntoMap(value = CostHandler.class, key = "ForEach")
    static CostHandler forEach() {
        return CostHandler.of(
                CostComponent.ForEach.class,
                (component, payment) -> payment.pay(new Cost(List.of(times(component, payment.context())))));
    }

    /** Returns one cost that is a cost as many times as something is counted. Only mana and life are implemented. */
    @Rule({"118.1", "608.2h"})
    static CostComponent times(CostComponent.ForEach component, Context context) {
        var count = Math.max(0, context.queries().count(component.count(), context));
        return switch (component.cost()) {
            case CostComponent.Mana mana ->
                new CostComponent.Mana(
                        new ManaCost(Stream.generate(() -> mana.cost().symbols())
                                .limit(count)
                                .flatMap(List::stream)
                                .toList()));
            case CostComponent.PayLife life ->
                new CostComponent.PayLife(Amount.of(count * context.queries().count(life.amount(), context)));
            default -> throw new UnsupportedElementException(component);
        };
    }

    /** Returns whether the player has what a component asks for. Mana can still be produced, so it is possible. */
    @Rule("118.3")
    static boolean isPossible(CostComponent component, Payment payment) {
        return switch (component) {
            case CostComponent.Mana _ -> true;
            case CostComponent.PayLife life ->
                canPay(
                        life(life, payment),
                        payment.state().player(payment.player()).life());
            case CostComponent.Sacrifice(var objects) -> hasEnough(objects, component, payment);
            case CostComponent.Discard(var objects) -> hasEnough(objects, component, payment);
            case CostComponent.Tap(var objects) -> hasEnough(objects, component, payment);
            case CostComponent.RemoveCounters remove -> hasEnough(remove.objects(), component, payment);
            case CostComponent.Either either ->
                either.costs().stream()
                        .anyMatch(cost -> cost.components().stream().allMatch(part -> isPossible(part, payment)));
            case CostComponent.ForEach each -> isPossible(times(each, payment.context()), payment);
            case CostComponent.Exile exile -> hasCardsToExile(exile, payment);
        };
    }

    private static boolean hasEnough(Selection.OfObjects objects, CostComponent component, Payment payment) {
        return candidates(component, payment).size() >= Quantities.minimum(quantity(objects), payment.context());
    }

    private static void give(
            Question question,
            Selection.OfObjects objects,
            CostComponent component,
            Payment payment,
            Function<ObjectView, Action> action) {
        payment.give(question, quantity(objects), candidates(component, payment), action);
    }

    private static Quantity quantity(Selection.OfObjects objects) {
        return switch (objects) {
            case Selection.This _ -> Amount.of(1);
            case Selection.Chosen chosen -> chosen.quantity();
            default -> throw new UnsupportedElementException(objects);
        };
    }

    /** Returns the objects that the player can give for a component. */
    private static List<ObjectView> candidates(CostComponent component, Payment payment) {
        var player = payment.player();
        return switch (component) {
            case CostComponent.Sacrifice(var objects) ->
                among(objects, Zone.BATTLEFIELD, payment)
                        .filter(object -> object.controller().equals(player))
                        .toList();
            case CostComponent.Discard(var objects) ->
                among(objects, Zone.HAND, payment)
                        .filter(object -> object.object().owner().equals(player))
                        .toList();
            case CostComponent.Tap(var objects) ->
                among(objects, Zone.BATTLEFIELD, payment)
                        .filter(object -> object.controller().equals(player)
                                && !object.object().status().tapped())
                        .toList();
            case CostComponent.RemoveCounters remove ->
                among(remove.objects(), Zone.BATTLEFIELD, payment)
                        .filter(object -> hasCounters(remove, object, payment))
                        .toList();
            case CostComponent.Mana _,
                    CostComponent.PayLife _,
                    CostComponent.Either _,
                    CostComponent.ForEach _,
                    CostComponent.Exile _ ->
                throw new IllegalArgumentException(component + " does not ask for objects");
        };
    }

    private static Stream<ObjectView> among(Selection.OfObjects objects, Zone zone, Payment payment) {
        var context = payment.context();
        var described = objects instanceof Selection.Chosen chosen
                ? chosen.objects()
                : new Objects(zone, ObjectFilter.among(objects));
        return context.queries().members(described, context).stream();
    }

    private static int life(CostComponent.PayLife component, Payment payment) {
        var context = payment.context();
        return context.queries().count(component.amount(), context);
    }

    @Rule({"118.3b", "119.4b"})
    private static boolean canPay(int amount, int life) {
        return amount <= 0 || life >= amount;
    }
}
