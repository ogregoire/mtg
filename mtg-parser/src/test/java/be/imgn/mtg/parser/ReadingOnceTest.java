package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.labs.parse.Parser;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Checks that the grammar reads each word about once. If alternatives begin with the same words, those are read again
 * for each alternative, and again for each level when texts contain other texts, so the time could double at each
 * level.
 */
class ReadingOnceTest {
    /** How often the parser may look for a word or a symbol, on average for the words of a card. */
    private static final int MOST_ATTEMPTS = 8;

    /** How often the parser may look for a word or a symbol, on average for the words of all the cards together. */
    private static final double MOST_ATTEMPTS_ON_AVERAGE = 2.55;

    @Test
    void looksForEachWordAFewTimes() throws Exception {
        var wasteful = new ArrayList<String>();
        for (var card : FixturesTest.cards()) {
            for (var face : card.faces()) {
                var text = CardParser.text(face);
                var attempts = Math.max(attempts(Paragraphs.SPELL, text), attempts(Paragraphs.PERMANENT, text));
                if (attempts > MOST_ATTEMPTS * text.split("[ \n]|\\}\\{").length) {
                    wasteful.add(face.name());
                }
            }
        }

        assertThat(wasteful).isEmpty();
    }

    /** The average is far below what one short card may need, and a grammar that reads words again raises it. */
    @Test
    void looksForTheWordsOfAllCardsAboutTwice() throws Exception {
        long attempts = 0;
        long words = 0;
        for (var card : FixturesTest.cards()) {
            for (var face : card.faces()) {
                var text = CardParser.text(face);
                attempts += Math.max(attempts(Paragraphs.SPELL, text), attempts(Paragraphs.PERMANENT, text));
                words += text.split("[ \n]|\\}\\{").length;
            }
        }

        assertThat((double) attempts / words).isLessThan(MOST_ATTEMPTS_ON_AVERAGE);
    }

    /** The parser looks for the opening brace, the text and the closing brace, whatever the symbol is. */
    @Test
    void readsManaSymbolsInOnePass() {
        assertThat(List.of("{W}", "{C}", "{X}", "{S}", "{16}", "{G/U}", "{2/G}", "{C/G}", "{G/P}", "{G/U/P}"))
                .allSatisfy(
                        symbol -> assertThat(attempts(Costs.SYMBOLS, symbol)).isEqualTo(3));
    }

    /** Counts how often the parser checks for a space, which it does before everything that it looks for. */
    private static int attempts(Parser<?> parser, String text) {
        var attempts = new AtomicInteger();
        try {
            parser.parseSkipping(
                    character -> {
                        attempts.incrementAndGet();
                        return character == ' ';
                    },
                    text);
        } catch (Parser.ParseException | UnclearTextException e) {
            return attempts.get();
        }
        return attempts.get();
    }
}
