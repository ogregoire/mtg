package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Game;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.Zone;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** One game. Whenever it does not have an outcome yet, a player has priority and the game waits for their action. */
@GameScoped
final class RunningGame implements Game {
    private final GameState state;
    private final Table table;
    private final Turns turns;
    private final Priority priority;
    private final Casting casting;
    private final Timing timing;
    private final Resolver resolver;
    private final Departures departures;

    @Inject
    RunningGame(
            Table table,
            Turns turns,
            Priority priority,
            Casting casting,
            Timing timing,
            Resolver resolver,
            Departures departures) {
        this.state = table.state();
        this.table = table;
        this.turns = turns;
        this.priority = priority;
        this.casting = casting;
        this.timing = timing;
        this.resolver = resolver;
        this.departures = departures;
    }

    @Override
    public Board board() {
        return table.current();
    }

    @Rule({"104.2a", "104.4a"})
    @Override
    public Optional<Outcome> outcome() {
        var players = state.players();
        return switch (players.size()) {
            case 0 -> Optional.of(new Outcome.Draw());
            case 1 ->
                Optional.of(players.getFirst())
                        .filter(last -> table.rules().canWin(table.current(), last, RuleEffects.Victory.OPPONENTS_LEFT))
                        .map(Outcome.Won::new);
            default -> Optional.empty();
        };
    }

    @Rule("117.1")
    @Override
    public Optional<PlayerId> priority() {
        return state.priority();
    }

    @Rule("117.1")
    @Override
    public List<PlayerAction> actions() {
        var actions = new ArrayList<PlayerAction>();
        state.priority().ifPresent(player -> {
            actions.add(new PlayerAction.Pass());
            actions.addAll(casting.lands(player));
            actions.addAll(casting.spells(player));
            actions.addAll(timing.activations(player));
        });
        return actions;
    }

    @Rule({"117.3b", "117.3c", "117.3d", "724.5", "724.6", "734.1"})
    @Override
    public void act(PlayerId player, PlayerAction action) {
        var snapshot = state.snapshot();
        var done = false;
        try {
            perform(player, action);
            done = true;
        } finally {
            if (!done) {
                snapshot.restore();
            }
        }
    }

    private void perform(PlayerId player, PlayerAction action) {
        if (action instanceof PlayerAction.Concede) {
            concede(player);
            return;
        }
        if (state.priority().filter(player::equals).isEmpty()) {
            throw new IllegalActionException(player + " does not have priority");
        }
        switch (action) {
            case PlayerAction.PlayLand land -> casting.playLand(player, land);
            case PlayerAction.Cast cast -> casting.cast(player, cast);
            case PlayerAction.Activate activate -> casting.activate(player, activate);
            case PlayerAction.Pass _ -> {
                pass(player);
                return;
            }
            case PlayerAction.Concede _ -> throw new IllegalStateException("handled before");
        }
        state.setPasses(0);
        priority.give(player);
    }

    @Rule({"104.3a", "800.4a"})
    private void concede(PlayerId player) {
        if (!state.players().contains(player) || outcome().isPresent()) {
            throw new IllegalActionException(player + " is not playing any more");
        }
        var holder = state.priority().orElseThrow();
        departures.leave(List.of(player));
        priority.give(holder);
    }

    @Rule({"117.3b", "117.3d", "117.4"})
    private void pass(PlayerId player) {
        state.setPasses(state.passes() + 1);
        if (state.passes() < state.players().size()) {
            priority.give(state.playersFrom(player).get(1));
            return;
        }
        state.setPasses(0);
        if (state.zone(Zone.STACK).isEmpty()) {
            turns.advance();
        } else {
            state.setPriority(Optional.empty());
            resolver.resolveTop();
            priority.give(state.turn().activePlayer());
        }
    }

    @Rule({"724.5", "724.6", "724.8", "724.9"})
    @Override
    public PlayerId decider(PlayerId player) {
        return state.decider(player);
    }

    /** A player sees what they could see themselves, and what the players whom they control could see. */
    @Rule({"400.2", "406.3", "701.20a", "701.20e", "724.4"})
    @Override
    public boolean canSee(PlayerId viewer, ObjectId object) {
        var board = table.current();
        return board.current(object)
                .filter(found -> state.controlledBy(viewer).stream().anyMatch(eyes -> isVisible(found, eyes, board)))
                .isPresent();
    }

    private boolean isVisible(ObjectView object, PlayerId viewer, Board board) {
        var owner = object.object().owner();
        return switch (object.object().zone()) {
            case LIBRARY -> isShown(object.id(), viewer) || isPlayedRevealed(object.id(), board);
            case HAND -> viewer.equals(owner) || isShown(object.id(), viewer) || isPlayedRevealed(object.id(), board);
            case EXILE -> !object.object().isFaceDown() || mayLookAtFaceDown(object, viewer, board);
            case BATTLEFIELD, GRAVEYARD, STACK, COMMAND -> true;
        };
    }

    /** A player who was once allowed to look at a card that was exiled face down may go on looking at it. */
    @Rule({"406.3", "701.20e"})
    private boolean mayLookAtFaceDown(ObjectView card, PlayerId viewer, Board board) {
        return card.object().announcement().memory().get(Memory.LOOKERS).contains(viewer)
                || isShown(card.id(), viewer)
                || table.rules().mayLookAt(board, viewer, card.id());
    }

    @Rule({"701.20a", "701.20e"})
    private boolean isShown(ObjectId card, PlayerId viewer) {
        return state.showings().stream()
                .anyMatch(showing ->
                        showing.card().equals(card) && showing.viewers().contains(viewer));
    }

    @Rule("701.20a")
    private boolean isPlayedRevealed(ObjectId card, Board board) {
        return table.rules().all(board).stream()
                .anyMatch(rule -> rule.effect() instanceof Continuous.PlayWithRevealed(var cards)
                        && table.queries()
                                .subjects(cards, table.queries().context(board, rule.frame()))
                                .contains(card));
    }
}
