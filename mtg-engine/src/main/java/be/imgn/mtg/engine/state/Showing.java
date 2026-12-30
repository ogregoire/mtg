package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.Optional;
import java.util.Set;

/**
 * A card that is revealed to all players, or that some players look at. It ends when the card leaves its zone, or is
 * reordered in its library, because it is then a new object.
 *
 * @param card the card
 * @param viewers the players who see it
 * @param until the spell or ability on the stack that it lasts for, or empty if it lasts for the effect that is being
 *     followed
 */
@Rule({"701.20a", "701.20b", "701.20d", "701.20e"})
public record Showing(ObjectId card, Set<PlayerId> viewers, Optional<ObjectId> until) {
    public Showing {
        requireNonNull(card, "card");
        viewers = Set.copyOf(viewers);
        requireNonNull(until, "until");
    }
}
