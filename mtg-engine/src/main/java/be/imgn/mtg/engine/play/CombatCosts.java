package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The costs that creatures need paid to attack or to block: "can't attack unless you pay" is not a restriction, but a
 * cost that the player may choose not to pay by not declaring the creature.
 */
@GameScoped
@Rule({"508.1h", "508.1i", "508.1j", "509.1d", "509.1e", "509.1f"})
final class CombatCosts {
    private final Table table;
    private final Queries queries;
    private final Payments payments;

    @Inject
    CombatCosts(Table table, Payments payments) {
        this.table = table;
        this.queries = table.queries();
        this.payments = payments;
    }

    /** Returns the payment that lets a creature attack or block, if that is what a condition asks for. */
    @Rule({"508.1h", "509.1d"})
    static Optional<Condition.Pays> cost(Condition when) {
        return when instanceof Condition.Unless(Condition.Pays pays) ? Optional.of(pays) : Optional.empty();
    }

    /** Returns the creatures, of some, that need a cost paid to attack. */
    @Rule("508.1d")
    static Set<ObjectId> costlyAttackers(Collection<ObjectId> creatures, Table table) {
        return costly(creatures, CombatCosts::toAttack, table);
    }

    /** Returns the creatures, of some, that need a cost paid to block. */
    @Rule("509.1c")
    static Set<ObjectId> costlyBlockers(Collection<ObjectId> creatures, Table table) {
        return costly(creatures, CombatCosts::toBlock, table);
    }

    /** Makes the players pay the total cost to attack with the declared creatures. */
    @Rule({"508.1h", "508.1i", "508.1j"})
    void payToAttack(Collection<ObjectId> attackers) {
        pay(attackers, CombatCosts::toAttack);
    }

    /** Makes the players pay the total cost to block with the declared creatures. */
    @Rule({"509.1d", "509.1e", "509.1f"})
    void payToBlock(Collection<ObjectId> blockers) {
        pay(blockers, CombatCosts::toBlock);
    }

    private static Optional<Priced> toAttack(Continuous effect) {
        return effect instanceof Continuous.CantAttack cant
                ? cost(cant.when()).map(pays -> new Priced(cant.affected(), pays))
                : Optional.empty();
    }

    private static Optional<Priced> toBlock(Continuous effect) {
        return effect instanceof Continuous.CantBlock cant
                ? cost(cant.when()).map(pays -> new Priced(cant.affected(), pays))
                : Optional.empty();
    }

    private static Set<ObjectId> costly(Collection<ObjectId> creatures, Pricing pricing, Table table) {
        var board = table.current();
        return creatures.stream()
                .filter(creature -> table.rules().all(board).stream()
                        .anyMatch(rule -> pricing.of(rule.effect())
                                .filter(priced -> affects(priced, creature, rule, board, table.queries()))
                                .isPresent()))
                .collect(Collectors.toSet());
    }

    private static boolean affects(Priced priced, ObjectId creature, ActiveRule rule, Board board, Queries queries) {
        return queries.matches(priced.affected(), board.known(creature), queries.context(board, rule.frame()));
    }

    /**
     * The total cost of each player is determined first, and then paid at once: all its mana is one payment, whichever
     * effects ask for it. A cost for each of something is counted now. Costs that ask for something else than mana or
     * life are only implemented for one creature at a time, because each is paid for the permanent that asks for it.
     */
    @Rule({"508.1h", "508.1j", "509.1d", "509.1f"})
    private void pay(Collection<ObjectId> creatures, Pricing pricing) {
        var board = table.current();
        var totals = new LinkedHashMap<PlayerId, List<CostComponent>>();
        var frames = new LinkedHashMap<PlayerId, List<Frame>>();
        for (var rule : table.rules().all(board)) {
            var priced = pricing.of(rule.effect());
            if (priced.isEmpty()) {
                continue;
            }
            var context = queries.context(board, rule.frame());
            var payers = queries.players(priced.get().cost().player(), context);
            for (var creature : creatures) {
                if (!affects(priced.get(), creature, rule, board, queries)) {
                    continue;
                }
                if (payers.size() != 1) {
                    throw new UnsupportedElementException(rule.effect());
                }
                var payer = payers.getFirst();
                for (var component : priced.get().cost().cost().components()) {
                    totals.computeIfAbsent(payer, _ -> new ArrayList<>())
                            .add(
                                    component instanceof CostComponent.ForEach each
                                            ? CostHandlers.times(each, context)
                                            : component);
                }
                frames.computeIfAbsent(payer, _ -> new ArrayList<>()).add(rule.frame());
            }
        }
        totals.forEach((payer, components) -> {
            var asking = frames.getOrDefault(payer, List.of());
            var isSimple = components.stream()
                    .allMatch(component ->
                            component instanceof CostComponent.Mana || component instanceof CostComponent.PayLife);
            if (!isSimple && asking.size() > 1) {
                throw new UnsupportedElementException(components);
            }
            payments.pay(payer, components, asking.getFirst());
        });
    }

    /** Finds the cost in an effect, if it has one. */
    @FunctionalInterface
    private interface Pricing {
        Optional<Priced> of(Continuous effect);
    }

    /** The creatures that need a payment, and the payment. */
    private record Priced(ObjectFilter affected, Condition.Pays cost) {}
}
