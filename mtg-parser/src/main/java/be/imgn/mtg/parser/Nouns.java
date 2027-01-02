package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Lists.unionList;
import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.Location;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.SubtypeChoice;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import com.google.mu.util.CharPredicate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Descriptions of objects, such as "nonblack creature with flying you control". */
@Rule("109.2")
final class Nouns {
    /** What the object that has the ability is, after "this", when it is a permanent. */
    static final Parser<String> THIS_PERMANENT_KIND = Wording.reporting(
            phrase("artifact", "Aura", "creature", "enchantment", "Equipment", "land", "permanent"),
            kind -> Optional.of(Wording.thisOne(kind)));

    /** What the object that has the ability is, after "this". */
    static final Parser<String> THIS_KIND = anyOf(THIS_PERMANENT_KIND, phrase("spell"));

    /** The object that has the ability: its name, or "this" and what it is. */
    @Rule("201.5")
    static final Parser<String> THIS = anyOf(string("~"), opening("this").then(THIS_KIND));

    /** What an Aura enchants, or the creature that an Equipment equips. */
    @Rule({"303.4b", "301.5a"})
    static final Parser<Selection.OfObjects> ATTACHED = Parser.<Selection.OfObjects>anyOf(
            Wording.reporting(
                            opening("enchanted")
                                    .then(Parser.<List<CardType>>anyOf(
                                            phrase("artifact")
                                                    .then(phrase("creature")
                                                            .thenReturn(List.of(CardType.ARTIFACT, CardType.CREATURE))
                                                            .orElse(List.of(CardType.ARTIFACT))),
                                            phrase("creature").thenReturn(List.of(CardType.CREATURE)),
                                            phrase("enchantment").thenReturn(List.of(CardType.ENCHANTMENT)),
                                            phrase("land").thenReturn(List.of(CardType.LAND)),
                                            phrase("permanent").thenReturn(List.of()))),
                            types -> Optional.of(types)
                                    .filter(named -> !named.isEmpty())
                                    .map(Wording.Mention.Enchanted::new))
                    .thenReturn(new Selection.Enchanted()),
            Wording.reporting(
                            opening("equipped").then(phrase("creature")),
                            _ -> Optional.of(new Wording.Mention.Equipped()))
                    .thenReturn(new Selection.Equipped()));

    static final Parser<Color> COLOR = anyOf(
            opening("white").thenReturn(Color.WHITE),
            opening("blue").thenReturn(Color.BLUE),
            opening("black").thenReturn(Color.BLACK),
            opening("red").thenReturn(Color.RED),
            opening("green").thenReturn(Color.GREEN));

    static final Parser<CardType> TYPE = Wording.type(anyOf(
            opening("artifacts").or(opening("artifact")).thenReturn(CardType.ARTIFACT),
            opening("creatures").or(opening("creature")).thenReturn(CardType.CREATURE),
            opening("enchantments").or(opening("enchantment")).thenReturn(CardType.ENCHANTMENT),
            opening("instants").or(opening("instant")).thenReturn(CardType.INSTANT),
            opening("lands").or(opening("land")).thenReturn(CardType.LAND),
            opening("planeswalkers").or(opening("planeswalker")).thenReturn(CardType.PLANESWALKER),
            opening("sorceries").or(opening("sorcery")).thenReturn(CardType.SORCERY)));

    /** The type that an object keeps when it becomes something else: "that's still a land". */
    @Rule("205.1b")
    static final Parser<CardType> STILL_A = Wording.reporting(
            phrase("that's still a").then(TYPE), type -> Optional.of(new Wording.Mention.Still(type)));

    /** The type that objects keep, in a sentence of its own: "They're still lands". */
    @Rule("205.1b")
    static final Parser<CardType> THEYRE_STILL =
            Wording.reporting(phrase("They're still").then(TYPE), type -> Optional.of(new Wording.Mention.Still(type)));

    static final Parser<Supertype> SUPERTYPE = anyOf(
            phrase("basic").thenReturn(Supertype.BASIC),
            phrase("legendary").thenReturn(Supertype.LEGENDARY),
            phrase("snow").thenReturn(Supertype.SNOW));

    static final Parser<ObjectFilter> STATE = anyOf(
            opening("attacking")
                    .then(phrase("or blocking")
                            .<ObjectFilter>thenReturn(new ObjectFilter.AnyOf(
                                    List.of(ObjectFilter.State.ATTACKING, ObjectFilter.State.BLOCKING)))
                            .orElse(ObjectFilter.State.ATTACKING)),
            phrase("blocking").thenReturn(ObjectFilter.State.BLOCKING),
            phrase("untapped").thenReturn(ObjectFilter.State.UNTAPPED),
            phrase("tapped").thenReturn(ObjectFilter.State.TAPPED),
            phrase("nontoken").thenReturn(new ObjectFilter.Not(ObjectFilter.State.TOKEN)));

    static final Parser<ObjectFilter> QUALITY = Parser.<ObjectFilter>anyOf(
            COLOR.map(ObjectFilter.OfColor::new),
            SUPERTYPE.map(ObjectFilter.OfSupertype::new),
            TYPE.map(ObjectFilter.OfType::new));

    /** What "other" says of objects: they are not the object with the ability. */
    @Rule("109.2")
    static final ObjectFilter OTHER = new ObjectFilter.Other(new Selection.This());

    /** Every adjective except "other", which can also be said of players. */
    static final Parser<ObjectFilter> ADJECTIVE_BUT_OTHER = Parser.<ObjectFilter>anyOf(
            phrase("another").thenReturn(OTHER),
            STATE,
            anyOf("non-", "Non-")
                    .then(Types.SUBTYPE)
                    .<ObjectFilter>map(ObjectFilter.OfSubtype::new)
                    .map(ObjectFilter.Not::new),
            anyOf("non", "Non").then(QUALITY).map(ObjectFilter.Not::new),
            COLOR.map(ObjectFilter.OfColor::new),
            SUPERTYPE.map(ObjectFilter.OfSupertype::new));

    static final Parser<ObjectFilter> ADJECTIVE = anyOf(opening("other").thenReturn(OTHER), ADJECTIVE_BUT_OTHER);

    static final Parser<String> SPELL_WORD = phrase("spells", "spell");
    static final Parser<String> CARD_WORD = phrase("cards", "card");

    /**
     * "Permanent", whose meaning depends on the noun that it describes, which comes after it: on the battlefield,
     * everything is a permanent, but only some types of cards and spells can become one.
     */
    @Rule({"110.4a", "110.4b"})
    static final Parser<Function<Described, ObjectFilter>> PERMANENTS = phrase("permanents", "permanent")
            .thenReturn(described -> switch (described) {
                case PERMANENTS -> new ObjectFilter.Any();
                case CARDS ->
                    ofTypes(
                            CardType.ARTIFACT,
                            CardType.BATTLE,
                            CardType.CREATURE,
                            CardType.ENCHANTMENT,
                            CardType.LAND,
                            CardType.PLANESWALKER);
                case SPELLS ->
                    ofTypes(
                            CardType.ARTIFACT,
                            CardType.BATTLE,
                            CardType.CREATURE,
                            CardType.ENCHANTMENT,
                            CardType.PLANESWALKER);
            });

    /** Card types and subtypes that belong together, as in "artifact creature" and "Elf creature". */
    static final Parser<Function<Described, ObjectFilter>> TYPES = anyOf(
            PERMANENTS,
            Parser.<ObjectFilter>anyOf(
                            TYPE.map(ObjectFilter.OfType::new), Types.SUBTYPE_NOUN.map(ObjectFilter.OfSubtype::new))
                    .atLeastOnce()
                    .map(Nouns::allOf)
                    .map(filter -> _ -> filter));

    static final Parser<Function<Described, ObjectFilter>> HEAD = unionList(TYPES)
            .map(types -> described ->
                    oneOf(types.stream().map(type -> type.apply(described)).toList()));

    /** A number that a characteristic is compared with, after the name of the characteristic. */
    @Rule("208.1")
    static final Parser<Function<Stat, ObjectFilter>> COMPARED = sequence(
            Parser.<Amount>anyOf(
                    phrase("X").thenReturn(new Amount.X()), digits().map(value -> Amount.of(Integer.parseInt(value)))),
            phrase("or")
                    .then(Parser.anyOf(
                            phrase("greater").thenReturn(Comparison.AT_LEAST),
                            phrase("less").thenReturn(Comparison.AT_MOST)))
                    .orElse(Comparison.EQUAL),
            (value, comparison) -> stat -> new ObjectFilter.WithStat(stat, comparison, value));

    static final Parser<ObjectFilter> SIZE = anyOf(
            phrase("power")
                    .then(anyOf(
                            phrase("greater than the number of cards in your hand")
                                    .thenReturn(new ObjectFilter.WithStat(
                                            Stat.POWER,
                                            Comparison.GREATER,
                                            new Amount.Count(new Objects(
                                                    new PlayerZone.Hand(new Selection.You()),
                                                    new ObjectFilter.Any())))),
                            COMPARED.map(compared -> compared.apply(Stat.POWER)))),
            phrase("toughness").then(COMPARED).map(compared -> compared.apply(Stat.TOUGHNESS)),
            phrase("mana value").then(COMPARED).map(compared -> compared.apply(Stat.MANA_VALUE)));

    @Rule("607.2d")
    static final Parser<ObjectFilter> CHOSEN_VALUE = phrase("of the chosen")
            .then(anyOf(
                    phrase("color").thenReturn(new ObjectFilter.OfColor(new ColorChoice.ChosenColor())),
                    phrase("type").thenReturn(new ObjectFilter.OfSubtype(new SubtypeChoice.ChosenCreatureType()))));

    /** A counter on the object that is described, as in "with a fate counter on it". */
    @Rule("122.1")
    static final Parser<ObjectFilter> COUNTER_ON_IT =
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on it")).map(ObjectFilter.WithCounter::new);

    /** What dealt damage to the object that is described, as in "dealt damage by equipped creature this turn". */
    @Rule({"120.1", "608.2i"})
    static final Parser<ObjectFilter> DEALT_DAMAGE = phrase("dealt damage by")
            .then(Parser.<ObjectFilter>anyOf(THIS.thenReturn(ObjectFilter.self()), ATTACHED.map(ObjectFilter::among)))
            .followedBy(phrase("this turn"))
            .map(sources -> new ObjectFilter.DealtDamageBy(sources, Period.THIS_TURN));

    /**
     * The end of a range that the object is at, among the objects that the words before describe: "with the lowest mana
     * value", after "with the". Those words are added when the whole description is known.
     */
    @Rule({"109.2", "202.3"})
    static final Parser<ObjectFilter> EXTREME = sequence(
            Parser.anyOf(
                    phrase("lowest").thenReturn(Extreme.LOWEST),
                    phrase("greatest").thenReturn(Extreme.GREATEST)),
            stat(),
            (extreme, stat) -> new ObjectFilter.WithExtreme(extreme, stat, new ObjectFilter.Any()));

    /** One of several subtypes, after the description: "that's a Soldier or a Knight". */
    @Rule("205.3")
    static final Parser<ObjectFilter> THATS = string("that's")
            .then(Lists.orList(Words.ARTICLE.then(Types.SUBTYPE).<ObjectFilter>map(ObjectFilter.OfSubtype::new)))
            .map(Nouns::oneOf);

    /** The name that an object has in common with the card that an ability linked to this one exiled. */
    @Rule({"201.2a", "607.2a"})
    static final Parser<ObjectFilter> NAME_OF_EXILED = phrase("same name as")
            .then(phrase("the exiled card"))
            .thenReturn(new ObjectFilter.SharesWith(Characteristic.NAME, new Selection.Exiled()));

    /** A color, or a color or the mana value, that an object has in common with that card, after "that". */
    @Rule({"109.3", "202.3", "607.2a"})
    static final Parser<ObjectFilter> SHARES_WITH_EXILED = phrase("shares a color")
            .then(phrase("or mana value")
                    .thenReturn(List.of(Characteristic.COLOR, Characteristic.MANA_VALUE))
                    .orElse(List.of(Characteristic.COLOR)))
            .followedBy(phrase("with"))
            .followedBy(phrase("the exiled card"))
            .map(characteristics -> oneOf(characteristics.stream()
                    .<ObjectFilter>map(shared -> new ObjectFilter.SharesWith(shared, new Selection.Exiled()))
                    .toList()));

    /** What an object has in common with the card that an ability linked to this one exiled. */
    @Rule({"109.3", "201.2a", "607.2a"})
    static final Parser<ObjectFilter> LIKE_EXILED =
            anyOf(phrase("with the").then(NAME_OF_EXILED), phrase("that").then(SHARES_WITH_EXILED));

    /** What objects are described with, after "with": the end of a range, a name, a counter, a size or a keyword. */
    static final Parser<ObjectFilter> WITH = anyOf(
            phrase("the").then(anyOf(EXTREME, NAME_OF_EXILED)),
            phrase("a").then(COUNTER_ON_IT),
            SIZE,
            Keywords.SIMPLE.map(ObjectFilter.WithKeyword::new));

    static final Parser<ObjectFilter> SUFFIX = anyOf(
            DEALT_DAMAGE,
            phrase("on the battlefield").thenReturn(new ObjectFilter.Any()),
            THATS,
            phrase("other than").then(THIS).thenReturn(new ObjectFilter.Other(new Selection.This())),
            phrase("that")
                    .then(anyOf(
                            SHARES_WITH_EXILED,
                            phrase("attacked this turn")
                                    .thenReturn(new ObjectFilter.Did(
                                            new EventPattern.Attack(new ObjectFilter.Any()), Period.THIS_TURN)))),
            phrase("attacking you").thenReturn(new ObjectFilter.AttackingPlayers(new Selection.You())),
            CHOSEN_VALUE,
            phrase("with").then(WITH),
            phrase("without")
                    .then(Parser.<ObjectFilter>anyOf(
                            phrase("a").then(COUNTER_ON_IT), Keywords.SIMPLE.map(ObjectFilter.WithKeyword::new)))
                    .map(ObjectFilter.Not::new),
            phrase("you")
                    .then(Parser.<ObjectFilter>anyOf(
                            phrase("control").thenReturn(new ObjectFilter.ControlledBy(new Selection.You())),
                            phrase("own").thenReturn(new ObjectFilter.OwnedBy(new Selection.You())),
                            phrase("don't control")
                                    .thenReturn(
                                            new ObjectFilter.Not(new ObjectFilter.ControlledBy(new Selection.You()))))),
            phrase("an opponent controls", "your opponents control")
                    .thenReturn(new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS))));

    /** A zone of "you", after "from" or "in". */
    @Rule("109.2a")
    static final Parser<Location> YOUR_ZONE = phrase("your")
            .then(Parser.<Location>anyOf(
                    phrase("graveyard").thenReturn(new PlayerZone.Graveyard(new Selection.You())),
                    phrase("hand").thenReturn(new PlayerZone.Hand(new Selection.You())),
                    phrase("library").thenReturn(new PlayerZone.Library(new Selection.You()))));

    /** Where cards are, when they are not permanents or spells. Only targets can be said to be in a single zone. */
    @Rule({"109.2a", "115.1"})
    static final Parser<Noun> CARD_PLACE = Parser.anyOf(
            phrase("from")
                    .then(Parser.anyOf(
                            YOUR_ZONE.map(zone -> new Noun(new ObjectFilter.Any(), zone)),
                            phrase("a")
                                    .then(Parser.anyOf(
                                            phrase("graveyard")
                                                    .thenReturn(new Noun(new ObjectFilter.Any(), Zone.GRAVEYARD)),
                                            phrase("single graveyard")
                                                    .thenReturn(
                                                            new Noun(new ObjectFilter.Any(), Zone.GRAVEYARD, true)))))),
            phrase("in")
                    .then(Parser.<Location>anyOf(
                            YOUR_ZONE, phrase("all graveyards").thenReturn(Zone.GRAVEYARD)))
                    .map(zone -> new Noun(new ObjectFilter.Any(), zone)));

    /** What comes before "card", "spell" or the qualities of permanents, so that it is read once for all of them. */
    static final Parser<Description> DESCRIPTION = Parser.anyOf(
            sequence(ADJECTIVE.optionallyFollowedBy(",").atLeastOnce(), HEAD.optional(), Description::of),
            HEAD.map(head -> new Description(head, true)));

    /**
     * The name of a card after "named". Every word of it begins with a capital letter here: a name with a word that
     * does not is not read.
     */
    @Rule({"201.2", "201.3"})
    static final Parser<ObjectFilter> NAMED = phrase("named")
            .then(Parser.literally(
                            Parser.one(Character::isUpperCase, "a name"),
                            Parser.zeroOrMore(CharPredicate.WORD.or('\'').or('-'), "a name"))
                    .source()
                    .atLeastOnce())
            .map(words -> new ObjectFilter.WithName(new Named(String.join(" ", words))));

    /** What cards are like, after the word "card". */
    static final Parser<ObjectFilter> CARD_QUALITY =
            anyOf(CHOSEN_VALUE, NAMED, phrase("with").then(SIZE));

    /** Cards that words before "card" describe, without the zone that they are in. */
    static final Parser<ObjectFilter> DESCRIBED_CARD = DESCRIPTION
            .followedBy(CARD_WORD)
            .map(description -> description.of(Described.CARDS))
            .optionallyFollowedBy(CARD_QUALITY, (filter, more) -> allOf(List.of(filter, more)));

    /** Cards, without the zone that they are in. */
    static final Parser<ObjectFilter> CARD =
            anyOf(DESCRIBED_CARD, CARD_WORD.then(CARD_QUALITY.orElse(new ObjectFilter.Any())));

    /** What spells are like, where the words around it already say that they are spells. */
    @Rule("109.2b")
    static final Parser<ObjectFilter> KIND_OF_SPELL = anyOf(
            DESCRIPTION.followedBy(SPELL_WORD).map(description -> description.of(Described.SPELLS)),
            SPELL_WORD.thenReturn(new ObjectFilter.Any()));

    @Rule("109.2b")
    static final Parser<ObjectFilter> SPELL = anyOf(
            DESCRIPTION
                    .followedBy(SPELL_WORD)
                    .map(description -> description.of(Described.SPELLS))
                    .map(Nouns::spell),
            SPELL_WORD.thenReturn(ObjectFilter.State.SPELL));

    /** Permanents: a description, and the qualities that follow it. */
    static final Parser<ObjectFilter> PERMANENT = sequence(DESCRIPTION, SUFFIX.zeroOrMore(), Nouns::permanents)
            .suchThat(Optional::isPresent, "a clear description of permanents")
            .map(Optional::orElseThrow);

    /**
     * Permanents or spells: the noun that follows the description decides. "Spell" makes it one of spells, and anything
     * else one of permanents, with the qualities that follow it.
     */
    @Rule({"109.2", "109.2b"})
    static final Parser<Group> PERMANENT_OR_SPELL = Parser.anyOf(
            sequence(
                            DESCRIPTION,
                            SPELL_WORD
                                    .<Function<Description, Optional<Group>>>thenReturn(before ->
                                            Optional.of(new Group(Described.SPELLS, before.of(Described.SPELLS))))
                                    .or(SUFFIX.zeroOrMore()
                                            .map(suffixes -> before -> permanents(before, suffixes)
                                                    .map(filter -> new Group(Described.PERMANENTS, filter)))),
                            (before, noun) -> noun.apply(before))
                    .suchThat(Optional::isPresent, "a clear description of permanents")
                    .map(Optional::orElseThrow),
            SPELL_WORD.thenReturn(new Group(Described.SPELLS, new ObjectFilter.Any())));

    /**
     * Permanents or cards: the noun that follows the description decides. "Card" makes it one of cards, and anything
     * else one of permanents, with the qualities that follow it.
     */
    @Rule("109.2")
    static final Parser<Group> PERMANENT_OR_CARD = Parser.anyOf(
            sequence(
                            DESCRIPTION,
                            CARD_WORD
                                    .then(CARD_QUALITY.optional())
                                    .<Function<Description, Optional<Group>>>map(quality -> before -> Optional.of(
                                            new Group(Described.CARDS, cards(before.of(Described.CARDS), quality))))
                                    .or(SUFFIX.zeroOrMore()
                                            .map(suffixes -> before -> permanents(before, suffixes)
                                                    .map(filter -> new Group(Described.PERMANENTS, filter)))),
                            (before, noun) -> noun.apply(before))
                    .suchThat(Optional::isPresent, "a clear description of permanents")
                    .map(Optional::orElseThrow),
            CARD_WORD
                    .then(CARD_QUALITY.orElse(new ObjectFilter.Any()))
                    .map(filter -> new Group(Described.CARDS, filter)));

    /** What makes the description before it one of spells. */
    static final Parser<Function<Description, Noun>> SPELL_NOUN = SPELL_WORD
            .<Function<Description, Noun>>thenReturn(
                    description -> new Noun(spell(description.of(Described.SPELLS)), Zone.STACK))
            .optionallyFollowedBy(
                    phrase("with a single target").thenReturn(new ObjectFilter.WithSingleTarget()),
                    (noun, single) -> description -> noun.apply(description).with(single));

    /** What cards are like and where they are, after the word "card", which makes the description one of cards. */
    static final Parser<Function<Description, Noun>> CARDS_IN_PLACE = sequence(
            anyOf(CHOSEN_VALUE, NAMED, phrase("with").then(SIZE)).zeroOrMore(),
            CARD_PLACE,
            (chosen, place) ->
                    description -> place.with(allOf(List.of(description.of(Described.CARDS), allOf(chosen)))));

    /** What makes the description before it one of spells or cards. */
    static final Parser<Function<Description, Noun>> SPELL_OR_CARD =
            Parser.anyOf(SPELL_NOUN, CARD_WORD.then(CARDS_IN_PLACE));

    /** An ability on the stack, and what its source is like: "activated ability from an artifact source". */
    @Rule({"113.3b", "113.7"})
    static final Parser<Noun> ABILITY = phrase("activated ability")
            .then(phrase("from")
                    .then(Words.ARTICLE)
                    .then(TYPE)
                    .followedBy(phrase("source"))
                    .<ObjectFilter>map(type -> new ObjectFilter.FromSource(new ObjectFilter.OfType(type)))
                    .orElse(new ObjectFilter.Any()))
            .map(source -> new Noun(allOf(List.of(ObjectFilter.State.ACTIVATED_ABILITY, source)), Zone.STACK));

    static final Parser<Noun> NOUN = anyOf(described(DESCRIPTION, Description.NONE), ABILITY);

    /** A description that does not begin with "other". */
    static final Parser<Description> DESCRIPTION_BUT_OTHER = Parser.anyOf(
            sequence(
                    ADJECTIVE_BUT_OTHER.optionallyFollowedBy(","),
                    ADJECTIVE.optionallyFollowedBy(",").zeroOrMore(),
                    HEAD.optional(),
                    (first, more, head) -> Description.of(
                            Stream.concat(Stream.of(first), more.stream()).toList(), head)),
            HEAD.map(head -> new Description(head, true)));

    /** Objects whose description does not begin with "other": what follows "each" when it is not "each other". */
    static final Parser<Noun> NOUN_BUT_OTHER = anyOf(described(DESCRIPTION_BUT_OTHER, Description.NONE), ABILITY);

    /** Objects that words after an adjective describe, which is read before them: "other" before "green creatures". */
    static final Parser<Function<UnaryOperator<Description>, Noun>> DESCRIBED_AFTER_ADJECTIVE = sequence(
                    DESCRIPTION,
                    SPELL_OR_CARD
                            .<Function<Description, Optional<Noun>>>map(
                                    noun -> before -> Optional.of(noun.apply(before)))
                            .or(SUFFIX.zeroOrMore()
                                    .map(suffixes -> before -> permanents(before, suffixes)
                                            .map(filter -> new Noun(filter, Zone.BATTLEFIELD)))),
                    (before, noun) -> (Function<UnaryOperator<Description>, Optional<Noun>>)
                            adjective -> noun.apply(adjective.apply(before)))
            .suchThat(noun -> noun.apply(UnaryOperator.identity()).isPresent(), "a clear description of objects")
            .map(noun -> adjective -> noun.apply(adjective).orElseThrow());

    /**
     * The rest of a description of objects that begins with an adjective, which is read before it. The words after the
     * description can say what that adjective means, so the noun is a function of what it adds.
     */
    static final Parser<Function<UnaryOperator<Description>, Noun>> NOUN_AFTER_ADJECTIVE = Parser.anyOf(
            DESCRIBED_AFTER_ADJECTIVE,
            SPELL_OR_CARD.map(noun -> adjective -> noun.apply(adjective.apply(Description.NONE))));

    /**
     * The rest of a description of objects that begins with "other", when the word "card" does not follow "other" at
     * once: other words can follow "other cards".
     */
    static final Parser<Noun> NOUN_AFTER_OTHER_BUT_CARDS = Parser.anyOf(
            DESCRIBED_AFTER_ADJECTIVE.map(noun -> noun.apply(description -> description.after(OTHER))),
            SPELL_NOUN.map(noun -> noun.apply(Description.NONE.after(OTHER))));

    /** The rest of a description of objects that begins with "other", which is read before it. */
    static final Parser<Noun> NOUN_AFTER_OTHER =
            NOUN_AFTER_ADJECTIVE.map(noun -> noun.apply(description -> description.after(OTHER)));

    private Nouns() {}

    /**
     * Objects that are described: permanents, spells or cards.
     *
     * @param description the words before a possible "card" or "spell"
     * @param none the description of cards and spells that have no such words
     */
    private static Parser<Noun> described(Parser<Description> description, Description none) {
        return anyOf(
                sequence(
                                description,
                                SPELL_OR_CARD
                                        .<Function<Description, Optional<Noun>>>map(
                                                noun -> before -> Optional.of(noun.apply(before)))
                                        .or(SUFFIX.zeroOrMore()
                                                .map(suffixes -> before -> permanents(before, suffixes)
                                                        .map(filter -> new Noun(filter, Zone.BATTLEFIELD)))),
                                (before, noun) -> noun.apply(before))
                        .suchThat(Optional::isPresent, "a clear description of objects")
                        .map(Optional::orElseThrow),
                SPELL_OR_CARD.map(noun -> noun.apply(none)));
    }

    /** Returns cards that are described, with what the words after "card" say of them. */
    private static ObjectFilter cards(ObjectFilter description, Optional<ObjectFilter> quality) {
        return quality.map(more -> allOf(List.of(description, more))).orElse(description);
    }

    private static ObjectFilter spell(ObjectFilter filter) {
        return allOf(List.of(ObjectFilter.State.SPELL, filter));
    }

    /** Returns what is described, or nothing if the words describe no permanents, or if they are not clear. */
    private static Optional<ObjectFilter> permanents(Description description, List<ObjectFilter> qualities) {
        var filter = description.of(Described.PERMANENTS);
        return description.hasHead() && isClear(filter, qualities)
                ? Optional.of(compared(filter, qualities))
                : Optional.empty();
    }

    /**
     * Returns the description with its qualities. An object "with the lowest" number is compared with the objects that
     * the rest of the description is of, and it is one of them, so the rest is said only there.
     */
    @Rule("109.2")
    private static ObjectFilter compared(ObjectFilter description, List<ObjectFilter> qualities) {
        var extremes = qualities.stream()
                .filter(ObjectFilter.WithExtreme.class::isInstance)
                .map(ObjectFilter.WithExtreme.class::cast)
                .toList();
        if (extremes.isEmpty()) {
            return allOf(List.of(description, allOf(qualities)));
        }
        if (extremes.size() > 1) {
            throw new UnclearTextException("Objects are compared in two ways");
        }
        var others = qualities.stream()
                .filter(quality -> !(quality instanceof ObjectFilter.WithExtreme))
                .toList();
        var extreme = extremes.getFirst();
        return new ObjectFilter.WithExtreme(
                extreme.extreme(), extreme.stat(), allOf(List.of(description, allOf(others))));
    }

    /**
     * Returns whether the qualities at the end can only belong to the whole description. In "artifact or creature with
     * flying", only the creature needs flying, but in "Elf or Goblin with flying" it could be both, and nothing in the
     * text tells which of these it is. Every object has a mana value, so that one always belongs to all alternatives.
     */
    @Rule({"202.3", "208.3"})
    private static boolean isClear(ObjectFilter description, List<ObjectFilter> qualities) {
        return !endsWithAlternatives(description) || qualities.stream().noneMatch(Nouns::isOfCreatures);
    }

    /** Adjectives come first, so that the alternatives in "attacking or blocking creature" are not at the end. */
    private static boolean endsWithAlternatives(ObjectFilter filter) {
        return filter instanceof ObjectFilter.AnyOf
                || (filter instanceof ObjectFilter.AllOf(var filters)
                        && filters.getLast() instanceof ObjectFilter.AnyOf);
    }

    private static boolean isOfCreatures(ObjectFilter suffix) {
        return switch (suffix) {
            case ObjectFilter.WithKeyword _, ObjectFilter.Not(ObjectFilter.WithKeyword _) -> true;
            case ObjectFilter.WithStat size -> size.stat() != Stat.MANA_VALUE;
            case ObjectFilter.WithExtreme extreme -> extreme.stat() != Stat.MANA_VALUE;
            default -> false;
        };
    }

    static ObjectFilter allOf(List<ObjectFilter> filters) {
        var parts = filters.stream()
                .flatMap(filter -> filter instanceof ObjectFilter.AllOf(var inner) ? inner.stream() : Stream.of(filter))
                .filter(filter -> !(filter instanceof ObjectFilter.Any))
                .toList();
        return switch (parts.size()) {
            case 0 -> new ObjectFilter.Any();
            case 1 -> parts.getFirst();
            default -> new ObjectFilter.AllOf(parts);
        };
    }

    static ObjectFilter oneOf(List<ObjectFilter> filters) {
        return filters.size() == 1 ? filters.getFirst() : new ObjectFilter.AnyOf(filters);
    }

    private static ObjectFilter ofTypes(CardType... types) {
        return new ObjectFilter.AnyOf(
                Stream.of(types).<ObjectFilter>map(ObjectFilter.OfType::new).toList());
    }

    private static Parser<Stat> stat() {
        return Parser.anyOf(
                phrase("power").thenReturn(Stat.POWER),
                phrase("toughness").thenReturn(Stat.TOUGHNESS),
                phrase("mana value").thenReturn(Stat.MANA_VALUE));
    }

    /** What a description is of, which the noun after it says: "card", "spell", or nothing for permanents. */
    enum Described {
        PERMANENTS,
        CARDS,
        SPELLS
    }

    /**
     * Permanents, spells or cards that are described.
     *
     * @param described which of them
     * @param filter the description
     */
    record Group(Described described, ObjectFilter filter) {}

    /**
     * The words before a possible "card" or "spell".
     *
     * @param meaning what they mean, once the noun after them says what they describe
     * @param hasHead whether there is a type after the adjectives, as only cards and spells can do without
     */
    record Description(Function<Described, ObjectFilter> meaning, boolean hasHead) {
        /** No words at all. */
        static final Description NONE = new Description(_ -> new ObjectFilter.Any(), false);

        static Description of(List<ObjectFilter> adjectives, Optional<Function<Described, ObjectFilter>> head) {
            return new Description(
                    described -> allOf(
                            Stream.concat(adjectives.stream(), head.stream().map(type -> type.apply(described)))
                                    .toList()),
                    head.isPresent());
        }

        ObjectFilter of(Described described) {
            return meaning.apply(described);
        }

        /** Returns this description after an adjective that was read before it. */
        Description after(ObjectFilter adjective) {
            return new Description(described -> allOf(List.of(adjective, meaning.apply(described))), hasHead);
        }
    }
}
