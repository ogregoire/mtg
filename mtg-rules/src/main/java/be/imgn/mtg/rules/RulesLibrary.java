package be.imgn.mtg.rules;

import be.imgn.gaia.core.io.AtomicFiles;
import be.imgn.toml.Toml;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * The versions of the Comprehensive Rules in {@code docs/rules}: each one in a directory named after its effective
 * date, with the address it comes from.
 */
public final class RulesLibrary {
    private static final String DOCUMENT = "rules.txt";
    private static final String SOURCE = "source.txt";

    private final Path directory;

    /**
     * Creates a library.
     *
     * @param directory the directory of the versions, {@code docs/rules}
     */
    public RulesLibrary(Path directory) {
        this.directory = directory;
    }

    /**
     * Returns the effective dates of the versions.
     *
     * @return the dates, the oldest first
     * @throws UncheckedIOException if the directory cannot be read
     */
    public List<LocalDate> versions() {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (var children = Files.list(directory)) {
            return children.filter(child -> Files.exists(child.resolve(DOCUMENT)))
                    .map(child -> LocalDate.parse(child.getFileName().toString()))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Returns the latest version.
     *
     * @return the latest version
     * @throws NoSuchElementException if there is none
     */
    public ComprehensiveRules latest() {
        var versions = versions();
        if (versions.isEmpty()) {
            throw new NoSuchElementException("There are no rules in " + directory + ". Run ./mtg rules sync.");
        }
        return version(versions.getLast());
    }

    /**
     * Returns one version.
     *
     * @param effectiveDate its effective date
     * @return the version
     * @throws NoSuchElementException if it is not there
     */
    public ComprehensiveRules version(LocalDate effectiveDate) {
        var file = directory.resolve(effectiveDate.toString()).resolve(DOCUMENT);
        if (!Files.exists(file)) {
            throw new NoSuchElementException("There are no rules of " + effectiveDate + " in " + directory);
        }
        return ComprehensiveRules.parse(read(file));
    }

    /**
     * Returns the version that the citations of the project were last checked against, stated in {@code checked.toml}.
     *
     * @return the effective date of the version
     * @throws UncheckedIOException if the file cannot be read
     */
    public LocalDate checkedVersion() {
        try {
            return Toml.parse(directory.resolve("checked.toml")).root().getLocalDate("version");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the version that was downloaded from an address, if any. */
    Optional<LocalDate> downloadedFrom(String address) {
        return versions().stream()
                .filter(version -> {
                    var source = directory.resolve(version.toString()).resolve(SOURCE);
                    return Files.exists(source) && read(source).strip().equals(address);
                })
                .findFirst();
    }

    /** Adds a version, exactly as it was downloaded. */
    void add(LocalDate effectiveDate, byte[] document, String address) throws IOException {
        var version = Files.createDirectories(directory.resolve(effectiveDate.toString()));
        AtomicFiles.writeString(version.resolve(SOURCE), address + "\n");
        AtomicFiles.write(version.resolve(DOCUMENT), document);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
