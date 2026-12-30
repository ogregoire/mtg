package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.layer.Layers;
import be.imgn.mtg.engine.layer.Printed;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.GameState;

/** What all parts of a game look at: its state, and the objects as continuous effects make them. */
@GameScoped
final class Table {
    private final GameState state;
    private final Layers layers;
    private final Queries queries;
    private final RuleEffects rules;
    private final Printed printed = new Printed();
    private Board board;
    private long version;

    @Inject
    Table(GameState state, Layers layers, Queries queries, RuleEffects rules) {
        this.state = state;
        this.layers = layers;
        this.queries = queries;
        this.rules = rules;
        this.board = layers.apply(state, printed);
        this.version = state.version();
    }

    GameState state() {
        return state;
    }

    Queries queries() {
        return queries;
    }

    RuleEffects rules() {
        return rules;
    }

    /** Returns all objects as they are now. They are calculated again only when the state changed. */
    @Rule("613.5")
    Board current() {
        if (version != state.version()) {
            board = calculate();
            version = state.version();
        }
        return board;
    }

    /** Returns all objects as they are now, in a state that lasts only a moment. */
    @Rule("614.12")
    Board calculate() {
        return layers.apply(state, printed);
    }
}
