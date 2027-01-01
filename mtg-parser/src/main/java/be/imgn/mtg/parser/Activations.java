package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.opening;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.value.Amount;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** Activated abilities, and the instructions of any spell or ability. */
@Rule("602.1")
final class Activations {
    static final Parser<Phrase<Instructions>> PLAIN = Clauses.EFFECTS.map(effects -> scope -> plain(effects, scope));

    @Rule("700.2")
    static final Parser<Phrase<Instructions>> MODAL = sequence(
            opening("choose").then(number()).followedBy("—").followedBy("\n"),
            string("•").then(Clauses.EFFECTS).atLeastOnceDelimitedBy("\n"),
            (quantity, modes) -> scope -> new Instructions.Modal(
                    Amount.of(quantity),
                    modes.stream().map(mode -> plain(mode, scope.mode())).toList()));

    static final Parser<Phrase<Instructions>> INSTRUCTIONS = anyOf(MODAL, PLAIN);

    /** A cost, or several costs of which the player pays one, as in "{3}, {T} or {R}, {T}". */
    @Rule({"601.2b", "602.1a"})
    static final Parser<Phrase<Cost>> COST =
            Lists.orList(Costs.COST).map(costs -> Phrase.all(costs).map(Activations::oneOf));

    @Rule("602.1")
    static final Parser<Ability> ACTIVATED = sequence(
                    COST.followedBy(":"),
                    INSTRUCTIONS,
                    Conditions.LIMIT.zeroOrMore(),
                    (cost, instructions, limits) -> (Phrase<Ability>)
                            scope -> new Ability.Activated(cost.in(scope), instructions.in(scope), limits))
            .map(ability -> ability.in(new Scope()));

    private Activations() {}

    private static Cost oneOf(List<Cost> costs) {
        return costs.size() == 1 ? costs.getFirst() : new Cost(List.of(new CostComponent.Either(costs)));
    }

    static Instructions.Plain plain(Phrase<List<Effect>> effects, Scope scope) {
        // The effects come first, because they are what adds the targets.
        var all = effects.in(scope);
        return new Instructions.Plain(scope.subjects(), all);
    }
}
