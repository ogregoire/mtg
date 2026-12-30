package be.imgn.mtg.oracle.select;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * The objects in a zone that match a filter.
 *
 * @param zone the zone
 * @param filter what they must match
 */
@Rule("109.2")
public record Objects(Zone zone, ObjectFilter filter) {
    public Objects {
        requireNonNull(zone, "zone");
        requireNonNull(filter, "filter");
    }
}
