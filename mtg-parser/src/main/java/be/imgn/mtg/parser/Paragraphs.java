package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.quotedBy;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** The paragraphs of a text box. */
@Rule("113.2c")
final class Paragraphs {
    @Rule("207.2a")
    static final Parser<String> REMINDER = quotedBy("(", ")").map("(%s)"::formatted);

    static final Parser<Phrase<Instructions>> PLAIN = Clauses.EFFECTS.map(effects -> scope -> plain(effects, scope));

    @Rule("700.2")
    static final Parser<Phrase<Instructions>> MODAL = sequence(
            opening("choose").then(number()).followedBy("—").followedBy("\n"),
            string("•").then(Clauses.EFFECTS).atLeastOnceDelimitedBy("\n"),
            (quantity, modes) -> scope -> new Instructions.Modal(
                    Quantity.exactly(quantity),
                    modes.stream().map(mode -> plain(mode, scope.mode())).toList()));

    static final Parser<Phrase<Instructions>> INSTRUCTIONS = anyOf(MODAL, PLAIN);

    @Rule("702.1")
    static final Parser<List<WrittenAbility>> KEYWORDS =
            Keywords.KEYWORD.atLeastOnceDelimitedBy(",").map(keywords -> List.copyOf(Keywords.flatten(keywords)));

    @Rule("702.5a")
    static final Parser<KeywordAbility> ENCHANT = phrase("Enchant")
            .then(Nouns.PERMANENT)
            .map(filter -> new KeywordAbility.Enchant(new TargetKind.OneObject(new Objects(Zone.BATTLEFIELD, filter))));

    @Rule("603.1")
    static final Parser<Ability> TRIGGERED = triggered(Events.TRIGGER);

    @Rule("602.1")
    static final Parser<Ability> ACTIVATED = sequence(
                    Costs.COST.followedBy(":"),
                    INSTRUCTIONS,
                    Conditions.LIMIT.zeroOrMore(),
                    (cost, instructions, limits) -> (Phrase<Ability>)
                            scope -> new Ability.Activated(cost.in(scope), instructions.in(scope), limits))
            .map(Paragraphs::ability);

    @Rule("113.3a")
    static final Parser<List<WrittenAbility>> OF_SPELL = Parser.<WrittenAbility>anyOf(
                    Statics.THIS_CANT_BE_COUNTERED,
                    ACTIVATED,
                    triggered(Events.IN_HAND),
                    INSTRUCTIONS.map(instructions -> ability(instructions.map(Ability.Spell::new))))
            .map(List::of);

    static final Parser<List<WrittenAbility>> OF_PERMANENT = anyOf(
            Parser.<WrittenAbility>anyOf(ENCHANT, TRIGGERED, ACTIVATED).map(List::of),
            KEYWORDS,
            Statics.STATIC.map(List::of));

    /** The text box of an instant or sorcery. */
    static final Parser<List<Paragraph>> SPELL = paragraphs(OF_SPELL);

    /** The text box of any other card. */
    static final Parser<List<Paragraph>> PERMANENT = paragraphs(OF_PERMANENT);

    private Paragraphs() {}

    private static Instructions.Plain plain(Phrase<List<Effect>> effects, Scope scope) {
        // The effects come first, because they are what adds the targets.
        var all = effects.in(scope);
        return new Instructions.Plain(scope.targets(), all);
    }

    private static Parser<Ability> triggered(Parser<Phrase<EventPattern>> trigger) {
        return sequence(
                        trigger.followedBy(","),
                        phrase("if").then(Conditions.CONDITION).followedBy(",").orElse(new Condition.Always()),
                        INSTRUCTIONS,
                        (event, condition, instructions) -> (Phrase<Ability>)
                                scope -> new Ability.Triggered(event.in(scope), condition, instructions.in(scope)))
                .map(Paragraphs::ability);
    }

    private static Ability ability(Phrase<? extends Ability> phrase) {
        return phrase.in(new Scope());
    }

    private static Parser<List<Paragraph>> paragraphs(Parser<List<WrittenAbility>> abilities) {
        var functional = abilities
                .map(all -> new Paragraph(all, List.of()))
                .optionallyFollowedBy(REMINDER, Paragraph::withReminder);
        return anyOf(
                        REMINDER.map(reminder -> new Paragraph(List.of(), List.of(reminder))),
                        sequence(AbilityWords.PREFIX, functional, (word, paragraph) -> paragraph.withAbilityWord(word)),
                        functional)
                .atLeastOnceDelimitedBy("\n");
    }
}
