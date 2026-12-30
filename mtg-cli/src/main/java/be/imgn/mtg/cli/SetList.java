package be.imgn.mtg.cli;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Pattern;

/** The sets that the project works through, as listed in {@code docs/sets.md}. */
public final class SetList {
    private static final Pattern LINE = Pattern.compile(
            "(?m)^\\| (?<code>\\w+) \\| (?<name>[^|]+) \\| \\d{4}-[^|]*\\|[^|]*\\| *(?<complete>[^|]*)\\|$");

    private SetList() {}

    /**
     * Reads the list.
     *
     * @param workspace where the project is
     * @return the sets, in the order in which the project works through them
     * @throws UncheckedIOException if the list cannot be read
     */
    public static List<Entry> read(Workspace workspace) {
        try {
            var text = Files.readString(workspace.root().resolve("docs/sets.md"));
            return LINE.matcher(text)
                    .results()
                    .map(line -> new Entry(
                            line.group("code"),
                            line.group("name"),
                            !line.group("complete").isBlank()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A set of the list.
     *
     * @param code its code
     * @param name its name
     * @param isComplete whether all of its cards are done
     */
    public record Entry(String code, String name, boolean isComplete) {}
}
