package be.imgn.mtg.products;

import be.imgn.mtg.carddata.PrintData;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A run: the prints of a sheet, or of a part of it, in the order in which the factory puts them into packs. With
 * sequential collation that is each row from left to right, the rows from top to bottom, and the first card again after
 * the last. A print can be there several times.
 *
 * @param name the name, which the packs refer to
 * @param slots the prints, in order
 */
public record PrintRun(String name, List<PrintData> slots) {
    /**
     * Creates a run.
     *
     * @throws IllegalArgumentException if it is empty
     */
    public PrintRun {
        slots = List.copyOf(slots);
        if (slots.isEmpty()) {
            throw new IllegalArgumentException("The run " + name + " is empty");
        }
    }

    /**
     * Returns the prints that follow each other from a slot, going back to the first after the last.
     *
     * @param start the index of the first slot
     * @param count how many prints
     * @return the prints, in order
     */
    public List<PrintData> cut(int start, int count) {
        if (count > slots.size()) {
            throw new IllegalArgumentException(
                    "The run %s has %d slots, fewer than %d".formatted(name, slots.size(), count));
        }
        return IntStream.range(0, count)
                .mapToObj(index -> slots.get((start + index) % slots.size()))
                .toList();
    }
}
