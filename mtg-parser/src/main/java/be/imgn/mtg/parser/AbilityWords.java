package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The words before a dash that have no rules meaning. */
@Rule("207.2c")
final class AbilityWords {
    static final List<String> ALL = List.of(
            "adamant",
            "addendum",
            "alliance",
            "battalion",
            "battlefront",
            "bloodrush",
            "celebration",
            "channel",
            "chroma",
            "cohort",
            "constellation",
            "converge",
            "council's dilemma",
            "coven",
            "delirium",
            "descend 4",
            "descend 8",
            "disappear",
            "domain",
            "eerie",
            "eminence",
            "enrage",
            "fateful hour",
            "fathomless descent",
            "federation",
            "ferocious",
            "flurry",
            "formidable",
            "grandeur",
            "hellbent",
            "heroic",
            "imprint",
            "infusion",
            "inspired",
            "join forces",
            "kinship",
            "landfall",
            "lieutenant",
            "magecraft",
            "metalcraft",
            "morbid",
            "opus",
            "pack tactics",
            "paradox",
            "parley",
            "radiance",
            "raid",
            "rally",
            "renew",
            "repartee",
            "revolt",
            "rulebreaker",
            "secret council",
            "seek out",
            "spell mastery",
            "strange new worlds",
            "strive",
            "survival",
            "sweep",
            "tempting offer",
            "threshold",
            "undergrowth",
            "valiant",
            "vivid",
            "void",
            "will of the council");

    /**
     * An ability word and its dash. The words that begin in the same way, "Descend 4" and "Descend 8", share their
     * first word.
     */
    static final Parser<String> PREFIX = Words.named(
                    ALL.stream()
                            .flatMap(word -> Stream.of(word, capitalised(word)))
                            .collect(Collectors.toMap(word -> word, word -> word)),
                    Words::phrase)
            .followedBy("—");

    private AbilityWords() {}

    private static String capitalised(String word) {
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }
}
