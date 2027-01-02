package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.consecutive;
import static com.google.common.labs.parse.Parser.quotedBy;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.TypeLine;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Compares the words that add nothing to the model with the rest of the card, such as "creature" in "enchanted
 * creature", because a card that contradicts itself is not understood.
 */
@Rule({"109.2", "201.5", "301.5a", "303.4b"})
final class Wording {
    private static final Parser<Optional<Mention>> MENTION = anyOf(
                    opening("this")
                            .then(anyOf(
                                    Nouns.TYPE.map(Mention.This::new),
                                    phrase("Aura").thenReturn(new Mention.ThisAura()),
                                    phrase("Equipment").thenReturn(new Mention.ThisEquipment()),
                                    phrase("permanent").thenReturn(new Mention.ThisPermanent()))),
                    opening("enchanted").then(Nouns.TYPE.atLeastOnce()).map(Mention.Enchanted::new),
                    opening("equipped").then(phrase("creature")).thenReturn(new Mention.Equipped()),
                    opening("all").then(Nouns.TYPE).map(Mention.All::new),
                    opening("target").then(Nouns.TYPE).map(Mention.All::new),
                    anyOf(phrase("that's still a", "that's still an"), phrase("They're still"))
                            .then(Nouns.TYPE)
                            .map(Mention.Still::new))
            .map(Optional::of);

    /** The rest of the text. Reminder text is left out, and in quotes, "this" is another object. */
    private static final Parser<Optional<Mention>> OTHER = anyOf(
                    quotedBy("(", ")"),
                    quotedBy("\"", "\""),
                    string("\n"),
                    consecutive(character -> character != ' ' && character != '\n', "a word"))
            .thenReturn(Optional.empty());

    /** Everything in a text that must agree with the rest of the card. */
    static final Parser<List<Mention>> MENTIONS = anyOf(MENTION, OTHER)
            .atLeastOnce()
            .map(all -> all.stream().flatMap(Optional::stream).toList());

    private Wording() {}

    /**
     * Checks the words of a card.
     *
     * @throws UnclearTextException if a word contradicts the rest of the card
     */
    static void check(List<Mention> mentions, TypeLine types, List<WrittenAbility> abilities) {
        var subject = Optional.<CardType>empty();
        for (var mention : mentions) {
            var agrees = switch (mention) {
                case Mention.This(var type) -> types.cardTypes().contains(type);
                case Mention.ThisAura _ -> types.subtypes().contains(EnchantmentType.AURA);
                case Mention.ThisEquipment _, Mention.Equipped _ ->
                    types.subtypes().contains(ArtifactType.EQUIPMENT);
                case Mention.ThisPermanent _ -> types.cardTypes().stream().allMatch(Wording::isPermanentType);
                case Mention.Enchanted(var named) -> enchanted(abilities).contains(Set.copyOf(named));
                case Mention.All _ -> true;
                case Mention.Still(var type) -> subject.equals(Optional.of(type));
            };
            if (!agrees) {
                throw new UnclearTextException("The rest of the card contradicts " + mention);
            }
            var last = subject;
            subject = named(mention).or(() -> last);
        }
    }

    /** Returns the type that a mention gives to the object that the next words are about. */
    private static Optional<CardType> named(Mention mention) {
        return switch (mention) {
            case Mention.Enchanted(var named) -> Optional.of(named.getLast());
            case Mention.All(var type) -> Optional.of(type);
            case Mention.This(var type) -> Optional.of(type);
            default -> Optional.empty();
        };
    }

    @Rule("110.4a")
    private static boolean isPermanentType(CardType type) {
        return type != CardType.INSTANT && type != CardType.SORCERY;
    }

    /**
     * Returns the types of each kind of object that an Aura can enchant. "Enchant artifact creature" names one kind
     * with two types; "Enchant creature or Vehicle" names two kinds, and "enchanted creature" is one of them.
     */
    @Rule({"303.4a", "702.5a"})
    private static Set<Set<CardType>> enchanted(List<WrittenAbility> abilities) {
        return abilities.stream()
                .flatMap(ability ->
                        ability instanceof KeywordAbility.Enchant enchant && enchant.target() instanceof Objects objects
                                ? kinds(objects.filter())
                                : Stream.empty())
                .collect(Collectors.toSet());
    }

    private static Stream<Set<CardType>> kinds(ObjectFilter filter) {
        return switch (filter) {
            case ObjectFilter.OfType(var type) -> Stream.of(Set.of(type));
            case ObjectFilter.OfSubtype(Subtype subtype) -> Stream.of(Set.copyOf(subtype.cardTypes()));
            case ObjectFilter.AnyOf(var filters) -> filters.stream().flatMap(Wording::kinds);
            case ObjectFilter.AllOf(var filters) ->
                filters.stream()
                        .map(part -> kinds(part).toList())
                        .reduce(List.of(Set.of()), Wording::combined)
                        .stream();
            default -> Stream.of(Set.of());
        };
    }

    /** Returns every kind that is one of the first kinds and also one of the others. */
    private static List<Set<CardType>> combined(List<Set<CardType>> first, List<Set<CardType>> others) {
        return first.stream()
                .flatMap(kind -> others.stream()
                        .map(other ->
                                Stream.concat(kind.stream(), other.stream()).collect(Collectors.toSet())))
                .toList();
    }

    /** Words that must agree with the rest of the card. */
    sealed interface Mention {
        /** The object with the ability, as in "this creature". */
        record This(CardType type) implements Mention {}

        /** The object with the ability, as in "this Aura". */
        record ThisAura() implements Mention {}

        /** The object with the ability, as in "this Equipment". */
        record ThisEquipment() implements Mention {}

        /** What an Equipment is attached to: "equipped creature". */
        record Equipped() implements Mention {}

        /** The object with the ability, as in "this permanent". */
        record ThisPermanent() implements Mention {}

        /** What an Aura is attached to, as in "enchanted creature" and "enchanted artifact creature". */
        record Enchanted(List<CardType> types) implements Mention {}

        /** Objects of a type, as in "all lands" and "target land". */
        record All(CardType type) implements Mention {}

        /** A type that an object keeps, as in "that's still a land". */
        record Still(CardType type) implements Mention {}
    }
}
