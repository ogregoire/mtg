package be.imgn.mtg.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Finds the rules that the project cites: every number with the form of a rule in its Java and Markdown files, in
 * {@code @Rule} or in prose.
 */
public final class Citations {
    private static final Pattern NUMBER =
            Pattern.compile("(?<![\\w.])[1-9]\\d{2}\\.\\d{1,3}[a-z]{0,2}(?![\\w]|\\.\\d)");
    private static final Set<String> SKIPPED_DIRECTORIES = Set.of(".git", ".mtg", "target", "worktrees");

    /** The rules themselves, what the user wrote, and tests whose rules are made up. */
    private static final List<Path> SKIPPED =
            List.of(Path.of("docs", "rules"), Path.of("docs", "requirements.md"), Path.of("mtg-rules", "src", "test"));

    private Citations() {}

    /**
     * Finds the citations of a project.
     *
     * @param root the root of the project
     * @return the citations, by file and line
     * @throws UncheckedIOException if a file cannot be read
     */
    public static List<Citation> in(Path root) {
        var citations = new ArrayList<Citation>();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                    var name = directory.getFileName();
                    var skipped = SKIPPED.contains(root.relativize(directory))
                            || (!directory.equals(root)
                                    && name != null
                                    && SKIPPED_DIRECTORIES.contains(name.toString()));
                    return skipped ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                    var relative = root.relativize(file);
                    var name = file.toString();
                    if ((name.endsWith(".java") || name.endsWith(".md")) && !SKIPPED.contains(relative)) {
                        find(relative, Files.readAllLines(file), citations);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        citations.sort((a, b) -> a.file().equals(b.file())
                ? Integer.compare(a.line(), b.line())
                : a.file().compareTo(b.file()));
        return List.copyOf(citations);
    }

    private static void find(Path file, List<String> lines, List<Citation> citations) {
        for (var i = 0; i < lines.size(); i++) {
            var matcher = NUMBER.matcher(lines.get(i));
            while (matcher.find()) {
                citations.add(new Citation(matcher.group(), file, i + 1));
            }
        }
    }
}
