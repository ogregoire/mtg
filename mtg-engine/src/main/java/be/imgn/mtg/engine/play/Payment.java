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
import be.imgn.mtg.oracle.value.Quantity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** A cost that a player is paying. */
public final class Payment {
    private final PlayerId player;
    private final Frame frame;
    private final Table table;
    private final Queries queries;
    private final Performer performer;
    private final Asker asker;
    private final Map<ObjectId, ObjectId> moved = new LinkedHashMap<>();
    private final List<ObjectId> sacrificed = new ArrayList<>();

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

    /** Chooses objects as the cost says, and does something to each of them. */
    @Rule("118.3")
    void give(Question question, Quantity quantity, List<ObjectView> among, Function<ObjectView, Action> action) {
        var context = context();
        var maximum = Math.min(among.size(), Quantities.maximum(quantity, context));
        var given = asker.choose(player, question, Quantities.minimum(quantity, context), maximum, among);
        if (question == Question.SACRIFICE) {
            given.stream().map(ObjectView::id).forEach(sacrificed::add);
        }
        perform(given.stream().map(action).toList());
    }

    Paid paid() {
        return new Paid(moved, sacrificed);
    }
}
