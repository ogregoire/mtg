package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Lists.unionList;
import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.stream.Stream;

/** Descriptions of objects, such as "nonblack creature with flying you control". */
@Rule("109.2")
final class Nouns {
    static final Parser<Color> COLOR = anyOf(
            opening("white").thenReturn(Color.WHITE),
            opening("blue").thenReturn(Color.BLUE),
            opening("black").thenReturn(Color.BLACK),
            opening("red").thenReturn(Color.RED),
            opening("green").thenReturn(Color.GREEN));

    static final Parser<CardType> TYPE = anyOf(
            opening("artifacts").or(opening("artifact")).thenReturn(CardType.ARTIFACT),
            opening("creatures").or(opening("creature")).thenReturn(CardType.CREATURE),
            opening("enchantments").or(opening("enchantment")).thenReturn(CardType.ENCHANTMENT),
            opening("instants").or(opening("instant")).thenReturn(CardType.INSTANT),
            opening("lands").or(opening("land")).thenReturn(CardType.LAND),
            opening("planeswalkers").or(opening("planeswalker")).thenReturn(CardType.PLANESWALKER),
            opening("sorceries").or(opening("sorcery")).thenReturn(CardType.SORCERY));

    static final Parser<Supertype> SUPERTYPE = anyOf(
            phrase("basic").thenReturn(Supertype.BASIC),
            phrase("legendary").thenReturn(Supertype.LEGENDARY),
            phrase("snow").thenReturn(Supertype.SNOW));

    static final Parser<ObjectFilter> STATE = anyOf(
            phrase("attacking or blocking")
                    .thenReturn(
                            new ObjectFilter.AnyOf(List.of(ObjectFilter.State.ATTACKING, ObjectFilter.State.BLOCKING))),
            opening("attacking").thenReturn(ObjectFilter.State.ATTACKING),
            phrase("blocking").thenReturn(ObjectFilter.State.BLOCKING),
            phrase("untapped").thenReturn(new ObjectFilter.Not(ObjectFilter.State.TAPPED)),
            phrase("tapped").thenReturn(ObjectFilter.State.TAPPED),
            phrase("nontoken").thenReturn(new ObjectFilter.Not(ObjectFilter.State.TOKEN)));

    static final Parser<ObjectFilter> QUALITY = Parser.<ObjectFilter>anyOf(
            COLOR.map(ObjectFilter.OfColor::new),
            SUPERTYPE.map(ObjectFilter.OfSupertype::new),
            TYPE.map(ObjectFilter.OfType::new));

    static final Parser<ObjectFilter> ADJECTIVE = Parser.<ObjectFilter>anyOf(
            opening("other").thenReturn(new ObjectFilter.Not(ObjectFilter.self())),
            phrase("another").thenReturn(new ObjectFilter.Not(ObjectFilter.self())),
            STATE,
            anyOf("non", "Non").then(QUALITY).map(ObjectFilter.Not::new),
            COLOR.map(ObjectFilter.OfColor::new),
            SUPERTYPE.map(ObjectFilter.OfSupertype::new));

    static final Parser<String> SPELL_WORD = phrase("spells", "spell");
    static final Parser<String> CARD_WORD = phrase("cards", "card");

    /** On the battlefield, everything is a permanent, but only some types of cards and spells can become one. */
    @Rule({"110.4a", "110.4b"})
    static final Parser<ObjectFilter> PERMANENTS = anyOf(
            phrase("permanents", "permanent")
                    .notFollowedBy(anyOf(SPELL_WORD, CARD_WORD), "card or spell")
                    .thenReturn(new ObjectFilter.Any()),
            phrase("permanent")
                    .notFollowedBy(SPELL_WORD, "spell")
                    .thenReturn(ofTypes(
                            CardType.ARTIFACT,
                            CardType.BATTLE,
                            CardType.CREATURE,
                            CardType.ENCHANTMENT,
                            CardType.LAND,
                            CardType.PLANESWALKER)),
            phrase("permanent")
                    .thenReturn(ofTypes(
                            CardType.ARTIFACT,
                            CardType.BATTLE,
                            CardType.CREATURE,
                            CardType.ENCHANTMENT,
                            CardType.PLANESWALKER)));

    /** Card types and subtypes that belong together, as in "artifact creature" and "Elf creature". */
    static final Parser<ObjectFilter> TYPES = anyOf(
            PERMANENTS,
            Parser.<ObjectFilter>anyOf(
                            TYPE.map(ObjectFilter.OfType::new), Types.SUBTYPE_NOUN.map(ObjectFilter.OfSubtype::new))
                    .atLeastOnce()
                    .map(Nouns::allOf));

    static final Parser<ObjectFilter> HEAD = unionList(TYPES).map(Nouns::oneOf);

    static final Parser<ObjectFilter> SIZE = anyOf(
            phrase("power greater than the number of cards in your hand")
                    .thenReturn(new ObjectFilter.WithStat(
                            Stat.POWER,
                            Comparison.GREATER,
                            new Amount.Count(new Objects(Zone.HAND, new ObjectFilter.OwnedBy(new Selection.You()))))),
            sequence(stat(), digits(), comparison(), Nouns::withStat),
            sequence(stat(), digits(), (stat, value) -> withStat(stat, value, Comparison.EQUAL)));

    @Rule("607.2d")
    static final Parser<ObjectFilter> CHOSEN_VALUE = anyOf(
            phrase("of the chosen color").thenReturn(new ObjectFilter.OfChosen(Characteristic.COLOR)),
            phrase("of the chosen type").thenReturn(new ObjectFilter.OfChosen(Characteristic.CREATURE_TYPE)));

    static final Parser<ObjectFilter> SUFFIX = anyOf(
            phrase("on the battlefield").thenReturn(new ObjectFilter.Any()),
            phrase("that attacked this turn")
                    .thenReturn(
                            new ObjectFilter.Did(new EventPattern.Attack(new ObjectFilter.Any()), Period.THIS_TURN)),
            phrase("attacking you").thenReturn(new ObjectFilter.AttackingPlayers(new Selection.You())),
            CHOSEN_VALUE,
            phrase("with").then(anyOf(SIZE, Keywords.SIMPLE.map(ObjectFilter.WithKeyword::new))),
            phrase("without")
                    .then(Keywords.SIMPLE)
                    .map(ObjectFilter.WithKeyword::new)
                    .map(ObjectFilter.Not::new),
            phrase("you control").thenReturn(new ObjectFilter.ControlledBy(new Selection.You())),
            phrase("you don't control")
                    .thenReturn(new ObjectFilter.Not(new ObjectFilter.ControlledBy(new Selection.You()))),
            phrase("an opponent controls", "your opponents control")
                    .thenReturn(new ObjectFilter.ControlledBy(new Selection.Each(PlayerGroup.OPPONENTS))));

    /** Where cards are, when they are not permanents or spells. */
    @Rule("109.2a")
    static final Parser<Noun> CARD_ZONE = anyOf(
            phrase("from your graveyard", "in your graveyard").thenReturn(yours(Zone.GRAVEYARD)),
            phrase("from your hand", "in your hand").thenReturn(yours(Zone.HAND)),
            phrase("from a graveyard", "in all graveyards")
                    .thenReturn(new Noun(new ObjectFilter.Any(), Zone.GRAVEYARD)));

    static final Parser<ObjectFilter> DESCRIBED = anyOf(
            sequence(
                    ADJECTIVE.optionallyFollowedBy(",").atLeastOnce(),
                    HEAD,
                    (adjectives, head) -> allOf(
                            Stream.concat(adjectives.stream(), Stream.of(head)).toList())),
            HEAD);

    /** Cards, without the zone that they are in. */
    static final Parser<ObjectFilter> CARD = anyOf(
                    anyOf(DESCRIBED, ADJECTIVE.atLeastOnce().map(Nouns::allOf)).followedBy(CARD_WORD),
                    CARD_WORD.thenReturn(new ObjectFilter.Any()))
            .optionallyFollowedBy(CHOSEN_VALUE, (filter, chosen) -> allOf(List.of(filter, chosen)));

    @Rule("109.2b")
    static final Parser<ObjectFilter> SPELL = anyOf(
            anyOf(DESCRIBED, ADJECTIVE.atLeastOnce().map(Nouns::allOf))
                    .followedBy(SPELL_WORD)
                    .map(filter -> allOf(List.of(ObjectFilter.State.SPELL, filter))),
            SPELL_WORD.thenReturn(ObjectFilter.State.SPELL));

    /** Permanents. A description that goes on with "card" or "spell" is not one of permanents. */
    static final Parser<ObjectFilter> PERMANENT = sequence(
                    DESCRIBED.notFollowedBy(anyOf(SPELL_WORD, CARD_WORD), "card or spell"),
                    SUFFIX.zeroOrMore(),
                    (filter, suffixes) ->
                            Stream.concat(Stream.of(filter), suffixes.stream()).toList())
            .suchThat(Nouns::isClear, "a quality that belongs to all alternatives")
            .map(filters -> filters.stream()
                    .reduce((filter, suffix) -> allOf(List.of(filter, suffix)))
                    .orElseThrow());

    static final Parser<Noun> NOUN = anyOf(
            PERMANENT.map(filter -> new Noun(filter, Zone.BATTLEFIELD)),
            SPELL.optionallyFollowedBy(
                            phrase("with a single target").thenReturn(new ObjectFilter.WithSingleTarget()),
                            (filter, single) -> allOf(List.of(filter, single)))
                    .map(filter -> new Noun(filter, Zone.STACK)),
            sequence(CARD, CARD_ZONE, (filter, zone) -> new Noun(allOf(List.of(filter, zone.filter())), zone.zone())));

    private Nouns() {}

    /**
     * Returns whether the qualities at the end can only belong to the whole description. In "artifact or creature with
     * flying", only the creature needs flying, but in "Elf or Goblin with flying" it could be both, and nothing in the
     * text tells which of these it is. Every object has a mana value, so that one always belongs to all alternatives.
     */
    @Rule({"202.3", "208.3"})
    private static boolean isClear(List<ObjectFilter> parts) {
        return !endsWithAlternatives(parts.getFirst()) || parts.stream().skip(1).noneMatch(Nouns::isOfCreatures);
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

    private static Noun yours(Zone zone) {
        return new Noun(new ObjectFilter.OwnedBy(new Selection.You()), zone);
    }

    private static Parser<Stat> stat() {
        return Parser.anyOf(
                phrase("power").thenReturn(Stat.POWER),
                phrase("toughness").thenReturn(Stat.TOUGHNESS),
                phrase("mana value").thenReturn(Stat.MANA_VALUE));
    }

    private static Parser<Comparison> comparison() {
        return Parser.anyOf(
                phrase("or greater").thenReturn(Comparison.AT_LEAST),
                phrase("or less").thenReturn(Comparison.AT_MOST));
    }

    private static ObjectFilter withStat(Stat stat, String value, Comparison comparison) {
        return new ObjectFilter.WithStat(stat, comparison, Amount.of(Integer.parseInt(value)));
    }
}
