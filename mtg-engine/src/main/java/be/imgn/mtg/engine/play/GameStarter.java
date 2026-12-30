package be.imgn.mtg.engine.play;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;

import be.imgn.inject.Inject;
import be.imgn.inject.Injector;
import be.imgn.inject.Singleton;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.Game;
import be.imgn.mtg.engine.game.GameFactory;
import be.imgn.mtg.engine.state.CardId;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;
import java.util.stream.IntStream;

/** Starts games. Every game has its own injector, so that games never share anything that changes. */
@Singleton
final class GameStarter implements GameFactory {
    private final Injector injector;

    @Inject
    GameStarter(Injector injector) {
        this.injector = injector;
    }

    @Rule({"100.1", "103.1", "103.3", "103.8"})
    @Override
    public Game start(List<List<CardDefinition>> decks, long seed, Decisions decisions) {
        checkArgument(decks.size() > 1, "a game needs at least two players");
        var players = IntStream.range(0, decks.size()).mapToObj(PlayerId::new).toList();
        var state = new GameState(players, seed);
        var card = 0;
        for (var player : players) {
            for (var definition : decks.get(player.value())) {
                state.create(new Nature.Card(new CardId(card), definition), player, player, Zone.LIBRARY);
                card++;
            }
        }
        var game = child(state, decisions);
        game.getInstance(Opening.class).deal();
        game.getInstance(Turns.class).advance();
        return game.getInstance(RunningGame.class);
    }

    @Rule("117.5")
    @Override
    public Game resume(GameState state, Decisions decisions) {
        var game = child(state, decisions);
        game.getInstance(Performer.class).settle();
        game.getInstance(Priority.class).give(state.turn().activePlayer());
        return game.getInstance(RunningGame.class);
    }

    private Injector child(GameState state, Decisions decisions) {
        return injector.scopedChildBuilder(GameScoped.class)
                .bind(GameState.class, state)
                .bind(Decisions.class, decisions)
                .build();
    }
}
