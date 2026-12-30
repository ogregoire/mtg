package be.imgn.mtg.cli;

import java.util.Map;

/** Prints aligned lists of commands or options. */
final class Usage {
    private Usage() {}

    static void print(Console console, Map<String, String> summaries) {
        var width = summaries.keySet().stream().mapToInt(String::length).max().orElse(1);
        summaries.forEach((syntax, summary) ->
                console.out().println("  " + syntax + " ".repeat(width - syntax.length()) + "  " + summary));
    }
}
