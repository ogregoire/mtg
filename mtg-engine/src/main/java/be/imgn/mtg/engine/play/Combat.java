package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.type.CardType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** Declares attackers and blockers. */
@GameScoped
final class Combat {
    private final GameState state;
    private final Table table;
    private final Queries queries;
    private final RuleEffects rules;
    private final Performer performer;
    private final Decisions decisions;
    private final Timing timing;

    @Inject
    Combat(Table table, Performer performer, Decisions decisions, Timing timing) {
        this.state = table.state();
        this.table = table;
        this.queries = table.queries();
        this.rules = table.rules();
        this.performer = performer;
        this.decisions = decisions;
        this.timing = timing;
    }

    /** Returns the creatures on the battlefield with a certain role in combat. */
    static List<ObjectView> withRole(Board board, Class<? extends CombatRole> role) {
        return board.objects().stream()
                .filter(object -> object.object()
                        .status()
                        .combat()
                        .filter(role::isInstance)
                        .isPresent())
                .toList();
    }

    @Rule({"508.1", "508.1a", "508.1b", "508.1f", "508.1k", "508.1m", "802.1", "802.2"})
    void declareAttackers() {
        var player = state.turn().activePlayer();
        var options = attackOptions(player);
        if (options.isEmpty()) {
            return;
        }
        var chosen = legal(options, decisions.attackers(player, options, table.current()), "attack");
        checkRequirements(options.keySet(), chosen.keySet());
        performer.perform(chosen.keySet().stream()
                .filter(attacker ->
                        !table.current().known(attacker).characteristics().has(KeywordAbility.Simple.VIGILANCE))
                .map(Action.Tap::new)
                .toList());
        chosen.forEach(
                (attacker, attacked) -> setRole(attacker, new CombatRole.Attacking(Optional.of(attacked), false)));
        var board = table.current();
        var events = new ArrayList<GameEvent>();
        chosen.forEach((attacker, attacked) -> events.add(new GameEvent.Attack(board.known(attacker), attacked)));
        performer.announce(events);
    }

    /** Returns the declared creatures in the order of the options, all of which are legal. */
    private static <T extends Subject> Map<ObjectId, T> legal(
            Map<ObjectId, List<T>> options, Map<ObjectId, T> chosen, String action) {
        chosen.forEach((creature, other) -> require(
                options.getOrDefault(creature, List.of()).contains(other),
                "%s cannot %s %s".formatted(creature, action, other)));
        var ordered = new LinkedHashMap<ObjectId, T>();
        for (var creature : options.keySet()) {
            Optional.ofNullable(chosen.get(creature)).ifPresent(other -> ordered.put(creature, other));
        }
        return ordered;
    }

    private static void require(boolean legal, String message) {
        if (!legal) {
            throw new IllegalActionException(message);
        }
    }

    private void setRole(ObjectId object, CombatRole role) {
        state.object(object)
                .ifPresent(found -> state.update(found.withStatus(found.status().withCombat(Optional.of(role)))));
    }

    @Rule({"508.1a", "508.1b", "508.1c"})
    private Map<ObjectId, List<Subject>> attackOptions(PlayerId player) {
        var board = table.current();
        List<Subject> opponents = state.playersFrom(player).stream()
                .filter(opponent -> !opponent.equals(player))
                .map(Subject.class::cast)
                .toList();
        var options = new LinkedHashMap<ObjectId, List<Subject>>();
        for (var creature : untapped(player, board)) {
            if (timing.isReady(creature)
                    && !isAffected(
                            creature,
                            board,
                            effect -> effect instanceof Continuous.CantAttack cant
                                    ? Optional.of(cant.creatures())
                                    : Optional.empty())) {
                options.put(creature.id(), opponents);
            }
        }
        return options;
    }

    private static List<ObjectView> untapped(PlayerId player, Board board) {
        return board.objects().stream()
                .filter(object -> object.object().isPermanent()
                        && object.controller().equals(player)
                        && object.characteristics().is(CardType.CREATURE)
                        && !object.object().status().tapped())
                .toList();
    }

    private boolean isAffected(
            ObjectView creature, Board board, Function<Continuous, Optional<ObjectFilter>> affected) {
        return rules.all(board).stream()
                .anyMatch(rule -> affected.apply(rule.effect())
                        .filter(filter -> queries.matches(filter, creature, queries.context(board, rule.frame())))
                        .isPresent());
    }

    /** All requirements can be obeyed together, because no restriction depends on the other attackers. */
    @Rule("508.1d")
    private void checkRequirements(Set<ObjectId> able, Set<ObjectId> attackers) {
        var board = table.current();
        for (var creature : able) {
            var must = isAffected(
                    board.known(creature),
                    board,
                    effect -> effect instanceof Continuous.MustAttack attack
                            ? Optional.of(attack.creatures())
                            : Optional.empty());
            require(!must || attackers.contains(creature), creature + " must attack");
        }
    }

    /** Lets each defending player declare blockers. */
    @Rule({"509.1", "509.1g", "509.1h", "509.1i", "802.4"})
    void declareBlockers() {
        var declared = new LinkedHashMap<ObjectId, ObjectId>();
        for (var defender : state.playersFromActive()) {
            var options = blockOptions(defender);
            if (!options.isEmpty()) {
                var chosen = legal(options, decisions.blockers(defender, options, table.current()), "block");
                checkMenace(chosen);
                declared.putAll(chosen);
            }
        }
        declared.forEach((blocker, attacker) -> setRole(blocker, new CombatRole.Blocking(List.of(attacker))));
        var blocked = new LinkedHashSet<>(declared.values());
        for (var attacker : withRole(table.current(), CombatRole.Attacking.class)) {
            if (blocked.contains(attacker.id())
                    && attacker.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role) {
                setRole(attacker.id(), new CombatRole.Attacking(role.attacked(), true));
            }
        }
        var board = table.current();
        var events = new ArrayList<GameEvent>();
        declared.forEach(
                (blocker, attacker) -> events.add(new GameEvent.Block(board.known(blocker), board.known(attacker))));
        blocked.forEach(attacker -> events.add(new GameEvent.BecameBlocked(board.known(attacker))));
        performer.announce(events);
    }

    @Rule("702.111b")
    private void checkMenace(Map<ObjectId, ObjectId> blocks) {
        for (var attacker : blocks.values()) {
            var blockers = blocks.values().stream().filter(attacker::equals).count();
            var menace = table.current().known(attacker).characteristics().has(KeywordAbility.Simple.MENACE);
            require(!menace || blockers > 1, attacker + " cannot be blocked except by two or more creatures");
        }
    }

    @Rule({"509.1a", "509.1b", "802.4a", "802.4b"})
    private Map<ObjectId, List<ObjectId>> blockOptions(PlayerId defender) {
        var board = table.current();
        var attackers = withRole(board, CombatRole.Attacking.class).stream()
                .filter(attacker ->
                        attacker.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role
                                && role.attacked().filter(defender::equals).isPresent())
                .filter(attacker -> !walksPast(attacker, defender, board))
                .toList();
        var options = new LinkedHashMap<ObjectId, List<ObjectId>>();
        for (var blocker : untapped(defender, board)) {
            var blockable = attackers.stream()
                    .filter(attacker -> canBlock(blocker, attacker, board))
                    .map(ObjectView::id)
                    .toList();
            if (!blockable.isEmpty()) {
                options.put(blocker.id(), blockable);
            }
        }
        return options;
    }

    @Rule("702.14c")
    private boolean walksPast(ObjectView attacker, PlayerId defender, Board board) {
        var context = queries.context(board, Frame.of(attacker));
        return attacker.characteristics().abilities().stream()
                .anyMatch(held -> held.ability() instanceof KeywordAbility.Landwalk landwalk
                        && board.objects().stream()
                                .anyMatch(land -> land.object().isPermanent()
                                        && land.controller().equals(defender)
                                        && land.characteristics().is(CardType.LAND)
                                        && queries.matches(landwalk.lands(), land, context)));
    }

    @Rule("509.1b")
    private boolean canBlock(ObjectView blocker, ObjectView attacker, Board board) {
        return rules.all(board).stream().noneMatch(rule -> {
            var context = queries.context(board, rule.frame());
            return rule.effect() instanceof Continuous.CantBlock cant
                    && queries.matches(cant.blockers(), blocker, context)
                    && queries.matches(cant.attackers(), attacker, context);
        });
    }

    /** Removes everything from combat. */
    @Rule("511.3")
    void end() {
        for (var object : state.objects()) {
            Consistency.removeFromCombat(state, object.id());
        }
        state.setDamageSteps(0, Set.of());
    }
}
