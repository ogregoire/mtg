package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Condition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Which creatures can block, and which declarations of blockers are legal. */
@GameScoped
@Rule({"509.1a", "509.1b", "509.1c"})
final class Blocks {
    private final Table table;
    private final Queries queries;
    private final RuleEffects rules;

    @Inject
    Blocks(Table table) {
        this.table = table;
        this.queries = table.queries();
        this.rules = table.rules();
    }

    /** Returns the creatures that can block at least with others, with the attackers that they can block. */
    @Rule({"802.4a", "802.4b"})
    Map<ObjectId, List<ObjectId>> options(PlayerId defender) {
        var board = table.current();
        var attackers = Combat.withRole(board, CombatRole.Attacking.class).stream()
                .filter(attacker ->
                        attacker.object().status().combat().orElseThrow() instanceof CombatRole.Attacking role
                                && role.attacked().filter(defender::equals).isPresent())
                .filter(attacker -> !walksPast(attacker, defender, board))
                .toList();
        var options = new LinkedHashMap<ObjectId, List<ObjectId>>();
        for (var blocker : Combat.untapped(defender, board)) {
            var blockable = attackers.stream()
                    .filter(attacker -> !neverBlocks(blocker, attacker, board))
                    .map(ObjectView::id)
                    .toList();
            if (!blockable.isEmpty()) {
                options.put(blocker.id(), blockable);
            }
        }
        return options;
    }

    /** Returns whether landwalk makes an attacker unblockable. */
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

    private boolean neverBlocks(ObjectView blocker, ObjectView attacker, Board board) {
        return rules.all(board).stream()
                .anyMatch(rule -> rule.effect() instanceof Continuous.CantBlock cant
                        && cant.exception().equals(Condition.never())
                        && isAbout(rule, cant.blockers(), blocker, cant.attackers(), attacker, board));
    }

    private boolean isAbout(
            ActiveRule rule,
            ObjectFilter blockers,
            ObjectView blocker,
            ObjectFilter attackers,
            ObjectView attacker,
            Board board) {
        var context = queries.context(board, rule.frame());
        return queries.matches(blockers, blocker, context) && queries.matches(attackers, attacker, context);
    }

    /** Fails if a declaration disobeys a restriction, or obeys fewer requirements than it could. */
    void check(Map<ObjectId, List<ObjectId>> options, Map<ObjectId, List<ObjectId>> chosen) {
        var board = table.current();
        var active = rules.all(board);
        var choices = new LinkedHashMap<ObjectId, List<List<ObjectId>>>();
        options.forEach((blocker, attackers) -> {
            var most = most(blocker, attackers.size(), active, board);
            Combat.require(
                    chosen.getOrDefault(blocker, List.of()).size() <= most,
                    "%s cannot block more than %d creatures".formatted(blocker, most));
            choices.put(blocker, Requirements.choices(attackers, most));
        });
        Combat.require(isAllowed(chosen, active, board), "a restriction forbids these blocks: " + chosen);

        var obeyed = chosen.entrySet().stream()
                .mapToInt(block -> obeyed(block.getKey(), block.getValue(), active, board))
                .sum();
        var requirements = new Requirements<ObjectId>(
                choices,
                (blocker, attackers) -> obeyed(blocker, attackers, active, board),
                blocks -> isAllowed(blocks, active, board));
        Combat.require(!requirements.canObeyMoreThan(obeyed), "more creatures must block than " + chosen);
    }

    /** Returns how many of the attackers a creature can block. */
    @Rule("509.1a")
    private int most(ObjectId blocker, int attackers, List<ActiveRule> active, Board board) {
        var most = 1;
        for (var rule : active) {
            var context = queries.context(board, rule.frame());
            if (rule.effect() instanceof Continuous.AdditionalBlocks more
                    && queries.matches(more.blockers(), board.known(blocker), context)) {
                most += Math.min(attackers, Quantities.maximum(more.additional(), context));
            }
        }
        return Math.min(most, attackers);
    }

    @Rule("509.1c")
    private int obeyed(ObjectId blocker, List<ObjectId> attackers, List<ActiveRule> active, Board board) {
        return attackers.stream()
                .mapToInt(attacker -> (int) active.stream()
                        .filter(rule -> rule.effect() instanceof Continuous.MustBlock must
                                && isAbout(
                                        rule,
                                        must.blockers(),
                                        board.known(blocker),
                                        must.attackers(),
                                        board.known(attacker),
                                        board))
                        .count())
                .sum();
    }

    @Rule("509.1b")
    private boolean isAllowed(Map<ObjectId, List<ObjectId>> blocks, List<ActiveRule> active, Board board) {
        var declared = board;
        for (var block : blocks.entrySet()) {
            if (!block.getValue().isEmpty()) {
                declared = Combat.as(declared, block.getKey(), new CombatRole.Blocking(block.getValue()));
            }
        }
        var after = declared;
        return active.stream().allMatch(rule -> isObeyed(rule, blocks, after));
    }

    @Rule({"509.1b", "702.111b"})
    private boolean isObeyed(ActiveRule rule, Map<ObjectId, List<ObjectId>> blocks, Board declared) {
        var context = queries.context(declared, rule.frame());
        return switch (rule.effect()) {
            case Continuous.CantBlock cant
            when !queries.holds(cant.exception(), context) ->
                blocks.entrySet().stream()
                        .noneMatch(block -> block.getValue().stream()
                                .anyMatch(attacker -> isAbout(
                                        rule,
                                        cant.blockers(),
                                        declared.known(block.getKey()),
                                        cant.attackers(),
                                        declared.known(attacker),
                                        declared)));
            case Continuous.NeedBlockers need ->
                blocks.values().stream().flatMap(List::stream).distinct().allMatch(attacker -> {
                    var blockers = blocks.values().stream()
                            .filter(attackers -> attackers.contains(attacker))
                            .count();
                    return blockers >= need.minimum()
                            || !queries.matches(need.attackers(), declared.known(attacker), context);
                });
            default -> true;
        };
    }
}
