package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** Activated abilities, and the instructions of any spell or ability. */
@Rule("602.1")
final class Activations {
    /** The modes, after "choose" and the number of them that is chosen. */
    @Rule("700.2")
    static final Parser<Function<Amount, Phrase<Instructions>>> MODES = string("—")
            .then(string("\n"))
            .then(string("•").then(Clauses.EFFECTS).atLeastOnceDelimitedBy("\n"))
            .map(modes -> quantity -> scope -> new Instructions.Modal(
                    quantity,
                    modes.stream().map(mode -> plain(mode, scope.mode())).toList()));

    /** Cards that are chosen among those that the words before mentioned, and the instructions after that choice. */
    @Rule("608.2d")
    static final Parser<Function<Amount, Phrase<Instructions>>> CARDS_THEN_MORE = sequence(
            CardClauses.CARDS_FROM_IT,
            Clauses.AFTER_FIRST,
            (cards, rest) -> amount -> plain(rest.apply(cards.apply(amount).map(List::of))));

    /**
     * What follows "choose" where instructions begin: a number and the modes, or a choice that is the first
     * instruction. The number is read once, and what follows it tells which it is.
     */
    @Rule({"608.2d", "700.2"})
    static final Parser<Phrase<Instructions>> AFTER_CHOOSE = anyOf(
            sequence(Amounts.FIXED, anyOf(MODES, CARDS_THEN_MORE), (amount, rest) -> rest.apply(amount)),
            sequence(
                    Clauses.CHOSEN_BUT_FIXED,
                    Clauses.AFTER_FIRST,
                    (first, rest) -> plain(rest.apply(first.map(List::of)))));

    /** The instructions of a spell or ability: modes, or plain instructions. "Choose" is read once. */
    static final Parser<Phrase<Instructions>> INSTRUCTIONS =
            anyOf(opening("choose").then(AFTER_CHOOSE), Clauses.EFFECTS_BUT_CHOOSE.map(Activations::plain));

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

    @Rule("603.1")
    static final Parser<Ability> TRIGGERED = triggered(Events.TRIGGER);

    private Activations() {}

    /** A triggered ability: its event, a condition that must be true for it to trigger and to resolve, and the rest. */
    @Rule({"603.1", "603.4"})
    static Parser<Ability> triggered(Parser<Phrase<EventPattern>> trigger) {
        return sequence(
                        trigger.followedBy(","),
                        phrase("if").then(Conditions.CONDITION).followedBy(",").orElse(new Condition.Always()),
                        INSTRUCTIONS,
                        (event, condition, instructions) -> (Phrase<Ability>) scope -> {
                            var pattern = event.in(scope);
                            mention(condition, scope);
                            return new Ability.Triggered(pattern, condition, instructions.in(scope));
                        })
                .map(ability -> ability.in(new Scope()));
    }

    /**
     * What the condition of a triggered ability is about, which its instructions can refer to. "It" in "if you cast it
     * from your hand" must be the object with the ability, after "if this artifact has five or more charge counters on
     * it", "them" are those counters and "it" is this artifact, and after "if all lands on the battlefield are
     * Islands", "them" are all those lands. After "if it has the same name as one of the cards exiled with this
     * artifact", "the other" is the rest of those cards.
     */
    @Rule({"603.4", "608.2c"})
    private static void mention(Condition condition, Scope scope) {
        if (condition instanceof Condition.Cast && !(scope.it() instanceof Selection.This)) {
            throw new UnclearTextException("It is not clear what was cast");
        }
        if (condition.equals(Conditions.NAMED_AS_EXILED)) {
            scope.mentionOneOf(new Selection.ExiledWith(new Selection.This()), scope.it());
        }
        if (condition instanceof Condition.AllMatch all) {
            scope.mentionGroup(new Selection.Every(all.objects()));
        }
        if (condition instanceof Condition.Compare(Amount.CountersOn(Selection.This self, var kind), var _, var _)) {
            scope.mention(self);
            scope.mentionCounters(kind);
        }
    }

    private static Cost oneOf(List<Cost> costs) {
        return costs.size() == 1 ? costs.getFirst() : new Cost(List.of(new CostComponent.Either(costs)));
    }

    private static Phrase<Instructions> plain(Phrase<List<Effect>> effects) {
        return scope -> plain(effects, scope);
    }

    static Instructions.Plain plain(Phrase<List<Effect>> effects, Scope scope) {
        // The effects come first, because they are what adds the targets.
        var all = effects.in(scope);
        return new Instructions.Plain(scope.subjects(), all);
    }
}
