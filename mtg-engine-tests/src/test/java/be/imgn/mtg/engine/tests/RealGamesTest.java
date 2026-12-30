package be.imgn.mtg.engine.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.inject.Injector;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.engine.game.Game;
import be.imgn.mtg.engine.game.GameFactory;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.parser.ParseResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Plays complete games, from opening hands to the end, with decks of the real cards that parse. */
@Execution(ExecutionMode.CONCURRENT)
class RealGamesTest {
    private static final Path DIRECTORY = Path.of("..", "mtg-fixtures", "src", "main", "resources");
    private static final int GAMES = 6;
    private static final int MOST_ACTIONS = 20_000;
    private static final int LANDS_OF_A_COLOR = 12;
    private static final int OTHER_CARDS = 36;

    /** The basic lands, by the symbol of their mana. */
    private static final Map<String, String> BASICS =
            Map.of("W", "Plains", "U", "Island", "B", "Swamp", "R", "Mountain", "G", "Forest");

    private static final GameFactory FACTORY = Injector.create().getInstance(GameFactory.class);
    private static final Map<CardData, CardDefinition> CARDS = parsedCards();

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    @Rule({"103.1", "104.1", "104.2a", "104.4a"})
    void everyGameEnds(int group) {
        var outcomes = new ArrayList<Outcome>();
        var events = new ArrayList<GameEvent>();
        for (var seed = group * GAMES; seed < (group + 1) * GAMES; seed++) {
            var game = play(seed);

            assertThat(game.outcome()).as("seed %d", seed).isPresent();
            outcomes.add(game.outcome().orElseThrow());
            game.board().state().history().forEach(past -> events.add(past.event()));
        }
        assertThat(outcomes).hasAtLeastOneElementOfType(Outcome.Won.class);
        assertThat(events)
                .hasAtLeastOneElementOfType(GameEvent.SpellCast.class)
                .hasAtLeastOneElementOfType(GameEvent.Attack.class);
    }

    private static Game play(long seed) {
        var random = new Random(seed);
        var game = FACTORY.start(List.of(deck(random), deck(random)), seed, new RandomDecisions(random));
        for (var i = 0; i < MOST_ACTIONS && game.outcome().isEmpty(); i++) {
            var player = game.priority().orElseThrow();
            try {
                game.act(player, action(game, random));
            } catch (IllegalActionException _) {
                assertThat(game.priority()).contains(player);
            }
        }
        return game;
    }

    /** Plays a land whenever possible, and leaves the mana for when something must be paid. */
    private static PlayerAction action(Game game, Random random) {
        var actions = game.actions();
        var lands =
                actions.stream().filter(PlayerAction.PlayLand.class::isInstance).toList();
        var sensible = lands.isEmpty()
                ? actions.stream().filter(action -> !onlyAddsMana(action)).toList()
                : lands;
        return sensible.get(random.nextInt(sensible.size()));
    }

    private static boolean onlyAddsMana(PlayerAction action) {
        return action instanceof PlayerAction.Activate activate
                && activate.ability().instructions() instanceof Instructions.Plain plain
                && plain.effects().stream().allMatch(Effect.AddMana.class::isInstance);
    }

    /** Returns a deck of two colors. */
    private static List<CardDefinition> deck(Random random) {
        var colors = new ArrayList<>(List.of("W", "U", "B", "R", "G"));
        Collections.shuffle(colors, random);
        var deckColors = colors.subList(0, 2);
        var playable = new ArrayList<CardDefinition>();
        CARDS.forEach((data, card) -> {
            var face = data.faces().getFirst();
            var isPlayable = BASICS.keySet().stream()
                    .filter(color -> !deckColors.contains(color))
                    .noneMatch(color -> face.manaCost().contains(color));
            if (isPlayable) {
                playable.add(card);
            }
        });
        Collections.shuffle(playable, random);
        var deck = new ArrayList<>(playable.subList(0, OTHER_CARDS));
        for (var color : deckColors) {
            var land = Fixtures.card(BASICS.getOrDefault(color, color));
            deck.addAll(Collections.nCopies(LANDS_OF_A_COLOR, CARDS.get(land)));
        }
        return deck;
    }

    /** Returns the cards that parse, always in the same order. */
    private static Map<CardData, CardDefinition> parsedCards() {
        var parser = new CardParser();
        var cards = new LinkedHashMap<CardData, CardDefinition>();
        try (var files = Files.walk(DIRECTORY)) {
            files.map(file -> file.getFileName().toString())
                    .filter(file -> file.endsWith(".json"))
                    .sorted()
                    .map(file -> Fixtures.card(file.substring(0, file.length() - ".json".length())))
                    .forEach(data -> {
                        if (parser.parse(data) instanceof ParseResult.Parsed parsed) {
                            cards.put(data, parsed.definition());
                        }
                    });
        } catch (IOException e) {
            throw new AssertionError("The fixtures cannot be read", e);
        }
        return cards;
    }
}
