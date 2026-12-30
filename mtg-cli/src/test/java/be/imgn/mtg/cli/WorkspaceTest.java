package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceTest {
    @TempDir
    Path directory;

    @Test
    void theMainWorktreeSharesItsOwnFiles() throws IOException {
        Files.createDirectories(directory.resolve(".git"));

        assertThat(Workspace.of(directory).mainRoot()).isEqualTo(directory);
    }

    @Test
    void aLinkedWorktreeUsesTheFilesOfTheMainOne() throws IOException {
        var main = directory.resolve("main");
        var gitDirectory = Files.createDirectories(main.resolve(".git/worktrees/linked"));
        Files.writeString(gitDirectory.resolve("commondir"), "../..\n");
        var linked = Files.createDirectories(directory.resolve("linked"));
        Files.writeString(linked.resolve(".git"), "gitdir: " + gitDirectory + "\n");

        var workspace = Workspace.of(linked);

        assertThat(workspace.database()).isEqualTo(main.resolve(".mtg/db"));
        assertThat(workspace.results()).isEqualTo(linked.resolve(".mtg/results"));
    }
}
