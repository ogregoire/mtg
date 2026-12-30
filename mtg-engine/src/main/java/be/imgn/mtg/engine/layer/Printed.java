package be.imgn.mtg.engine.layer;

import be.imgn.mtg.engine.state.Characteristics;
import be.imgn.mtg.engine.state.Nature;
import java.util.IdentityHashMap;

/** Remembers the printed characteristics of the cards of one game, which never change. */
public final class Printed {
    private final IdentityHashMap<Nature, Characteristics> known = new IdentityHashMap<>();

    /** Creates an empty memory. */
    public Printed() {}

    Characteristics of(Nature nature) {
        return known.computeIfAbsent(nature, PrintedCharacteristics::of);
    }
}
