package be.imgn.mtg.engine.testing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.extension.ExtensionContext;

/** What {@code ./mtg} asks of a run of the tests: which cards to test, and where to record the results. */
final class TestRun {
    private static final Optional<Set<String>> CARDS = property("mtg.cards").map(TestRun::read);
    private static final Optional<Path> RESULTS = property("mtg.results");

    private TestRun() {}

    private static Optional<Path> property(String name) {
        return Optional.ofNullable(System.getProperty(name)).map(Path::of);
    }

    private static Set<String> read(Path file) {
        try {
            return new HashSet<>(Files.readAllLines(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean includes(String card) {
        return CARDS.isEmpty() || CARDS.get().contains(card);
    }

    /** Records a result, except in the tests of this framework. */
    static void record(String card, ExtensionContext context) {
        var test = context.getRequiredTestClass();
        if (RESULTS.isPresent() && !test.getPackage().equals(TestRun.class.getPackage())) {
            write(
                    RESULTS.get(),
                    String.join(
                            "\t",
                            card,
                            test.getSimpleName() + "."
                                    + context.getRequiredTestMethod().getName(),
                            context.getExecutionException().isEmpty() ? "passed" : "failed",
                            Long.toString(Instant.now().getEpochSecond())));
        }
    }

    private static synchronized void write(Path file, String line) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.write(file, List.of(line), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
