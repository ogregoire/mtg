package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.CounterKind;
import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The names of the kinds of counters. */
final class CounterNames {
    private static final Pattern POWER_TOUGHNESS = Pattern.compile("([+-]\\d+)/([+-]\\d+)");

    private CounterNames() {}

    @Rule("122.1")
    static CounterKind kind(String name) {
        var matcher = POWER_TOUGHNESS.matcher(name);
        if (matcher.matches()) {
            return new CounterKind.PowerToughness(
                    Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
        }
        return Stream.<CounterKind>concat(
                        Arrays.stream(CounterKind.Marker.values()),
                        Arrays.stream(KeywordAbility.Simple.values()).map(CounterKind.Keyword::new))
                .filter(kind -> describe(kind).equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("There are no %s counters".formatted(name)));
    }

    static String describe(CounterKind kind) {
        return switch (kind) {
            case CounterKind.PowerToughness(var power, var toughness) -> "%+d/%+d".formatted(power, toughness);
            case CounterKind.Keyword(var keyword) -> Labels.word(keyword);
            case CounterKind.Marker marker -> Labels.word(marker);
            case CounterKind.AnyKind _ -> "any";
        };
    }
}
