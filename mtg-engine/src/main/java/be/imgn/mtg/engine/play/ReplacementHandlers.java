package be.imgn.mtg.engine.play;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.UnaryOperator;

/** What each replacement and prevention effect does. */
final class ReplacementHandlers {
    private ReplacementHandlers() {}

    @Provides
    @Rule({"614.1d", "614.12"})
    @IntoMap(value = ReplacementHandler.class, key = "EnterTapped")
    static ReplacementHandler enterTapped() {
        return ReplacementHandler.of(Replacement.EnterTapped.class, (replacement, proposal) -> {
            var move = entering(proposal.action());
            return ReplacementHandler.Result.of(move.apply(Entry::asTapped), 1);
        });
    }

    @Provides
    @Rule({"614.1c", "614.12"})
    @IntoMap(value = ReplacementHandler.class, key = "EnterWithCounters")
    static ReplacementHandler enterWithCounters() {
        return ReplacementHandler.of(Replacement.EnterWithCounters.class, (replacement, proposal) -> {
            var count = Math.max(0, count(replacement.amount(), proposal));
            var move = entering(proposal.action());
            return ReplacementHandler.Result.of(move.apply(entry -> entry.with(replacement.kind(), count)), 1);
        });
    }

    @Provides
    @Rule("614.1a")
    @IntoMap(value = ReplacementHandler.class, key = "MoveTo")
    static ReplacementHandler moveTo() {
        return ReplacementHandler.of(Replacement.MoveTo.class, (replacement, proposal) -> switch (proposal.action()) {
            case Action.Move move ->
                ReplacementHandler.Result.of(
                        new Action.Move(
                                move.object(),
                                replacement.zone(),
                                Entry.under(move.entry().controller())),
                        1);
            default -> throw new UnsupportedElementException(replacement);
        });
    }

    @Provides
    @Rule("615.1a")
    @IntoMap(value = ReplacementHandler.class, key = "PreventDamage")
    static ReplacementHandler preventDamage() {
        return ReplacementHandler.of(
                Replacement.PreventDamage.class, (replacement, proposal) -> switch (proposal.action()) {
                    case Action.Damage _ -> ReplacementHandler.Result.nothing(1);
                    default -> throw new UnsupportedElementException(replacement);
                });
    }

    @Provides
    @Rule("615.7")
    @IntoMap(value = ReplacementHandler.class, key = "PreventNextDamage")
    static ReplacementHandler preventNextDamage() {
        return ReplacementHandler.of(
                Replacement.PreventNextDamage.class, (replacement, proposal) -> switch (proposal.action()) {
                    case Action.Damage damage -> {
                        var prevented = Math.min(damage.amount(), proposal.remaining());
                        yield ReplacementHandler.Result.of(
                                new Action.Damage(
                                        damage.source(),
                                        damage.recipient(),
                                        damage.amount() - prevented,
                                        damage.combat()),
                                prevented);
                    }
                    default -> throw new UnsupportedElementException(replacement);
                });
    }

    @Provides
    @Rule({"614.8", "701.19a", "701.19b"})
    @IntoMap(value = ReplacementHandler.class, key = "Regenerate")
    static ReplacementHandler regenerate() {
        return ReplacementHandler.of(
                Replacement.Regenerate.class, (replacement, proposal) -> switch (proposal.action()) {
                    case Action.Destroy destroy ->
                        ReplacementHandler.Result.of(new Action.Regenerate(destroy.permanent()), 1);
                    default -> throw new UnsupportedElementException(replacement);
                });
    }

    private static int count(Amount amount, ReplacementHandler.Proposal proposal) {
        return proposal.context().queries().count(amount, proposal.context());
    }

    /** Returns a function that changes how something enters the battlefield. */
    private static Function<UnaryOperator<Entry>, Action> entering(Action action) {
        return switch (action) {
            case Action.Move move -> change -> new Action.Move(move.object(), move.to(), change.apply(move.entry()));
            case Action.Create create -> change -> new Action.Create(create.token(), change.apply(create.entry()));
            default -> throw new IllegalArgumentException("nothing enters the battlefield: " + action);
        };
    }

    @Provides
    @Rule("615.10")
    @IntoMap(value = ReplacementHandler.class, key = "PreventSomeDamage")
    static ReplacementHandler preventSomeDamage() {
        return ReplacementHandler.of(
                Replacement.PreventSomeDamage.class,
                (replacement, proposal) -> dealing(
                        replacement, proposal, amount -> Math.max(0, amount - count(replacement.amount(), proposal))));
    }

    @Provides
    @Rule("701.10g")
    @IntoMap(value = ReplacementHandler.class, key = "MultiplyDamage")
    static ReplacementHandler multiplyDamage() {
        return ReplacementHandler.of(
                Replacement.MultiplyDamage.class,
                (replacement, proposal) ->
                        dealing(replacement, proposal, amount -> amount * count(replacement.factor(), proposal)));
    }

    private static ReplacementHandler.Result dealing(
            Replacement replacement, ReplacementHandler.Proposal proposal, IntUnaryOperator change) {
        if (!(proposal.action() instanceof Action.Damage damage)) {
            throw new UnsupportedElementException(replacement);
        }
        return ReplacementHandler.Result.of(
                new Action.Damage(
                        damage.source(), damage.recipient(), change.applyAsInt(damage.amount()), damage.combat()),
                1);
    }

    /** Only a choice of a value by the player under whose control the permanent enters is implemented. */
    @Provides
    @Rule({"607.2d", "614.1c", "614.12a"})
    @IntoMap(value = ReplacementHandler.class, key = "DoAlso")
    static ReplacementHandler doAlso() {
        return ReplacementHandler.of(Replacement.DoAlso.class, (replacement, proposal) -> {
            UnaryOperator<Entry> change = UnaryOperator.identity();
            for (var effect : replacement.effects()) {
                if (!(effect instanceof Effect.ChooseValue choice && choice.player() instanceof Selection.You)) {
                    throw new UnsupportedElementException(replacement);
                }
                var before = change;
                change = entry -> {
                    var chosen = before.apply(entry);
                    var announcement = chosen.announcement();
                    return chosen.announced(announcement.with(EffectHandlers.chosen(
                            choice, chosen.controller(), proposal.asker(), announcement.memory())));
                };
            }
            return ReplacementHandler.Result.of(entering(proposal.action()).apply(change), 1);
        });
    }

    /** Damage that can't be dealt to the new recipient is dealt as usual, and does not use up the effect. */
    @Provides
    @Rule("614.9")
    @IntoMap(value = ReplacementHandler.class, key = "RedirectDamage")
    static ReplacementHandler redirectDamage() {
        return ReplacementHandler.of(Replacement.RedirectDamage.class, (replacement, proposal) -> {
            if (!(proposal.action() instanceof Action.Damage damage)) {
                throw new UnsupportedElementException(replacement);
            }
            var context = proposal.context();
            return context.queries().objects(replacement.recipient(), context).stream()
                    .filter(object -> context.board()
                            .current(object.id())
                            .filter(current -> current.object().isPermanent()
                                    && current.characteristics().is(CardType.CREATURE))
                            .isPresent())
                    .findFirst()
                    .map(recipient -> ReplacementHandler.Result.of(
                            new Action.Damage(damage.source(), recipient.id(), damage.amount(), damage.combat()), 1))
                    .orElseGet(() -> ReplacementHandler.Result.of(damage, 0));
        });
    }

    /** A life total that is already lower does not change. */
    @Provides
    @Rule("614.1a")
    @IntoMap(value = ReplacementHandler.class, key = "LowerLifeTo")
    static ReplacementHandler lowerLifeTo() {
        return ReplacementHandler.of(Replacement.LowerLifeTo.class, (replacement, proposal) -> {
            if (!(proposal.action() instanceof Action.LoseLife loss)) {
                throw new UnsupportedElementException(replacement);
            }
            var life = proposal.context().board().state().player(loss.player()).life() - loss.earlier();
            var amount = Math.max(0, life - count(replacement.total(), proposal));
            return ReplacementHandler.Result.of(
                    new Action.LoseLife(loss.player(), amount, loss.fromDamage(), loss.earlier()), 1);
        });
    }

    @Provides
    @Rule({"614.1a", "614.6"})
    @IntoMap(value = ReplacementHandler.class, key = "DoInstead")
    static ReplacementHandler doInstead() {
        return ReplacementHandler.of(Replacement.DoInstead.class, (replacement, proposal) -> {
            if (!(proposal.action() instanceof Action.Draw draw)) {
                throw new UnsupportedElementException(replacement);
            }
            var frame = proposal.context().frame().during(new GameEvent.CardDraw(draw.player()));
            return ReplacementHandler.Result.of(
                    new Action.Instead(draw.player(), replacement.effects(), frame, Set.of()), 1);
        });
    }
}
