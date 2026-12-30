package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Checks that the model says everything that the text of a card says: removing any word from the text must change the
 * model, or make the text fail.
 */
class ExactnessTest {
    private static final Path DIRECTORY = Path.of("..", "mtg-fixtures", "src", "main", "resources");

    /**
     * Words that change nothing: a sentence without a subject is about "you", "all" repeats a plural, and "then" the
     * order.
     */
    private static final Set<String> REDUNDANT = Set.of("you", "all", "each", "and", "or", "then");

    private final CardParser parser = new CardParser();

    @Test
    void everyWordCounts() throws IOException {
        var ignored = new TreeSet<String>();
        for (var card : fixtures()) {
            var model = model(card);
            if (model.isPresent() && card.faces().size() == 1) {
                ignored.addAll(ignoredWords(card, model));
            }
        }
        assertThat(ignored).isEmpty();
    }

    private Set<String> ignoredWords(CardData card, Optional<String> model) {
        var ignored = new TreeSet<String>();
        var text = withoutReminderText(card.faces().getFirst().oracleText());
        for (var start = 0; start < text.length(); start = endOfWord(text, start) + 1) {
            var end = endOfWord(text, start);
            var word = text.substring(start, end);
            var remaining = capitalized(text, start, end);
            if (!word.isEmpty()
                    && !REDUNDANT.contains(word.toLowerCase(Locale.ROOT))
                    && model.equals(model(withText(card, remaining)))) {
                ignored.add("\"%s\" in %s".formatted(word, card.name()));
            }
        }
        return ignored;
    }

    private static List<CardData> fixtures() throws IOException {
        try (var files = Files.walk(DIRECTORY)) {
            return files.map(file -> file.getFileName().toString())
                    .filter(file -> file.endsWith(".json"))
                    .map(file -> Fixtures.card(file.substring(0, file.length() - ".json".length())))
                    .toList();
        }
    }

    /** Returns the model without the ignored text, if the card parses. */
    private Optional<String> model(CardData card) {
        return parser.parse(card) instanceof ParseResult.Parsed parsed
                ? Optional.of(parsed.definition().toString())
                : Optional.empty();
    }

    private static CardData withText(CardData card, String text) {
        var face = card.faces().getFirst();
        return new CardData(
                card.oracleId(),
                card.name(),
                card.layout(),
                List.of(new FaceData(
                        face.name(),
                        face.manaCost(),
                        face.typeLine(),
                        text,
                        face.power(),
                        face.toughness(),
                        face.loyalty(),
                        face.defense(),
                        face.colorIndicator())));
    }

    private static String withoutReminderText(String text) {
        return text.replaceAll(" ?\\([^)]*\\)", "");
    }

    private static int endOfWord(String text, int start) {
        var end = start;
        while (end < text.length() && text.charAt(end) != ' ' && text.charAt(end) != '\n') {
            end++;
        }
        return end;
    }

    /** Removes a word, and gives its capital letter to the next one. */
    private static String capitalized(String text, int start, int end) {
        var rest = text.substring(Math.min(end + 1, text.length()));
        if (!rest.isEmpty() && Character.isUpperCase(text.charAt(start))) {
            rest = Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
        }
        return text.substring(0, start) + rest;
    }
}
