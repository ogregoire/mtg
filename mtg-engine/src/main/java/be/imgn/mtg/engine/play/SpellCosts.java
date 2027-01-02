package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CostChange;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.List;

/** What a spell costs in total: all the mana of its costs together, with what effects add to it and take from it. */
@Rule({"601.2f", "118.7"})
final class SpellCosts {
    private SpellCosts() {}

    static List<CostComponent> total(ObjectView spell, List<CostComponent> costs, Table table) {
        var more = 0;
        var less = 0;
        var board = table.current();
        var queries = table.queries();
        for (var rule : table.rules().all(board)) {
            var context = queries.context(board, rule.frame());
            if (rule.effect() instanceof Continuous.CostMore change
                    && applies(change.spells(), change.when(), spell, context)) {
                more += generic(change.mana(), context.about(spell.id()));
            } else if (rule.effect() instanceof Continuous.CostLess change
                    && applies(change.spells(), change.when(), spell, context)) {
                less += generic(change.mana(), context.about(spell.id()));
            }
        }
        less += affinity(spell, table);
        if (more == 0 && less == 0) {
            return costs;
        }
        var mana = new ArrayList<ManaSymbol>();
        var total = new ArrayList<CostComponent>();
        for (var cost : costs) {
            if (cost instanceof CostComponent.Mana part) {
                mana.addAll(part.cost().symbols());
            } else {
                total.add(cost);
            }
        }
        total.addFirst(new CostComponent.Mana(
                changed(new ManaCost(mana), spell.object().announcement().x(), more, less)));
        return total;
    }

    /** Each instance of affinity makes the spell cost {1} less for each such permanent that its controller controls. */
    @Rule({"702.41a", "702.41b"})
    private static int affinity(ObjectView spell, Table table) {
        var board = table.current();
        var queries = table.queries();
        var context = queries.context(board, Frame.of(spell));
        return spell.characteristics()
                .keywords(KeywordAbility.Affinity.class)
                .mapToInt(affinity -> (int) board.objects().stream()
                        .filter(object -> object.object().isPermanent()
                                && object.controller().equals(spell.controller())
                                && queries.matches(affinity.permanents(), object, context))
                        .count())
                .sum();
    }

    /** The condition is about the spell that is cast: it is "it". */
    @Rule({"601.2f", "608.2f"})
    private static boolean applies(Selection.OfObjects spells, Condition when, ObjectView spell, Context context) {
        var queries = context.queries();
        return queries.objects(spells, context).stream()
                        .anyMatch(one -> one.id().equals(spell.id()))
                && queries.holds(when, context.about(spell.id()));
    }

    /** What is counted for a change is counted for the spell that is cast: it is "it". */
    @Rule({"601.2f", "608.2h"})
    private static int generic(CostChange change, Context context) {
        return switch (change) {
            case ManaCost mana -> generic(mana);
            case CostChange.ForEach each ->
                Math.max(0, context.queries().count(each.count(), context)) * generic(each.mana());
        };
    }

    /** Only a change of generic mana is implemented. */
    @Rule("601.2f")
    private static int generic(ManaCost change) {
        var amount = 0;
        for (var symbol : change.symbols()) {
            if (!(symbol instanceof ManaSymbol.Generic generic)) {
                throw new UnsupportedElementException(change);
            }
            amount += generic.amount();
        }
        return amount;
    }

    /** Changes the generic mana, which includes the value of X. */
    @Rule({"107.3a", "118.7", "118.7a"})
    private static ManaCost changed(ManaCost cost, int x, int more, int less) {
        var generic = more;
        var symbols = new ArrayList<ManaSymbol>();
        for (var symbol : cost.symbols()) {
            switch (symbol) {
                case ManaSymbol.Generic part -> generic += part.amount();
                case ManaSymbol.Special.X -> generic += x;
                case ManaSymbol.MonocoloredHybrid hybrid
                when less > 0 && hybrid.other() instanceof ManaSymbol.Generic ->
                    throw new UnsupportedElementException(hybrid);
                default -> symbols.add(symbol);
            }
        }
        symbols.addFirst(new ManaSymbol.Generic(Math.max(0, generic - less)));
        return new ManaCost(symbols);
    }
}
