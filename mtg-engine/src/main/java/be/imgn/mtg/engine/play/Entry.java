package be.imgn.mtg.engine.play;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Announcement;
import be.imgn.mtg.engine.state.Characteristics;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.effect.CounterKind;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * How an object enters a zone.
 *
 * @param controller its controller, on the battlefield and on the stack
 * @param first whether it goes on top of a library
 * @param tapped whether it enters tapped
 * @param counters the counters that it enters with
 * @param attachedTo what it enters attached to, if anything
 * @param announcement what was chosen when it was put on the stack
 * @param copy the copiable values that it enters with, if it enters as a copy of another object
 */
@Rule({"110.2a", "110.5b", "614.12", "707.5"})
record Entry(
        PlayerId controller,
        boolean first,
        boolean tapped,
        Map<CounterKind, Integer> counters,
        Optional<Subject> attachedTo,
        Announcement announcement,
        Optional<Characteristics> copy) {
    Entry {
        counters = mapCopy(counters);
    }

    static Entry under(PlayerId controller) {
        return new Entry(controller, false, false, Map.of(), Optional.empty(), Announcement.NONE, Optional.empty());
    }

    Entry onTop() {
        return new Entry(controller, true, tapped, counters, attachedTo, announcement, copy);
    }

    Entry asTapped() {
        return new Entry(controller, first, true, counters, attachedTo, announcement, copy);
    }

    Entry with(CounterKind kind, int count) {
        var all = new LinkedHashMap<>(counters);
        all.merge(kind, count, Integer::sum);
        return new Entry(controller, first, tapped, all, attachedTo, announcement, copy);
    }

    Entry attached(Optional<Subject> newAttachedTo) {
        return new Entry(controller, first, tapped, counters, newAttachedTo, announcement, copy);
    }

    /** Returns this entry for an object that enters with the copiable values of another one. */
    @Rule("707.5")
    Entry asCopy(Characteristics values) {
        return new Entry(controller, first, tapped, counters, attachedTo, announcement, Optional.of(values));
    }

    Entry announced(Announcement newAnnouncement) {
        return new Entry(controller, first, tapped, counters, attachedTo, newAnnouncement, copy);
    }
}
