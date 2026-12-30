package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;

/** Deals the opening hands. */
@GameScoped
final class Opening {
    private static final int HAND = 7;

    private final GameState state;
    private final Table table;
    private final Zones zones;
    private final Asker asker;

    @Inject
    Opening(GameState state, Table table, Zones zones, Asker asker) {
        this.state = state;
        this.table = table;
        this.zones = zones;
        this.asker = asker;
    }

    /** Shuffles the decks, and lets the players draw their hands and take mulligans. */
    @Rule({"103.3", "103.5", "103.5c"})
    void deal() {
        for (var player : state.players()) {
            state.shuffle(player);
            draw(player);
        }
        var free = state.players().size() > 2 ? 1 : 0;
        var undecided = state.players();
        for (var taken = 1; !undecided.isEmpty(); taken++) {
            var counted = Math.max(0, taken - free);
            if (counted > HAND) {
                return;
            }
            undecided = undecided.stream()
                    .filter(player -> asker.confirm(player, Question.MULLIGAN))
                    .toList();
            undecided.forEach(player -> takeMulligan(player, counted));
        }
    }

    private void draw(PlayerId player) {
        for (var i = 0; i < HAND; i++) {
            zones.draw(player, table.current());
        }
    }

    @Rule("103.5")
    private void takeMulligan(PlayerId player, int bottom) {
        putBack(player, state.zone(Zone.HAND, player));
        state.shuffle(player);
        draw(player);
        var hand = state.zone(Zone.HAND, player);
        var count = Math.min(bottom, hand.size());
        var chosen = asker.choose(player, Question.BOTTOM_OF_LIBRARY, count, count, hand);
        putBack(player, count == hand.size() ? asker.order(player, Question.BOTTOM_OF_LIBRARY, chosen) : chosen);
    }

    private void putBack(PlayerId player, List<ObjectId> cards) {
        for (var card : cards) {
            zones.move(table.current().known(card), new Action.Move(card, Zone.LIBRARY, Entry.under(player)));
        }
    }
}
