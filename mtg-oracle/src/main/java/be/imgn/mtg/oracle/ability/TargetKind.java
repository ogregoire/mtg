package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;

/** What each target can be: {@link Objects}, players, or both. */
@Rule("115.1")
public sealed interface TargetKind
        permits Objects,
                TargetKind.AnyTarget,
                TargetKind.Players,
                TargetKind.Either,
                TargetKind.ChosenBy,
                TargetKind.InSingleZone {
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
     * A target that another player than the controller of the spell or ability chooses, as in "its controller chooses
     * target permanent".
     *
     * @param chooser who chooses the target
     * @param kind what the target can be
     */
    @Rule({"101.1", "115.1d", "603.3d"})
    record ChosenBy(Selection.OfPlayers chooser, TargetKind kind) implements TargetKind {
        public ChosenBy {
            requireNonNull(chooser, "chooser");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * Objects that are all in the same zone of the same player, as in "two target sorcery cards from a single
     * graveyard": the targets of one use of the word "target" are chosen together.
     *
     * @param objects what the targets can be, in any zone of that kind
     */
    @Rule({"115.1", "400.1", "601.2c"})
    record InSingleZone(Objects objects) implements TargetKind {
        public InSingleZone {
            requireNonNull(objects, "objects");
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
