package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import java.util.List;

/** What can be a target. */
@Rule("115.1")
public sealed interface TargetKind {
    /** A creature, player, planeswalker or battle. */
    @Rule("115.4")
    record AnyTarget() implements TargetKind {}

    /**
     * An object.
     *
     * @param objects which objects
     */
    @Rule("115.2")
    record OneObject(Objects objects) implements TargetKind {
        public OneObject {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A player.
     *
     * @param group which players
     */
    @Rule("115.2")
    record OnePlayer(PlayerGroup group) implements TargetKind {
        public OnePlayer {
            requireNonNull(group, "group");
        }
    }

    /**
     * One of several kinds, as in "target creature or player".
     *
     * @param kinds the kinds
     */
    @Rule("115.1")
    record Either(List<TargetKind> kinds) implements TargetKind {
        public Either {
            kinds = List.copyOf(kinds);
        }
    }
}
