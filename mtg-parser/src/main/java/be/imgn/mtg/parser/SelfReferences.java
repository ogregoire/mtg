package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import java.util.Optional;

/** Replaces the name of a card by {@code ~} where the card refers to itself. */
@Rule("201.5")
final class SelfReferences {
    static final char SELF = '~';

    private SelfReferences() {}

    /**
     * Replaces the names.
     *
     * @param name the name of the card or face
     * @param legendary whether it is legendary, because only such cards shorten their name
     * @param text its oracle text
     * @return the text in which the card calls itself {@code ~}
     */
    static String replace(String name, boolean legendary, String text) {
        var result = replaceEach(name, text);
        var shortName = shortName(name);
        return legendary && shortName.isPresent() ? replaceEach(shortName.orElseThrow(), result) : result;
    }

    /** Returns the part of a name before the comma, unless it can mean something else. */
    @Rule("201.5c")
    private static Optional<String> shortName(String name) {
        var comma = name.indexOf(',');
        return comma < 0 || Types.isSubtype(name.substring(0, comma))
                ? Optional.empty()
                : Optional.of(name.substring(0, comma));
    }

    private static String replaceEach(String name, String text) {
        var result = new StringBuilder();
        var copied = 0;
        for (var start = text.indexOf(name); start >= 0; start = text.indexOf(name, start + 1)) {
            var end = start + name.length();
            if (start >= copied && isSelfReference(text, start, end)) {
                result.append(text, copied, start).append(SELF);
                copied = end;
            }
        }
        return result.append(text, copied, text.length()).toString();
    }

    /** A name after "named" stays a name, and before a capital letter it can be a part of a longer name. */
    @Rule({"201.2", "201.5"})
    private static boolean isSelfReference(String text, int start, int end) {
        var wholeWords = (start == 0 || !isWordPart(text.charAt(start - 1)))
                && (end == text.length() || !isWordPart(text.charAt(end)));
        return wholeWords
                && !isLongerName(text, end)
                && !text.substring(0, start).endsWith("named ")
                && !canBeSubtype(text, start, end);
    }

    /** The words after the name, or after its possessive form, can make it another name, such as "Koma's Coil". */
    private static boolean isLongerName(String text, int end) {
        var next = text.startsWith("'s ", end) ? end + 2 : end;
        return next + 1 < text.length() && text.charAt(next) == ' ' && Character.isUpperCase(text.charAt(next + 1));
    }

    /** A card such as Nightmare has the name of a subtype, which is surely the card only as the first word. */
    private static boolean canBeSubtype(String text, int start, int end) {
        var name = text.substring(start, end);
        var beginsSentence = start == 0 || text.charAt(start - 1) == '\n' || text.startsWith(". ", start - 2);
        return Types.isSubtype(name) && !(beginsSentence && Types.isSingularSubtype(name));
    }

    private static boolean isWordPart(char character) {
        return Character.isLetterOrDigit(character) || character == '-';
    }
}
