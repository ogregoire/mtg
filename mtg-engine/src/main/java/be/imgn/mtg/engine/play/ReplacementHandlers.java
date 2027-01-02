package be.imgn.mtg.engine.play;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import java.util.List;
import java.util.Optional;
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

    /** Prevents damage: all of it, a part each time, or until an amount was prevented in total. */
    @Rule({"615.1a", "615.7", "615.10"})
    static ReplacementHandler.Result prevent(Continuous.Prevent prevention, ReplacementHandler.Proposal proposal) {
        if (!(proposal.action() instanceof Action.Damage damage)) {
            throw new UnsupportedElementException(prevention);
        }
        return switch (prevention.amount()) {
            case Prevented.All _ -> ReplacementHandler.Result.nothing(1);
            case Prevented.Part part -> ReplacementHandler.Result.of(less(damage, count(part.amount(), proposal)), 1);
            case Prevented.Total _ -> {
                var prevented = Math.min(damage.amount(), proposal.remaining());
                yield ReplacementHandler.Result.of(less(damage, prevented), prevented);
            }
        };
    }

    private static Action.Damage less(Action.Damage damage, int prevented) {
        return new Action.Damage(
                damage.source(), damage.recipient(), Math.max(0, damage.amount() - prevented), damage.combat());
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

    /**
     * The player decides before the permanent enters. Without the player's consent, the event is not changed. A player
     * who could not do it, because there is nothing to copy, is not asked.
     */
    @Provides
    @Rule({"614.1c", "614.12a", "608.2d"})
    @IntoMap(value = ReplacementHandler.class, key = "May")
    static ReplacementHandler may() {
        return ReplacementHandler.of(Replacement.May.class, (replacement, proposal) -> {
            var context = proposal.context();
            var players = context.queries().players(replacement.player(), context);
            if (players.size() != 1) {
                throw new UnsupportedElementException(replacement);
            }
            return isPossible(replacement.replacement(), proposal)
                            && proposal.asker().confirm(players.getFirst(), Question.MAY)
                    ? proposal.replace(replacement.replacement())
                    : ReplacementHandler.Result.of(proposal.action(), 1);
        });
    }

    /** A player can't choose to have a permanent enter as a copy when there is nothing that it could copy. */
    @Rule("608.2d")
    private static boolean isPossible(Replacement replacement, ReplacementHandler.Proposal proposal) {
        return !(replacement instanceof Replacement.EnterAsCopy copy
                && copy.original() instanceof Selection.Chosen chosen
                && originals(chosen, proposal).isEmpty());
    }

    /** Returns what a permanent that is entering can copy: the objects that are there without it. */
    @Rule("707.5")
    private static List<ObjectView> originals(Selection.Chosen chosen, ReplacementHandler.Proposal proposal) {
        var context = proposal.context();
        var entering = context.frame().source();
        return context.queries().members(chosen.objects(), context).stream()
                .filter(object -> !object.id().equals(entering))
                .toList();
    }

    /**
     * The controller of the permanent chooses what it copies before it enters, among the objects that are there without
     * it. With nothing to copy, it enters as itself. Only an object that the player chooses then is implemented.
     */
    @Provides
    @Rule({"614.12a", "707.2", "707.5"})
    @IntoMap(value = ReplacementHandler.class, key = "EnterAsCopy")
    static ReplacementHandler enterAsCopy() {
        return ReplacementHandler.of(Replacement.EnterAsCopy.class, (replacement, proposal) -> {
            if (!(replacement.original() instanceof Selection.Chosen chosen
                    && chosen.quantity().equals(Amount.of(1)))) {
                throw new UnsupportedElementException(replacement);
            }
            var context = proposal.context();
            var choosers = context.queries().players(chosen.chooser(), context);
            if (choosers.size() != 1) {
                throw new UnsupportedElementException(replacement);
            }
            var originals = originals(chosen, proposal);
            if (originals.isEmpty()) {
                return ReplacementHandler.Result.of(proposal.action(), 1);
            }
            var original = proposal.asker().chooseOne(choosers.getFirst(), Question.OBJECTS, originals);
            var move = entering(proposal.action());
            return ReplacementHandler.Result.of(move.apply(entry -> entry.asCopy(original.copiable())), 1);
        });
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
    @Rule({"614.1a", "614.6", "705.3"})
    @IntoMap(value = ReplacementHandler.class, key = "DoInstead")
    static ReplacementHandler doInstead() {
        return ReplacementHandler.of(Replacement.DoInstead.class, (replacement, proposal) -> {
            var frame = proposal.context().frame();
            return switch (proposal.action()) {
                case Action.Draw draw ->
                    ReplacementHandler.Result.of(
                            new Action.Instead(
                                    draw.player(),
                                    replacement.effects(),
                                    frame.during(new GameEvent.CardDraw(draw.player())),
                                    Set.of()),
                            1);
                case Action.Flip flip -> {
                    var flipping = frame.during(new GameEvent.CoinToss(flip.player()));
                    var memory = flipping.memory().with(Memory.REPLACED_FLIP, Optional.of(flip.called()));
                    yield ReplacementHandler.Result.of(
                            new Action.Instead(flip.player(), replacement.effects(), flipping.with(memory), Set.of()),
                            1);
                }
                case Action.Move move -> {
                    var exile = exile(replacement);
                    if (!exile.objects().equals(new Selection.FromEvent(EventRole.OBJECT))) {
                        throw new UnsupportedElementException(replacement);
                    }
                    yield exiled(move.object(), move.entry().controller(), exile, proposal);
                }
                case Action.Counter counter -> {
                    var exile = exile(replacement);
                    var spell = proposal.context().board().known(counter.spell());
                    var countering = proposal.context()
                            .queries()
                            .context(proposal.context().board(), frame.during(new GameEvent.Countered(spell)));
                    if (!countering
                            .queries()
                            .objects(exile.objects(), countering)
                            .equals(List.of(spell))) {
                        throw new UnsupportedElementException(replacement);
                    }
                    yield exiled(spell.id(), spell.object().owner(), exile, proposal);
                }
                default -> throw new UnsupportedElementException(replacement);
            };
        });
    }

    /** Returns the one instruction of a replacement that exiles an object instead of putting it somewhere else. */
    @Rule({"614.1a", "701.13a"})
    private static Effect.Exile exile(Replacement.DoInstead replacement) {
        if (replacement.effects().size() == 1 && replacement.effects().getFirst() instanceof Effect.Exile exile) {
            return exile;
        }
        throw new UnsupportedElementException(replacement);
    }

    /**
     * Exiles the object of an event instead of what would happen to it. It is one event with the others that happen at
     * the same time, and the player who exiles is the one whom the card names, or else the controller of the effect.
     */
    @Rule({"406.2", "614.1a", "614.6", "701.13a"})
    private static ReplacementHandler.Result exiled(
            ObjectId object, PlayerId owner, Effect.Exile exile, ReplacementHandler.Proposal proposal) {
        var context = proposal.context();
        var named = EffectHandlers.namedExiler(exile);
        var players = named.map(by -> context.queries().players(by.player(), context))
                .orElseGet(() -> List.of(context.frame().you()));
        if (players.size() != 1) {
            throw new UnsupportedElementException(exile);
        }
        return ReplacementHandler.Result.of(
                EffectHandlers.toExile(object, owner, exile.exiling(), players.getFirst()), 1);
    }
}
