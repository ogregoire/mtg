package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A cost that a player is paying. */
public final class Payment {
    private final PlayerId player;
    private final Frame frame;
    private final Table table;
    private final Queries queries;
    private final Performer performer;
    private final Asker asker;
    private final Map<ObjectId, ObjectId> moved = new LinkedHashMap<>();

    Payment(PlayerId player, Frame frame, Table table, Queries queries, Performer performer, Asker asker) {
        this.player = player;
        this.frame = frame;
        this.table = table;
        this.queries = queries;
        this.performer = performer;
        this.asker = asker;
    }

    PlayerId player() {
        return player;
    }

    Context context() {
        return queries.context(table.current(), frame);
    }

    GameState state() {
        return table.current().state();
    }

    Asker asker() {
        return asker;
    }

    void perform(List<Action> actions) {
        moved.putAll(performer.perform(actions).moved());
    }

    /** Moves objects of the player's choice to their owners' graveyards. All of them must exist. */
    @Rule({"118.3", "701.9a", "701.21a"})
    void discardOrSacrifice(Question question, Quantity quantity, List<ObjectView> among) {
        var context = context();
        var maximum = Math.min(among.size(), Quantities.maximum(quantity, context));
        perform(asker.choose(player, question, Quantities.minimum(quantity, context), maximum, among).stream()
                .<Action>map(object -> new Action.Move(
                        object.id(), Zone.GRAVEYARD, Entry.under(object.object().owner())))
                .toList());
    }

    Map<ObjectId, ObjectId> moved() {
        return moved;
    }
}
