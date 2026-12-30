package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.List;

/** Lets players leave the game. */
@GameScoped
final class Departures {
    private final GameState state;
    private final Table table;
    private final Performer performer;

    @Inject
    Departures(GameState state, Table table, Performer performer) {
        this.state = state;
        this.table = table;
        this.performer = performer;
    }

    /** Removes players who lost at the same time. */
    @Rule({"104.5", "800.4a"})
    void leave(List<PlayerId> players) {
        if (players.isEmpty()) {
            return;
        }
        forgetPasses(players);
        players.forEach(state::removePlayer);
        players.forEach(state::endControl);
        if (state.players().isEmpty()) {
            return;
        }
        var leaving = table.current().objects().stream()
                .filter(object -> players.contains(object.object().owner())
                        || (players.contains(object.controller())
                                && object.object().nature() instanceof Nature.StackAbility))
                .toList();
        performer.leaveGame(leaving);
    }

    /** Counts the players who passed in succession without those who leave. */
    @Rule("117.4")
    private void forgetPasses(List<PlayerId> players) {
        state.priority().ifPresent(holder -> {
            var order = state.playersFrom(holder);
            var passed = order.subList(order.size() - state.passes(), order.size());
            state.setPasses((int)
                    passed.stream().filter(player -> !players.contains(player)).count());
        });
    }
}
