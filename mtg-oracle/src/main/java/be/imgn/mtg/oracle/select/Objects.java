package be.imgn.mtg.oracle.select;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.event.DamageRecipients;

/**
 * The objects in a zone that match a filter.
 *
 * @param zone the zone, or the zone of a player
 * @param filter what they must match
 */
@Rule({"109.2", "115.2", "120.1"})
public record Objects(Location zone, ObjectFilter filter) implements TargetKind, DamageRecipients, ObjectSet {
    public Objects {
        requireNonNull(zone, "zone");
        requireNonNull(filter, "filter");
    }
}
