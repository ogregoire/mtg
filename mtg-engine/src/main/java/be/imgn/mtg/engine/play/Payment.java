package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** A cost that a player is paying. */
public final class Payment {
    private final PlayerId player;
    private final Frame frame;
    private final Table table;
    private final Queries queries;
    private final Performer performer;
    private final Asker asker;
    private final Handlers<CostHandler> handlers;
    private final Map<ObjectId, ObjectId> moved = new LinkedHashMap<>();
    private final List<ObjectId> sacrificed = new ArrayList<>();
    private Set<ManaType> asAnyColor = Set.of();

    Payment(
            PlayerId player,
            Frame frame,
            Table table,
            Queries queries,
            Performer performer,
            Asker asker,
            Handlers<CostHandler> handlers) {
        this.player = player;
        this.frame = frame;
        this.table = table;
        this.queries = queries;
        this.performer = performer;
        this.asker = asker;
        this.handlers = handlers;
    }

    PlayerId player() {
        return player;
    }

    /** Lets the player spend mana of some types as though it were mana of any color on this cost. */
    @Rule("609.4b")
    void spendAsAnyColor(Set<ManaType> types) {
        asAnyColor = Set.copyOf(types);
    }

    /** Returns the types of mana that the player may spend as though it were mana of any color on this cost. */
    @Rule("609.4b")
    Set<ManaType> asAnyColor() {
        return asAnyColor;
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

    /** Lets the player choose one of several costs, among those that the player has what they ask for. */
    @Rule({"118.3", "601.2b"})
    Cost chooseOneOf(CostComponent.Either either) {
        var possible = either.costs().stream()
                .filter(cost -> cost.components().stream().allMatch(part -> CostHandlers.isPossible(part, this)))
                .toList();
        if (possible.isEmpty()) {
            throw new IllegalActionException("%s cannot pay any of %s".formatted(player, either.costs()));
        }
        return asker.chooseOne(player, Question.COST, possible);
    }

    /** Pays every part of a cost that is a part of another one. */
    @Rule("601.2h")
    void pay(Cost cost) {
        cost.components().forEach(component -> handlers.of(component).pay(component, this));
    }

    Paid paid() {
        return new Paid(moved, sacrificed, frame.x());
    }
}
