package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import java.util.List;

/**
 * Shows {@code compile} in the usage. The launcher runs it itself, as it runs the builds, so that it works when the
 * project does not compile.
 */
@IntoMap(value = Command.class, key = "compile")
public final class CompileCommand implements Command {
    /** Creates the command. */
    @Inject
    public CompileCommand() {}

    @Override
    public String summary() {
        return "Only checks that the code and its tests compile; with a module, only that module and those it needs";
    }

    @Override
    public int run(List<String> arguments) {
        throw CommandException.usage("Run ./mtg compile, which does not reach this program.");
    }
}
