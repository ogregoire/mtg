package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.List;

/** What a spell costs in total. */
@Rule("601.2f")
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
                more += generic(change.mana());
            } else if (rule.effect() instanceof Continuous.CostLess change
                    && applies(change.spells(), change.when(), spell, context)) {
                less += generic(change.mana());
            }
        }
        if (more == 0 && less == 0) {
            return costs;
        }
        var total = new ArrayList<CostComponent>();
        for (var cost : costs) {
            total.add(
                    cost instanceof CostComponent.Mana mana
                            ? new CostComponent.Mana(changed(
                                    mana.cost(), spell.object().announcement().x(), more, less))
                            : cost);
        }
        return total;
    }

    /** The condition is about the spell that is cast: it is "it". */
    @Rule({"601.2f", "608.2f"})
    private static boolean applies(Selection.OfObjects spells, Condition when, ObjectView spell, Context context) {
        var queries = context.queries();
        return queries.objects(spells, context).stream()
                        .anyMatch(one -> one.id().equals(spell.id()))
                && queries.holds(when, context.about(spell.id()));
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
