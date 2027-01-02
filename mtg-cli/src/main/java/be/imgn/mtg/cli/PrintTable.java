package be.imgn.mtg.cli;

import be.imgn.mtg.carddata.PrintData;

/** Shows prints as the lines of a table. */
final class PrintTable {
    /** The titles of the columns of {@link #line}. */
    static final String HEADER = "Set  Number  Rarity    Finish   Name";

    private PrintTable() {}

    /** Returns the set, the collector number, the rarity, the finish and the name of a print. */
    static String line(PrintData print) {
        return "%-3s  %-6s  %-8s  %-7s  %s"
                .formatted(
                        print.set(),
                        print.collectorNumber(),
                        print.rarity().code(),
                        print.finish().code(),
                        print.name());
    }
}
