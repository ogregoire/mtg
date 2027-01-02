package be.imgn.mtg.parser;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.BattleType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.PlaneswalkerType;
import be.imgn.mtg.oracle.type.SpellType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.type.TypeLine;
import com.google.common.labs.parse.Parser;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** The names of supertypes, card types and subtypes. */
@Rule("205.1")
final class Types {
    /** The subtypes whose name differs from that of the constant. */
    static final Map<Subtype, String> SUBTYPE_NAMES = Map.of(
            LandType.POWER_PLANT, "Power-Plant",
            LandType.URZAS, "Urza's",
            CreatureType.ASSEMBLY_WORKER, "Assembly-Worker",
            CreatureType.CTAN, "C'tan",
            CreatureType.EL_AURIAN, "El-Aurian",
            CreatureType.JEMHADAR, "Jem'Hadar",
            CreatureType.NAKUHL, "Na'kuhl",
            CreatureType.SHIAR, "Shi'ar",
            CreatureType.TIME_LORD, "Time Lord",
            CreatureType.VAU_NAKAT, "Vau-N'Akat");

    /** The plurals that do not simply end in an additional "s". */
    static final Map<Subtype, String> PLURALS = Map.ofEntries(
            Map.entry(CreatureType.ALLY, "Allies"),
            Map.entry(CreatureType.DWARF, "Dwarves"),
            Map.entry(CreatureType.ELF, "Elves"),
            Map.entry(CreatureType.FISH, "Fish"),
            Map.entry(CreatureType.FUNGUS, "Fungi"),
            Map.entry(CreatureType.HERO, "Heroes"),
            Map.entry(CreatureType.LEECH, "Leeches"),
            Map.entry(CreatureType.MERCENARY, "Mercenaries"),
            Map.entry(CreatureType.MOUSE, "Mice"),
            Map.entry(CreatureType.OCTOPUS, "Octopuses"),
            Map.entry(CreatureType.OX, "Oxen"),
            Map.entry(CreatureType.WEREWOLF, "Werewolves"),
            Map.entry(CreatureType.WOLF, "Wolves"));

    static final Parser<Supertype> SUPERTYPE = Arrays.stream(Supertype.values())
            .map(type -> phrase(capitalized(type)).thenReturn(type))
            .collect(Parser.or());

    static final Parser<CardType> CARD_TYPE = Arrays.stream(CardType.values())
            .map(type -> phrase(capitalized(type)).thenReturn(type))
            .collect(Parser.or());

    /** One subtype, in the singular. */
    static final Parser<Subtype> SUBTYPE = subtypes(Types::nameOf);

    /**
     * One subtype, in the plural or in the singular. The names of two words, "Time Lords" and "Time Lord", share their
     * first word.
     */
    static final Parser<Subtype> SUBTYPE_NOUN = Words.named(nouns(), Words::phrase);

    @Rule({"205.1", "205.3b"})
    static final Parser<TypeLine> TYPE_LINE = anyOf(
            sequence(SUPERTYPE.atLeastOnce(), CARD_TYPE.atLeastOnce(), subtypeList(), Types::typeLine),
            sequence(
                    CARD_TYPE.atLeastOnce(), subtypeList(), (types, subtypes) -> typeLine(List.of(), types, subtypes)));

    private Types() {}

    private static Parser<List<Subtype>>.OrEmpty subtypeList() {
        return string("—").then(SUBTYPE.atLeastOnce()).orElse(List.of());
    }

    private static TypeLine typeLine(List<Supertype> supertypes, List<CardType> types, List<Subtype> subtypes) {
        return new TypeLine(setCopy(supertypes), setCopy(types), setCopy(subtypes));
    }

    private static Stream<Subtype> all() {
        return Stream.of(
                        ArtifactType.values(),
                        BattleType.values(),
                        CreatureType.values(),
                        EnchantmentType.values(),
                        LandType.values(),
                        PlaneswalkerType.values(),
                        SpellType.values())
                .flatMap(Arrays::stream);
    }

    /** The subtype of each name, in the plural and in the singular. */
    private static Map<String, Subtype> nouns() {
        var nouns = new LinkedHashMap<String, Subtype>();
        all().forEach(type -> nouns.putIfAbsent(pluralOf(type), type));
        all().forEach(type -> nouns.putIfAbsent(nameOf(type), type));
        return nouns;
    }

    private static Parser<Subtype> subtypes(Function<Subtype, String> name) {
        return all().sorted(Comparator.comparingInt(type -> -name.apply(type).length()))
                .map(type -> phrase(name.apply(type)).thenReturn(type))
                .collect(Parser.or());
    }

    static boolean isSubtype(String text) {
        return all().anyMatch(
                        type -> nameOf(type).equals(text) || pluralOf(type).equals(text));
    }

    /** Returns whether a text is a subtype in the singular only, which never begins a sentence. */
    static boolean isSingularSubtype(String text) {
        return all().anyMatch(type -> nameOf(type).equals(text))
                && all().noneMatch(type -> pluralOf(type).equals(text));
    }

    private static String nameOf(Subtype type) {
        var name = SUBTYPE_NAMES.get(type);
        return name == null ? capitalized((Enum<?>) type) : name;
    }

    private static String pluralOf(Subtype type) {
        var plural = PLURALS.get(type);
        if (plural != null) {
            return plural;
        }
        var name = nameOf(type);
        return name.endsWith("s") ? name : name + "s";
    }

    private static String capitalized(Enum<?> constant) {
        return constant.name().charAt(0) + constant.name().substring(1).toLowerCase(Locale.ROOT);
    }
}
