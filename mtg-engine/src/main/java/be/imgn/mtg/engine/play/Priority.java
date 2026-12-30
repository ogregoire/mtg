package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.Optional;

/** Gives priority to players. */
@GameScoped
final class Priority {
    private final GameState state;
    private final StateBasedActions stateBasedActions;
    private final Casting casting;

    @Inject
    Priority(GameState state, StateBasedActions stateBasedActions, Casting casting) {
        this.state = state;
        this.stateBasedActions = stateBasedActions;
        this.casting = casting;
    }

    /** Gives priority to a player, or to the next one if that player left the game. */
    @Rule({"117.5", "800.4a", "800.4j"})
    void give(PlayerId player) {
        settle();
        state.setPriority(
                state.players().size() > 1
                        ? Optional.of(state.playersFrom(player).getFirst())
                        : Optional.empty());
    }

    /**
     * Performs state-based actions and puts triggered abilities on the stack until there are none left.
     *
     * @return whether there were any
     */
    @Rule({"117.5", "704.3"})
    boolean settle() {
        var any = false;
        boolean more;
        do {
            more = stateBasedActions.perform();
            if (state.players().size() > 1) {
                more |= casting.putTriggers();
            }
            any |= more;
        } while (more && state.players().size() > 1);
        return any;
    }
}
