package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Location;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import java.util.List;

/**
 * A description of objects.
 *
 * @param filter what they must match
 * @param zone where they are
 */
@Rule("109.2")
record Noun(ObjectFilter filter, Location zone) {
    Noun with(ObjectFilter more) {
        return new Noun(Nouns.allOf(List.of(filter, more)), zone);
    }

    Objects objects() {
        return new Objects(zone, filter);
    }
}
