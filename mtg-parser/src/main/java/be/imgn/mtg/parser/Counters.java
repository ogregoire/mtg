package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.one;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.CounterKind;
import com.google.common.labs.parse.Parser;
import java.util.Arrays;
import java.util.Locale;

/** The kinds of counters, as in "+1/+1 counter" and "charge counter". */
@Rule("122.1")
final class Counters {
    @Rule("122.1a")
    static final Parser<CounterKind> SIZE = sequence(
            sequence(one("[+-]"), digits(), Counters::signed),
            string("/").then(sequence(one("[+-]"), digits(), Counters::signed)),
            CounterKind.PowerToughness::new);

    /** A counter with a name. */
    @Rule("122.1")
    static final Parser<CounterKind> NAMED = Arrays.stream(CounterKind.Marker.values())
            .map(marker -> phrase(marker.name().toLowerCase(Locale.ROOT)).<CounterKind>thenReturn(marker))
            .collect(Parser.or());

    static final Parser<CounterKind> KIND = anyOf(SIZE, NAMED);

    static final Parser<String> WORD = phrase("counters", "counter");

    private Counters() {}

    private static int signed(char sign, String digits) {
        var value = Integer.parseInt(digits);
        return sign == '-' ? -value : value;
    }
}
