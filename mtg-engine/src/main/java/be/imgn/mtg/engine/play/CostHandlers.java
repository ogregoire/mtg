package be.imgn.mtg.engine.play;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;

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
    @Rule({"107.5", "118.3"})
    @IntoMap(value = CostHandler.class, key = "TapThis")
    static CostHandler tapThis() {
        return CostHandler.of(CostComponent.TapThis.class, (_, payment) -> {
            var source = payment.context().frame().source();
            if (payment.state()
                    .object(source)
                    .filter(object -> object.isPermanent() && !object.status().tapped())
                    .isEmpty()) {
                throw new IllegalActionException(source + " cannot be tapped to pay a cost");
            }
            payment.perform(List.of(new Action.Tap(source)));
        });
    }

    @Provides
    @Rule({"118.3b", "119.4", "119.4b"})
    @IntoMap(value = CostHandler.class, key = "PayLife")
    static CostHandler payLife() {
        return CostHandler.of(CostComponent.PayLife.class, (component, payment) -> {
            var context = payment.context();
            var amount = context.queries().count(component.amount(), context);
            var life = payment.state().player(payment.player()).life();
            if (amount > 0 && life < amount) {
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
            var context = payment.context();
            var permanents = context.queries().all(new Objects(Zone.BATTLEFIELD, component.permanents()), context);
            payment.give(
                    Question.SACRIFICE,
                    component.quantity(),
                    permanents.stream()
                            .filter(object -> object.controller().equals(payment.player()))
                            .toList(),
                    EffectHandlers::toGraveyard);
        });
    }

    @Provides
    @Rule("701.9a")
    @IntoMap(value = CostHandler.class, key = "Discard")
    static CostHandler discard() {
        return CostHandler.of(CostComponent.Discard.class, (component, payment) -> {
            var context = payment.context();
            var cards = context.queries().all(new Objects(Zone.HAND, component.cards()), context);
            payment.give(
                    Question.DISCARD,
                    component.quantity(),
                    cards.stream()
                            .filter(object -> object.object().owner().equals(payment.player()))
                            .toList(),
                    object -> new Action.Discard(object.id()));
        });
    }

    @Provides
    @Rule("701.26a")
    @IntoMap(value = CostHandler.class, key = "Tap")
    static CostHandler tap() {
        return CostHandler.of(CostComponent.Tap.class, (component, payment) -> {
            var context = payment.context();
            var permanents = context.queries().all(new Objects(Zone.BATTLEFIELD, component.permanents()), context);
            payment.give(
                    Question.TAP,
                    component.quantity(),
                    permanents.stream()
                            .filter(object -> object.controller().equals(payment.player())
                                    && !object.object().status().tapped())
                            .toList(),
                    object -> new Action.Tap(object.id()));
        });
    }
}
