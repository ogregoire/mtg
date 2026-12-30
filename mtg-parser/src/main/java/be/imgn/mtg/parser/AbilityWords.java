package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import com.google.common.labs.parse.Parser;
import java.util.Comparator;
import java.util.List;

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

    /** An ability word and its dash. */
    static final Parser<String> PREFIX = ALL.stream()
            .sorted(Comparator.comparingInt(String::length).reversed())
            .map(Words::opening)
            .collect(Parser.or())
            .followedBy("—");

    private AbilityWords() {}
}
