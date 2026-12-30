package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;
import java.util.Set;

/**
 * A continuous effect on the characteristics or the controller of objects, which a spell or ability created when it
 * resolved. What it affects and what it does were determined then.
 *
 * @param timestamp when it was created
 * @param objects the objects that it affects
 * @param changes what it does to them
 * @param lifetime how long it lasts
 */
@Rule({"611.2c", "611.2d", "613.7b"})
public record ResolvedEffect(long timestamp, Set<ObjectId> objects, List<Change> changes, Lifetime lifetime) {
    public ResolvedEffect {
        objects = setCopy(objects);
        changes = List.copyOf(changes);
        requireNonNull(lifetime, "lifetime");
    }
}
