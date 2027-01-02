package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.select.Location;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import java.util.List;

/**
 * A description of objects.
 *
 * @param filter what they must match
 * @param zone where they are
 * @param isInSingleZone whether they are all in that zone of one player, as in "from a single graveyard"
 */
@Rule("109.2")
record Noun(ObjectFilter filter, Location zone, boolean isInSingleZone) {
    Noun(ObjectFilter filter, Location zone) {
        this(filter, zone, false);
    }

    Noun with(ObjectFilter more) {
        return new Noun(Nouns.allOf(List.of(filter, more)), zone, isInSingleZone);
    }

    /** Returns the objects. Only targets can be said to be in a single zone yet. */
    Objects objects() {
        if (isInSingleZone) {
            throw new UnclearTextException("Only targets can be in a single zone");
        }
        return new Objects(zone, filter);
    }

    /** Returns what the targets that these words describe can be. */
    @Rule({"115.1", "400.1"})
    TargetKind targets() {
        var objects = new Objects(zone, filter);
        return isInSingleZone ? new TargetKind.InSingleZone(objects) : objects;
    }
}
