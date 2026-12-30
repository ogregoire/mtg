package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import java.util.List;

/** A continuous effect, which a static ability or the resolution of a spell or ability generates. */
@Rule("611.1")
public sealed interface Continuous {
    /**
     * It changes characteristics or controllers.
     *
     * @param objects the affected objects
     * @param modifications the changes
     */
    @Rule("611.1")
    record Modify(Selection.OfObjects objects, List<Modification> modifications) implements Continuous {
        public Modify {
            requireNonNull(objects, "objects");
            modifications = List.copyOf(modifications);
        }
    }

    /**
     * It replaces events, or prevents damage.
     *
     * @param event the events to replace
     * @param replacement what happens instead
     * @param uses how often
     */
    @Rule({"614.1", "615.1"})
    record Replace(EventPattern event, Replacement replacement, Uses uses) implements Continuous {
        public Replace {
            requireNonNull(event, "event");
            requireNonNull(replacement, "replacement");
            requireNonNull(uses, "uses");
        }
    }

    /**
     * Creatures cannot attack.
     *
     * @param creatures the creatures
     */
    @Rule("508.1c")
    record CantAttack(ObjectFilter creatures) implements Continuous {
        public CantAttack {
            requireNonNull(creatures, "creatures");
        }
    }

    /**
     * Creatures attack each combat if able.
     *
     * @param creatures the creatures
     */
    @Rule("508.1d")
    record MustAttack(ObjectFilter creatures) implements Continuous {
        public MustAttack {
            requireNonNull(creatures, "creatures");
        }
    }

    /**
     * Creatures cannot block certain creatures.
     *
     * @param blockers the creatures that cannot block
     * @param attackers the creatures that they cannot block
     */
    @Rule("509.1b")
    record CantBlock(ObjectFilter blockers, ObjectFilter attackers) implements Continuous {
        public CantBlock {
            requireNonNull(blockers, "blockers");
            requireNonNull(attackers, "attackers");
        }
    }

    /**
     * Permanents cannot be the target of certain spells and abilities.
     *
     * @param objects the permanents
     * @param sources the spells, and the sources of abilities
     */
    @Rule("115.1")
    record CantBeTargeted(ObjectFilter objects, ObjectFilter sources) implements Continuous {
        public CantBeTargeted {
            requireNonNull(objects, "objects");
            requireNonNull(sources, "sources");
        }
    }

    /**
     * Permanents cannot be destroyed.
     *
     * @param objects the permanents
     */
    @Rule("702.12b")
    record CantBeDestroyed(ObjectFilter objects) implements Continuous {
        public CantBeDestroyed {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A player may play more lands on each of their turns.
     *
     * @param players the player
     * @param amount how many more
     */
    @Rule("305.2")
    record AdditionalLandPlays(Selection.OfPlayers players, Amount amount) implements Continuous {
        public AdditionalLandPlays {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Permanents don't untap during the untap step of their controller.
     *
     * @param permanents the permanents
     */
    @Rule("502.3")
    record DoesntUntap(ObjectFilter permanents) implements Continuous {
        public DoesntUntap {
            requireNonNull(permanents, "permanents");
        }
    }

    /**
     * Players have no maximum hand size.
     *
     * @param players the players
     */
    @Rule("402.2")
    record NoMaximumHandSize(Selection.OfPlayers players) implements Continuous {
        public NoMaximumHandSize {
            requireNonNull(players, "players");
        }
    }

    /**
     * Spells can't be countered.
     *
     * @param spells the spells
     */
    @Rule({"101.2", "701.6a"})
    record CantBeCountered(ObjectFilter spells) implements Continuous {
        public CantBeCountered {
            requireNonNull(spells, "spells");
        }
    }

    /**
     * Players can't be the targets of spells and abilities.
     *
     * @param players the players
     * @param sources the spells, and the sources of the abilities
     */
    @Rule("702.18a")
    record PlayersCantBeTargeted(Selection.OfPlayers players, ObjectFilter sources) implements Continuous {
        public PlayersCantBeTargeted {
            requireNonNull(players, "players");
            requireNonNull(sources, "sources");
        }
    }
}
