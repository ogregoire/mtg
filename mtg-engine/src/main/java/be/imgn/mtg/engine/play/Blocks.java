package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Blockers;
import be.imgn.mtg.oracle.effect.Continuous;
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
        return attacker.characteristics()
                .keywords(KeywordAbility.Landwalk.class)
                .anyMatch(landwalk -> board.objects().stream()
                        .anyMatch(land -> land.object().isPermanent()
                                && land.controller().equals(defender)
                                && land.characteristics().is(CardType.LAND)
                                && queries.matches(landwalk.lands(), land, context)));
    }

    /** A restriction with a condition can still be obeyed, so only one without a condition rules a block out. */
    @Rule("509.1b")
    private boolean neverBlocks(ObjectView blocker, ObjectView attacker, Board board) {
        return rules.all(board).stream()
                .anyMatch(rule -> !(rule.effect() instanceof Continuous.CantBlock cant
                                && !(cant.when() instanceof Condition.Always))
                        && forbids(rule, blocker, attacker, board));
    }

    /** Returns whether an effect says that this creature can't block that one. A cost to block is not a restriction. */
    @Rule({"509.1b", "509.1d"})
    private boolean forbids(ActiveRule rule, ObjectView blocker, ObjectView attacker, Board board) {
        var context = queries.context(board, rule.frame());
        return switch (rule.effect()) {
            case Continuous.CantBlock cant ->
                CombatCosts.cost(cant.when()).isEmpty()
                        && queries.holds(cant.when(), context)
                        && queries.matches(cant.affected(), blocker, context);
            case Continuous.CantBeBlocked cant ->
                queries.matches(cant.affected(), attacker, context) && isOneOf(cant.by(), blocker, context);
            default -> false;
        };
    }

    private boolean isObeyedByEach(ActiveRule rule, Map<ObjectId, List<ObjectId>> blocks, Board declared) {
        return blocks.entrySet().stream()
                .noneMatch(block -> block.getValue().stream()
                        .anyMatch(attacker ->
                                forbids(rule, declared.known(block.getKey()), declared.known(attacker), declared)));
    }

    /** Returns whether a creature alone is one of the blockers that an effect names. A number names no creature. */
    @Rule("509.1b")
    private boolean isOneOf(Blockers blockers, ObjectView blocker, Context context) {
        return switch (blockers) {
            case Blockers.Anything _ -> true;
            case Blockers.Matching matching -> queries.matches(matching.filter(), blocker, context);
            case Blockers.Except(Blockers.Matching matching) -> !queries.matches(matching.filter(), blocker, context);
            case Blockers.Except _, Blockers.AtLeast _, Blockers.MoreThan _ -> false;
        };
    }

    /** Returns whether an effect allows this number of creatures to block one creature together. */
    @Rule({"509.1b", "702.111b"})
    private boolean allows(Blockers blockers, long count, Context context) {
        return switch (blockers) {
            case Blockers.Except(Blockers.AtLeast atLeast) -> count >= queries.count(atLeast.amount(), context);
            case Blockers.AtLeast atLeast -> count < queries.count(atLeast.amount(), context);
            case Blockers.MoreThan moreThan -> count <= queries.count(moreThan.amount(), context);
            case Blockers.Except _, Blockers.Anything _, Blockers.Matching _ -> true;
        };
    }

    /** Fails if a declaration disobeys a restriction, or obeys fewer requirements than it could. */
    void check(Map<ObjectId, List<ObjectId>> options, Map<ObjectId, List<ObjectId>> chosen) {
        var board = table.current();
        var active = rules.all(board);
        var limits = new LinkedHashMap<ObjectId, Integer>();
        options.forEach((blocker, attackers) -> {
            var most = most(blocker, attackers.size(), active, board);
            Combat.require(
                    chosen.getOrDefault(blocker, List.of()).size() <= most,
                    "%s cannot block more than %d creatures".formatted(blocker, most));
            limits.put(blocker, most);
        });
        Combat.require(isAllowed(chosen, active, board), "a restriction forbids these blocks: " + chosen);

        var obeyed = chosen.entrySet().stream()
                .mapToInt(block -> obeyed(block.getKey(), block.getValue(), active, board))
                .sum();
        var costly = CombatCosts.costlyBlockers(options.keySet(), table);
        var required = new LinkedHashMap<>(options);
        required.keySet().removeIf(blocker -> costly.contains(blocker) && !chosen.containsKey(blocker));
        var requirements = new Requirements<ObjectId>(
                required,
                limits,
                (blocker, attacker) -> obeyed(blocker, List.of(attacker), active, board),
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
                                && queries.matches(
                                        must.blockers(), board.known(blocker), queries.context(board, rule.frame()))
                                && queries.matches(
                                        must.attackers(), board.known(attacker), queries.context(board, rule.frame())))
                        .count())
                .sum();
    }

    /** A condition such as "unless" is about the blocks themselves, so it is checked as if the creatures blocked. */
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
            case Continuous.CantBlock _ -> isObeyedByEach(rule, blocks, declared);
            case Continuous.CantBeBlocked cant ->
                isObeyedByEach(rule, blocks, declared)
                        && blocks.values().stream()
                                .flatMap(List::stream)
                                .distinct()
                                .allMatch(attacker -> {
                                    var blockers = blocks.values().stream()
                                            .filter(attackers -> attackers.contains(attacker))
                                            .count();
                                    return allows(cant.by(), blockers, context)
                                            || !queries.matches(cant.affected(), declared.known(attacker), context);
                                });
            default -> true;
        };
    }
}
