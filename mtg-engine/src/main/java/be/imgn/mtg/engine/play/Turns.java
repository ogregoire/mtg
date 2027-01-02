package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Turn;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Goes through the turns. */
@GameScoped
final class Turns {
    private static final int MAXIMUM_HAND = 7;
    private static final List<TurnPart> PARTS = List.of(TurnPart.values());

    private final GameState state;
    private final Table table;
    private final Performer performer;
    private final Priority priority;
    private final Combat combat;
    private final CombatDamage combatDamage;
    private final Asker asker;
    private final Map<TurnPart, Runnable> turnBasedActions;

    @Inject
    Turns(
            GameState state,
            Table table,
            Performer performer,
            Priority priority,
            Combat combat,
            CombatDamage combatDamage,
            Asker asker) {
        this.state = state;
        this.table = table;
        this.performer = performer;
        this.priority = priority;
        this.combat = combat;
        this.combatDamage = combatDamage;
        this.asker = asker;
        this.turnBasedActions = Map.of(
                TurnPart.UNTAP, this::untap,
                TurnPart.DRAW, this::draw,
                TurnPart.DECLARE_ATTACKERS, combat::declareAttackers,
                TurnPart.DECLARE_BLOCKERS, combat::declareBlockers,
                TurnPart.COMBAT_DAMAGE, combatDamage::deal,
                TurnPart.CLEANUP, this::cleanUp);
    }

    /** Ends the current step or phase, and goes on until a player gets priority or the game ends. */
    @Rule({"117.3a", "500.2", "500.3", "514.3", "514.3a"})
    void advance() {
        state.setPriority(Optional.empty());
        var turn = state.turn().part() == TurnPart.CLEANUP && state.turn().number() > 0 ? state.turn() : next();
        while (state.players().size() > 1) {
            end();
            begin(turn);
            var receives = switch (turn.part()) {
                case UNTAP -> false;
                case CLEANUP -> priority.settle();
                default -> true;
            };
            if (receives) {
                priority.give(state.turn().activePlayer());
                return;
            }
            turn = next();
        }
    }

    @Rule({"500.1", "500.11", "508.8", "510.4", "614.10a"})
    private Turn next() {
        var turn = state.turn();
        return switch (turn.part()) {
            case CLEANUP -> turn.in(TurnPart.UNTAP);
            case DECLARE_ATTACKERS -> turn.in(hadAttackers() ? TurnPart.DECLARE_BLOCKERS : TurnPart.END_OF_COMBAT);
            case COMBAT_DAMAGE -> turn.in(combatDamage.hasSecondStep() ? turn.part() : TurnPart.END_OF_COMBAT);
            default -> {
                var part = PARTS.get(PARTS.indexOf(turn.part()) + 1);
                while (part.phase() == turn.part().phase() && state.skips(turn.activePlayer(), part, false)) {
                    part = PARTS.get(PARTS.indexOf(part) + 1);
                }
                yield part.phase() == turn.part().phase() ? turn.in(part) : nextPhase(turn);
            }
        };
    }

    /** Returns whether a creature attacked in this combat, even if it left combat since then. */
    @Rule("508.8")
    private boolean hadAttackers() {
        var attacked = false;
        for (var event : state.historyOf(Period.THIS_TURN).toList()) {
            if (event instanceof GameEvent.Attack) {
                attacked = true;
            } else if (event instanceof GameEvent.TurnPartBegan began && began.part() == TurnPart.DECLARE_ATTACKERS) {
                attacked = false;
            }
        }
        return attacked
                || !Combat.withRole(table.current(), CombatRole.Attacking.class).isEmpty();
    }

    /** Returns the beginning of the next phase that the active player does not skip. */
    @Rule({"500.8", "500.11", "614.10a"})
    private Turn nextPhase(Turn turn) {
        var coming = new ArrayList<>(turn.coming());
        var part = first(coming.removeFirst());
        while (state.skips(turn.activePlayer(), part, true)) {
            part = first(coming.removeFirst());
        }
        return turn.before(coming).in(part);
    }

    /** Returns the first step of a phase, or the phase itself if it has no steps. */
    private static TurnPart first(Phase phase) {
        return PARTS.stream().filter(part -> part.phase() == phase).findFirst().orElseThrow();
    }

    @Rule({"106.4", "500.5", "511.3", "611.2a"})
    private void end() {
        if (state.turn().part() == TurnPart.END_OF_COMBAT) {
            combat.end();
        }
        var board = table.current();
        state.endRules(rule -> table.rules().isAboutThisPart(rule, board));
        for (var player : state.players()) {
            if (!state.player(player).mana().isEmpty()) {
                state.updatePlayer(player, unspent -> unspent.withMana(Map.of()));
            }
        }
    }

    /** Begins a step or phase, with its turn-based actions. */
    @Rule({"500.6", "703.4"})
    private void begin(Turn turn) {
        var part = turn.part();
        if (part == TurnPart.UNTAP) {
            beginTurn();
        } else {
            state.setTurn(turn);
        }
        performer.settle();
        performer.announce(
                List.of(new GameEvent.TurnPartBegan(part, state.turn().activePlayer())));
        Optional.ofNullable(turnBasedActions.get(part)).ifPresent(Runnable::run);
    }

    /**
     * Begins the next turn: the extra turn that was created last, or else the turn of the player who comes after the
     * one whose turn was the last that was not an extra turn.
     */
    @Rule({"102.1", "302.6", "305.2a", "500.1", "500.7", "602.5b", "724.1", "724.1b"})
    private void beginTurn() {
        var previous = state.turn();
        var regular = state.regularTurn().orElse(previous.activePlayer());
        var order = state.playersFrom(regular);
        var isFirst = previous.number() == 0;
        var again = isFirst || !order.getFirst().equals(regular);
        var next = order.get(again ? 0 : 1);
        var extra = state.takeExtraTurn();
        var active = extra.orElse(next);
        state.setRegularTurn(extra.isPresent() ? regular : next);
        state.setTurn(new Turn(previous.number() + 1, active, TurnPart.UNTAP));
        state.beginTurnUnderControl(active);
        state.forgetActivations();
        for (var player : state.players()) {
            state.updatePlayer(player, playing -> playing.withLandsPlayed(0));
        }
        state.beganTurnWith(permanents(active).map(ObjectView::id).toList());
    }

    private Stream<ObjectView> permanents(PlayerId player) {
        return table.current().objects().stream()
                .filter(object ->
                        object.object().isPermanent() && object.controller().equals(player));
    }

    @Rule("502.3")
    private void untap() {
        var board = table.current();
        performer.perform(permanents(state.turn().activePlayer())
                .filter(object -> !table.rules().keepsFromUntapping(board, object))
                .map(object -> new Action.Untap(object.id()))
                .toList());
    }

    /** In a two-player game, the player who plays first does not draw on the first turn. */
    @Rule({"103.8a", "103.8c", "504.1"})
    private void draw() {
        if (state.turn().number() > 1 || state.seats().size() > 2) {
            performer.perform(new Action.Draw(state.turn().activePlayer()));
        }
    }

    @Rule("402.2")
    private boolean hasMaximumHandSize(PlayerId player) {
        var board = table.current();
        return table.rules().all(board).stream()
                .noneMatch(rule -> rule.effect() instanceof Continuous.RemoveMaximumHandSize(var players)
                        && table.queries()
                                .players(players, table.queries().context(board, rule.frame()))
                                .contains(player));
    }

    /** Only cards count for the maximum hand size, and only cards are discarded. */
    @Rule({"514.1", "514.2", "108.2b", "111.7", "402.2"})
    private void cleanUp() {
        var active = state.turn().activePlayer();
        var hand = state.zone(Zone.HAND, active).stream()
                .filter(card -> !state.object(card).orElseThrow().isCeasingToExist())
                .toList();
        var excess = hand.size() - MAXIMUM_HAND;
        if (excess > 0 && hasMaximumHandSize(active)) {
            performer.perform(asker.choose(active, Question.DISCARD, excess, excess, hand).stream()
                    .map(Action.Discard::new)
                    .toList());
        }
        for (var object : state.objects()) {
            var status = object.status();
            if (status.damage() > 0 || status.deathtouched()) {
                state.update(object.withStatus(status.withDamage(0).withDeathtouched(false)));
            }
        }
        state.end(lifetime -> lifetime.duration() == Duration.Fixed.UNTIL_END_OF_TURN);
        for (var trigger : state.delayed()) {
            if (trigger.uses() == Uses.ALWAYS) {
                state.cancel(trigger);
            }
        }
        performer.settle();
    }
}
