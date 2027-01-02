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
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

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

    /** The modes of a spell or ability, or instructions that a choice begins. "Choose" is read once. */
    @Rule({"608.2d", "700.2"})
    static final Parser<Phrase<Instructions>> CHOOSE = opening("choose").then(AFTER_CHOOSE);

    /** The instructions of a triggered ability, when they do not begin with "if", as its condition does. */
    static final Parser<Phrase<Instructions>> INSTRUCTIONS_BUT_IF =
            anyOf(CHOOSE, Clauses.EFFECTS_BUT_CHOOSE_OR_IF.map(Activations::plain));

    /** The instructions of a spell or ability: modes, or plain instructions. */
    static final Parser<Phrase<Instructions>> INSTRUCTIONS =
            anyOf(CHOOSE, Clauses.EFFECTS_BUT_CHOOSE.map(Activations::plain));

    /** A cost, or several costs of which the player pays one, as in "{3}, {T} or {R}, {T}". */
    @Rule({"601.2b", "602.1a"})
    static final Parser<Phrase<Cost>> COST =
            Lists.orList(Costs.COST).map(costs -> Phrase.all(costs).map(Activations::oneOf));

    /** What follows the cost of an activated ability: its instructions, and when it can be activated. */
    @Rule({"602.1", "602.1b"})
    static final Parser<Function<Phrase<Cost>, Ability>> AFTER_COST = sequence(
            string(":").then(INSTRUCTIONS),
            Conditions.LIMIT.zeroOrMore(),
            (instructions, limits) -> cost -> ((Phrase<Ability>)
                            scope -> new Ability.Activated(cost.in(scope), instructions.in(scope), limits))
                    .in(new Scope()));

    @Rule("602.1")
    static final Parser<Ability> ACTIVATED = sequence(COST, AFTER_COST, (cost, rest) -> rest.apply(cost));

    /**
     * Another cost that the player can pay instead of the parts before it, and the rest of the ability, after those
     * parts.
     */
    @Rule({"601.2b", "602.1a"})
    static final Parser<Function<List<Phrase<CostComponent>>, Ability>> OR_COST = sequence(
            phrase("or").then(Costs.COST),
            AFTER_COST,
            (other, rest) ->
                    parts -> rest.apply(Phrase.all(List.of(cost(parts), other)).map(Activations::oneOf)));

    /** The rest of an activated ability after the parts of its cost, when a comma does not follow them. */
    @Rule("602.1a")
    static final Parser<Function<List<Phrase<CostComponent>>, Ability>> AFTER_COSTS =
            Parser.anyOf(AFTER_COST.map(rest -> parts -> rest.apply(cost(parts))), OR_COST);

    /**
     * The rest of an activated ability from a mana or tap symbol of its cost on, after the parts before it. No
     * instruction begins with a symbol, so every part after it is one of the cost as well.
     */
    @Rule({"107.4", "107.5", "602.1a"})
    static final Parser<Function<List<Phrase<CostComponent>>, Ability>> SYMBOL_COSTS = sequence(
            Costs.SYMBOLS,
            string(",").then(Costs.COMPONENT).zeroOrMore(),
            anyOf(AFTER_COSTS, string(",").then(OR_COST)),
            (symbol, more, rest) -> parts -> {
                var all = new ArrayList<>(parts);
                all.add(Phrase.of(symbol));
                all.addAll(more);
                return rest.apply(all);
            });

    /** An activated ability whose cost begins with a symbol, as those of instants and sorceries are read. */
    @Rule("602.1")
    static final Parser<Ability> ACTIVATED_BY_SYMBOL = SYMBOL_COSTS.map(rest -> rest.apply(List.of()));

    /**
     * What follows the acts that the text of an instant or sorcery begins with, which are read before it. "Sacrifice a
     * creature" begins the cost of an activated ability and an instruction of the spell: a colon or a symbol makes
     * every act a cost, and a period or an instruction makes every act an instruction. One more act after a comma tells
     * nothing yet.
     */
    @Rule({"113.3a", "602.1", "608.2c"})
    static final Parser<Function<List<Clauses.Act>, Optional<WrittenAbility>>> AFTER_ACTS =
            Parser.define(rest -> Parser.anyOf(
                    AFTER_COSTS.map(ability -> acts -> costs(acts).map(ability)),
                    string(",")
                            .then(Parser.anyOf(
                                    sequence(
                                            Clauses.ACT_OR_PAY,
                                            rest,
                                            (act, more) ->
                                                    acts -> more.apply(Stream.concat(acts.stream(), Stream.of(act))
                                                            .toList())),
                                    Parser.anyOf(OR_COST, SYMBOL_COSTS)
                                            .map(ability -> acts -> costs(acts).map(ability)),
                                    Clauses.AFTER_ACTS_AND_COMMA.map(effects ->
                                            acts -> effects.apply(acts).map(Activations::spell)))),
                    Clauses.AFTER_ACTS.map(
                            effects -> acts -> effects.apply(acts).map(Activations::spell))));

    /**
     * What an instant or sorcery says when its text begins with a verb that can begin a cost: an activated ability, or
     * what the spell does. The verb and its object are read once.
     */
    @Rule({"113.3a", "602.1", "608.2c"})
    static final Parser<WrittenAbility> BEGUN_BY_ACT = sequence(
                    Clauses.ACT_OR_PAY, AFTER_ACTS, (act, rest) -> rest.apply(List.of(act)))
            .suchThat(Optional::isPresent, "a cost or an instruction")
            .map(Optional::orElseThrow);

    /** What an instant or sorcery does, when its text begins neither with a verb of a cost nor with the spell. */
    @Rule("113.3a")
    static final Parser<WrittenAbility> SPELL = Parser.<Phrase<Instructions>>anyOf(
                    CHOOSE, Clauses.EFFECTS_OTHERWISE.map(Activations::plain))
            .map(instructions -> instructions.map(Ability.Spell::new).in(new Scope()));

    @Rule("603.1")
    static final Parser<Ability> TRIGGERED = triggered(Events.TRIGGER);

    private Activations() {}

    /**
     * A triggered ability: its event, a condition that must be true for it to trigger and to resolve, and the rest.
     * "If" after the event is read once: it begins that condition, or an instruction, as in "if you win the flip, …".
     */
    @Rule({"603.1", "603.4"})
    static Parser<Ability> triggered(Parser<Phrase<EventPattern>> trigger) {
        return sequence(
                        trigger.followedBy(","),
                        Parser.anyOf(
                                phrase("if")
                                        .then(Parser.anyOf(
                                                phrase("you")
                                                        .then(Parser.anyOf(
                                                                sequence(
                                                                        Conditions.OF_YOU.followedBy(","),
                                                                        INSTRUCTIONS,
                                                                        Conditional::new),
                                                                Clauses.AFTER_IF_YOU.map(Conditional::always))),
                                                sequence(
                                                        Conditions.OF_OTHERS.followedBy(","),
                                                        INSTRUCTIONS,
                                                        Conditional::new),
                                                Clauses.AFTER_IF.map(Conditional::always))),
                                INSTRUCTIONS_BUT_IF.map(
                                        instructions -> new Conditional(new Condition.Always(), instructions))),
                        (event, rest) -> (Phrase<Ability>) scope -> {
                            var pattern = event.in(scope);
                            mention(rest.condition(), scope);
                            return new Ability.Triggered(
                                    pattern,
                                    rest.condition(),
                                    rest.instructions().in(scope));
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

    /** Returns the spell ability that effects are the instructions of. */
    @Rule("113.3a")
    static WrittenAbility spell(Phrase<List<Effect>> effects) {
        return new Ability.Spell(plain(effects, new Scope()));
    }

    /** Returns the costs that acts are, if each of them can be a cost. */
    private static Optional<List<Phrase<CostComponent>>> costs(List<Clauses.Act> acts) {
        return acts.stream().allMatch(act -> act.cost().isPresent())
                ? Optional.of(acts.stream().map(act -> act.cost().orElseThrow()).toList())
                : Optional.empty();
    }

    private static Phrase<Cost> cost(List<Phrase<CostComponent>> parts) {
        return Phrase.all(parts).map(Cost::new);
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

    /**
     * What a triggered ability does after its event.
     *
     * @param condition what must be true for the ability to trigger and to resolve
     * @param instructions what the ability does
     */
    @Rule("603.4")
    private record Conditional(Condition condition, Phrase<Instructions> instructions) {
        static Conditional always(Phrase<List<Effect>> effects) {
            return new Conditional(new Condition.Always(), plain(effects));
        }
    }
}
