package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.quotedBy;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.AdditionalCost;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** The paragraphs of a text box. */
@Rule("113.2c")
final class Paragraphs {
    @Rule("207.2a")
    static final Parser<String> REMINDER = quotedBy("(", ")").map("(%s)"::formatted);

    @Rule("702.1")
    static final Parser<List<WrittenAbility>> KEYWORDS =
            Keywords.KEYWORD.atLeastOnceDelimitedBy(",").map(keywords -> List.copyOf(Keywords.flatten(keywords)));

    @Rule("702.5a")
    static final Parser<KeywordAbility> ENCHANT = phrase("Enchant")
            .then(Nouns.PERMANENT)
            .map(filter -> new KeywordAbility.Enchant(new Objects(Zone.BATTLEFIELD, filter)));

    @Rule("603.1")
    static final Parser<Ability> TRIGGERED = triggered(Events.TRIGGER);

    @Rule("602.1")
    static final Parser<Ability> ACTIVATED = Activations.ACTIVATED;

    @Rule("702.6a")
    static final Parser<KeywordAbility> EQUIP =
            phrase("Equip").then(Costs.OF_KEYWORD).map(KeywordAbility.Equip::new);

    @Rule("702.41a")
    static final Parser<KeywordAbility> AFFINITY =
            phrase("Affinity for").then(Nouns.PERMANENT).map(KeywordAbility.Affinity::new);

    @Rule("702.42a")
    static final Parser<KeywordAbility> ENTWINE =
            phrase("Entwine").then(Costs.OF_KEYWORD).map(KeywordAbility.Entwine::new);

    @Rule("118.8")
    static final Parser<WrittenAbility> ADDITIONAL_COST = opening("as an additional cost to cast this spell")
            .followedBy(",")
            .then(Costs.COST)
            .followedBy(".")
            .map(cost -> new AdditionalCost(cost.in(new Scope())));

    @Rule("113.3a")
    static final Parser<List<WrittenAbility>> OF_SPELL = Parser.<WrittenAbility>anyOf(
                    Statics.THIS_CANT_BE_COUNTERED,
                    ADDITIONAL_COST,
                    AFFINITY,
                    ENTWINE,
                    ACTIVATED,
                    triggered(Events.IN_HAND),
                    Activations.INSTRUCTIONS.map(instructions -> ability(instructions.map(Ability.Spell::new))))
            .map(List::of);

    static final Parser<List<WrittenAbility>> OF_PERMANENT = anyOf(
            Parser.<WrittenAbility>anyOf(ENCHANT, EQUIP, AFFINITY, TRIGGERED, ACTIVATED)
                    .map(List::of),
            KEYWORDS,
            Statics.STATIC.map(List::of));

    /** The text box of an instant or sorcery. */
    static final Parser<List<Paragraph>> SPELL = paragraphs(OF_SPELL);

    /** The text box of any other card. */
    static final Parser<List<Paragraph>> PERMANENT = paragraphs(OF_PERMANENT);

    private Paragraphs() {}

    private static Parser<Ability> triggered(Parser<Phrase<EventPattern>> trigger) {
        return sequence(
                        trigger.followedBy(","),
                        phrase("if").then(Conditions.CONDITION).followedBy(",").orElse(new Condition.Always()),
                        Activations.INSTRUCTIONS,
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
