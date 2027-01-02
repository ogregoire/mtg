package be.imgn.mtg.parser;

import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.string;

import com.google.common.labs.parse.Parser;
import com.google.mu.util.CharPredicate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** The smallest parts of the grammar. */
final class Words {
    static final Parser<String> THIS_TURN = phrase("this turn");

    /** The indefinite article, which every "a card", "an artifact" and "a +1/+1 counter" of the grammar begins with. */
    static final Parser<String> ARTICLE = phrase("a", "an");

    static final Parser<String> UNTIL_END_OF_TURN = phrase("until end of turn");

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

    /** Matches a number that is written as a word or in digits. */
    static Parser<Integer> number() {
        Parser<Integer> word = NUMBERS.entrySet().stream()
                .map(entry -> phrase(entry.getKey()).thenReturn(entry.getValue()))
                .collect(Parser.or());
        return anyOf(word, digits().map(Integer::parseInt));
    }
}
