package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.json.JsonWriter;
import be.imgn.json.stream.JsonStreamWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Runs the hooks of the agents as Claude Code does: the tool call on stdin, 0 to allow it, 2 to block it. */
class HooksTest {
    private static final String CARD_TESTS = "protect-card-tests.sh";
    private static final String RULES = "only-rules-commands.sh";

    private static Result run(String hook, String input) throws IOException, InterruptedException {
        var process = new ProcessBuilder(List.of("sh", ".claude/hooks/" + hook))
                .directory(Path.of("..").toFile())
                .start();
        try (var stdin = process.getOutputStream()) {
            stdin.write(input.getBytes(StandardCharsets.UTF_8));
        }
        var error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.waitFor(), error);
    }

    private static String call(String tool, String... members) {
        JsonStreamWriter writer = new JsonWriter().streamWriter();
        writer.beginObject().name("session_id").value("x").name("tool_name").value(tool);
        writer.name("tool_input").beginObject();
        for (var i = 0; i < members.length; i += 2) {
            writer.name(members[i]).value(members[i + 1]);
        }
        writer.endObject().endObject();
        return new String(writer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void assertBlocked(Result result, String reason) {
        assertThat(result.error()).startsWith("Blocked: ").contains(reason);
        assertThat(result.exitCode()).isEqualTo(2);
    }

    private static void assertAllowed(Result result) {
        assertThat(result).isEqualTo(new Result(0, ""));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/home/user/mtg/mtg-engine-tests/src/test/java/A.java",
                "mtg-engine-testing/pom.xml",
                "C:\\mtg\\mtg-engine-tests\\A.java"
            })
    void theImplementerCannotEditCardTests(String path) throws IOException, InterruptedException {
        for (var tool : List.of("Edit", "Write")) {
            assertBlocked(run(CARD_TESTS, call(tool, "file_path", path, "content", "x")), "rules-expert decides");
        }
        assertBlocked(run(CARD_TESTS, call("NotebookEdit", "notebook_path", path)), "rules-expert decides");
    }

    @Test
    void theImplementerCanEditEverythingElse() throws IOException, InterruptedException {
        assertAllowed(run(
                CARD_TESTS,
                call(
                        "Edit",
                        "file_path",
                        "/home/user/mtg/mtg-engine/src/A.java",
                        "new_string",
                        "\"file_path\": \"mtg-engine-tests/A.java\"\n")));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "echo x > mtg-engine-tests/A.java",
                "cat <<E >>mtg-engine-tests/A.java\nx\nE",
                "sed -i 's/a/b/' mtg-engine-tests/A.java",
                "sed -E -i.bak s/a/b/ mtg-engine-tests/A.java",
                "cd mtg-engine-tests && rm A.java",
                "cp /tmp/A.java mtg-engine-tests/",
                "python3 -c \"open('mtg-engine-tests/A.java','w')\"",
                "git checkout HEAD~1 -- mtg-engine-tests",
                "git restore mtg-engine-tests/A.java",
                "echo x | tee mtg-engine-tests/A.java"
            })
    void theImplementerCannotWriteCardTestsFromTheShell(String command) throws IOException, InterruptedException {
        assertBlocked(run(CARD_TESTS, call("Bash", "command", command)), "card-implementer never changes");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "cat mtg-engine-tests/A.java",
                "grep -rn 'x' mtg-engine-tests | head -5",
                "sed -n 1,20p mtg-engine-tests/A.java",
                "./mtg build mtg-engine-tests",
                "git diff mtg-engine-tests",
                "git log --oneline -- mtg-engine-tests",
                "rm mtg-engine/src/A.java",
                "echo x > mtg-parser/A.java"
            })
    void theImplementerCanReadCardTestsAndRunThem(String command) throws IOException, InterruptedException {
        assertAllowed(run(CARD_TESTS, call("Bash", "command", command)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"./mtg rules show 704.5a", "./mtg rules search \"dies, it's put into\""})
    void theRulesExpertCanLookUpRules(String command) throws IOException, InterruptedException {
        assertAllowed(run(RULES, call("Bash", "command", command)));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "./mtg rules sync",
                "./mtg build",
                "ls",
                "./mtg rules show 704 > notes.txt",
                "./mtg rules show 704; rm x",
                "./mtg rules show 704\nrm x",
                "./mtg rules search \"$(rm x)\"",
                "./mtg rules search `rm x`"
            })
    void theRulesExpertCanRunNothingElse(String command) throws IOException, InterruptedException {
        assertBlocked(run(RULES, call("Bash", "command", command)), "rules-expert only runs");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"", "not JSON", "{\"tool_name\": \"Edit\"}", "{\"tool_name\": \"Edit\", \"tool_input\": {}}"})
    void blocksWhatItCannotRead(String input) throws IOException, InterruptedException {
        assertBlocked(run(CARD_TESTS, input), "cannot");
        assertThat(run(RULES, input).exitCode()).isEqualTo(2);
    }

    private record Result(int exitCode, String error) {}
}
