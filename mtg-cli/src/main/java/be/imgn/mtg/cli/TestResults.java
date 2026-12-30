package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The results of the card tests, as the last runs recorded them. */
public final class TestResults {
    private static final Pattern TAB = Pattern.compile("\t");
    private static final int COLUMNS = 4;

    private final Workspace workspace;

    /**
     * Creates the reader of the results.
     *
     * @param workspace where the results are
     */
    @Inject
    public TestResults(Workspace workspace) {
        this.workspace = workspace;
    }

    /**
     * Returns the results of each card that has tests.
     *
     * @return the results, by the name of the card
     */
    public Map<String, List<Result>> byCard() {
        return read("card-tests.tsv");
    }

    /**
     * Returns the results of the run that is going on, or of the last one.
     *
     * @return the results, by the name of the card
     */
    public Map<String, List<Result>> lastRun() {
        return read("last-run.tsv");
    }

    private Map<String, List<Result>> read(String file) {
        var results = new LinkedHashMap<String, List<Result>>();
        for (var line : lines(workspace.results().resolve(file))) {
            var columns = TAB.split(line, -1);
            if (columns.length != COLUMNS) {
                throw new IllegalStateException("Not a result of a card test: " + line);
            }
            var test = columns[1];
            var isPassed = columns[2].equals("passed");
            var time = Instant.ofEpochSecond(Long.parseLong(columns[COLUMNS - 1]));
            results.computeIfAbsent(columns[0], _ -> new ArrayList<>()).add(new Result(test, isPassed, time));
        }
        return results;
    }

    private static List<String> lines(Path file) {
        try {
            return Files.exists(file) ? Files.readAllLines(file) : List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns when the code or the tests changed last. */
    Instant lastChange() {
        try (var modules = Files.newDirectoryStream(workspace.root(), "mtg-*")) {
            var last = FileTime.from(Instant.EPOCH);
            for (var module : modules) {
                var changed = lastChange(module);
                last = changed.compareTo(last) > 0 ? changed : last;
            }
            return last.toInstant();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static FileTime lastChange(Path module) throws IOException {
        try (var files = Files.walk(module)) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .map(TestResults::modified)
                    .max(FileTime::compareTo)
                    .orElse(FileTime.from(Instant.EPOCH));
        }
    }

    private static FileTime modified(Path file) {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The result of a test for one card.
     *
     * @param test the class and the method
     * @param passed whether it passed
     * @param time when it ran
     */
    public record Result(String test, boolean passed, Instant time) {}
}
