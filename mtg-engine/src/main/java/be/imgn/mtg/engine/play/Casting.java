package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Announcement;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PendingTrigger;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Lets players play lands, cast spells, activate abilities, and put triggered abilities on the stack. */
@GameScoped
final class Casting {
    private final GameState state;
    private final Table table;
    private final Queries queries;
    private final RuleEffects rules;
    private final Performer performer;
    private final Asker asker;
    private final Announcer announcer;
    private final Payments payments;
    private final Timing timing;

    @Inject
    Casting(Table table, Performer performer, Asker asker, Announcer announcer, Payments payments, Timing timing) {
        this.state = table.state();
        this.table = table;
        this.queries = table.queries();
        this.rules = table.rules();
        this.performer = performer;
        this.asker = asker;
        this.announcer = announcer;
        this.payments = payments;
        this.timing = timing;
    }

    /** Returns the lands that a player with priority can play now. */
    @Rule({"116.2a", "305.1", "305.2", "305.2b", "305.3"})
    List<PlayerAction.PlayLand> lands(PlayerId player) {
        return timing.isSorceryTime(player) && state.player(player).landsPlayed() < landPlays(player)
                ? hand(player)
                        .filter(card -> card.characteristics().is(CardType.LAND))
                        .map(card -> new PlayerAction.PlayLand(card.id()))
                        .toList()
                : List.of();
    }

    private Stream<ObjectView> hand(PlayerId player) {
        return state.zone(Zone.HAND, player).stream().map(table.current()::known);
    }

    @Rule("305.2")
    private int landPlays(PlayerId player) {
        var board = table.current();
        return 1
                + rules.all(board).stream()
                        .mapToInt(rule -> {
                            var context = queries.context(board, rule.frame());
                            return rule.effect() instanceof Continuous.AdditionalLandPlays more
                                            && queries.players(more.players(), context)
                                                    .contains(player)
                                    ? queries.count(more.amount(), context)
                                    : 0;
                        })
                        .sum();
    }

    @Rule({"116.2a", "305.1", "305.4"})
    void playLand(PlayerId player, PlayerAction.PlayLand action) {
        require(lands(player).contains(action), player, action);
        performer.perform(new Action.Move(action.card(), Zone.BATTLEFIELD, Entry.under(player)));
        state.updatePlayer(player, playing -> playing.withLandsPlayed(playing.landsPlayed() + 1));
    }

    /**
     * Returns the cards that a player with priority can cast now, as far as it does not depend on costs and targets.
     */
    @Rule({"117.1a", "205.4e", "304.1", "305.9", "601.3", "702.8a"})
    List<PlayerAction.Cast> spells(PlayerId player) {
        return hand(player)
                .filter(card -> !card.characteristics().is(CardType.LAND))
                .filter(card -> card.characteristics().is(CardType.INSTANT)
                        || card.characteristics().has(KeywordAbility.Simple.FLASH)
                        || timing.isSorceryTime(player))
                .filter(card -> !isLegendarySpell(card) || controlsLegend(player))
                .map(card -> new PlayerAction.Cast(card.id()))
                .toList();
    }

    private static boolean isLegendarySpell(ObjectView card) {
        return card.characteristics().types().supertypes().contains(Supertype.LEGENDARY)
                && (card.characteristics().is(CardType.INSTANT)
                        || card.characteristics().is(CardType.SORCERY));
    }

    @Rule("205.4e")
    private boolean controlsLegend(PlayerId player) {
        return table.current().objects().stream()
                .anyMatch(object -> object.object().isPermanent()
                        && object.controller().equals(player)
                        && object.characteristics().types().supertypes().contains(Supertype.LEGENDARY)
                        && (object.characteristics().is(CardType.CREATURE)
                                || object.characteristics().is(CardType.PLANESWALKER)));
    }

    @Rule({"118.6", "601.2", "601.2a", "601.2f", "601.2i"})
    void cast(PlayerId player, PlayerAction.Cast action) {
        require(spells(player).contains(action), player, action);
        performer.perform(new Action.Move(action.card(), Zone.STACK, Entry.under(player)));
        var spell = state.zone(Zone.STACK).getLast();
        if (!(table.current().known(spell).characteristics().cost() instanceof PrintedCost.Mana mana)) {
            throw new IllegalActionException(action + " has a cost that cannot be paid");
        }
        propose(spell, List.of(new CostComponent.Mana(mana.cost())));
        announceTargets(spell);
        performer.announce(List.of(new GameEvent.SpellCast(table.current().known(spell))));
    }

    @Rule({"602.2", "602.2a", "602.2b"})
    void activate(PlayerId player, PlayerAction.Activate action) {
        if (!timing.activations(player).contains(action)) {
            throw new IllegalActionException("%s cannot activate this ability: %s"
                    .formatted(player, timing.obstacle(table.current().known(action.object()), action.ability())));
        }
        var ability = action.ability();
        if (Timing.isManaAbility(ability)) {
            payments.activateMana(player, action);
            return;
        }
        var nature =
                new Nature.StackAbility(action.object(), new Condition.Always(), ability.instructions(), List.of());
        var onStack = state.create(nature, player, player, Zone.STACK).id();
        var frame = Frame.of(table.current().known(action.object())).by(player);
        update(onStack, _ -> Announcement.of(frame));
        var source = table.current().known(action.object());
        if (source.object().zone() == Zone.HAND) {
            performer.reveal(List.of(source), Optional.of(onStack));
        }
        propose(onStack, ability.cost().components());
        announceTargets(onStack);
        state.activated(action);
    }

    /** Makes the choices for a spell or activated ability, and pays its cost. */
    @Rule({"601.2b", "601.2c", "601.2f", "601.2g", "601.2h"})
    private void propose(ObjectId onStack, List<CostComponent> costs) {
        var player = table.current().known(onStack).controller();
        if (Payments.hasX(costs)) {
            var x = asker.number(player, Question.X);
            update(onStack, announcement -> announcement.withX(x));
        }
        var modes = announcer
                .choose(onStack)
                .orElseThrow(() -> new IllegalActionException("there are no legal targets for " + onStack));
        update(onStack, announcement -> announcement.withModes(modes));
        var frame = Announcer.frame(table.current().known(onStack), List.of(), List.of());
        var proposed = table.current().known(onStack);
        var total = proposed.object().nature() instanceof Nature.StackAbility
                ? costs
                : SpellCosts.total(proposed, costs, table);
        var paid = payments.pay(player, total, frame);
        update(
                onStack,
                announcement -> announcement
                        .withMoved(paid.moved())
                        .with(announcement.memory().with(Memory.SACRIFICED, paid.sacrificed())));
    }

    /** Announces what became a target, once for each spell or ability. */
    @Rule("115.1")
    private void announceTargets(ObjectId onStack) {
        var board = table.current();
        performer.announce(state.object(onStack).orElseThrow().announcement().modes().stream()
                .flatMap(mode -> mode.targets().stream())
                .flatMap(List::stream)
                .distinct()
                .flatMap(target -> target instanceof ObjectId object ? Stream.of(object) : Stream.empty())
                .<GameEvent>map(object -> new GameEvent.BecameTarget(board.known(object)))
                .toList());
    }

    private void update(ObjectId onStack, UnaryOperator<Announcement> change) {
        var object = state.object(onStack).orElseThrow();
        state.update(object.withAnnouncement(change.apply(object.announcement())));
    }

    private static void require(boolean allowed, PlayerId player, PlayerAction action) {
        if (!allowed) {
            throw new IllegalActionException("%s cannot do this now: %s".formatted(player, action));
        }
    }

    /**
     * Puts the abilities that triggered on the stack.
     *
     * @return whether there were any
     */
    @Rule({"603.3", "603.3b", "603.3d", "800.4d"})
    boolean putTriggers() {
        var pending = state.takePending();
        for (var player : state.playersFromActive()) {
            var own = pending.stream()
                    .filter(trigger -> trigger.frame().you().equals(player))
                    .toList();
            asker.order(player, Question.TRIGGER_ORDER, own).forEach(this::put);
        }
        return !pending.isEmpty();
    }

    @Rule({"603.3c", "603.3d"})
    private void put(PendingTrigger trigger) {
        var frame = trigger.frame();
        var ability = trigger.ability();
        var nature =
                new Nature.StackAbility(frame.source(), ability.condition(), ability.instructions(), frame.targets());
        var onStack = state.create(nature, frame.you(), frame.you(), Zone.STACK).id();
        update(onStack, _ -> Announcement.of(frame));
        var modes = announcer.choose(onStack).filter(chosen -> !chosen.isEmpty());
        if (modes.isPresent()) {
            update(onStack, announcement -> announcement.withModes(modes.get()));
            announceTargets(onStack);
        } else {
            state.remove(table.current().known(onStack));
        }
    }
}
