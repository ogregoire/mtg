package be.imgn.mtg.engine.testing;

import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.parser.ParseResult;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The cards of the fixtures, as the parser reads them. */
final class Cards {
    private static final Map<String, CardDefinition> PARSED = new ConcurrentHashMap<>();

    private Cards() {}

    static CardDefinition card(String name) {
        return PARSED.computeIfAbsent(name, Cards::parse);
    }

    private static CardDefinition parse(String name) {
        return switch (new CardParser().parse(Fixtures.card(name))) {
            case ParseResult.Parsed parsed -> parsed.definition();
            case ParseResult.Failed failed ->
                throw new AssertionError(
                        "%s does not parse, from \"%s\": %s".formatted(name, failed.text(), failed.reason()));
        };
    }
}
