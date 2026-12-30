package be.imgn.mtg.parser;

import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import com.google.common.labs.parse.Parser;
import com.google.mu.util.CharPredicate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** The smallest parts of the grammar. */
final class Words {
    static final Parser<String> THIS_TURN = phrase("this turn");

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
        return phrase(words, words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1));
    }

    /** Matches a number that is written as a word or in digits. */
    static Parser<Integer> number() {
        Parser<Integer> word = NUMBERS.entrySet().stream()
                .map(entry -> phrase(entry.getKey()).thenReturn(entry.getValue()))
                .collect(Parser.or());
        return anyOf(word, digits().map(Integer::parseInt));
    }

    /** Matches a list such as "a", "a and b", or "a, b, and c". */
    static <T> Parser<List<T>> listOf(Parser<T> item, String conjunction) {
        return listOf(item, phrase(conjunction));
    }

    /** Matches a list with one of several conjunctions. */
    static <T> Parser<List<T>> listOf(Parser<T> item, Parser<String> conjunction) {
        var last = anyOf(string(",").then(conjunction), conjunction).then(item);
        return sequence(
                        item,
                        string(",").then(item).zeroOrMore(),
                        (first, others) ->
                                Stream.concat(Stream.of(first), others.stream()).toList())
                .optionallyFollowedBy(
                        last,
                        (items, end) ->
                                Stream.concat(items.stream(), Stream.of(end)).toList());
    }
}
