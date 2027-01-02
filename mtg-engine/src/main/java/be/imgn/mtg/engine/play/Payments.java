package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.inject.Provider;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PendingTrigger;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Lets players pay costs, and activate mana abilities for that. */
@GameScoped
final class Payments {
    private final GameState state;
    private final Table table;
    private final Queries queries;
    private final Performer performer;
    private final Asker asker;
    private final Timing timing;
    private final Provider<Resolver> resolver;
    private final Provider<Casting> casting;
    private final Handlers<CostHandler> handlers;
    private final Set<PlayerAction.Activate> activating = new LinkedHashSet<>();

    @Inject
    Payments(
            Table table,
            Performer performer,
            Asker asker,
            Timing timing,
            Provider<Resolver> resolver,
            Provider<Casting> casting,
            Map<String, CostHandler> handlers) {
        this.state = table.state();
        this.table = table;
        this.queries = table.queries();
        this.performer = performer;
        this.asker = asker;
        this.casting = casting;
        this.timing = timing;
        this.resolver = resolver;
        this.handlers = new Handlers<>(handlers);
    }

    /**
     * Pays a cost completely.
     *
     * @return the objects that this moved to a public zone, with the objects that they became
     */
    @Rule({"601.2g", "601.2h"})
    Paid pay(PlayerId player, List<CostComponent> components, Frame frame) {
        return pay(player, components, frame, Set.of());
    }

    private Paid pay(PlayerId player, List<CostComponent> parts, Frame frame, Set<ManaType> asAnyColor) {
        var components = together(parts);
        var ordered = components;
        if (components.size() > 1) {
            ordered = asker.order(player, Question.COST_ORDER, components);
        }
        if (hasMana(components)) {
            offerManaAbilities(player);
        }
        var payment = payment(player, frame);
        payment.spendAsAnyColor(asAnyColor);
        for (var component : ordered) {
            handlers.of(component).pay(component, payment);
        }
        return payment.paid();
    }

    /**
     * Pays the activation cost of an ability completely. An effect can let the player spend mana on it as though it
     * were mana of any color.
     *
     * @return the objects that this moved to a public zone, with the objects that they became
     */
    @Rule({"602.1a", "602.2b", "609.4b"})
    Paid payToActivate(PlayerId player, List<CostComponent> components, Frame frame) {
        var board = table.current();
        return pay(
                player,
                components,
                frame,
                table.rules().spendableAsAnyColor(board, player, board.known(frame.source())));
    }

    /**
     * Puts all the mana of a total cost together, where its first mana stands. The mana of several costs is one
     * payment: paid one after the other, the first could take the mana that only the second can use.
     */
    @Rule({"118.3", "508.1h", "509.1d", "601.2f", "601.2h"})
    static List<CostComponent> together(List<CostComponent> components) {
        if (components.stream().filter(CostComponent.Mana.class::isInstance).count() < 2) {
            return components;
        }
        var symbols = components.stream()
                .flatMap(component ->
                        component instanceof CostComponent.Mana mana ? mana.cost().symbols().stream() : Stream.empty())
                .toList();
        var total = new ArrayList<CostComponent>();
        var isMerged = false;
        for (var component : components) {
            if (!(component instanceof CostComponent.Mana)) {
                total.add(component);
            } else if (!isMerged) {
                total.add(new CostComponent.Mana(new ManaCost(symbols)));
                isMerged = true;
            }
        }
        return total;
    }

    private Payment payment(PlayerId player, Frame frame) {
        return new Payment(player, frame, table, queries, performer, asker, handlers);
    }

    /** Returns whether a cost can include mana, so that the player gets a chance to activate mana abilities. */
    @Rule("601.2g")
    private static boolean hasMana(List<CostComponent> components) {
        return components.stream()
                .anyMatch(component -> component instanceof CostComponent.Mana
                        || (component instanceof CostComponent.ForEach each && hasMana(List.of(each.cost())))
                        || (component instanceof CostComponent.Either either
                                && either.costs().stream().anyMatch(cost -> hasMana(cost.components()))));
    }

    /**
     * Lets a player choose, for each choice between costs, the one to pay, as the spell or ability is announced.
     *
     * @return the cost without choices
     */
    @Rule({"601.2b", "602.2b"})
    List<CostComponent> announce(PlayerId player, List<CostComponent> components, Frame frame) {
        var payment = payment(player, frame);
        return components.stream()
                .flatMap(component -> component instanceof CostComponent.Either either
                        ? announce(player, payment.chooseOneOf(either).components(), frame).stream()
                        : Stream.of(component))
                .toList();
    }

    /**
     * Returns whether a cost includes a component whichever way the player chooses to pay it.
     *
     * @param components the cost
     * @param wanted the component
     */
    @Rule("601.2b")
    static boolean requires(List<CostComponent> components, CostComponent wanted) {
        return components.stream()
                .anyMatch(component -> component.equals(wanted)
                        || (component instanceof CostComponent.Either either
                                && !either.costs().isEmpty()
                                && either.costs().stream().allMatch(cost -> requires(cost.components(), wanted))));
    }

    @Rule({"605.3a", "605.3c"})
    private void offerManaAbilities(PlayerId player) {
        while (true) {
            var available = timing.activations(player).stream()
                    .filter(action -> Timing.isManaAbility(action.ability()) && !activating.contains(action))
                    .toList();
            var chosen = asker.choose(player, Question.MANA_ABILITY, 0, 1, available);
            if (chosen.isEmpty()) {
                return;
            }
            activateMana(player, chosen.getFirst());
        }
    }

    /** Returns what casts the spells that are paid for here, also while a spell or ability resolves. */
    @Rule("608.2g")
    Casting casting() {
        return casting.get();
    }

    /** Activates a mana ability, which resolves immediately. */
    @Rule({"605.3b", "605.3c"})
    void activateMana(PlayerId player, PlayerAction.Activate action) {
        if (hasX(action.ability().cost().components())) {
            throw new UnsupportedElementException(action.ability());
        }
        activating.add(action);
        var shown = state.showings();
        try {
            var source = table.current().known(action.object());
            if (source.object().zone() == Zone.HAND) {
                performer.reveal(List.of(source), Optional.empty());
            }
            var frame = Frame.of(source).by(player);
            var paid = payToActivate(player, action.ability().cost().components(), frame);
            state.activated(action);
            if (action.ability().instructions() instanceof Instructions.Plain plain) {
                var memory = frame.memory().with(Memory.SACRIFICED, paid.sacrificed());
                var before = mana();
                resolver.get().follow(plain.effects(), frame.with(memory), paid.moved());
                var produced = produced(before, mana());
                if (Timing.taps(action.ability()) && !produced.isEmpty()) {
                    tappedForMana(player, action.object(), produced);
                }
            }
        } finally {
            activating.remove(action);
            state.keepShowing(shown);
        }
    }

    private List<Map<ManaType, Integer>> mana() {
        return state.players().stream()
                .map(player -> state.player(player).mana())
                .toList();
    }

    /** Returns the types of mana of which a mana pool has more than before. */
    @Rule("106.12a")
    private static Set<ManaType> produced(List<Map<ManaType, Integer>> before, List<Map<ManaType, Integer>> after) {
        var types = EnumSet.noneOf(ManaType.class);
        for (var i = 0; i < after.size(); i++) {
            var had = before.get(i);
            after.get(i).forEach((type, amount) -> {
                if (amount > had.getOrDefault(type, 0)) {
                    types.add(type);
                }
            });
        }
        return types;
    }

    /** Announces that a permanent was tapped for mana, and resolves the mana abilities that this triggers. */
    @Rule({"106.12a", "605.4a"})
    private void tappedForMana(PlayerId player, ObjectId permanent, Set<ManaType> produced) {
        performer.announce(List.of(new GameEvent.TappedForMana(table.current().known(permanent), player, produced)));
        var mana = new ArrayList<PendingTrigger>();
        for (var trigger : state.takePending()) {
            if (Timing.isManaAbility(trigger.ability())) {
                mana.add(trigger);
            } else {
                state.trigger(trigger);
            }
        }
        for (var trigger : mana) {
            var context = queries.context(table.current(), trigger.frame());
            if (trigger.ability().instructions() instanceof Instructions.Plain plain
                    && queries.holds(trigger.ability().condition(), context)) {
                resolver.get().follow(plain.effects(), trigger.frame(), Map.of());
            }
        }
    }

    /** Returns whether a player must choose the value of X. */
    @Rule("107.3a")
    static boolean hasX(List<CostComponent> components) {
        return components.stream().anyMatch(component -> switch (component) {
            case CostComponent.Mana mana -> mana.cost().symbols().stream().anyMatch(ManaSymbol.Special.X::equals);
            case CostComponent.PayLife life -> life.amount() instanceof Amount.X;
            case CostComponent.Sacrifice(var objects) -> hasX(objects);
            case CostComponent.Discard(var objects) -> hasX(objects);
            case CostComponent.Tap(var objects) -> hasX(objects);
            case CostComponent.RemoveCounters remove -> hasX(remove.objects()) || remove.amount() instanceof Amount.X;
            case CostComponent.Either either -> either.costs().stream().anyMatch(cost -> hasX(cost.components()));
            case CostComponent.ForEach each -> each.count() instanceof Amount.X || hasX(List.of(each.cost()));
            case CostComponent.Exile(var objects) -> hasX(objects);
        });
    }

    private static boolean hasX(Selection.OfObjects objects) {
        return (objects instanceof Selection.Chosen chosen && chosen.quantity() instanceof Amount.X)
                || (objects instanceof Selection.Top top && top.amount() instanceof Amount.X);
    }

    /** Mana is always possible, because the player may still activate mana abilities. */
    @Rule({"118.3", "608.2d"})
    private boolean isPossible(PlayerId player, Cost cost, Frame frame) {
        var payment = payment(player, frame);
        return cost.components().stream().allMatch(component -> CostHandlers.isPossible(component, payment));
    }

    /**
     * Lets a player decide whether to pay a cost while something resolves. A player who lacks what the cost asks for
     * besides mana is not asked. A player who says yes may still activate mana abilities, and must then pay: saying yes
     * without producing the mana is an illegal action, which is refused.
     *
     * @throws IllegalActionException if the player said yes and cannot pay
     */
    @Rule({"118.3", "118.3c", "118.12a", "605.3a", "608.2d", "800.4f"})
    Optional<Paid> offer(PlayerId player, Cost cost, Frame frame) {
        if (!state.players().contains(player)
                || !isPossible(player, cost, frame)
                || !asker.confirm(player, Question.PAY)) {
            return Optional.empty();
        }
        return Optional.of(pay(player, cost.components(), withX(player, cost, frame)));
    }

    /**
     * Returns the frame with a value of X for a cost that has an X, when none was chosen yet: the controller of the
     * spell or ability chooses it as the cost is paid. An X that another player would choose is not implemented.
     */
    @Rule({"107.3a", "107.3f", "107.3m"})
    private Frame withX(PlayerId player, Cost cost, Frame frame) {
        if (!hasX(cost.components()) || frame.memory().get(Memory.X_CHOSEN)) {
            return frame;
        }
        if (!player.equals(frame.you())) {
            throw new UnsupportedElementException(cost);
        }
        return frame.withX(asker.number(player, Question.X));
    }

    /**
     * Makes a player pay a cost while something resolves, if the player has what it asks for. Mana that must be paid is
     * not implemented: a player is never forced to activate mana abilities.
     *
     * @return what was paid, or empty if the player can't pay
     */
    @Rule({"118.3", "118.3c", "118.12"})
    Optional<Paid> demand(PlayerId player, Cost cost, Frame frame) {
        if (hasMana(cost.components()) || hasX(cost.components())) {
            throw new UnsupportedElementException(cost);
        }
        if (!state.players().contains(player) || !isPossible(player, cost, frame)) {
            return Optional.empty();
        }
        return Optional.of(pay(player, cost.components(), frame));
    }
}
