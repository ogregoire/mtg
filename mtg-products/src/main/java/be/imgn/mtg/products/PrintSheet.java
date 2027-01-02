package be.imgn.mtg.products;

import be.imgn.gaia.core.collect.HashMultiset;
import be.imgn.gaia.core.collect.Maps;
import be.imgn.gaia.core.collect.Multiset;
import be.imgn.mtg.carddata.PrintData;
import java.util.List;
import java.util.Map;

/**
 * A print sheet: the prints that are printed together, each a number of times. Either the order of its cards is known,
 * and packs hold cards that follow each other, or only what is on it is known.
 */
public sealed interface PrintSheet {
    /**
     * Returns the name of the sheet.
     *
     * @return the name
     */
    String name();

    /**
     * Returns what is on the sheet.
     *
     * @return the prints, each as many times as it is on the sheet
     */
    Multiset<PrintData> content();

    /**
     * A sheet whose order is known, as one run or several.
     *
     * @param name the name
     * @param runs the runs, whose names the packs refer to
     */
    record Sequenced(String name, List<PrintRun> runs) implements PrintSheet {
        public Sequenced {
            runs = List.copyOf(runs);
        }

        @Override
        public Multiset<PrintData> content() {
            Multiset<PrintData> content = HashMultiset.create();
            runs.forEach(run -> content.addAll(run.slots()));
            return content;
        }
    }

    /**
     * A sheet of which only the content is known: which prints, and how many times each. Its name is what the packs
     * refer to. It holds prints, each at least once.
     *
     * @param name the name
     * @param copies how many times each print is on the sheet
     */
    record Unordered(String name, Map<PrintData, Integer> copies) implements PrintSheet {
        public Unordered {
            copies = Maps.mapCopy(copies);
            if (copies.isEmpty() || copies.values().stream().anyMatch(count -> count < 1)) {
                throw new IllegalArgumentException(
                        "The sheet " + name + " needs prints, each at least once: " + copies.values());
            }
        }

        @Override
        public Multiset<PrintData> content() {
            Multiset<PrintData> content = HashMultiset.create();
            copies.forEach(content::add);
            return content;
        }
    }
}
