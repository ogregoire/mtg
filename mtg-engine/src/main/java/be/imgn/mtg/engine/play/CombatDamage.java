package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Assigns and deals combat damage. */
@GameScoped
final class CombatDamage {
    private final GameState state;
    private final Table table;
    private final Performer performer;
    private final Decisions decisions;

    @Inject
    CombatDamage(GameState state, Table table, Performer performer, Decisions decisions) {
        this.state = state;
        this.table = table;
        this.performer = performer;
        this.decisions = decisions;
    }

    /** Lets the creatures of one combat damage step deal their damage. */
    @Rule({"510.1", "510.2", "510.4", "802.5"})
    void deal() {
        var board = table.current();
        var assigning = assigning(board);
        var assignments = new LinkedHashMap<ObjectView, Map<Subject, Integer>>();
        for (var player : state.playersFromActive()) {
            var own = assigning.stream()
                    .filter(creature -> creature.controller().equals(player))
                    .toList();
            var unblocked = own.stream()
                    .filter(creature -> assignsAsUnblocked(creature, board))
                    .toList();
            for (var creature : own) {
                var recipients = unblocked.contains(creature) ? attacked(creature) : recipients(creature, board);
                assignments.put(creature, assign(creature, recipients, board));
            }
            own.stream()
                    .filter(creature -> !unblocked.contains(creature))
                    .forEach(creature -> checkTrample(creature, assignments, board));
        }
        var damage = new ArrayList<Action>();
        assignments.forEach((creature, assigned) -> assigned.forEach((recipient, amount) -> {
            if (amount > 0) {
                damage.add(new Action.Damage(creature, recipient, amount, true));
            }
        }));
        performer.perform(damage);
    }

    /** Returns whether a second combat damage step follows the current one. */
    @Rule("510.4")
    boolean hasSecondStep() {
        return state.damageSteps() == 1 && !state.firstStrikers().isEmpty();
    }

    /** Returns the creatures that assign damage in this step. */
    @Rule({"510.4", "702.4b", "702.7b", "702.7c"})
    private List<ObjectView> assigning(Board board) {
        var creatures = Combat.withRole(board, CombatRole.class);
        if (state.damageSteps() > 0) {
            var first = state.firstStrikers();
            state.setDamageSteps(state.damageSteps() + 1, first);
            return creatures.stream()
                    .filter(creature -> !first.contains(creature.id())
                            || creature.characteristics().has(KeywordAbility.Simple.DOUBLE_STRIKE))
                    .toList();
        }
        var first = creatures.stream()
                .filter(creature -> creature.characteristics().has(KeywordAbility.Simple.FIRST_STRIKE)
                        || creature.characteristics().has(KeywordAbility.Simple.DOUBLE_STRIKE))
                .toList();
        state.setDamageSteps(1, first.stream().map(ObjectView::id).collect(Collectors.toSet()));
        return first.isEmpty() ? creatures : first;
    }

    @Rule({"510.1a", "510.1c", "510.1d"})
    private Map<Subject, Integer> assign(ObjectView creature, List<Subject> recipients, Board board) {
        var power = creature.characteristics().power().orElse(0);
        if (power <= 0 || recipients.isEmpty()) {
            return Map.of();
        }
        if (recipients.size() == 1) {
            return Map.of(recipients.getFirst(), power);
        }
        var assigned = Map.copyOf(decisions.assignDamage(creature.controller(), creature, power, recipients, board));
        var legal = recipients.containsAll(assigned.keySet())
                && assigned.values().stream().allMatch(amount -> amount >= 0)
                && assigned.values().stream().mapToInt(Integer::intValue).sum() == power;
        if (!legal) {
            throw new IllegalActionException(
                    "%s cannot assign %d damage as %s".formatted(creature.id(), power, assigned));
        }
        return assigned;
    }

    @Rule({"510.1b", "510.1c", "510.1d", "702.19b", "702.19d"})
    private static List<Subject> recipients(ObjectView creature, Board board) {
        return switch (creature.object().status().combat().orElseThrow()) {
            case CombatRole.Blocking blocking ->
                blocking.attackers().stream()
                        .filter(attacker -> isInCombat(attacker, board))
                        .map(Subject.class::cast)
                        .toList();
            case CombatRole.Attacking attacking -> {
                var recipients = new ArrayList<Subject>(blockers(creature.id(), board));
                if (!attacking.blocked() || creature.characteristics().has(KeywordAbility.Simple.TRAMPLE)) {
                    attacking.attacked().ifPresent(recipients::add);
                }
                yield recipients;
            }
        };
    }

    @Rule({"510.1b", "609.4"})
    private boolean assignsAsUnblocked(ObjectView creature, Board board) {
        return creature.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role
                && role.blocked()
                && table.rules()
                        .apply(
                                board,
                                creature,
                                effect -> effect instanceof Continuous.MayAssignAsUnblocked(var creatures)
                                        ? Optional.of(creatures)
                                        : Optional.empty())
                && decisions.confirm(creature.controller(), Question.ASSIGN_AS_UNBLOCKED, board);
    }

    private static List<Subject> attacked(ObjectView creature) {
        return creature.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role
                ? role.attacked().stream().toList()
                : List.of();
    }

    private static boolean isInCombat(ObjectId object, Board board) {
        return board.current(object)
                .filter(found -> found.object().status().combat().isPresent())
                .isPresent();
    }

    private static List<ObjectId> blockers(ObjectId attacker, Board board) {
        return Combat.withRole(board, CombatRole.Blocking.class).stream()
                .filter(blocker -> blocker.object().status().combat().orElseThrow() instanceof CombatRole.Blocking role
                        && role.attackers().contains(attacker))
                .map(ObjectView::id)
                .toList();
    }

    /**
     * A creature with trample assigns damage to what it attacks only if all its blockers are assigned lethal damage.
     */
    @Rule({"510.1e", "702.2c", "702.19b"})
    private static void checkTrample(
            ObjectView creature, Map<ObjectView, Map<Subject, Integer>> assignments, Board board) {
        var tramples = creature.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role
                && role.blocked()
                && role.attacked()
                        .filter(attacked ->
                                assignments.getOrDefault(creature, Map.of()).getOrDefault(attacked, 0) > 0)
                        .isPresent();
        if (tramples
                && !blockers(creature.id(), board).stream()
                        .allMatch(blocker -> isAssignedLethal(board.known(blocker), assignments))) {
            throw new IllegalActionException(creature.id() + " must assign lethal damage to all its blockers first");
        }
    }

    @Rule({"702.2c", "702.19b"})
    private static boolean isAssignedLethal(ObjectView blocker, Map<ObjectView, Map<Subject, Integer>> assignments) {
        var total = blocker.object().status().damage();
        for (var assignment : assignments.entrySet()) {
            var amount = assignment.getValue().getOrDefault(blocker.id(), 0);
            if (amount > 0 && assignment.getKey().characteristics().has(KeywordAbility.Simple.DEATHTOUCH)) {
                return true;
            }
            total += amount;
        }
        return total >= blocker.characteristics().toughness().orElse(0);
    }
}
