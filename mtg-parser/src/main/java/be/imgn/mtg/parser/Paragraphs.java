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
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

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
    static final Parser<Ability> TRIGGERED = Activations.TRIGGERED;

    @Rule("602.1")
    static final Parser<Ability> ACTIVATED = Activations.ACTIVATED;

    /** The keyword ability, or a static ability about the equip costs that a player pays. "Equip" is read once. */
    @Rule({"118.7a", "702.6a"})
    static final Parser<WrittenAbility> EQUIP = phrase("Equip")
            .then(Parser.<WrittenAbility>anyOf(Costs.OF_KEYWORD.map(KeywordAbility.Equip::new), Statics.EQUIP_COST));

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

    /**
     * What an instant or sorcery says when its text begins with the spell itself: that it can't be countered, which is
     * a static ability, or what it does. The subject is read once.
     */
    @Rule({"113.3a", "113.6g", "608.2c"})
    static final Parser<WrittenAbility> BEGUN_BY_THIS = sequence(
            References.THIS_OBJECT,
            Parser.<Function<Phrase<Selection.OfObjects>, WrittenAbility>>anyOf(
                    Statics.CANT_BE_COUNTERED.map(ability -> _ -> ability),
                    Clauses.AFTER_THIS.map(effects -> self -> Activations.spell(effects.apply(self)))),
            (self, rest) -> rest.apply(self));

    @Rule("113.3a")
    static final Parser<List<WrittenAbility>> OF_SPELL = Parser.<WrittenAbility>anyOf(
                    Statics.SPEND_ONLY,
                    ADDITIONAL_COST,
                    AFFINITY,
                    ENTWINE,
                    Activations.ACTIVATED_BY_SYMBOL,
                    Activations.triggered(Events.IN_HAND),
                    Activations.BEGUN_BY_ACT,
                    BEGUN_BY_THIS,
                    Activations.SPELL)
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

    private static Parser<List<Paragraph>> paragraphs(Parser<List<WrittenAbility>> abilities) {
        var functional = abilities
                .map(all -> new Paragraph(all, List.of()))
                .optionallyFollowedBy(REMINDER, Paragraph::withReminder);
        // "Will" is read twice: the type Will is one of the nouns that the subject of a static ability begins with,
        // and that grammar cannot take a first word that was already read without a copy of itself.
        return anyOf(
                        REMINDER.map(reminder -> new Paragraph(List.of(), List.of(reminder))),
                        sequence(AbilityWords.PREFIX, functional, (word, paragraph) -> paragraph.withAbilityWord(word)),
                        functional)
                .atLeastOnceDelimitedBy("\n");
    }
}
