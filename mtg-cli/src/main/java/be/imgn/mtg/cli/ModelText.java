package be.imgn.mtg.cli;

import java.util.ArrayList;
import java.util.List;

/** Shows a model over several indented lines, so that people can read it. */
final class ModelText {
    private static final int WIDTH = 110;
    private static final String INDENT = "  ";

    private ModelText() {}

    /** Returns the text of a model, with a new line for each part of what does not fit on one line. */
    static String indented(Object model) {
        var lines = new ArrayList<String>();
        addLines(model.toString(), "", lines);
        return String.join("\n", lines);
    }

    private static void addLines(String text, String indent, List<String> lines) {
        var open = text.indexOf('[');
        if (indent.length() + text.length() <= WIDTH || open < 0) {
            lines.add(indent + text);
            return;
        }
        var close = text.lastIndexOf(']');
        lines.add(indent + text.substring(0, open + 1));
        parts(text.substring(open + 1, close)).forEach(part -> addLines(part, indent + INDENT, lines));
        lines.add(indent + text.substring(close));
    }

    /** Splits what is between two brackets at its own commas, which stay at the end of the parts. */
    private static List<String> parts(String text) {
        var parts = new ArrayList<String>();
        var depth = 0;
        var start = 0;
        for (var i = 0; i < text.length(); i++) {
            var character = text.charAt(i);
            if (character == '[') {
                depth++;
            } else if (character == ']') {
                depth--;
            } else if (depth == 0 && text.startsWith(", ", i)) {
                parts.add(text.substring(start, i + 1));
                start = i + 2;
            }
        }
        parts.add(text.substring(start));
        return parts;
    }
}
