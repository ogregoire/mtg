package be.imgn.mtg.engine.testing;

import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * How a test refers to something: {@code Forest}, {@code 3 Forest} for three of them, {@code Forest#first} for the one
 * with that label, or {@code Forest: 2} for its second activated ability.
 *
 * @param count how many
 * @param name the name, or empty if the label says enough
 * @param label the label, or empty
 * @param ability which activated ability, from 1, or 0
 */
record Reference(int count, String name, String label, int ability) {
    private static final Pattern SYNTAX =
            Pattern.compile("(?:(?<count>\\d+) )?(?<name>[^#]*?)(?:#(?<label>[\\w-]+))?(?:: (?<ability>\\d+))?");

    static Reference parse(String text) {
        var matcher = SYNTAX.matcher(text);
        if (!matcher.matches() || text.isBlank()) {
            throw new AssertionError("\"%s\" refers to nothing".formatted(text));
        }
        return new Reference(
                matcher.group("count") == null ? 1 : Integer.parseInt(matcher.group("count")),
                matcher.group("name"),
                matcher.group("label") == null ? "" : matcher.group("label"),
                matcher.group("ability") == null ? 0 : Integer.parseInt(matcher.group("ability")));
    }

    /** Returns a reference for each of the things that the texts refer to. */
    static List<Reference> parseAll(List<String> texts) {
        return texts.stream()
                .map(Reference::parse)
                .flatMap(reference -> Collections.nCopies(reference.count(), reference.single()).stream())
                .toList();
    }

    private Reference single() {
        return new Reference(1, name, label, ability);
    }

    /** Returns whether everything that this says is also in another reference. */
    boolean isPartOf(Reference other) {
        return (name.isEmpty() || name.equals(other.name)) && (label.isEmpty() || label.equals(other.label));
    }

    @Override
    public String toString() {
        return name + (label.isEmpty() ? "" : "#" + label) + (ability == 0 ? "" : ": " + ability);
    }
}
