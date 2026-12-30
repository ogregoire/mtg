package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Characteristic;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a spell or ability refers to besides its targets and its event. A permanent remembers what its controller chose
 * as it entered.
 *
 * @param earlier for a delayed triggered ability, the event of the ability that created it, if any
 * @param found the cards that it last found, looked at, revealed or let a player choose
 * @param sacrificed what was sacrificed to pay for it
 * @param sources the chosen source of damage, and the permanent that this spell became
 * @param values the values that a player chose
 */
@Rule({"603.7c", "607.2d", "608.2c", "609.7a"})
public record Memory(
        Optional<GameEvent> earlier,
        List<ObjectId> found,
        List<ObjectId> sacrificed,
        List<ObjectId> sources,
        Map<Characteristic, Object> values) {
    /** Nothing to remember. */
    public static final Memory NONE = new Memory(Optional.empty(), List.of(), List.of(), List.of(), Map.of());

    public Memory {
        requireNonNull(earlier, "earlier");
        found = List.copyOf(found);
        sacrificed = List.copyOf(sacrificed);
        sources = List.copyOf(sources);
        values = Map.copyOf(values);
    }

    /**
     * Returns the memory with another earlier event.
     *
     * @param newEarlier the event
     * @return the changed memory
     */
    @Rule("603.7c")
    public Memory withEarlier(Optional<GameEvent> newEarlier) {
        return new Memory(newEarlier, found, sacrificed, sources, values);
    }

    /**
     * Returns the memory with other cards.
     *
     * @param newFound the cards
     * @return the changed memory
     */
    public Memory withFound(List<ObjectId> newFound) {
        return new Memory(earlier, newFound, sacrificed, sources, values);
    }

    /**
     * Returns the memory with other sacrificed objects.
     *
     * @param newSacrificed the objects
     * @return the changed memory
     */
    public Memory withSacrificed(List<ObjectId> newSacrificed) {
        return new Memory(earlier, found, newSacrificed, sources, values);
    }

    /**
     * Returns the memory with another source of damage.
     *
     * @param newSources the source, or nothing
     * @return the changed memory
     */
    @Rule("609.7a")
    public Memory withSources(List<ObjectId> newSources) {
        return new Memory(earlier, found, sacrificed, newSources, values);
    }

    /**
     * Returns the memory with another value.
     *
     * @param characteristic the characteristic
     * @param value the value
     * @return the changed memory
     */
    @Rule("607.2d")
    public Memory with(Characteristic characteristic, Object value) {
        var all = new LinkedHashMap<>(values);
        all.put(characteristic, value);
        return new Memory(earlier, found, sacrificed, sources, all);
    }
}
