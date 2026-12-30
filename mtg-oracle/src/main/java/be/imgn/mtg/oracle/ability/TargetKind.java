package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import java.util.List;

/** What each target can be: {@link Objects}, players, or both. */
@Rule("115.1")
public sealed interface TargetKind permits Objects, TargetKind.AnyTarget, TargetKind.Players, TargetKind.Either {
    /** A creature, player, planeswalker or battle. */
    @Rule("115.4")
    record AnyTarget() implements TargetKind {}

    /**
     * Players.
     *
     * @param group which players
     */
    @Rule("115.2")
    record Players(PlayerGroup group) implements TargetKind {
        public Players {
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
