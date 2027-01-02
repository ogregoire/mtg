package be.imgn.mtg.cli;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Where the files of the project are.
 *
 * @param root the root of this worktree
 * @param mainRoot the root of the main worktree, which holds what the worktrees share; the same as {@code root} in it
 */
public record Workspace(Path root, Path mainRoot) {
    private static final String GITDIR = "gitdir:";

    /**
     * Finds the main worktree of a worktree.
     *
     * @param root the root of this worktree
     * @return the workspace
     */
    public static Workspace of(Path root) {
        var absolute = root.toAbsolutePath().normalize();
        var git = absolute.resolve(".git");
        if (!Files.isRegularFile(git)) {
            return new Workspace(absolute, absolute);
        }
        // In a linked worktree, .git is a file that refers to <main>/.git/worktrees/<name>.
        try {
            var text = Files.readString(git).strip();
            if (!text.startsWith(GITDIR)) {
                throw new IllegalStateException(git + " does not refer to a git directory");
            }
            var directory =
                    absolute.resolve(text.substring(GITDIR.length()).strip()).normalize();
            var common = Files.readString(directory.resolve("commondir")).strip();
            var main = directory.resolve(common).normalize().getParent();
            if (main == null) {
                throw new IllegalStateException(git + " refers to a repository without a worktree");
            }
            return new Workspace(absolute, main);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the downloaded files, shared by the worktrees. */
    Path downloads() {
        return mainRoot.resolve(".mtg/downloads");
    }

    /**
     * Returns the directory of the card database, shared by the worktrees.
     *
     * @return the directory
     */
    public Path database() {
        return mainRoot.resolve(".mtg/db");
    }

    /**
     * Returns the file of the collections of the players, shared by the worktrees. It is not in the directory of the
     * card database, which a sync builds again.
     *
     * @return the file
     */
    public Path collection() {
        return mainRoot.resolve(".mtg/collection/collection.db");
    }

    /**
     * Returns the directory of the temporary files of this worktree.
     *
     * @return the directory
     */
    public Path temporary() {
        return root.resolve(".mtg/tmp");
    }

    /** Tells the launcher that a sync brought something new, so that it checks the repository. */
    void announceNews() {
        try {
            Files.createDirectories(temporary());
            Files.writeString(temporary().resolve("new-data"), "");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the results of the last test runs of this worktree. */
    Path results() {
        return root.resolve(".mtg/results");
    }
}
