package be.imgn.mtg.engine.testing;

import be.imgn.inject.Injector;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.GameFactory;
import be.imgn.mtg.engine.state.Turn;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** The situation in which a test begins. Setting it up is the only thing that does not go through the engine. */
public final class Scenario {
    private static final GameFactory GAMES = Injector.create().getInstance(GameFactory.class);
    private static final int FIRST_TURN = 3;

    private final Map<Player, PlayerSetup> players = new EnumMap<>(Player.class);
    private FixedCoins coins = new FixedCoins(List.of());
    private Optional<TestGame> game = Optional.empty();

    Scenario() {}

    /**
     * Adds a player, whose turns come in the order of {@link Player}.
     *
     * @param player the player
     * @param setup says what the player has
     * @return this
     */
    public Scenario player(Player player, Consumer<PlayerSetup> setup) {
        setup.accept(players.computeIfAbsent(player, _ -> new PlayerSetup()));
        return this;
    }

    /**
     * Adds a player who has nothing but a library.
     *
     * @param player the player
     * @return this
     */
    public Scenario player(Player player) {
        return player(player, _ -> {});
    }

    /**
     * Says how the coins of the game land, from the first flip to the last one, whoever flips them. Every one of them
     * must be flipped, and a flip after the last one fails. Without this, the coins land as the seed of the game
     * decides, which a test cannot rely on.
     *
     * @param sides the side that each coin shows: "heads" or "tails"
     * @return this
     */
    @Rule("705.1")
    public Scenario coins(String... sides) {
        coins = new FixedCoins(List.of(sides));
        return this;
    }

    /**
     * Starts the game in a step. The active player gets priority. The step began before that, so abilities that trigger
     * at its beginning do not trigger.
     *
     * @param active whose turn it is
     * @param step the step
     * @param answers what players decide before the active player gets priority
     * @return the game
     */
    @Rule("117.3a")
    public TestGame startAt(Player active, Step step, Answer... answers) {
        var placement = new Placement(players, new Turn(FIRST_TURN, active.id(), step.part()), coins);
        var script = new Script(placement.names());
        var resumed = script.during(List.of(answers), () -> GAMES.resume(placement.state(), script));
        var started = new TestGame(resumed, script, placement.names());
        game = Optional.of(started);
        return started;
    }

    /** Fails if the test said how more coins land than the game flipped. */
    void checkCoins() {
        coins.checkAllFlipped(game.map(TestGame::flips).orElse(0));
    }

    /** Describes the game, if it started. */
    String describe() {
        return game.map(TestGame::describe).orElse("The game did not start.");
    }
}
