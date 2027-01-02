import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What {@code ./mtg} and {@code mtg.cmd} run. It only uses the JDK and is run from source, so that it works when the
 * project does not compile.
 *
 * <p>{@code build} and {@code compile} only run Maven. Every other command first compiles the project, then runs in
 * {@code mtg-cli}. {@code test} is both: {@code mtg-cli} selects the cards, Maven runs their tests, and {@code mtg-cli}
 * shows the results.
 */
final class Launcher {
    private static final int LOGS_KEPT = 10;
    private static final int PROBLEMS_SHOWN = 120;
    private static final int TEST_MESSAGE_LINES = 25;
    /**
     * The phase that every run reaches, except those of {@code compile}. The compiler compiles a module again when the
     * path of one of its dependencies changes, and a module of the project is its classes before this phase and its jar
     * from it on: a run that stopped earlier would make the next build compile everything again, and the reverse.
     */
    private static final String PHASE = "package";
    /**
     * For the JVM of Maven before a command, which usually finds nothing to compile: measured, it then takes a fifth
     * less time and half the processor time. A build is slower with it, because Checkstyle and Spotless run there.
     */
    private static final String QUICK_JVM = "-XX:TieredStopAtLevel=1";
    /** Where the card tests record their results. */
    private static final String LAST_RUN = ".mtg/results/last-run.tsv";

    private static final Pattern FAILED_TEST = Pattern.compile(" -- Time elapsed: .*<<< (?:FAILURE|ERROR)!$");
    private static final Pattern MAVEN_LINE = Pattern.compile("^\\[(?:INFO|WARN|WARNING|ERROR)\\]");
    private static final Pattern TEST_TOTAL =
            Pattern.compile("\\[(?:INFO|WARNING|WARN|ERROR)\\] Tests run: (\\d+), Failures: \\d+, Errors: \\d+, Skipped: \\d+$");
    /** The lines of Maven that say nothing about the problem itself. */
    private static final Pattern NOISE = Pattern.compile(String.join(
            "|",
            "\\[ERROR\\]\\s*$",
            "^\\[ERROR\\] (?:-> )?\\[Help \\d+\\]",
            "Re-run Maven|To see the full stack trace|possible solutions|After correcting the problems|mvn <args>",
            "\\[ERROR\\] See .*surefire|-Dsurefire|\\[ERROR\\] See dump files|^\\[ERROR\\] Tests run:.*<<<",
            "Note: For the module path|provides be.imgn.inject|\\$Factory[,;]$|nullaway \\)",
            "Picked up |BUILD FAILURE|COMPILATION ERROR|warnings found and -Werror|\\(see https://errorprone",
            "Failed to execute goal .*Compilation failure( -> .*)?$"));

    private static final Pattern PREFIX_AND_HELP =
            Pattern.compile("^\\[(?:ERROR|WARN|WARNING)\\] | -> \\[Help \\d+\\]$");

    private final Path root;

    private Launcher(Path root) {
        this.root = root;
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        var arguments = List.of(args).subList(1, args.length);
        System.exit(new Launcher(Path.of(args[0]).toAbsolutePath().normalize()).run(arguments));
    }

    private int run(List<String> arguments) throws IOException, InterruptedException {
        if (!arguments.isEmpty() && arguments.getFirst().equals("build")) {
            return build(arguments.subList(1, arguments.size()));
        }
        if (!arguments.isEmpty() && arguments.getFirst().equals("compile")) {
            return compile(arguments.subList(1, arguments.size()));
        }
        // Checkstyle does not affect the classes: only the builds run it. Error Prone stays, because a class compiled
        // without it would be up to date for the next build, which would then never check it. The tests are left as
        // they are: the next build compiles those that the changes concern.
        var compilation = maven("compile", List.of(PHASE, "-Dmaven.test.skip=true", "-Dcheckstyle.skip"), QUICK_JVM);
        if (compilation.exitCode() != 0) {
            compilation.reportFailure("The project does not compile.");
            return compilation.exitCode();
        }
        if (!arguments.isEmpty() && arguments.getFirst().equals("test") && !arguments.contains("--results")) {
            return test(arguments);
        }
        if (arguments.equals(List.of("repo", "check"))) {
            return checkRepository();
        }
        var news = root.resolve(".mtg/tmp/new-data");
        Files.deleteIfExists(news);
        var exitCode = cli(arguments);
        // The new data is kept, whatever the checks say.
        return Files.exists(news) ? Math.max(exitCode, checkRepository()) : exitCode;
    }

    /** Runs the checks of the whole repository, which are tests, and those of the cards. */
    private int checkRepository() throws IOException, InterruptedException {
        var checks = maven(
                "repo", List.of("--fail-at-end", "-Prepo", PHASE, "-Dcheckstyle.skip", "-Dgroups=card | repo"));
        replaceResults(Set.of());
        if (checks.exitCode() != 0) {
            checks.reportFailure("The repository is not consistent.");
        } else {
            checks.reportSuccess();
        }
        return checks.exitCode();
    }

    /** Runs the tests of the cards that the arguments select. */
    private int test(List<String> arguments) throws IOException, InterruptedException {
        var selection = root.resolve(".mtg/tmp/selected-cards.txt");
        Files.deleteIfExists(selection);
        var selected = cli(arguments);
        if (selected != 0 || !Files.exists(selection)) {
            return selected;
        }
        var tests = maven(
                "test",
                List.of(
                        PHASE,
                        "--projects",
                        "mtg-engine-tests",
                        "--also-make",
                        "-Dcheckstyle.skip",
                        "-Dgroups=card",
                        "-Dmtg.cards=" + selection));
        replaceResults(new HashSet<>(Files.readAllLines(selection)));
        if (tests.exitCode() != 0) {
            tests.reportFailure("Some tests failed.");
        }
        var results = new ArrayList<>(arguments);
        results.add("--results");
        return Math.max(tests.exitCode(), cli(results));
    }

    /** Replaces the recorded results of some cards, or of all, by those of the last run. */
    private void replaceResults(Set<String> cards) throws IOException {
        var run = root.resolve(LAST_RUN);
        var all = root.resolve(".mtg/results/card-tests.tsv");
        if (!Files.exists(run) && cards.isEmpty()) {
            // This run did not get to the card tests.
            return;
        }
        var results = new ArrayList<String>();
        if (!cards.isEmpty() && Files.exists(all)) {
            Files.readAllLines(all).stream()
                    .filter(line -> !cards.contains(line.split("\t")[0]))
                    .forEach(results::add);
        }
        if (Files.exists(run)) {
            results.addAll(Files.readAllLines(run));
        }
        Files.createDirectories(all.getParent());
        Files.write(all, results);
    }

    private int build(List<String> arguments) throws IOException, InterruptedException {
        var goals = new ArrayList<>(List.of("--fail-at-end", "verify"));
        if (!selectModule("build", arguments, goals)) {
            return 2;
        }
        var build = maven("build", goals);
        replaceResults(Set.of());
        if (build.exitCode() != 0) {
            build.reportFailure("The build failed.");
        } else {
            build.reportSuccess();
        }
        return build.exitCode();
    }

    /**
     * Compiles the main and the test code with the profile {@code fast}, which checks nothing else. Its classes are in
     * {@code target/fast}: those of {@code target} are only ever compiled with Error Prone, so that the build can
     * trust the ones that are up to date.
     */
    private int compile(List<String> arguments) throws IOException, InterruptedException {
        var goals = new ArrayList<>(List.of("--fail-at-end", "-Pfast", "test-compile"));
        if (!selectModule("compile", arguments, goals)) {
            return 2;
        }
        var compilation = maven("compile-fast", goals);
        if (compilation.exitCode() != 0) {
            compilation.reportFailure("The project does not compile.");
        } else {
            System.out.printf(
                    "The project compiles, in %d s. Nothing else was checked: ./mtg build does that.%nLog: %s%n",
                    compilation.duration().toSeconds(), compilation.log());
        }
        return compilation.exitCode();
    }

    /** Adds the module that the arguments name, if any, to the goals. Returns false when they name something else. */
    private boolean selectModule(String command, List<String> arguments, List<String> goals) throws IOException {
        if (arguments.size() > 1 || arguments.stream().anyMatch(argument -> argument.startsWith("-"))) {
            System.err.println("Usage: ./mtg " + command + " [<module>]");
            return false;
        }
        for (var module : arguments) {
            if (!module.matches("[a-z-]+") || !Files.exists(root.resolve(module).resolve("pom.xml"))) {
                System.err.println("There is no module \"" + module + "\". The modules are: " + modules());
                return false;
            }
            goals.addAll(List.of("--projects", module, "--also-make"));
        }
        return true;
    }

    private String modules() throws IOException {
        try (var directories = Files.list(root)) {
            return String.join(
                    ", ",
                    directories
                            .filter(directory -> Files.exists(directory.resolve("pom.xml")))
                            .map(directory -> directory.getFileName().toString())
                            .sorted()
                            .toList());
        }
    }

    /** Runs the command in the compiled {@code mtg-cli}, on the module path. */
    private int cli(List<String> arguments) throws IOException, InterruptedException {
        var modulePath = Files.readString(root.resolve("mtg-cli/target/module-path.txt")).strip();
        var command = new ArrayList<>(List.of(
                ProcessHandle.current().info().command().orElse("java"),
                "-XX:+UseSerialGC",
                "-XX:TieredStopAtLevel=1",
                // Measured: a sync of all cards, including the comparison with the old data, needs less than 64 MB.
                "-Xmx512m",
                // The database and the window of ./mtg gui load libraries of the system.
                "--enable-native-access=org.xerial.sqlitejdbc,javafx.graphics",
                "-Dmtg.root=" + root,
                "--module-path",
                root.resolve("mtg-cli/target/classes") + System.getProperty("path.separator") + modulePath,
                "--module",
                "be.imgn.mtg.cli/be.imgn.mtg.cli.Main"));
        command.addAll(arguments);
        return new ProcessBuilder(command).inheritIO().start().waitFor();
    }

    private Run maven(String name, List<String> arguments) throws IOException, InterruptedException {
        return maven(name, arguments, "");
    }

    /** Runs Maven alone in this worktree, with all its output in a new log, and with more options for its JVM. */
    private Run maven(String name, List<String> arguments, String jvmOptions)
            throws IOException, InterruptedException {
        var local = Files.createDirectories(root.resolve(".mtg"));
        try (var channel = FileChannel.open(
                        local.resolve("maven.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                var _ = lock(channel)) {
            var logs = Files.createDirectories(local.resolve("logs").resolve(name));
            var log = logs.resolve(
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss-SSS")) + ".log");
            var windows = System.getProperty("os.name").startsWith("Windows");
            var command = new ArrayList<>(List.of(
                    root.resolve(windows ? "mvnw.cmd" : "mvnw").toString(),
                    "--batch-mode",
                    "--no-transfer-progress",
                    // The modules that do not depend on each other are built at the same time.
                    "--threads",
                    "1C",
                    "-Dstyle.color=never",
                    "-Dmtg.results=" + root.resolve(LAST_RUN)));
            Files.deleteIfExists(root.resolve(LAST_RUN));
            command.addAll(arguments);
            var start = Instant.now();
            var process = new ProcessBuilder(command);
            process.environment().merge("MAVEN_OPTS", jvmOptions, (set, more) -> (set + " " + more).strip());
            var exitCode = process.directory(root.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(log.toFile())
                    .start()
                    .waitFor();
            deleteOldLogs(logs);
            return new Run(exitCode, log, Duration.between(start, Instant.now()));
        }
    }

    private static FileLock lock(FileChannel channel) throws IOException {
        var lock = channel.tryLock();
        if (lock == null) {
            System.err.println("Waiting for another Maven run in this worktree...");
            lock = channel.lock();
        }
        return lock;
    }

    private static void deleteOldLogs(Path logs) throws IOException {
        try (var files = Files.list(logs)) {
            for (var old : files.sorted(Comparator.reverseOrder()).skip(LOGS_KEPT).toList()) {
                Files.deleteIfExists(old);
            }
        }
    }

    private record Run(int exitCode, Path log, Duration duration) {
        private List<String> lines() throws IOException {
            return new String(Files.readAllBytes(log), StandardCharsets.UTF_8).lines().toList();
        }

        private void reportFailure(String title) throws IOException {
            var problems = new LinkedHashSet<String>();
            var testMessage = 0;
            for (var line : lines()) {
                if (line.startsWith("\tat ") || MAVEN_LINE.matcher(line).find()) {
                    testMessage = 0;
                } else if (testMessage > 0 && !line.isBlank()) {
                    // The lines between the name of a failed test and its stack trace.
                    problems.add("    " + line);
                    testMessage--;
                }
                if (FAILED_TEST.matcher(line).find()) {
                    testMessage = TEST_MESSAGE_LINES;
                }
                // A warning fails the build too, because of -Werror, and only the first one has a prefix.
                var warning = line.contains(".java:[") || line.startsWith("[WARN") && line.contains(".java:");
                if ((line.startsWith("[ERROR]") || warning) && !NOISE.matcher(line).find()) {
                    problems.add(PREFIX_AND_HELP.matcher(line).replaceAll(""));
                }
            }
            System.err.println(title);
            problems.stream().limit(PROBLEMS_SHOWN).forEach(System.err::println);
            if (problems.size() > PROBLEMS_SHOWN) {
                System.err.println("... and " + (problems.size() - PROBLEMS_SHOWN) + " more");
            }
            if (problems.isEmpty()) {
                lines().stream().skip(Math.max(0, lines().size() - 20)).forEach(System.err::println);
            }
            System.err.println("Log: " + log);
        }

        private void reportSuccess() throws IOException {
            var tests = 0;
            for (var line : lines()) {
                var total = TEST_TOTAL.matcher(line);
                if (total.matches()) {
                    tests += Integer.parseInt(total.group(1));
                }
            }
            System.out.printf("%d tests passed in %d s%nLog: %s%n", tests, duration.toSeconds(), log);
        }
    }
}
