package be.imgn.mtg.engine.query;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.Place;
import be.imgn.mtg.oracle.select.Zone;
import java.util.Optional;

/** The words of the cards for an object that changes zones, as the zones that they mean. */
public final class ZoneChanges {
    private ZoneChanges() {}

    /**
     * Returns the change of zone that a pattern describes: "enters" is to the battlefield from anywhere, and "dies" is
     * to a graveyard from the battlefield.
     *
     * @param pattern the pattern
     * @return the change of zone, or nothing if the pattern describes another event
     */
    @Rule({"603.6a", "700.4"})
    public static Optional<EventPattern.ZoneChange> of(EventPattern pattern) {
        return switch (pattern) {
            case EventPattern.ZoneChange change -> Optional.of(change);
            case EventPattern.Enters enters ->
                Optional.of(new EventPattern.ZoneChange(enters.objects(), Place.Anywhere.ANYWHERE, Zone.BATTLEFIELD));
            case EventPattern.Dies dies ->
                Optional.of(new EventPattern.ZoneChange(dies.objects(), Zone.BATTLEFIELD, Zone.GRAVEYARD));
            default -> Optional.empty();
        };
    }
}
