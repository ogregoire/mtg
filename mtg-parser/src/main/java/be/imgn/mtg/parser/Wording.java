package be.imgn.mtg.parser;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Compares the words that add nothing to the model with the rest of the card, such as "creature" in "enchanted
 * creature", because a card that contradicts itself is not understood.
 */
@Rule({"109.2", "201.5", "301.5a", "303.4b"})
final class Wording {
    /** What the parsers report to while the text of a face is read. Outside of that, nothing is reported. */
    private static final ScopedValue<Mentions> READING = ScopedValue.newInstance();

    private Wording() {}

    /**
     * Reads a text, and gives what its parsers report to the mentions.
     *
     * @param mentions what receives the words that must agree with the rest of the card
     * @param read what reads the text
     * @return what was read
     */
    static <T, X extends Throwable> T reading(Mentions mentions, ScopedValue.CallableOp<T, X> read) throws X {
        return ScopedValue.where(READING, mentions).call(read);
    }

    /** A parser of words that must agree with the rest of the card, which reports them when it reads them. */
    static <T> Parser<T> reporting(Parser<T> words, Function<? super T, Optional<Mention>> mention) {
        return words.mapWithIndex((value, begin, end) -> {
            if (READING.isBound()) {
                mention.apply(value).ifPresent(found -> READING.get().mentions.put(begin, found));
            }
            return value;
        });
    }

    /** "All" or "target": a type right after it is the type of the objects that the next words are about. */
    static Parser<String> determiner(Parser<String> word) {
        return word.mapWithIndex((value, begin, end) -> {
            if (READING.isBound()) {
                READING.get().determiners.add(end);
            }
            return value;
        });
    }

    /** A card type, which is a mention when it comes right after "all" or "target". */
    static Parser<CardType> type(Parser<CardType> type) {
        return type.mapWithIndex((value, begin, end) -> {
            if (READING.isBound()) {
                READING.get().types.put(begin, value);
            }
            return value;
        });
    }

    /** An ability in full between quotes, in which "this" is another object: what it mentions is left out. */
    @Rule("113.1a")
    static <T> Parser<T> quoted(Parser<T> ability) {
        return Parser.sequence(
                string("\"").mapWithIndex((quote, begin, end) -> begin),
                ability,
                string("\"").mapWithIndex((quote, begin, end) -> begin),
                (opening, quoted, closing) -> {
                    if (READING.isBound()) {
                        READING.get().quotes.add(new Quote(opening, closing));
                    }
                    return quoted;
                });
    }

    /** Returns what "this" and a word for the object with the ability mention. */
    static Mention thisOne(String kind) {
        return switch (kind) {
            case "artifact" -> new Mention.This(CardType.ARTIFACT);
            case "creature" -> new Mention.This(CardType.CREATURE);
            case "enchantment" -> new Mention.This(CardType.ENCHANTMENT);
            case "land" -> new Mention.This(CardType.LAND);
            case "Aura" -> new Mention.ThisAura();
            case "Equipment" -> new Mention.ThisEquipment();
            case "permanent" -> new Mention.ThisPermanent();
            default -> throw new IllegalArgumentException(kind);
        };
    }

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

    /** Where an ability between quotes begins and ends in the text. */
    private record Quote(int opening, int closing) {
        boolean contains(int index) {
            return opening < index && index < closing;
        }
    }

    /**
     * The words of a text that must agree with the rest of the card, as the parsers of those words report them while
     * the text is read. A parser reports what it reads even when the alternative that it is part of fails later: the
     * words are then the same ones at the same place, so each place is kept once.
     */
    static final class Mentions {
        private final Map<Integer, Mention> mentions = new HashMap<>();
        private final Map<Integer, CardType> types = new HashMap<>();
        private final Set<Integer> determiners = new HashSet<>();
        private final List<Quote> quotes = new ArrayList<>();

        /** Returns everything that was mentioned outside of quotes, in the order of the text. */
        List<Mention> inOrder() {
            var all = new TreeMap<>(mentions);
            types.forEach((begin, type) -> {
                if (determiners.contains(begin - 1)) {
                    all.put(begin, new Mention.All(type));
                }
            });
            all.keySet().removeIf(index -> quotes.stream().anyMatch(quote -> quote.contains(index)));
            return List.copyOf(all.values());
        }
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
