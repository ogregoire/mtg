package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.value.Condition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Which creatures can attack, and which declarations of attackers are legal. */
@GameScoped
@Rule({"508.1a", "508.1b", "508.1c", "508.1d"})
final class Attacks {
    private final Table table;
    private final Queries queries;
    private final RuleEffects rules;
    private final Timing timing;

    @Inject
    Attacks(Table table, Timing timing) {
        this.table = table;
        this.queries = table.queries();
        this.rules = table.rules();
        this.timing = timing;
    }

    /** Returns the creatures that can attack at least with others, with the players that they can attack. */
    Map<ObjectId, List<Subject>> options(PlayerId player) {
        var board = table.current();
        List<Subject> opponents = board.state().playersFrom(player).stream()
                .filter(opponent -> !opponent.equals(player))
                .map(Subject.class::cast)
                .toList();
        var options = new LinkedHashMap<ObjectId, List<Subject>>();
        for (var creature : Combat.untapped(player, board)) {
            if (timing.isReady(creature) && !isDefender(creature, board) && !neverAttacks(creature, board)) {
                options.put(creature.id(), opponents);
            }
        }
        return options;
    }

    @Rule({"609.4", "702.3b"})
    private boolean isDefender(ObjectView creature, Board board) {
        return creature.characteristics().has(KeywordAbility.Simple.DEFENDER)
                && !rules.apply(
                        board,
                        creature,
                        effect -> effect instanceof Continuous.AttackDespiteDefender(var creatures)
                                ? Optional.of(creatures)
                                : Optional.empty());
    }

    /** A restriction with a condition can still be obeyed, so only one without a condition rules a creature out. */
    @Rule("508.1c")
    private boolean neverAttacks(ObjectView creature, Board board) {
        return rules.all(board).stream()
                .anyMatch(rule -> rule.effect() instanceof Continuous.CantAttack cant
                        && cant.when() instanceof Condition.Always
                        && queries.matches(cant.affected(), creature, queries.context(board, rule.frame())));
    }

    /** Fails if a declaration disobeys a restriction, or obeys fewer requirements than it could. */
    void check(Map<ObjectId, List<Subject>> options, Map<ObjectId, Subject> chosen) {
        var board = table.current();
        var active = rules.all(board);
        var declared = new LinkedHashMap<ObjectId, List<Subject>>();
        options.keySet()
                .forEach(creature -> declared.put(
                        creature,
                        Optional.ofNullable(chosen.get(creature)).stream().toList()));
        Combat.require(isAllowed(declared, active, board), "a restriction forbids this attack: " + chosen);

        var required = withoutUnpaid(options, chosen.keySet());
        var limits = new LinkedHashMap<ObjectId, Integer>();
        required.keySet().forEach(creature -> limits.put(creature, 1));
        var obeyed = declared.entrySet().stream()
                .mapToInt(attack -> obeyed(attack.getKey(), attack.getValue(), active, board))
                .sum();
        var requirements = new Requirements<Subject>(
                required,
                limits,
                (creature, attacked) -> obeyed(creature, List.of(attacked), active, board),
                attacks -> isAllowed(attacks, active, board));
        Combat.require(!requirements.canObeyMoreThan(obeyed), "more creatures must attack than " + chosen);
    }

    /** A player is not required to pay for a creature to attack, so such a creature is only counted if it attacks. */
    @Rule("508.1d")
    private Map<ObjectId, List<Subject>> withoutUnpaid(Map<ObjectId, List<Subject>> options, Set<ObjectId> declared) {
        var costly = CombatCosts.costlyAttackers(options.keySet(), table);
        var required = new LinkedHashMap<>(options);
        required.keySet().removeIf(creature -> costly.contains(creature) && !declared.contains(creature));
        return required;
    }

    @Rule("508.1d")
    private int obeyed(ObjectId creature, List<Subject> attacked, List<ActiveRule> active, Board board) {
        return attacked.isEmpty()
                ? 0
                : (int) active.stream()
                        .filter(rule -> rule.effect() instanceof Continuous.MustAttack must
                                && queries.matches(
                                        must.affected(), board.known(creature), queries.context(board, rule.frame())))
                        .count();
    }

    /**
     * A condition such as "unless" is about the attack itself, so it is checked as if the creatures attacked. A cost to
     * attack is not a restriction: it is paid after the declaration.
     */
    @Rule({"508.1c", "508.1h"})
    private boolean isAllowed(Map<ObjectId, List<Subject>> attacks, List<ActiveRule> active, Board board) {
        var declared = board;
        for (var attack : attacks.entrySet()) {
            for (var attacked : attack.getValue()) {
                declared = Combat.as(declared, attack.getKey(), new CombatRole.Attacking(Optional.of(attacked), false));
            }
        }
        for (var rule : active) {
            var context = queries.context(declared, rule.frame());
            if (rule.effect() instanceof Continuous.CantAttack cant
                    && CombatCosts.cost(cant.when()).isEmpty()
                    && queries.holds(cant.when(), context)) {
                for (var attack : attacks.entrySet()) {
                    if (!attack.getValue().isEmpty()
                            && queries.matches(cant.affected(), declared.known(attack.getKey()), context)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
