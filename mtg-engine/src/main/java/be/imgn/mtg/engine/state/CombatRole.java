package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;
import java.util.Optional;

/** What a creature does in combat. */
public sealed interface CombatRole {
    /**
     * It is attacking.
     *
     * @param attacked the player or permanent that it attacks, or empty once that one was removed from combat
     * @param blocked whether it became blocked
     */
    @Rule({"508.1k", "506.4c", "509.1h"})
    record Attacking(Optional<Subject> attacked, boolean blocked) implements CombatRole {
        public Attacking {
            requireNonNull(attacked, "attacked");
        }
    }

    /**
     * It is blocking.
     *
     * @param attackers the creatures that it blocks
     */
    @Rule("509.1g")
    record Blocking(List<ObjectId> attackers) implements CombatRole {
        public Blocking {
            attackers = List.copyOf(attackers);
        }
    }
}
