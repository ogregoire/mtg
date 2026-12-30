package be.imgn.mtg.engine.play;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;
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
            var options = ManaPayments.options(
                    component.cost(), payment.context().frame().x(), pool);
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
        return CostHandler.of(CostComponent.Sacrifice.class, (component, payment) -> {
            payment.give(
                    Question.SACRIFICE,
                    component.quantity(),
                    candidates(component, payment),
                    EffectHandlers::toGraveyard);
        });
    }

    @Provides
    @Rule("701.9a")
    @IntoMap(value = CostHandler.class, key = "Discard")
    static CostHandler discard() {
        return CostHandler.of(CostComponent.Discard.class, (component, payment) -> {
            payment.give(
                    Question.DISCARD,
                    component.quantity(),
                    candidates(component, payment),
                    object -> new Action.Discard(object.id()));
        });
    }

    @Provides
    @Rule({"107.5", "118.3", "701.26a"})
    @IntoMap(value = CostHandler.class, key = "Tap")
    static CostHandler tap() {
        return CostHandler.of(CostComponent.Tap.class, (component, payment) -> {
            switch (component.objects()) {
                case Selection.This _ -> {
                    var source = payment.context().frame().source();
                    if (!isUntapped(payment)) {
                        throw new IllegalActionException(source + " cannot be tapped to pay a cost");
                    }
                    payment.perform(List.of(new Action.Tap(source)));
                }
                case Selection.Chosen chosen ->
                    payment.give(
                            Question.TAP,
                            chosen.quantity(),
                            candidates(component, payment),
                            object -> new Action.Tap(object.id()));
                default -> throw new UnsupportedElementException(component);
            }
        });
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
            case CostComponent.Sacrifice sacrifice -> hasEnough(sacrifice.quantity(), component, payment);
            case CostComponent.Discard discard -> hasEnough(discard.quantity(), component, payment);
            case CostComponent.Tap(var objects) ->
                switch (objects) {
                    case Selection.This _ -> isUntapped(payment);
                    case Selection.Chosen chosen -> hasEnough(chosen.quantity(), component, payment);
                    default -> throw new UnsupportedElementException(component);
                };
        };
    }

    private static boolean hasEnough(Quantity quantity, CostComponent component, Payment payment) {
        return candidates(component, payment).size() >= Quantities.minimum(quantity, payment.context());
    }

    /** Returns the objects that the player can give for a component. */
    private static List<ObjectView> candidates(CostComponent component, Payment payment) {
        var player = payment.player();
        return switch (component) {
            case CostComponent.Sacrifice sacrifice ->
                among(Zone.BATTLEFIELD, sacrifice.permanents(), payment)
                        .filter(object -> object.controller().equals(player))
                        .toList();
            case CostComponent.Discard discard ->
                among(Zone.HAND, discard.cards(), payment)
                        .filter(object -> object.object().owner().equals(player))
                        .toList();
            case CostComponent.Tap(Selection.Chosen chosen) ->
                among(chosen.objects().zone(), chosen.objects().filter(), payment)
                        .filter(object -> object.controller().equals(player)
                                && !object.object().status().tapped())
                        .toList();
            default -> throw new IllegalArgumentException(component + " does not ask for objects");
        };
    }

    private static Stream<ObjectView> among(Zone zone, ObjectFilter filter, Payment payment) {
        var context = payment.context();
        return context.queries().all(new Objects(zone, filter), context).stream();
    }

    private static boolean isUntapped(Payment payment) {
        return payment.state()
                .object(payment.context().frame().source())
                .filter(object -> object.isPermanent() && !object.status().tapped())
                .isPresent();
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
