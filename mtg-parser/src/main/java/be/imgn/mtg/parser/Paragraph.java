package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import java.util.List;
import java.util.stream.Stream;

/**
 * One paragraph of a text box.
 *
 * @param abilities the abilities
 * @param ignored the words without a function, as printed
 */
@Rule({"113.2c", "207.2"})
record Paragraph(List<WrittenAbility> abilities, List<String> ignored) {
    Paragraph {
        abilities = List.copyOf(abilities);
        ignored = List.copyOf(ignored);
    }

    Paragraph withReminder(String reminder) {
        return new Paragraph(
                abilities, Stream.concat(ignored.stream(), Stream.of(reminder)).toList());
    }

    Paragraph withAbilityWord(String word) {
        return new Paragraph(
                abilities, Stream.concat(Stream.of(word), ignored.stream()).toList());
    }
}
