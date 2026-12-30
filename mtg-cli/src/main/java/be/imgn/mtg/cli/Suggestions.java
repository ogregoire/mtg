package be.imgn.mtg.cli;

import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;

/** Finds what a user probably meant. */
final class Suggestions {
    private Suggestions() {}

    /**
     * Returns the error for an unknown name, with the nearest known one.
     *
     * @param kind what the name is of, such as {@code command}
     * @param unknown the unknown name
     * @param known the known names, at least one
     */
    static CommandException unknown(String kind, String unknown, Collection<String> known) {
        return CommandException.usage(
                "Unknown %s: \"%s\". Did you mean \"%s\"?".formatted(kind, unknown, nearest(unknown, known)));
    }

    /** Returns the known name with the smallest edit distance to the unknown one, ignoring case. */
    static String nearest(String unknown, Collection<String> known) {
        return known.stream()
                .min(Comparator.<String>comparingInt(name -> distance(unknown, name))
                        .thenComparing(Comparator.naturalOrder()))
                .orElseThrow();
    }

    /** Returns the Levenshtein distance between two texts, ignoring case. */
    static int distance(String first, String second) {
        var a = first.toLowerCase(Locale.ROOT);
        var b = second.toLowerCase(Locale.ROOT);
        var previous = new int[b.length() + 1];
        for (var j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (var i = 1; i <= a.length(); i++) {
            var current = new int[b.length() + 1];
            current[0] = i;
            for (var j = 1; j <= b.length(); j++) {
                var substitution = previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(substitution, 1 + Math.min(previous[j], current[j - 1]));
            }
            previous = current;
        }
        return previous[b.length()];
    }
}
