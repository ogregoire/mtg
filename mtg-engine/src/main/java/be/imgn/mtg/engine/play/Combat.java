package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.type.CardType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Declares attackers and blockers. */
@GameScoped
final class Combat {
    private final GameState state;
    private final Table table;
    private final Performer performer;
    private final Decisions decisions;
    private final Attacks attacks;
    private final Blocks blocks;
    private final CombatCosts costs;

    @Inject
    Combat(Table table, Performer performer, Decisions decisions, Attacks attacks, Blocks blocks, CombatCosts costs) {
        this.state = table.state();
        this.table = table;
        this.performer = performer;
        this.decisions = decisions;
        this.attacks = attacks;
        this.blocks = blocks;
        this.costs = costs;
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

    @Rule({"508.1", "508.1a", "508.1b", "508.1f", "508.1h", "508.1k", "508.1m", "802.1", "802.2"})
    void declareAttackers() {
        var player = state.turn().activePlayer();
        var options = attacks.options(player);
        if (options.isEmpty()) {
            return;
        }
        var chosen = legal(options, decisions.attackers(player, options, table.current()), "attack");
        attacks.check(options, chosen);
        performer.perform(chosen.keySet().stream()
                .filter(attacker ->
                        !table.current().known(attacker).characteristics().has(KeywordAbility.Simple.VIGILANCE))
                .map(Action.Tap::new)
                .toList());
        costs.payToAttack(chosen.keySet());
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

    static void require(boolean legal, String message) {
        if (!legal) {
            throw new IllegalActionException(message);
        }
    }

    /** Returns the game as if an object were in combat. */
    static Board as(Board board, ObjectId object, CombatRole role) {
        return board.with(Set.of(object), view -> view.inCombat(role));
    }

    private void setRole(ObjectId object, CombatRole role) {
        state.object(object)
                .ifPresent(found -> state.update(found.withStatus(found.status().withCombat(Optional.of(role)))));
    }

    static List<ObjectView> untapped(PlayerId player, Board board) {
        return board.objects().stream()
                .filter(object -> object.object().isPermanent()
                        && object.controller().equals(player)
                        && object.characteristics().is(CardType.CREATURE)
                        && !object.object().status().tapped())
                .toList();
    }

    /** Lets each defending player declare blockers. */
    @Rule({"509.1", "509.1d", "509.1g", "509.1h", "509.1i", "802.4"})
    void declareBlockers() {
        var declared = new LinkedHashMap<ObjectId, List<ObjectId>>();
        for (var defender : state.playersFromActive()) {
            var options = blocks.options(defender);
            if (!options.isEmpty()) {
                var chosen = legalBlocks(options, decisions.blockers(defender, options, table.current()));
                blocks.check(options, chosen);
                costs.payToBlock(chosen.keySet());
                declared.putAll(chosen);
            }
        }
        declared.forEach((blocker, attackers) -> setRole(blocker, new CombatRole.Blocking(attackers)));
        var blocked =
                declared.values().stream().flatMap(List::stream).collect(Collectors.toCollection(LinkedHashSet::new));
        for (var attacker : withRole(table.current(), CombatRole.Attacking.class)) {
            if (blocked.contains(attacker.id())
                    && attacker.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role) {
                setRole(attacker.id(), new CombatRole.Attacking(role.attacked(), true));
            }
        }
        var board = table.current();
        var events = new ArrayList<GameEvent>();
        declared.forEach((blocker, attackers) -> {
            events.add(new GameEvent.BecameBlocking(board.known(blocker)));
            attackers.forEach(attacker -> events.add(new GameEvent.Block(board.known(blocker), board.known(attacker))));
        });
        blocked.forEach(attacker -> events.add(new GameEvent.BecameBlocked(board.known(attacker))));
        performer.announce(events);
    }

    private static Map<ObjectId, List<ObjectId>> legalBlocks(
            Map<ObjectId, List<ObjectId>> options, Map<ObjectId, List<ObjectId>> chosen) {
        chosen.forEach((blocker, attackers) -> require(
                options.getOrDefault(blocker, List.of()).containsAll(attackers)
                        && Set.copyOf(attackers).size() == attackers.size(),
                "%s cannot block %s".formatted(blocker, attackers)));
        var ordered = new LinkedHashMap<ObjectId, List<ObjectId>>();
        for (var blocker : options.keySet()) {
            var attackers = chosen.getOrDefault(blocker, List.of());
            if (!attackers.isEmpty()) {
                ordered.put(blocker, attackers);
            }
        }
        return ordered;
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
