package be.imgn.mtg.parser;

import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.string;

import com.google.common.labs.parse.Parser;
import com.google.mu.util.CharPredicate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** The smallest parts of the grammar. */
final class Words {
    static final Parser<String> THIS_TURN = phrase("this turn");

    /** The indefinite article, which every "a card", "an artifact" and "a +1/+1 counter" of the grammar begins with. */
    static final Parser<String> ARTICLE = phrase("a", "an");

    static final Parser<String> UNTIL_END_OF_TURN = phrase("until end of turn");

    /** "All", where a sentence can begin. A type right after it is compared with the rest of the card. */
    static final Parser<String> ALL = Wording.determiner(opening("all"));

    /** "All" within a sentence. */
    static final Parser<String> ALL_WITHIN = Wording.determiner(phrase("all"));

    /** "Target", where a sentence can begin. A type right after it is compared with the rest of the card. */
    static final Parser<String> TARGET = Wording.determiner(opening("target"));

    /** "Target" within a sentence. */
    static final Parser<String> TARGET_WITHIN = Wording.determiner(phrase("target"));

    private static final Map<String, Integer> NUMBERS = Map.of(
            "one", 1, "two", 2, "three", 3, "four", 4, "five", 5, "six", 6, "seven", 7, "eight", 8, "nine", 9, "ten",
            10);

    private Words() {}

    /** Matches words exactly, up to the end of the last one. */
    static Parser<String> phrase(String words) {
        return string(words).notImmediatelyFollowedBy(CharPredicate.WORD, "the rest of a word");
    }

    /** Matches one of several phrases, of which the longer ones are tried first. */
    static Parser<String> phrase(String first, String second, String... more) {
        return Stream.concat(Stream.of(first, second), Arrays.stream(more))
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Words::phrase)
                .collect(Parser.or());
    }

    /** Matches words that can begin a sentence. */
    static Parser<String> opening(String words) {
        var capitalised = words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
        return capitalised.equals(words) ? phrase(words) : phrase(words, capitalised);
    }

    /**
     * Matches one of several names, and returns what the name stands for. Names that begin with the same word, such as
     * "Time Lord" and "Time Lords", share that word: it is read once, before a choice among what follows it. The longer
     * names are tried first.
     *
     * @param names what each name stands for
     * @param first matches the beginning of a name, which can be a whole name
     */
    static <T> Parser<T> named(Map<String, T> names, Function<String, Parser<String>> first) {
        var byFirstWord = new LinkedHashMap<String, Map<String, T>>();
        names.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder()))
                .forEach(name -> {
                    int space = name.indexOf(' ');
                    byFirstWord
                            .computeIfAbsent(space < 0 ? name : name.substring(0, space), _ -> new LinkedHashMap<>())
                            .put(name, names.get(name));
                });
        return byFirstWord.entrySet().stream()
                .map(group -> {
                    if (group.getValue().size() == 1) {
                        var name = group.getValue().keySet().iterator().next();
                        return first.apply(name).thenReturn(group.getValue().get(name));
                    }
                    var rests = new LinkedHashMap<String, T>();
                    group.getValue()
                            .forEach((name, value) ->
                                    rests.put(name.substring(group.getKey().length() + 1), value));
                    return first.apply(group.getKey()).then(named(rests, Words::phrase));
                })
                .collect(Parser.or());
    }

    /** Matches a number that is written as a word or in digits. */
    static Parser<Integer> number() {
        Parser<Integer> word = NUMBERS.entrySet().stream()
                .map(entry -> phrase(entry.getKey()).thenReturn(entry.getValue()))
                .collect(Parser.or());
        return anyOf(word, digits().map(Integer::parseInt));
    }
}
